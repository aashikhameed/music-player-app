package com.aashik.music.desktop.audio

import com.aashik.music.desktop.model.DesktopSong
import javafx.application.Platform
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.util.Duration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/** The on-screen video player while it replaces the audio. */
interface VideoControl {
    fun setPlaying(playing: Boolean)
    fun seekTo(positionMs: Long)
    fun setVolume(volume: Float)
}

object DesktopAudioPlayer {
    private var video: VideoControl? = null
    /** True while the video screen is open: new tracks wait for their video instead of starting the audio. */
    var holdForVideo = false

    private val _playCount = MutableStateFlow(0)
    /** Goes up on every [play], so a repeated track reloads its video too. */
    val playCount: StateFlow<Int> = _playCount.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _volume = MutableStateFlow(0.85f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private var onTrackFinishedCallback: (() -> Unit)? = null

    private var javaFxStarted = false

    /** Started lazily on first playback so the UI (and off-screen snapshots) never need a display. */
    private fun ensureJavaFx() {
        if (javaFxStarted) return
        javaFxStarted = true
        try {
            Platform.startup {}
        } catch (_: IllegalStateException) {
            // JavaFX toolkit already initialized
        } catch (e: Throwable) {
            println("[DesktopAudio] JavaFX toolkit startup notice: ${e.message}")
        }
    }

    fun setOnTrackFinished(callback: () -> Unit) {
        onTrackFinishedCallback = callback
    }

    fun play(song: DesktopSong) {
        ensureJavaFx()
        video = null
        _playCount.value++
        try {
            mediaPlayer?.stop()
            mediaPlayer?.dispose()
            mediaPlayer = null
        } catch (_: Exception) {}

        _isPlaying.value = false
        _currentPositionMs.value = 0L
        _durationMs.value = song.duration

        try {
            val uriString = if (song.isStream()) {
                song.path
            } else {
                File(song.path).toURI().toString()
            }

            val media = Media(uriString)
            val player = MediaPlayer(media)
            mediaPlayer = player

            player.volume = _volume.value.toDouble()
            applyEq(player)

            player.setOnReady {
                val total = player.totalDuration
                if (total != null && !total.isUnknown) {
                    _durationMs.value = total.toMillis().toLong()
                }
            }

            player.currentTimeProperty().addListener { _, _, newTime ->
                if (newTime != null && video == null) {
                    _currentPositionMs.value = newTime.toMillis().toLong()
                }
            }

            player.setOnEndOfMedia {
                _isPlaying.value = false
                onTrackFinishedCallback?.invoke()
            }

            player.setOnError {
                println("[DesktopAudio] Playback error: ${player.error?.message}")
                _isPlaying.value = false
            }

            if (!holdForVideo) player.play()
            _isPlaying.value = true
        } catch (e: Exception) {
            println("[DesktopAudio] Failed to play song: ${e.message}")
            _isPlaying.value = false
        }
    }

    fun pause() {
        video?.setPlaying(false) ?: mediaPlayer?.pause()
        _isPlaying.value = false
    }

    fun resume() {
        video?.let {
            it.setPlaying(true)
            _isPlaying.value = true
            return
        }
        mediaPlayer?.let { p ->
            // After the end of media JavaFX ignores play(); restart from the beginning instead.
            val total = p.totalDuration
            if (total != null && !total.isUnknown && p.currentTime.toMillis() >= total.toMillis() - 50) p.seek(Duration.ZERO)
        }
        mediaPlayer?.play()
        _isPlaying.value = true
    }

    fun togglePlayPause() {
        if (_isPlaying.value) pause() else resume()
    }

    fun seekTo(positionMs: Long) {
        video?.let {
            it.seekTo(positionMs)
            _currentPositionMs.value = positionMs
            return
        }
        try {
            mediaPlayer?.seek(Duration.millis(positionMs.toDouble()))
            _currentPositionMs.value = positionMs
        } catch (e: Exception) {
            println("[DesktopAudio] Seek failed: ${e.message}")
        }
    }

    // 10-band equalizer (JavaFX AudioEqualizer: 32 Hz … 16 kHz), applied to the current and every later track.
    private val eqGains = FloatArray(10)
    val eqBandGains: List<Float> get() = eqGains.toList()

    fun setEqBand(index: Int, db: Float) {
        if (index !in eqGains.indices) return
        eqGains[index] = db.coerceIn(-12f, 12f)
        mediaPlayer?.let { applyEq(it) }
    }

    fun resetEq(values: List<Float>) {
        for (i in eqGains.indices) eqGains[i] = values.getOrElse(i) { 0f }.coerceIn(-12f, 12f)
        mediaPlayer?.let { applyEq(it) }
    }

    private fun applyEq(player: MediaPlayer) {
        try {
            val eq = player.audioEqualizer
            eq.isEnabled = true
            eq.bands.forEachIndexed { i, band -> if (i < eqGains.size) band.gain = eqGains[i].toDouble() }
        } catch (_: Throwable) {}
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _volume.value = clamped
        video?.setVolume(clamped)
        mediaPlayer?.volume = clamped.toDouble()
    }

    fun attachVideo(control: VideoControl) {
        mediaPlayer?.pause()
        video = control
    }

    /** Back to audio, continuing from where the video was. */
    fun detachVideo() {
        val wasVideo = video != null
        video = null
        val player = mediaPlayer ?: return
        if (_isPlaying.value) player.play() else player.pause()
        if (wasVideo) seekWhenStarted(player, _currentPositionMs.value)
    }

    /** JavaFX ignores seek() on a player that has never played (a track that began as video), so wait for it. */
    private fun seekWhenStarted(player: MediaPlayer, positionMs: Long) {
        fun seek() {
            val total = player.totalDuration
            // A video can outlast the song's audio; stay short of the end so closing it doesn't skip the track.
            val last = if (total != null && !total.isUnknown) total.toMillis() - 2000 else Double.MAX_VALUE
            player.seek(Duration.millis(minOf(positionMs.toDouble(), last).coerceAtLeast(0.0)))
        }
        val status = player.status
        if (status == MediaPlayer.Status.PLAYING || status == MediaPlayer.Status.PAUSED) return seek()
        player.statusProperty().addListener(object : javafx.beans.value.ChangeListener<MediaPlayer.Status> {
            override fun changed(o: javafx.beans.value.ObservableValue<out MediaPlayer.Status>?, old: MediaPlayer.Status?, new: MediaPlayer.Status?) {
                if (new != MediaPlayer.Status.PLAYING && new != MediaPlayer.Status.PAUSED) return
                player.statusProperty().removeListener(this)
                seek()
            }
        })
    }

    fun onVideoProgress(positionMs: Long, durationMs: Long) {
        if (video == null) return
        _currentPositionMs.value = positionMs
        if (durationMs > 0) _durationMs.value = durationMs
    }

    fun onVideoPlaying(playing: Boolean) {
        if (video != null) _isPlaying.value = playing
    }

    fun onVideoEnded() {
        if (video == null) return
        _isPlaying.value = false
        onTrackFinishedCallback?.invoke()
    }
}
