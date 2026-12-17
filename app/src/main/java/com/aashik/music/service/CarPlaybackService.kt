package com.aashik.music.service

import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.media.MediaBrowserServiceCompat
import com.aashik.music.controller.MusicController
import com.aashik.music.data.MusicDatabase
import com.aashik.music.model.Song
import com.aashik.music.viewmodel.MusicViewModel

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CarPlaybackService : MediaBrowserServiceCompat() {

    private lateinit var mediaSession: MediaSessionCompat
    private var viewModel: MusicViewModel? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val controllerListener: () -> Unit = {
        val currentSong = viewModel?.currentSong?.value ?: MusicController.currentSong
        val isPlaying = viewModel?.isPlaying?.value ?: MusicController.isPlaying
        updateNowPlayingMetadata(currentSong)
        updatePlaybackState(
            if (isPlaying)
                PlaybackStateCompat.STATE_PLAYING
            else
                PlaybackStateCompat.STATE_PAUSED
        )
    }

    companion object {
        private const val ROOT_ID = "root"
        private const val ALL_SONGS_ID = "all_songs"
        var instance: CarPlaybackService? = null
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        mediaSession = MediaSessionCompat(this, "CarPlaybackService").apply {
            setFlags(MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS)
            setCallback(object : MediaSessionCompat.Callback() {
                private fun getActiveVm() = viewModel ?: NotificationPlaybackService.instance?.viewModel

                override fun onPlay() {
                    val vm = getActiveVm()
                    if (vm != null) {
                        vm.resumeMusic()
                    } else {
                        val player = MusicPlayer.getInstance(this@CarPlaybackService)
                        player.resume()
                        MusicController.play(player.currentSongFlow.value)
                    }
                }

                override fun onPause() {
                    val vm = getActiveVm()
                    if (vm != null) {
                        vm.pause()
                    } else {
                        val player = MusicPlayer.getInstance(this@CarPlaybackService)
                        player.pause()
                        MusicController.pause()
                    }
                }

                override fun onSkipToNext() {
                    val vm = getActiveVm()
                    if (vm != null) {
                        vm.playNextSong()
                    } else {
                        MusicPlayer.getInstance(this@CarPlaybackService).playNext()
                    }
                }

                override fun onSkipToPrevious() {
                    val vm = getActiveVm()
                    if (vm != null) {
                        vm.playPreviousSong()
                    } else {
                        MusicPlayer.getInstance(this@CarPlaybackService).playPrevious()
                    }
                }

                override fun onSeekTo(pos: Long) {
                    val vm = getActiveVm()
                    if (vm != null) {
                        vm.seekTo(pos)
                    } else {
                        MusicPlayer.getInstance(this@CarPlaybackService).seekTo(pos)
                    }
                }

                override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                    if (mediaId == null) return
                    serviceScope.launch {
                        val songs = loadSongs()
                        val song = songs.firstOrNull { it.id == mediaId } ?: return@launch
                        val vm = getActiveVm()
                        if (vm != null) {
                            vm.play(song, playlist = songs)
                        } else {
                            NotificationPlaybackService.startService(this@CarPlaybackService)
                            val player = MusicPlayer.getInstance(this@CarPlaybackService)
                            player.setPlaylist(songs, songs.indexOf(song))
                            player.play(song)
                        }
                        MusicController.play(song)
                    }
                }

                override fun onStop() {
                    val player = MusicPlayer.getInstance(this@CarPlaybackService)
                    player.stop()
                    stopSelf()
                }
            })
            isActive = true
        }
        sessionToken = mediaSession.sessionToken

        MusicController.addListener(controllerListener)
    }


    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?
    ): BrowserRoot? {
        return BrowserRoot(ROOT_ID, null)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowserCompat.MediaItem>>
    ) {
        when (parentId) {
            ROOT_ID -> result.sendResult(
                mutableListOf(
                    MediaBrowserCompat.MediaItem(
                        MediaDescriptionCompat.Builder().setMediaId(ALL_SONGS_ID).setTitle("All Songs").build(),
                        MediaBrowserCompat.MediaItem.FLAG_BROWSABLE
                    )
                )
            )
            ALL_SONGS_ID -> {
                result.detach()
                serviceScope.launch {
                    val songs = loadSongs()
                    val items = ArrayList<MediaBrowserCompat.MediaItem>(songs.size)
                    for (song in songs) {
                        items.add(
                            MediaBrowserCompat.MediaItem(
                                MediaDescriptionCompat.Builder()
                                    .setMediaId(song.id)
                                    .setTitle(song.title)
                                    .setSubtitle(song.artist)
                                    .build(),
                                MediaBrowserCompat.MediaItem.FLAG_PLAYABLE
                            )
                        )
                    }
                    result.sendResult(items)
                }
            }
            else -> result.sendResult(mutableListOf())
        }
    }

    private suspend fun loadSongs(): List<Song> = withContext(Dispatchers.IO) {
        try {
            MusicDatabase.getDatabase(this@CarPlaybackService).songDao().getAllSongs().filter { !it.isStream() }
        } catch (e: Exception) {
            android.util.Log.w("CarPlaybackService", "Could not read library: ${e.message}")
            emptyList()
        }
    }

    fun setViewModel(vm: MusicViewModel) {
        this.viewModel = vm
        updateNowPlayingMetadata(vm.currentSong.value)
        updatePlaybackState(
            if (vm.isPlaying.value)
                PlaybackStateCompat.STATE_PLAYING
            else
                PlaybackStateCompat.STATE_PAUSED
        )
    }

    private fun updateNowPlayingMetadata(song: Song?) {
        song ?: return
        mediaSession.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, song.title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, song.artist)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, if (song.duration > 0) song.duration else -1L)
                .build()
        )
    }

    private fun updatePlaybackState(state: Int) {
        val player = MusicPlayer.getInstance(this)
        val pos = player.positionFlow.value
        val speed = if (state == PlaybackStateCompat.STATE_PLAYING) 1f else 0f
        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                            PlaybackStateCompat.ACTION_PAUSE or
                            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                            PlaybackStateCompat.ACTION_SEEK_TO or
                            PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or
                            PlaybackStateCompat.ACTION_STOP
                )
                .setState(state, pos.coerceAtLeast(0L), speed, android.os.SystemClock.elapsedRealtime())
                .build()
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        MusicController.removeListener(controllerListener)
        serviceScope.cancel()
        instance = null
        viewModel = null
        mediaSession.release()
    }
}
