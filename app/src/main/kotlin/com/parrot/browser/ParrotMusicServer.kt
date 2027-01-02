package com.parrot.browser

import android.content.Context
import android.os.Environment
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

object ParrotMusicServer {
    const val PORT = 47826
    private val started = AtomicBoolean(false)
    private val pool = Executors.newCachedThreadPool()
    private val streamCache = ConcurrentHashMap<String, Pair<String, Long>>()
    private val accountStore = ConcurrentHashMap<String, String>()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var onNowPlaying: ((title: String, artist: String, url: String, platform: String, thumbnail: String, playing: Boolean) -> Unit)? = null

    fun start(
        context: Context,
        nowPlayingCb: (title: String, artist: String, url: String, platform: String, thumbnail: String, playing: Boolean) -> Unit
    ) {
        appContext = context.applicationContext
        onNowPlaying = nowPlayingCb
        if (!started.compareAndSet(false, true)) return
        Thread {
            runCatching {
                val server = ServerSocket(PORT, 32, InetAddress.getByName("127.0.0.1"))
                while (true) {
                    val client = server.accept()
                    pool.execute { handleClient(client) }
                }
            }.onFailure {
                started.set(false)
            }
        }.apply { isDaemon = true; name = "ParrotMusicServer" }.start()
    }

    private data class TrackItem(
        val id: String,
        val title: String,
        val artist: String,
        val duration: String,
        val durationSecs: Double,
        val viewsText: String,
        val viewsNum: Long,
        val thumbnail: String,
        val isOfficial: Boolean,
        val shareUrl: String,
        val score: Int
    ) {
        fun toJson(mode: String): JSONObject = JSONObject().apply {
            put("id", id)
            put("title", title)
            put("artist", artist)
            put("album", "")
            put("duration", duration)
            put("duration_secs", durationSecs)
            put("views_text", viewsText)
            put("views_num", viewsNum)
            put("thumbnail", thumbnail)
            put("is_official", isOfficial)
            put("has_video", true)
            put("source", mode)
            put("share_url", shareUrl)
            put("score", score)
        }
    }

    private fun parseViewsCount(s: String): Long {
        val low = s.lowercase(Locale.ROOT).replace(',', '.')
        val numStr = buildString {
            for (ch in low) {
                if (ch.isDigit() || ch == '.') append(ch)
                else if (isNotEmpty()) break
            }
        }
        val base = numStr.toDoubleOrNull() ?: return 0L
        return when {
            low.contains("mil millones") || low.contains("b views") -> (base * 1_000_000_000.0).toLong()
            low.contains(" m") || low.contains("m ") || low.contains("mill") || low.contains("m views") -> (base * 1_000_000.0).toLong()
            low.contains(" k") || low.contains("k ") || low.contains("mil ") || low.contains("k views") -> (base * 1_000.0).toLong()
            else -> base.toLong()
        }
    }

    private fun parseDurationSecs(dur: String): Double {
        val parts = dur.split(":").mapNotNull { it.trim().toDoubleOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60.0 + parts[1]
            3 -> parts[0] * 3600.0 + parts[1] * 60.0 + parts[2]
            else -> 0.0
        }
    }

    private fun scoreTrack(query: String, title: String, artist: String, durSecs: Double): Pair<Int, Boolean> {
        val q = query.lowercase(Locale.ROOT)
        val t = title.lowercase(Locale.ROOT)
        val a = artist.lowercase(Locale.ROOT)
        var score = 20
        var official = false
        if (a.contains(" - topic")) { score += 48; official = true }
        if (a.contains("vevo") || t.contains("official audio") || t.contains("audio oficial")) { score += 40; official = true }
        if (t.contains("official video") || t.contains("official music video") || t.contains("video oficial")) { score += 34; official = true }
        if (t.contains("lyrics") || t.contains("letra")) score += 12

        val noisy = listOf(
            "cover", "karaoke", "instrumental", "8d audio", "slowed", "reverb",
            "nightcore", "sped up", "parody", "parodia", "tribute", "piano version",
            "guitar lesson", "tutorial", "reaction", "reacción", "live cover", "chipmunk"
        )
        for (bad in noisy) {
            if ((t.contains(bad) || a.contains(bad)) && !q.contains(bad)) score -= 65
        }
        if ((t.contains("remix") || t.contains("mashup")) && !q.contains("remix") && !q.contains("mashup")) score -= 22
        q.split(Regex("\\s+")).filter { it.length >= 2 }.forEach { tok ->
            if (t.contains(tok)) score += 10
            if (a.contains(tok)) score += 8
        }
        if (durSecs in 75.0..720.0) score += 10
        else if (durSecs > 0.0 && durSecs < 45.0) score -= 25
        return score to official
    }

    private fun resolveSpotifyOembed(url: String): String? = runCatching {
        val enc = URLEncoder.encode(url, "UTF-8")
        val conn = (URL("https://open.spotify.com/oembed?url=$enc").openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        conn.disconnect()
        JSONObject(body).optString("title", "").trim().takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun collectByKey(node: Any?, key: String, out: MutableList<JSONObject>) {
        when (node) {
            is JSONObject -> {
                if (node.has(key)) {
                    node.optJSONObject(key)?.let { out.add(it) }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectByKey(node.opt(keys.next()), key, out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectByKey(node.opt(i), key, out)
                }
            }
        }
    }

    private fun searchOfficialTracks(rawQuery: String, mode: String): List<TrackItem> {
        var query = rawQuery.trim()
        if (query.isEmpty()) return emptyList()
        if (query.contains("open.spotify.com/")) {
            resolveSpotifyOembed(query)?.let { query = it }
        }
        val all = mutableListOf<TrackItem>()

        // 1. YouTube Music InnerTube WEB_REMIX
        runCatching {
            val payload = JSONObject().apply {
                put("context", JSONObject().put("client", JSONObject().apply {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", "1.20250101.01.00")
                    put("hl", "es")
                    put("gl", "US")
                }))
                put("query", query)
            }.toString()
            val conn = (URL("https://music.youtube.com/youtubei/v1/search?prettyPrint=false").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7000
                readTimeout = 7000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Origin", "https://music.youtube.com")
                setRequestProperty("Referer", "https://music.youtube.com/")
                setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/134.0.0.0 Safari/537.36")
            }
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val items = mutableListOf<JSONObject>()
            collectByKey(JSONObject(body), "musicResponsiveListItemRenderer", items)
            for (item in items) {
                val vid = item.optJSONObject("playlistItemData")?.optString("videoId", "").orEmpty()
                if (vid.length != 11) continue
                val cols = item.optJSONArray("flexColumns") ?: continue
                val title = cols.optJSONObject(0)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text", "")?.trim().orEmpty()
                if (title.isEmpty()) continue
                val runs = cols.optJSONObject(1)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")?.optJSONArray("runs")
                val texts = mutableListOf<String>()
                if (runs != null) {
                    for (i in 0 until runs.length()) {
                        val s = runs.optJSONObject(i)?.optString("text", "")?.trim().orEmpty()
                        if (s.isNotEmpty() && s != "•" && s != "·" && s != "Canción" && s != "Song" && s != "Video") texts.add(s)
                    }
                }
                val artist = texts.firstOrNull().orEmpty().ifBlank { "Artista oficial" }
                val dur = texts.lastOrNull()?.takeIf { it.contains(":") && it.all { c -> c.isDigit() || c == ':' } } ?: "3:30"
                val thumbs = item.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
                    ?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                val thumb = thumbs?.optJSONObject(thumbs.length() - 1)?.optString("url", "").orEmpty()
                    .ifBlank { "https://i.ytimg.com/vi/$vid/hqdefault.jpg" }
                val durSecs = parseDurationSecs(dur)
                val (sc0, _) = scoreTrack(query, title, artist, durSecs)
                val share = if (mode == "spotify") {
                    "https://open.spotify.com/search/${URLEncoder.encode("$title $artist", "UTF-8")}"
                } else {
                    "https://music.youtube.com/watch?v=$vid"
                }
                all.add(TrackItem(vid, title, artist, dur, durSecs, "", 500_000L, thumb, true, share, sc0 + 28))
            }
        }

        // 2. YouTube InnerTube WEB (popularity-first for mode=youtube, official audio for music)
        runCatching {
            val boosted = if (mode == "youtube" || query.contains("official", true) || query.contains("oficial", true)) query else "$query official audio"
            val payload = JSONObject().apply {
                put("context", JSONObject().put("client", JSONObject().apply {
                    put("clientName", "WEB")
                    put("clientVersion", "2.20250101.00.00")
                    put("hl", "es")
                    put("gl", "US")
                }))
                put("query", boosted)
            }.toString()
            val conn = (URL("https://www.youtube.com/youtubei/v1/search?prettyPrint=false").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7000
                readTimeout = 7000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/134.0.0.0 Safari/537.36")
            }
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val vrs = mutableListOf<JSONObject>()
            collectByKey(JSONObject(body), "videoRenderer", vrs)
            for (vr in vrs.take(24)) {
                val vid = vr.optString("videoId", "")
                if (vid.length != 11) continue
                val title = vr.optJSONObject("title")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text", "")?.trim().orEmpty()
                if (title.isEmpty()) continue
                val artistRaw = vr.optJSONObject("ownerText")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text", "YouTube")?.trim().orEmpty()
                val dur = vr.optJSONObject("lengthText")?.optString("simpleText", "3:30")?.trim().orEmpty().ifBlank { "3:30" }
                val durSecs = parseDurationSecs(dur)
                val viewsText = vr.optJSONObject("shortViewCountText")?.optString("simpleText", "").orEmpty()
                    .ifBlank { vr.optJSONObject("viewCountText")?.optString("simpleText", "").orEmpty() }
                val viewsNum = parseViewsCount(viewsText)
                val (sc, off) = if (mode == "youtube") {
                    var s = 20
                    when {
                        viewsNum >= 10_000_000L -> s += 95
                        viewsNum >= 1_000_000L -> s += 80
                        viewsNum >= 200_000L -> s += 62
                        viewsNum >= 50_000L -> s += 44
                        viewsNum >= 10_000L -> s += 24
                        viewsNum in 1L..1999L -> s -= 40
                    }
                    query.lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.length >= 2 }.forEach { tok ->
                        if (title.lowercase(Locale.ROOT).contains(tok)) s += 16
                        if (artistRaw.lowercase(Locale.ROOT).contains(tok)) s += 12
                    }
                    s to (viewsNum >= 200_000L)
                } else {
                    val (s0, o0) = scoreTrack(query, title, artistRaw, durSecs)
                    (if (viewsNum >= 1_000_000L) s0 + 18 else s0) to o0
                }
                val artist = artistRaw.removeSuffix(" - Topic")
                val share = if (mode == "spotify") {
                    "https://open.spotify.com/search/${URLEncoder.encode("$title $artist", "UTF-8")}"
                } else if (mode == "youtube") {
                    "https://www.youtube.com/watch?v=$vid"
                } else {
                    "https://music.youtube.com/watch?v=$vid"
                }
                all.add(TrackItem(vid, title, artist, dur, durSecs, viewsText, viewsNum, "https://i.ytimg.com/vi/$vid/hqdefault.jpg", off, share, sc))
            }
        }

        val best = LinkedHashMap<String, TrackItem>()
        for (tr in all) {
            if (mode == "youtube" && tr.viewsText.isEmpty() && tr.viewsNum == 500_000L) continue
            val ex = best[tr.id]
            if (ex == null || tr.score > ex.score) best[tr.id] = tr
        }
        return best.values.sortedWith(compareByDescending<TrackItem> { it.score }.thenByDescending { it.viewsNum }).take(22)
    }

    private fun resolveStreamInfoJson(videoId: String): JSONObject {
        if (videoId.length != 11) return JSONObject().put("ok", false)
        runCatching {
            val payload = JSONObject().apply {
                put("videoId", videoId)
                put("context", JSONObject().put("client", JSONObject().apply {
                    put("clientName", "ANDROID_VR")
                    put("clientVersion", "1.60.19")
                    put("deviceMake", "Oculus")
                    put("deviceModel", "Quest 3")
                    put("osName", "Android")
                    put("osVersion", "12L")
                    put("androidSdkVersion", 32)
                    put("hl", "es")
                    put("gl", "US")
                }))
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }.toString()
            val conn = (URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5500
                readTimeout = 5500
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; en_US; Quest 3; Build/SQ3A.220605.009.A1) gzip")
            }
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val sd = JSONObject(body).optJSONObject("streamingData")
            if (sd != null) {
                val qList = mutableListOf<Triple<Int, String, String>>()
                var bestVideo = ""
                var bestH = 0
                val fmts = sd.optJSONArray("formats")
                if (fmts != null) {
                    for (i in 0 until fmts.length()) {
                        val f = fmts.optJSONObject(i) ?: continue
                        val u = f.optString("url", "")
                        if (!u.startsWith("http")) continue
                        val h = f.optInt("height", 360)
                        val lbl = f.optString("qualityLabel", "${h}p").ifBlank { "${h}p" }
                        qList.add(Triple(h, lbl, u))
                        if (h >= bestH) { bestH = h; bestVideo = u }
                    }
                }
                var bestAudio = ""
                var bestBr = -1
                val adaptive = sd.optJSONArray("adaptiveFormats")
                if (adaptive != null) {
                    for (i in 0 until adaptive.length()) {
                        val f = adaptive.optJSONObject(i) ?: continue
                        val u = f.optString("url", "")
                        val mime = f.optString("mimeType", "")
                        val br = f.optInt("bitrate", 0)
                        if (u.startsWith("http") && mime.startsWith("audio/") && br > bestBr) {
                            bestBr = br; bestAudio = u
                        }
                    }
                }
                if (bestVideo.isNotEmpty() || bestAudio.isNotEmpty()) {
                    val qArr = JSONArray()
                    qList.sortedByDescending { it.first }.forEach { (h, lbl, u) ->
                        qArr.put(JSONObject().put("height", h).put("label", lbl).put("url", u))
                    }
                    return JSONObject()
                        .put("ok", true)
                        .put("video_url", bestVideo)
                        .put("audio_url", bestAudio)
                        .put("qualities", qArr)
                }
            }
        }
        return JSONObject()
            .put("ok", true)
            .put("video_url", "/api/proxy?id=$videoId&kind=video")
            .put("audio_url", "/api/proxy?id=$videoId&kind=audio")
            .put("qualities", JSONArray().put(JSONObject().put("height", 720).put("label", "Auto").put("url", "/api/proxy?id=$videoId&kind=video")))
    }

    private fun resolveInnerTubeVrStream(videoId: String, kind: String): String? = runCatching {
        val payload = JSONObject().apply {
            put("videoId", videoId)
            put("context", JSONObject().put("client", JSONObject().apply {
                put("clientName", "ANDROID_VR")
                put("clientVersion", "1.60.19")
                put("deviceMake", "Oculus")
                put("deviceModel", "Quest 3")
                put("osName", "Android")
                put("osVersion", "12L")
                put("androidSdkVersion", 32)
                put("hl", "es")
                put("gl", "US")
            }))
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }.toString()
        val conn = (URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6000
            readTimeout = 6000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; en_US; Quest 3; Build/SQ3A.220605.009.A1) gzip")
        }
        conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        conn.disconnect()
        val sd = JSONObject(body).optJSONObject("streamingData") ?: return@runCatching null
        if (kind == "video") {
            val fmts = sd.optJSONArray("formats")
            if (fmts != null) {
                var bestUrl: String? = null
                var bestH = -1
                for (i in 0 until fmts.length()) {
                    val f = fmts.optJSONObject(i) ?: continue
                    val u = f.optString("url", "")
                    val h = f.optInt("height", 0)
                    if (u.startsWith("http") && h > bestH) { bestH = h; bestUrl = u }
                }
                if (bestUrl != null) return@runCatching bestUrl
            }
        }
        val adaptive = sd.optJSONArray("adaptiveFormats")
        if (adaptive != null) {
            var bestMp4: String? = null
            var bestMp4Br = -1
            var bestAny: String? = null
            var bestAnyBr = -1
            for (i in 0 until adaptive.length()) {
                val f = adaptive.optJSONObject(i) ?: continue
                val u = f.optString("url", "")
                val mime = f.optString("mimeType", "")
                val br = f.optInt("bitrate", 0)
                if (u.startsWith("http") && mime.startsWith("audio/mp4") && br > bestMp4Br) {
                    bestMp4Br = br; bestMp4 = u
                }
                if (u.startsWith("http") && mime.startsWith("audio/") && br > bestAnyBr) {
                    bestAnyBr = br; bestAny = u
                }
            }
            if (bestMp4 != null) return@runCatching bestMp4
            if (bestAny != null) return@runCatching bestAny
        }
        val fmts = sd.optJSONArray("formats")
        if (fmts != null && fmts.length() > 0) {
            fmts.optJSONObject(0)?.optString("url", "")?.takeIf { it.startsWith("http") }
        } else null
    }.getOrNull()

    private fun resolveStreamUrl(videoId: String, kind: String): String? {
        if (videoId.length != 11) return null
        val key = "$videoId:$kind"
        streamCache[key]?.let { (u, ts) ->
            if (System.currentTimeMillis() - ts < 900_000L) return u
        }
        resolveInnerTubeVrStream(videoId, kind)?.let { direct ->
            streamCache[key] = direct to System.currentTimeMillis()
            return direct
        }
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val fmt = if (kind == "video") "best[ext=mp4][height<=720]/best[ext=mp4]/best" else "bestaudio[ext=m4a]/bestaudio/best"
        val resolved = runCatching {
            val req = YoutubeDLRequest(watchUrl).apply {
                addOption("-g")
                addOption("--no-warnings")
                addOption("--no-playlist")
                addOption("-f", fmt)
            }
            val resp = YoutubeDL.getInstance().execute(req, null, null)
            resp.out.lineSequence().map { it.trim() }.firstOrNull { it.startsWith("http://") || it.startsWith("https://") }
        }.getOrNull()
        if (resolved != null) {
            streamCache[key] = resolved to System.currentTimeMillis()
        }
        return resolved
    }

    private fun fetchLyrics(title: String, artist: String): JSONObject {
        runCatching {
            val q = URLEncoder.encode("$title $artist", "UTF-8")
            val conn = (URL("https://lrclib.net/api/search?q=$q").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "ParrotBrowser/2.17")
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val arr = JSONArray(body)
            if (arr.length() > 0) {
                val first = arr.getJSONObject(0)
                val plain = first.optString("plainLyrics", "")
                val synced = first.optString("syncedLyrics", "")
                if (plain.isNotBlank() || synced.isNotBlank()) {
                    return JSONObject().put("ok", true).put("plain", plain).put("synced", synced)
                }
            }
        }
        return JSONObject().put("ok", false).put("plain", "No se encontraron letras para esta pista.").put("synced", "")
    }

    private fun downloadTrack(videoId: String, title: String, format: String): JSONObject {
        if (videoId.length != 11) return JSONObject().put("ok", false).put("error", "ID inválido")
        return runCatching {
            val dlDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "AdDock")
            if (!dlDir.exists()) dlDir.mkdirs()
            val safe = title.replace(Regex("[^a-zA-Z0-9 _-]"), "_").take(80).ifBlank { videoId }
            val outTmpl = File(dlDir, "$safe.%(ext)s").absolutePath
            val req = YoutubeDLRequest("https://www.youtube.com/watch?v=$videoId").apply {
                addOption("--no-warnings")
                addOption("--no-playlist")
                addOption("-o", outTmpl)
                when (format.lowercase(Locale.ROOT)) {
                    "flac" -> { addOption("-x"); addOption("--audio-format", "flac"); addOption("--audio-quality", "0") }
                    "wav" -> { addOption("-x"); addOption("--audio-format", "wav"); addOption("--audio-quality", "0") }
                    "m4a" -> { addOption("-x"); addOption("--audio-format", "m4a"); addOption("--audio-quality", "0") }
                    "mp4" -> { addOption("-f", "best[ext=mp4]/best") }
                    else -> { addOption("-x"); addOption("--audio-format", "mp3"); addOption("--audio-quality", "0") }
                }
            }
            YoutubeDL.getInstance().execute(req, null, null)
            JSONObject().put("ok", true).put("folder", dlDir.absolutePath)
        }.getOrElse { e ->
            JSONObject().put("ok", false).put("error", e.message ?: "Error al descargar")
        }
    }

    private fun parseQuery(qs: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for (pair in qs.split("&")) {
            if (pair.isBlank()) continue
            val parts = pair.split("=", limit = 2)
            val k = runCatching { URLDecoder.decode(parts[0], "UTF-8") }.getOrDefault(parts[0])
            val v = if (parts.size > 1) runCatching { URLDecoder.decode(parts[1], "UTF-8") }.getOrDefault(parts[1]) else ""
            map[k] = v
        }
        return map
    }

    private fun sendHttp(out: OutputStream, status: String, contentType: String, body: ByteArray) {
        val hdr = "HTTP/1.1 $status\r\nContent-Type: $contentType\r\nContent-Length: ${body.size}\r\nAccess-Control-Allow-Origin: *\r\nAccess-Control-Allow-Headers: *\r\nAccess-Control-Allow-Methods: GET, POST, OPTIONS\r\nCache-Control: no-cache\r\nConnection: close\r\n\r\n"
        out.write(hdr.toByteArray(Charsets.UTF_8))
        out.write(body)
        out.flush()
    }

    private fun handleProxy(out: OutputStream, id: String, kind: String, rangeHdr: String?) {
        val upstream = resolveStreamUrl(id, kind)
        if (upstream == null) {
            sendHttp(out, "502 Bad Gateway", "text/plain", "Stream error".toByteArray())
            return
        }
        runCatching {
            val conn = (URL(upstream).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/134.0.0.0 Mobile Safari/537.36")
                if (!rangeHdr.isNullOrBlank()) setRequestProperty("Range", rangeHdr)
            }
            val code = conn.responseCode
            val statusLine = if (code == 206) "206 Partial Content" else "200 OK"
            val ct = conn.contentType ?: if (kind == "video") "video/mp4" else "audio/mp4"
            val sb = StringBuilder("HTTP/1.1 $statusLine\r\nContent-Type: $ct\r\nAccess-Control-Allow-Origin: *\r\nAccept-Ranges: bytes\r\nConnection: close\r\n")
            conn.getHeaderField("Content-Length")?.let { sb.append("Content-Length: $it\r\n") }
            conn.getHeaderField("Content-Range")?.let { sb.append("Content-Range: $it\r\n") }
            sb.append("\r\n")
            out.write(sb.toString().toByteArray(Charsets.UTF_8))
            conn.inputStream.use { inp ->
                val buf = ByteArray(32768)
                while (true) {
                    val n = inp.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                }
            }
            out.flush()
            conn.disconnect()
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 10000
                val inp = s.getInputStream()
                val out = s.getOutputStream()
                val br = BufferedReader(InputStreamReader(inp, Charsets.UTF_8))
                val reqLine = br.readLine() ?: return
                val parts = reqLine.trim().split(" ")
                if (parts.size < 2) return
                val method = parts[0]
                val rawPath = parts[1]
                var contentLen = 0
                var rangeHdr: String? = null
                while (true) {
                    val line = br.readLine() ?: break
                    if (line.isEmpty()) break
                    val low = line.lowercase(Locale.ROOT)
                    if (low.startsWith("content-length:")) contentLen = low.removePrefix("content-length:").trim().toIntOrNull() ?: 0
                    else if (low.startsWith("range:")) rangeHdr = line.substringAfter(":").trim()
                }
                if (method == "OPTIONS") {
                    sendHttp(out, "204 No Content", "text/plain", ByteArray(0))
                    return
                }
                val bodyChars = if (contentLen > 0) {
                    val cbuf = CharArray(contentLen.coerceAtMost(512_000))
                    var read = 0
                    while (read < cbuf.size) {
                        val r = br.read(cbuf, read, cbuf.size - read)
                        if (r <= 0) break
                        read += r
                    }
                    String(cbuf, 0, read)
                } else ""

                val path = rawPath.substringBefore("?")
                val params = parseQuery(rawPath.substringAfter("?", ""))
                when (path) {
                    "/", "/player" -> {
                        val mode = params["mode"] ?: "ytmusic"
                        val assetName = when (mode) {
                            "youtube" -> "player_youtube.html"
                            "spotify" -> "player_spotify.html"
                            else -> "player_ytmusic.html"
                        }
                        val html = appContext?.assets?.open(assetName)?.use { it.readBytes() }
                            ?: "<h1>Parrot Player</h1>".toByteArray()
                        sendHttp(out, "200 OK", "text/html; charset=utf-8", html)
                    }
                    "/api/account_sync" -> {
                        runCatching {
                            val v = JSONObject(bodyChars)
                            val svc = v.optString("service", "youtube").lowercase(Locale.ROOT)
                            accountStore[svc] = bodyChars
                        }
                        sendHttp(out, "200 OK", "application/json", "{\"ok\":true}".toByteArray())
                    }
                    "/api/account" -> {
                        val svc = (params["service"] ?: "youtube").lowercase(Locale.ROOT)
                        var found = accountStore[svc]
                            ?: if (svc == "ytmusic") accountStore["youtube"] else if (svc == "youtube") accountStore["ytmusic"] else null
                        if (found == null) {
                            // Auto-detect real logged-in session cookies directly from Android WebView CookieManager!
                            val cm = runCatching { android.webkit.CookieManager.getInstance() }.getOrNull()
                            if (svc == "spotify") {
                                val ck = cm?.getCookie("https://open.spotify.com").orEmpty()
                                if (ck.contains("sp_dc=") || ck.contains("sp_key=") || ck.contains("sp_t=")) {
                                    found = JSONObject().put("connected", true).put("service", "spotify").put("name", "Spotify Conectado").toString()
                                    accountStore["spotify"] = found
                                }
                            } else {
                                val ck = cm?.getCookie("https://www.youtube.com").orEmpty()
                                if (ck.contains("SAPISID=") || ck.contains("SID=") || ck.contains("LOGIN_INFO=")) {
                                    found = JSONObject().put("connected", true).put("service", svc).put("name", "Cuenta YouTube").toString()
                                    accountStore["youtube"] = found
                                    accountStore["ytmusic"] = found
                                }
                            }
                        }
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", (found ?: "{\"connected\":false}").toByteArray())
                    }
                    "/api/search" -> {
                        val q = params["q"].orEmpty()
                        val mode = params["mode"] ?: "ytmusic"
                        val arr = JSONArray()
                        searchOfficialTracks(q, mode).forEach { arr.put(it.toJson(mode)) }
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", JSONObject().put("tracks", arr).toString().toByteArray())
                    }
                    "/api/home" -> {
                        val mode = params["mode"] ?: "ytmusic"
                        val quick = JSONArray().apply { searchOfficialTracks("top hits 2025 official audio", mode).take(8).forEach { put(it.toJson(mode)) } }
                        val latino = JSONArray().apply { searchOfficialTracks("exitos latinos reggaeton pop official audio", mode).take(8).forEach { put(it.toJson(mode)) } }
                        val chill = JSONArray().apply { searchOfficialTracks("chill synthwave focus official audio", mode).take(8).forEach { put(it.toJson(mode)) } }
                        val res = JSONObject().put("quick", quick).put("latino", latino).put("chill", chill)
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", res.toString().toByteArray())
                    }
                    "/api/stream_info" -> {
                        val res = resolveStreamInfoJson(params["id"].orEmpty())
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", res.toString().toByteArray())
                    }
                    "/api/proxy" -> {
                        handleProxy(out, params["id"].orEmpty(), params["kind"] ?: "audio", rangeHdr)
                    }
                    "/api/lyrics" -> {
                        val res = fetchLyrics(params["title"].orEmpty(), params["artist"].orEmpty())
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", res.toString().toByteArray())
                    }
                    "/api/download" -> {
                        val v = runCatching { JSONObject(bodyChars) }.getOrDefault(JSONObject())
                        val res = downloadTrack(v.optString("id"), v.optString("title", "Parrot_Track"), v.optString("format", "mp3"))
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", res.toString().toByteArray())
                    }
                    "/api/now_playing" -> {
                        runCatching {
                            val v = JSONObject(bodyChars)
                            onNowPlaying?.invoke(
                                v.optString("title", ""),
                                v.optString("artist", ""),
                                v.optString("url", ""),
                                v.optString("platform", "YouTube Music"),
                                v.optString("thumbnail", ""),
                                v.optBoolean("is_playing", false)
                            )
                        }
                        sendHttp(out, "200 OK", "application/json", "{\"ok\":true}".toByteArray())
                    }
                    "/api/yt/browse" -> {
                        val res = fetchYtBrowse(
                            params["id"]?.takeIf { it.isNotBlank() } ?: "FEwhat_to_watch",
                            params["cont"].orEmpty(),
                            params["seed"].orEmpty()
                        )
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", res.toString().toByteArray())
                    }
                    "/api/yt/captions" -> {
                        val res = fetchYtCaptions(params["id"].orEmpty(), params["lang"]?.takeIf { it.isNotBlank() } ?: "es")
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", res.toString().toByteArray())
                    }
                    "/api/yt/suggest" -> {
                        val res = fetchYtSuggestions(params["q"].orEmpty())
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", res.toString().toByteArray())
                    }
                    "/api/yt/watch" -> {
                        val res = fetchYtWatchMetadata(params["id"].orEmpty())
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", res.toString().toByteArray())
                    }
                    "/api/yt/comments" -> {
                        val res = fetchYtComments(params["token"].orEmpty())
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", res.toString().toByteArray())
                    }
                    "/api/yt/shorts" -> {
                        val q = params["q"]?.takeIf { it.isNotBlank() } ?: "shorts virales 2025"
                        val arr = JSONArray()
                        searchOfficialTracks("$q #shorts", "youtube").take(24).forEach { arr.put(it.toJson("youtube")) }
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", JSONObject().put("shorts", arr).toString().toByteArray())
                    }
                    "/api/yt/channel" -> {
                        val id = params["id"].orEmpty()
                        val arr = JSONArray()
                        searchOfficialTracks(id, "youtube").forEach { arr.put(it.toJson("youtube")) }
                        sendHttp(out, "200 OK", "application/json; charset=utf-8", JSONObject().put("name", id).put("tracks", arr).toString().toByteArray())
                    }
                    else -> sendHttp(out, "404 Not Found", "text/plain", "Not found".toByteArray())
                }
            }
        }
    }

    private fun ytText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText", "")
        if (simple.isNotEmpty()) return simple
        val content = obj.optString("content", "")
        if (content.isNotEmpty()) return content
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text", "").orEmpty())
        }
        return sb.toString()
    }

    private fun fetchYtSuggestions(query: String): JSONObject {
        val arr = JSONArray()
        val q = query.trim()
        if (q.isEmpty()) return JSONObject().put("suggestions", arr)
        runCatching {
            val enc = URLEncoder.encode(q, "UTF-8")
            val conn = (URL("https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q=$enc").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000; readTimeout = 5000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
            }
            val root = JSONArray(conn.inputStream.bufferedReader().readText())
            val list = root.optJSONArray(1)
            if (list != null) {
                for (i in 0 until minOf(list.length(), 8)) {
                    val item = list.optString(i, "").ifEmpty { list.optJSONArray(i)?.optString(0).orEmpty() }
                    if (item.isNotEmpty()) arr.put(item)
                }
            }
        }
        return JSONObject().put("suggestions", arr)
    }

    private fun collectCompactVideos(node: Any?, out: JSONArray) {
        if (out.length() >= 24 || node == null) return
        when (node) {
            is JSONObject -> {
                val lv = node.optJSONObject("lockupViewModel")
                if (lv != null) {
                    val id = lv.optString("contentId", "")
                    if (id.length == 11) {
                        val meta = lv.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
                        val title = ytText(meta?.optJSONObject("title"))
                        val rows = meta?.optJSONObject("metadata")?.optJSONObject("contentMetadataViewModel")?.optJSONArray("metadataRows")
                        val artist = rows?.optJSONObject(0)?.optJSONArray("metadataParts")?.optJSONObject(0)?.optJSONObject("text")?.optString("content", "YouTube").orEmpty().ifEmpty { "YouTube" }
                        val views = rows?.optJSONObject(1)?.optJSONArray("metadataParts")?.optJSONObject(0)?.optJSONObject("text")?.optString("content", "").orEmpty()
                        if (title.isNotEmpty()) {
                            out.put(JSONObject().apply {
                                put("id", id); put("title", title); put("artist", artist); put("views", views); put("duration", "")
                                put("thumbnail", "https://i.ytimg.com/vi/$id/hqdefault.jpg")
                            })
                        }
                    }
                }
                val cv = node.optJSONObject("compactVideoRenderer")
                if (cv != null) {
                    val id = cv.optString("videoId", "")
                    val title = ytText(cv.optJSONObject("title"))
                    if (id.isNotEmpty() && title.isNotEmpty()) {
                        out.put(JSONObject().apply {
                            put("id", id)
                            put("title", title)
                            put("artist", ytText(cv.optJSONObject("longBylineText")).ifEmpty { "YouTube" })
                            put("views", ytText(cv.optJSONObject("shortViewCountText")))
                            put("duration", ytText(cv.optJSONObject("lengthText")))
                            put("thumbnail", "https://i.ytimg.com/vi/$id/hqdefault.jpg")
                        })
                    }
                }
                val it = node.keys()
                while (it.hasNext() && out.length() < 24) {
                    collectCompactVideos(node.opt(it.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.length() >= 24) break
                    collectCompactVideos(node.opt(i), out)
                }
            }
        }
    }

    private fun findCommentsToken(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                val sec = node.optJSONObject("itemSectionRenderer")
                if (sec != null && sec.optString("targetId") == "comments-section") {
                    val tok = sec.optJSONArray("contents")?.optJSONObject(0)
                        ?.optJSONObject("continuationItemRenderer")
                        ?.optJSONObject("continuationEndpoint")
                        ?.optJSONObject("continuationCommand")
                        ?.optString("token", "")
                    if (!tok.isNullOrEmpty()) return tok
                }
                val it = node.keys()
                while (it.hasNext()) {
                    val found = findCommentsToken(node.opt(it.next()))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findCommentsToken(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun fetchYtWatchMetadata(videoId: String): JSONObject {
        val res = JSONObject().put("id", videoId)
        val related = JSONArray()
        runCatching {
            val payload = JSONObject().apply {
                put("context", JSONObject().put("client", JSONObject().apply {
                    put("clientName", "WEB"); put("clientVersion", "2.20250501.00.00"); put("hl", "es"); put("gl", "US")
                }))
                put("videoId", videoId)
            }
            val conn = (URL("https://www.youtube.com/youtubei/v1/next?prettyPrint=false").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 7000; readTimeout = 7000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Origin", "https://www.youtube.com")
                setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray()) }
            val data = JSONObject(conn.inputStream.bufferedReader().readText())
            val contents = data.optJSONObject("contents")?.optJSONObject("twoColumnWatchNextResults")
                ?.optJSONObject("results")?.optJSONObject("results")?.optJSONArray("contents")
            if (contents != null) {
                for (i in 0 until contents.length()) {
                    val item = contents.optJSONObject(i) ?: continue
                    item.optJSONObject("videoPrimaryInfoRenderer")?.let { p ->
                        res.put("title", ytText(p.optJSONObject("title")))
                        res.put("views", ytText(p.optJSONObject("viewCount")?.optJSONObject("videoViewCountRenderer")?.optJSONObject("viewCount")))
                        res.put("date", ytText(p.optJSONObject("dateText")))
                        val btns = p.optJSONObject("videoActions")?.optJSONObject("menuRenderer")?.optJSONArray("topLevelButtons")
                        if (btns != null) {
                            for (j in 0 until btns.length()) {
                                val lt = btns.optJSONObject(j)?.optJSONObject("segmentedLikeDislikeButtonViewModel")
                                    ?.optJSONObject("likeButtonViewModel")?.optJSONObject("likeButtonViewModel")
                                    ?.optJSONObject("toggleButtonViewModel")?.optJSONObject("toggleButtonViewModel")
                                    ?.optJSONObject("defaultButtonViewModel")?.optJSONObject("buttonViewModel")
                                    ?.optString("title", "")
                                if (!lt.isNullOrEmpty()) res.put("likes", lt)
                            }
                        }
                    }
                    item.optJSONObject("videoSecondaryInfoRenderer")?.let { s ->
                        val owner = s.optJSONObject("owner")?.optJSONObject("videoOwnerRenderer")
                        res.put("channel_name", ytText(owner?.optJSONObject("title")))
                        res.put("channel_id", owner?.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId", "").orEmpty())
                        res.put("channel_avatar", owner?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")?.optJSONObject(0)?.optString("url", "").orEmpty())
                        res.put("subscribers", ytText(owner?.optJSONObject("subscriberCountText")))
                        val desc = ytText(s.optJSONObject("attributedDescription")).ifEmpty { ytText(s.optJSONObject("description")) }
                        res.put("description", desc)
                    }
                }
            }
            collectCompactVideos(data.optJSONObject("contents")?.optJSONObject("twoColumnWatchNextResults")?.optJSONObject("secondaryResults"), related)
            res.put("comments_token", findCommentsToken(data).orEmpty())
        }
        res.put("related", related)
        return res
    }

    private fun collectComments(node: Any?, out: JSONArray) {
        if (out.length() >= 30 || node == null) return
        when (node) {
            is JSONObject -> {
                val cp = node.optJSONObject("commentEntityPayload")
                if (cp != null) {
                    val text = cp.optJSONObject("properties")?.optJSONObject("content")?.optString("content", "").orEmpty()
                    if (text.isNotEmpty()) {
                        out.put(JSONObject().apply {
                            put("author", cp.optJSONObject("author")?.optString("displayName", "Usuario").orEmpty())
                            put("avatar", cp.optJSONObject("author")?.optString("avatarThumbnailUrl", "").orEmpty())
                            put("time", cp.optJSONObject("properties")?.optString("publishedTime", "").orEmpty())
                            put("text", text)
                            put("likes", cp.optJSONObject("toolbar")?.optString("likeCountNotliked", "0").orEmpty())
                        })
                    }
                } else {
                    val cr = node.optJSONObject("commentRenderer")
                    if (cr != null) {
                        val text = ytText(cr.optJSONObject("contentText"))
                        if (text.isNotEmpty()) {
                            out.put(JSONObject().apply {
                                put("author", ytText(cr.optJSONObject("authorText")))
                                put("avatar", cr.optJSONObject("authorThumbnail")?.optJSONArray("thumbnails")?.optJSONObject(0)?.optString("url", "").orEmpty())
                                put("time", ytText(cr.optJSONObject("publishedTimeText")))
                                put("text", text)
                                put("likes", ytText(cr.optJSONObject("voteCount")))
                            })
                        }
                    }
                }
                val it = node.keys()
                while (it.hasNext() && out.length() < 30) {
                    collectComments(node.opt(it.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.length() >= 30) break
                    collectComments(node.opt(i), out)
                }
            }
        }
    }

    private fun fetchYtComments(token: String): JSONObject {
        val arr = JSONArray()
        var nextTok = ""
        if (token.isBlank()) return JSONObject().put("comments", arr).put("next_token", "")
        runCatching {
            val payload = JSONObject().apply {
                put("context", JSONObject().put("client", JSONObject().apply {
                    put("clientName", "WEB"); put("clientVersion", "2.20250501.00.00"); put("hl", "es"); put("gl", "US")
                }))
                put("continuation", token)
            }
            val conn = (URL("https://www.youtube.com/youtubei/v1/next?prettyPrint=false").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 7000; readTimeout = 7000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Origin", "https://www.youtube.com")
                setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray()) }
            val data = JSONObject(conn.inputStream.bufferedReader().readText())
            collectComments(data, arr)
            nextTok = findAnyContinuation(data).orEmpty()
        }
        return JSONObject().put("comments", arr).put("next_token", nextTok)
    }

    private fun findAnyContinuation(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                val tok = node.optJSONObject("continuationCommand")?.optString("token", "")
                if (!tok.isNullOrEmpty()) return tok
                val it = node.keys()
                while (it.hasNext()) {
                    val found = findAnyContinuation(node.opt(it.next()))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findAnyContinuation(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun collectBrowseVideos(node: Any?, out: JSONArray, seen: HashSet<String>) {
        if (out.length() >= 36 || node == null) return
        when (node) {
            is JSONObject -> {
                val lv = node.optJSONObject("lockupViewModel")
                if (lv != null) {
                    val id = lv.optString("contentId", "")
                    if (id.length == 11 && seen.add(id)) {
                        val meta = lv.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
                        val title = ytText(meta?.optJSONObject("title"))
                        val rows = meta?.optJSONObject("metadata")?.optJSONObject("contentMetadataViewModel")?.optJSONArray("metadataRows")
                        val artist = rows?.optJSONObject(0)?.optJSONArray("metadataParts")?.optJSONObject(0)?.optJSONObject("text")?.optString("content", "YouTube").orEmpty().ifEmpty { "YouTube" }
                        val views = rows?.optJSONObject(1)?.optJSONArray("metadataParts")?.optJSONObject(0)?.optJSONObject("text")?.optString("content", "").orEmpty()
                        if (title.isNotEmpty()) {
                            out.put(JSONObject().apply {
                                put("id", id); put("title", title); put("artist", artist); put("channel_id", "")
                                put("avatar", ""); put("views_text", views); put("published", ""); put("duration", "HD")
                                put("thumbnail", "https://i.ytimg.com/vi/$id/hqdefault.jpg")
                            })
                        }
                    }
                }
                for (key in listOf("videoRenderer", "gridVideoRenderer", "compactVideoRenderer", "playlistVideoRenderer")) {
                    val vr = node.optJSONObject(key) ?: continue
                    val id = vr.optString("videoId", "")
                    if (id.isNotEmpty() && seen.add(id)) {
                        val title = ytText(vr.optJSONObject("title"))
                        val artist = ytText(vr.optJSONObject("ownerText"))
                            .ifEmpty { ytText(vr.optJSONObject("longBylineText")) }
                            .ifEmpty { ytText(vr.optJSONObject("shortBylineText")) }
                            .ifEmpty { "YouTube" }
                        val views = ytText(vr.optJSONObject("shortViewCountText")).ifEmpty { ytText(vr.optJSONObject("viewCountText")) }
                        val pub = ytText(vr.optJSONObject("publishedTimeText"))
                        val dur = ytText(vr.optJSONObject("lengthText")).ifEmpty { "HD" }
                        val avatar = vr.optJSONObject("channelThumbnailSupportedRenderers")
                            ?.optJSONObject("channelThumbnailWithLinkRenderer")
                            ?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")?.optJSONObject(0)?.optString("url", "").orEmpty()
                        val chId = vr.optJSONObject("ownerText")?.optJSONArray("runs")?.optJSONObject(0)
                            ?.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId", "").orEmpty()
                        if (title.isNotEmpty()) {
                            out.put(JSONObject().apply {
                                put("id", id); put("title", title); put("artist", artist); put("channel_id", chId)
                                put("avatar", avatar); put("views_text", views); put("published", pub); put("duration", dur)
                                put("thumbnail", "https://i.ytimg.com/vi/$id/hqdefault.jpg")
                            })
                        }
                    }
                }
                val it = node.keys()
                while (it.hasNext() && out.length() < 36) {
                    collectBrowseVideos(node.opt(it.next()), out, seen)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.length() >= 36) break
                    collectBrowseVideos(node.opt(i), out, seen)
                }
            }
        }
    }

    private fun extractSapisid(cookieHeader: String): String? {
        for (part in cookieHeader.split(';')) {
            val eq = part.indexOf('=')
            if (eq > 0) {
                val k = part.substring(0, eq).trim()
                if (k == "SAPISID" || k == "__Secure-3PAPISID" || k == "__Secure-1PAPISID") {
                    val v = part.substring(eq + 1).trim()
                    if (v.isNotEmpty()) return v
                }
            }
        }
        return null
    }

    private fun buildSapisidHash(cookieHeader: String): String? {
        val sapisid = extractSapisid(cookieHeader) ?: return null
        val ts = System.currentTimeMillis() / 1000L
        val raw = "$ts $sapisid https://www.youtube.com"
        val digest = java.security.MessageDigest.getInstance("SHA-1").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$hex"
    }

    private fun fetchYtBrowse(browseId: String, cont: String, seed: String = ""): JSONObject {
        val items = JSONArray()
        val seen = HashSet<String>()
        var nextCont = ""
        var chMeta: JSONObject? = null
        val cookieHdr = runCatching { android.webkit.CookieManager.getInstance().getCookie("https://www.youtube.com").orEmpty() }.getOrDefault("")
        val authHdr = buildSapisidHash(cookieHdr)
        val isAuth = authHdr != null
        runCatching {
            val payload = JSONObject().apply {
                put("context", JSONObject().put("client", JSONObject().apply {
                    put("clientName", "WEB"); put("clientVersion", "2.20250501.00.00"); put("hl", "es"); put("gl", "US")
                }))
                if (cont.isNotBlank()) put("continuation", cont) else put("browseId", browseId)
            }
            val conn = (URL("https://www.youtube.com/youtubei/v1/browse?prettyPrint=false").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 7000; readTimeout = 7000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Origin", "https://www.youtube.com")
                setRequestProperty("X-Origin", "https://www.youtube.com")
                setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
                if (authHdr != null) {
                    setRequestProperty("Cookie", cookieHdr)
                    setRequestProperty("Authorization", authHdr)
                    setRequestProperty("X-Goog-AuthUser", "0")
                }
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray()) }
            val data = JSONObject(conn.inputStream.bufferedReader().readText())
            collectBrowseVideos(data, items, seen)
            nextCont = findAnyContinuation(data).orEmpty()
            if (browseId.startsWith("UC")) {
                val md = data.optJSONObject("metadata")?.optJSONObject("channelMetadataRenderer")
                val name = md?.optString("title", "").orEmpty()
                if (name.isNotEmpty()) {
                    val bannerArr = data.optJSONObject("header")?.optJSONObject("pageHeaderRenderer")
                        ?.optJSONObject("content")?.optJSONObject("pageHeaderViewModel")
                        ?.optJSONObject("banner")?.optJSONObject("imageBannerViewModel")
                        ?.optJSONObject("image")?.optJSONArray("sources")
                    val banner = if (bannerArr != null && bannerArr.length() > 0) bannerArr.optJSONObject(bannerArr.length() - 1)?.optString("url", "").orEmpty() else ""
                    chMeta = JSONObject().apply {
                        put("id", browseId); put("name", name); put("description", md?.optString("description", "").orEmpty())
                        put("avatar", md?.optJSONObject("avatar")?.optJSONArray("thumbnails")?.optJSONObject(0)?.optString("url", "").orEmpty())
                        put("banner", banner)
                    }
                }
            }
        }
        if (items.length() == 0 && cont.isBlank()) {
            val seedClean = seed.trim()
            val fq = if (browseId == "FEwhat_to_watch" && seedClean.isNotEmpty()) {
                seedClean
            } else when (browseId) {
                "FEtrending" -> "tendencias videos virales 2025"
                "UC-9-kyTW8ZkZNDHQJ6FgpwQ" -> "official music video top hits 2025"
                "UCOpNcN46UbXVtpKMrmU4Abg" -> "gaming minecraft valorant gta 2025"
                "UCYfdidRxbB8Qhf0Nx7ioOYw" -> "noticias mundo tecnologia hoy"
                "UCEgdi0XIXXZ-qJOFPf4JSKw" -> "deportes futbol mejores jugadas 2025"
                "FEsubscriptions", "FEhistory", "VLLL", "VLWL", "FEplaylist_aggregation" -> ""
                else -> "MrBeast Luisito Comunica Ibai musica tecnologia viral"
            }
            if (fq.isNotEmpty()) {
                searchOfficialTracks(fq, "youtube").forEach { items.put(it.toJson("youtube")) }
            }
        }
        return JSONObject().put("tracks", items).put("continuation", nextCont).put("channel", chMeta ?: JSONObject.NULL).put("authenticated", isAuth)
    }

    private fun fetchYtCaptions(videoId: String, prefLang: String): JSONObject {
        val tracks = JSONArray()
        var selUrl = ""
        var selLang = ""
        runCatching {
            val payload = JSONObject().apply {
                put("context", JSONObject().put("client", JSONObject().apply {
                    put("clientName", "ANDROID"); put("clientVersion", "19.29.37"); put("androidSdkVersion", 34); put("hl", "es"); put("gl", "US")
                }))
                put("videoId", videoId)
            }
            val conn = (URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 7000; readTimeout = 7000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", "com.google.android.youtube/19.29.37 (Linux; U; Android 14) gzip")
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray()) }
            val data = JSONObject(conn.inputStream.bufferedReader().readText())
            val arr = data.optJSONObject("captions")?.optJSONObject("playerCaptionsTracklistRenderer")?.optJSONArray("captionTracks")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val tr = arr.optJSONObject(i) ?: continue
                    val lang = tr.optString("languageCode", "")
                    val base = tr.optString("baseUrl", "")
                    if (base.isNotEmpty()) {
                        tracks.put(JSONObject().put("lang", lang).put("name", ytText(tr.optJSONObject("name"))))
                        if (selUrl.isEmpty() || lang.startsWith(prefLang)) { selUrl = base; selLang = lang }
                    }
                }
            }
        }
        var vtt = ""
        if (selUrl.isNotEmpty()) {
            runCatching {
                val u = if (selUrl.contains("fmt=")) selUrl else "$selUrl&fmt=vtt"
                vtt = URL(u).readText()
            }
        }
        return JSONObject().put("tracks", tracks).put("lang", selLang).put("vtt", vtt)
    }
}
