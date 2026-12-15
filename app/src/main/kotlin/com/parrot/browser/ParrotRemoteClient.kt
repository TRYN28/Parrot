package com.parrot.browser

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

data class RemoteDesktopDevice(
    val deviceId: String,
    val deviceName: String,
    val account: String,
    val ip: String,
    val port: Int,
    val playingTitle: String = "",
    val isPlaying: Boolean = false
)

data class RemoteSearchResult(
    val videoId: String,
    val title: String,
    val channel: String,
    val duration: String,
    val thumbnail: String,
    val url: String
)

data class RemotePlayerStatus(
    val ok: Boolean = false,
    val requiresPin: Boolean = false,
    val error: String? = null,
    val deviceName: String = "",
    val account: String = "",
    val tabTitle: String = "",
    val tabUrl: String = "",
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val thumbnail: String = "",
    val currentTime: Double = 0.0,
    val duration: Double = 0.0,
    val isMuted: Boolean = false,
    val volume: Double = 1.0,
    val searchResults: List<RemoteSearchResult> = emptyList()
)

data class RemoteControllerProfile(
    val profileName: String = "Parrot Android",
    val account: String = "",
    val deviceName: String = android.os.Build.MODEL?.trim().orEmpty().ifBlank { "Android" },
    val avatar: String = "",
    val avatarColorHex: String = "#3A6B88",
    val localIp: String = ""
)

object ParrotRemoteClient {
    const val DISCOVERY_PORT = 47820

    fun getLocalIpv4(): String = runCatching {
        java.net.NetworkInterface.getNetworkInterfaces()?.toList()?.forEach { nif ->
            if (!nif.isUp || nif.isLoopback) return@forEach
            nif.inetAddresses?.toList()?.forEach { addr ->
                if (!addr.isLoopbackAddress && addr is java.net.Inet4Address) {
                    val host = addr.hostAddress.orEmpty()
                    if (host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("172.")) {
                        return host
                    }
                }
            }
        }
        ""
    }.getOrDefault("")

    fun discoverDesktopDevices(timeoutMs: Int = 2200): List<RemoteDesktopDevice> {
        val found = linkedMapOf<String, RemoteDesktopDevice>()
        runCatching {
            DatagramSocket().use { sock ->
                sock.broadcast = true
                sock.soTimeout = 400
                val probe = "PARROT_DISCOVER".toByteArray(Charsets.UTF_8)
                val bcast = InetAddress.getByName("255.255.255.255")
                sock.send(DatagramPacket(probe, probe.size, bcast, DISCOVERY_PORT))

                val deadline = System.currentTimeMillis() + timeoutMs
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    val pkt = DatagramPacket(buf, buf.size)
                    val received = runCatching { sock.receive(pkt); true }.getOrDefault(false)
                    if (!received) continue
                    val raw = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                    if (obj.optString("type") != "PARROT_DESKTOP_ANNOUNCE") continue
                    val devId = obj.optString("device_id").ifBlank { pkt.address.hostAddress.orEmpty() }
                    val ip = pkt.address.hostAddress?.takeIf { it.isNotBlank() && it != "0.0.0.0" }
                        ?: obj.optString("ip", "")
                    if (ip.isBlank()) continue
                    found[devId] = RemoteDesktopDevice(
                        deviceId = devId,
                        deviceName = obj.optString("device_name", "Parrot Desktop"),
                        account = obj.optString("account", ""),
                        ip = ip,
                        port = obj.optInt("port", 47821),
                        playingTitle = obj.optString("playing_title", ""),
                        isPlaying = obj.optBoolean("is_playing", false)
                    )
                }
            }
        }
        return found.values.toList()
    }

    fun probeManualHost(ip: String, port: Int = 47821): RemoteDesktopDevice? = runCatching {
        val conn = URL("http://${ip.trim()}:$port/discover").openConnection() as HttpURLConnection
        conn.connectTimeout = 2500
        conn.readTimeout = 2500
        if (conn.responseCode !in 200..299) return null
        val obj = JSONObject(conn.inputStream.bufferedReader().readText())
        if (!obj.optBoolean("ok", false)) return null
        RemoteDesktopDevice(
            deviceId = obj.optString("device_id", ip),
            deviceName = obj.optString("device_name", "Parrot Desktop"),
            account = obj.optString("account", ""),
            ip = ip.trim(),
            port = obj.optInt("port", port),
            playingTitle = obj.optString("playing_title", ""),
            isPlaying = obj.optBoolean("is_playing", false)
        )
    }.getOrNull()

    private fun clientNameHeader(controller: RemoteControllerProfile): String {
        val name = controller.profileName.trim().ifBlank { controller.deviceName }
        val dev = controller.deviceName.trim()
        return if (dev.isNotEmpty() && !name.equals(dev, ignoreCase = true)) "$name · $dev" else name
    }

    private fun applyControllerHeaders(conn: HttpURLConnection, controller: RemoteControllerProfile, pin: String) {
        conn.setRequestProperty("X-Parrot-Account", controller.account.trim())
        conn.setRequestProperty("X-Parrot-Pin", pin.trim())
        conn.setRequestProperty("X-Parrot-Client", clientNameHeader(controller))
        conn.setRequestProperty("X-Parrot-Profile", controller.profileName.trim())
        conn.setRequestProperty("X-Parrot-Device", controller.deviceName.trim())
        conn.setRequestProperty("X-Parrot-Color", controller.avatarColorHex.trim())
        if (controller.localIp.isNotBlank()) {
            conn.setRequestProperty("X-Parrot-Client-Ip", controller.localIp.trim())
        }
    }

    fun sendConnect(
        device: RemoteDesktopDevice,
        controller: RemoteControllerProfile,
        pin: String
    ): JSONObject? = runCatching {
        val conn = URL("http://${device.ip}:${device.port}/connect").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        applyControllerHeaders(conn, controller, pin)
        val payload = JSONObject().apply {
            put("profile_name", controller.profileName)
            put("account", controller.account)
            put("device_name", controller.deviceName)
            put("avatar", controller.avatar)
            put("avatar_color", controller.avatarColorHex)
            put("client_ip", controller.localIp)
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.readText().orEmpty()
        JSONObject(text)
    }.getOrNull()

    fun sendDisconnect(
        device: RemoteDesktopDevice,
        controller: RemoteControllerProfile,
        pin: String
    ) {
        runCatching {
            val conn = URL("http://${device.ip}:${device.port}/disconnect").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 2500
            conn.readTimeout = 2500
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            applyControllerHeaders(conn, controller, pin)
            val payload = JSONObject().apply {
                put("profile_name", controller.profileName)
                put("account", controller.account)
                put("device_name", controller.deviceName)
                put("client_ip", controller.localIp)
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            conn.responseCode
        }
    }

    fun fetchStatus(device: RemoteDesktopDevice, controller: RemoteControllerProfile, pin: String): RemotePlayerStatus = runCatching {
        val conn = URL("http://${device.ip}:${device.port}/status").openConnection() as HttpURLConnection
        conn.connectTimeout = 3000
        conn.readTimeout = 3000
        applyControllerHeaders(conn, controller, pin)
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.readText().orEmpty()
        val obj = runCatching { JSONObject(body) }.getOrNull() ?: JSONObject()
        if (code == 401) {
            return RemotePlayerStatus(
                ok = false,
                requiresPin = true,
                error = obj.optString("error", "Cuenta diferente. Ingresa el PIN del PC."),
                deviceName = device.deviceName,
                account = device.account
            )
        }
        if (code !in 200..299) {
            return RemotePlayerStatus(ok = false, error = obj.optString("error", "Sin respuesta del PC"))
        }
        val resArr = obj.optJSONArray("search_results") ?: JSONArray()
        val results = (0 until resArr.length()).map { i ->
            val r = resArr.getJSONObject(i)
            RemoteSearchResult(
                videoId = r.optString("video_id"),
                title = r.optString("title"),
                channel = r.optString("channel"),
                duration = r.optString("duration"),
                thumbnail = r.optString("thumbnail"),
                url = r.optString("url")
            )
        }
        RemotePlayerStatus(
            ok = true,
            deviceName = obj.optString("device_name", device.deviceName),
            account = obj.optString("account", device.account),
            tabTitle = obj.optString("tab_title"),
            tabUrl = obj.optString("tab_url"),
            isPlaying = obj.optBoolean("is_playing", false),
            title = obj.optString("title"),
            artist = obj.optString("artist"),
            thumbnail = obj.optString("thumbnail"),
            currentTime = obj.optDouble("current_time", 0.0),
            duration = obj.optDouble("duration", 0.0),
            isMuted = obj.optBoolean("is_muted", false),
            volume = obj.optDouble("volume", 1.0),
            searchResults = results
        )
    }.getOrElse {
        RemotePlayerStatus(ok = false, error = "No se pudo conectar con ${device.deviceName}")
    }

    fun sendCommand(
        device: RemoteDesktopDevice,
        controller: RemoteControllerProfile,
        pin: String,
        payload: JSONObject
    ): JSONObject? = runCatching {
        val conn = URL("http://${device.ip}:${device.port}/cmd").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 5000
        conn.readTimeout = 8000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        applyControllerHeaders(conn, controller, pin)
        if (!payload.has("profile_name")) payload.put("profile_name", controller.profileName)
        if (!payload.has("device_name")) payload.put("device_name", controller.deviceName)
        if (!payload.has("account")) payload.put("account", controller.account)
        if (!payload.has("avatar_color")) payload.put("avatar_color", controller.avatarColorHex)
        if (!payload.has("client_ip")) payload.put("client_ip", controller.localIp)
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.readText().orEmpty()
        JSONObject(text)
    }.getOrNull()

    fun downloadThumbnail(url: String): Bitmap? = runCatching {
        if (!url.startsWith("http")) return null
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        conn.inputStream.use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    fun searchYouTubeDirect(query: String): List<RemoteSearchResult> = runCatching {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val enc = java.net.URLEncoder.encode(q, "UTF-8")
        val conn = URL("https://www.youtube.com/results?search_query=$enc").openConnection() as HttpURLConnection
        conn.connectTimeout = 9000
        conn.readTimeout = 9000
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
        conn.setRequestProperty("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
        conn.setRequestProperty("Cookie", "CONSENT=YES+1; SOCS=CAI")
        val html = conn.inputStream.bufferedReader().readText()
        val markers = listOf("var ytInitialData = ", "window[\"ytInitialData\"] = ", "ytInitialData = ")
        var rootObj: JSONObject? = null
        for (m in markers) {
            val s = html.indexOf(m)
            if (s >= 0) {
                val rest = html.substring(s + m.length)
                val e = rest.indexOf(";</script>")
                if (e > 0) {
                    rootObj = runCatching { JSONObject(rest.substring(0, e)) }.getOrNull()
                    if (rootObj != null) break
                }
            }
        }
        val out = mutableListOf<RemoteSearchResult>()
        val seen = mutableSetOf<String>()
        fun walk(node: Any?) {
            if (out.size >= 20 || node == null) return
            when (node) {
                is JSONObject -> {
                    val vr = node.optJSONObject("videoRenderer")
                    if (vr != null) {
                        val vid = vr.optString("videoId")
                        if (vid.length == 11 && seen.add(vid)) {
                            val titleRuns = vr.optJSONObject("title")?.optJSONArray("runs")
                            val title = titleRuns?.optJSONObject(0)?.optString("text")?.takeIf { it.isNotBlank() }
                                ?: vr.optJSONObject("title")?.optString("simpleText")?.takeIf { it.isNotBlank() }
                                ?: "Video"
                            val chRuns = vr.optJSONObject("ownerText")?.optJSONArray("runs")
                                ?: vr.optJSONObject("longBylineText")?.optJSONArray("runs")
                            val channel = chRuns?.optJSONObject(0)?.optString("text")?.takeIf { it.isNotBlank() } ?: "YouTube"
                            val duration = vr.optJSONObject("lengthText")?.optString("simpleText").orEmpty()
                            out.add(
                                RemoteSearchResult(
                                    videoId = vid,
                                    title = title,
                                    channel = channel,
                                    duration = duration,
                                    thumbnail = "https://i.ytimg.com/vi/$vid/mqdefault.jpg",
                                    url = "https://www.youtube.com/watch?v=$vid"
                                )
                            )
                        }
                    }
                    val lm = node.optJSONObject("lockupViewModel")
                    if (lm != null) {
                        val vid = lm.optString("contentId")
                        if (vid.length == 11 && seen.add(vid)) {
                            val meta = lm.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
                            val title = meta?.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() } ?: "Video"
                            val rows = meta?.optJSONObject("metadata")?.optJSONObject("contentMetadataViewModel")?.optJSONArray("metadataRows")
                            val channel = rows?.optJSONObject(0)?.optJSONArray("metadataParts")?.optJSONObject(0)?.optJSONObject("text")?.optString("content")?.takeIf { it.isNotBlank() } ?: "YouTube"
                            out.add(
                                RemoteSearchResult(
                                    videoId = vid,
                                    title = title,
                                    channel = channel,
                                    duration = "",
                                    thumbnail = "https://i.ytimg.com/vi/$vid/mqdefault.jpg",
                                    url = "https://www.youtube.com/watch?v=$vid"
                                )
                            )
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        walk(node.opt(keys.next()))
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        walk(node.opt(i))
                    }
                }
            }
        }
        walk(rootObj)
        out
    }.getOrDefault(emptyList())
}
