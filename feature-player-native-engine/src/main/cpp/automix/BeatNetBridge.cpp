// SPDX-License-Identifier: GPL-3.0-only
// JNI entry of the beat analysis. Stateless: the caller passes the weights each time.
#include <jni.h>

#include <vector>

#include "BeatNet.h"
#include "MelFront.h"

namespace {

jfloatArray toArray(JNIEnv* env, const std::vector<float>& values) {
    if (values.empty()) return nullptr;
    jfloatArray result = env->NewFloatArray(static_cast<jsize>(values.size()));
    if (result != nullptr) env->SetFloatArrayRegion(result, 0, static_cast<jsize>(values.size()), values.data());
    return result;
}

}  // namespace

extern "C" JNIEXPORT jfloatArray JNICALL
Java_me_spica27_spicamusic_engine_BeatNet_nativeAnalyze(
    JNIEnv* env, jobject, jbyteArray weightFile, jfloatArray samples, jint count, jint sampleRate) {
    if (weightFile == nullptr || samples == nullptr || count <= 0 || count > env->GetArrayLength(samples) ||
        sampleRate <= 0) {
        return nullptr;
    }
    try {
        std::vector<uint8_t> file(env->GetArrayLength(weightFile));
        env->GetByteArrayRegion(weightFile, 0, static_cast<jsize>(file.size()),
                                reinterpret_cast<jbyte*>(file.data()));
        automix::Weights weights;
        if (!automix::loadWeights(file.data(), file.size(), weights)) return nullptr;
        std::vector<float> input(count);
        env->GetFloatArrayRegion(samples, 0, count, input.data());
        const auto audio = automix::resample(input.data(), count, sampleRate);
        const automix::Tempo tempo = automix::decode(automix::run(weights, automix::features(audio)));
        const float values[4] = {
            static_cast<float>(tempo.bpm), static_cast<float>(tempo.confidence),
            static_cast<float>(tempo.beats.size()), static_cast<float>(tempo.downbeats.size())};
        jfloatArray result = env->NewFloatArray(4);
        if (result != nullptr) env->SetFloatArrayRegion(result, 0, 4, values);
        return result;
    } catch (...) {
        // Out of memory must not crash the app.
        return nullptr;
    }
}

// At most 32 seconds per call.
extern "C" JNIEXPORT jfloatArray JNICALL
Java_me_spica27_spicamusic_engine_BeatNet_nativeResample(
    JNIEnv* env, jobject, jfloatArray samples, jint count, jint sampleRate) {
    if (samples == nullptr || count <= 0 || count > env->GetArrayLength(samples) || sampleRate <= 0) return nullptr;
    try {
        std::vector<float> input(count);
        env->GetFloatArrayRegion(samples, 0, count, input.data());
        return toArray(env, automix::resample(input.data(), count, sampleRate));
    } catch (...) {
        return nullptr;
    }
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_me_spica27_spicamusic_engine_BeatNet_nativeMel(JNIEnv* env, jobject, jfloatArray samples, jint count) {
    if (samples == nullptr || count <= 0 || count > env->GetArrayLength(samples)) return nullptr;
    try {
        std::vector<float> input(count);
        env->GetFloatArrayRegion(samples, 0, count, input.data());
        return toArray(env, automix::melSpectrogram(input.data(), count));
    } catch (...) {
        return nullptr;
    }
}
