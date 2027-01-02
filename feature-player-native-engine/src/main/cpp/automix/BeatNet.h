// SPDX-License-Identifier: GPL-3.0-only
// BeatNet inference and Coda's feature extractor and tempo decoder (both adapted from MeloX),
// rewritten in C++. The BeatNet weights are by Mojtaba Heydari, CC BY 4.0.
// Plain C++ without Android code, so it can be tested on any computer.
#pragma once

#include <algorithm>
#include <cmath>
#include <complex>
#include <cstddef>
#include <cstdint>
#include <cstring>
#include <limits>
#include <vector>

namespace automix {

constexpr int kSampleRate = 22050;
constexpr int kWindowSamples = kSampleRate * 32;
constexpr int kFrames = 1600;  // 50 per second
constexpr int kBands = 136;
constexpr int kFeatures = kBands * 2;
constexpr int kFrameSize = 1411;
constexpr int kHop = 441;
constexpr int kFft = 2048;
constexpr int kHidden = 150;
constexpr int kConvOut = 131;
constexpr double kPi = 3.14159265358979323846;

// ---------------------------------------------------------------- weights

struct Lstm {
    std::vector<float> input;      // [150 inputs][600], column-major for fast adding
    std::vector<float> recurrent;  // [150 states][600]
    std::vector<float> bias;       // [600]
};

struct Weights {
    std::vector<float> conv, linear, linearBias, state, out;
    Lstm lstm[2];
};

inline float halfToFloat(uint16_t h) {
    const int sign = (h >> 15) & 1;
    const int exponent = (h >> 10) & 0x1F;
    const int mantissa = h & 0x3FF;
    float value;
    if (exponent == 0) value = std::ldexp(static_cast<float>(mantissa), -24);
    else if (exponent == 31) value = 0.f;
    else value = std::ldexp(static_cast<float>(mantissa | 0x400), exponent - 25);
    return sign ? -value : value;
}

/** Reads one Core ML blob: a 64-byte record (sentinel, type, byte size, data offset). */
inline bool readBlob(const uint8_t* file, size_t size, size_t record, size_t count,
                     std::vector<float>& into) {
    if (record + 24 > size) return false;
    uint32_t sentinel;
    uint64_t bytes, data;
    std::memcpy(&sentinel, file + record, 4);
    std::memcpy(&bytes, file + record + 8, 8);
    std::memcpy(&data, file + record + 16, 8);
    if (sentinel != 0xDEADBEEF || bytes != count * 2 || data > size || bytes > size - data) return false;
    into.resize(count);
    for (size_t i = 0; i < count; ++i) {
        uint16_t half;
        std::memcpy(&half, file + data + i * 2, 2);
        into[i] = halfToFloat(half);
    }
    return true;
}

/** Row-major [rows][columns] to column-major. */
inline std::vector<float> transpose(const std::vector<float>& m, int rows, int columns) {
    std::vector<float> t(m.size());
    for (int r = 0; r < rows; ++r)
        for (int c = 0; c < columns; ++c) t[c * rows + r] = m[r * columns + c];
    return t;
}

inline bool loadWeights(const uint8_t* file, size_t size, Weights& w) {
    std::vector<float> matrix;
    bool ok = readBlob(file, size, 64, 20, w.conv) &&
              readBlob(file, size, 192, 150 * 262, w.linear) &&
              readBlob(file, size, 78912, 150, w.linearBias) &&
              readBlob(file, size, 79296, 150, w.state) &&
              readBlob(file, size, 802624, 450, w.out);
    const size_t offsets[2][3] = {{79680, 259776, 439872}, {441152, 621248, 801344}};
    for (int layer = 0; ok && layer < 2; ++layer) {
        Lstm& l = w.lstm[layer];
        ok = readBlob(file, size, offsets[layer][0], 600 * 150, matrix);
        if (ok) l.input = transpose(matrix, 600, 150);
        ok = ok && readBlob(file, size, offsets[layer][1], 600 * 150, matrix);
        if (ok) l.recurrent = transpose(matrix, 600, 150);
        ok = ok && readBlob(file, size, offsets[layer][2], 600, l.bias);
    }
    return ok;
}

// ---------------------------------------------------------------- resampling

/** Windowed-sinc conversion to 22,050 Hz. At most one 32 s window comes out. */
inline std::vector<float> resample(const float* in, int count, int rate) {
    if (count <= 0 || rate <= 0) return {};
    if (rate == kSampleRate) return std::vector<float>(in, in + std::min(count, kWindowSamples));
    const double step = static_cast<double>(rate) / kSampleRate;
    const double cutoff = 0.95 * std::min(1.0, 1.0 / step);
    constexpr int kZeros = 16, kPerZero = 512;
    std::vector<float> table(kZeros * kPerZero + 2, 0.f);
    for (int i = 0; i <= kZeros * kPerZero; ++i) {
        const double x = static_cast<double>(i) / kPerZero;
        const double sinc = i == 0 ? 1.0 : std::sin(kPi * x) / (kPi * x);
        const double window = 0.5 + 0.5 * std::cos(kPi * x / kZeros);
        table[i] = static_cast<float>(sinc * window);
    }
    const int out = static_cast<int>(std::min<int64_t>(
        static_cast<int64_t>(count) * kSampleRate / rate, kWindowSamples));
    const double reach = kZeros / cutoff;
    std::vector<float> result(out);
    for (int n = 0; n < out; ++n) {
        const double centre = n * step;
        const int first = std::max(0, static_cast<int>(std::ceil(centre - reach)));
        const int last = std::min(count - 1, static_cast<int>(std::floor(centre + reach)));
        double sum = 0;
        for (int k = first; k <= last; ++k) {
            const double at = std::fabs(centre - k) * cutoff * kPerZero;
            const int i = static_cast<int>(at);
            if (i >= kZeros * kPerZero) continue;
            const float f = static_cast<float>(at - i);
            sum += in[k] * (table[i] + (table[i + 1] - table[i]) * f);
        }
        result[n] = static_cast<float>(sum * cutoff);
    }
    return result;
}

// ---------------------------------------------------------------- features

inline void fft(std::vector<std::complex<float>>& a, const std::vector<std::complex<float>>& twiddle) {
    const int n = static_cast<int>(a.size());
    for (int i = 1, j = 0; i < n; ++i) {
        int bit = n >> 1;
        for (; j & bit; bit >>= 1) j ^= bit;
        j |= bit;
        if (i < j) std::swap(a[i], a[j]);
    }
    for (int length = 2; length <= n; length <<= 1) {
        const int stride = n / length;
        for (int start = 0; start < n; start += length) {
            for (int k = 0; k < length / 2; ++k) {
                const std::complex<float> u = a[start + k];
                const std::complex<float> v = a[start + k + length / 2] * twiddle[k * stride];
                a[start + k] = u + v;
                a[start + k + length / 2] = u - v;
            }
        }
    }
}

struct Filter {
    int bin;
    std::vector<float> weights;
};

inline std::vector<Filter> makeFilters() {
    constexpr int originalBins = 705;
    const double originalSpacing = static_cast<double>(kSampleRate) / (originalBins * 2);
    const int left = static_cast<int>(std::floor(std::log2(30.0 / 440.0) * 24));
    const int right = static_cast<int>(std::ceil(std::log2(17000.0 / 440.0) * 24));
    std::vector<int> bins;
    for (int exponent = left; exponent < right; ++exponent) {
        const double frequency = 440 * std::pow(2.0, exponent / 24.0);
        if (frequency < 30 || frequency > 17000) continue;
        const int bin = std::min(std::max(static_cast<int>(std::round(frequency / originalSpacing)), 1),
                                 originalBins - 1);
        if (bins.empty() || bins.back() != bin) bins.push_back(bin);
    }
    const double spacing = static_cast<double>(kSampleRate) / kFft;
    std::vector<Filter> filters;
    for (size_t i = 0; i + 2 < bins.size(); ++i) {
        const int start = static_cast<int>(std::round(bins[i] * originalSpacing / spacing));
        const int centre = static_cast<int>(std::round(bins[i + 1] * originalSpacing / spacing));
        const int stop = static_cast<int>(std::round(bins[i + 2] * originalSpacing / spacing));
        Filter filter{0, {}};
        float sum = 0;
        for (int bin = start; bin < stop && bin < kFft / 2; ++bin) {
            const float value = bin < centre
                ? static_cast<float>(bin - start) / std::max(centre - start, 1)
                : static_cast<float>(stop - bin) / std::max(stop - centre, 1);
            if (value > 0) {
                if (filter.weights.empty()) filter.bin = bin;
                filter.weights.push_back(value);
                sum += value;
            }
        }
        for (float& value : filter.weights) value /= std::max(sum, std::numeric_limits<float>::min());
        filters.push_back(filter);
    }
    return filters;
}

/** [1600][272]: log filtered spectrum, then its positive change. Short input is padded with silence. */
inline std::vector<float> features(const std::vector<float>& samples) {
    const std::vector<Filter> filters = makeFilters();
    std::vector<float> result(static_cast<size_t>(kFrames) * kFeatures, 0.f);
    if (static_cast<int>(filters.size()) != kBands) return result;
    std::vector<float> window(kFrameSize);
    for (int i = 0; i < kFrameSize; ++i)
        window[i] = static_cast<float>(0.5 * (1 - std::cos(2 * kPi * i / kFrameSize)));
    std::vector<std::complex<float>> twiddle(kFft / 2), buffer(kFft);
    for (int k = 0; k < kFft / 2; ++k)
        twiddle[k] = std::polar(1.0f, static_cast<float>(-2 * kPi * k / kFft));
    std::vector<float> magnitudes(kFft / 2), previous(kBands, 0.f);
    const int count = static_cast<int>(std::min<size_t>(samples.size(), kWindowSamples));
    for (int frame = 0; frame < kFrames; ++frame) {
        const int start = frame * kHop - kFrameSize / 2;
        std::fill(buffer.begin(), buffer.end(), std::complex<float>(0, 0));
        for (int i = std::max(start, 0); i < std::min(start + kFrameSize, count); ++i)
            buffer[i - start] = samples[i] * window[i - start];
        fft(buffer, twiddle);
        for (int k = 0; k < kFft / 2; ++k) magnitudes[k] = std::abs(buffer[k]);
        float* out = result.data() + static_cast<size_t>(frame) * kFeatures;
        for (int band = 0; band < kBands; ++band) {
            const Filter& filter = filters[band];
            float value = 0;
            for (size_t i = 0; i < filter.weights.size(); ++i) value += magnitudes[filter.bin + i] * filter.weights[i];
            const float logarithm = std::log10(value + 1);
            out[band] = logarithm;
            out[kBands + band] = std::max(logarithm - previous[band], 0.f);
            previous[band] = logarithm;
        }
    }
    return result;
}

// ---------------------------------------------------------------- network

struct Activation {
    float beat, downbeat;
};

/** sum += matrix * x, where matrix is column-major [columns][rows]. */
inline void addProduct(float* __restrict sum, const float* __restrict matrix, const float* __restrict x,
                       int rows, int columns) {
    for (int c = 0; c < columns; ++c) {
        const float value = x[c];
        const float* column = matrix + static_cast<size_t>(c) * rows;
        for (int r = 0; r < rows; ++r) sum[r] += column[r] * value;
    }
}

inline float sigmoid(float x) { return 1.f / (1.f + std::exp(-x)); }

/** One step. Gate order of the Core ML lstm: input, forget, output, cell. */
inline void lstmStep(const Lstm& l, const float* x, float* h, float* c) {
    float z[kHidden * 4];
    std::copy(l.bias.begin(), l.bias.end(), z);
    addProduct(z, l.input.data(), x, kHidden * 4, kHidden);
    addProduct(z, l.recurrent.data(), h, kHidden * 4, kHidden);
    for (int i = 0; i < kHidden; ++i) {
        const float in = sigmoid(z[i]);
        const float forget = sigmoid(z[kHidden + i]);
        const float out = sigmoid(z[kHidden * 2 + i]);
        c[i] = forget * c[i] + in * std::tanh(z[kHidden * 3 + i]);
        h[i] = out * std::tanh(c[i]);
    }
}

inline std::vector<Activation> run(const Weights& w, const std::vector<float>& input) {
    // linear 262 -> 150, column-major
    const std::vector<float> linear = transpose(w.linear, kHidden, kConvOut * 2);
    const float convBias[2] = {-0x1.11p-11f, -0x1.f78p-4f};
    const float outBias[3] = {-0x1.518p-9f, 0x1.c64p-8f, 0x1.91cp-4f};
    float h[2][kHidden], c[2][kHidden];
    for (int layer = 0; layer < 2; ++layer) {
        std::copy(w.state.begin(), w.state.end(), h[layer]);
        std::copy(w.state.begin(), w.state.end(), c[layer]);
    }
    std::vector<Activation> result(kFrames);
    float conv[263], pooled[kConvOut * 2], x[kHidden];
    for (int frame = 0; frame < kFrames; ++frame) {
        const float* f = input.data() + static_cast<size_t>(frame) * kFeatures;
        for (int channel = 0; channel < 2; ++channel) {
            const float* kernel = w.conv.data() + channel * 10;
            for (int i = 0; i < 263; ++i) {
                float sum = convBias[channel];
                for (int k = 0; k < 10; ++k) sum += f[i + k] * kernel[k];
                conv[i] = std::max(sum, 0.f);
            }
            for (int i = 0; i < kConvOut; ++i) pooled[channel * kConvOut + i] = std::max(conv[i * 2], conv[i * 2 + 1]);
        }
        std::copy(w.linearBias.begin(), w.linearBias.end(), x);
        addProduct(x, linear.data(), pooled, kHidden, kConvOut * 2);
        lstmStep(w.lstm[0], x, h[0], c[0]);
        lstmStep(w.lstm[1], h[0], h[1], c[1]);
        float logits[3];
        for (int k = 0; k < 3; ++k) {
            logits[k] = outBias[k];
            for (int i = 0; i < kHidden; ++i) logits[k] += w.out[k * kHidden + i] * h[1][i];
        }
        const float top = std::max({logits[0], logits[1], logits[2]});
        const float beat = std::exp(logits[0] - top);
        const float downbeat = std::exp(logits[1] - top);
        const float total = beat + downbeat + std::exp(logits[2] - top);
        result[frame] = {beat / total, downbeat / total};
    }
    return result;
}

// ---------------------------------------------------------------- tempo (Coda's BeatNetTemporalDecoder)

struct Tempo {
    double bpm, confidence;
    std::vector<int> beats, downbeats;  // frames
};

inline Tempo decode(const std::vector<Activation>& a) {
    constexpr int kFirst = 12, kLast = 55;
    const int n = static_cast<int>(a.size());
    std::vector<float> scores;
    for (int lag = kFirst; lag <= kLast; ++lag) {
        float numerator = 0, left = 0, right = 0;
        for (int i = lag; i < n; ++i) {
            const float l = a[i].beat, r = a[i - lag].beat;
            numerator += l * r;
            left += l * l;
            right += r * r;
        }
        scores.push_back(numerator / std::max(std::sqrt(left * right), std::numeric_limits<float>::min()));
    }
    int best = kFirst;
    float bestScore = -std::numeric_limits<float>::infinity();
    for (size_t i = 0; i < scores.size(); ++i) {
        if (scores[i] > bestScore) {
            bestScore = scores[i];
            best = kFirst + static_cast<int>(i);
        }
    }
    const double first = 3000.0 / best;
    if (first > 180) {
        const int slower = best * 2;
        if (slower <= kLast && scores[slower - kFirst] >= scores[best - kFirst] * 0.86f) best = slower;
    } else if (first < 75) {
        const int faster = best / 2;
        if (faster >= kFirst && scores[faster - kFirst] >= scores[best - kFirst] * 0.9f) best = faster;
    }
    int phase = 0;
    float phaseScore = -std::numeric_limits<float>::infinity();
    for (int p = 0; p < best; ++p) {
        float score = 0;
        for (int frame = p; frame < n; frame += best) score += a[frame].beat;
        if (score > phaseScore) {
            phaseScore = score;
            phase = p;
        }
    }
    Tempo tempo{3000.0 / best, 0, {}, {}};
    for (int nominal = phase; nominal < n; nominal += best) {
        int frame = std::max(nominal - 2, 0);
        for (int i = frame + 1; i <= std::min(nominal + 2, n - 1); ++i)
            if (a[i].beat > a[frame].beat) frame = i;
        if (tempo.beats.empty() || tempo.beats.back() != frame) tempo.beats.push_back(frame);
    }
    int downPhase = 0;
    float downScore = -std::numeric_limits<float>::infinity();
    for (int p = 0; p < 4; ++p) {
        float score = 0;
        for (size_t i = p; i < tempo.beats.size(); i += 4) score += a[tempo.beats[i]].downbeat;
        if (score > downScore) {
            downScore = score;
            downPhase = p;
        }
    }
    for (size_t i = downPhase; i < tempo.beats.size(); i += 4) tempo.downbeats.push_back(tempo.beats[i]);
    float background = 0, beatMean = 0, downMean = 0;
    for (const Activation& v : a) background += v.beat;
    background /= std::max(n, 1);
    for (int frame : tempo.beats) beatMean += a[frame].beat;
    beatMean /= std::max<size_t>(tempo.beats.size(), 1);
    for (int frame : tempo.downbeats) downMean += a[frame].downbeat;
    downMean /= std::max<size_t>(tempo.downbeats.size(), 1);
    const float contrast = std::max((beatMean - background) / std::max(1 - background, 0.01f), 0.f);
    const float value = contrast * 0.5f + std::max(bestScore, 0.f) * 0.35f + downMean * 0.15f;
    tempo.confidence = std::min(std::max(value, 0.f), 1.f);
    return tempo;
}

}  // namespace automix
