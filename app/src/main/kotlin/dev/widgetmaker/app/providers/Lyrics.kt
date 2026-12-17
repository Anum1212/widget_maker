package dev.widgetmaker.app.providers

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Synced lyrics from LRCLIB (lrclib.net), a free lyrics library that needs no account.
 * Only the song's title, artist and length are sent, and only for designs that show lyrics.
 * Each song is looked up once per app run; songs with no lyrics (podcasts, most videos) are
 * remembered too, so they aren't asked for again.
 */
object Lyrics {
    data class Line(val atMs: Long, val text: String)

    /** Goes up whenever a lookup finishes, so screens redraw with the new line. */
    val version = MutableStateFlow(0)

    /** Called when a lookup finishes; the media listener sets it to redraw the home screen. */
    @Volatile var onLoaded: (() -> Unit)? = null

    private val cache = ConcurrentHashMap<String, List<Line>>()
    private val asking = ConcurrentHashMap.newKeySet<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Longer than this is a podcast or a long video, not a song. */
    private const val LONGEST_SONG_MS = 15 * 60_000L

    /**
     * The line being sung at the song's current position. "♪" between verses, null before the
     * first line or when the song has no synced lyrics (yet: the first call starts the lookup).
     */
    fun lineAt(m: MediaInfo): String? {
        if (m.durationMs > LONGEST_SONG_MS) return null
        val (artist, title) = clean(m.title, m.artist)
        if (title.isBlank()) return null
        val key = "${artist.lowercase()}|${title.lowercase()}"
        val lines = cache[key] ?: return null.also { fetch(key, artist, title, m.album, m.durationMs) }
        val now = lines.lastOrNull { it.atMs <= m.positionMs + 250 } ?: return null
        return now.text.ifBlank { "♪" }
    }

    private fun fetch(key: String, artist: String, title: String, album: String, durationMs: Long) {
        if (!asking.add(key)) return
        scope.launch {
            val found = runCatching { lookUp(artist, title, album, durationMs) }
            // A network failure is tried again on a later song change; "not found" is final.
            found.onSuccess { cache[key] = it }
            asking.remove(key)
            if (found.isSuccess) {
                version.value++
                onLoaded?.invoke()
            }
        }
    }

    private fun lookUp(artist: String, title: String, album: String, durationMs: Long): List<Line> {
        val q = buildString {
            append("track_name=").append(enc(title))
            if (artist.isNotBlank()) append("&artist_name=").append(enc(artist))
            if (album.isNotBlank()) append("&album_name=").append(enc(album))
            if (durationMs > 0) append("&duration=").append(durationMs / 1000)
        }
        get("https://lrclib.net/api/get?$q")?.let { JSONObject(it).optString("syncedLyrics").takeIf(String::isNotBlank) }?.let { return parse(it) }
        // No exact match (videos often run longer than the song): search and take the closest length.
        val s = "track_name=${enc(title)}" + if (artist.isNotBlank()) "&artist_name=${enc(artist)}" else ""
        val results = get("https://lrclib.net/api/search?$s")?.let(::JSONArray) ?: return emptyList()
        val best = (0 until results.length()).map(results::getJSONObject)
            .filter { it.optString("syncedLyrics").isNotBlank() }
            .minByOrNull { if (durationMs > 0) kotlin.math.abs(it.optDouble("duration", 0.0) * 1000 - durationMs) else 0.0 }
        return best?.optString("syncedLyrics")?.let(::parse).orEmpty()
    }

    /** The response body, null for "not found". Throws on network errors. */
    private fun get(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "WidgetStudio (Android widget app)")
        try {
            if (c.responseCode == 404) return null
            if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private val stamp = Regex("""\[(\d{1,3}):(\d{1,2}(?:[.:]\d{1,3})?)]""")

    /** Reads .lrc text: "[01:23.45] words". A line may carry several time stamps. */
    fun parse(lrc: String): List<Line> = lrc.lineSequence().flatMap { raw ->
        val stamps = stamp.findAll(raw).toList()
        val text = raw.substring(stamps.lastOrNull()?.range?.last?.plus(1) ?: 0).trim()
        stamps.map { s ->
            val min = s.groupValues[1].toLong()
            val sec = s.groupValues[2].replace(':', '.').toDouble()
            Line(min * 60_000 + (sec * 1000).toLong(), text)
        }
    }.sortedBy { it.atMs }.toList()

    private val noise = Regex(
        """\s*[(\[][^)\]]*\b(official|lyrics?|audio|video|visuali[sz]er|hd|hq|4k|8k|m/?v|remaster(ed)?|explicit|clean|color coded|full song)\b[^)\]]*[)\]]""",
        RegexOption.IGNORE_CASE,
    )
    private val channelSuffix = Regex("""(\s*-\s*Topic|VEVO|\s*Official)$""", RegexOption.IGNORE_CASE)

    /**
     * Turns a YouTube-style title into (artist, title). Strips "(Official Video)", "[Lyrics]",
     * "(4K)", "| Audio" and the like, and splits "Artist - Title" when the artist field is just a
     * channel name such as "AdeleVEVO" or "Adele - Topic".
     */
    fun clean(rawTitle: String, rawArtist: String): Pair<String, String> {
        var title = rawTitle.replace(noise, "").substringBefore(" | ").replace(Regex("""\s*#\w+"""), "").trim()
        val channel = rawArtist.trim()
        var artist = channel.replace(channelSuffix, "").trim()
        val dash = Regex("""\s+[-–—]\s+""").find(title)
        if (dash != null) {
            val left = title.substring(0, dash.range.first).trim()
            val right = title.substring(dash.range.last + 1).trim()
            val isChannel = channel.isBlank() || channelSuffix.containsMatchIn(channel) || left.contains(artist, ignoreCase = true) || artist.contains(left, ignoreCase = true)
            if (isChannel && left.isNotBlank() && right.isNotBlank()) {
                artist = left
                title = right
            }
        }
        return artist to title.trim('"', '\'', ' ')
    }
}
