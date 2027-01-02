package com.parrot.browser

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sqrt

object SariVoiceEngine {

    private const val TRUSTED_CLIENT_TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
    private const val SEC_MS_GEC_VERSION = "2-143.0.3650.75"
    private const val WIN_EPOCH = 11_644_473_600.0

    private val SHA256_INITIAL = uintArrayOf(
        0x6A09E667u, 0xBB67AE85u, 0x3C6EF372u, 0xA54FF53Au,
        0x510E527Fu, 0x9B05688Cu, 0x1F83D9ABu, 0x5BE0CD19u
    )
    private val SHA256_STATE = uintArrayOf(
        0xFD9FBEA2u, 0x91243CE7u, 0xBE499094u, 0xCD2E1E0Au,
        0x6C006F49u, 0x04BD35ABu, 0xFEB0A7E4u, 0x03EFFBD2u
    )
    private val SHA256_SCHEDULE = uintArrayOf(
        0xEB24BF9Eu, 0x1558691Fu, 0xA0C09EE2u, 0x0CFA32BAu,
        0xA622EE8Cu, 0xD1DD9491u, 0xC0DD25A0u, 0xF9E70AB6u,
        0xF0C31573u, 0x7058CE4Eu, 0x7188E606u, 0x00E5AB33u,
        0xD258B060u, 0x72766564u
    )
    private val SHA256_ROUND_CONSTANTS = uintArrayOf(
        0x428A2F98u, 0x71374491u, 0xB5C0FBCFu, 0xE9B5DBA5u, 0x3956C25Bu, 0x59F111F1u, 0x923F82A4u, 0xAB1C5ED5u,
        0xD807AA98u, 0x12835B01u, 0x243185BEu, 0x550C7DC3u, 0x72BE5D74u, 0x80DEB1FEu, 0x9BDC06A7u, 0xC19BF174u,
        0xE49B69C1u, 0xEFBE4786u, 0x0FC19DC6u, 0x240CA1CCu, 0x2DE92C6Fu, 0x4A7484AAu, 0x5CB0A9DCu, 0x76F988DAu,
        0x983E5152u, 0xA831C66Du, 0xB00327C8u, 0xBF597FC7u, 0xC6E00BF3u, 0xD5A79147u, 0x06CA6351u, 0x14292967u,
        0x27B70A85u, 0x2E1B2138u, 0x4D2C6DFCu, 0x53380D13u, 0x650A7354u, 0x766A0ABBu, 0x81C2C92Eu, 0x92722C85u,
        0xA2BFE8A1u, 0xA81A664Bu, 0xC24B8B70u, 0xC76C51A3u, 0xD192E819u, 0xD6990624u, 0xF40E3585u, 0x106AA070u,
        0x19A4C116u, 0x1E376C08u, 0x2748774Cu, 0x34B0BCB5u, 0x391C0CB3u, 0x4ED8AA4Au, 0x5B9CCA4Fu, 0x682E6FF3u,
        0x748F82EEu, 0x78A5636Fu, 0x84C87814u, 0x8CC70208u, 0x90BEFFFAu, 0xA4506CEBu, 0xBEF9A3F7u, 0xC67178F2u
    )
    private const val SHA256_ADJUSTMENT = 0xC9DC06A7u
    private const val SHA256_SIGMA0_ADJUSTMENT = 0x059C0B80u
    private const val SHA256_SIGMA1_ADJUSTMENT = 0x000B92C0u

    private val CS64_COEFFICIENTS = arrayOf(
        0xE82E91B1u to 0xB32700D0u,
        0x44DE24C6u to 0x88DFF51Du,
        0x3BEB65BCu to 0x29514038u,
        0xC89C5933u to 0xB328CBDFu,
        0x8D1EC211u to 0xD405B4D5u,
        0x314EF5D5u to 0x26E55F3Cu,
        0xE92491B1u to 0x607801C6u,
        0xF0A5B9D5u to 0x82B2C1FBu,
        0x06064CF3u to 0xFA51A3DAu,
        0xDA79FA60u to 0x207CC464u,
        0xBED20560u to 0x3C3C74F3u,
        0x89F9C9F8u to 0xD2D14B61u,
        0x35FA38C6u to 0xBB04A2C1u,
        0xCB49E3C6u to 0xC5626167u
    )
    private const val CS64_FACTOR = 0x82893933u
    private const val CS64_ADJUSTMENT0 = 0xF2F90B1Au
    private const val CS64_ADJUSTMENT1 = 0x0B1A0000u

    private inline fun rol16(v: UInt): UInt = (v shl 16) or (v shr 16)
    private inline fun ror(v: UInt, n: Int): UInt = (v shr n) or (v shl (32 - n))
    private inline fun sigma0(v: UInt): UInt = ror(v, 7) xor ror(v, 18) xor (v shr 3)
    private inline fun sigma1(v: UInt): UInt = ror(v, 17) xor ror(v, 19) xor (v shr 10)

    @OptIn(ExperimentalUnsignedTypes::class)
    private fun sha256Rounds(state: UIntArray, words: UIntArray, firstRound: Int): UIntArray {
        var a = state[0]; var b = state[1]; var c = state[2]; var d = state[3]
        var e = state[4]; var f = state[5]; var g = state[6]; var h = state[7]
        for (idx in firstRound until 64) {
            val k = if (firstRound == 14 && idx == 14) SHA256_ADJUSTMENT else SHA256_ROUND_CONSTANTS[idx]
            val s1 = ror(e, 6) xor ror(e, 11) xor ror(e, 25)
            val ch = g xor (e and (f xor g))
            val t1 = h + s1 + ch + k + words[idx]
            val s0 = ror(a, 2) xor ror(a, 13) xor ror(a, 22)
            val maj = (a and b) or (c and (a or b))
            val t2 = s0 + maj
            h = g; g = f; f = e; e = d + t1; d = c; c = b; b = a; a = t1 + t2
        }
        return uintArrayOf(a, b, c, d, e, f, g, h)
    }

    @OptIn(ExperimentalUnsignedTypes::class)
    private fun expandSha256Schedule(words: UIntArray, firstWord: Int) {
        for (i in firstWord until 64) {
            words[i] = sigma1(words[i - 2]) + words[i - 7] + sigma0(words[i - 15]) + words[i - 16]
        }
    }

    private fun readBeU32(b: ByteArray, off: Int): UInt {
        return ((b[off].toUInt() and 0xFFu) shl 24) or
            ((b[off + 1].toUInt() and 0xFFu) shl 16) or
            ((b[off + 2].toUInt() and 0xFFu) shl 8) or
            (b[off + 3].toUInt() and 0xFFu)
    }

    private fun readLeU32(b: ByteArray, off: Int): UInt {
        return (b[off].toUInt() and 0xFFu) or
            ((b[off + 1].toUInt() and 0xFFu) shl 8) or
            ((b[off + 2].toUInt() and 0xFFu) shl 16) or
            ((b[off + 3].toUInt() and 0xFFu) shl 24)
    }

    @OptIn(ExperimentalUnsignedTypes::class)
    private fun sha256Digest(data: ByteArray): ByteArray {
        val words0 = UIntArray(64)
        words0[14] = ((data[0].toUInt() and 0xFFu) shl 16) or
            ((data[1].toUInt() and 0xFFu) shl 8) or
            (data[2].toUInt() and 0xFFu)
        words0[15] = readBeU32(data, 3)
        for (idx in 16 until 30) {
            var v = SHA256_SCHEDULE[idx - 16]
            if (idx - 2 >= 14) {
                v += if (idx == 16) (sigma1(words0[idx - 2]) xor SHA256_SIGMA1_ADJUSTMENT) else sigma1(words0[idx - 2])
            }
            if (idx - 7 >= 14) v += words0[idx - 7]
            if (idx - 15 >= 14) {
                v += if (idx == 29) (sigma0(words0[idx - 15]) xor SHA256_SIGMA0_ADJUSTMENT) else sigma0(words0[idx - 15])
            }
            words0[idx] = v
        }
        words0[30] = sigma1(words0[28]) + words0[23] + sigma0(words0[15]) + words0[14] + SHA256_ADJUSTMENT - SHA256_ROUND_CONSTANTS[14]
        expandSha256Schedule(words0, 31)
        val working0 = sha256Rounds(SHA256_STATE, words0, 14)
        var state = UIntArray(8) { SHA256_INITIAL[it] + working0[it] }

        val length = 57 + data.size
        val padZeros = Math.floorMod(55 - length, 64)
        val tailLen = data.size - 7
        val padded = ByteArray(tailLen + 1 + padZeros + 8)
        System.arraycopy(data, 7, padded, 0, tailLen)
        padded[tailLen] = 0x80.toByte()
        val bitLen = length.toLong() * 8L
        ByteBuffer.wrap(padded, padded.size - 8, 8).order(ByteOrder.BIG_ENDIAN).putLong(bitLen)

        var off = 0
        while (off < padded.size) {
            val w = UIntArray(64)
            for (i in 0 until 16) w[i] = readBeU32(padded, off + i * 4)
            expandSha256Schedule(w, 16)
            val wk = sha256Rounds(state, w, 0)
            for (i in 0 until 8) state[i] = state[i] + wk[i]
            off += 64
        }
        val out = ByteArray(32)
        val bb = ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN)
        for (i in 0 until 8) bb.putInt(state[i].toInt())
        return out
    }

    @OptIn(ExperimentalUnsignedTypes::class)
    private fun cs64Digest(data: ByteArray, digest: ByteArray): Pair<UInt, UInt> {
        val keyA = readLeU32(digest, 0) or 1u
        val keyB = readLeU32(digest, 4) or 1u
        val factors = arrayOf(keyA * CS64_FACTOR, keyB * CS64_FACTOR)
        val terms = ArrayList<UInt>(32)
        val offsets = ArrayList<UInt>(32)
        CS64_COEFFICIENTS.forEachIndexed { idx, (c, o) ->
            terms.add(c * factors[idx % 2])
            offsets.add(o)
        }
        val prefLen = 1 + data.size
        val rem = (4 - (prefLen % 4)) % 4
        val padded = ByteArray(prefLen + rem)
        System.arraycopy(data, 0, padded, 1, data.size)
        val wordCount = padded.size / 4
        val words = ArrayList<UInt>(wordCount + 1)
        for (i in 0 until wordCount) words.add(readLeU32(padded, i * 4))
        if (words.size % 2 == 1) words.add(0u)

        words.forEachIndexed { idx, word ->
            var term = word * (if (idx % 2 == 0) keyA else keyB)
            var offset = rol16(word) * (if (idx % 2 == 0) 0xEF0569FBu else 0xC31713DBu)
            if (idx == 0) {
                term += CS64_ADJUSTMENT0 * factors[0]
                offset += CS64_ADJUSTMENT1
            }
            terms.add(term)
            offsets.add(offset)
        }

        var swapAcc = 0u; var swapLast = 0u; var st = 0u; var acc = 0u
        var i = 0
        while (i < terms.size) {
            val x = terms[i]; val y = terms[i + 1]
            val t = rol16(offsets[i] + x)
            val q = t * 0x76F50F34u
            swapAcc += rol16(q) * 0xC3EFEA97u + q
            val t2 = rol16(offsets[i + 1] + y)
            val q2 = t2 * 0x1881CE3Cu
            swapLast = rol16(q2) * 0x35BD1EC9u + q2
            swapAcc += swapLast

            st = st * keyA + x
            st = rol16(st) * 0xCF98B111u
            st = rol16(st) * 0x87085B9Fu
            st = rol16(st) * 0x12CEB96Du
            st = rol16(st) * 0x257E1D83u
            acc += st

            var t3 = st * keyB + y
            t3 = rol16(t3) * 0xA27416F5u
            t3 = rol16(t3) * 0xD38396FFu
            st = rol16(rol16(t3) * 0x7C932B89u) * 0xBFA49F69u
            acc += st
            i += 2
        }
        return (swapLast xor st) to (swapAcc xor acc)
    }

    fun generateSecMsGecV2(unixSeconds: Double = System.currentTimeMillis() / 1000.0): String {
        var ticks = unixSeconds + WIN_EPOCH
        ticks -= ticks % 300.0
        val ticks100ns = (ticks * 10_000_000.0).roundToLong()
        val data = "$ticks100ns$TRUSTED_CLIENT_TOKEN".toByteArray(Charsets.US_ASCII)
        val digest = sha256Digest(data)
        val (c0, c1) = cs64Digest(data, digest)
        val csBytes = ByteArray(8)
        ByteBuffer.wrap(csBytes).order(ByteOrder.LITTLE_ENDIAN).putInt(c0.toInt()).putInt(c1.toInt())
        val csHex = csBytes.joinToString("") { "%02X".format(it) }
        val shaHex = digest.joinToString("") { "%02X".format(it) }
        return "$csHex-$shaHex"
    }

    fun mapPersonaToEdgeVoice(persona: String): Triple<String, String, String> {
        return when (persona.trim().lowercase(Locale.ROOT)) {
            "masculina", "jorge" -> Triple("es-MX-JorgeNeural", "+3%", "+0Hz")
            "alvaro" -> Triple("es-ES-AlvaroNeural", "+3%", "+0Hz")
            "neutral", "paloma" -> Triple("es-US-PalomaNeural", "+2%", "+0Hz")
            "salome" -> Triple("es-CO-SalomeNeural", "+4%", "+1Hz")
            "camila" -> Triple("es-PE-CamilaNeural", "+4%", "+1Hz")
            else -> Triple("es-MX-DaliaNeural", "+4%", "+1Hz")
        }
    }

    private fun xmlEscape(s: String): String {
        val sb = StringBuilder(s.length + 16)
        for (c in s) {
            when (c) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> if (c == '\n' || c == '\r' || c == '\t' || c >= ' ') sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun sendWsMaskedText(out: OutputStream, text: String, rng: SecureRandom) {
        val data = text.toByteArray(Charsets.UTF_8)
        val n = data.size
        val mask = ByteArray(4).also { rng.nextBytes(it) }
        val frame = ByteArrayOutputStream(14 + n)
        frame.write(0x81)
        when {
            n < 126 -> frame.write(0x80 or n)
            n < 65536 -> {
                frame.write(0x80 or 126)
                frame.write((n shr 8) and 0xFF)
                frame.write(n and 0xFF)
            }
            else -> {
                frame.write(0x80 or 127)
                val bb = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(n.toLong())
                frame.write(bb.array())
            }
        }
        frame.write(mask)
        for (i in data.indices) {
            frame.write(data[i].toInt() xor mask[i % 4].toInt())
        }
        out.write(frame.toByteArray())
        out.flush()
    }

    /// Direct ~450-950ms Hyper-Natural Spanish Neural TTS via Edge Read-Aloud WebSocket!
    fun synthesizeEdgeNeuralMp3(context: Context, rawText: String, persona: String): File? {
        val clean = rawText
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("[*_#`~]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(900)
        if (clean.isBlank()) return null

        return runCatching {
            val rng = SecureRandom()
            val gec = generateSecMsGecV2()
            val cid = UUID.randomUUID().toString().replace("-", "")
            val reqId = UUID.randomUUID().toString().replace("-", "")
            val muidBytes = ByteArray(16).also { rng.nextBytes(it) }
            val muid = muidBytes.joinToString("") { "%02X".format(it) }
            val keyBytes = ByteArray(16).also { rng.nextBytes(it) }
            val wsKey = Base64.encodeToString(keyBytes, Base64.NO_WRAP)
            val (voice, rate, pitch) = mapPersonaToEdgeVoice(persona)

            val host = "speech.platform.bing.com"
            val rawSock = SSLSocketFactory.getDefault().createSocket() as SSLSocket
            rawSock.connect(InetSocketAddress(host, 443), 5500)
            rawSock.soTimeout = 9500
            rawSock.startHandshake()

            rawSock.use { sock ->
                val out = sock.outputStream
                val inp = sock.inputStream
                val path = "/consumer/speech/synthesize/readaloud/edge/v1?TrustedClientToken=$TRUSTED_CLIENT_TOKEN&ConnectionId=$cid&Sec-MS-GEC=$gec&Sec-MS-GEC-Version=$SEC_MS_GEC_VERSION"
                val req = "GET $path HTTP/1.1\r\n" +
                    "Host: $host\r\n" +
                    "Upgrade: websocket\r\n" +
                    "Connection: Upgrade\r\n" +
                    "Sec-WebSocket-Key: $wsKey\r\n" +
                    "Sec-WebSocket-Version: 13\r\n" +
                    "Pragma: no-cache\r\n" +
                    "Cache-Control: no-cache\r\n" +
                    "Origin: chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold\r\n" +
                    "User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0\r\n" +
                    "Accept-Language: en-US,en;q=0.9\r\n" +
                    "Cookie: muid=$muid;\r\n\r\n"
                out.write(req.toByteArray(Charsets.US_ASCII))
                out.flush()

                val acc = ByteArrayOutputStream(32768)
                val tmp = ByteArray(8192)
                var hdrEnd = -1
                while (hdrEnd < 0) {
                    val n = inp.read(tmp)
                    if (n <= 0) return null
                    acc.write(tmp, 0, n)
                    val cur = acc.toByteArray()
                    for (i in 0..cur.size - 4) {
                        if (cur[i] == '\r'.code.toByte() && cur[i + 1] == '\n'.code.toByte() && cur[i + 2] == '\r'.code.toByte() && cur[i + 3] == '\n'.code.toByte()) {
                            hdrEnd = i + 4
                            break
                        }
                    }
                    if (cur.size > 16384 && hdrEnd < 0) return null
                }
                val initialBytes = acc.toByteArray()
                val statusHdr = String(initialBytes, 0, hdrEnd, Charsets.US_ASCII)
                if (!statusHdr.startsWith("HTTP/1.1 101")) return null

                val ts = "Fri Jan 01 2027 12:00:00 GMT+0000 (Coordinated Universal Time)"
                val cfgMsg = "X-Timestamp:$ts\r\n" +
                    "Content-Type:application/json; charset=utf-8\r\n" +
                    "Path:speech.config\r\n\r\n" +
                    "{\"context\":{\"synthesis\":{\"audio\":{\"metadataoptions\":{\"sentenceBoundaryEnabled\":\"true\",\"wordBoundaryEnabled\":\"false\"},\"outputFormat\":\"audio-24khz-48kbitrate-mono-mp3\"}}}}\r\n"
                val ssml = "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='es-MX'><voice name='$voice'><prosody pitch='$pitch' rate='$rate' volume='+0%'>${xmlEscape(clean)}</prosody></voice></speak>"
                val ssmlMsg = "X-RequestId:$reqId\r\nContent-Type:application/ssml+xml\r\nX-Timestamp:${ts}Z\r\nPath:ssml\r\n\r\n$ssml"
                sendWsMaskedText(out, cfgMsg, rng)
                sendWsMaskedText(out, ssmlMsg, rng)

                val buf = ArrayList<Byte>(initialBytes.size - hdrEnd + 32768)
                for (i in hdrEnd until initialBytes.size) buf.add(initialBytes[i])

                fun ensureBytes(inpStream: InputStream, count: Int): Boolean {
                    while (buf.size < count) {
                        val n = inpStream.read(tmp)
                        if (n <= 0) return false
                        for (k in 0 until n) buf.add(tmp[k])
                    }
                    return true
                }

                val mp3Out = ByteArrayOutputStream(49152)
                while (true) {
                    if (!ensureBytes(inp, 2)) break
                    val op = buf[0].toInt() and 0x0F
                    var plen = buf[1].toInt() and 0x7F
                    var pos = 2
                    if (plen == 126) {
                        if (!ensureBytes(inp, 4)) break
                        plen = ((buf[2].toInt() and 0xFF) shl 8) or (buf[3].toInt() and 0xFF)
                        pos = 4
                    } else if (plen == 127) {
                        if (!ensureBytes(inp, 10)) break
                        var l = 0L
                        for (k in 2 until 10) l = (l shl 8) or (buf[k].toLong() and 0xFFL)
                        if (l > 4_000_000L) break
                        plen = l.toInt()
                        pos = 10
                    }
                    if (!ensureBytes(inp, pos + plen)) break
                    val payload = ByteArray(plen)
                    for (k in 0 until plen) payload[k] = buf[pos + k]
                    buf.subList(0, pos + plen).clear()

                    if (op == 2 && payload.size >= 2) {
                        val hlen = ((payload[0].toInt() and 0xFF) shl 8) or (payload[1].toInt() and 0xFF)
                        if (2 + hlen <= payload.size) {
                            val hdrs = String(payload, 2, hlen, Charsets.US_ASCII)
                            if (hdrs.contains("Path:audio") && hdrs.contains("audio/mpeg")) {
                                mp3Out.write(payload, 2 + hlen, payload.size - (2 + hlen))
                            }
                        }
                    } else if (op == 1) {
                        val txt = String(payload, Charsets.UTF_8)
                        if (txt.contains("Path:turn.end")) break
                    } else if (op == 8) {
                        break
                    }
                }
                val mp3Bytes = mp3Out.toByteArray()
                if (mp3Bytes.size <= 256) return null
                val outFile = File(context.cacheDir, "sari_edge_${System.currentTimeMillis()}.mp3")
                FileOutputStream(outFile).use { it.write(mp3Bytes) }
                outFile
            }
        }.getOrNull()
    }

    private fun isWhisperHallucination(s: String): Boolean {
        val low = s.trim().lowercase(Locale.ROOT)
        if (low.length < 2) return true
        val bad = listOf(
            "subtítulos realizados por",
            "subtitulos realizados por",
            "amara.org",
            "gracias por ver",
            "suscríbete al canal",
            "thank you for watching",
            "thanks for watching",
            "subtitles by",
            "¡gracias!"
        )
        if (bad.any { low.contains(it) } && low.length < 48) return true
        return low.none { it.isLetter() }
    }

    private fun transcribeOvhWhisper(wavBytes: ByteArray, model: String): String? {
        return runCatching {
            val boundary = "----ParrotSariWav${System.currentTimeMillis()}"
            val conn = (URL("https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/audio/transcriptions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 7500
                doOutput = true
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                setRequestProperty("User-Agent", "ParrotBrowser/2.21")
            }
            conn.outputStream.use { out ->
                out.write("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"speech.wav\"\r\nContent-Type: audio/wav\r\n\r\n".toByteArray())
                out.write(wavBytes)
                out.write("\r\n--$boundary\r\nContent-Disposition: form-data; name=\"model\"\r\n\r\n$model\r\n--$boundary\r\nContent-Disposition: form-data; name=\"language\"\r\n\r\nes\r\n--$boundary--\r\n".toByteArray())
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }
            val resp = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            conn.disconnect()
            val txt = JSONObject(resp).optString("text", "").trim()
            if (txt.isBlank() || isWhisperHallucination(txt)) null else txt
        }.getOrNull()
    }

    private fun transcribeHfGradioWhisper(wavBytes: ByteArray, baseUrl: String, apiName: String, twoArgs: Boolean): String? {
        return runCatching {
            val boundary = "----ParrotGradio${System.currentTimeMillis()}"
            val upConn = (URL("$baseUrl/gradio_api/upload").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 8500
                doOutput = true
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                setRequestProperty("User-Agent", "ParrotBrowser/2.21")
            }
            upConn.outputStream.use { out ->
                out.write("--$boundary\r\nContent-Disposition: form-data; name=\"files\"; filename=\"speech.wav\"\r\nContent-Type: audio/wav\r\n\r\n".toByteArray())
                out.write(wavBytes)
                out.write("\r\n--$boundary--\r\n".toByteArray())
            }
            if (upConn.responseCode !in 200..299) {
                upConn.disconnect()
                return null
            }
            val upTxt = upConn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            upConn.disconnect()
            val remotePath = JSONArray(upTxt).optString(0, "")
            if (remotePath.isBlank()) return null

            val dataArr = JSONArray().apply {
                put(JSONObject().apply {
                    put("path", remotePath)
                    put("meta", JSONObject().put("_type", "gradio.FileData"))
                })
                if (twoArgs) put("transcribe")
            }
            val callBody = JSONObject().put("data", dataArr).toString()
            val callConn = (URL("$baseUrl/gradio_api/call/$apiName").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 7500
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            callConn.outputStream.use { it.write(callBody.toByteArray(Charsets.UTF_8)) }
            if (callConn.responseCode !in 200..299) {
                callConn.disconnect()
                return null
            }
            val eventId = JSONObject(callConn.inputStream.bufferedReader().readText()).optString("event_id", "")
            callConn.disconnect()
            if (eventId.isBlank()) return null

            val sseConn = (URL("$baseUrl/gradio_api/call/$apiName/$eventId").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 14000
            }
            if (sseConn.responseCode !in 200..299) {
                sseConn.disconnect()
                return null
            }
            val sseTxt = sseConn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            sseConn.disconnect()
            for (line in sseTxt.lineSequence()) {
                val tr = line.trim()
                if (tr.startsWith("data:")) {
                    val jsonPart = tr.removePrefix("data:").trim()
                    val arr = runCatching { JSONArray(jsonPart) }.getOrNull()
                    val txt = arr?.optString(0, "")?.trim().orEmpty()
                    if (txt.isNotBlank() && !isWhisperHallucination(txt)) return txt
                }
            }
            null
        }.getOrNull()
    }

    /// Sari's Own Multi-Whisper Neural Speech Recognition Engine (Zero Google SpeechRecognizer!)
    fun transcribeWavBytes(wavBytes: ByteArray): String? {
        if (wavBytes.size < 1200) return null
        transcribeOvhWhisper(wavBytes, "whisper-large-v3-turbo")?.let { return it }
        transcribeHfGradioWhisper(wavBytes, "https://hf-audio-whisper-large-v3.hf.space", "transcribe", true)?.let { return it }
        transcribeOvhWhisper(wavBytes, "whisper-large-v3")?.let { return it }
        return transcribeHfGradioWhisper(wavBytes, "https://ijyad-tarteel-whisper-large-v3.hf.space", "predict", false)
    }

    private fun encodePcm16ToWav(pcmSamples: ShortArray, count: Int, sampleRate: Int = 16000): ByteArray {
        val dataBytes = count * 2
        val buf = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(36 + dataBytes)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16)
        buf.putShort(1)
        buf.putShort(1)
        buf.putInt(sampleRate)
        buf.putInt(sampleRate * 2)
        buf.putShort(2)
        buf.putShort(16)
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(dataBytes)
        for (i in 0 until count) {
            buf.putShort(pcmSamples[i])
        }
        return buf.array()
    }

    /// Hardware-AEC Always-On Continuous VAD Microphone Session (Zero Google SpeechRecognizer!)
    class ContinuousVadSession(
        private val continuousCallMode: Boolean,
        private val isSariSpeaking: () -> Boolean,
        private val onBargeIn: () -> Unit,
        private val onRms: (Float) -> Unit,
        private val onSpeechStarted: () -> Unit,
        private val onUtteranceWav: (ByteArray) -> Unit
    ) {
        private val running = AtomicBoolean(false)
        private val finishRequested = AtomicBoolean(false)
        private var workerThread: Thread? = null

        @SuppressLint("MissingPermission")
        fun start() {
            if (!running.compareAndSet(false, true)) return
            workerThread = Thread({
                val sampleRate = 16000
                val frameSamples = 320 // 20ms per frame
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(frameSamples * 10)

                var rec: AudioRecord? = runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf * 2
                    )
                }.getOrNull()
                if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
                    runCatching { rec?.release() }
                    rec = runCatching {
                        AudioRecord(
                            MediaRecorder.AudioSource.MIC,
                            sampleRate,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            minBuf * 2
                        )
                    }.getOrNull()
                }
                if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
                    running.set(false)
                    return@Thread
                }

                var aec: AcousticEchoCanceler? = null
                var ns: NoiseSuppressor? = null
                var agc: AutomaticGainControl? = null
                runCatching {
                    val sid = rec.audioSessionId
                    if (AcousticEchoCanceler.isAvailable()) aec = AcousticEchoCanceler.create(sid)?.apply { enabled = true }
                    if (NoiseSuppressor.isAvailable()) ns = NoiseSuppressor.create(sid)?.apply { enabled = true }
                    if (AutomaticGainControl.isAvailable()) agc = AutomaticGainControl.create(sid)?.apply { enabled = true }
                }

                val preRollFrames = ArrayDeque<ShortArray>(18) // ~360ms pre-roll
                val maxSpeechSamples = sampleRate * 18 // 18s max utterance chunk
                var speechBuf = ShortArray(sampleRate * 6)
                var speechLen = 0
                var speaking = !continuousCallMode // In manual dictation, record immediately!
                var silenceMs = 0
                var speechMs = 0
                var bargeMs = 0
                var noiseFloor = 0.010f
                var lastRmsEmit = 0L

                fun appendSpeech(frame: ShortArray, len: Int) {
                    if (speechLen + len > speechBuf.size) {
                        val nextSize = (speechBuf.size * 2).coerceAtLeast(speechLen + len)
                        speechBuf = speechBuf.copyOf(nextSize)
                    }
                    System.arraycopy(frame, 0, speechBuf, speechLen, len)
                    speechLen += len
                }

                try {
                    rec.startRecording()
                    val frame = ShortArray(frameSamples)
                    while (running.get()) {
                        val n = rec.read(frame, 0, frameSamples)
                        if (n <= 0) {
                            if (finishRequested.get()) break
                            continue
                        }
                        var sumSq = 0.0
                        for (i in 0 until n) {
                            val s = frame[i] / 32768.0
                            sumSq += s * s
                        }
                        val rms = sqrt(sumSq / n).toFloat()
                        val now = System.currentTimeMillis()
                        if (now - lastRmsEmit >= 35L) {
                            lastRmsEmit = now
                            onRms((rms * 4.5f).coerceIn(0f, 1f))
                        }

                        if (!continuousCallMode) {
                            appendSpeech(frame, n)
                            speechMs += 20
                            if (rms < 0.014f && speechMs > 900) {
                                silenceMs += 20
                            } else if (rms >= 0.014f) {
                                silenceMs = 0
                            }
                            if (finishRequested.get() || speechLen >= maxSpeechSamples || (speechMs >= 1400 && silenceMs >= 1450)) {
                                break
                            }
                            continue
                        }

                        // Continuous Live Call Mode with Barge-In & 580ms VAD Turn-Taking!
                        if (isSariSpeaking()) {
                            if (rms > (noiseFloor * 3.8f).coerceAtLeast(0.042f)) {
                                bargeMs += 20
                                if (bargeMs >= 260) {
                                    bargeMs = 0
                                    onBargeIn()
                                    speaking = true
                                    speechLen = 0
                                    preRollFrames.forEach { appendSpeech(it, it.size) }
                                    appendSpeech(frame, n)
                                    speechMs = 20
                                    silenceMs = 0
                                    onSpeechStarted()
                                }
                            } else {
                                bargeMs = 0
                            }
                            continue
                        }

                        if (!speaking) {
                            noiseFloor = noiseFloor * 0.96f + min(rms, 0.028f) * 0.04f
                        }
                        val threshold = (noiseFloor * 2.4f).coerceAtLeast(0.016f)

                        if (rms >= threshold) {
                            if (!speaking) {
                                speaking = true
                                speechLen = 0
                                preRollFrames.forEach { appendSpeech(it, it.size) }
                                speechMs = 0
                                onSpeechStarted()
                            }
                            appendSpeech(frame, n)
                            speechMs += 20
                            silenceMs = 0
                            if (speechLen >= maxSpeechSamples) {
                                val wav = encodePcm16ToWav(speechBuf, speechLen, sampleRate)
                                speaking = false
                                speechLen = 0
                                speechMs = 0
                                silenceMs = 0
                                onUtteranceWav(wav)
                            }
                        } else {
                            val copy = frame.copyOf(n)
                            preRollFrames.addLast(copy)
                            if (preRollFrames.size > 17) preRollFrames.removeFirst()

                            if (speaking) {
                                appendSpeech(frame, n)
                                silenceMs += 20
                                if (silenceMs >= 580) {
                                    val dur = speechMs
                                    val count = speechLen
                                    speaking = false
                                    speechLen = 0
                                    speechMs = 0
                                    silenceMs = 0
                                    if (dur >= 260 && count >= 3200) {
                                        val wav = encodePcm16ToWav(speechBuf, count, sampleRate)
                                        onUtteranceWav(wav)
                                    }
                                }
                            }
                        }
                    }

                    if (!continuousCallMode && speechLen >= 2400 && running.get()) {
                        val wav = encodePcm16ToWav(speechBuf, speechLen, sampleRate)
                        onUtteranceWav(wav)
                    }
                } finally {
                    runCatching { rec.stop() }
                    runCatching { rec.release() }
                    runCatching { aec?.release() }
                    runCatching { ns?.release() }
                    runCatching { agc?.release() }
                    running.set(false)
                    onRms(0f)
                }
            }, "SariContinuousVad").apply {
                isDaemon = true
                start()
            }
        }

        fun finishDictation() {
            finishRequested.set(true)
        }

        fun cancel() {
            running.set(false)
            finishRequested.set(true)
        }
    }
}
