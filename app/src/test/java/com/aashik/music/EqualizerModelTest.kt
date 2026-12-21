package com.aashik.music

import com.aashik.music.utils.b64u

import com.aashik.music.model.Song
import com.aashik.music.provider.LocalFileSourceProvider
import com.aashik.music.provider.OnlineStreamSourceProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for Equalizer and MediaSourceProvider abstractions.
 */
class EqualizerModelTest {

    @Test
    fun testBalanceFaderClamping() {
        assertEquals(-1.0f, (-1.5f).coerceIn(-1.0f, 1.0f), 0.001f)
        assertEquals(1.0f, (2.0f).coerceIn(-1.0f, 1.0f), 0.001f)
        assertEquals(0.35f, (0.35f).coerceIn(-1.0f, 1.0f), 0.001f)
    }

    @Test
    fun testLocalFileSourceProvider() = runBlocking {
        val provider = LocalFileSourceProvider()
        assertEquals("local_storage", provider.providerId)

        val localSong = Song(
            id = "1",
            title = "Test Song",
            artist = "Test Artist",
            album = "Test Album",
            path = "/storage/emulated/0/Music/song.mp3",
            duration = 180000L
        )
        assertTrue(provider.isOfflineAvailable(localSong))
        assertEquals("/storage/emulated/0/Music/song.mp3", provider.getStreamUri(localSong))

        val streamSong = Song(
            id = "2",
            title = "Stream Song",
            artist = "Stream Artist",
            album = "Stream Album",
            path = b64u("aHR0cHM6Ly9leGFtcGxlLmNvbS9zdHJlYW0ubXAz"),
            duration = 0L
        )
        assertFalse(provider.isOfflineAvailable(streamSong))
        assertNull(provider.getStreamUri(streamSong))
    }

    @Test
    fun testOnlineStreamSourceProvider() = runBlocking {
        val provider = OnlineStreamSourceProvider()
        assertEquals("online_stream", provider.providerId)

        val streamSong = Song(
            id = "3",
            title = "Radio Station",
            artist = "Radio",
            album = "Live",
            path = b64u("aHR0cDovL3N0cmVhbS5leGFtcGxlLmNvbS9saXZlLmFhYw=="),
            duration = 0L
        )
        assertFalse(provider.isOfflineAvailable(streamSong))
        assertEquals(b64u("aHR0cDovL3N0cmVhbS5leGFtcGxlLmNvbS9saXZlLmFhYw=="), provider.getStreamUri(streamSong))

        val localSong = Song(
            id = "4",
            title = "Local Song",
            artist = "Local Artist",
            album = "Local Album",
            path = "/storage/emulated/0/Music/track.flac",
            duration = 240000L
        )
        assertNull(provider.getStreamUri(localSong))
    }
}

