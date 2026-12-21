package com.aashik.music.viewmodel

import android.Manifest
import android.app.Application
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.provider.MediaStore
import com.aashik.music.controller.MusicController
import com.aashik.music.data.MusicDatabase
import com.aashik.music.model.MusicFolder
import com.aashik.music.model.Song
import com.aashik.music.model.NavigatingTrack
import com.aashik.music.model.PlaybackMode
import com.aashik.music.model.RadioCategory
import com.aashik.music.model.RadioStation
import com.aashik.music.pref.ThemePreference
import com.aashik.music.repository.AudioScanner
import com.aashik.music.service.MusicPlayer
import com.aashik.music.service.OnlineStreamRepository
import com.aashik.music.service.DownloadStatus
import com.aashik.music.service.StreamDownloadManager
import com.aashik.music.service.AppUpdateManager
import com.aashik.music.service.UpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val VIDEO_WATCH_URL = String(java.util.Base64.getDecoder().decode("aHR0cHM6Ly93d3cueW91dHViZS5jb20vd2F0Y2g/dj0="), Charsets.UTF_8)

enum class LibraryTab {
    ALL_SONGS,
    FOLDERS,
    FAVORITES,
    RADIO,
    MORE
}

private const val TAG = "MusicViewModel"
/** Pref key prefix marking songs whose music video is unavailable (not embeddable, removed, wrong region). */
private const val NO_VIDEO_PREFIX = "yt_novid_"
private const val SESSION_SAVE_INTERVAL_MS = 15_000L

/** A song whose file can only be removed after the user approves. Null sender = needs storage permission. */
class DeleteRequest(val song: Song, val intentSender: android.content.IntentSender?)

class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val musicPlayer = MusicPlayer.getInstance(application)

    // Declared first: property initializers below read from it
    private val appPrefs = application.getSharedPreferences("automotive_prefs", Context.MODE_PRIVATE)

    private var refetchJob: Job? = null
    private var loadJob: Job? = null

    // Separate small file: it is rewritten during playback and must stay cheap on eMMC
    private val sessionPrefs = application.getSharedPreferences("playback_session", Context.MODE_PRIVATE)
    private val _isPlaying = MutableStateFlow(musicPlayer.isPlayingFlow.value)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _currentSong = MutableStateFlow<Song?>(musicPlayer.currentSongFlow.value)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val songDao = MusicDatabase.getDatabase(application).songDao()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _loadedCount = MutableStateFlow(0)
    val loadedCount: StateFlow<Int> = _loadedCount

    private val _totalCount = MutableStateFlow(0)
    val totalCount: StateFlow<Int> = _totalCount

    private val _scrollToIndex = MutableStateFlow<Int?>(null)
    val scrollToIndex: StateFlow<Int?> = _scrollToIndex

    private var originalSongs: List<Song> = emptyList()
    private var activePlaylist: List<Song> = musicPlayer.getPlaylist()
    private var activeShuffledSongs: MutableList<Song> = mutableListOf()
    private var shuffledSongs: MutableList<Song> = mutableListOf()
    private val _isShuffleOn = MutableStateFlow(true)
    val isShuffleOn: StateFlow<Boolean> = _isShuffleOn

    // Tab and Folder state
    private val _selectedTab = MutableStateFlow(LibraryTab.ALL_SONGS)
    val selectedTab: StateFlow<LibraryTab> = _selectedTab.asStateFlow()

    private val _selectedFolder = MutableStateFlow<String?>(null)
    val selectedFolder: StateFlow<String?> = _selectedFolder.asStateFlow()

    private val _folders = MutableStateFlow<List<MusicFolder>>(emptyList())
    val folders: StateFlow<List<MusicFolder>> = _folders.asStateFlow()

    val positionFlow: StateFlow<Long> = musicPlayer.positionFlow
    /** Loudness (0..1) of the audio leaving the native engine right now; polled by the beat animation. */
    val durationFlow: StateFlow<Long> = musicPlayer.durationFlow

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val progressFlow: Flow<Float> = combine(
        musicPlayer.positionFlow,
        musicPlayer.durationFlow
    ) { position: Long, duration: Long ->
        if (duration > 0) position.toFloat() / duration else 0f
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentProgressFlow: Flow<Float> = currentSong
        .flatMapLatest { song ->
            if (song == null) flowOf(0f) else progressFlow
        }

    private val themePref = ThemePreference(application)
    private val _themeMode = MutableStateFlow(
        runCatching {
            com.aashik.music.ui.mobile.glass.AppThemeMode.valueOf(
                application.getSharedPreferences("automotive_prefs", Context.MODE_PRIVATE)
                    .getString("theme_mode", null) ?: com.aashik.music.ui.mobile.glass.AppThemeMode.DARK.name
            )
        }.getOrDefault(com.aashik.music.ui.mobile.glass.AppThemeMode.DARK)
    )
    val themeMode: StateFlow<com.aashik.music.ui.mobile.glass.AppThemeMode> = _themeMode.asStateFlow()
    /** The mode the UI paints with: AUTO becomes LIGHT by day (06:00–18:00) or DARK by night, re-checked every minute. */
    val resolvedThemeMode: StateFlow<com.aashik.music.ui.mobile.glass.AppThemeMode> =
        kotlinx.coroutines.flow.combine(
            _themeMode,
            kotlinx.coroutines.flow.flow { while (true) { emit(Unit); kotlinx.coroutines.delay(60_000L) } }
        ) { mode, _ ->
            if (mode != com.aashik.music.ui.mobile.glass.AppThemeMode.AUTO) mode
            else if (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) in 6..17)
                com.aashik.music.ui.mobile.glass.AppThemeMode.LIGHT
            else com.aashik.music.ui.mobile.glass.AppThemeMode.DARK
        }.distinctUntilChanged().stateIn(
            viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), _themeMode.value
        )
    private val _driveSide = MutableStateFlow(
        runCatching {
            com.aashik.music.model.DriveSide.valueOf(
                application.getSharedPreferences("automotive_prefs", Context.MODE_PRIVATE)
                    .getString("drive_side", null) ?: com.aashik.music.model.DriveSide.RIGHT.name
            )
        }.getOrDefault(com.aashik.music.model.DriveSide.RIGHT)
    )
    /** Driver's seat side; the headunit UI mirrors so navigation and controls sit on that side. */
    val driveSide: StateFlow<com.aashik.music.model.DriveSide> = _driveSide.asStateFlow()

    fun setDriveSide(side: com.aashik.music.model.DriveSide) {
        _driveSide.value = side
        appPrefs.edit().putString("drive_side", side.name).apply()
    }

    private val _appOrientation = MutableStateFlow(
        runCatching {
            val saved = appPrefs.getString("app_orientation", null)
            if (saved != null) {
                com.aashik.music.model.AppOrientation.valueOf(saved)
            } else {
                val uiMode = application.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK
                val isTv = uiMode == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION ||
                    application.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
                if (isTv) com.aashik.music.model.AppOrientation.LANDSCAPE else com.aashik.music.model.AppOrientation.AUTO
            }
        }.getOrDefault(com.aashik.music.model.AppOrientation.AUTO)
    )
    val appOrientation: StateFlow<com.aashik.music.model.AppOrientation> = _appOrientation.asStateFlow()

    fun setAppOrientation(orientation: com.aashik.music.model.AppOrientation) {
        _appOrientation.value = orientation
        appPrefs.edit().putString("app_orientation", orientation.name).apply()
    }
    private val _sidebarCollapsed = MutableStateFlow(
        application.getSharedPreferences("automotive_prefs", Context.MODE_PRIVATE).getBoolean("sidebar_collapsed", false)
    )
    /** Tablet / headunit sidebar: true = icons only. Remembered across launches. */
    val sidebarCollapsed: StateFlow<Boolean> = _sidebarCollapsed.asStateFlow()

    fun toggleSidebarCollapsed() {
        _sidebarCollapsed.value = !_sidebarCollapsed.value
        appPrefs.edit().putBoolean("sidebar_collapsed", _sidebarCollapsed.value).apply()
    }
    private val _isDarkTheme = MutableStateFlow(false)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    // Grid columns: defaults to 2 for optimal automotive headunit rendering & large touch targets
    private val _gridColumns = MutableStateFlow(2)
    val gridColumns: StateFlow<Int> = _gridColumns.asStateFlow()

    fun toggleGridColumns() {
        _gridColumns.value = if (_gridColumns.value == 2) 3 else 2
    }

    // ── Equalizer / Audio DSP State (Persisted in SharedPreferences) ──
    private val eqPrefs = application.getSharedPreferences("equalizer_settings", Context.MODE_PRIVATE)

    private val _isEqualizerEnabled = MutableStateFlow(eqPrefs.getBoolean("eq_enabled", true))
    val isEqualizerEnabled: StateFlow<Boolean> = _isEqualizerEnabled.asStateFlow()

    private val _equalizerPreset = MutableStateFlow(eqPrefs.getInt("eq_preset", 1)) // Default: Acoustic Clarity
    val equalizerPreset: StateFlow<Int> = _equalizerPreset.asStateFlow()

    private val _equalizerHpfMode = MutableStateFlow(eqPrefs.getInt("eq_hpf_mode", 2)) // Default: 80Hz Cut
    val equalizerHpfMode: StateFlow<Int> = _equalizerHpfMode.asStateFlow()

    private val _equalizerBands = MutableStateFlow(
        listOf(
            eqPrefs.getFloat("eq_band_0", 0.0f),   // 31 Hz
            eqPrefs.getFloat("eq_band_1", 1.0f),   // 62 Hz
            eqPrefs.getFloat("eq_band_2", -1.0f),  // 125 Hz
            eqPrefs.getFloat("eq_band_3", -4.0f),  // 250 Hz (Mud Cut)
            eqPrefs.getFloat("eq_band_4", -1.0f),  // 500 Hz
            eqPrefs.getFloat("eq_band_5", 1.5f),   // 1 kHz
            eqPrefs.getFloat("eq_band_6", 2.0f),   // 2 kHz
            eqPrefs.getFloat("eq_band_7", 2.5f),   // 4 kHz
            eqPrefs.getFloat("eq_band_8", 3.0f),   // 8 kHz
            eqPrefs.getFloat("eq_band_9", 3.5f)    // 16 kHz
        )
    )
    val equalizerBands: StateFlow<List<Float>> = _equalizerBands.asStateFlow()

    private val _isEqualizerDialogOpen = MutableStateFlow(false)
    val isEqualizerDialogOpen: StateFlow<Boolean> = _isEqualizerDialogOpen.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    // ── Liquid Glass Effect Preferences (Persisted in SharedPreferences) ──
    private val glassPrefs = application.getSharedPreferences("glass_settings", Context.MODE_PRIVATE)

    private val _glassBlurRadius = MutableStateFlow(glassPrefs.getFloat("glass_blur", 8f))
    val glassBlurRadius: StateFlow<Float> = _glassBlurRadius.asStateFlow()

    private val _glassRefractionHeight = MutableStateFlow(glassPrefs.getFloat("glass_refraction_height", 24f))
    val glassRefractionHeight: StateFlow<Float> = _glassRefractionHeight.asStateFlow()

    private val _glassRefractionAmount = MutableStateFlow(glassPrefs.getFloat("glass_refraction_amount", 24f))
    val glassRefractionAmount: StateFlow<Float> = _glassRefractionAmount.asStateFlow()

    private val _glassChromaticAberration = MutableStateFlow(glassPrefs.getBoolean("glass_chromatic", true))
    val glassChromaticAberration: StateFlow<Boolean> = _glassChromaticAberration.asStateFlow()

    private val _glassSurfaceAlpha = MutableStateFlow(glassPrefs.getFloat("glass_surface_alpha", 0.4f))
    val glassSurfaceAlpha: StateFlow<Float> = _glassSurfaceAlpha.asStateFlow()

    private val _isDriveModeOpen = MutableStateFlow(false)
    val isDriveModeOpen: StateFlow<Boolean> = _isDriveModeOpen.asStateFlow()

    private val _isRefetching = MutableStateFlow(false)
    val isRefetching: StateFlow<Boolean> = _isRefetching.asStateFlow()

    private val _refetchStatus = MutableStateFlow<String?>(null)
    val refetchStatus: StateFlow<String?> = _refetchStatus.asStateFlow()

    private val _artworkCacheSize = MutableStateFlow(0L)
    val artworkCacheSize: StateFlow<Long> = _artworkCacheSize.asStateFlow()

    private val _playbackMode = MutableStateFlow(
        try {
            PlaybackMode.valueOf(appPrefs.getString("playback_mode", PlaybackMode.SHUFFLE.name) ?: PlaybackMode.SHUFFLE.name)
        } catch (_: Exception) {
            PlaybackMode.SHUFFLE
        }
    )
    val playbackMode: StateFlow<PlaybackMode> = _playbackMode.asStateFlow()

    // ── Crossfade Duration (Seconds, default 3s) ──
    private val _crossfadeSeconds = MutableStateFlow(appPrefs.getInt("crossfade_seconds", 3))
    val crossfadeSeconds: StateFlow<Int> = _crossfadeSeconds.asStateFlow()

    private val _autoResume = MutableStateFlow(appPrefs.getBoolean("auto_resume", true))
    val autoResume: StateFlow<Boolean> = _autoResume.asStateFlow()

    // ── Auto HUD Mode & Bottom Bar Visibility ──
    private val isAutomotiveDevice = application.packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)
    private val _autoHudEnabled = MutableStateFlow(appPrefs.getBoolean("auto_hud_enabled", isAutomotiveDevice))
    val autoHudEnabled: StateFlow<Boolean> = _autoHudEnabled.asStateFlow()

    // ── Screensavers (car): opened from the HUD icon; the one shown last is remembered ──
    private val _screensaverStyle = MutableStateFlow(
        runCatching {
            com.aashik.music.ui.car.glass.ScreensaverStyle.valueOf(
                appPrefs.getString("screensaver_style", null) ?: com.aashik.music.ui.car.glass.ScreensaverStyle.ANTCLOCK.name
            )
        }.getOrDefault(com.aashik.music.ui.car.glass.ScreensaverStyle.ANTCLOCK)
    )
    val screensaverStyle: StateFlow<com.aashik.music.ui.car.glass.ScreensaverStyle> = _screensaverStyle.asStateFlow()
    fun setScreensaverStyle(style: com.aashik.music.ui.car.glass.ScreensaverStyle) {
        if (_screensaverStyle.value == style) return
        _screensaverStyle.value = style
        appPrefs.edit().putString("screensaver_style", style.name).apply()
    }
    /** Ants per lit cell in the ant clock (1 = few, 2 = fewer, 3 = many). */
    private val _antDensity = MutableStateFlow(appPrefs.getInt("ant_density", 3).coerceIn(1, 3))
    val antDensity: StateFlow<Int> = _antDensity.asStateFlow()
    fun setAntDensity(n: Int) { val v = n.coerceIn(1, 3); _antDensity.value = v; appPrefs.edit().putInt("ant_density", v).apply() }
    private val _isScreensaverPicker = MutableStateFlow(false)
    val isScreensaverPicker: StateFlow<Boolean> = _isScreensaverPicker.asStateFlow()
    fun openScreensaverPicker() { _isScreensaverPicker.value = true }
    fun closeScreensaverPicker() { _isScreensaverPicker.value = false }

    private val _hideBottomBar = MutableStateFlow(appPrefs.getBoolean("hide_bottom_bar", false))
    val hideBottomBar: StateFlow<Boolean> = _hideBottomBar.asStateFlow()

    // Car song lists: album art can be hidden to keep scrolling light on the headunit
    private val _showAlbumArt = MutableStateFlow(appPrefs.getBoolean("car_show_album_art", true))
    val showAlbumArt: StateFlow<Boolean> = _showAlbumArt.asStateFlow()

    // ── Video Playback Toggle & State ──
    private val _playVideoForStreams = MutableStateFlow(appPrefs.getBoolean("play_video_for_streams", false))
    val playVideoForStreams: StateFlow<Boolean> = _playVideoForStreams.asStateFlow()

    private val _maxVideoQuality = MutableStateFlow(appPrefs.getString("max_video_quality", "720p") ?: "720p")
    val maxVideoQuality: StateFlow<String> = _maxVideoQuality.asStateFlow()

    fun setMaxVideoQuality(quality: String) {
        _maxVideoQuality.value = quality
        appPrefs.edit().putString("max_video_quality", quality).apply()
        val wv = attachedVideoWebView?.get()
        if (wv != null) {
            val ytQuality = when (quality) {
                "360p" -> "medium"
                "480p" -> "large"
                "1080p" -> "hd1080"
                else -> "hd720"
            }
            wv.post {
                wv.evaluateJavascript("if (player && typeof player.setPlaybackQuality === 'function') { player.setPlaybackQuality('$ytQuality'); }", null)
            }
        }
    }

    private val _currentVideoId = MutableStateFlow<String?>(null)
    val currentVideoId: StateFlow<String?> = _currentVideoId.asStateFlow()
    private var videoResolverJob: Job? = null
    private var attachedVideoWebView: java.lang.ref.WeakReference<android.webkit.WebView>? = null

    fun attachVideoPlayer(webView: android.webkit.WebView) {
        attachedVideoWebView = java.lang.ref.WeakReference(webView)
        musicPlayer.setAudioSilencedForVideo(true)
    }

    fun detachVideoPlayer(webView: android.webkit.WebView) {
        if (attachedVideoWebView?.get() == webView) {
            attachedVideoWebView = null
            musicPlayer.setAudioSilencedForVideo(false)
        }
    }

    // A torn-down video page can still fire a last "paused"/"ended" event; once detached it must not drive playback
    private fun videoAttached() = attachedVideoWebView?.get() != null

    fun onVideoTelemetry(posMs: Long, durMs: Long) {
        if (!videoAttached()) return
        musicPlayer.updateVideoPlaybackState(_isPlaying.value, posMs, durMs)
    }

    fun onVideoStateChange(isPlaying: Boolean) {
        if (!videoAttached()) return
        _isPlaying.value = isPlaying
        musicPlayer.updateVideoPlaybackState(isPlaying, -1L, -1L)
        if (isPlaying) {
            MusicController.play(currentSong.value)
        } else {
            MusicController.pause()
        }
    }

    fun onVideoEnded() {
        if (!videoAttached()) return
        viewModelScope.launch(Dispatchers.Main) {
            if (_playbackMode.value == PlaybackMode.REPEAT_ONE) {
                _currentSong.value?.let { current ->
                    seekTo(0)
                    play(current, playlist = activePlaylist, isAutoCrossfade = false, direction = 0)
                    MusicController.play(current)
                }
            } else {
                playNextSong(isAutoCrossfade = false)
            }
        }
    }

    fun onVideoError(errorCode: Int) {
        if (!videoAttached()) return
        val song = _currentSong.value
        Log.w(TAG, "Video player error $errorCode for ${song?.title}")
        viewModelScope.launch(Dispatchers.Main) {
            if (song == null || _currentSong.value?.id != song.id) return@launch
            if (song.getVideoStreamId() != null) {
                // A video-only track has nothing else to play
                playNextSong(isAutoCrossfade = false)
            } else {
                // Not embeddable / unavailable: remember it and carry on with the song's own audio
                appPrefs.edit().putBoolean(NO_VIDEO_PREFIX + song.id, true).apply()
                _currentVideoId.value = null
            }
        }
    }

    // ── Favorites State (persisted in SharedPreferences) ──
    private val _favoritePaths = MutableStateFlow<Set<String>>(
        appPrefs.getStringSet("favorite_paths", emptySet())?.toSet() ?: emptySet()
    )
    val favoritePaths: StateFlow<Set<String>> = _favoritePaths.asStateFlow()

    // ── Radio Stations & Community Streams State ──
    private val _radioStations = MutableStateFlow<List<RadioStation>>(RadioStation.CURATED_STATIONS)
    val radioStations: StateFlow<List<RadioStation>> = _radioStations.asStateFlow()

    private val _radioCategories = MutableStateFlow<List<RadioCategory>>(RadioStation.CATEGORIES)
    val radioCategories: StateFlow<List<RadioCategory>> = _radioCategories.asStateFlow()

    val moodCategories: StateFlow<List<RadioCategory>> = MutableStateFlow(RadioStation.MOOD_CATEGORIES).asStateFlow()
    val genreCategories: StateFlow<List<RadioCategory>> = MutableStateFlow(RadioStation.GENRE_CATEGORIES).asStateFlow()

    private val _selectedRadioCategory = MutableStateFlow<RadioCategory?>(null)
    val selectedRadioCategory: StateFlow<RadioCategory?> = _selectedRadioCategory.asStateFlow()

    private val _categorySongs = MutableStateFlow<List<Song>>(emptyList())
    val categorySongs: StateFlow<List<Song>> = _categorySongs.asStateFlow()

    private val _exploreCategoryDetails = MutableStateFlow<com.aashik.music.service.ExploreCategoryDetails?>(null)
    val exploreCategoryDetails: StateFlow<com.aashik.music.service.ExploreCategoryDetails?> = _exploreCategoryDetails.asStateFlow()

    private val _isLoadingCategorySongs = MutableStateFlow(false)
    val isLoadingCategorySongs: StateFlow<Boolean> = _isLoadingCategorySongs.asStateFlow()

    private var categorySearchJob: Job? = null

    private val _favoriteStationIds = MutableStateFlow<Set<String>>(
        appPrefs.getStringSet("radio_favorite_ids", emptySet())?.toSet() ?: emptySet()
    )
    val favoriteStationIds: StateFlow<Set<String>> = _favoriteStationIds.asStateFlow()

    private val _favoriteCategoryIds = MutableStateFlow<Set<String>>(
        appPrefs.getStringSet("radio_favorite_category_ids", emptySet())?.toSet() ?: emptySet()
    )
    val favoriteCategoryIds: StateFlow<Set<String>> = _favoriteCategoryIds.asStateFlow()

    private val _selectedRadioGenre = MutableStateFlow("All")
    val selectedRadioGenre: StateFlow<String> = _selectedRadioGenre.asStateFlow()

    // ── Unified Global Search State ──
    private val _searchSongs = MutableStateFlow<List<Song>>(emptyList())
    val searchSongs: StateFlow<List<Song>> = _searchSongs.asStateFlow()

    private val _searchStations = MutableStateFlow<List<RadioStation>>(emptyList())
    val searchStations: StateFlow<List<RadioStation>> = _searchStations.asStateFlow()

    private val _onlineSearchSongs = MutableStateFlow<List<Song>>(emptyList())
    val onlineSearchSongs: StateFlow<List<Song>> = _onlineSearchSongs.asStateFlow()

    private val _isSearchingOnline = MutableStateFlow(false)
    val isSearchingOnline: StateFlow<Boolean> = _isSearchingOnline.asStateFlow()

    private val _isRadioLoading = MutableStateFlow(false)
    val isRadioLoading: StateFlow<Boolean> = _isRadioLoading.asStateFlow()

    val isTrackBuffering: StateFlow<Boolean> = musicPlayer.isTrackBufferingFlow

    val isPlayerLoading: StateFlow<Boolean> = combine(
        musicPlayer.isTrackBufferingFlow,
        _isRadioLoading
    ) { isBuffering, isRadio ->
        isBuffering || isRadio
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _activeRadioStationName = MutableStateFlow<String?>(musicPlayer.activeRadioStationName)
    val activeRadioStationName: StateFlow<String?> = _activeRadioStationName.asStateFlow()

    private var onlineSearchJob: Job? = null
    private var radioJob: Job? = null

    // ── Automotive Time Alignment & Bass Normalizer (Automotive DSP) ──
    private val _timeAlignmentMode = MutableStateFlow(eqPrefs.getInt("time_alignment_mode", 0)) // 0: Center, 1: RHD, 2: LHD
    val timeAlignmentMode: StateFlow<Int> = _timeAlignmentMode.asStateFlow()

    private val _bassNormalizerMode = MutableStateFlow(eqPrefs.getInt("bass_normalizer_mode", 0)) // 0: Off, 1: Mild, 2: Deep
    val bassNormalizerMode: StateFlow<Int> = _bassNormalizerMode.asStateFlow()

    private val _virtualSurroundMode = MutableStateFlow(eqPrefs.getInt("virtual_surround_mode", 0)) // 0: Off, 1: Cabin, 2: Wide
    val virtualSurroundMode: StateFlow<Int> = _virtualSurroundMode.asStateFlow()

    // ── SCVC (Speed-Compensated Volume Control) ──
    private val _scvcMode = MutableStateFlow(appPrefs.getInt("scvc_mode", 0)) // 0: Off, 1: Mild, 2: Moderate, 3: Dynamic
    val scvcMode: StateFlow<Int> = _scvcMode.asStateFlow()

    private val _currentSpeedKmh = MutableStateFlow(0f)
    val currentSpeedKmh: StateFlow<Float> = _currentSpeedKmh.asStateFlow()

    private val _scvcGainDb = MutableStateFlow(0f)
    val scvcGainDb: StateFlow<Float> = _scvcGainDb.asStateFlow()

    private val _testSpeedSimulation = MutableStateFlow(false)
    val testSpeedSimulation: StateFlow<Boolean> = _testSpeedSimulation.asStateFlow()

    private val _testSpeedKmh = MutableStateFlow(60f)
    val testSpeedKmh: StateFlow<Float> = _testSpeedKmh.asStateFlow()

    // ── 4-Way Balance & Fader (Cabin Acoustic Grid) ──
    private val _balance = MutableStateFlow(eqPrefs.getFloat("eq_balance", 0.0f)) // -1.0 (Left) to +1.0 (Right)
    val balance: StateFlow<Float> = _balance.asStateFlow()

    private val _fader = MutableStateFlow(eqPrefs.getFloat("eq_fader", 0.0f)) // -1.0 (Rear) to +1.0 (Front)
    val fader: StateFlow<Float> = _fader.asStateFlow()

    // ── Play Queue & "Play Next" State ──
    private val _userQueue = MutableStateFlow<List<Song>>(musicPlayer.userQueue)
    val userQueue: StateFlow<List<Song>> = _userQueue.asStateFlow()

    // ── Track Playback History for Previous Navigation ──
    private val playedHistory = ArrayDeque<Song>(50)

    private fun addToPlayedHistory(song: Song) {
        if (playedHistory.isNotEmpty() && playedHistory.last().id == song.id) return
        if (playedHistory.size >= 50) {
            playedHistory.removeFirstOrNull()
        }
        playedHistory.add(song)
    }

    private val _isQueueOpen = MutableStateFlow(false)
    val isQueueOpen: StateFlow<Boolean> = _isQueueOpen.asStateFlow()

    // ── Navigation Transition Direction (1 = Next/Forward, -1 = Prev/Backward) ──
    private var transitionSeq: Long = 0L
    private val _navigationDirection = MutableStateFlow(1)
    val navigationDirection: StateFlow<Int> = _navigationDirection.asStateFlow()

    private val _navigatingTrack = MutableStateFlow(NavigatingTrack(song = null, direction = 1, transitionId = 0L))
    val navigatingTrack: StateFlow<NavigatingTrack> = _navigatingTrack.asStateFlow()

    // ── Sleep Timer / Battery Saver (Minutes) ──
    private val _sleepTimerMinutes = MutableStateFlow(0)
    val sleepTimerMinutes: StateFlow<Int> = _sleepTimerMinutes.asStateFlow()

    private val _sleepTimerRemainingSec = MutableStateFlow(0)
    val sleepTimerRemainingSec: StateFlow<Int> = _sleepTimerRemainingSec.asStateFlow()

    private var sleepTimerJob: Job? = null
    private var completionHandler: ((Boolean) -> Unit)? = null
    private var usbReceiver: android.content.BroadcastReceiver? = null
    private var locationManager: LocationManager? = null
    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!_testSpeedSimulation.value) {
                val speed = if (location.hasSpeed()) (location.speed * 3.6f) else 0f
                applySpeedUpdate(speed)
            }
        }
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    // ── Auto-Download Listened Tracks Setting ──
    private val _autoDownloadStreamTracks = MutableStateFlow(
        appPrefs.getBoolean("auto_download_streams", false)
    )
    val autoDownloadStreamTracks: StateFlow<Boolean> = _autoDownloadStreamTracks.asStateFlow()
    private val autoDownloadedSongIds = java.util.Collections.synchronizedSet(HashSet<String>())

    // ── Synchronized Lyrics State ──
    private var lyricsJob: Job? = null
    private val _currentLyrics = MutableStateFlow<List<com.aashik.music.service.LyricLine>>(emptyList())
    val currentLyrics: StateFlow<List<com.aashik.music.service.LyricLine>> = _currentLyrics.asStateFlow()
    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    init {
        _isShuffleOn.value = (_playbackMode.value == PlaybackMode.SHUFFLE)
        com.aashik.music.service.LyricsRepository.init(application.applicationContext)

        // ── Restore live background playback session if actively playing ──
        val liveSong = musicPlayer.currentSongFlow.value
        if (liveSong != null) {
            _currentSong.value = liveSong
            _navigatingTrack.value = NavigatingTrack(song = liveSong, direction = 1, transitionId = ++transitionSeq)
            if (musicPlayer.isPlayingFlow.value) {
                _isPlaying.value = true
                _isDriveModeOpen.value = true
            }
        }
        if (musicPlayer.userQueue.isNotEmpty()) {
            _userQueue.value = musicPlayer.userQueue
        }
        if (musicPlayer.getPlaylist().isNotEmpty()) {
            activePlaylist = musicPlayer.getPlaylist()
        }
        if (musicPlayer.activeRadioStationName != null) {
            _activeRadioStationName.value = musicPlayer.activeRadioStationName
        }

        // Keep musicPlayer's persistent session cache in sync
        viewModelScope.launch {
            _userQueue.collect { q ->
                musicPlayer.userQueue = q
            }
        }
        viewModelScope.launch {
            _activeRadioStationName.collect { name ->
                musicPlayer.activeRadioStationName = name
            }
        }

        viewModelScope.launch {
            // Keep the legacy dark flag following the mode actually shown (matters for AUTO)
            resolvedThemeMode.collect { themePref.setDarkMode(it != com.aashik.music.ui.mobile.glass.AppThemeMode.LIGHT) }
        }
        viewModelScope.launch {
            themePref.isDarkMode.collect {
                _isDarkTheme.value = it
            }
        }

        viewModelScope.launch {
            musicPlayer.isPlayingFlow.collect {
                _isPlaying.value = it
            }
        }
        viewModelScope.launch {
            musicPlayer.currentSongFlow.collect { song ->
                if (song != null) {
                    _currentSong.value = song
                }
            }
        }
        viewModelScope.launch {
            _currentSong.collect { song ->
                resolveVideoForSong(song)
                fetchLyricsForSong(song)
            }
        }

        viewModelScope.launch {
            positionFlow.collect { posMs ->
                if (_autoDownloadStreamTracks.value && posMs >= 60_000L) {
                    val song = _currentSong.value
                    if (song != null && song.isStream() && !isSongDownloaded(song)) {
                        if (autoDownloadedSongIds.add(song.id)) {
                            Log.d(TAG, "Auto-downloading stream song after 1 min playback: ${song.title} (${song.id})")
                            downloadSong(song)
                        }
                    }
                }
            }
        }

        val onTrackCompletion: (Boolean) -> Unit = { isAutoCrossfade ->
            if (_playbackMode.value == PlaybackMode.REPEAT_ONE) {
                _currentSong.value?.let { current ->
                    play(current, playlist = activePlaylist, isAutoCrossfade = isAutoCrossfade, direction = 0)
                    MusicController.play(current)
                }
            } else if (!musicPlayer.hasNextTrack()) {
                // End of a sequential playlist with repeat off
                pause()
                seekTo(0)
            } else {
                playNextSong(isAutoCrossfade = isAutoCrossfade)
            }
        }
        completionHandler = onTrackCompletion
        musicPlayer.onCompletion = onTrackCompletion

        viewModelScope.launch {
            _playbackMode.collect { mode ->
                musicPlayer.stopAtQueueEnd = (mode == PlaybackMode.QUEUE)
                musicPlayer.setRepeatMode(if (mode == PlaybackMode.REPEAT_ONE) 2 else 0)
            }
        }
        viewModelScope.launch {
            var lastSaved = 0L
            positionFlow.collect { pos ->
                if (musicPlayer.currentSongFlow.value != null && kotlin.math.abs(pos - lastSaved) >= SESSION_SAVE_INTERVAL_MS) {
                    lastSaved = pos
                    savePlaybackPosition(pos)
                }
            }
        }

        viewModelScope.launch {
            if (musicPlayer.currentSongFlow.value == null && _currentSong.value == null) {
                val saved = if (_autoResume.value) readLastPlayed() else null
                if (saved != null) {
                    musicPlayer.setIdlePosition(sessionPrefs.getLong("position", 0L), saved.duration)
                    _currentSong.value = saved
                    _navigatingTrack.value = NavigatingTrack(song = saved, direction = 1, transitionId = ++transitionSeq)
                }
            }
            loadSongs()
        }

        updateArtworkCacheSize()

        // Initialize Native C++ Audio Equalizer DSP
        val initialEnabled = _isEqualizerEnabled.value
        val initialPreset = _equalizerPreset.value
        val initialHpf = _equalizerHpfMode.value
        val initialBands = _equalizerBands.value
        musicPlayer.setEqualizerEnabled(initialEnabled)
        musicPlayer.setEqualizerPreset(initialPreset)
        musicPlayer.setEqualizerHpfMode(initialHpf)
        if (initialPreset == com.aashik.music.model.EqualizerPresetRegistry.PRESET_CUSTOM) {
            initialBands.forEachIndexed { index, gain ->
                musicPlayer.setEqualizerBandGain(index, gain)
            }
        }

        // Initialize Time Alignment and Bass Normalizer in Native Audio Core
        musicPlayer.setTimeAlignment(_timeAlignmentMode.value)
        musicPlayer.setBassNormalizer(_bassNormalizerMode.value)
        musicPlayer.setVirtualSurroundMode(_virtualSurroundMode.value)

        // Initialize Crossfade
        musicPlayer.setCrossfadeSeconds(_crossfadeSeconds.value)

        // Initialize 4-Way Balance & Fader in Native Audio Core
        musicPlayer.setBalance(_balance.value)
        musicPlayer.setFader(_fader.value)

        // Initialize SCVC
        setupLocationUpdates()
        val initialEffectiveSpeed = if (_testSpeedSimulation.value) _testSpeedKmh.value else _currentSpeedKmh.value
        applySpeedUpdate(initialEffectiveSpeed)

        // ── Auto-scan on USB Flash Drive insertion ──
        try {
            val receiver = object : android.content.BroadcastReceiver() {
                override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
                    refetchSongs()
                }
            }
            usbReceiver = receiver
            val filter = android.content.IntentFilter().apply {
                addAction(android.content.Intent.ACTION_MEDIA_MOUNTED)
                addAction(android.content.Intent.ACTION_MEDIA_UNMOUNTED)
                addAction(android.content.Intent.ACTION_MEDIA_EJECT)
                addDataScheme("file")
            }
            application.registerReceiver(receiver, filter)
        } catch (_: Exception) {}

        // Initialize Offline Stream Download Engine
        StreamDownloadManager.init(application, songDao)

        // Silent background check for updates on startup
        viewModelScope.launch {
            kotlinx.coroutines.delay(3000)
            AppUpdateManager.checkForUpdates(application, silent = true)
        }
    }

    fun setupLocationUpdates() {
        val app = getApplication<Application>()
        if (locationManager == null) {
            locationManager = app.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        }
        val lm = locationManager ?: return
        val hasFine = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return

        try {
            lm.removeUpdates(locationListener)
            if (_scvcMode.value > 0) {
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1.0f, locationListener)
                }
                if (lm.isProviderEnabled(LocationManager.PASSIVE_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.PASSIVE_PROVIDER, 1000L, 1.0f, locationListener)
                }
            }
        } catch (_: Exception) {}
    }

    private fun applySpeedUpdate(speedKmh: Float) {
        val clampedSpeed = speedKmh.coerceAtLeast(0f)
        _currentSpeedKmh.value = clampedSpeed
        musicPlayer.setSpeedCompensation(clampedSpeed, _scvcMode.value)
        _scvcGainDb.value = musicPlayer.getSpeedCompensationDb()
    }

    fun setScvcMode(mode: Int) {
        _scvcMode.value = mode
        appPrefs.edit().putInt("scvc_mode", mode).apply()
        setupLocationUpdates()
        val effectiveSpeed = if (_testSpeedSimulation.value) _testSpeedKmh.value else _currentSpeedKmh.value
        applySpeedUpdate(effectiveSpeed)
    }

    fun setTestSpeedSimulation(enabled: Boolean) {
        _testSpeedSimulation.value = enabled
        val speed = if (enabled) _testSpeedKmh.value else _currentSpeedKmh.value
        applySpeedUpdate(speed)
    }

    fun setTestSpeedKmh(speed: Float) {
        _testSpeedKmh.value = speed
        if (_testSpeedSimulation.value) {
            applySpeedUpdate(speed)
        }
    }

    // ── Balance & Fader ──
    fun setBalance(bal: Float) {
        val clamped = bal.coerceIn(-1.0f, 1.0f)
        _balance.value = clamped
        musicPlayer.setBalance(clamped)
        eqPrefs.edit().putFloat("eq_balance", clamped).apply()
    }

    fun setFader(fad: Float) {
        val clamped = fad.coerceIn(-1.0f, 1.0f)
        _fader.value = clamped
        musicPlayer.setFader(clamped)
        eqPrefs.edit().putFloat("eq_fader", clamped).apply()
    }

    fun resetBalanceFader() {
        setBalance(0.0f)
        setFader(0.0f)
    }

    fun setAcousticFocus(bal: Float, fad: Float) {
        setBalance(bal)
        setFader(fad)
    }

    // ── Play Queue & "Play Next" ──
    fun openQueue() { _isQueueOpen.value = true }
    fun closeQueue() { _isQueueOpen.value = false }
    fun toggleQueue() { _isQueueOpen.value = !_isQueueOpen.value }

    fun playNext(song: Song) {
        val current = _userQueue.value.toMutableList()
        current.removeAll { it.id == song.id }
        current.add(0, song)
        _userQueue.value = current
    }

    fun addToQueue(song: Song) {
        val current = _userQueue.value.toMutableList()
        current.removeAll { it.id == song.id }
        current.add(song)
        _userQueue.value = current
    }

    fun playFromQueue(index: Int) {
        val q = _userQueue.value
        if (index !in q.indices) return
        val selectedSong = q[index]
        val isLast = (index == q.lastIndex)
        // Remove selected item and all items before it
        _userQueue.value = q.drop(index + 1)
        play(selectedSong, direction = 1)
        if (isLast && selectedSong.isStream()) {
            startRadioForSong(selectedSong)
        }
    }

    fun removeFromQueue(index: Int) {
        val current = _userQueue.value.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _userQueue.value = current
        }
    }

    fun clearQueue() {
        _userQueue.value = emptyList()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val list = _userQueue.value.toMutableList()
        if (fromIndex in list.indices && toIndex in list.indices && fromIndex != toIndex) {
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            _userQueue.value = list
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        _isEqualizerEnabled.value = enabled
        musicPlayer.setEqualizerEnabled(enabled)
        eqPrefs.edit().putBoolean("eq_enabled", enabled).apply()
    }

    fun setEqualizerPreset(preset: Int) {
        _equalizerPreset.value = preset
        musicPlayer.setEqualizerPreset(preset)
        val def = com.aashik.music.model.EqualizerPresetRegistry.PRESET_DEFINITIONS.getOrNull(preset)
        if (def != null) {
            _equalizerHpfMode.value = def.hpfMode
            _equalizerBands.value = def.bandGains
        }
        val editor = eqPrefs.edit()
            .putInt("eq_preset", preset)
            .putInt("eq_hpf_mode", _equalizerHpfMode.value)
        _equalizerBands.value.forEachIndexed { i, gain ->
            editor.putFloat("eq_band_$i", gain)
        }
        editor.apply()
    }

    fun cycleEqualizerPreset() {
        val count = com.aashik.music.model.EqualizerPresetRegistry.PRESET_DEFINITIONS.size
        val next = (_equalizerPreset.value + 1) % count
        setEqualizerPreset(next)
    }

    fun setEqualizerBandGain(bandIndex: Int, gainDb: Float) {
        val current = _equalizerBands.value.toMutableList()
        if (bandIndex in current.indices) {
            current[bandIndex] = gainDb
            _equalizerBands.value = current
            _equalizerPreset.value = com.aashik.music.model.EqualizerPresetRegistry.PRESET_CUSTOM
            musicPlayer.setEqualizerBandGain(bandIndex, gainDb)
            eqPrefs.edit()
                .putInt("eq_preset", com.aashik.music.model.EqualizerPresetRegistry.PRESET_CUSTOM)
                .putFloat("eq_band_$bandIndex", gainDb)
                .apply()
        }
    }

    fun setEqualizerHpfMode(mode: Int) {
        _equalizerHpfMode.value = mode
        musicPlayer.setEqualizerHpfMode(mode)
        eqPrefs.edit().putInt("eq_hpf_mode", mode).apply()
    }

    fun openEqualizerDialog() {
        _isEqualizerDialogOpen.value = true
    }

    fun closeEqualizerDialog() {
        _isEqualizerDialogOpen.value = false
    }

    fun toggleEqualizerDialog() {
        _isEqualizerDialogOpen.value = !_isEqualizerDialogOpen.value
    }

    private val _isEqualizerOpen = MutableStateFlow(false)
    val isEqualizerOpen: StateFlow<Boolean> = _isEqualizerOpen.asStateFlow()

    fun openEqualizer() {
        _isEqualizerOpen.value = true
    }

    fun closeEqualizer() {
        _isEqualizerOpen.value = false
    }

    fun toggleEqualizer() {
        _isEqualizerOpen.value = !_isEqualizerOpen.value
    }

    fun syncFromActivePlayer(
        currentSong: Song,
        isPlaying: Boolean,
        playlist: List<Song>,
        userQueue: List<Song>,
        activeRadioStation: String?
    ) {
        _currentSong.value = currentSong
        _isPlaying.value = isPlaying
        if (playlist.isNotEmpty()) {
            activePlaylist = playlist
        }
        if (userQueue.isNotEmpty()) {
            _userQueue.value = userQueue
        }
        if (activeRadioStation != null) {
            _activeRadioStationName.value = activeRadioStation
        }
        _navigatingTrack.value = NavigatingTrack(song = currentSong, direction = 1, transitionId = ++transitionSeq)
        if (isPlaying) {
            _isDriveModeOpen.value = true
        }
    }

    fun getNextSong(): Song? {
        val queued = _userQueue.value.firstOrNull()
        if (queued != null) return queued
        val currentPlaylist = if (activePlaylist.isNotEmpty()) activePlaylist else musicPlayer.getPlaylist().ifEmpty { _songs.value.ifEmpty { originalSongs } }
        val list = if (_isShuffleOn.value) {
            if (activeShuffledSongs.isNotEmpty()) activeShuffledSongs else currentPlaylist
        } else {
            currentPlaylist
        }
        if (list.isEmpty()) return null
        val curId = _currentSong.value?.id ?: return list.firstOrNull()
        val index = list.indexOfFirst { it.id == curId }
        return if (index in 0 until list.lastIndex) {
            list[index + 1]
        } else {
            list.firstOrNull()
        }
    }

    fun getUpcomingSongs(limit: Int = 15): List<Song> {
        val userQ = _userQueue.value
        val result = ArrayList<Song>(limit)
        result.addAll(userQ.take(limit))
        if (result.size >= limit) return result

        val currentPlaylist = if (activePlaylist.isNotEmpty()) activePlaylist else musicPlayer.getPlaylist().ifEmpty { _songs.value.ifEmpty { originalSongs } }
        val list = if (_isShuffleOn.value) {
            if (activeShuffledSongs.isNotEmpty()) activeShuffledSongs else currentPlaylist
        } else {
            currentPlaylist
        }
        if (list.isEmpty()) return result
        val curId = _currentSong.value?.id ?: return (result + list).take(limit)
        val index = list.indexOfFirst { it.id == curId }
        val startIndex = if (index != -1) index + 1 else 0
        for (i in startIndex until list.size) {
            val s = list[i]
            if (result.none { it.id == s.id }) {
                result.add(s)
            }
            if (result.size >= limit) break
        }
        return result
    }

    fun openSettings() {
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun toggleSettings() {
        _isSettingsOpen.value = !_isSettingsOpen.value
    }

    // ── Liquid Glass Effect Controls ──
    fun updateGlassBlur(value: Float) {
        val clamped = value.coerceIn(0f, 32f)
        _glassBlurRadius.value = clamped
        glassPrefs.edit().putFloat("glass_blur", clamped).apply()
    }

    fun updateGlassRefractionHeight(value: Float) {
        val clamped = value.coerceIn(0f, 32f)
        _glassRefractionHeight.value = clamped
        glassPrefs.edit().putFloat("glass_refraction_height", clamped).apply()
    }

    fun updateGlassRefractionAmount(value: Float) {
        val clamped = value.coerceIn(0f, 48f)
        _glassRefractionAmount.value = clamped
        glassPrefs.edit().putFloat("glass_refraction_amount", clamped).apply()
    }

    fun updateGlassChromaticAberration(enabled: Boolean) {
        _glassChromaticAberration.value = enabled
        glassPrefs.edit().putBoolean("glass_chromatic", enabled).apply()
    }

    fun updateGlassSurfaceAlpha(value: Float) {
        val clamped = value.coerceIn(0.05f, 0.95f)
        _glassSurfaceAlpha.value = clamped
        glassPrefs.edit().putFloat("glass_surface_alpha", clamped).apply()
    }

    fun resetGlassSettings() {
        // Catalog (AndroidLiquidGlass) values — the "Default" glass style.
        updateGlassBlur(8f)
        updateGlassRefractionHeight(24f)
        updateGlassRefractionAmount(24f)
        updateGlassChromaticAberration(true)
        updateGlassSurfaceAlpha(0.4f)
    }

    fun setGlassPreset(blur: Float, height: Float, amount: Float, chromatic: Boolean, alpha: Float) {
        updateGlassBlur(blur)
        updateGlassRefractionHeight(height)
        updateGlassRefractionAmount(amount)
        updateGlassChromaticAberration(chromatic)
        updateGlassSurfaceAlpha(alpha)
    }

    fun openDriveMode() {
        _isDriveModeOpen.value = true
    }

    fun closeDriveMode() {
        _isDriveModeOpen.value = false
    }

    fun toggleDriveMode() {
        _isDriveModeOpen.value = !_isDriveModeOpen.value
    }

    fun toggleFavorite(path: String) {
        val current = _favoritePaths.value.toMutableSet()
        if (current.contains(path)) {
            current.remove(path)
        } else {
            current.add(path)
        }
        _favoritePaths.value = current
        appPrefs.edit().putStringSet("favorite_paths", current).apply()
        if (_selectedTab.value == LibraryTab.FAVORITES) {
            viewModelScope.launch(Dispatchers.Default) { applySearchFilter(_searchQuery.value) }
        }
    }

    fun isFavorite(path: String): Boolean = _favoritePaths.value.contains(path)

    fun setTimeAlignment(mode: Int) {
        _timeAlignmentMode.value = mode
        eqPrefs.edit().putInt("time_alignment_mode", mode).apply()
        musicPlayer.setTimeAlignment(mode)
    }

    fun setBassNormalizer(mode: Int) {
        _bassNormalizerMode.value = mode
        eqPrefs.edit().putInt("bass_normalizer_mode", mode).apply()
        musicPlayer.setBassNormalizer(mode)
    }

    fun setVirtualSurroundMode(mode: Int) {
        _virtualSurroundMode.value = mode
        eqPrefs.edit().putInt("virtual_surround_mode", mode).apply()
        musicPlayer.setVirtualSurroundMode(mode)
    }

    fun skipForward10s() {
        val curPos = positionFlow.value
        val dur = durationFlow.value.coerceAtLeast(1L)
        seekTo((curPos + 10_000L).coerceAtMost(dur))
    }

    fun skipBackward10s() {
        val curPos = positionFlow.value
        seekTo((curPos - 10_000L).coerceAtLeast(0L))
    }

    fun setSleepTimer(minutes: Int) {
        musicPlayer.cancelSleepPause()
        _sleepTimerMinutes.value = minutes
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _sleepTimerRemainingSec.value = 0
            return
        }
        _sleepTimerRemainingSec.value = minutes * 60
        sleepTimerJob = viewModelScope.launch {
            while (_sleepTimerRemainingSec.value > 0) {
                kotlinx.coroutines.delay(1000)
                _sleepTimerRemainingSec.value -= 1
            }
            musicPlayer.pause()
            _sleepTimerMinutes.value = 0
        }
    }

    fun selectTab(tab: LibraryTab) {
        _selectedTab.value = tab
        when (tab) {
            LibraryTab.ALL_SONGS -> {
                _selectedFolder.value = null
                viewModelScope.launch(Dispatchers.Default) { applySearchFilter(_searchQuery.value) }
            }
            LibraryTab.FAVORITES -> {
                _selectedFolder.value = null
                viewModelScope.launch(Dispatchers.Default) { applySearchFilter(_searchQuery.value) }
            }
            LibraryTab.FOLDERS -> {
                updateFolderList()
                if (_selectedFolder.value != null) {
                    viewModelScope.launch(Dispatchers.Default) { applySearchFilter(_searchQuery.value) }
                }
            }
            LibraryTab.RADIO -> {
                _selectedFolder.value = null
                viewModelScope.launch(Dispatchers.Default) { applySearchFilter(_searchQuery.value) }
            }
            LibraryTab.MORE -> {
                _selectedFolder.value = null
            }
        }
    }

    fun toggleRadioFavorite(stationId: String) {
        val current = _favoriteStationIds.value.toMutableSet()
        if (current.contains(stationId)) {
            current.remove(stationId)
        } else {
            current.add(stationId)
        }
        _favoriteStationIds.value = current
        appPrefs.edit().putStringSet("radio_favorite_ids", current).apply()
    }

    fun isRadioFavorite(stationId: String): Boolean = _favoriteStationIds.value.contains(stationId)

    fun toggleCategoryFavorite(categoryId: String) {
        val current = _favoriteCategoryIds.value.toMutableSet()
        if (current.contains(categoryId)) {
            current.remove(categoryId)
        } else {
            current.add(categoryId)
        }
        _favoriteCategoryIds.value = current
        appPrefs.edit().putStringSet("radio_favorite_category_ids", current).apply()
    }

    fun isCategoryFavorite(categoryId: String): Boolean = _favoriteCategoryIds.value.contains(categoryId)

    fun selectRadioGenre(genre: String) {
        _selectedRadioGenre.value = genre
    }

    fun openRadioCategory(category: RadioCategory) {
        _selectedRadioCategory.value = category
        _categorySongs.value = emptyList()
        _exploreCategoryDetails.value = null
        categorySearchJob?.cancel()
        categorySearchJob = viewModelScope.launch {
            _isLoadingCategorySongs.value = true
            try {
                val details = OnlineStreamRepository.fetchCategoryDetails(category.title, ytParams = category.params)
                _exploreCategoryDetails.value = details
                val finalSongs = if (details.songs.isNotEmpty()) details.songs else OnlineStreamRepository.searchSongs("${category.title} Hits", limit = 15)
                for (s in finalSongs) {
                    OnlineStreamRepository.registerSongGenre(s.id, category.title)
                    OnlineStreamRepository.registerSongGenre(s.path, category.title)
                }
                _categorySongs.value = finalSongs
            } catch (_: Exception) {
                _categorySongs.value = emptyList()
            } finally {
                _isLoadingCategorySongs.value = false
            }
        }
    }

    fun closeRadioCategory() {
        _selectedRadioCategory.value = null
        _categorySongs.value = emptyList()
        _exploreCategoryDetails.value = null
        categorySearchJob?.cancel()
    }

    fun playShelfItem(item: com.aashik.music.service.ExploreShelfItem) {
        categorySearchJob?.cancel()
        categorySearchJob = viewModelScope.launch {
            _isLoadingCategorySongs.value = true
            try {
                // Video playlist IDs start with VL, PL, RDCLAK, or are MPREb (albums)
                val isOnlineVideoId = item.id.startsWith("VL") || item.id.startsWith("PL") || item.id.startsWith("RDCLAK") || item.id.startsWith("MPREb") || item.id.startsWith("OLAK")
                val songs: List<com.aashik.music.model.Song> = if (isOnlineVideoId) {
                    // Resolve via online browse + stream resolution
                    val ytTracks = com.aashik.music.service.OnlineVideoResolver.fetchPlaylistOrAlbumTracks(item.id)
                    val genre = _selectedRadioCategory.value?.title
                    val resolvedSongs = ArrayList<com.aashik.music.model.Song>(ytTracks.size)
                    for (track in ytTracks) {
                        val artUrl = track.thumbnailUrl ?: ""
                        val song = com.aashik.music.model.Song(
                            id = "online_yt_${track.videoId}",
                            title = track.title,
                            artist = track.artist,
                            album = track.album,
                            path = "$VIDEO_WATCH_URL${track.videoId}",
                            duration = track.durationMs,
                            artworkUrl = artUrl
                        )
                        if (artUrl.isNotBlank()) {
                            com.aashik.music.cache.AlbumArtCache.registerStreamArtwork(song.path, artUrl)
                        }
                        if (genre != null) {
                            OnlineStreamRepository.registerSongGenre(song.id, genre)
                            OnlineStreamRepository.registerSongGenre(song.path, genre)
                        }
                        resolvedSongs.add(song)
                    }
                    resolvedSongs
                } else if (item.type == "playlist") {
                    OnlineStreamRepository.fetchPlaylistSongs(item.id)
                } else {
                    OnlineStreamRepository.fetchAlbumSongs(item.id)
                }
                if (songs.isNotEmpty()) {
                    val genre = _selectedRadioCategory.value?.title
                    for (s in songs) {
                        genre?.let {
                            OnlineStreamRepository.registerSongGenre(s.id, it)
                            OnlineStreamRepository.registerSongGenre(s.path, it)
                        }
                    }
                    _categorySongs.value = songs
                    play(songs.first(), playlist = songs)
                }
            } catch (e: Exception) {
                Log.w("MusicViewModel", "Failed to play shelf item ${item.title}: ${e.message}")
            } finally {
                _isLoadingCategorySongs.value = false
            }
        }
    }

    fun playRadioStation(station: RadioStation) {
        if (_playbackMode.value == PlaybackMode.SHUFFLE) {
            _playbackMode.value = PlaybackMode.QUEUE
            _isShuffleOn.value = false
            appPrefs.edit().putString("playback_mode", PlaybackMode.QUEUE.name).apply()
        }
        val stationSong = station.toSong()
        val stationSongs = _radioStations.value.map { it.toSong() }
        OnlineStreamRepository.registerSongGenre(stationSong.id, station.genre)
        OnlineStreamRepository.registerSongGenre(stationSong.path, station.genre)
        _activeRadioStationName.value = station.name
        _userQueue.value = stationSongs.filter { it.id != stationSong.id }
        play(stationSong, playlist = stationSongs)
    }

    fun playRandomOrNextRadioStation() {
        val stations = _radioStations.value
        if (stations.isEmpty()) return
        val favIds = _favoriteStationIds.value
        val curPath = _currentSong.value?.path
        val favStations = stations.filter { favIds.contains(it.id) }
        val pool = if (favStations.isNotEmpty()) favStations else stations
        val nextStation = if (curPath != null) {
            val idx = pool.indexOfFirst { it.streamUrl == curPath }
            if (idx in 0 until pool.lastIndex) pool[idx + 1] else pool.first()
        } else {
            pool.first()
        }
        playRadioStation(nextStation)
    }

    fun searchOnline(query: String) {
        onlineSearchJob?.cancel()
        val q = query.trim()
        if (q.length < 2) {
            _onlineSearchSongs.value = emptyList()
            _isSearchingOnline.value = false
            return
        }
        onlineSearchJob = viewModelScope.launch {
            _isSearchingOnline.value = true
            try {
                kotlinx.coroutines.delay(350L) // Debounce typing on headunit
                val results = OnlineStreamRepository.searchSongs(q, limit = 15)
                _onlineSearchSongs.value = results
            } catch (e: Exception) {
                _onlineSearchSongs.value = emptyList()
            } finally {
                _isSearchingOnline.value = false
            }
        }
    }

    private val RADIO_FIRST_BATCH = 6
    private var radioSeedId: String? = null

    fun startRadioForSong(seedSong: Song) {
        if (_playbackMode.value == PlaybackMode.SHUFFLE) {
            _playbackMode.value = PlaybackMode.QUEUE
            _isShuffleOn.value = false
            appPrefs.edit().putString("playback_mode", PlaybackMode.QUEUE.name).apply()
        }
        // One radio per seed: play(), next/previous and the queue all funnel here, so ignore repeats while it loads
        if (radioJob?.isActive == true && radioSeedId == seedSong.id) return
        radioSeedId = seedSong.id
        radioJob?.cancel()
        radioJob = viewModelScope.launch {
            _isRadioLoading.value = true
            OnlineStreamRepository.resetActiveStation()
            val genre = _selectedRadioCategory.value?.title
                ?: OnlineStreamRepository.getSongGenre(seedSong)
            val stationLabel = if (genre != null) "Radio: $genre • ${seedSong.title}" else "Radio: ${seedSong.title}"
            try {
                // Seed starts immediately; the old queue and the radio label stay until tracks arrive
                if (_currentSong.value?.id != seedSong.id || !_isPlaying.value) {
                    play(seedSong, playlist = listOf(seedSong))
                }

                // Small first batch so the radio shows up fast; the rest is appended in the background below
                val radioTracks = OnlineStreamRepository.getRadioTracksForSong(seedSong, targetGenre = genre, limit = RADIO_FIRST_BATCH)
                val resolvedTracks = if (radioTracks.isNotEmpty()) {
                    radioTracks
                } else if (genre != null && genre.isNotBlank()) {
                    OnlineStreamRepository.searchSongs("$genre Hits", limit = 15).filter { it.id != seedSong.id }
                } else {
                    emptyList()
                }
                if (resolvedTracks.isEmpty()) {
                    // Nothing found: keep what was playing and don't claim a radio is active
                    _activeRadioStationName.value = null
                    return@launch
                }
                _activeRadioStationName.value = stationLabel
                _userQueue.value = emptyList()

                val fullQueue = ArrayList<Song>(1 + resolvedTracks.size)
                fullQueue.add(seedSong)
                for (t in resolvedTracks) {
                    val alreadyInQueue = fullQueue.any { q ->
                        q.id == t.id || OnlineStreamRepository.isSameRecording(q.title, q.artist, t.title, t.artist)
                    }
                    if (!alreadyInQueue) fullQueue.add(t)
                }

                // Completely replace the active playlist & queue with the radio tracks
                activePlaylist = fullQueue

                // Update categorySongs so the UI list on the screen refreshes immediately!
                _categorySongs.value = fullQueue

                // Populate userQueue with upcoming radio tracks so they appear in Queue drawer and Next Song
                val upcomingTracks = fullQueue.filter { it.id != seedSong.id }
                _userQueue.value = upcomingTracks

                activeShuffledSongs = mutableListOf()
                val queue = activePlaylist
                val startIndex = queue.indexOfFirst { it.id == seedSong.id }.coerceAtLeast(0)
                musicPlayer.setPlaylist(queue, startIndex)
                // Fill the rest of the station from the candidate pool without blocking playback
                refillStreamingQueue(seedSong)

            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.w("MusicViewModel", "startRadioForSong error: ${e.message}")
            } finally {
                // A cancelled older job must not clear the spinner of the newer one
                if (radioJob === coroutineContext[kotlinx.coroutines.Job]) _isRadioLoading.value = false
            }
        }
    }

    private var isRefillingQueue = false

    fun refillStreamingQueue(seedSong: Song) {
        if (isRefillingQueue) return
        isRefillingQueue = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val genre = _selectedRadioCategory.value?.title
                    ?: OnlineStreamRepository.getSongGenre(seedSong)
                var moreTracks = OnlineStreamRepository.fetchNextRadioBatch(targetGenre = genre, limit = 15)
                if (moreTracks.isEmpty()) {
                    moreTracks = OnlineStreamRepository.getRadioTracksForSong(seedSong, targetGenre = genre, limit = 15)
                }
                val existingList = activePlaylist
                val newTracks = moreTracks.filter { cand ->
                    existingList.none { existing ->
                        existing.id == cand.id || OnlineStreamRepository.isSameRecording(existing.title, existing.artist, cand.title, cand.artist)
                    }
                }
                if (newTracks.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        val updatedPlaylist = activePlaylist + newTracks
                        activePlaylist = updatedPlaylist
                        _userQueue.value = _userQueue.value + newTracks
                        if (_selectedRadioCategory.value != null && _categorySongs.value.isNotEmpty()) {
                            _categorySongs.value = _categorySongs.value + newTracks
                        }
                        val curId = _currentSong.value?.id
                        val startIdx = if (curId != null) updatedPlaylist.indexOfFirst { it.id == curId }.coerceAtLeast(0) else 0
                        musicPlayer.setPlaylist(updatedPlaylist, startIdx)
                    }
                }
            } catch (e: Exception) {
                Log.w("MusicViewModel", "refillStreamingQueue failed: ${e.message}")
            } finally {
                isRefillingQueue = false
            }
        }
    }

    fun startRadioForCurrentSong() {
        val current = _currentSong.value
        if (current != null) {
            startRadioForSong(current)
        } else {
            playRandomOrNextRadioStation()
        }
    }

    // ── Stream Download Management ──
    val downloadStates: StateFlow<Map<String, DownloadStatus>> = StreamDownloadManager.downloadStates
    val downloadStoragePreset: StateFlow<String> = StreamDownloadManager.downloadStoragePreset
    val downloadLocationPath: StateFlow<String> = StreamDownloadManager.downloadLocationPath

    fun setDownloadStorage(preset: String, customPath: String? = null): Boolean {
        val app = getApplication<Application>()
        return StreamDownloadManager.setStoragePreset(app, preset, customPath)
    }

    fun testCustomPathWritable(path: String): Pair<Boolean, String> {
        return StreamDownloadManager.testDirectoryWritable(path)
    }

    fun downloadSong(song: Song, force: Boolean = false) {
        if (!force && isSongDownloaded(song)) {
            Log.d(TAG, "Song '${song.title}' already exists locally or downloaded. Skipping duplicate download.")
            return
        }
        val app = getApplication<Application>()
        val target = if (_currentSong.value?.id == song.id) (_currentSong.value ?: song) else song
        StreamDownloadManager.downloadSong(app, target, songDao, forceRedownload = force) { downloadedSong ->
            viewModelScope.launch(Dispatchers.Main) {
                if (originalSongs.none { it.id == downloadedSong.id || it.path == downloadedSong.path }) {
                    originalSongs = (originalSongs + downloadedSong).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
                    _songs.value = originalSongs
                    updateFolderList()
                }
            }
        }
    }

    fun deleteDownload(song: Song) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val cleanId = song.id.removePrefix("download_").removePrefix("online_")
            val streamUrl = StreamDownloadManager.getStreamUrlForPath(song.path)
                ?: if (song.isStream()) song.path else null

            // 1. Delete physical audio file, companion jpg, MediaStore, and download state
            StreamDownloadManager.onSongDeleted(app, song)

            // 2. Delete from Room database
            try {
                songDao.deleteByPath(song.path)
            } catch (_: Exception) {}
            try {
                songDao.delete(song)
            } catch (_: Exception) {}

            // 3. Remove local downloaded song from in-memory list
            val localId = "download_$cleanId"
            originalSongs = originalSongs.filter { it.id != song.id && it.id != localId && it.path != song.path }

            withContext(Dispatchers.Main) {
                _songs.value = originalSongs
                updateFolderList()

                // If currently playing the deleted local file, keep playback reference aligned to stream URL
                if (_currentSong.value?.path == song.path && !streamUrl.isNullOrBlank()) {
                    val onlineSong = song.copy(
                        id = "online_$cleanId",
                        path = streamUrl
                    )
                    _currentSong.value = onlineSong
                }
            }
        }
    }

    fun redownloadSong(song: Song) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val cleanId = song.id.removePrefix("download_").removePrefix("online_")
            val streamUrl = StreamDownloadManager.getStreamUrlForPath(song.path)
                ?: if (song.isStream()) song.path else null

            // Step 1: Delete downloaded song in local
            StreamDownloadManager.onSongDeleted(app, song)
            try {
                songDao.deleteByPath(song.path)
            } catch (_: Exception) {}
            try {
                songDao.delete(song)
            } catch (_: Exception) {}

            // Step 2: Remove local song from memory & update UI so icon is immediately back to download
            val localId = "download_$cleanId"
            originalSongs = originalSongs.filter { it.id != song.id && it.id != localId && it.path != song.path }
            withContext(Dispatchers.Main) {
                _songs.value = originalSongs
                updateFolderList()
                if (_currentSong.value?.path == song.path && !streamUrl.isNullOrBlank()) {
                    _currentSong.value = song.copy(id = "online_$cleanId", path = streamUrl)
                }
            }

            // Step 3: Now start fresh download from stream
            val songToDownload = if (song.isStream()) {
                song
            } else if (!streamUrl.isNullOrBlank()) {
                song.copy(id = "online_$cleanId", path = streamUrl)
            } else null

            if (songToDownload != null) {
                StreamDownloadManager.downloadSong(app, songToDownload, songDao, forceRedownload = true) { downloadedSong ->
                    viewModelScope.launch(Dispatchers.Main) {
                        if (originalSongs.none { it.id == downloadedSong.id || it.path == downloadedSong.path }) {
                            originalSongs = (originalSongs + downloadedSong).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
                            _songs.value = originalSongs
                            updateFolderList()
                        }
                    }
                }
            }
        }
    }

    fun findLocalSong(song: Song): Song? {
        if (!song.isStream() && File(song.path).exists()) return song
        val downloadedPath = StreamDownloadManager.getLocalPathForSong(song.id)
        if (downloadedPath != null && File(downloadedPath).exists()) {
            return song.copy(path = downloadedPath)
        }
        val match = StreamDownloadManager.findLocalSongMatch(song.title, song.artist, originalSongs)
        if (match != null && File(match.path).exists()) {
            return match
        }
        return null
    }

    fun isSongDownloaded(song: Song): Boolean {
        if (StreamDownloadManager.isDownloaded(song.id)) return true
        if (song.id.startsWith("download_") || song.path.contains("MusicPlayer")) return true
        if (!song.isStream() && File(song.path).exists()) return true
        return findLocalSong(song) != null
    }

    fun isSongDownloaded(songId: String): Boolean {
        if (StreamDownloadManager.isDownloaded(songId)) return true
        val song = _songs.value.find { it.id == songId }
            ?: activePlaylist.find { it.id == songId }
            ?: originalSongs.find { it.id == songId }
            ?: _currentSong.value?.takeIf { it.id == songId }
        return if (song != null) isSongDownloaded(song) else false
    }

    fun getDownloadStatus(song: Song): DownloadStatus {
        val status = StreamDownloadManager.getStatus(song.id)
        if (status is DownloadStatus.Downloading) return status
        if (isSongDownloaded(song)) return DownloadStatus.Downloaded
        return status
    }

    // ── GitHub App Auto-Update Management ──
    val updateState: StateFlow<UpdateState> = AppUpdateManager.updateState

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            AppUpdateManager.checkForUpdates(getApplication(), silent = silent)
        }
    }

    fun downloadAndInstallUpdate(context: Context? = null) {
        val state = updateState.value
        if (state is UpdateState.UpdateAvailable) {
            viewModelScope.launch {
                val app = getApplication<Application>()
                val file = AppUpdateManager.downloadUpdate(app, state.apkDownloadUrl, state.latestVersion, state.apkSize)
                if (file != null) {
                    AppUpdateManager.installApk(context ?: app, file)
                }
            }
        } else if (state is UpdateState.ReadyToInstall) {
            val app = getApplication<Application>()
            AppUpdateManager.installApk(context ?: app, state.apkFile)
        }
    }

    fun dismissUpdate() {
        AppUpdateManager.dismissUpdate()
    }

    fun openFolder(folderPath: String) {
        _selectedFolder.value = folderPath
        viewModelScope.launch(Dispatchers.Default) { applySearchFilter(_searchQuery.value) }
    }

    fun closeFolder() {
        _selectedFolder.value = null
        viewModelScope.launch(Dispatchers.Default) { applySearchFilter(_searchQuery.value) }
    }


    private fun updateFolderList() {
        // Run single-pass count map on background thread with zero intermediate list allocations
        viewModelScope.launch(Dispatchers.Default) {
            val countMap = LinkedHashMap<String, Int>()
            for (song in originalSongs) {
                // Online streams must never be parsed by URL slashes into individual fake folders
                if (song.isStream() || song.path.startsWith("http://", ignoreCase = true) || song.path.startsWith("https://", ignoreCase = true)) {
                    continue
                }
                val p = song.path
                val lastSlash = p.lastIndexOf('/')
                val folderPath = if (lastSlash > 0) p.substring(0, lastSlash) else "Root"
                countMap[folderPath] = (countMap[folderPath] ?: 0) + 1
            }
            val result = countMap.map { (path, count) ->
                MusicFolder(
                    name = path.substringAfterLast('/', path),
                    path = path,
                    songCount = count
                )
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            _folders.value = result
        }
    }

    private var searchJob: Job? = null

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        searchJob = viewModelScope.launch(Dispatchers.Default) {
            if (query.isNotEmpty()) kotlinx.coroutines.delay(100)
            applySearchFilter(query)
        }
    }

    private fun applySearchFilter(query: String) {
        val selectedFolder = _selectedFolder.value
        val tab = _selectedTab.value
        val baseList = when {
            tab == LibraryTab.ALL_SONGS -> {
                originalSongs.filter { !it.isStream() }
            }
            tab == LibraryTab.FAVORITES -> {
                originalSongs.filter { !it.isStream() && _favoritePaths.value.contains(it.path) }
            }
            tab == LibraryTab.FOLDERS && selectedFolder != null -> {
                originalSongs.filter {
                    !it.isStream() && run {
                        val p = it.path
                        val lastSlash = p.lastIndexOf('/')
                        lastSlash > 0 && p.substring(0, lastSlash) == selectedFolder
                    }
                }
            }
            else -> {
                originalSongs.filter { !it.isStream() }
            }
        }

        if (query.isBlank()) {
            _songs.value = baseList
            _searchSongs.value = emptyList()
            _searchStations.value = emptyList()
            _onlineSearchSongs.value = emptyList()
            _isSearchingOnline.value = false
            _searchSongs.value = emptyList()
            _searchStations.value = emptyList()
            _onlineSearchSongs.value = emptyList()
            _isSearchingOnline.value = false
        } else {
            val q = query.trim()
            val matchedSongs = originalSongs.filter {
                it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true) ||
                it.path.contains(q, ignoreCase = true)
            }
            val matchedStations = _radioStations.value.filter {
                it.name.contains(q, ignoreCase = true) ||
                it.genre.contains(q, ignoreCase = true) ||
                it.description.contains(q, ignoreCase = true) ||
                it.country.contains(q, ignoreCase = true)
            }
            _searchSongs.value = matchedSongs
            _searchStations.value = matchedStations
            _songs.value = baseList.filter {
                it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true) ||
                it.path.contains(q, ignoreCase = true)
            }
            searchOnline(q)
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            themePref.setDarkMode(!_isDarkTheme.value)
        }
    }

    /** Light / Dark / Album Art. Also keeps the legacy dark flag in sync for the headunit theme. */
    fun setAppThemeMode(mode: com.aashik.music.ui.mobile.glass.AppThemeMode) {
        _themeMode.value = mode
        appPrefs.edit().putString("theme_mode", mode.name).apply()
        viewModelScope.launch {
            themePref.setDarkMode(mode != com.aashik.music.ui.mobile.glass.AppThemeMode.LIGHT)
        }
    }

    fun setThemeMode(isDark: Boolean) {
        viewModelScope.launch {
            themePref.setDarkMode(isDark)
        }
    }

    fun setAutoResume(enabled: Boolean) {
        _autoResume.value = enabled
        appPrefs.edit().putBoolean("auto_resume", enabled).apply()
    }

    fun setAutoHudEnabled(enabled: Boolean) {
        _autoHudEnabled.value = enabled
        appPrefs.edit().putBoolean("auto_hud_enabled", enabled).apply()
    }

    fun setHideBottomBar(hide: Boolean) {
        _hideBottomBar.value = hide
        appPrefs.edit().putBoolean("hide_bottom_bar", hide).apply()
    }

    fun toggleHideBottomBar() {
        setHideBottomBar(!_hideBottomBar.value)
    }

    fun setShowAlbumArt(show: Boolean) {
        _showAlbumArt.value = show
        appPrefs.edit().putBoolean("car_show_album_art", show).apply()
    }

    private fun getCachedVideoId(song: Song): String? {
        val keyId = "yt_vid_" + song.id
        val keyPath = "yt_vid_" + song.path
        return appPrefs.getString(keyId, null) ?: appPrefs.getString(keyPath, null)
    }

    private fun cacheVideoId(song: Song, videoId: String) {
        val keyId = "yt_vid_" + song.id
        val keyPath = "yt_vid_" + song.path
        appPrefs.edit().putString(keyId, videoId).putString(keyPath, videoId).apply()
    }

    private fun resolveVideoForSong(song: Song?) {
        videoResolverJob?.cancel()
        if (song == null) {
            _currentVideoId.value = null
            return
        }
        val directId = song.getVideoStreamId()
        if (!directId.isNullOrBlank()) {
            _currentVideoId.value = directId
            cacheVideoId(song, directId)
            if (_playVideoForStreams.value) {
                prefetchVideoQueue(directId, song)
            }
            return
        }
        // Music videos are for streams, and only when the setting is on: no lookups (or cache entries) otherwise
        if (song.isLocalVideo() || !song.isStream() || !_playVideoForStreams.value ||
            appPrefs.getBoolean(NO_VIDEO_PREFIX + song.id, false)
        ) {
            _currentVideoId.value = null
            return
        }

        // Check persistent video cache synchronously first to prevent layout dropping to album art
        val cachedId = getCachedVideoId(song)
        if (!cachedId.isNullOrBlank()) {
            _currentVideoId.value = cachedId
            if (_playVideoForStreams.value) {
                prefetchVideoQueue(cachedId, song)
            }
            return
        }

        // Never keep the previous track's video while this one is looked up (or if none is found)
        _currentVideoId.value = null
        videoResolverJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "Resolving video for ${song.title} - ${song.artist}")
                val resolved = com.aashik.music.service.OnlineVideoResolver.resolveVideoId(song.title, song.artist)
                Log.d(TAG, "Resolved video ID for ${song.title}: $resolved")
                if (!resolved.isNullOrBlank()) {
                    cacheVideoId(song, resolved)
                    _currentVideoId.value = resolved
                    if (_playVideoForStreams.value) {
                        prefetchVideoQueue(resolved, song)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Video resolution failed: ${e.message}")
            }
        }
    }

    fun setAutoDownloadStreamTracks(enabled: Boolean) {
        _autoDownloadStreamTracks.value = enabled
        appPrefs.edit().putBoolean("auto_download_streams", enabled).apply()
    }

    private fun fetchLyricsForSong(song: Song?) {
        lyricsJob?.cancel()
        if (song == null) {
            _currentLyrics.value = emptyList()
            _isLoadingLyrics.value = false
            return
        }

        // Fast synchronous cache lookup (memory or disk)
        val cached = com.aashik.music.service.LyricsRepository.getCachedLyrics(song)
        if (cached != null && cached.isNotEmpty()) {
            _currentLyrics.value = cached
            _isLoadingLyrics.value = false
            prefetchAdjacentLyrics(song)
            return
        }

        _isLoadingLyrics.value = true
        _currentLyrics.value = emptyList()
        lyricsJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val lines = com.aashik.music.service.LyricsRepository.getLyrics(song)
                withContext(Dispatchers.Main) {
                    if (_currentSong.value?.id == song.id) {
                        _currentLyrics.value = lines ?: emptyList()
                        _isLoadingLyrics.value = false
                    }
                }
                if (lines != null && lines.isNotEmpty()) {
                    prefetchAdjacentLyrics(song)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (_currentSong.value?.id == song.id) {
                        _isLoadingLyrics.value = false
                    }
                }
            }
        }
    }

    private fun prefetchAdjacentLyrics(current: Song) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val nextSongs = getUpcomingSongs(2)
                for (s in nextSongs) {
                    com.aashik.music.service.LyricsRepository.getLyrics(s)
                }
                val playlist = if (activePlaylist.isNotEmpty()) activePlaylist else _songs.value
                val curIdx = playlist.indexOfFirst { it.id == current.id }
                if (curIdx > 0) {
                    val prevSong = playlist[curIdx - 1]
                    com.aashik.music.service.LyricsRepository.getLyrics(prevSong)
                }
            } catch (_: Exception) {}
        }
    }

    private fun prefetchVideoQueue(seedVideoId: String, seedSong: Song) {
        // Only prefetch autoplay recommendations if user has no pending queue and isn't playing a multi-song playlist
        if (_userQueue.value.isNotEmpty() || activePlaylist.size > 1) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val radioTracks = com.aashik.music.service.OnlineVideoResolver.fetchRadioQueue(seedVideoId)
                if (radioTracks.isNotEmpty()) {
                    val videoSongs = ArrayList<Song>(radioTracks.size)
                    for (track in radioTracks) {
                        if (track.videoId == seedVideoId) continue
                        val artUrl = track.thumbnailUrl ?: ""
                        val vs = Song(
                            id = "online_yt_${track.videoId}",
                            title = track.title,
                            artist = track.artist,
                            album = track.album,
                            path = "$VIDEO_WATCH_URL${track.videoId}",
                            duration = track.durationMs,
                            artworkUrl = artUrl
                        )
                        if (artUrl.isNotBlank()) {
                            com.aashik.music.cache.AlbumArtCache.registerStreamArtwork(vs.path, artUrl)
                        }
                        videoSongs.add(vs)
                    }
                    if (videoSongs.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            val currentQ = _userQueue.value
                            if (currentQ.isNotEmpty() || activePlaylist.size > 1) return@withContext
                            val existingIds = (currentQ + listOf(seedSong)).map { it.id }.toSet()
                            val uniqueNew = videoSongs.filter { it.id !in existingIds }
                            if (uniqueNew.isNotEmpty()) {
                                _userQueue.value = currentQ + uniqueNew
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "prefetchVideoQueue failed: ${e.message}")
            }
        }
    }

    fun setPlayVideoForStreams(enabled: Boolean) {
        _playVideoForStreams.value = enabled
        appPrefs.edit().putBoolean("play_video_for_streams", enabled).apply()
        val current = _currentSong.value

        if (enabled) {
            if (_currentVideoId.value.isNullOrBlank()) {
                resolveVideoForSong(current)
            }
        } else {
            // The player resumes the song's own audio from the video's position; restarting it here would play it twice
            musicPlayer.setAudioSilencedForVideo(false)
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        _crossfadeSeconds.value = seconds
        appPrefs.edit().putInt("crossfade_seconds", seconds).apply()
        musicPlayer.setCrossfadeSeconds(seconds)
    }

    fun updateArtworkCacheSize() {
        val context = getApplication<Application>().applicationContext
        _artworkCacheSize.value = com.aashik.music.cache.AlbumArtCache.getDiskCacheSizeBytes(context)
    }

    fun clearArtworkCache() {
        viewModelScope.launch {
            val context = getApplication<Application>().applicationContext
            com.aashik.music.cache.AlbumArtCache.clear(context)
            updateArtworkCacheSize()
        }
    }

    private fun hasAudioPermission(): Boolean {
        val permission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(getApplication(), permission) == PackageManager.PERMISSION_GRANTED
    }

    /** Publishes a freshly loaded library without disturbing a different playlist that is playing. */
    private fun applyLibrary(rawLibrary: List<Song>) {
        val library = rawLibrary.distinctBy { it.path }
        val playing = musicPlayer.currentSongFlow.value
        val wasPlayingLibrary = activePlaylist === originalSongs
        originalSongs = library
        _songs.value = library

        val index = if (playing != null) library.indexOfFirst { it.id == playing.id } else 0
        if (playing != null && activePlaylist.isNotEmpty() && !(wasPlayingLibrary && index >= 0)) return

        activePlaylist = library
        shuffledSongs = if (playing != null && index >= 0) {
            (listOf(library[index]) + library.filter { it.id != playing.id }.shuffled()).toMutableList()
        } else {
            library.shuffled().toMutableList()
        }
        activeShuffledSongs = shuffledSongs
        if (_isShuffleOn.value) musicPlayer.setPlaylist(shuffledSongs, 0)
        else musicPlayer.setPlaylist(library, index.coerceAtLeast(0))
    }

    fun refetchSongs() {
        if (!hasAudioPermission()) return
        refetchJob?.cancel()
        refetchJob = viewModelScope.launch {
            loadJob?.join()
            _isRefetching.value = true
            _refetchStatus.value = "Deep scanning storage & USB drives..."
            val context = getApplication<Application>().applicationContext
            val scanned = withContext(Dispatchers.IO) {
                val songs = AudioScanner.scan(context) { loaded, total ->
                    _loadedCount.value = loaded
                    _totalCount.value = total
                }
                if (songs != null) songDao.replaceAll(songs)
                songs?.filter { !it.isStream() }
            }
            if (scanned == null) {
                _refetchStatus.value = "Could not read storage. Your library was kept."
                _isRefetching.value = false
                return@launch
            }

            applyLibrary(scanned)
            updateFolderList()
            updateArtworkCacheSize()

            val preloadLimit = originalSongs.size
            val preloadPaths = ArrayList<String>(preloadLimit)
            for (i in 0 until preloadLimit) {
                preloadPaths.add(originalSongs[i].path)
            }
            com.aashik.music.cache.AlbumArtCache.preload(
                context = context,
                paths = preloadPaths
            ) { path ->
                com.aashik.music.utils.loadAlbumArt(path)
            }

            _refetchStatus.value = "Found ${scanned.size} songs in ${_folders.value.size} folders"
            _isRefetching.value = false
        }
    }

    fun loadSongs() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _isLoading.value = true
            val context = getApplication<Application>().applicationContext
            val loadedSongs = withContext(Dispatchers.IO) {
                val dbSongs = songDao.getAllSongs()
                // Purge any online stream URLs from local database so songs table strictly represents local music
                val streamEntries = dbSongs.filter { it.isStream() }
                if (streamEntries.isNotEmpty()) {
                    streamEntries.forEach { songDao.delete(it) }
                }
                // Older versions stored a second row when a downloaded song was played via its online entry
                val (aliases, others) = dbSongs.filter { !it.isStream() }.partition { it.id.startsWith("online_") }
                val ownedPaths = others.mapTo(HashSet()) { it.path }
                val (duplicates, uniqueAliases) = aliases.partition { it.path in ownedPaths }
                duplicates.forEach { songDao.delete(it) }
                val localDbSongs = if (uniqueAliases.isEmpty()) others else dbSongs.filter { !it.isStream() && it !in duplicates }
                if (localDbSongs.isEmpty()) {
                    if (hasAudioPermission()) {
                        val scannedSongs = AudioScanner.scan(context) { loaded, total ->
                            _loadedCount.value = loaded
                            _totalCount.value = total
                        } ?: emptyList()
                        songDao.insertAll(scannedSongs)
                        scannedSongs
                    } else {
                        emptyList()
                    }
                } else {
                    // Check and repair any downloaded songs that have missing metadata or legacy filenames
                    var hasUpdates = false
                    val sanitized = localDbSongs.map { song ->
                        val meta = StreamDownloadManager.getMetadataForPath(context, song.path)
                        if (meta != null && (song.artist == "<unknown>" || song.artist == "Unknown Artist" || song.title != meta.title || (song.artworkUrl.isNullOrBlank() && !meta.artworkUrl.isNullOrBlank()))) {
                            hasUpdates = true
                            val updated = song.copy(
                                title = meta.title.ifBlank { song.title },
                                artist = meta.artist.ifBlank { song.artist },
                                album = meta.album.ifBlank { song.album },
                                duration = if (meta.duration > 0) meta.duration else song.duration,
                                artworkUrl = meta.artworkUrl ?: song.artworkUrl
                            )
                            if (!updated.artworkUrl.isNullOrBlank()) {
                                com.aashik.music.cache.AlbumArtCache.registerStreamArtwork(updated.path, updated.artworkUrl)
                            }
                            updated
                        } else {
                            song
                        }
                    }
                    if (hasUpdates) {
                        songDao.insertAll(sanitized)
                    }
                    sanitized
                }
            }

            applyLibrary(loadedSongs.filter { !it.isStream() })
            updateFolderList()

            // Background prefetch for cover art of the first list page; later pages decode as they appear
            val preloadLimit = minOf(originalSongs.size, com.aashik.music.ui.SongPageSize)
            val preloadPaths = ArrayList<String>(preloadLimit)
            for (i in 0 until preloadLimit) {
                preloadPaths.add(originalSongs[i].path)
            }
            com.aashik.music.cache.AlbumArtCache.preload(
                context = context,
                paths = preloadPaths
            ) { path ->
                com.aashik.music.utils.loadAlbumArt(path)
            }

            if (_currentSong.value == null) {
                _currentSong.value = shuffledSongs.firstOrNull()
            }

            _isLoading.value = false
        }
    }

    private fun saveLastPlayed(song: Song) {
        val json = org.json.JSONObject()
            .put("id", song.id)
            .put("title", song.title)
            .put("artist", song.artist)
            .put("album", song.album)
            .put("duration", song.duration)
            .put("path", song.path)
            .put("artworkUrl", song.artworkUrl ?: "")
        sessionPrefs.edit().putString("song", json.toString()).putLong("position", 0L).apply()
    }

    private fun savePlaybackPosition(positionMs: Long) {
        sessionPrefs.edit().putLong("position", positionMs).apply()
    }

    private fun readLastPlayed(): Song? {
        val raw = sessionPrefs.getString("song", null) ?: return null
        return try {
            val json = org.json.JSONObject(raw)
            val song = Song(
                id = json.getString("id"),
                title = json.getString("title"),
                artist = json.getString("artist"),
                album = json.getString("album"),
                duration = json.getLong("duration"),
                path = json.getString("path"),
                artworkUrl = json.optString("artworkUrl").takeIf { it.isNotBlank() }
            )
            song.takeIf { it.isStream() || File(it.path).exists() }
        } catch (_: Exception) {
            null
        }
    }

    /** Where a song restored at launch, but not loaded yet, should start. */
    private fun restoredPositionMs(): Long =
        if (musicPlayer.currentSongFlow.value == null) positionFlow.value else 0L

    private var consecutiveResolutionFailures = 0

    fun play(
        song: Song,
        playlist: List<Song>? = null,
        isAutoCrossfade: Boolean = false,
        direction: Int? = null,
        startPositionMs: Long = 0L
    ) {
        val currentId = _currentSong.value?.id
        _currentSong.value?.let { prev ->
            if (prev.id != song.id && direction != -1) {
                addToPlayedHistory(prev)
            }
        }

        // Redirect stream track to local file if it already exists in local storage
        val localMatch = if (song.isStream()) findLocalSong(song) else null
        val songToPlay = if (localMatch != null && localMatch.path != song.path) {
            Log.d(TAG, "Redirecting stream track '${song.title}' to local file: ${localMatch.path}")
            song.copy(
                path = localMatch.path,
                duration = if (localMatch.duration > 0) localMatch.duration else song.duration,
                artworkUrl = song.artworkUrl ?: localMatch.artworkUrl
            )
        } else {
            song
        }

        _currentSong.value = songToPlay
        fetchLyricsForSong(songToPlay)

        val targetList = playlist ?: when {
            _songs.value.any { it.id == song.id } -> _songs.value
            activePlaylist.any { it.id == song.id } -> activePlaylist
            else -> originalSongs
        }
        val isNewPlaylist = targetList != activePlaylist
        if (playlist != null && isNewPlaylist && !_isRadioLoading.value && _activeRadioStationName.value != null) {
            val isStationSong = _radioStations.value.any { it.streamUrl == song.path }
            if (!isStationSong) {
                _activeRadioStationName.value = null
            }
        }
        activePlaylist = targetList

        // Synchronize and advance user queue based on played song
        val qIndex = _userQueue.value.indexOfFirst { it.id == song.id }
        if (qIndex != -1) {
            val isLast = (qIndex == _userQueue.value.lastIndex)
            _userQueue.value = _userQueue.value.drop(qIndex + 1)
            if (isLast && song.isStream()) {
                startRadioForSong(song)
            }
        } else {
            // Keep user queue intact when playing from playlist or library.
            // Only start radio if the song is an isolated stream track.
            if (song.isStream() && targetList.size <= 1) {
                startRadioForSong(song)
            }
        }

        if (song.isStream()) {
            _isShuffleOn.value = false
        }

        val targetDir = if (direction != null) {
            direction
        } else if (isAutoCrossfade) {
            1
        } else if (currentId != null) {
            val effectiveQueue = if (_isShuffleOn.value && activeShuffledSongs.isNotEmpty()) activeShuffledSongs else targetList
            val oldIdx = effectiveQueue.indexOfFirst { it.id == currentId }
            val newIdx = effectiveQueue.indexOfFirst { it.id == song.id }
            if (oldIdx != -1 && newIdx != -1) {
                if (newIdx >= oldIdx) 1 else -1
            } else 1
        } else 1

        _navigationDirection.value = targetDir
        _navigatingTrack.value = NavigatingTrack(
            song = songToPlay,
            direction = targetDir,
            transitionId = ++transitionSeq
        )

        if (_isShuffleOn.value) {
            val isSongInShuffled = activeShuffledSongs.any { it.id == song.id }
            if (isNewPlaylist || activeShuffledSongs.isEmpty() || !isSongInShuffled) {
                val others = activePlaylist.filter { it.id != song.id }.shuffled()
                activeShuffledSongs = (listOf(songToPlay) + others).toMutableList()
                shuffledSongs = activeShuffledSongs
            }
        }

        val queue = if (_isShuffleOn.value) activeShuffledSongs else activePlaylist
        val startIndex = queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        musicPlayer.setPlaylist(queue, startIndex)
        musicPlayer.resetPlaybackForNewTrack(songToPlay)

        if (songToPlay.isStream() && !songToPlay.isDirectPlayable()) {
            _isRadioLoading.value = true
            viewModelScope.launch(Dispatchers.IO) {
                val resolved = OnlineStreamRepository.resolvePlayableSong(songToPlay)
                withContext(Dispatchers.Main) {
                    _isRadioLoading.value = false
                    if (_currentSong.value?.id == songToPlay.id) {
                        _currentSong.value = resolved
                        _navigatingTrack.value = _navigatingTrack.value.copy(song = resolved)
                        activePlaylist = activePlaylist.map { if (it.id == songToPlay.id) resolved else it }
                        _songs.value = _songs.value.map { if (it.id == songToPlay.id) resolved else it }
                        _userQueue.value = _userQueue.value.map { if (it.id == songToPlay.id) resolved else it }
                        musicPlayer.userQueue = _userQueue.value
                        MusicController.play(resolved)
                        if (resolved.title != songToPlay.title || resolved.artist != songToPlay.artist) {
                            fetchLyricsForSong(resolved)
                        }
                        if (!musicPlayer.isAudioSilencedForVideo()) {
                            if (resolved.isDirectPlayable()) {
                                consecutiveResolutionFailures = 0
                                musicPlayer.play(resolved, isAutoCrossfade, startPositionMs)
                            } else {
                                consecutiveResolutionFailures++
                                if (consecutiveResolutionFailures <= 3) {
                                    playNextSong(isAutoCrossfade = isAutoCrossfade)
                                } else {
                                    consecutiveResolutionFailures = 0
                                    _isPlaying.value = false
                                    musicPlayer.stop()
                                    Log.w("MusicViewModel", "Streaming playback stopped: multiple consecutive stream resolution failures (offline/network error)")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (!musicPlayer.isAudioSilencedForVideo()) {
                musicPlayer.play(songToPlay, isAutoCrossfade, startPositionMs)
            }
        }
        saveLastPlayed(songToPlay)
        _isPlaying.value = true
        prefetchUpcoming(songToPlay)
    }

    private var prefetchJob: Job? = null

    /**
     * While [current] plays, resolve the next online track's stream URL (a network lookup for
     * tracks that aren't direct links) and start buffering it, so pressing Next starts it at once.
     */
    private fun prefetchUpcoming(current: Song) {
        prefetchJob?.cancel()
        if (!current.isStream()) return
        prefetchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(1500) // let the current track finish starting before using bandwidth
            val next = getUpcomingSongs(1).firstOrNull() ?: return@launch
            if (!next.isStream() || next.id == current.id) return@launch
            val resolved = runCatching { OnlineStreamRepository.resolvePlayableSong(next) }.getOrNull() ?: return@launch
            if (resolved.isDirectPlayable()) {
                withContext(Dispatchers.Main) { musicPlayer.preloadStream(resolved) }
            }
        }
    }

    fun playNextSong(isAutoCrossfade: Boolean = false) {
        if (_userQueue.value.isNotEmpty()) {
            val queued = _userQueue.value.first()
            val isLast = (_userQueue.value.size == 1)
            _userQueue.value = _userQueue.value.drop(1)
            play(queued, playlist = if (activePlaylist.isNotEmpty()) activePlaylist else _songs.value, isAutoCrossfade = isAutoCrossfade, direction = 1)
            MusicController.play(queued)
            triggerScrollToCurrentSong()

            if (isLast && queued.isStream()) {
                startRadioForSong(queued)
            } else if (queued.isStream() && _userQueue.value.size <= 2) {
                refillStreamingQueue(queued)
            }
            return
        }
        _navigationDirection.value = 1
        val currentPlaylist = if (activePlaylist.isNotEmpty()) activePlaylist else _songs.value.ifEmpty { originalSongs }
        val list = if (_isShuffleOn.value) {
            if (activeShuffledSongs.isNotEmpty()) activeShuffledSongs else currentPlaylist.shuffled().toMutableList().also { activeShuffledSongs = it }
        } else {
            currentPlaylist
        }
        if (list.isEmpty()) return

        val curId = _currentSong.value?.id
        val index = if (curId != null) list.indexOfFirst { it.id == curId } else -1

        val isCurrentStream = _currentSong.value?.isStream() == true
        if (isCurrentStream) {
            if (index in 0 until list.lastIndex) {
                // There are more tracks — advance normally
                val nextSong = list[index + 1]
                play(nextSong, playlist = currentPlaylist, isAutoCrossfade = isAutoCrossfade, direction = 1)
                MusicController.play(nextSong)
                triggerScrollToCurrentSong()
                // Proactively refill when approaching end of playlist (remaining tracks <= 4)
                val remainingTracks = list.lastIndex - (index + 1)
                if (remainingTracks <= 4) {
                    val lastSeed = list.lastOrNull() ?: nextSong
                    refillStreamingQueue(lastSeed)
                }
            } else {
                // End of stream playlist — fetch new radio tracks and immediately play the next one!
                val lastSeed = _currentSong.value ?: list.lastOrNull() ?: return
                viewModelScope.launch(Dispatchers.IO) {
                    val genre = _selectedRadioCategory.value?.title ?: OnlineStreamRepository.getSongGenre(lastSeed)
                    var moreTracks = OnlineStreamRepository.fetchNextRadioBatch(targetGenre = genre, limit = 15)
                    if (moreTracks.isEmpty()) {
                        moreTracks = OnlineStreamRepository.getRadioTracksForSong(lastSeed, targetGenre = genre, limit = 15)
                    }
                    val existingList = activePlaylist
                    val newTracks = moreTracks.filter { cand ->
                        existingList.none { existing ->
                            existing.id == cand.id || OnlineStreamRepository.isSameRecording(existing.title, existing.artist, cand.title, cand.artist)
                        }
                    }
                    if (newTracks.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            val updatedPlaylist = activePlaylist + newTracks
                            activePlaylist = updatedPlaylist
                            _userQueue.value = newTracks.drop(1)
                            play(newTracks.first(), playlist = updatedPlaylist, isAutoCrossfade = isAutoCrossfade, direction = 1)
                            MusicController.play(newTracks.first())
                            triggerScrollToCurrentSong()
                        }
                    }
                }
            }
        } else {
            if (index in 0 until list.lastIndex) {
                val nextSong = list[index + 1]
                play(nextSong, playlist = currentPlaylist, isAutoCrossfade = isAutoCrossfade, direction = 1)
                MusicController.play(nextSong)
                triggerScrollToCurrentSong()
            } else {
                val nextSong = if (_isShuffleOn.value && activeShuffledSongs.isNotEmpty()) {
                    val reshuffled = currentPlaylist.shuffled().toMutableList()
                    activeShuffledSongs = reshuffled
                    shuffledSongs = reshuffled
                    reshuffled.first()
                } else {
                    list[0]
                }
                play(nextSong, playlist = currentPlaylist, isAutoCrossfade = isAutoCrossfade, direction = 1)
                MusicController.play(nextSong)
                triggerScrollToCurrentSong()
            }
        }
    }

    fun playPreviousSong() {
        val curPos = positionFlow.value
        // If track has been playing for more than 3 seconds, standard automotive behavior is to restart track
        if (curPos > 3000L) {
            seekTo(0L)
            return
        }

        _navigationDirection.value = -1

        // Check played history first so queued/shuffled tracks can be navigated backwards
        val prevFromHistory = playedHistory.removeLastOrNull()
        if (prevFromHistory != null) {
            play(prevFromHistory, playlist = activePlaylist, isAutoCrossfade = false, direction = -1)
            MusicController.play(prevFromHistory)
            triggerScrollToCurrentSong()
            return
        }

        val currentPlaylist = if (activePlaylist.isNotEmpty()) activePlaylist else _songs.value.ifEmpty { originalSongs }
        val list = if (_isShuffleOn.value) {
            if (activeShuffledSongs.isNotEmpty()) activeShuffledSongs else currentPlaylist.shuffled().toMutableList().also { activeShuffledSongs = it }
        } else {
            currentPlaylist
        }
        if (list.isEmpty()) return

        val curId = _currentSong.value?.id
        val index = if (curId != null) list.indexOfFirst { it.id == curId } else -1
        val prevSong = if (index > 0) {
            list[index - 1]
        } else {
            list.last()
        }
        play(prevSong, playlist = currentPlaylist, isAutoCrossfade = false, direction = -1)
        MusicController.play(prevSong)
        triggerScrollToCurrentSong()
    }

    fun toggleShuffle() {
        cyclePlaybackMode()
    }

    fun isRadioQueueActive(): Boolean = _activeRadioStationName.value != null || _isRadioLoading.value

    fun cyclePlaybackMode() {
        val nextMode = if (isRadioQueueActive()) {
            if (_playbackMode.value == PlaybackMode.REPEAT_ONE) {
                PlaybackMode.QUEUE
            } else {
                PlaybackMode.REPEAT_ONE
            }
        } else {
            _playbackMode.value.next()
        }
        setPlaybackMode(nextMode)
    }

    fun setPlaybackMode(mode: PlaybackMode) {
        val effectiveMode = if (isRadioQueueActive() && mode == PlaybackMode.SHUFFLE) {
            PlaybackMode.QUEUE
        } else {
            mode
        }
        _playbackMode.value = effectiveMode
        appPrefs.edit().putString("playback_mode", effectiveMode.name).apply()

        if (_currentSong.value?.isStream() == true) {
            when (effectiveMode) {
                PlaybackMode.SHUFFLE -> {
                    _isShuffleOn.value = true
                    musicPlayer.setRepeatMode(0)
                    if (_userQueue.value.isNotEmpty()) {
                        _userQueue.value = _userQueue.value.shuffled()
                    }
                }
                PlaybackMode.QUEUE -> {
                    _isShuffleOn.value = false
                    musicPlayer.setRepeatMode(0)
                }
                PlaybackMode.REPEAT_ONE -> {
                    _isShuffleOn.value = false
                    musicPlayer.setRepeatMode(2)
                }
            }
            return
        }

        val baseList = if (activePlaylist.isNotEmpty()) activePlaylist else _songs.value.ifEmpty { originalSongs }

        when (effectiveMode) {
            PlaybackMode.SHUFFLE -> {
                _isShuffleOn.value = true
                musicPlayer.setRepeatMode(0)
                val current = _currentSong.value
                val others = if (current != null) {
                    baseList.filter { it.id != current.id }.shuffled()
                } else {
                    baseList.shuffled()
                }
                activeShuffledSongs = if (current != null) {
                    (listOf(current) + others).toMutableList()
                } else {
                    others.toMutableList()
                }
                shuffledSongs = activeShuffledSongs
                val startIndex = current?.let { cur -> activeShuffledSongs.indexOfFirst { it.id == cur.id } } ?: 0
                musicPlayer.setPlaylist(activeShuffledSongs, startIndex.coerceAtLeast(0))
            }
            PlaybackMode.QUEUE -> {
                _isShuffleOn.value = false
                musicPlayer.setRepeatMode(0)
                activeShuffledSongs.clear()
                val current = _currentSong.value
                val startIndex = current?.let { cur -> baseList.indexOfFirst { it.id == cur.id } } ?: 0
                musicPlayer.setPlaylist(baseList, startIndex.coerceAtLeast(0))
            }
            PlaybackMode.REPEAT_ONE -> {
                _isShuffleOn.value = false
                musicPlayer.setRepeatMode(2)
                activeShuffledSongs.clear()
                val current = _currentSong.value
                val startIndex = current?.let { cur -> baseList.indexOfFirst { it.id == cur.id } } ?: 0
                musicPlayer.setPlaylist(baseList, startIndex.coerceAtLeast(0))
            }
        }
    }

    fun getCurrentFolderName(): String {
        val currentFolder = _selectedFolder.value
        if (currentFolder != null) {
            return currentFolder.substringAfterLast('/', currentFolder)
        }
        val songPath = _currentSong.value?.path ?: return "All Songs"
        val lastSlash = songPath.lastIndexOf('/')
        return if (lastSlash > 0) {
            val folderPath = songPath.substring(0, lastSlash)
            folderPath.substringAfterLast('/', folderPath)
        } else {
            "All Songs"
        }
    }

    fun playNextFolder() {
        val folderList = _folders.value
        if (folderList.isEmpty()) return
        val currentSongPath = _currentSong.value?.path
        val currentFolder = _selectedFolder.value ?: currentSongPath?.let { p ->
            val lastSlash = p.lastIndexOf('/')
            if (lastSlash > 0) p.substring(0, lastSlash) else null
        }
        val currentIndex = if (currentFolder != null) {
            folderList.indexOfFirst { it.path == currentFolder }
        } else -1

        val nextIndex = if (currentIndex in 0 until folderList.lastIndex) currentIndex + 1 else 0
        val targetFolder = folderList[nextIndex]
        openFolderAndPlay(targetFolder.path)
    }

    fun playPreviousFolder() {
        val folderList = _folders.value
        if (folderList.isEmpty()) return
        val currentSongPath = _currentSong.value?.path
        val currentFolder = _selectedFolder.value ?: currentSongPath?.let { p ->
            val lastSlash = p.lastIndexOf('/')
            if (lastSlash > 0) p.substring(0, lastSlash) else null
        }
        val currentIndex = if (currentFolder != null) {
            folderList.indexOfFirst { it.path == currentFolder }
        } else -1

        val prevIndex = if (currentIndex > 0) currentIndex - 1 else folderList.lastIndex
        val targetFolder = folderList[prevIndex]
        openFolderAndPlay(targetFolder.path)
    }

    fun openFolderAndPlay(folderPath: String) {
        _selectedTab.value = LibraryTab.FOLDERS
        _selectedFolder.value = folderPath
        val folderSongs = originalSongs.filter {
            val p = it.path
            val lastSlash = p.lastIndexOf('/')
            lastSlash > 0 && p.substring(0, lastSlash) == folderPath
        }
        _songs.value = folderSongs
        if (folderSongs.isNotEmpty()) {
            val firstSong = if (_isShuffleOn.value) folderSongs.shuffled().first() else folderSongs.first()
            play(firstSong, playlist = folderSongs)
        }
    }

    fun pause() {
        val wv = attachedVideoWebView?.get()
        if (wv != null && musicPlayer.isAudioSilencedForVideo()) {
            wv.post {
                wv.evaluateJavascript("if (typeof setPlaying === 'function') { setPlaying(false); }", null)
            }
        }
        musicPlayer.pause()
        _isPlaying.value = false
        MusicController.pause()
        if (musicPlayer.currentSongFlow.value != null) savePlaybackPosition(positionFlow.value)
    }

    fun resumeMusic() {
        val restored = currentSong.value
        if (musicPlayer.currentSongFlow.value == null && restored != null) {
            play(restored, startPositionMs = restoredPositionMs())
            MusicController.play(restored)
            return
        }
        val wv = attachedVideoWebView?.get()
        if (wv != null && musicPlayer.isAudioSilencedForVideo()) {
            wv.post {
                wv.evaluateJavascript("if (typeof setPlaying === 'function') { setPlaying(true); }", null)
            }
        }
        musicPlayer.resume()
        MusicController.play(currentSong.value)
    }

    fun togglePlayPause() {
        viewModelScope.launch {
            if (_isPlaying.value) {
                pause()
            } else {
                currentSong.value?.let {
                    if (musicPlayer.isPrepared() || musicPlayer.isAudioSilencedForVideo()) {
                        resumeMusic()
                    } else {
                        play(it, startPositionMs = restoredPositionMs())
                    }
                }
                _isPlaying.value = true
            }
        }
    }

    fun triggerScrollToCurrentSong() {
        val index = songs.value.indexOfFirst { it.id == currentSong.value?.id }
        if (index >= 0) {
            _scrollToIndex.value = index
        }
    }

    fun triggerScrollToSong(index: Int) {
        _scrollToIndex.value = index
    }

    fun clearScrollToIndex() {
        _scrollToIndex.value = null
    }

    fun seekToFraction(fraction: Float) {
        viewModelScope.launch {
            val clampedFraction = fraction.coerceIn(0f, 1f)
            val duration = musicPlayer.durationFlow.value.takeIf { it > 0 }
                ?: currentSong.value?.duration?.takeIf { it > 0 }
                ?: 0L
            val newPosition = (duration * clampedFraction).toLong()
            val wv = attachedVideoWebView?.get()
            if (wv != null && musicPlayer.isAudioSilencedForVideo()) {
                val secStr = String.format(java.util.Locale.US, "%.2f", newPosition / 1000f)
                val fracStr = String.format(java.util.Locale.US, "%.4f", clampedFraction)
                wv.post {
                    wv.evaluateJavascript(
                        "if (typeof seekToFraction === 'function') { seekToFraction($fracStr); } else if (typeof seekToTime === 'function') { seekToTime($secStr); }",
                        null
                    )
                }
                musicPlayer.updateVideoPlaybackState(_isPlaying.value, newPosition, duration)
            } else {
                musicPlayer.seekTo(newPosition)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val clampedPos = positionMs.coerceAtLeast(0L)
        val duration = musicPlayer.durationFlow.value.takeIf { it > 0 }
            ?: currentSong.value?.duration?.takeIf { it > 0 }
            ?: 0L
        val wv = attachedVideoWebView?.get()
        if (wv != null && musicPlayer.isAudioSilencedForVideo()) {
            val secStr = String.format(java.util.Locale.US, "%.2f", clampedPos / 1000f)
            wv.post {
                wv.evaluateJavascript("if (typeof seekToTime === 'function') { seekToTime($secStr); }", null)
            }
            musicPlayer.updateVideoPlaybackState(_isPlaying.value, clampedPos, duration)
        } else {
            musicPlayer.seekTo(clampedPos)
        }
    }

    fun syncCurrentPlayingFromPlayer() {
        val currentMediaId = musicPlayer.getCurrentMediaId() ?: return
        val index = songs.value.indexOfFirst { it.path == currentMediaId }
        if (index != -1) {
            _currentSong.value = songs.value[index]
            _scrollToIndex.value = index
        }
    }

    private val _deleteRequest = MutableStateFlow<DeleteRequest?>(null)
    /** Set when Android needs the user's approval before a file can be deleted. */
    val deleteRequest: StateFlow<DeleteRequest?> = _deleteRequest.asStateFlow()

    fun deleteSong(song: Song) {
        viewModelScope.launch(Dispatchers.IO) {
            if (song.isStream() || deleteSongFile(song)) {
                removeDeletedSong(song)
            } else {
                requestDeleteApproval(song)
            }
        }
    }

    fun onDeleteRequestResult(approved: Boolean) {
        val request = _deleteRequest.value ?: return
        _deleteRequest.value = null
        if (!approved) return
        viewModelScope.launch(Dispatchers.IO) {
            // The system dialog already deleted the file; after a permission grant we delete it here
            if (deleteSongFile(request.song)) removeDeletedSong(request.song) else notifyDeleteFailed(request.song)
        }
    }

    private suspend fun requestDeleteApproval(song: Song) {
        val app = getApplication<Application>()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val uri = findMediaStoreUri(song.path)
            val sender = if (uri != null) {
                runCatching { MediaStore.createDeleteRequest(app.contentResolver, listOf(uri)).intentSender }.getOrNull()
            } else null
            if (sender != null) _deleteRequest.value = DeleteRequest(song, sender) else notifyDeleteFailed(song)
        } else {
            val granted = ContextCompat.checkSelfPermission(app, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            if (granted) notifyDeleteFailed(song) else _deleteRequest.value = DeleteRequest(song, null)
        }
    }

    private suspend fun notifyDeleteFailed(song: Song) = withContext(Dispatchers.Main) {
        android.widget.Toast.makeText(
            getApplication(), "Couldn't delete \"${song.title}\" from storage", android.widget.Toast.LENGTH_LONG
        ).show()
    }

    private fun findMediaStoreUri(path: String): android.net.Uri? = try {
        getApplication<Application>().contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Media._ID),
            "${MediaStore.Audio.Media.DATA} = ?",
            arrayOf(path),
            null
        )?.use {
            if (it.moveToFirst()) ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, it.getLong(0)) else null
        }
    } catch (_: Exception) {
        null
    }

    /** Deletes the file and its MediaStore row. Returns whether the file is really gone. */
    private fun deleteSongFile(song: Song): Boolean {
        val app = getApplication<Application>()
        val file = File(song.path)
        try { file.delete() } catch (_: Exception) {}
        try {
            findMediaStoreUri(song.path)?.let { app.contentResolver.delete(it, null, null) }
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore deletion failed: ${e.message}")
        }
        if (file.exists()) return false
        // Prune stale OS index records so rescans don't resurrect the track
        try { MediaScannerConnection.scanFile(app, arrayOf(song.path), null, null) } catch (_: Exception) {}
        return true
    }

    private suspend fun removeDeletedSong(song: Song) {
        try {
            songDao.delete(song)
            songDao.deleteByPath(song.path)
            StreamDownloadManager.onSongDeleted(getApplication(), song)
        } catch (e: Exception) {
            Log.w(TAG, "Cleanup after delete failed: ${e.message}")
        }

        withContext(Dispatchers.Main) {
            val isCurrentSong = _currentSong.value?.id == song.id
            val queue = if (_isShuffleOn.value) activeShuffledSongs.toList() else activePlaylist
            val deletedIndex = queue.indexOfFirst { it.id == song.id }

            originalSongs = originalSongs.filter { it.id != song.id }
            activePlaylist = activePlaylist.filter { it.id != song.id }
            activeShuffledSongs = activeShuffledSongs.filter { it.id != song.id }.toMutableList()
            shuffledSongs = activeShuffledSongs
            _userQueue.value = _userQueue.value.filter { it.id != song.id }
            _songs.value = _songs.value.filter { it.id != song.id }

            val remaining = queue.filter { it.id != song.id }
            if (isCurrentSong) {
                // The song that filled the deleted slot, or the new last one
                val nextSong = remaining.getOrNull(deletedIndex.coerceAtLeast(0)) ?: remaining.lastOrNull()
                if (nextSong != null) {
                    play(nextSong, playlist = activePlaylist)
                    MusicController.play(nextSong)
                } else {
                    musicPlayer.stop()
                    _currentSong.value = null
                    _isPlaying.value = false
                    MusicController.pause()
                }
            } else {
                val currentId = _currentSong.value?.id
                musicPlayer.setPlaylist(remaining, remaining.indexOfFirst { it.id == currentId }.coerceAtLeast(0))
            }
            updateFolderList()
        }
    }

    override fun onCleared() {
        super.onCleared()
        // A newer ViewModel may already have taken over; only detach our own hooks
        if (musicPlayer.onCompletion === completionHandler) musicPlayer.onCompletion = null
        com.aashik.music.service.NotificationPlaybackService.instance?.clearViewModel(this)
        sleepTimerJob?.cancel()
        // The timer must still stop playback that carries on without a UI
        musicPlayer.scheduleSleepPause(_sleepTimerRemainingSec.value)
        try {
            usbReceiver?.let { getApplication<Application>().unregisterReceiver(it) }
            usbReceiver = null
        } catch (_: Exception) {}
        try {
            locationManager?.removeUpdates(locationListener)
            locationManager = null
        } catch (_: Exception) {}
    }
}
