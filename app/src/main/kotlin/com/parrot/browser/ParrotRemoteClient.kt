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

object ParrotRemoteClient {
    const val DISCOVERY_PORT = 47820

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

    private fun clientNameHeader(account: String): String {
        val model = android.os.Build.MODEL?.trim().orEmpty().ifBlank { "Android" }
        val acc = account.trim()
        return if (acc.isNotEmpty()) "$model ($acc)" else model
    }

    fun fetchStatus(device: RemoteDesktopDevice, account: String, pin: String): RemotePlayerStatus = runCatching {
        val conn = URL("http://${device.ip}:${device.port}/status").openConnection() as HttpURLConnection
        conn.connectTimeout = 3000
        conn.readTimeout = 3000
        conn.setRequestProperty("X-Parrot-Account", account.trim())
        conn.setRequestProperty("X-Parrot-Pin", pin.trim())
        conn.setRequestProperty("X-Parrot-Client", clientNameHeader(account))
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
        account: String,
        pin: String,
        payload: JSONObject
    ): JSONObject? = runCatching {
        val conn = URL("http://${device.ip}:${device.port}/cmd").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 5000
        conn.readTimeout = 8000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        conn.setRequestProperty("X-Parrot-Account", account.trim())
        conn.setRequestProperty("X-Parrot-Pin", pin.trim())
        conn.setRequestProperty("X-Parrot-Client", clientNameHeader(account))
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
}
