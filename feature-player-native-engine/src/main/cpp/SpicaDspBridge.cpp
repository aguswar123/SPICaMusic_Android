// SPDX-License-Identifier: GPL-3.0-only
// Connects LastWave's DspProcessor to SPICa's PCM pipeline.
#include <jni.h>

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <new>

#include "SpectrumAnalyzer.h"
#include "lastwave/DspProcessor.h"
#include "lastwave/PcmConverter.h"

using lastwave::audio::DspProcessor;
using lastwave::audio::PcmConverter;
using lastwave::audio::PcmFormat;

namespace {

struct Session {
    DspProcessor dsp;
    PcmFormat format{PcmFormat::Int16};
    std::int32_t channels{2};
};

// One per process, so the reader thread can never outlive it.
spica::SpectrumAnalyzer gSpectrum;

Session* from(jlong handle) { return reinterpret_cast<Session*>(handle); }

void fromFloat(const float* in, std::size_t count, PcmFormat format, std::uint8_t* out) {
    if (format == PcmFormat::Float32) {
        std::memcpy(out, in, count * sizeof(float));
        return;
    }
    const std::size_t width = PcmConverter::bytesPerSample(format);
    const double scale = std::ldexp(1.0, static_cast<int>(width) * 8 - 1);
    for (std::size_t i = 0; i < count; ++i) {
        const double value = std::clamp(std::round(in[i] * scale), -scale, scale - 1.0);
        const auto raw = static_cast<std::uint32_t>(static_cast<std::int32_t>(value));
        for (std::size_t b = 0; b < width; ++b) {
            *out++ = static_cast<std::uint8_t>(raw >> (8U * b));
        }
    }
}

}  // namespace

#define SPICA_JNI(type, name) \
    extern "C" JNIEXPORT type JNICALL Java_me_spica27_spicamusic_engine_CppDsp_##name

SPICA_JNI(jlong, nativeCreate)(JNIEnv*, jobject) {
    auto* session = new (std::nothrow) Session();
    if (session != nullptr) session->dsp.setPeakProtectionEnabled(true);
    return reinterpret_cast<jlong>(session);
}

SPICA_JNI(void, nativeDestroy)(JNIEnv*, jobject, jlong handle) { delete from(handle); }

// format: 0 = 16-bit, 1 = 24-bit packed, 2 = 32-bit, 3 = float
SPICA_JNI(void, nativeConfigure)(JNIEnv*, jobject, jlong handle, jint sampleRate,
                                 jint channels, jint format) {
    Session* s = from(handle);
    s->format = static_cast<PcmFormat>(format);
    s->channels = channels;
    s->dsp.configure(static_cast<double>(sampleRate));
    s->dsp.reset();
    gSpectrum.configure(sampleRate);
}

// Converts to float and runs the DSP. The result stays in `floats` for loudness.
SPICA_JNI(jboolean, nativeProcess)(JNIEnv* env, jobject, jlong handle, jobject input,
                                   jobject floats, jint inputOffset, jint byteCount,
                                   jboolean runDsp) {
    Session* s = from(handle);
    auto* in = static_cast<std::uint8_t*>(env->GetDirectBufferAddress(input));
    auto* samples = static_cast<float*>(env->GetDirectBufferAddress(floats));
    const std::size_t count = static_cast<std::size_t>(byteCount) / PcmConverter::bytesPerSample(s->format);
    if (in == nullptr || samples == nullptr) return JNI_FALSE;
    if (!PcmConverter::toFloat(in + inputOffset, count, s->format, samples)) return JNI_FALSE;
    if (runDsp == JNI_TRUE) {
        s->dsp.process(samples, static_cast<std::int32_t>(count) / s->channels, s->channels);
    }
    return JNI_TRUE;
}

// Converts the float samples back to the source format.
SPICA_JNI(void, nativePack)(JNIEnv* env, jobject, jlong handle, jobject floats,
                            jobject output, jint byteCount) {
    Session* s = from(handle);
    auto* samples = static_cast<float*>(env->GetDirectBufferAddress(floats));
    auto* out = static_cast<std::uint8_t*>(env->GetDirectBufferAddress(output));
    if (samples == nullptr || out == nullptr) return;
    fromFloat(samples, static_cast<std::size_t>(byteCount) / PcmConverter::bytesPerSample(s->format),
              s->format, out);
}

SPICA_JNI(void, nativeReset)(JNIEnv*, jobject, jlong handle) {
    from(handle)->dsp.reset();
    gSpectrum.reset();
}

// Feeds the visualizer with the final output, in the source format.
SPICA_JNI(void, nativeSpectrumPush)(JNIEnv* env, jobject, jlong handle, jobject output,
                                    jint offset, jint byteCount, jboolean isFloat) {
    Session* s = from(handle);
    auto* data = static_cast<std::uint8_t*>(env->GetDirectBufferAddress(output));
    if (data == nullptr) return;
    data += offset;
    const PcmFormat format = isFloat == JNI_TRUE ? PcmFormat::Float32 : s->format;
    const std::size_t width = PcmConverter::bytesPerSample(format);
    const auto channels = static_cast<std::size_t>(s->channels);
    std::size_t frames = static_cast<std::size_t>(byteCount) / (width * channels);
    float chunk[512];
    while (frames > 0) {
        const std::size_t take = std::min<std::size_t>(frames, 256);
        if (!PcmConverter::toFloat(data, take * channels, format, chunk)) return;
        gSpectrum.push(chunk, take, channels);
        data += take * channels * width;
        frames -= take;
    }
}

extern "C" JNIEXPORT jlong JNICALL
Java_me_spica27_spicamusic_engine_CppSpectrum_nativeAwait(JNIEnv* env, jobject, jlong after,
                                                          jfloatArray output, jint timeoutMs) {
    float bands[spica::SpectrumAnalyzer::kBandCount]{};
    const auto sequence = gSpectrum.await(after, bands, timeoutMs);
    if (sequence != after) {
        env->SetFloatArrayRegion(output, 0, static_cast<jsize>(spica::SpectrumAnalyzer::kBandCount), bands);
    }
    return static_cast<jlong>(sequence);
}

SPICA_JNI(void, nativeSetSound)(JNIEnv* env, jobject, jlong handle, jboolean eq,
                                jfloatArray gains, jboolean clarity, jint preset) {
    float values[DspProcessor::kEqualizerBandCount]{};
    const auto length = std::min<jsize>(env->GetArrayLength(gains),
                                        static_cast<jsize>(DspProcessor::kEqualizerBandCount));
    env->GetFloatArrayRegion(gains, 0, length, values);
    from(handle)->dsp.setEqualizer(eq == JNI_TRUE, values, DspProcessor::kEqualizerBandCount);
    from(handle)->dsp.setClarityPreset(preset);
    from(handle)->dsp.setStudioMasterClarity(clarity == JNI_TRUE);
}
