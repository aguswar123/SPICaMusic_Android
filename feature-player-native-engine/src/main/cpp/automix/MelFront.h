// SPDX-License-Identifier: GPL-3.0-only
// The log-mel input of the Beat This! model: torchaudio's MelSpectrogram at 22,050 Hz, FFT 1024,
// hop 441 (50 frames per second), 128 Slaney mel bands from 30 Hz to 11 kHz, then
// log1p(1000 * magnitude). Plain C++, so it can be tested on any computer.
#pragma once

#include "BeatNet.h"  // fft() and kSampleRate

namespace automix {

constexpr int kMelFft = 1024;
constexpr int kMels = 128;

inline double hzToMel(double hz) {
    return hz < 1000 ? hz * 3 / 200 : 15 + std::log(hz / 1000) * 27 / std::log(6.4);
}

inline double melToHz(double mel) {
    return mel < 15 ? mel * 200 / 3 : 1000 * std::exp((mel - 15) * std::log(6.4) / 27);
}

/** Row-major [frames][128]. Empty when the audio is too short. */
inline std::vector<float> melSpectrogram(const float* samples, int count) {
    constexpr int pad = kMelFft / 2;
    if (count <= pad + 1) return {};
    const int frames = count / kHop + 1;

    // Triangles with a peak of 1 (not area normalized), each stored as a run of bins.
    double edges[kMels + 2];
    const double low = hzToMel(30), high = hzToMel(11000);
    for (int i = 0; i < kMels + 2; ++i) edges[i] = melToHz(low + (high - low) * i / (kMels + 1));
    std::vector<Filter> filters(kMels, Filter{0, {}});
    for (int m = 0; m < kMels; ++m) {
        for (int bin = 0; bin <= kMelFft / 2; ++bin) {
            const double hz = static_cast<double>(bin) * kSampleRate / kMelFft;
            const double up = (hz - edges[m]) / (edges[m + 1] - edges[m]);
            const double down = (edges[m + 2] - hz) / (edges[m + 2] - edges[m + 1]);
            const double weight = std::min(up, down);
            if (weight <= 0) continue;
            if (filters[m].weights.empty()) filters[m].bin = bin;
            filters[m].weights.push_back(static_cast<float>(weight));
        }
    }

    std::vector<float> window(kMelFft);
    for (int i = 0; i < kMelFft; ++i) window[i] = static_cast<float>(0.5 - 0.5 * std::cos(2 * kPi * i / kMelFft));
    std::vector<std::complex<float>> twiddle(kMelFft / 2), buffer(kMelFft);
    for (int k = 0; k < kMelFft / 2; ++k) {
        const double angle = -2 * kPi * k / kMelFft;
        twiddle[k] = {static_cast<float>(std::cos(angle)), static_cast<float>(std::sin(angle))};
    }

    std::vector<float> result(static_cast<size_t>(frames) * kMels);
    std::vector<float> magnitude(kMelFft / 2 + 1);
    const float scale = 1.f / std::sqrt(static_cast<float>(kMelFft));
    for (int frame = 0; frame < frames; ++frame) {
        // Frame f is centred on sample f * hop; the ends are mirrored.
        const int start = frame * kHop - pad;
        for (int i = 0; i < kMelFft; ++i) {
            int at = start + i;
            if (at < 0) at = -at;
            if (at >= count) at = 2 * (count - 1) - at;
            buffer[i] = samples[at] * window[i];
        }
        fft(buffer, twiddle);
        for (int k = 0; k <= kMelFft / 2; ++k) magnitude[k] = std::abs(buffer[k]) * scale;
        for (int m = 0; m < kMels; ++m) {
            float value = 0;
            for (size_t i = 0; i < filters[m].weights.size(); ++i)
                value += magnitude[filters[m].bin + i] * filters[m].weights[i];
            result[static_cast<size_t>(frame) * kMels + m] = std::log1p(1000.f * value);
        }
    }
    return result;
}

}  // namespace automix
