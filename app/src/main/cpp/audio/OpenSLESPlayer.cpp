#include "OpenSLESPlayer.h"
#include <android/log.h>
#include <cmath>
#include <cstring>

#define LOG_TAG "OpenSLESPlayer"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace audio {

OpenSLESPlayer::OpenSLESPlayer(std::shared_ptr<RingBuffer> ringBuffer)
    : mRingBuffer(std::move(ringBuffer)) {
}

OpenSLESPlayer::~OpenSLESPlayer() {
    shutdown();
}

bool OpenSLESPlayer::init() {
    if (mEngineObject != nullptr) {
        return true;
    }

    SLresult result = slCreateEngine(&mEngineObject, 0, nullptr, 0, nullptr, nullptr);
    if (result != SL_RESULT_SUCCESS) {
        LOGE("slCreateEngine failed: %d", result);
        return false;
    }

    result = (*mEngineObject)->Realize(mEngineObject, SL_BOOLEAN_FALSE);
    if (result != SL_RESULT_SUCCESS) {
        LOGE("Realize engine failed: %d", result);
        shutdown();
        return false;
    }

    result = (*mEngineObject)->GetInterface(mEngineObject, SL_IID_ENGINE, &mEngine);
    if (result != SL_RESULT_SUCCESS) {
        LOGE("GetInterface SLEngine failed: %d", result);
        shutdown();
        return false;
    }

    result = (*mEngine)->CreateOutputMix(mEngine, &mOutputMixObject, 0, nullptr, nullptr);
    if (result != SL_RESULT_SUCCESS) {
        LOGE("CreateOutputMix failed: %d", result);
        shutdown();
        return false;
    }

    result = (*mOutputMixObject)->Realize(mOutputMixObject, SL_BOOLEAN_FALSE);
    if (result != SL_RESULT_SUCCESS) {
        LOGE("Realize OutputMix failed: %d", result);
        shutdown();
        return false;
    }

    LOGI("OpenSL ES engine and output mix initialized successfully");
    return true;
}

void OpenSLESPlayer::shutdown() {
    stop();
    destroyPlayer();
    mOnBufferConsumed = nullptr;

    if (mOutputMixObject) {
        (*mOutputMixObject)->Destroy(mOutputMixObject);
        mOutputMixObject = nullptr;
    }

    if (mEngineObject) {
        (*mEngineObject)->Destroy(mEngineObject);
        mEngineObject = nullptr;
        mEngine = nullptr;
    }
    LOGI("OpenSL ES engine and output mix destroyed");
}

void OpenSLESPlayer::destroyPlayer() {
    mIsPlaying.store(false, std::memory_order_release);

    if (mBufferQueue) {
        (*mBufferQueue)->RegisterCallback(mBufferQueue, nullptr, nullptr);
        (*mBufferQueue)->Clear(mBufferQueue);
    }
    if (mPlayerPlay) {
        (*mPlayerPlay)->SetPlayState(mPlayerPlay, SL_PLAYSTATE_STOPPED);
    }
    if (mPlayerObject) {
        (*mPlayerObject)->Destroy(mPlayerObject);
        mPlayerObject = nullptr;
        mPlayerPlay = nullptr;
        mBufferQueue = nullptr;
        mPlayerVolume = nullptr;
    }
}

static SLuint32 getOpenSLSamplingRate(int32_t sampleRate) {
    switch (sampleRate) {
        case 8000:  return SL_SAMPLINGRATE_8;
        case 11025: return SL_SAMPLINGRATE_11_025;
        case 16000: return SL_SAMPLINGRATE_16;
        case 22050: return SL_SAMPLINGRATE_22_05;
        case 24000: return SL_SAMPLINGRATE_24;
        case 32000: return SL_SAMPLINGRATE_32;
        case 44100: return SL_SAMPLINGRATE_44_1;
        case 48000: return SL_SAMPLINGRATE_48;
        case 64000: return SL_SAMPLINGRATE_64;
        case 88200: return SL_SAMPLINGRATE_88_2;
        case 96000: return SL_SAMPLINGRATE_96;
        default:
            return sampleRate * 1000; // OpenSL ES uses milliHertz
    }
}

bool OpenSLESPlayer::configureAudio(int32_t sampleRate, int32_t channelCount) {
    if (!mEngine) {
        if (!init()) return false;
    }

    if (mPlayerObject && mSampleRate == sampleRate && mChannelCount == channelCount) {
        return true;
    }

    destroyPlayer();
    mSampleRate = sampleRate;
    mChannelCount = channelCount;

    // 1. Data Source: Android Simple Buffer Queue
    SLDataLocator_AndroidSimpleBufferQueue loc_bufq = {
        SL_DATALOCATOR_ANDROIDSIMPLEBUFFERQUEUE,
        NUM_QUEUE_BUFFERS
    };

    SLuint32 channelMask = (channelCount == 1) ? SL_SPEAKER_FRONT_CENTER :
                           (SL_SPEAKER_FRONT_LEFT | SL_SPEAKER_FRONT_RIGHT);

    SLDataFormat_PCM format_pcm = {
        SL_DATAFORMAT_PCM,
        static_cast<SLuint32>(channelCount),
        getOpenSLSamplingRate(sampleRate),
        SL_PCMSAMPLEFORMAT_FIXED_16,
        SL_PCMSAMPLEFORMAT_FIXED_16,
        channelMask,
        SL_BYTEORDER_LITTLEENDIAN
    };

    SLDataSource audioSrc = {&loc_bufq, &format_pcm};

    // 2. Data Sink: Output Mix
    SLDataLocator_OutputMix loc_outmix = {SL_DATALOCATOR_OUTPUTMIX, mOutputMixObject};
    SLDataSink audioSnk = {&loc_outmix, nullptr};

    // 3. Create Audio Player
    const SLInterfaceID ids[2] = {SL_IID_ANDROIDSIMPLEBUFFERQUEUE, SL_IID_VOLUME};
    const SLboolean req[2] = {SL_BOOLEAN_TRUE, SL_BOOLEAN_FALSE};

    SLresult result = (*mEngine)->CreateAudioPlayer(mEngine, &mPlayerObject, &audioSrc, &audioSnk, 2, ids, req);
    if (result != SL_RESULT_SUCCESS) {
        LOGE("CreateAudioPlayer failed: %d", result);
        return false;
    }

    result = (*mPlayerObject)->Realize(mPlayerObject, SL_BOOLEAN_FALSE);
    if (result != SL_RESULT_SUCCESS) {
        LOGE("Realize player failed: %d", result);
        destroyPlayer();
        return false;
    }

    result = (*mPlayerObject)->GetInterface(mPlayerObject, SL_IID_PLAY, &mPlayerPlay);
    if (result != SL_RESULT_SUCCESS) {
        LOGE("GetInterface SLPlay failed: %d", result);
        destroyPlayer();
        return false;
    }

    result = (*mPlayerObject)->GetInterface(mPlayerObject, SL_IID_ANDROIDSIMPLEBUFFERQUEUE, &mBufferQueue);
    if (result != SL_RESULT_SUCCESS) {
        LOGE("GetInterface SLBufferQueue failed: %d", result);
        destroyPlayer();
        return false;
    }

    result = (*mPlayerObject)->GetInterface(mPlayerObject, SL_IID_VOLUME, &mPlayerVolume);
    if (result != SL_RESULT_SUCCESS) {
        LOGW("GetInterface SLVolume not available: %d", result);
    }

    // Register callback
    result = (*mBufferQueue)->RegisterCallback(mBufferQueue, bufferQueueCallbackStatic, this);
    if (result != SL_RESULT_SUCCESS) {
        LOGE("RegisterCallback failed: %d", result);
        destroyPlayer();
        return false;
    }

    setVolume(mVolume);
    LOGI("Audio player configured: %d Hz, %d channels", sampleRate, channelCount);
    return true;
}

void OpenSLESPlayer::bufferQueueCallbackStatic(SLAndroidSimpleBufferQueueItf bq, void* context) {
    auto* player = static_cast<OpenSLESPlayer*>(context);
    if (player) {
        player->onBufferQueueCallback(bq);
    }
}

void OpenSLESPlayer::enqueueNextBufferLocked(SLAndroidSimpleBufferQueueItf bq) {
    uint8_t* currentBuffer = mQueueBuffers[mCurrentBufferIndex];
    mCurrentBufferIndex = (mCurrentBufferIndex + 1) % NUM_QUEUE_BUFFERS;

    // Read PCM chunk from ring buffer
    size_t bytesRead = 0;
    if (mRingBuffer) {
        bytesRead = mRingBuffer->read(currentBuffer, QUEUE_BUFFER_SIZE);
    }

    if (bytesRead > 0 && mOnBufferConsumed) {
        mOnBufferConsumed(bytesRead);
    }

    if (bytesRead < QUEUE_BUFFER_SIZE) {
        // Fill remainder with silence to avoid click/pop artifacts on buffer starvation
        std::memset(currentBuffer + bytesRead, 0, QUEUE_BUFFER_SIZE - bytesRead);
    }

    // Process audio DSP equalizer & filter chain
    mEqualizer.process(reinterpret_cast<int16_t*>(currentBuffer),
                       QUEUE_BUFFER_SIZE / sizeof(int16_t),
                       mSampleRate,
                       mChannelCount);

    // Cheap loudness tap for the beat animation: every 4th sample of the processed chunk
    {
        const int16_t* pcm = reinterpret_cast<const int16_t*>(currentBuffer);
        const size_t n = QUEUE_BUFFER_SIZE / sizeof(int16_t);
        float acc = 0.0f;
        size_t count = 0;
        for (size_t i = 0; i < n; i += 4, ++count) {
            const float v = static_cast<float>(pcm[i]) * (1.0f / 32768.0f);
            acc += v * v;
        }
        const float rms = count ? std::sqrt(acc / static_cast<float>(count)) : 0.0f;
        mOutputLevel.store(bytesRead > 0 ? rms : 0.0f, std::memory_order_relaxed);
    }

    (*bq)->Enqueue(bq, currentBuffer, QUEUE_BUFFER_SIZE);
}

void OpenSLESPlayer::onBufferQueueCallback(SLAndroidSimpleBufferQueueItf bq) {
    std::unique_lock<std::mutex> lock(mConsumerMutex, std::try_to_lock);
    if (!lock.owns_lock() || !mIsPlaying.load(std::memory_order_acquire)) {
        return;
    }

    SLAndroidSimpleBufferQueueState state{};
    if ((*bq)->GetState(bq, &state) == SL_RESULT_SUCCESS && state.count >= NUM_QUEUE_BUFFERS) {
        return; // primeQueue() already refilled this slot
    }
    enqueueNextBufferLocked(bq);
}

bool OpenSLESPlayer::play() {
    if (!mPlayerPlay || !mBufferQueue) return false;

    mIsPlaying.store(true, std::memory_order_release);
    primeQueue();

    SLresult result = (*mPlayerPlay)->SetPlayState(mPlayerPlay, SL_PLAYSTATE_PLAYING);
    return result == SL_RESULT_SUCCESS;
}

bool OpenSLESPlayer::pause() {
    std::lock_guard<std::mutex> lock(mConsumerMutex);
    mIsPlaying.store(false, std::memory_order_release);
    if (mPlayerPlay) {
        SLresult result = (*mPlayerPlay)->SetPlayState(mPlayerPlay, SL_PLAYSTATE_PAUSED);
        return result == SL_RESULT_SUCCESS;
    }
    return false;
}

bool OpenSLESPlayer::stop() {
    mIsPlaying.store(false, std::memory_order_release);
    if (mPlayerPlay) {
        (*mPlayerPlay)->SetPlayState(mPlayerPlay, SL_PLAYSTATE_STOPPED);
    }
    flush();
    return true;
}

// Drops queued hardware buffers and everything pending in the ring buffer. The producer must be
// stopped, or be the calling thread.
void OpenSLESPlayer::flush() {
    std::lock_guard<std::mutex> lock(mConsumerMutex);
    if (mBufferQueue) {
        (*mBufferQueue)->Clear(mBufferQueue);
    }
    if (mRingBuffer) {
        mRingBuffer->reset();
    }
    mCurrentBufferIndex = 0;
    mEqualizer.reset();
}

void OpenSLESPlayer::primeQueue() {
    std::lock_guard<std::mutex> lock(mConsumerMutex);
    if (!mPlayerPlay || !mBufferQueue) return;
    if (!mIsPlaying.load(std::memory_order_acquire)) return;

    SLAndroidSimpleBufferQueueState state{};
    SLresult res = (*mBufferQueue)->GetState(mBufferQueue, &state);
    if (res != SL_RESULT_SUCCESS) return;

    const bool wasEmpty = (state.count == 0);
    for (size_t i = state.count; i < NUM_QUEUE_BUFFERS; ++i) {
        enqueueNextBufferLocked(mBufferQueue);
    }
    if (wasEmpty) {
        (*mPlayerPlay)->SetPlayState(mPlayerPlay, SL_PLAYSTATE_PLAYING);
    }
}

void OpenSLESPlayer::setVolume(float linearVolume) {
    mVolume = std::max(0.0f, std::min(1.0f, linearVolume));
    if (!mPlayerVolume) return;

    SLmillibel millibel;
    if (mVolume <= 0.0001f) {
        millibel = SL_MILLIBEL_MIN;
    } else {
        millibel = static_cast<SLmillibel>(2000.0f * std::log10(mVolume));
        if (millibel < SL_MILLIBEL_MIN) millibel = SL_MILLIBEL_MIN;
        if (millibel > 0) millibel = 0;
    }

    (*mPlayerVolume)->SetVolumeLevel(mPlayerVolume, millibel);
}

} // namespace audio
