package com.parrot.browser

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class ParrotExtBridge(
    private val context: Context,
    private val viewModel: BrowserViewModel
) {
    private fun prefsFor(extId: String, area: String) =
        context.getSharedPreferences("parrot_ext_${extId}_$area", Context.MODE_PRIVATE)

    @JavascriptInterface
    fun storageGet(extId: String, area: String, keysJson: String): String {
        val prefs = prefsFor(extId, area)
        val result = JSONObject()

        if (keysJson == "null" || keysJson.isBlank()) {
            prefs.all.forEach { (k, v) ->
                if (v is String) {
                    result.put(k, parseStoredValue(v))
                }
            }
            return result.toString()
        }

        val trimmed = keysJson.trim()
        when {
            trimmed.startsWith("[") -> {
                val arr = JSONArray(trimmed)
                for (i in 0 until arr.length()) {
                    val k = arr.optString(i)
                    val raw = prefs.getString(k, null)
                    if (raw != null) result.put(k, parseStoredValue(raw))
                }
            }
            trimmed.startsWith("{") -> {
                val defaults = JSONObject(trimmed)
                defaults.keys().forEach { k ->
                    val raw = prefs.getString(k, null)
                    if (raw != null) {
                        result.put(k, parseStoredValue(raw))
                    } else {
                        result.put(k, defaults.get(k))
                    }
                }
            }
            trimmed.startsWith("\"") -> {
                val k = trimmed.trim('"')
                val raw = prefs.getString(k, null)
                if (raw != null) result.put(k, parseStoredValue(raw))
            }
        }
        return result.toString()
    }

    @JavascriptInterface
    fun storageSet(extId: String, area: String, itemsJson: String) {
        runCatching {
            val prefs = prefsFor(extId, area)
            val editor = prefs.edit()
            val obj = JSONObject(itemsJson)
            obj.keys().forEach { k ->
                val wrapped = JSONObject.wrap(obj.opt(k)) ?: JSONObject.NULL
                editor.putString(k, wrapped.toString())
            }
            editor.apply()
        }
    }

    @JavascriptInterface
    fun storageRemove(extId: String, area: String, keysJson: String) {
        runCatching {
            val prefs = prefsFor(extId, area)
            val editor = prefs.edit()
            val arr = JSONArray(keysJson)
            for (i in 0 until arr.length()) {
                editor.remove(arr.optString(i))
            }
            editor.apply()
        }
    }

    @JavascriptInterface
    fun onAdBlocked(count: Int) {
        viewModel.recordAdBlocked(count)
    }

    @JavascriptInterface
    fun onSpaUrlChanged(url: String, title: String) {
        viewModel.onSpaNavigationChanged(url, title)
    }

    @JavascriptInterface
    fun openVideoDownload(url: String) {
        viewModel.openVideoDownloadForUrl(url)
    }

    @JavascriptInterface
    fun reportGoogleProfile(name: String, email: String, avatarUrl: String) {
        viewModel.updateDetectedGoogleProfile(name, email, avatarUrl)
    }

    @JavascriptInterface
    fun installStoreExtension(extId: String, store: String) {
        val cleanId = extId.trim()
        if (cleanId.isEmpty()) return
        val crxUrl = when (store.lowercase()) {
            "edge" -> "https://edge.microsoft.com/extensionwebstorebase/v1/crx?response=redirect&x=id%3D${cleanId}%26installsource%3Dondemand%26uc"
            "opera" -> "https://addons.opera.com/extensions/download/$cleanId/"
            else -> "https://clients2.google.com/service/update2/crx?response=redirect&prodversion=131.0.6778.200&acceptformat=crx2,crx3&x=id%3D${cleanId}%26uc"
        }
        viewModel.installExtensionFromUrl(crxUrl)
    }

    @JavascriptInterface
    fun queryActiveTab(): String {
        val tab = viewModel.uiState.value.activeTab
        val arr = JSONArray()
        arr.put(
            JSONObject().apply {
                put("id", 1)
                put("active", true)
                put("url", tab.url)
                put("title", tab.title)
            }
        )
        return arr.toString()
    }

    @JavascriptInterface
    fun onMediaPlaybackStateChanged(hasMedia: Boolean, isPlaying: Boolean) {
        viewModel.onWebMediaPlaybackStateChanged(hasMedia, isPlaying)
    }

    @JavascriptInterface
    fun onYouTubeStreamsCaptured(url: String, title: String, audioUrl: String, videoUrl: String) {
        val vid = extractYouTubeVideoId(url) ?: return
        val prev = capturedStreams[vid]
        val t = title.ifBlank { prev?.first ?: "YouTube" }
        val a = audioUrl.ifBlank { prev?.second ?: "" }
        val v = videoUrl.ifBlank { prev?.third ?: "" }
        capturedStreams[vid] = Triple(t, a, v)
    }

    companion object {
        private val capturedStreams = java.util.concurrent.ConcurrentHashMap<String, Triple<String, String, String>>()
        @Volatile private var ytDlInitialized = false

        internal fun initYtDlAsync(context: Context) {
            Thread { ensureYtDl(context) }.start()
        }

        internal fun resolveDirectYouTubeVideoStream(videoId: String): Pair<String, String>? {
            val clients = listOf(
                Triple("ANDROID_VR", "1.61.48", "28" to "com.google.android.apps.youtube.vr.oculus/1.61.48 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"),
                Triple("IOS", "20.03.02", "5" to "com.google.ios.youtube/20.03.02 (iPhone16,2; U; CPU iOS 18_2 like Mac OS X)"),
                Triple("ANDROID", "20.03.35", "3" to "com.google.android.youtube/20.03.35 (Linux; U; Android 14) gzip")
            )
            for ((name, ver, pair) in clients) {
                val (idHdr, ua) = pair
                val res = runCatching {
                    val conn = (URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 9000
                        readTimeout = 10000
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                        setRequestProperty("User-Agent", ua)
                        setRequestProperty("X-YouTube-Client-Name", idHdr)
                        setRequestProperty("X-YouTube-Client-Version", ver)
                    }
                    val body = JSONObject().put("videoId", videoId).put(
                        "context",
                        JSONObject().put("client", JSONObject().put("clientName", name).put("clientVersion", ver).put("hl", "es").put("gl", "US"))
                    )
                    conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    val st = json.optJSONObject("streamingData") ?: return@runCatching null
                    val fmts = st.optJSONArray("formats")
                    var bestUrl = ""
                    var bestH = 0
                    if (fmts != null) {
                        for (i in 0 until fmts.length()) {
                            val f = fmts.getJSONObject(i)
                            val u = f.optString("url")
                            val h = f.optInt("height", 0)
                            if (u.isNotBlank() && h >= bestH) { bestH = h; bestUrl = u }
                        }
                    }
                    if (bestUrl.isBlank()) {
                        val adapt = st.optJSONArray("adaptiveFormats")
                        if (adapt != null) {
                            for (i in 0 until adapt.length()) {
                                val f = adapt.getJSONObject(i)
                                val u = f.optString("url")
                                val mt = f.optString("mimeType")
                                val h = f.optInt("height", 0)
                                if (u.isNotBlank() && mt.startsWith("video/mp4") && h in 360..1080 && h >= bestH) {
                                    bestH = h; bestUrl = u
                                }
                            }
                        }
                    }
                    if (bestUrl.isNotBlank()) bestUrl to ua else null
                }.getOrNull()
                if (res != null) return res
            }
            return null
        }

        internal fun captureStreamFromNative(pageUrl: String, title: String, audioUrl: String, videoUrl: String) {
            val l = pageUrl.lowercase()
            val vid = runCatching {
                when {
                    l.contains("youtu.be/") -> pageUrl.substringAfter("youtu.be/").substringBefore("?").substringBefore("&").substringBefore("#").trim()
                    l.contains("/shorts/") -> pageUrl.substringAfter("/shorts/").substringBefore("?").substringBefore("&").substringBefore("/").trim()
                    l.contains("/live/") -> pageUrl.substringAfter("/live/").substringBefore("?").substringBefore("&").substringBefore("/").trim()
                    l.contains("v=") -> pageUrl.substringAfter("v=").substringBefore("&").substringBefore("#").trim()
                    else -> ""
                }
            }.getOrDefault("")
            if (vid.isBlank()) return
            val prev = capturedStreams[vid]
            val t = title.ifBlank { prev?.first ?: "YouTube" }
            val a = audioUrl.ifBlank { prev?.second ?: "" }
            val v = videoUrl.ifBlank { prev?.third ?: "" }
            capturedStreams[vid] = Triple(t, a, v)
        }

        private fun ensureYtDl(context: Context): Boolean {
            if (ytDlInitialized) return true
            return synchronized(this) {
                if (ytDlInitialized) return@synchronized true
                runCatching {
                    YoutubeDL.getInstance().init(context.applicationContext)
                    FFmpeg.getInstance().init(context.applicationContext)
                    ytDlInitialized = true
                    updateYtDlIfStaleAsync(context.applicationContext)
                    true
                }.getOrDefault(false)
            }
        }

        private fun updateYtDlIfStaleAsync(appCtx: Context) {
            Thread {
                runCatching {
                    val prefs = appCtx.getSharedPreferences("parrot_prefs", Context.MODE_PRIVATE)
                    val last = prefs.getLong("ytdl_last_update_ms", 0L)
                    if (System.currentTimeMillis() - last > 12L * 3600L * 1000L) {
                        YoutubeDL.getInstance().updateYoutubeDL(appCtx, YoutubeDL.UpdateChannel._STABLE)
                        prefs.edit().putLong("ytdl_last_update_ms", System.currentTimeMillis()).apply()
                    }
                }
            }.start()
        }

        private fun forceUpdateYtDl(appCtx: Context) {
            runCatching {
                YoutubeDL.getInstance().updateYoutubeDL(appCtx, YoutubeDL.UpdateChannel._STABLE)
                appCtx.getSharedPreferences("parrot_prefs", Context.MODE_PRIVATE)
                    .edit().putLong("ytdl_last_update_ms", System.currentTimeMillis()).apply()
            }
        }

        internal fun isSupportedMediaUrl(url: String): Boolean {
            val l = url.lowercase()
            return ((l.contains("youtube.com/") && (l.contains("v=") || l.contains("/shorts/") || l.contains("/live/") || l.contains("/embed/"))) ||
                l.contains("youtu.be/")) ||
                (l.contains("tiktok.com/") && (l.contains("/video/") || l.contains("/photo/") || l.contains("vm.tiktok.com"))) ||
                (l.contains("instagram.com/") && (l.contains("/reel/") || l.contains("/p/") || l.contains("/tv/"))) ||
                (l.contains("soundcloud.com/") && l.split("/").size >= 5) ||
                (l.contains("twitch.tv/") && (l.contains("/videos/") || l.contains("/clip/"))) ||
                ((l.contains("x.com/") || l.contains("twitter.com/")) && l.contains("/status/")) ||
                (l.contains("facebook.com/") && (l.contains("/videos/") || l.contains("/reel/") || l.contains("/watch")))
        }
    }

    @JavascriptInterface
    fun queryYouTubeTabUrl(): String {
        val state = viewModel.uiState.value
        fun isYt(u: String): Boolean {
            val lower = u.lowercase()
            return (lower.contains("youtube.com/") && (lower.contains("v=") || lower.contains("/shorts/") || lower.contains("/live/") || lower.contains("/embed/"))) ||
                lower.contains("youtu.be/")
        }
        if (isYt(state.activeTab.url)) return state.activeTab.url
        return state.tabs.firstOrNull { isYt(it.url) }?.url ?: ""
    }

    @JavascriptInterface
    fun sendTabMessage(msgJson: String) {
        val tabId = viewModel.uiState.value.activeTabId
        val wv = viewModel.webViews[tabId] ?: return
        wv.post {
            wv.evaluateJavascript(
                "(function(){window.dispatchEvent(new CustomEvent('parrot-ext-msg',{detail:$msgJson}));})();",
                null
            )
        }
    }

    @JavascriptInterface
    fun sendRuntimeMessage(extId: String, msgJson: String): String {
        val msg = runCatching { JSONObject(msgJson) }.getOrNull() ?: return "{}"
        val type = msg.optString("type")
        val prefs = prefsFor(extId, "local")

        return when (type) {
            "getSettings", "ADDOCK_GET_SETTINGS" -> {
                val all = JSONObject()
                prefs.all.forEach { (k, v) ->
                    if (v is String) all.put(k, parseStoredValue(v))
                }
                JSONObject().put("ok", true).put("settings", all).toString()
            }
            "recordAdStat", "ADDOCK_RECORD_STAT" -> {
                val delta = msg.optInt("count", 1)
                val sec = msg.optInt("seconds", 5)
                val curAds = parseIntPref(prefs.getString("totalAdsHandled", "0"))
                val curSec = parseIntPref(prefs.getString("totalSecondsSaved", "0"))
                prefs.edit()
                    .putString("totalAdsHandled", (curAds + delta).toString())
                    .putString("totalSecondsSaved", (curSec + sec).toString())
                    .apply()
                JSONObject().put("ok", true).toString()
            }
            else -> JSONObject().put("ok", true).toString()
        }
    }

    @JavascriptInterface
    fun openTab(url: String) {
        viewModel.newTab(url)
    }

    @JavascriptInterface
    fun onMediaTitleChanged(title: String) {
        if (title.isNotBlank()) {
            viewModel.onMediaTitleChanged(title)
        }
    }

    @JavascriptInterface
    fun sendNativeMessage(host: String, msgJson: String): String {
        if (host != "com.addocks.bridge") {
            return JSONObject().put("ok", false).put("error", "Host desconocido: $host").toString()
        }
        val req = runCatching { JSONObject(msgJson) }.getOrNull()
            ?: return JSONObject().put("ok", false).put("error", "JSON inválido").toString()
        val action = req.optString("action")
        val videoUrl = req.optString("url")

        return when (action) {
            "formats" -> fetchYouTubeFormats(videoUrl)
            "download" -> downloadYouTubeMedia(
                url = videoUrl,
                optionId = req.optString("optionId"),
                upscaleMode = req.optString("upscaleMode", "none")
            )
            else -> JSONObject().put("ok", false).put("error", "Acción no soportada: $action").toString()
        }
    }

    private fun extractYouTubeVideoId(url: String): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase().orEmpty()
        return when {
            host == "youtu.be" -> uri.pathSegments.firstOrNull()
            uri.path?.startsWith("/shorts/") == true -> uri.pathSegments.getOrNull(1)
            uri.path?.startsWith("/live/") == true -> uri.pathSegments.getOrNull(1)
            uri.path?.startsWith("/embed/") == true -> uri.pathSegments.getOrNull(1)
            else -> uri.getQueryParameter("v")
        }?.takeIf { it.isNotBlank() }
    }

    private data class InnertubeClient(
        val name: String,
        val version: String,
        val idHeader: String,
        val ua: String
    )

    private fun queryWebViewPlayerResponse(videoId: String): JSONObject? {
        val wv = viewModel.webViews[viewModel.uiState.value.activeTabId] ?: return null
        val latch = CountDownLatch(1)
        var rawResult: String? = null
        val js = """
            (function(){
              try {
                var r = window.ytInitialPlayerResponse || (window.ytplayer && window.ytplayer.config && window.ytplayer.config.args && window.ytplayer.config.args.raw_player_response);
                if (typeof r === 'string') r = JSON.parse(r);
                if (r && r.streamingData && r.videoDetails && r.videoDetails.videoId === '$videoId') {
                  return JSON.stringify(r);
                }
              } catch(e){}
              return '';
            })();
        """.trimIndent()
        wv.post {
            wv.evaluateJavascript(js) { res ->
                rawResult = res
                latch.countDown()
            }
        }
        latch.await(3, TimeUnit.SECONDS)
        val raw = rawResult?.trim() ?: return null
        if (raw.isBlank() || raw == "null" || raw == "\"\"") return null
        val unescaped = runCatching { JSONArray("[$raw]").getString(0) }.getOrNull() ?: return null
        if (unescaped.isBlank()) return null
        return runCatching {
            val json = JSONObject(unescaped)
            val streaming = json.optJSONObject("streamingData")
            val hasDirectUrl = (streaming?.optJSONArray("formats")?.let { arr ->
                (0 until arr.length()).any { arr.getJSONObject(it).has("url") }
            } == true) || (streaming?.optJSONArray("adaptiveFormats")?.let { arr ->
                (0 until arr.length()).any { arr.getJSONObject(it).has("url") }
            } == true)
            if (hasDirectUrl) json else null
        }.getOrNull()
    }

    private data class InnertubeResult(
        val json: JSONObject,
        val userAgent: String,
        val isBrowserClient: Boolean
    )

    private fun queryInnertubePlayer(videoId: String): InnertubeResult? {
        val cookies = runCatching { CookieManager.getInstance().getCookie("https://www.youtube.com") }.getOrNull().orEmpty()
        val clients = listOf(
            InnertubeClient(
                "ANDROID_VR",
                "1.61.48",
                "28",
                "com.google.android.apps.youtube.vr.oculus/1.61.48 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
            ) to false,
            InnertubeClient(
                "IOS",
                "20.03.02",
                "5",
                "com.google.ios.youtube/20.03.02 (iPhone16,2; U; CPU iOS 18_2 like Mac OS X)"
            ) to false,
            InnertubeClient(
                "ANDROID",
                "20.03.35",
                "3",
                "com.google.android.youtube/20.03.35 (Linux; U; Android 14) gzip"
            ) to false,
            InnertubeClient(
                "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                "2.0",
                "85",
                "Mozilla/5.0 (SMART-TV; LINUX; Tizen 6.5) AppleWebKit/537.36 (KHTML, like Gecko) 85.0.4183.93/6.5 TV Safari/537.36"
            ) to false
        )
        for ((c, sendCookies) in clients) {
            val result = runCatching {
                val endpoint = URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                val payload = JSONObject().apply {
                    put("videoId", videoId)
                    put(
                        "context",
                        JSONObject().put(
                            "client",
                            JSONObject()
                                .put("clientName", c.name)
                                .put("clientVersion", c.version)
                                .put("hl", "es")
                                .put("gl", "US")
                        )
                    )
                }
                val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12000
                    readTimeout = 15000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", c.ua)
                    setRequestProperty("X-YouTube-Client-Name", c.idHeader)
                    setRequestProperty("X-YouTube-Client-Version", c.version)
                    if (c.name.startsWith("TV")) {
                        setRequestProperty("Origin", "https://www.youtube.com")
                    }
                    if (sendCookies && cookies.isNotBlank()) {
                        setRequestProperty("Cookie", cookies)
                    }
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode !in 200..299) return@runCatching null
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val streaming = json.optJSONObject("streamingData")
                val hasDirectUrl = (streaming?.optJSONArray("formats")?.let { arr ->
                    (0 until arr.length()).any { arr.getJSONObject(it).has("url") }
                } == true) || (streaming?.optJSONArray("adaptiveFormats")?.let { arr ->
                    (0 until arr.length()).any { arr.getJSONObject(it).has("url") }
                } == true)
                if (hasDirectUrl) InnertubeResult(json, c.ua, c.name.startsWith("TV")) else null
            }.getOrNull()
            if (result != null) return result
        }
        queryWebViewPlayerResponse(videoId)?.let {
            return InnertubeResult(
                it,
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
                true
            )
        }
        queryPipedFallback(videoId)?.let {
            return InnertubeResult(it, "ParrotBrowser/2.2", false)
        }
        return null
    }

    private fun queryPipedFallback(videoId: String): JSONObject? {
        val hosts = listOf(
            "https://pipedapi.kavin.rocks",
            "https://api.piped.private.coffee"
        )
        for (host in hosts) {
            val res = runCatching {
                val conn = (URL("$host/streams/$videoId").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 12000
                    setRequestProperty("User-Agent", "ParrotBrowser/1.0")
                }
                if (conn.responseCode !in 200..299) return@runCatching null
                val raw = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val formats = JSONArray()
                val adaptive = JSONArray()
                raw.optJSONArray("videoStreams")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val s = arr.getJSONObject(i)
                        val url = s.optString("url")
                        if (url.isBlank()) continue
                        val h = s.optInt("height", 0)
                        val mime = s.optString("mimeType", "video/mp4")
                        val entry = JSONObject().put("url", url).put("height", h).put("mimeType", mime)
                        if (!s.optBoolean("videoOnly", true)) formats.put(entry) else adaptive.put(entry)
                    }
                }
                raw.optJSONArray("audioStreams")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val s = arr.getJSONObject(i)
                        val url = s.optString("url")
                        if (url.isBlank()) continue
                        adaptive.put(
                            JSONObject()
                                .put("url", url)
                                .put("bitrate", s.optInt("bitrate", 128000))
                                .put("mimeType", s.optString("mimeType", "audio/mp4"))
                        )
                    }
                }
                if (formats.length() == 0 && adaptive.length() == 0) return@runCatching null
                JSONObject()
                    .put("videoDetails", JSONObject().put("title", raw.optString("title", "YouTube")))
                    .put("streamingData", JSONObject().put("formats", formats).put("adaptiveFormats", adaptive))
            }.getOrNull()
            if (res != null) return res
        }
        return null
    }

    internal fun fetchYouTubeFormats(url: String): String {
        if (!isSupportedMediaUrl(url)) {
            return JSONObject().put("ok", false).put("error", "Abre un video o canción en YouTube, TikTok, Instagram o SoundCloud.").toString()
        }

        val fallbackTitle = viewModel.uiState.value.activeTab.title.ifBlank { "Multimedia" }
        val videoId = extractYouTubeVideoId(url)
        if (videoId == null) {
            // TikTok / Instagram / SoundCloud / Twitch / X / Facebook -> instant full quality menu
            return buildFormatsJson(fallbackTitle, listOf(360, 480, 720, 1080, 1440))
        }

        val res = runCatching { queryInnertubePlayer(videoId) }.getOrNull()
        val data = res?.json
        val cap = capturedStreams[videoId]
        val title = data?.optJSONObject("videoDetails")?.optString("title", fallbackTitle)
            ?: cap?.first?.ifBlank { fallbackTitle } ?: fallbackTitle
        val heights = if (data != null) {
            val streaming = data.optJSONObject("streamingData")
            val allFormats = mutableListOf<JSONObject>()
            streaming?.optJSONArray("formats")?.let { arr ->
                for (i in 0 until arr.length()) allFormats.add(arr.getJSONObject(i))
            }
            streaming?.optJSONArray("adaptiveFormats")?.let { arr ->
                for (i in 0 until arr.length()) allFormats.add(arr.getJSONObject(i))
            }
            allFormats
                .filter { it.has("url") && it.optInt("height", 0) > 0 }
                .map { it.optInt("height") }
                .distinct()
                .sorted()
                .ifEmpty { listOf(360, 480, 720, 1080) }
        } else {
            listOf(360, 480, 720, 1080, 1440)
        }
        return buildFormatsJson(title, heights)
    }

    private fun buildFormatsJson(title: String, heights: List<Int>): String {

            val videoOptions = JSONArray()
            if (heights.isNotEmpty()) {
                videoOptions.put(JSONObject().put("id", "video_min").put("label", "Video Mínima (${heights.first()}p)").put("height", heights.first()))
                heights.forEach { h ->
                    val label = when {
                        h >= 2160 -> "${h}p (4K)"
                        h >= 1440 -> "${h}p (2K)"
                        h >= 1080 -> "${h}p (Full HD)"
                        h >= 720 -> "${h}p (HD)"
                        else -> "${h}p"
                    }
                    videoOptions.put(JSONObject().put("id", "video_$h").put("label", "Video $label").put("height", h))
                }
                videoOptions.put(JSONObject().put("id", "video_best").put("label", "Video Máxima (${heights.last()}p)").put("height", heights.last()))
            } else {
                videoOptions.put(JSONObject().put("id", "video_best").put("label", "Video MP4 Disponible").put("height", 720))
            }

            val audioOptions = JSONArray().apply {
                put(JSONObject().put("id", "audio_min").put("label", "Audio Mínimo (64 kbps MP3/M4A)"))
                put(JSONObject().put("id", "audio_128").put("label", "Audio Estándar (128 kbps M4A)"))
                put(JSONObject().put("id", "audio_320").put("label", "Audio Alta Calidad (320 kbps MP3/M4A)"))
                put(JSONObject().put("id", "audio_opus").put("label", "Audio Nativo Máximo (Opus)"))
                put(JSONObject().put("id", "audio_flac").put("label", "Audio Sin Pérdida (FLAC - Máxima calidad)"))
                put(JSONObject().put("id", "audio_wav").put("label", "Audio Sin Compresión (WAV - Máxima calidad)"))
            }

            return JSONObject()
                .put("ok", true)
                .put("title", title)
                .put("videoOptions", videoOptions)
                .put("audioOptions", audioOptions)
                .toString()
    }

    private fun downloadWithYtDl(
        url: String,
        optionId: String,
        onProgress: (Int, String) -> Unit
    ): Result<Pair<String, File>> {
        if (!ensureYtDl(context)) return Result.failure(IllegalStateException("Motor yt-dlp inicializando..."))
        fun runOnce(clientArg: String): Result<Pair<String, File>> = runCatching {
            val cleanUrl = url.replace("://m.youtube.com", "://www.youtube.com")
            val tmpDir = File(context.cacheDir, "addocks_dl_${System.currentTimeMillis()}").apply { mkdirs() }
            val req = YoutubeDLRequest(cleanUrl)
            req.addOption("--no-warnings")
            req.addOption("--no-playlist")
            req.addOption("--no-check-certificates")
            req.addOption("--force-ipv4")
            req.addOption("--windows-filenames")
            req.addOption("--add-metadata")
            req.addOption("--extractor-args", "youtube:player_client=$clientArg")
            req.addOption("-o", "${tmpDir.absolutePath}/%(title).90s.%(ext)s")
            if (optionId.startsWith("audio_")) {
                req.addOption("-x")
                if (optionId != "audio_wav") req.addOption("--embed-thumbnail")
                when (optionId) {
                    "audio_min" -> { req.addOption("--audio-format", "mp3"); req.addOption("--audio-quality", "64K") }
                    "audio_128" -> { req.addOption("--audio-format", "m4a"); req.addOption("--audio-quality", "128K") }
                    "audio_320" -> { req.addOption("--audio-format", "mp3"); req.addOption("--audio-quality", "320K") }
                    "audio_opus" -> { req.addOption("--audio-format", "opus"); req.addOption("--audio-quality", "0") }
                    "audio_flac" -> { req.addOption("--audio-format", "flac"); req.addOption("--audio-quality", "0") }
                    "audio_wav" -> { req.addOption("--audio-format", "wav"); req.addOption("--audio-quality", "0") }
                    else -> { req.addOption("--audio-format", "mp3"); req.addOption("--audio-quality", "0") }
                }
            } else {
                val fmt = when {
                    optionId == "video_min" -> "worstvideo[ext=mp4]+worstaudio[ext=m4a]/worst[ext=mp4]/worst"
                    optionId == "video_best" -> "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best"
                    optionId.startsWith("video_") -> {
                        val h = optionId.removePrefix("video_").toIntOrNull() ?: 720
                        "bestvideo[height<=$h][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=$h]+bestaudio/best[height<=$h]/best"
                    }
                    else -> "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best"
                }
                req.addOption("-f", fmt)
                req.addOption("--merge-output-format", "mp4")
                req.addOption("--embed-thumbnail")
            }
            req.addOption("--no-quiet")
            req.addOption("--progress")
            req.addOption("--newline")
            var lastP = 1
            YoutubeDL.getInstance().execute(req, null) { progress, eta, line ->
                val fromFloat = if (progress > 0f) progress.toInt().coerceIn(1, 96) else -1
                val fromLine = if (fromFloat < 0 && !line.isNullOrBlank() && line.contains("%")) {
                    Regex("(\\d+(?:\\.\\d+)?)%").find(line)?.groupValues?.getOrNull(1)?.toFloatOrNull()?.toInt()?.coerceIn(1, 96) ?: -1
                } else -1
                val p = when {
                    fromFloat > 0 -> fromFloat.coerceAtLeast(lastP)
                    fromLine > 0 -> fromLine.coerceAtLeast(lastP)
                    !line.isNullOrBlank() && (line.contains("[ExtractAudio]") || line.contains("[Merger]") || line.contains("[EmbedThumbnail]")) -> 98
                    else -> lastP
                }
                lastP = p
                val info = when {
                    p >= 98 -> "Integrando miniatura y formato..."
                    eta > 0 -> "$p% · ${eta}s restantes"
                    else -> "Descargando $p%..."
                }
                onProgress(p, info)
            }
            val outFile = tmpDir.listFiles()?.firstOrNull { it.isFile && it.length() > 0 }
                ?: error("yt-dlp no generó archivo de salida")
            outFile.name to outFile
        }

        val first = runOnce("visionos,android_vr,ios")
        if (first.isSuccess) return first
        onProgress(2, "Actualizando motor de descargas...")
        forceUpdateYtDl(context.applicationContext)
        val second = runOnce("visionos,tv_embedded,android_vr")
        if (second.isSuccess) return second
        return runOnce("ios,mweb")
    }

    internal fun downloadYouTubeMedia(
        url: String,
        optionId: String,
        upscaleMode: String,
        onProgress: (Int, String) -> Unit = { _, _ -> }
    ): String {
        val ytDlAttempt = downloadWithYtDl(url, optionId, onProgress)
        ytDlAttempt.getOrNull()?.let { (fileName, tmpFile) ->
            return runCatching {
                val mime = when {
                    fileName.endsWith(".mp3", true) -> "audio/mpeg"
                    fileName.endsWith(".m4a", true) -> "audio/mp4"
                    fileName.endsWith(".opus", true) -> "audio/opus"
                    fileName.endsWith(".flac", true) -> "audio/flac"
                    fileName.endsWith(".wav", true) -> "audio/wav"
                    fileName.endsWith(".webm", true) -> "audio/webm"
                    else -> "video/mp4"
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, mime)
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AdDock")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: error("No se pudo crear el archivo en Descargas/AdDock")
                    resolver.openOutputStream(itemUri)?.use { out ->
                        tmpFile.inputStream().use { inp -> inp.copyTo(out, 16384) }
                    } ?: error("No se pudo escribir el archivo")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                } else {
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "AdDock").apply { mkdirs() }
                    tmpFile.copyTo(File(dir, fileName), overwrite = true)
                }
                tmpFile.parentFile?.deleteRecursively()
                viewModel.recordDownload(fileName, url)
                JSONObject().put("ok", true).put("file", "Downloads/AdDock/$fileName").put("upscaleNote", "").toString()
            }.getOrElse { err ->
                JSONObject().put("ok", false).put("error", err.message ?: "Error guardando archivo").toString()
            }
        }

        val videoId = extractYouTubeVideoId(url)
            ?: return JSONObject().put("ok", false).put("error", "No se pudo descargar este enlace.").toString()

        return runCatching {
            val innertube = queryInnertubePlayer(videoId)
            val data = innertube?.json
            val cap = capturedStreams[videoId]
            if (data == null && cap == null) {
                val rawErr = ytDlAttempt.exceptionOrNull()?.message.orEmpty()
                val cleanErr = rawErr.lines()
                    .filterNot { it.trim().startsWith("WARNING:", ignoreCase = true) || it.contains("older than 90 days", ignoreCase = true) }
                    .joinToString(" ")
                    .trim()
                    .take(100)
                error(if (cleanErr.isNotBlank()) "No se pudo descargar: $cleanErr" else "No se pudo obtener el flujo de YouTube. Inténtalo de nuevo.")
            }

            val isAudio = optionId.startsWith("audio_")
            data class Candidate(val title: String, val streamUrl: String, val ext: String, val mime: String, val ua: String, val sendWebHeaders: Boolean)
            val candidates = mutableListOf<Candidate>()
            val webCookies = runCatching { CookieManager.getInstance().getCookie("https://www.youtube.com") }.getOrNull().orEmpty()
            val mobileChromeUa = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

            // Candidate 1: Live WebView captured stream (authorized with active session, bypasses 403)
            if (cap != null) {
                val (capTitle, capAudio, capVideo) = cap
                val t = capTitle.ifBlank { "AdDock_Media" }
                if (isAudio && capAudio.isNotBlank()) {
                    val isWebm = capAudio.contains("mime=audio%2Fwebm") || capAudio.contains("mime=audio/webm")
                    candidates.add(Candidate(t, capAudio, if (isWebm) "webm" else "m4a", if (isWebm) "audio/webm" else "audio/mp4", mobileChromeUa, true))
                } else if (!isAudio) {
                    val v = capVideo.ifBlank { capAudio }
                    if (v.isNotBlank()) candidates.add(Candidate(t, v, "mp4", "video/mp4", mobileChromeUa, true))
                }
            }

            // Candidate 2: Innertube stream with EXACT matching client User-Agent (and NO browser Origin/Referer on mobile clients!)
            if (data != null && innertube != null) {
                val rawTitle = data.optJSONObject("videoDetails")?.optString("title", "AdDock_Media") ?: "AdDock_Media"
                val streaming = data.optJSONObject("streamingData")
                if (streaming != null) {
                    val muxed = mutableListOf<JSONObject>()
                    streaming.optJSONArray("formats")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            val f = arr.getJSONObject(i)
                            if (f.has("url")) muxed.add(f)
                        }
                    }
                    val adaptive = mutableListOf<JSONObject>()
                    streaming.optJSONArray("adaptiveFormats")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            val f = arr.getJSONObject(i)
                            if (f.has("url")) adaptive.add(f)
                        }
                    }
                    if (isAudio) {
                        val audioStreams = adaptive.filter { it.optString("mimeType").startsWith("audio/") }
                            .sortedBy { it.optInt("bitrate", 0) }
                        val chosen = when (optionId) {
                            "audio_min" -> audioStreams.firstOrNull()
                            "audio_opus", "audio_flac", "audio_wav" ->
                                audioStreams.lastOrNull { it.optString("mimeType").contains("webm") } ?: audioStreams.lastOrNull()
                            "audio_320" -> audioStreams.lastOrNull()
                            else -> audioStreams.lastOrNull { it.optString("mimeType").contains("mp4") } ?: audioStreams.lastOrNull()
                        }
                        if (chosen != null) {
                            val mt = chosen.optString("mimeType")
                            candidates.add(Candidate(rawTitle, chosen.getString("url"), if (mt.contains("webm")) "webm" else "m4a", if (mt.contains("webm")) "audio/webm" else "audio/mp4", innertube.userAgent, innertube.isBrowserClient))
                        }
                    } else {
                        val targetHeight = optionId.removePrefix("video_").toIntOrNull()
                        val combined = (muxed + adaptive.filter { it.optString("mimeType").startsWith("video/mp4") })
                        val chosen = when {
                            optionId == "video_min" -> muxed.minByOrNull { it.optInt("height", 9999) } ?: combined.firstOrNull()
                            optionId == "video_best" -> muxed.maxByOrNull { it.optInt("height", 0) } ?: combined.maxByOrNull { it.optInt("height", 0) }
                            targetHeight != null -> muxed.firstOrNull { it.optInt("height") == targetHeight }
                                ?: combined.minByOrNull { kotlin.math.abs(it.optInt("height", 720) - targetHeight) }
                            else -> muxed.lastOrNull() ?: combined.firstOrNull()
                        }
                        if (chosen != null) {
                            candidates.add(Candidate(rawTitle, chosen.getString("url"), "mp4", "video/mp4", innertube.userAgent, innertube.isBrowserClient))
                        }
                    }
                }
            }

            // Candidate 3: Piped proxy fallback
            if (candidates.size <= 1) {
                queryPipedFallback(videoId)?.let { pJson ->
                    val pTitle = pJson.optJSONObject("videoDetails")?.optString("title", "AdDock_Media") ?: "AdDock_Media"
                    val st = pJson.optJSONObject("streamingData")
                    val arr = if (isAudio) st?.optJSONArray("adaptiveFormats") else st?.optJSONArray("formats")
                    val firstUrl = if (arr != null && arr.length() > 0) arr.getJSONObject(0).optString("url") else ""
                    if (firstUrl.isNotBlank()) {
                        candidates.add(Candidate(pTitle, firstUrl, if (isAudio) "m4a" else "mp4", if (isAudio) "audio/mp4" else "video/mp4", "ParrotBrowser/2.2", false))
                    }
                }
            }

            if (candidates.isEmpty()) error("No se encontraron flujos disponibles para este video.")

            var openConn: HttpURLConnection? = null
            var chosenCand: Candidate? = null
            var lastCode = 0
            for (cand in candidates) {
                val c = (URL(cand.streamUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 60000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", cand.ua)
                    setRequestProperty("Accept", "*/*")
                    setRequestProperty("Range", "bytes=0-")
                    if (cand.sendWebHeaders) {
                        setRequestProperty("Origin", "https://www.youtube.com")
                        setRequestProperty("Referer", "https://www.youtube.com/")
                        if (webCookies.isNotBlank()) setRequestProperty("Cookie", webCookies)
                    }
                }
                val code = runCatching { c.responseCode }.getOrDefault(0)
                if (code in 200..299) {
                    openConn = c
                    chosenCand = cand
                    break
                } else {
                    lastCode = code
                    runCatching { c.disconnect() }
                }
            }
            val conn = openConn ?: error("YouTube rechazó la descarga (HTTP $lastCode). Reproduce el video 1 segundo e inténtalo de nuevo.")
            val cand = chosenCand!!
            val safeTitle = cand.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(80).ifBlank { "Multimedia" }
            val fileName = "$safeTitle.${cand.ext}"
            val mime = cand.mime
            val streamUrl = cand.streamUrl

            val totalLen = conn.contentLengthLong.coerceAtLeast(0L)
            fun copyWithProgress(inp: java.io.InputStream, out: java.io.OutputStream) {
                val buf = ByteArray(32768)
                var total = 0L
                var lastPct = -1
                while (true) {
                    val n = inp.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    total += n
                    if (totalLen > 0) {
                        val pct = ((total * 100L) / totalLen).toInt().coerceIn(1, 99)
                        if (pct != lastPct) {
                            lastPct = pct
                            val dlMb = String.format(java.util.Locale.US, "%.1f", total / 1048576.0)
                            val totMb = String.format(java.util.Locale.US, "%.1f", totalLen / 1048576.0)
                            onProgress(pct, "$dlMb MB de $totMb MB ($pct%)")
                        }
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AdDock")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("No se pudo crear el archivo en Descargas/AdDock")
                resolver.openOutputStream(itemUri)?.use { out ->
                    conn.inputStream.use { inp -> copyWithProgress(inp, out) }
                } ?: error("No se pudo escribir el archivo")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "AdDock"
                )
                dir.mkdirs()
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { out ->
                    conn.inputStream.use { inp -> copyWithProgress(inp, out) }
                }
            }
            viewModel.recordDownload(fileName, streamUrl)

            JSONObject()
                .put("ok", true)
                .put("file", "Downloads/AdDock/$fileName")
                .put("upscaleNote", if (upscaleMode != "none") "Descargado en Android" else "")
                .toString()
        }.getOrElse { err ->
            JSONObject().put("ok", false).put("error", err.message ?: "Error en descarga").toString()
        }
    }

    private fun parseIntPref(raw: String?): Int =
        raw?.trim()?.toIntOrNull() ?: 0

    private fun parseStoredValue(raw: String): Any {
        return when {
            raw == "true" -> true
            raw == "false" -> false
            raw == "null" -> JSONObject.NULL
            raw.startsWith("{") -> runCatching { JSONObject(raw) }.getOrDefault(raw)
            raw.startsWith("[") -> runCatching { JSONArray(raw) }.getOrDefault(raw)
            raw.toLongOrNull() != null -> raw.toLong()
            raw.toDoubleOrNull() != null -> raw.toDouble()
            raw.startsWith("\"") && raw.endsWith("\"") && raw.length >= 2 ->
                raw.substring(1, raw.length - 1)
            else -> raw
        }
    }
}
