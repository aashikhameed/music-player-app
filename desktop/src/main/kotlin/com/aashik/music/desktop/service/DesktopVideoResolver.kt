package com.aashik.music.desktop.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/** Finds the music video for a song (same queries and scoring as the Android OnlineVideoResolver). */
object DesktopVideoResolver {
    private val videoCache = ConcurrentHashMap<String, String>()
    private val VIDEO_ID_REGEX = Regex("""[a-zA-Z0-9_-]{11}""")

    private val SEARCH_API_URL = String(java.util.Base64.getDecoder().decode("aHR0cHM6Ly93d3cueW91dHViZS5jb20veW91dHViZWkvdjEvc2VhcmNoP3ByZXR0eVByaW50PWZhbHNl"), Charsets.UTF_8)
    private val HTTP_USER_AGENT = String(java.util.Base64.getDecoder().decode("TW96aWxsYS81LjAgKFdpbmRvd3MgTlQgMTAuMDsgV2luNjQ7IHg2NCkgQXBwbGVXZWJLaXQvNTM3LjM2IChLSFRNTCwgbGlrZSBHZWNrbykgQ2hyb21lLzEyNC4wLjAuMCBTYWZhcmkvNTM3LjM2"), Charsets.UTF_8)
    private val FROM_REGEX = Regex("""(?i)\(From\s+["']?[^"'\)]+["']?\)""")
    private val BRACKET_FROM_REGEX = Regex("""(?i)\[From\s+[^\]]+\]""")
    private val REPRISE_REGEX = Regex("""(?i)\(Reprise\)|\[Reprise\]""")
    private val REMIX_REGEX = Regex("""(?i)\(Remix\)|\[Remix\]""")
    private val OFFICIAL_REGEX = Regex("""(?i)\(Official.*?\)""")
    private val BRACKET_REGEX = Regex("""\(.*?\)|\[.*?\]""")
    private val PIPE_REGEX = Regex("""(?i)\|.*""")
    private val FEAT_REGEX = Regex("""(?i)\b(feat\.|ft\.).*""")
    private val VIEWS_REGEX = Regex("""(?i)[•·]\s*\d+.*views.*""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    private data class VideoCandidate(val id: String, val title: String, val channel: String)

    suspend fun resolveVideoId(title: String, artist: String): String? = withContext(Dispatchers.IO) {
        val cleanTitle = title
            .replace(FROM_REGEX, "")
            .replace(BRACKET_FROM_REGEX, "")
            .replace(REPRISE_REGEX, "")
            .replace(REMIX_REGEX, "")
            .replace(OFFICIAL_REGEX, "")
            .replace(PIPE_REGEX, "")
            .replace(FEAT_REGEX, "")
            .replace(BRACKET_REGEX, "")
            .replace("&amp;", "&")
            .replace(WHITESPACE_REGEX, " ")
            .trim()

        var cleanArtist = artist
            .replace(VIEWS_REGEX, "")
            .replace(BRACKET_REGEX, "")
            .replace("&amp;", "&")
            .replace(WHITESPACE_REGEX, " ")
            .trim()

        if (cleanArtist.equals("<unknown>", ignoreCase = true) ||
            cleanArtist.equals("Unknown Artist", ignoreCase = true) ||
            cleanArtist.equals("Unknown Album", ignoreCase = true)) {
            cleanArtist = ""
        }

        val cacheKey = "$cleanTitle::$cleanArtist".lowercase()
        videoCache[cacheKey]?.let { return@withContext it }

        // Multiple query strategies in order of precision: prioritize official music video over static album art
        val queries = mutableListOf<String>()
        if (cleanArtist.isNotBlank()) {
            queries.add("$cleanTitle $cleanArtist official video")
            queries.add("$cleanTitle $cleanArtist video song")
            queries.add("$cleanTitle $cleanArtist")
        } else {
            queries.add("$cleanTitle official video")
            queries.add("$cleanTitle video song")
            queries.add(cleanTitle)
        }

        for (query in queries) {
            val videoId = searchOnlineForVideo(query, cleanTitle, cleanArtist)
            if (videoId != null && VIDEO_ID_REGEX.matches(videoId)) {
                videoCache[cacheKey] = videoId
                return@withContext videoId
            }
        }

        null
    }

    private fun searchOnlineForVideo(query: String, songTitle: String, artist: String): String? {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(SEARCH_API_URL)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", HTTP_USER_AGENT)
            }

            val escapedQuery = query.replace("\\", "\\\\").replace("\"", "\\\"")
            val payload = """{"context":{"client":{"clientName":"WEB","clientVersion":"2.20240101.01.00","hl":"en","gl":"US"}},"query":"$escapedQuery"}"""
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            if (conn.responseCode in 200..299) {
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                return parseBestVideoRenderer(response, songTitle, artist)
            }
        } catch (e: Exception) {
            println("[Video] search failed: ${e.message}")
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
        return null
    }

    /** Letters and digits only, so spacing and punctuation don't stop a title from matching. */
    private fun normalize(text: String) = text.lowercase().filter { it.isLetterOrDigit() }

    /**
     * The best-scoring video that is named after the song, preferring one that also names the artist; null when
     * none is named after it (a "video song" for a different track is worse than no video).
     */
    private fun pickCandidate(candidates: List<VideoCandidate>, songTitle: String, artist: String): String? {
        val wanted = normalize(songTitle)
        if (wanted.isEmpty()) return null
        val artists = artist.split(',', '&').map(::normalize).filter { it.length > 2 }
        fun rank(c: VideoCandidate): Int {
            val named = normalize(c.title + c.channel)
            return scoreCandidate(c.title, c.channel) + if (artists.any { it in named }) 40 else 0
        }
        return candidates
            .filter { wanted in normalize(it.title) && scoreCandidate(it.title, it.channel) > -100 }
            .maxByOrNull(::rank)?.id
    }

    private fun parseBestVideoRenderer(jsonString: String, songTitle: String, artist: String): String? {
        try {
            val json = org.json.JSONObject(jsonString)
            val contents = json.optJSONObject("contents")
                ?.optJSONObject("twoColumnSearchResultsRenderer")
                ?.optJSONObject("primaryContents")
                ?.optJSONObject("sectionListRenderer")
                ?.optJSONArray("contents")

            if (contents != null) {
                val candidates = mutableListOf<VideoCandidate>()
                for (s in 0 until contents.length()) {
                    val section = contents.optJSONObject(s) ?: continue
                    val items = section.optJSONObject("itemSectionRenderer")?.optJSONArray("contents") ?: continue
                    for (i in 0 until items.length()) {
                        val it = items.optJSONObject(i) ?: continue
                        val vr = it.optJSONObject("videoRenderer") ?: continue
                        val vid = vr.optString("videoId")
                        if (vid.length == 11) {
                            val vtitle = vr.optJSONObject("title")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text") ?: ""
                            val channel = vr.optJSONObject("ownerText")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text") ?: ""
                            candidates.add(VideoCandidate(vid, vtitle, channel))
                        }
                    }
                }

                return pickCandidate(candidates, songTitle, artist)
            }
        } catch (_: Exception) {}

        return null
    }

    private fun scoreCandidate(vtitle: String, channel: String): Int {
        val vtLower = vtitle.lowercase()
        val chLower = channel.lowercase()
        // Strictly penalize Topic channels (Art Tracks with static album art!)
        if (chLower.endsWith("- topic") || chLower.contains(" - topic")) {
            return -100
        }
        if (vtLower.contains("official audio") || vtLower.contains("audio song") || vtLower.contains("(audio)")) {
            return -50
        }
        var score = 0
        if (vtLower.contains("official music video") || vtLower.contains("official video") ||
            vtLower.contains("video song") || vtLower.contains("music video") || vtLower.contains("full video")) {
            score += 50
        } else if (vtLower.contains("video") || vtLower.contains("visualizer") || vtLower.contains("mv")) {
            score += 30
        }
        if (vtLower.contains("lyric")) {
            score += 15
        }
        if (chLower.contains("vevo") || chLower.contains("records") || chLower.contains("music") || chLower.contains("tv")) {
            score += 10
        }
        return score
    }
}
