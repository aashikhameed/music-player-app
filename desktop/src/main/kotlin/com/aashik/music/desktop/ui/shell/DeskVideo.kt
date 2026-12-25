package com.aashik.music.desktop.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aashik.music.desktop.audio.DesktopAudioPlayer
import com.aashik.music.desktop.audio.VideoControl
import com.aashik.music.desktop.model.DesktopSong
import com.aashik.music.desktop.service.DesktopVideoResolver
import com.aashik.music.desktop.video.NativeVideo
import kotlinx.coroutines.delay
import java.util.Base64

private fun decode(value: String) = String(Base64.getDecoder().decode(value), Charsets.UTF_8)
private val IFRAME_SCRIPT_URL = decode("aHR0cHM6Ly93d3cueW91dHViZS5jb20vaWZyYW1lX2FwaQ==")
private val NOCOOKIE_HOST = decode("aHR0cHM6Ly93d3cueW91dHViZS1ub2Nvb2tpZS5jb20=")
private val IFRAME_READY_FN = decode("b25Zb3VUdWJlSWZyYW1lQVBJUmVhZHk=")

private val webControl = object : VideoControl {
    override fun setPlaying(playing: Boolean) = NativeVideo.eval("if (window.player && player.playVideo) { ${if (playing) "player.playVideo()" else "player.pauseVideo()"} }")
    override fun seekTo(positionMs: Long) = NativeVideo.eval("if (window.player && player.seekTo) player.seekTo(${positionMs / 1000.0}, true)")
    override fun setVolume(volume: Float) = NativeVideo.eval("if (window.player && player.setVolume) player.setVolume(${(volume * 100).toInt()})")
}

/** [videoId] is validated by the resolver, so it is safe to place in the script. */
private fun playerPage(videoId: String, startSeconds: Long) = """
<!DOCTYPE html><html><head><meta name="referrer" content="strict-origin-when-cross-origin">
<style>html,body,#player{margin:0;width:100%;height:100%;background:#000;overflow:hidden}</style></head>
<body><div id="player"></div><script src="$IFRAME_SCRIPT_URL"></script><script>
function post(m) { window.webkit.messageHandlers.app.postMessage(m); }
window['$IFRAME_READY_FN'] = function() {
  window.player = new YT.Player('player', {
    host: '$NOCOOKIE_HOST', videoId: '$videoId', width: '100%', height: '100%',
    playerVars: { controls: 0, playsinline: 1, rel: 0, modestbranding: 1, start: $startSeconds, origin: '$NOCOOKIE_HOST' },
    events: {
      onReady: function() { post('ready'); },
      onStateChange: function(e) { post('state ' + e.data); },
      onError: function(e) { post('error ' + e.data); }
    }
  });
  setInterval(function() {
    if (player.getPlayerState && player.getPlayerState() === 1) post('time ' + player.getCurrentTime() + ' ' + player.getDuration());
  }, 250);
};
</script></body></html>
"""

/**
 * Full-window video for the current song, above the player bar (which stays in charge of play / pause, seek,
 * volume and skipping). Falls back to the song's audio when there is no playable video.
 */
@Composable
internal fun DeskVideoScreen(song: DesktopSong, hidden: Boolean, onClose: () -> Unit) {
    val plays by DesktopAudioPlayer.playCount.collectAsState()
    var message by remember { mutableStateOf("Finding video…") }
    var ready by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        DesktopAudioPlayer.holdForVideo = true
        onDispose {
            DesktopAudioPlayer.holdForVideo = false
            if (NativeVideo.available) NativeVideo.close()
            DesktopAudioPlayer.detachVideo()
        }
    }
    LaunchedEffect(song.id, plays) {
        ready = false
        message = "Finding video…"
        fun giveUp(reason: String) {
            ready = false
            message = reason
            if (NativeVideo.available) NativeVideo.close()
            DesktopAudioPlayer.detachVideo()
        }
        if (!NativeVideo.available) return@LaunchedEffect giveUp("Video isn't available on this computer")
        NativeVideo.close()
        val id = DesktopVideoResolver.resolveVideoId(song.title, song.artist)
            ?: return@LaunchedEffect giveUp("No video found for this song")
        NativeVideo.load(playerPage(id, DesktopAudioPlayer.currentPositionMs.value / 1000), NOCOOKIE_HOST)
        var waitedMs = 0
        while (true) {
            delay(200)
            for (event in NativeVideo.poll().lineSequence()) {
                val parts = event.split(' ')
                when (parts[0]) {
                    "ready" -> {
                        ready = true
                        DesktopAudioPlayer.attachVideo(webControl)
                        webControl.setVolume(DesktopAudioPlayer.volume.value)
                        webControl.setPlaying(DesktopAudioPlayer.isPlaying.value)
                    }
                    "state" -> when (parts.getOrNull(1)) {
                        "1" -> DesktopAudioPlayer.onVideoPlaying(true)
                        "2" -> DesktopAudioPlayer.onVideoPlaying(false)
                        "0" -> DesktopAudioPlayer.onVideoEnded()
                    }
                    "time" -> DesktopAudioPlayer.onVideoProgress(
                        ((parts.getOrNull(1)?.toDoubleOrNull() ?: 0.0) * 1000).toLong(),
                        ((parts.getOrNull(2)?.toDoubleOrNull() ?: 0.0) * 1000).toLong()
                    )
                    "error" -> return@LaunchedEffect giveUp("This video can't be played here")
                }
            }
            if (!ready) {
                waitedMs += 200
                if (waitedMs >= 15_000) return@LaunchedEffect giveUp("The video didn't load")
            }
        }
    }
    LaunchedEffect(ready, hidden) { if (NativeVideo.available) NativeVideo.setVisible(ready && !hidden) }

    val density = LocalDensity.current.density
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { } }) {
        // Top strip stays clear for the window buttons and Close.
        Box(
            Modifier.fillMaxSize().padding(top = 48.dp, bottom = BarHeight + BarBottom * 2).onGloballyPositioned {
                if (NativeVideo.available) {
                    val at = it.positionInWindow()
                    NativeVideo.setFrame((at.x / density).toDouble(), (at.y / density).toDouble(), (it.size.width / density).toDouble(), (it.size.height / density).toDouble())
                }
            },
            Alignment.Center
        ) {
            if (!ready) Text(message, color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp)
        }
        DeskIconButton(Icons.Rounded.Close, onClose, Modifier.align(Alignment.TopEnd).padding(8.dp), size = 34.dp, glyph = 20.dp, tint = Color.White)
    }
}
