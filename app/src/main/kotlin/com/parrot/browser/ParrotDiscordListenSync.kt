package com.parrot.browser

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class ListenJoinRequest(
    val id: String,
    val from: String,
    val room: String
)

object ParrotDiscordListenSync {

    fun detectPlatform(url: String): String {
        val low = url.lowercase(Locale.ROOT)
        return when {
            low.contains("music.youtube.com") -> "YouTube Music"
            low.contains("youtube.com") || low.contains("youtu.be") -> "YouTube"
            low.contains("spotify.com") -> "Spotify"
            low.contains("deezer.com") -> "Deezer"
            low.contains("claromusica.com") -> "Claro Música"
            low.contains("clarovideo.com") -> "Claro Video"
            low.contains("soundcloud.com") -> "SoundCloud"
            low.contains("music.apple.com") -> "Apple Music"
            low.contains("tidal.com") -> "Tidal"
            low.contains("twitch.tv") -> "Twitch"
            low.contains("vimeo.com") -> "Vimeo"
            else -> "Parrot Browser"
        }
    }

    fun generateRoomCode(): String {
        val n = (System.currentTimeMillis() % 9000L) + 1000L
        return "PARROT-$n"
    }

    fun publishRoomEvent(roomCode: String, payload: JSONObject) {
        val clean = roomCode.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.lowercase(Locale.ROOT)
        if (clean.isBlank()) return
        runCatching {
            val conn = (URL("https://ntfy.sh/parrot_listen_$clean").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 6000
                doOutput = true
                setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                setRequestProperty("User-Agent", "ParrotBrowser/2.15")
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            conn.responseCode
            conn.disconnect()
        }
    }

    fun postDiscordWebhookActivity(webhookUrl: String, title: String, platform: String, url: String, roomCode: String) {
        val clean = webhookUrl.trim()
        if (!clean.startsWith("https://discord.com/api/webhooks/") && !clean.startsWith("https://discordapp.com/api/webhooks/")) return
        runCatching {
            val desc = buildString {
                append("Escuchando **$title** en **$platform** desde Parrot Browser")
                if (roomCode.isNotBlank()) append("\nSala Escuchar juntos: `$roomCode`")
                if (url.startsWith("http")) append("\n$url")
            }
            val body = JSONObject().apply {
                put("username", "Parrot · Escuchando")
                put("content", desc)
            }.toString()
            val conn = (URL(clean).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7000
                readTimeout = 7000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("User-Agent", "ParrotBrowser/2.15")
            }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            conn.responseCode
            conn.disconnect()
        }
    }

    fun listenRoomBlocking(
        roomCode: String,
        isStillActive: () -> Boolean,
        onEvent: (JSONObject) -> Unit
    ) {
        val clean = roomCode.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.lowercase(Locale.ROOT)
        if (clean.isBlank()) return
        val sseUrl = "https://ntfy.sh/parrot_listen_$clean/sse"
        while (isStillActive()) {
            runCatching {
                val conn = (URL(sseUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 65000
                    setRequestProperty("User-Agent", "ParrotBrowser/2.15")
                }
                BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { br ->
                    var line = br.readLine()
                    while (line != null && isStillActive()) {
                        if (line.startsWith("data:")) {
                            val raw = line.removePrefix("data:").trim()
                            runCatching {
                                val outer = JSONObject(raw)
                                val msg = outer.optString("message", "")
                                if (msg.startsWith("{")) {
                                    onEvent(JSONObject(msg))
                                }
                            }
                        }
                        line = br.readLine()
                    }
                }
                conn.disconnect()
            }
            if (isStillActive()) {
                runCatching { Thread.sleep(2000L) }
            }
        }
    }
}
