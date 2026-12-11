// C++ port of SPICa's Rust spectrum analysis (dsp-core/src/analysis.rs):
// 4096-point Hamming-windowed FFT folded into 31 bands.
#pragma once

#include <algorithm>
#include <chrono>
#include <cmath>
#include <complex>
#include <condition_variable>
#include <cstddef>
#include <cstdint>
#include <mutex>
#include <utility>
#include <vector>

namespace spica {

class SpectrumAnalyzer {
public:
    static constexpr std::size_t kFftSize = 4096;
    static constexpr std::size_t kBandCount = 31;

    void configure(std::int32_t sampleRate) {
        std::lock_guard<std::mutex> lock(mutex_);
        factor_ = std::max<std::size_t>(1, (static_cast<std::size_t>(sampleRate) + 47999) / 48000);
        rate_ = static_cast<double>(sampleRate) / static_cast<double>(factor_);
        clear();
    }

    void reset() {
        std::lock_guard<std::mutex> lock(mutex_);
        clear();
    }

    // Audio thread: never waits. A block is skipped if the reader holds the lock.
    void push(const float* samples, std::size_t frames, std::size_t channels) {
        std::unique_lock<std::mutex> lock(mutex_, std::try_to_lock);
        if (!lock.owns_lock()) return;
        for (std::size_t i = 0; i < frames; ++i) {
            const float* frame = samples + i * channels;
            sum_ += channels == 1 ? frame[0] : (static_cast<double>(frame[0]) + frame[1]) * 0.5;
            if (++count_ < factor_) continue;
            const auto sample = static_cast<float>(sum_ / static_cast<double>(factor_));
            sum_ = 0.0;
            count_ = 0;
            if (write_ - read_ >= kRingSize - 1) break;
            ring_[write_++ & (kRingSize - 1)] = sample;
        }
        const bool ready = write_ - read_ >= kFftSize;
        lock.unlock();
        if (ready) ready_.notify_one();
    }

    // Reader thread. Returns `after` unchanged when no new window arrived in time.
    std::int64_t await(std::int64_t after, float* bands, int timeoutMs) {
        std::vector<std::complex<double>> data(kFftSize);
        double rate = 0.0;
        std::int64_t sequence = 0;
        {
            std::unique_lock<std::mutex> lock(mutex_);
            if (!ready_.wait_for(lock, std::chrono::milliseconds(std::clamp(timeoutMs, 1, 1000)),
                                 [this] { return write_ - read_ >= kFftSize; })) {
                return after;
            }
            if (write_ - read_ > kFftSize * 2) read_ = write_ - kFftSize;
            for (std::size_t i = 0; i < kFftSize; ++i) {
                const double window = 0.54 - 0.46 * std::cos(2.0 * kPi * static_cast<double>(i) /
                                                             static_cast<double>(kFftSize - 1));
                data[i] = ring_[(read_ + i) & (kRingSize - 1)] * window;
            }
            read_ += kFftSize;
            rate = rate_;
            sequence = ++sequence_;
        }
        transform(data);
        fold(data, rate, bands);
        return sequence;
    }

private:
    static constexpr std::size_t kRingSize = 32768;
    static constexpr double kPi = 3.14159265358979323846;

    void clear() {
        read_ = write_;
        sum_ = 0.0;
        count_ = 0;
    }

    static void transform(std::vector<std::complex<double>>& data) {
        const std::size_t size = data.size();
        for (std::size_t i = 1, j = 0; i < size; ++i) {
            std::size_t bit = size >> 1;
            for (; j & bit; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) std::swap(data[i], data[j]);
        }
        for (std::size_t length = 2; length <= size; length <<= 1) {
            for (std::size_t k = 0; k < length / 2; ++k) {
                const auto twiddle = std::polar(1.0, -2.0 * kPi * static_cast<double>(k) /
                                                         static_cast<double>(length));
                for (std::size_t i = k; i < size; i += length) {
                    const auto odd = data[i + length / 2] * twiddle;
                    data[i + length / 2] = data[i] - odd;
                    data[i] += odd;
                }
            }
        }
    }

    static void fold(const std::vector<std::complex<double>>& spectrum, double rate, float* bands) {
        static constexpr double kHz[kBandCount] = {
            20,   25,   32,   40,   50,   63,   80,   100,  125,   160,   200,
            250,  315,  400,  500,  630,  800,  1000, 1250, 1600,  2000,  2500,
            3150, 4000, 5000, 6300, 8000, 10000, 12500, 16000, 20000};
        const double resolution = rate / static_cast<double>(kFftSize);
        const std::size_t last = kFftSize / 2 - 1;
        for (std::size_t band = 0; band < kBandCount; ++band) {
            bands[band] = 0.0F;
            const double low = band == 0 ? 16.0 : std::sqrt(kHz[band] * kHz[band - 1]);
            const double high = band + 1 == kBandCount ? 22000.0 : std::sqrt(kHz[band] * kHz[band + 1]);
            if (low >= rate / 2.0) continue;
            const std::size_t from = std::clamp<std::size_t>(static_cast<std::size_t>(low / resolution), 1, last);
            const std::size_t to = std::max(
                from, std::min(static_cast<std::size_t>(std::min(high, rate / 2.0) / resolution), last));
            double total = 0.0;
            for (std::size_t bin = from; bin <= to; ++bin) total += std::abs(spectrum[bin]);
            const double average = total / static_cast<double>(to - from + 1);
            if (average > 0.0) {
                bands[band] = static_cast<float>(std::clamp(20.0 * std::log10(average) / 60.0, 0.0, 1.0));
            }
        }
    }

    std::mutex mutex_;
    std::condition_variable ready_;
    std::vector<float> ring_ = std::vector<float>(kRingSize, 0.0F);
    std::size_t read_{0};
    std::size_t write_{0};
    std::size_t factor_{1};
    std::size_t count_{0};
    double sum_{0.0};
    double rate_{48000.0};
    std::int64_t sequence_{0};
};

}  // namespace spica
