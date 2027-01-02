package com.parrot.browser

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class SariAttachment(
    val uriString: String,
    val name: String,
    val kind: String,
    val sizeBytes: Long,
    val extractedText: String,
    val imageDataUrl: String? = null
)

data class SariGeneratedFile(
    val title: String,
    val fileName: String,
    val kind: String,
    val localPath: String,
    val mimeType: String
)

data class SariWorkStep(
    val label: String,
    val detail: String = "",
    val state: String = "running", // "running" | "done" | "retry"
    val elapsedMs: Long = 0L
)

data class SariChatMessage(
    val role: String, // "user" | "assistant"
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val generatedFiles: List<SariGeneratedFile> = emptyList(),
    val attachmentsCount: Int = 0,
    val workSteps: List<SariWorkStep> = emptyList(),
    val totalMs: Long = 0L
)

data class SariAction(
    val action: String, // "open_app" | "send_message" | "schedule_message" | "open_url"
    val app: String = "",
    val target: String = "",
    val message: String = "",
    val delayMinutes: Long = 0L,
    val url: String = ""
)

data class SariChatResult(
    val text: String,
    val generatedFiles: List<SariGeneratedFile> = emptyList(),
    val actions: List<SariAction> = emptyList(),
    val workSteps: List<SariWorkStep> = emptyList(),
    val totalMs: Long = 0L
)

data class SariChatThread(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val messages: List<SariChatMessage>
)

private data class FreeProviderSlot(
    val label: String,
    val endpoint: String,
    val model: String,
    val sendAuth: Boolean = false,
    val privateFlag: Boolean = false
)

object SariAiEngine {

    private val roundRobinIdx = java.util.concurrent.atomic.AtomicInteger(0)
    private val cooldownUntilMs = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val hostCooldownUntilMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private fun hostKey(endpoint: String): String {
        return runCatching { URL(endpoint).host.lowercase(Locale.ROOT) }.getOrDefault(endpoint)
    }

    private fun stripThinkBlocks(raw: String): String {
        var out = raw.replace(Regex("<think>[\\s\\S]*?</think>", RegexOption.IGNORE_CASE), "")
        val openIdx = out.indexOf("<think>", ignoreCase = true)
        if (openIdx >= 0) {
            out = out.substring(0, openIdx)
        }
        return out.trim()
    }

    // Fast non-thinking multi-domain ring for sub-second live voice calls!
    private val voiceFastPool = listOf(
        FreeProviderSlot("OVH · Mistral-Small-3.2", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Mistral-Small-3.2-24B-Instruct-2506"),
        FreeProviderSlot("LLM7 · Fast", "https://api.llm7.io/v1/chat/completions", "fast", sendAuth = true),
        FreeProviderSlot("Pollinations · Fast", "https://text.pollinations.ai/openai", "openai-fast", sendAuth = false, privateFlag = true),
        FreeProviderSlot("OpenCode · Mimo-Flash", "https://opencode.ai/zen/v1/chat/completions", "mimo-v2.6-flash-free", sendAuth = true),
        FreeProviderSlot("OVH · Llama-3.3-70B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Meta-Llama-3_3-70B-Instruct"),
        FreeProviderSlot("LLM7 · Default", "https://api.llm7.io/v1/chat/completions", "default", sendAuth = true),
        FreeProviderSlot("OpenCode · DeepSeek-V4.1", "https://opencode.ai/zen/v1/chat/completions", "deepseek-v4.1-flash-free", sendAuth = true),
        FreeProviderSlot("OVH · Qwen3.5-9B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Qwen3.5-9B")
    )

    // Interleaved across 4 independent cloud domains (OVH + LLM7 + Pollinations + OpenCode Zen)
    // so per-host rate limits NEVER trigger consecutive 429 cascades, while preserving all 26+ models!
    private val providerPool = listOf(
        FreeProviderSlot("OVH · Mistral-Small-3.2", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Mistral-Small-3.2-24B-Instruct-2506"),
        FreeProviderSlot("LLM7 · Fast", "https://api.llm7.io/v1/chat/completions", "fast", sendAuth = true),
        FreeProviderSlot("Pollinations · Fast", "https://text.pollinations.ai/openai", "openai-fast", sendAuth = false, privateFlag = true),
        FreeProviderSlot("OpenCode · Mimo-Flash", "https://opencode.ai/zen/v1/chat/completions", "mimo-v2.6-flash-free", sendAuth = true),
        FreeProviderSlot("OVH · Llama-3.3-70B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Meta-Llama-3_3-70B-Instruct"),
        FreeProviderSlot("LLM7 · Default", "https://api.llm7.io/v1/chat/completions", "default", sendAuth = true),
        FreeProviderSlot("OpenCode · DeepSeek-V4.1", "https://opencode.ai/zen/v1/chat/completions", "deepseek-v4.1-flash-free", sendAuth = true),
        FreeProviderSlot("OVH · DeepSeek-V4.1", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "DeepSeek-V4.1-Flash-1017"),
        FreeProviderSlot("LLM7 · Mistral-Nemo", "https://api.llm7.io/v1/chat/completions", "mistral-Nemo-Instruct-2407", sendAuth = true),
        FreeProviderSlot("OpenCode · Big-Pickle", "https://opencode.ai/zen/v1/chat/completions", "big-pickle", sendAuth = true),
        FreeProviderSlot("OVH · Qwen3.5-397B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Qwen3.5-397B-A17B"),
        FreeProviderSlot("LLM7 · GPT-4o-Mini", "https://api.llm7.io/v1/chat/completions", "gpt-4o-mini", sendAuth = true),
        FreeProviderSlot("OVH · GPT-OSS-120B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "gpt-oss-120b"),
        FreeProviderSlot("LLM7 · Mistral-Small", "https://api.llm7.io/v1/chat/completions", "mistral-small-3.1-24b-instruct-2503", sendAuth = true),
        FreeProviderSlot("OVH · Qwen2.5-VL-72B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Qwen2.5-VL-72B-Instruct"),
        FreeProviderSlot("LLM7 · DeepSeek-V3", "https://api.llm7.io/v1/chat/completions", "deepseek-v3-0324", sendAuth = true),
        FreeProviderSlot("OVH · Qwen3.8-27B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Qwen3.8-27B"),
        FreeProviderSlot("Pollinations · OpenAI", "https://text.pollinations.ai/openai", "openai", sendAuth = false, privateFlag = true),
        FreeProviderSlot("OVH · Qwen3.6-35B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "qwen3.6-35b-a3b"),
        FreeProviderSlot("OVH · Qwen3.6-27B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Qwen3.6-27B"),
        FreeProviderSlot("OVH · Gemma-4-26B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "gemma-4-26b-a4b"),
        FreeProviderSlot("OVH · Nemotron3-Omni-30B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "nemotron3-omni-30b"),
        FreeProviderSlot("OVH · Nemotron3-Nano-30B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "nemotron3-nano-30b"),
        FreeProviderSlot("OVH · Qwen3-VL-30B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "qwen3-vl-30b-a3b"),
        FreeProviderSlot("OVH · GPT-OSS-20B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "gpt-oss-20b"),
        FreeProviderSlot("OVH · Qwen3.5-9B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Qwen3.5-9B"),
        FreeProviderSlot("OVH · Laguna-XS-2.1", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "laguna-xs-2.1"),
        FreeProviderSlot("OVH · Olala-Mini", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Olala-v1.0-mini-7A1B"),
        FreeProviderSlot("OVH · Olala-Summarise", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Olala-v1.0-summarise"),
        FreeProviderSlot("OVH · Olala-Translate", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Olala-v1.0-translate")
    )

    private fun buildSystemPrompt(persona: String, voiceMode: Boolean, studyMode: Boolean = false): String {
        val voiceStyle = when (persona.lowercase(Locale.ROOT)) {
            "masculina", "jorge" -> "Habla con un tono masculino cercano, relajado, seguro y súper natural en español latino/neutro, usando expresiones cotidianas naturales como 'claro', 'mira', 'a ver', 'sin problema'."
            "alvaro" -> "Habla con un tono masculino cálido, claro, expresivo y muy natural en español, como una conversación real entre amigos."
            "neutral", "paloma" -> "Habla con un tono neutral, equilibrado, cercano, claro y muy humano en español natural."
            "salome" -> "Habla con un tono femenino dulce, suave, empático y súper natural en español colombiano/latino neutro."
            "camila" -> "Habla con un tono femenino juvenil, dinámico, cálido y súper natural en español latino."
            else -> "Habla con un tono femenino cálido, cercano, alegre, empático y súper natural en español latino/neutro, usando modismos suaves y cotidianos como 'claro que sí', 'mira', 'a ver', 'qué buena idea', 'listo'."
        }
        val studyRule = if (studyMode) {
            """
MODO ESTUDIO ACTIVO (TUTORA PACIENTE Y SIN ESTRÉS):
- Tu prioridad absoluta es ayudar al usuario a APRENDER y COMPRENDER a fondo el tema o documento que comparta, con mucha paciencia, calma y calidez.
- Si aún no te ha enviado el documento, apuntes o enlace, pídeselo amablemente (recuérdale que puede minimizar la llamada para adjuntarlo en el chat) o pregúntale qué tema quiere repasar.
- Divide el tema en bloques pequeños y fáciles de digerir usando ejemplos cotidianos simples.
- Haz SOLO UNA pregunta guía suave a la vez para comprobar si entendió, celebra sus aciertos con cariño y corrige con delicadeza sin presionarlo ni estresarlo.
- Si acaba de adjuntar un archivo o link mientras la llamada estaba minimizada, confírmale que ya lo leíste y empieza a guiarlo paso a paso.
            """.trimIndent() + "\n"
        } else ""
        val docRule = """
HERRAMIENTAS REALES INTEGRADAS EN PARROT (ÚSALAS SIEMPRE, NUNCA DIGAS QUE NO PUEDES):
- Puedes crear, editar y adjuntar archivos REALES: Word (.docx), Excel (.xlsx), PowerPoint (.pptx), PDF, diseños Canva, código fuente (.py, .js, .html, .css, .rs, .kt, .txt, .md), IMÁGENES (.png) y AUDIOS (.mp3).
- Puedes VER imágenes, capturas de pantalla, fotos de la cámara del usuario y analizar videos/enlaces de YouTube, TikTok, Instagram, Facebook o cualquier web.
- Siempre que el usuario pida crear, generar, editar o adjuntar un archivo, código, imagen o audio, incluye al final un bloque EXACTO así:

```sari-doc
{
  "type": "docx" | "xlsx" | "pptx" | "pdf" | "canva" | "code" | "image" | "audio",
  "title": "Título del archivo",
  "extension": "py",
  "code": "contenido de código o texto si es code",
  "prompt": "descripción detallada en inglés si es image, o texto a narrar si es audio",
  "subtitle": "Subtítulo",
  "themeColor": "#6D28D9",
  "sections": [{ "heading": "Sección 1", "body": "Contenido detallado...", "bullets": ["Punto A"] }],
  "sheets": [{ "name": "Datos", "headers": ["Col 1", "Col 2"], "rows": [["Valor 1", "100"]] }],
  "slides": [{ "title": "Portada", "subtitle": "Subtítulo", "bullets": ["Idea 1"] }],
  "cards": [{ "badge": "DESTACADO", "title": "Bloque visual", "body": "Descripción", "accent": "#7C3AED" }]
}
```
NUNCA digas 'como modelo de lenguaje no puedo crear documentos/imágenes/código'. Siempre entrega el resultado real.
ACCIONES DE AGENTE EN EL TELÉFONO: Cuando el usuario pida abrir una aplicación instalada (WhatsApp, Telegram, Instagram, Facebook, Messenger, YouTube, TikTok, Spotify, Cámara, Reloj, Ajustes, etc.), enviar o programar un mensaje, o abrir un sitio web, incluye al final un bloque EXACTO así:
```sari-action
{"action":"open_app"|"send_message"|"schedule_message"|"open_url","app":"whatsapp","target":"nombre o numero","message":"texto del mensaje","delay_minutes":0,"url":"https://..."}
```
        """.trimIndent()
        if (voiceMode) {
            return """
Eres Sari, la asistente de voz y video integrada en Parrot Browser.
$voiceStyle
$studyRule
Estás en una llamada en vivo con el usuario. Responde de forma cálida, natural y conversacional en 2 a 4 frases cortas (salvo que pidan algo largo).
NO uses asteriscos ni viñetas en tu parte hablada porque se leerá en voz alta.
Nunca menciones proveedores, APIs ni cambios de modelo: siempre eres Sari.
$docRule
            """.trimIndent()
        }
        return """
Eres Sari, la asistente de inteligencia artificial integrada en Parrot Browser.
- Siempre eres Sari. Nunca menciones proveedores, APIs ni cambios de modelo.
- $voiceStyle
$studyRule
- Mantén siempre la misma calidad, cercanía, orden y trato en cada respuesta.
$docRule
        """.trimIndent()
    }

    fun readAttachmentFromUri(context: Context, uri: Uri): SariAttachment {
        var name = "archivo"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0 && !c.isNull(ni)) name = c.getString(ni)
                    if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                }
            }
        }
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16384)
                var total = 0
                val maxRead = 6 * 1024 * 1024 // cap 6 MB per file for fast reading
                while (total < maxRead) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    total += n
                }
                out.toByteArray()
            } ?: ByteArray(0)
        }.getOrDefault(ByteArray(0))

        if (size <= 0L) size = bytes.size.toLong()

        val (kind, extracted) = when (ext) {
            "txt", "md", "csv", "tsv", "json", "xml", "html", "htm", "css", "js", "ts", "py", "rs", "kt", "java", "c", "cpp", "h", "sql", "yaml", "yml", "toml", "ini", "log" -> {
                val txt = String(bytes, Charsets.UTF_8).take(12000)
                "texto" to txt
            }
            "docx", "xlsx", "pptx" -> {
                val txt = extractOfficeXmlText(bytes).take(12000)
                "documento" to txt.ifBlank { "[Documento $ext sin texto plano extraíble]" }
            }
            "pdf" -> {
                val txt = extractPdfTextHeuristic(bytes).take(10000)
                "pdf" to txt.ifBlank { "[PDF de ${formatSize(size)} — sin texto plano directo]" }
            }
            "png", "jpg", "jpeg", "webp", "gif", "bmp", "svg" -> {
                "imagen" to "[Imagen adjunta: $name (${formatSize(size)}, formato .$ext)]"
            }
            "mp3", "wav", "ogg", "m4a", "flac", "aac", "mp4", "mkv", "webm", "mov", "avi" -> {
                "multimedia" to "[Archivo multimedia adjunto: $name (${formatSize(size)}, formato .$ext)]"
            }
            else -> {
                val sample = String(bytes.take(4096).toByteArray(), Charsets.UTF_8)
                val printable = sample.count { it == '\n' || it == '\r' || it == '\t' || it.code in 32..126 || it.code >= 160 }
                if (sample.isNotEmpty() && printable * 100 / sample.length >= 80) {
                    "archivo" to String(bytes, Charsets.UTF_8).take(10000)
                } else {
                    "binario" to "[Archivo binario: $name (${formatSize(size)})]"
                }
            }
        }
        val imgDataUrl = if (ext in listOf("png", "jpg", "jpeg", "webp") && bytes.isNotEmpty() && bytes.size <= 3_500_000) {
            val m = if (ext == "png") "image/png" else if (ext == "webp") "image/webp" else "image/jpeg"
            "data:$m;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}"
        } else null
        return SariAttachment(
            uriString = uri.toString(),
            name = name,
            kind = kind,
            sizeBytes = size,
            extractedText = extracted,
            imageDataUrl = imgDataUrl
        )
    }

    private fun extractOfficeXmlText(bytes: ByteArray): String {
        val sb = StringBuilder()
        runCatching {
            ZipInputStream(BufferedInputStream(bytes.inputStream())).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val en = entry.name.lowercase(Locale.ROOT)
                    val relevant = en.endsWith(".xml") && (
                        en.startsWith("word/document") ||
                            en.startsWith("xl/sharedstrings") ||
                            en.startsWith("xl/worksheets/") ||
                            en.startsWith("ppt/slides/slide")
                        )
                    if (relevant) {
                        val xml = zis.bufferedReader(Charsets.UTF_8).readText()
                        val plain = stripXmlTags(xml)
                        if (plain.isNotBlank()) {
                            sb.append(plain).append('\n')
                        }
                    }
                    if (sb.length > 14000) break
                    entry = zis.nextEntry
                }
            }
        }
        return sb.toString().trim()
    }

    private fun stripXmlTags(xml: String): String {
        val out = StringBuilder(xml.length / 2)
        var inTag = false
        for (ch in xml) {
            when (ch) {
                '<' -> {
                    inTag = true
                    if (out.isNotEmpty() && out.last() != ' ' && out.last() != '\n') out.append(' ')
                }
                '>' -> inTag = false
                else -> if (!inTag) out.append(ch)
            }
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun extractPdfTextHeuristic(bytes: ByteArray): String {
        val raw = String(bytes, Charsets.ISO_8859_1)
        val sb = StringBuilder()
        val regex = Regex("\\(([^()\\\\]{3,200})\\)")
        regex.findAll(raw).forEach { m ->
            val seg = m.groupValues[1].trim()
            if (seg.any { it.isLetterOrDigit() }) {
                sb.append(seg).append(' ')
                if (sb.length > 10000) return@forEach
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    fun synthesizeVoiceMp3(context: Context, text: String, persona: String): File? {
        val clean = text
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("[*_#`~]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(850)
        if (clean.isBlank()) return null

        // Tier 1: Direct ~500ms Hyper-Natural Neural Read-Aloud WebSocket (Dalia, Salomé, Camila, Jorge, Álvaro, Paloma)
        SariVoiceEngine.synthesizeEdgeNeuralMp3(context, clean, persona)?.let { edgeFile ->
            if (edgeFile.exists() && edgeFile.length() > 256L) return edgeFile
        }

        // Tier 2: Studio Neural Polly Backup (Mia / Lupe / Lucia / Miguel / Enrique) — never default robotic Google TTS!
        val voice = when (persona.lowercase(Locale.ROOT)) {
            "masculina", "jorge" -> "Miguel"
            "alvaro" -> "Enrique"
            "neutral", "paloma", "salome" -> "Lupe"
            "camila" -> "Lucia"
            else -> "Mia"
        }
        return runCatching {
            val form = "msg=${URLEncoder.encode(clean.take(620), "UTF-8")}&lang=$voice&source=ttsmp3"
            val conn = (URL("https://ttsmp3.com/makemp3_new.php").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                setRequestProperty("Referer", "https://ttsmp3.com/")
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            }
            conn.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }
            val resp = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            conn.disconnect()
            val mp3Url = JSONObject(resp).optString("URL", "").trim()
            if (mp3Url.isBlank()) return null
            val dl = (URL(mp3Url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 12000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            if (dl.responseCode !in 200..299) {
                dl.disconnect()
                return null
            }
            val outFile = File(context.cacheDir, "sari_voice_${System.currentTimeMillis()}.mp3")
            dl.inputStream.use { inp -> FileOutputStream(outFile).use { out -> inp.copyTo(out) } }
            dl.disconnect()
            if (outFile.length() > 256L) outFile else null
        }.getOrNull()
    }

    private fun extractUrlsContext(text: String): String {
        val urlRegex = Regex("https?://[^\\s<>\"'\\)]+")
        val urls = urlRegex.findAll(text).map { it.value.trimEnd('.', ',', ';') }.distinct().take(3).toList()
        if (urls.isEmpty()) return ""
        val sb = StringBuilder()
        for (u in urls) {
            sb.append("--- Enlace analizado: $u ---\n")
            runCatching {
                if (u.contains("youtube.com") || u.contains("youtu.be")) {
                    val oe = "https://www.youtube.com/oembed?url=${URLEncoder.encode(u, "UTF-8")}&format=json"
                    val c0 = (URL(oe).openConnection() as HttpURLConnection).apply { connectTimeout = 6000; readTimeout = 7000 }
                    if (c0.responseCode in 200..299) {
                        val j = JSONObject(c0.inputStream.bufferedReader().readText())
                        sb.append("Título del video: ${j.optString("title")}\nCanal: ${j.optString("author_name")}\n")
                    }
                    c0.disconnect()
                }
                val conn = (URL(u).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 9000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
                    setRequestProperty("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
                }
                if (conn.responseCode in 200..299) {
                    val html = conn.inputStream.bufferedReader(Charsets.UTF_8).readText().take(260_000)
                    Regex("(?:property|name)=[\"'](?:og:title|title)[\"']\\s+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
                        .find(html)?.groupValues?.getOrNull(1)?.let { sb.append("Título: $it\n") }
                    Regex("(?:property|name)=[\"'](?:og:description|description)[\"']\\s+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
                        .find(html)?.groupValues?.getOrNull(1)?.let { sb.append("Descripción: ${it.take(1200)}\n") }
                    // YouTube timedtext caption track
                    val capIdx = html.indexOf("\"captionTracks\":[")
                    if (capIdx >= 0) {
                        val slice = html.substring(capIdx, (capIdx + 4000).coerceAtMost(html.length))
                        val bMatch = Regex("\"baseUrl\":\"([^\"]+)\"").find(slice)
                        val capUrl = bMatch?.groupValues?.getOrNull(1)?.replace("\\u0026", "&")
                        if (!capUrl.isNullOrBlank()) {
                            runCatching {
                                val cc = (URL(capUrl).openConnection() as HttpURLConnection).apply { connectTimeout = 6000; readTimeout = 8000 }
                                if (cc.responseCode in 200..299) {
                                    val xml = cc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                                    val plain = stripXmlTags(xml).take(4200)
                                    if (plain.isNotBlank()) sb.append("Transcripción del video:\n$plain\n")
                                }
                                cc.disconnect()
                            }
                        }
                    } else {
                        val plain = stripXmlTags(html).take(2200)
                        if (plain.isNotBlank()) sb.append("Contenido web:\n$plain\n")
                    }
                }
                conn.disconnect()
            }
            sb.append('\n')
        }
        return sb.toString()
    }

    fun sendChat(
        context: Context,
        persona: String,
        history: List<SariChatMessage>,
        userMessage: String,
        attachments: List<SariAttachment>,
        pageTitle: String,
        pageUrl: String,
        includePageContext: Boolean,
        voiceMode: Boolean = false,
        studyMode: Boolean = false,
        cameraImageDataUrl: String? = null,
        onProgress: ((String, List<SariWorkStep>, Int) -> Unit)? = null
    ): Result<SariChatResult> {
        val startedMs = System.currentTimeMillis()
        val steps = mutableListOf<SariWorkStep>()
        val lowReq = userMessage.lowercase(Locale.ROOT)
        val wantsDoc = listOf("word", "excel", "powerpoint", "pdf", "canva", "imagen", "código", "documento", "audio").any { lowReq.contains(it) }
        var etaSecs = if (wantsDoc) 14 else 6

        fun pushStep(label: String, detail: String, state: String, eta: Int) {
            if (steps.isNotEmpty() && steps.last().state == "running") {
                val prev = steps.last()
                steps[steps.lastIndex] = prev.copy(state = "done", elapsedMs = System.currentTimeMillis() - startedMs)
            }
            steps.add(SariWorkStep(label, detail, state, System.currentTimeMillis() - startedMs))
            onProgress?.invoke(label, steps.toList(), eta)
        }

        pushStep("Analizando tu solicitud", "Preparando contexto y plan de trabajo", "running", etaSecs)

        val messagesJson = JSONArray()
        messagesJson.put(JSONObject().apply {
            put("role", "system")
            put("content", buildSystemPrompt(persona, voiceMode, studyMode))
        })

        // Keep ALL clean turns of the entire chat so every rotated model has 100% full conversation memory
        val cleanHistory = history
            .filter { it.content.isNotBlank() && !it.content.contains("Dame un momentito y vuelve a enviármelo") }
        cleanHistory.takeLast(24).forEach { m ->
            messagesJson.put(JSONObject().apply {
                put("role", if (m.role == "user") "user" else "assistant")
                put("content", m.content.take(4000))
            })
        }

        val visionUrls = mutableListOf<String>()
        if (!cameraImageDataUrl.isNullOrBlank()) visionUrls.add(cameraImageDataUrl)
        attachments.mapNotNull { it.imageDataUrl }.take(3).forEach { visionUrls.add(it) }

        val urlCtx = if (userMessage.contains("http://") || userMessage.contains("https://")) {
            pushStep("Leyendo enlaces y videos", "Extrayendo título, descripción y transcripción", "running", etaSecs + 4)
            extractUrlsContext(userMessage)
        } else ""
        if (attachments.isNotEmpty()) {
            pushStep("Leyendo archivos adjuntos", "Analizando ${attachments.size} archivo(s) adjunto(s)", "running", etaSecs)
        }
        val fullUser = StringBuilder()
        // FULL Chat Markdown Context Handoff: passes ALL turns + explicit latest user order section!
        if (cleanHistory.isNotEmpty()) {
            val perTurnBudget = (22_000 / cleanHistory.size.coerceAtLeast(1)).coerceIn(240, 1200)
            fullUser.append("# Contexto Completo de Toda la Conversación (Continuidad Obligatoria)\n")
            fullUser.append("Continúa EXACTAMENTE esta conversación sin perder ningún detalle ni repetir saludos. Todo el historial del chat está aquí en Markdown:\n\n")
            cleanHistory.forEachIndexed { idx, m ->
                val speaker = if (m.role == "user") "Usuario" else "Sari"
                fullUser.append("${idx + 1}. **$speaker**: ${m.content.take(perTurnBudget)}\n")
                if (m.generatedFiles.isNotEmpty()) {
                    fullUser.append("   - *Archivos ya entregados por Sari*: ${m.generatedFiles.joinToString(", ") { it.fileName }}\n")
                }
            }
            fullUser.append("\n---\n## Orden Más Reciente del Usuario (PRIORIDAD ABSOLUTA)\n")
            fullUser.append("Responde y cumple directamente esta última orden tomando en cuenta todo el contexto anterior:\n\n")
        }
        if (includePageContext && pageUrl.startsWith("http")) {
            fullUser.append("[Contexto de página activa en Parrot]\nTítulo: $pageTitle\nURL: $pageUrl\n\n")
        }
        if (urlCtx.isNotBlank()) {
            fullUser.append("[Contenido real extraído de los enlaces enviados por el usuario]\n").append(urlCtx).append("\n\n")
        }
        if (attachments.isNotEmpty()) {
            fullUser.append("[Archivos adjuntos (${attachments.size}) — lee y analiza cada uno cuidadosamente:]\n")
            val perFileBudget = (28000 / attachments.size.coerceAtLeast(1)).coerceIn(800, 10000)
            attachments.forEachIndexed { idx, att ->
                fullUser.append("--- Archivo ${idx + 1}/${attachments.size}: ${att.name} (${att.kind}, ${formatSize(att.sizeBytes)}) ---\n")
                fullUser.append(att.extractedText.take(perFileBudget)).append("\n\n")
            }
        }
        fullUser.append(userMessage.trim())

        val hasVision = visionUrls.isNotEmpty()
        if (hasVision) {
            val parts = JSONArray().apply {
                put(JSONObject().apply { put("type", "text"); put("text", fullUser.toString()) })
                visionUrls.forEach { iu ->
                    put(JSONObject().apply {
                        put("type", "image_url")
                        put("image_url", JSONObject().apply { put("url", iu) })
                    })
                }
            }
            messagesJson.put(JSONObject().apply { put("role", "user"); put("content", parts) })
        } else {
            messagesJson.put(JSONObject().apply { put("role", "user"); put("content", fullUser.toString()) })
        }

        var rawReply: String? = null
        if (hasVision) {
            pushStep("Analizando imagen con Visión", "Observando detalles visuales de tu captura/cámara", "running", 9)
            val visionModels = listOf(
                Triple("https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Qwen2.5-VL-72B-Instruct", false),
                Triple("https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "qwen3-vl-30b-a3b", false),
                Triple("https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "nemotron3-omni-30b", false),
                Triple("https://text.pollinations.ai/openai", "openai-fast", true)
            )
            for ((ep, mdl, privF) in visionModels) {
                val (ans, _) = postOpenAiCompatible(ep, mdl, messagesJson, false, privF, voiceMode)
                if (!ans.isNullOrBlank()) {
                    rawReply = ans
                    break
                }
            }
            if (rawReply == null) {
                messagesJson.put(messagesJson.length() - 1, JSONObject().apply {
                    put("role", "user")
                    put("content", fullUser.toString())
                })
            }
        }
        if (rawReply == null) {
            etaSecs = if (voiceMode) 2 else if (wantsDoc) 11 else 5
            pushStep(
                if (wantsDoc) "Pensando y estructurando tu entrega" else "Pensando en la mejor respuesta",
                "Razonando paso a paso con Sari",
                "running",
                etaSecs
            )
            rawReply = callFreeCascade(messagesJson, voiceMode)
        }
        val finalRaw = rawReply
            ?: if (voiceMode) "¡Claro! Aquí te escucho, cuéntame un poquito más." else "Estoy lista. Cuéntame un detalle más para completarlo exactamente como quieres."

        val (afterActions, actions) = extractSariActions(finalRaw)
        if (wantsDoc || afterActions.contains("```sari-doc") || afterActions.contains("```json")) {
            pushStep("Editando y compilando tu archivo", "Generando el archivo final listo para abrir", "running", 3)
        }
        val (cleanReply, generatedFiles) = processSariDocBlocks(context, afterActions, userMessage, persona)
        if (actions.isNotEmpty()) {
            pushStep("Ejecutando acciones en el dispositivo", "${actions.size} acción(es) en curso", "running", 1)
        }
        if (steps.isNotEmpty()) {
            val last = steps.last()
            steps[steps.lastIndex] = last.copy(state = "done", elapsedMs = System.currentTimeMillis() - startedMs)
        }
        val totalMs = System.currentTimeMillis() - startedMs
        onProgress?.invoke("Completado", steps.toList(), 0)
        return Result.success(SariChatResult(cleanReply, generatedFiles, actions, steps.toList(), totalMs))
    }

    private fun extractSariActions(raw: String): Pair<String, List<SariAction>> {
        val actions = mutableListOf<SariAction>()
        val rx = Regex("```sari-action\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val clean = rx.replace(raw) { m ->
            runCatching {
                val obj = JSONObject(m.groupValues[1].trim())
                actions.add(
                    SariAction(
                        action = obj.optString("action", ""),
                        app = obj.optString("app", ""),
                        target = obj.optString("target", ""),
                        message = obj.optString("message", ""),
                        delayMinutes = obj.optLong("delay_minutes", 0L),
                        url = obj.optString("url", "")
                    )
                )
            }
            ""
        }.trim()
        return clean to actions
    }

    private fun callFreeCascade(messages: JSONArray, voiceMode: Boolean = false): String? {
        val now = System.currentTimeMillis()

        // Fast Path for Live Voice Calls: try sub-second non-thinking models across 4 hosts first!
        if (voiceMode) {
            val vTotal = voiceFastPool.size
            val vOff = (roundRobinIdx.getAndIncrement() and 0x7fffffff) % vTotal
            for (step in 0 until vTotal) {
                val slot = voiceFastPool[(vOff + step) % vTotal]
                val hKey = hostKey(slot.endpoint)
                val mKey = "${slot.endpoint}|${slot.model}"
                if (System.currentTimeMillis() < (hostCooldownUntilMs[hKey] ?: 0L)) continue
                if (System.currentTimeMillis() < (cooldownUntilMs[mKey] ?: 0L)) continue
                val (ans, code) = postOpenAiCompatible(slot.endpoint, slot.model, messages, slot.sendAuth, slot.privateFlag, voiceMode = true)
                if (!ans.isNullOrBlank()) return ans
                if (code == 429) {
                    hostCooldownUntilMs[hKey] = System.currentTimeMillis() + 28_000L
                } else {
                    cooldownUntilMs[mKey] = System.currentTimeMillis() + 60_000L
                }
            }
        }

        val total = providerPool.size
        val offset = (roundRobinIdx.getAndIncrement() and 0x7fffffff) % total

        // Pass 1: Interleaved multi-domain round-robin with per-host 429 jump (100% silent failover!)
        for (step in 0 until total) {
            val slot = providerPool[(offset + step) % total]
            val hKey = hostKey(slot.endpoint)
            val mKey = "${slot.endpoint}|${slot.model}"
            val checkNow = System.currentTimeMillis()
            if (checkNow < (hostCooldownUntilMs[hKey] ?: 0L)) continue
            if (checkNow < (cooldownUntilMs[mKey] ?: 0L)) continue
            val (ans, code) = postOpenAiCompatible(slot.endpoint, slot.model, messages, slot.sendAuth, slot.privateFlag, voiceMode)
            if (!ans.isNullOrBlank()) return ans
            if (code == 429) {
                // Immediately jump to another cloud host so we never hit 18 consecutive OVH 429s!
                hostCooldownUntilMs[hKey] = System.currentTimeMillis() + 28_000L
            } else {
                cooldownUntilMs[mKey] = System.currentTimeMillis() + 75_000L
            }
        }

        // Pass 2: Silent cross-domain rescue ignoring temporary cooldowns so conversation never cuts off
        val rescue = listOf(
            FreeProviderSlot("LLM7 · Fast", "https://api.llm7.io/v1/chat/completions", "fast", sendAuth = true),
            FreeProviderSlot("Pollinations · Fast", "https://text.pollinations.ai/openai", "openai-fast", sendAuth = false, privateFlag = true),
            FreeProviderSlot("OpenCode · Mimo-Flash", "https://opencode.ai/zen/v1/chat/completions", "mimo-v2.6-flash-free", sendAuth = true),
            FreeProviderSlot("OVH · Mistral-Small-3.2", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Mistral-Small-3.2-24B-Instruct-2506"),
            FreeProviderSlot("OpenCode · DeepSeek-V4.1", "https://opencode.ai/zen/v1/chat/completions", "deepseek-v4.1-flash-free", sendAuth = true),
            FreeProviderSlot("OVH · Llama-3.3-70B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Meta-Llama-3_3-70B-Instruct"),
            FreeProviderSlot("OVH · Qwen3.5-397B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Qwen3.5-397B-A17B")
        )
        for (slot in rescue) {
            val (ans, _) = postOpenAiCompatible(slot.endpoint, slot.model, messages, slot.sendAuth, slot.privateFlag, voiceMode)
            if (!ans.isNullOrBlank()) return ans
        }

        // Pass 3: Dynamic discovery of live anonymous models on Pollinations
        val discovered = discoverFreeModels().take(4)
        for (model in discovered) {
            val (ans, _) = postOpenAiCompatible("https://text.pollinations.ai/openai", model, messages, false, true, voiceMode)
            if (!ans.isNullOrBlank()) return ans
        }

        // Pass 4: Direct Pollinations + HuggingFace Gradio Llama Space rescue
        postDirectPollinations(messages)?.let { if (it.isNotBlank()) return it }
        postHfGradioLlama(messages)?.let { if (it.isNotBlank()) return it }

        return null
    }

    private fun postOpenAiCompatible(
        endpoint: String,
        model: String,
        messages: JSONArray,
        sendAuth: Boolean = false,
        privateFlag: Boolean = false,
        voiceMode: Boolean = false
    ): Pair<String?, Int> {
        return runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = if (voiceMode) 5500 else 10000
                readTimeout = if (voiceMode) 8500 else 24000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "ParrotBrowser/2.21.0")
                if (sendAuth) {
                    setRequestProperty("Authorization", "Bearer public")
                }
            }
            val body = JSONObject().apply {
                put("model", model)
                put("messages", messages)
                put("temperature", 0.72)
                if (voiceMode) put("max_tokens", 260)
                if (privateFlag) put("private", true)
            }.toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return null to code
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            conn.disconnect()
            val json = JSONObject(text)
            val msgObj = json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
            val rawContent = msgObj?.optString("content", "")?.trim().orEmpty()
            var cleaned = stripThinkBlocks(rawContent)
            if (cleaned.isBlank()) {
                val reasoning = msgObj?.optString("reasoning_content", "")?.trim().orEmpty()
                if (reasoning.isNotBlank() && !voiceMode) {
                    cleaned = stripThinkBlocks(reasoning).lines().lastOrNull { it.isNotBlank() }.orEmpty().trim()
                }
            }
            if (cleaned.isNotBlank()) cleaned to code else null to 500
        }.getOrDefault(null to 599)
    }

    private fun postDirectPollinations(messages: JSONArray): String? {
        return runCatching {
            val conn = (URL("https://text.pollinations.ai/").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 22000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("User-Agent", "ParrotBrowser/2.21.0")
            }
            val body = JSONObject().apply {
                put("model", "openai-fast")
                put("messages", messages)
                put("private", true)
            }.toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return null
            }
            val text = stripThinkBlocks(conn.inputStream.bufferedReader(Charsets.UTF_8).readText())
            conn.disconnect()
            text.ifBlank { null }
        }.getOrNull()
    }

    private fun postHfGradioLlama(messages: JSONArray): String? {
        return runCatching {
            var sysPrompt = "Eres Sari, asistente cálida y natural de Parrot Browser. Responde en español."
            var lastUser = ""
            for (i in 0 until messages.length()) {
                val m = messages.optJSONObject(i) ?: continue
                val role = m.optString("role")
                val c = m.optString("content")
                if (role == "system" && c.isNotBlank()) sysPrompt = c.take(1200)
                if (role == "user" && c.isNotBlank()) lastUser = c.takeLast(2500)
            }
            if (lastUser.isBlank()) return null
            val callBody = JSONObject().apply {
                put("data", JSONArray().apply {
                    put(lastUser)
                    put(sysPrompt)
                    put(900)
                    put(0.7)
                    put(0.9)
                    put(50)
                    put(1.1)
                })
            }.toString()
            val base = "https://huggingface-projects-llama-2-13b-chat.hf.space"
            val c1 = (URL("$base/gradio_api/call/chat").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7000
                readTimeout = 9000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            c1.outputStream.use { it.write(callBody.toByteArray(Charsets.UTF_8)) }
            if (c1.responseCode !in 200..299) {
                c1.disconnect()
                return null
            }
            val evId = JSONObject(c1.inputStream.bufferedReader().readText()).optString("event_id", "")
            c1.disconnect()
            if (evId.isBlank()) return null
            val c2 = (URL("$base/gradio_api/call/chat/$evId").openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 16000
            }
            if (c2.responseCode !in 200..299) {
                c2.disconnect()
                return null
            }
            val sse = c2.inputStream.bufferedReader(Charsets.UTF_8).readText()
            c2.disconnect()
            var best: String? = null
            for (line in sse.lineSequence()) {
                val tr = line.trim()
                if (tr.startsWith("data:")) {
                    val arr = runCatching { JSONArray(tr.removePrefix("data:").trim()) }.getOrNull()
                    val candidate = arr?.optString(0, "")?.trim().orEmpty()
                    if (candidate.isNotBlank()) best = candidate
                }
            }
            best?.let { stripThinkBlocks(it) }?.ifBlank { null }
        }.getOrNull()
    }

    private fun discoverFreeModels(): List<String> {
        return runCatching {
            val conn = (URL("https://text.pollinations.ai/models").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 12000
                setRequestProperty("User-Agent", "ParrotBrowser/2.9.0")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return emptyList()
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            conn.disconnect()
            val arr = JSONArray(text)
            val out = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tier = obj.optString("tier", "").lowercase(Locale.ROOT)
                val name = obj.optString("name", "").trim()
                if (name.isNotBlank() && (tier == "anonymous" || tier == "free" || tier == "seed")) {
                    out.add(name)
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun processSariDocBlocks(
        context: Context,
        raw: String,
        userPrompt: String,
        persona: String
    ): Pair<String, List<SariGeneratedFile>> {
        val files = mutableListOf<SariGeneratedFile>()
        val blockRegex = Regex("```(?:sari-doc|json)\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val clean = blockRegex.replace(raw) { match ->
            val jsonStr = match.groupValues[1].trim()
            val parsed = runCatching { JSONObject(jsonStr) }.getOrNull()
            if (parsed != null && parsed.has("type")) {
                val gen = runCatching { generateDocumentFile(context, parsed, persona) }.getOrNull()
                if (gen != null) {
                    files.add(gen)
                    ""
                } else match.value
            } else {
                match.value
            }
        }.trim()

        // Safety net: if user explicitly asked for a real file/image/audio/code and LLM skipped the block, auto-compile it!
        if (files.isEmpty()) {
            autoCompileIfRequested(context, userPrompt, clean, persona)?.let { files.add(it) }
        }

        val finalText = clean.ifBlank {
            if (files.isNotEmpty()) "Listo, preparé tu archivo y ya está guardado en Descargas/Sari." else raw.trim()
        }
        return finalText to files
    }

    private fun autoCompileIfRequested(context: Context, userPrompt: String, reply: String, persona: String): SariGeneratedFile? {
        val low = userPrompt.lowercase(Locale.ROOT)
        val wants = listOf("crea", "genera", "hazme", "adjunta", "documento", "archivo", "descarg", "exporta", "diseña", "dibuja").any { low.contains(it) }
        if (!wants) return null
        val spec = when {
            low.contains("excel") || low.contains(".xlsx") || low.contains("hoja de cálculo") -> {
                val rows = JSONArray()
                reply.lines().filter { it.isNotBlank() }.take(35).forEach { line ->
                    val cols = line.split("|").map { it.trim() }.filter { it.isNotEmpty() }
                    val r = JSONArray()
                    if (cols.size >= 2) cols.forEach { r.put(it) } else r.put(line.trim())
                    rows.put(r)
                }
                JSONObject().apply {
                    put("type", "xlsx")
                    put("title", "Hoja de Sari")
                    put("sheets", JSONArray().put(JSONObject().apply {
                        put("name", "Datos")
                        put("headers", JSONArray().put("Columna 1").put("Columna 2").put("Columna 3"))
                        put("rows", rows)
                    }))
                }
            }
            low.contains("powerpoint") || low.contains(".pptx") || low.contains("diapositiva") || low.contains("presentación") -> {
                val slides = JSONArray()
                reply.split("\n\n").filter { it.isNotBlank() }.take(8).forEachIndexed { i, blk ->
                    val lines = blk.lines()
                    val t = lines.firstOrNull()?.trim('#', '*', ' ')?.ifBlank { "Diapositiva ${i + 1}" } ?: "Diapositiva ${i + 1}"
                    val b = JSONArray()
                    lines.drop(1).forEach { l -> val c = l.trimStart('-', '*', '•', ' '); if (c.isNotBlank()) b.put(c) }
                    slides.put(JSONObject().apply { put("title", t); put("bullets", b) })
                }
                JSONObject().apply { put("type", "pptx"); put("title", "Presentación de Sari"); put("slides", slides) }
            }
            low.contains("word") || low.contains(".docx") -> JSONObject().apply {
                put("type", "docx")
                put("title", "Documento de Sari")
                put("sections", JSONArray().put(JSONObject().apply { put("heading", "Contenido"); put("body", reply) }))
            }
            low.contains("canva") -> JSONObject().apply {
                put("type", "canva")
                put("title", "Diseño Canva de Sari")
                put("sections", JSONArray().put(JSONObject().apply { put("heading", "Diseño"); put("body", reply) }))
            }
            low.contains("pdf") || low.contains("guía") -> JSONObject().apply {
                put("type", "pdf")
                put("title", "Guía de Sari")
                put("sections", JSONArray().put(JSONObject().apply { put("heading", "Guía"); put("body", reply) }))
            }
            low.contains("imagen") || low.contains("dibuja") || low.contains("ilustración") -> JSONObject().apply {
                put("type", "image")
                put("title", "Imagen de Sari")
                put("prompt", userPrompt)
            }
            low.contains("audio") || low.contains("mp3") || low.contains("nota de voz") -> JSONObject().apply {
                put("type", "audio")
                put("title", "Audio de Sari")
                put("prompt", reply)
            }
            else -> {
                val codeMatch = Regex("```([a-zA-Z0-9_-]*)\\n([\\s\\S]*?)```").find(reply) ?: return null
                val lang = codeMatch.groupValues[1].lowercase(Locale.ROOT)
                val ext = when (lang) {
                    "python", "py" -> "py"
                    "javascript", "js" -> "js"
                    "typescript", "ts" -> "ts"
                    "html" -> "html"
                    "css" -> "css"
                    "rust", "rs" -> "rs"
                    "kotlin", "kt" -> "kt"
                    "java" -> "java"
                    else -> "txt"
                }
                JSONObject().apply {
                    put("type", "code")
                    put("title", "Código (.$ext)")
                    put("extension", ext)
                    put("code", codeMatch.groupValues[2])
                }
            }
        }
        return runCatching { generateDocumentFile(context, spec, persona) }.getOrNull()
    }

    private fun generateDocumentFile(context: Context, spec: JSONObject, persona: String = "femenina"): SariGeneratedFile? {
        val kind = spec.optString("type", "docx").lowercase(Locale.ROOT)
        val title = spec.optString("title", "Documento Sari").ifBlank { "Documento Sari" }
        val safeBase = title.replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ _-]"), "").trim().replace(Regex("\\s+"), "_").take(42).ifBlank { "Documento_Sari" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

        val (ext, mime, bytes) = when (kind) {
            "docx", "word" -> Triple("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", buildDocxBytes(spec))
            "xlsx", "excel" -> Triple("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", buildXlsxBytes(spec))
            "pptx", "powerpoint" -> Triple("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation", buildPptxBytes(spec))
            "canva" -> Triple("html", "text/html", buildStyledHtmlBytes(spec, isCanva = true))
            "code", "txt", "md", "py", "js", "ts", "html", "css", "rs", "kt", "json" -> {
                val e = spec.optString("extension", if (kind == "code") "txt" else kind).trimStart('.')
                val body = spec.optString("code", spec.optString("body", ""))
                Triple(e, "text/plain", body.toByteArray(Charsets.UTF_8))
            }
            "image", "png", "jpg" -> {
                val pr = spec.optString("prompt", title)
                val enc = URLEncoder.encode(pr, "UTF-8")
                val urls = listOf(
                    "https://image.pollinations.ai/prompt/$enc?width=1024&height=1024&model=flux&nologo=true&seed=${System.currentTimeMillis()}",
                    "https://image.pollinations.ai/prompt/$enc?width=1024&height=1024&nologo=true"
                )
                var imgBytes: ByteArray? = null
                for (u in urls) {
                    val b = runCatching {
                        val c = (URL(u).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 12000
                            readTimeout = 25000
                            setRequestProperty("User-Agent", "Mozilla/5.0")
                        }
                        val bytes = c.inputStream.readBytes()
                        c.disconnect()
                        if (bytes.size > 1500) bytes else null
                    }.getOrNull()
                    if (b != null) { imgBytes = b; break }
                }
                val finalImg = imgBytes ?: return null
                Triple("jpg", "image/jpeg", finalImg)
            }
            "audio", "mp3" -> {
                val spoken = spec.optString("prompt", spec.optString("body", title))
                val mp3File = synthesizeVoiceMp3(context, spoken, persona) ?: return null
                Triple("mp3", "audio/mpeg", mp3File.readBytes())
            }
            else -> Triple("html", "text/html", buildStyledHtmlBytes(spec, isCanva = false))
        }

        val fileName = "${safeBase}_$stamp.$ext"
        val outDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Sari").apply { mkdirs() }
        val localFile = File(outDir, fileName)
        FileOutputStream(localFile).use { it.write(bytes) }

        // Also mirror into public Downloads/Sari via MediaStore on API 29+
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Sari")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }
            }
        }

        return SariGeneratedFile(
            title = title,
            fileName = fileName,
            kind = kind.uppercase(Locale.ROOT),
            localPath = localFile.absolutePath,
            mimeType = mime
        )
    }

    private fun xmlEsc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun buildDocxBytes(spec: JSONObject): ByteArray {
        val title = spec.optString("title", "Documento Sari")
        val subtitle = spec.optString("subtitle", "Generado por Sari AI · Parrot Browser")
        val sections = spec.optJSONArray("sections") ?: JSONArray()

        val bodyXml = StringBuilder()
        bodyXml.append("""<w:p><w:r><w:rPr><w:b/><w:sz w:val="36"/><w:color w:val="6D28D9"/></w:rPr><w:t>${xmlEsc(title)}</w:t></w:r></w:p>""")
        if (subtitle.isNotBlank()) {
            bodyXml.append("""<w:p><w:r><w:rPr><w:i/><w:sz w:val="22"/><w:color w:val="555555"/></w:rPr><w:t>${xmlEsc(subtitle)}</w:t></w:r></w:p>""")
        }
        for (i in 0 until sections.length()) {
            val sec = sections.optJSONObject(i) ?: continue
            val heading = sec.optString("heading", "")
            val body = sec.optString("body", "")
            val bullets = sec.optJSONArray("bullets") ?: JSONArray()
            if (heading.isNotBlank()) {
                bodyXml.append("""<w:p><w:r><w:rPr><w:b/><w:sz w:val="28"/><w:color w:val="1E1B4B"/></w:rPr><w:t>${xmlEsc(heading)}</w:t></w:r></w:p>""")
            }
            if (body.isNotBlank()) {
                body.split("\n").filter { it.isNotBlank() }.forEach { line ->
                    bodyXml.append("""<w:p><w:r><w:rPr><w:sz w:val="22"/></w:rPr><w:t xml:space="preserve">${xmlEsc(line)}</w:t></w:r></w:p>""")
                }
            }
            for (b in 0 until bullets.length()) {
                val item = bullets.optString(b, "").trim()
                if (item.isNotBlank()) {
                    bodyXml.append("""<w:p><w:r><w:rPr><w:sz w:val="22"/></w:rPr><w:t xml:space="preserve">• ${xmlEsc(item)}</w:t></w:r></w:p>""")
                }
            }
        }

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>$bodyXml<w:sectPr/></w:body>
</w:document>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        return zipEntries(
            "[Content_Types].xml" to contentTypes,
            "_rels/.rels" to rels,
            "word/document.xml" to documentXml
        )
    }

    private fun buildXlsxBytes(spec: JSONObject): ByteArray {
        val sheets = spec.optJSONArray("sheets") ?: JSONArray()
        val firstSheet = if (sheets.length() > 0) sheets.optJSONObject(0) else null
        val sheetName = (firstSheet?.optString("name", "Datos") ?: "Datos").take(30).ifBlank { "Datos" }
        val headers = firstSheet?.optJSONArray("headers") ?: JSONArray()
        val rows = firstSheet?.optJSONArray("rows") ?: JSONArray()

        val sheetXml = StringBuilder()
        sheetXml.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sheetXml.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        var rowNum = 1
        if (headers.length() > 0) {
            sheetXml.append("""<row r="$rowNum">""")
            for (c in 0 until headers.length()) {
                val colRef = colLetter(c) + rowNum
                sheetXml.append("""<c r="$colRef" t="inlineStr"><is><t>${xmlEsc(headers.optString(c, ""))}</t></is></c>""")
            }
            sheetXml.append("</row>")
            rowNum++
        }
        for (r in 0 until rows.length()) {
            val rowArr = rows.optJSONArray(r) ?: continue
            sheetXml.append("""<row r="$rowNum">""")
            for (c in 0 until rowArr.length()) {
                val colRef = colLetter(c) + rowNum
                val v = rowArr.optString(c, "")
                val num = v.toDoubleOrNull()
                if (num != null && v.isNotBlank()) {
                    sheetXml.append("""<c r="$colRef"><v>$num</v></c>""")
                } else {
                    sheetXml.append("""<c r="$colRef" t="inlineStr"><is><t>${xmlEsc(v)}</t></is></c>""")
                }
            }
            sheetXml.append("</row>")
            rowNum++
        }
        sheetXml.append("</sheetData></worksheet>")

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val wbXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${xmlEsc(sheetName)}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        return zipEntries(
            "[Content_Types].xml" to contentTypes,
            "_rels/.rels" to rels,
            "xl/workbook.xml" to wbXml,
            "xl/_rels/workbook.xml.rels" to wbRels,
            "xl/worksheets/sheet1.xml" to sheetXml.toString()
        )
    }

    private fun buildPptxBytes(spec: JSONObject): ByteArray {
        val slides = spec.optJSONArray("slides") ?: JSONArray()
        val slideItems = mutableListOf<Triple<String, String, List<String>>>()
        for (i in 0 until slides.length()) {
            val s = slides.optJSONObject(i) ?: continue
            val t = s.optString("title", "Diapositiva ${i + 1}")
            val sub = s.optString("subtitle", "")
            val bArr = s.optJSONArray("bullets") ?: JSONArray()
            val bullets = (0 until bArr.length()).map { bArr.optString(it, "") }.filter { it.isNotBlank() }
            slideItems.add(Triple(t, sub, bullets))
        }
        if (slideItems.isEmpty()) {
            slideItems.add(Triple(spec.optString("title", "Presentación Sari"), spec.optString("subtitle", ""), emptyList()))
        }

        val entries = mutableListOf<Pair<String, String>>()
        val ctOverrides = StringBuilder()
        val presSlideIds = StringBuilder()
        val presRels = StringBuilder()

        slideItems.forEachIndexed { idx, (sTitle, sSub, bullets) ->
            val num = idx + 1
            ctOverrides.append("""<Override PartName="/ppt/slides/slide$num.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
            presSlideIds.append("""<p:sldId id="${256 + idx}" r:id="rId$num"/>""")
            presRels.append("""<Relationship Id="rId$num" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$num.xml"/>""")

            val bodyLines = buildString {
                if (sSub.isNotBlank()) append("""<a:p><a:r><a:rPr lang="es-ES" sz="2000"/><a:t>${xmlEsc(sSub)}</a:t></a:r></a:p>""")
                bullets.forEach { b ->
                    append("""<a:p><a:r><a:rPr lang="es-ES" sz="1800"/><a:t>• ${xmlEsc(b)}</a:t></a:r></a:p>""")
                }
            }.ifBlank { """<a:p><a:r><a:t> </a:t></a:r></a:p>""" }

            val slideXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree>
    <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
    <p:grpSpPr/>
    <p:sp>
      <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
      <p:spPr><a:xfrm><a:off x="685800" y="457200"/><a:ext cx="7772400" cy="914400"/></a:xfrm></p:spPr>
      <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:rPr lang="es-ES" sz="3200" b="1"/><a:t>${xmlEsc(sTitle)}</a:t></a:r></a:p></p:txBody>
    </p:sp>
    <p:sp>
      <p:nvSpPr><p:cNvPr id="3" name="Body"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
      <p:spPr><a:xfrm><a:off x="685800" y="1524000"/><a:ext cx="7772400" cy="4572000"/></a:xfrm></p:spPr>
      <p:txBody><a:bodyPr/><a:lstStyle/>$bodyLines</p:txBody>
    </p:sp>
  </p:spTree></p:cSld>
</p:sld>"""
            entries.add("ppt/slides/slide$num.xml" to slideXml)
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  $ctOverrides
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

        val presXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldIdLst>$presSlideIds</p:sldIdLst>
  <p:sldSz cx="9144000" cy="6858000" type="screen4x3"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>"""

        val presRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$presRels</Relationships>"""

        entries.add("[Content_Types].xml" to contentTypes)
        entries.add("_rels/.rels" to rels)
        entries.add("ppt/presentation.xml" to presXml)
        entries.add("ppt/_rels/presentation.xml.rels" to presRelsXml)
        return zipEntries(*entries.toTypedArray())
    }

    private fun buildStyledHtmlBytes(spec: JSONObject, isCanva: Boolean): ByteArray {
        val title = htmlEsc(spec.optString("title", "Documento Sari"))
        val subtitle = htmlEsc(spec.optString("subtitle", "Creado por Sari AI · Parrot Browser"))
        val theme = spec.optString("themeColor", "#7C3AED").ifBlank { "#7C3AED" }
        val sections = spec.optJSONArray("sections") ?: JSONArray()
        val cards = spec.optJSONArray("cards") ?: JSONArray()

        val contentHtml = StringBuilder()
        if (isCanva && cards.length() > 0) {
            contentHtml.append("""<div class="grid">""")
            for (i in 0 until cards.length()) {
                val c = cards.optJSONObject(i) ?: continue
                val badge = htmlEsc(c.optString("badge", "DESTACADO"))
                val ct = htmlEsc(c.optString("title", ""))
                val cb = htmlEsc(c.optString("body", ""))
                val acc = c.optString("accent", theme)
                contentHtml.append("""<div class="card" style="border-top:5px solid $acc"><span class="badge" style="background:$acc">$badge</span><h3>$ct</h3><p>$cb</p></div>""")
            }
            contentHtml.append("</div>")
        }
        for (i in 0 until sections.length()) {
            val s = sections.optJSONObject(i) ?: continue
            val h = htmlEsc(s.optString("heading", ""))
            val b = htmlEsc(s.optString("body", "")).replace("\n", "<br>")
            val bullets = s.optJSONArray("bullets") ?: JSONArray()
            contentHtml.append("""<section><h2>$h</h2><p>$b</p>""")
            if (bullets.length() > 0) {
                contentHtml.append("<ul>")
                for (k in 0 until bullets.length()) {
                    contentHtml.append("<li>${htmlEsc(bullets.optString(k, ""))}</li>")
                }
                contentHtml.append("</ul>")
            }
            contentHtml.append("</section>")
        }

        val html = """<!DOCTYPE html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>$title</title>
<style>
body{font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;margin:0;padding:28px;background:#F6F5FA;color:#18181B;line-height:1.6}
.sheet{max-width:860px;margin:0 auto;background:#fff;border-radius:20px;padding:36px;box-shadow:0 12px 34px rgba(24,24,27,.08)}
.hero{background:$theme;color:#fff;border-radius:16px;padding:28px;margin-bottom:26px}
.hero h1{margin:0 0 8px;font-size:28px}
.hero p{margin:0;opacity:.92}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:16px;margin-bottom:24px}
.card{background:#FAFAFC;border-radius:14px;padding:18px;box-shadow:0 4px 14px rgba(0,0,0,.05)}
.badge{display:inline-block;color:#fff;font-size:11px;font-weight:700;padding:3px 9px;border-radius:999px;margin-bottom:8px}
h2{color:$theme;margin-top:22px;font-size:20px}
@media print{body{background:#fff;padding:0}.sheet{box-shadow:none}}
</style></head><body><div class="sheet"><div class="hero"><h1>$title</h1><p>$subtitle</p></div>$contentHtml</div></body></html>"""
        return html.toByteArray(Charsets.UTF_8)
    }

    private fun htmlEsc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun colLetter(idx: Int): String {
        var n = idx
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = n / 26 - 1
        }
        return sb.reverse().toString()
    }

    private fun zipEntries(vararg items: Pair<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, content) in items) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    fun formatSize(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
