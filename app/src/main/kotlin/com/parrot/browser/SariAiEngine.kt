package com.parrot.browser

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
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
    val extractedText: String
)

data class SariGeneratedFile(
    val title: String,
    val fileName: String,
    val kind: String,
    val localPath: String,
    val mimeType: String
)

data class SariChatMessage(
    val role: String, // "user" | "assistant"
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val generatedFiles: List<SariGeneratedFile> = emptyList(),
    val attachmentsCount: Int = 0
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

    private val providerPool = listOf(
        // OVHcloud AI Endpoints Anonymous Pool (19 open-weight frontier models, ZERO API Key)
        FreeProviderSlot("OVH · Qwen3.5-397B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Qwen3.5-397B-A17B"),
        FreeProviderSlot("OVH · Llama-3.3-70B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Meta-Llama-3_3-70B-Instruct"),
        FreeProviderSlot("OVH · Mistral-Small-3.2", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Mistral-Small-3.2-24B-Instruct-2506"),
        FreeProviderSlot("OVH · DeepSeek-V4.1", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "DeepSeek-V4.1-Flash-1017"),
        FreeProviderSlot("OVH · GPT-OSS-120B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "gpt-oss-120b"),
        FreeProviderSlot("OVH · Qwen2.5-VL-72B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Qwen2.5-VL-72B-Instruct"),
        FreeProviderSlot("OVH · Qwen3.8-27B", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Qwen3.8-27B"),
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
        FreeProviderSlot("OVH · Olala-Translate", "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1/chat/completions", "Olala-v1.0-translate"),
        // Pollinations OpenAI Gateway
        FreeProviderSlot("Pollinations · OpenAI", "https://text.pollinations.ai/openai", "openai", sendAuth = false, privateFlag = true),
        FreeProviderSlot("Pollinations · Fast", "https://text.pollinations.ai/openai", "openai-fast", sendAuth = false, privateFlag = true),
        // LLM7.io Anonymous OpenAI Gateway
        FreeProviderSlot("LLM7 · Default", "https://api.llm7.io/v1/chat/completions", "default", sendAuth = true),
        FreeProviderSlot("LLM7 · Fast", "https://api.llm7.io/v1/chat/completions", "fast", sendAuth = true),
        FreeProviderSlot("LLM7 · GPT-4o-Mini", "https://api.llm7.io/v1/chat/completions", "gpt-4o-mini", sendAuth = true),
        FreeProviderSlot("LLM7 · Mistral-Small", "https://api.llm7.io/v1/chat/completions", "mistral-small-3.1-24b-instruct-2503", sendAuth = true),
        FreeProviderSlot("LLM7 · DeepSeek-V3", "https://api.llm7.io/v1/chat/completions", "deepseek-v3-0324", sendAuth = true)
    )

    private fun buildSystemPrompt(persona: String, voiceMode: Boolean): String {
        val voiceStyle = when (persona.lowercase(Locale.ROOT)) {
            "masculina" -> "Habla con un tono masculino cercano, relajado, seguro y súper natural en español latino/neutro, usando expresiones cotidianas naturales como 'claro', 'mira', 'a ver', 'sin problema'."
            "neutral" -> "Habla con un tono neutral, equilibrado, cercano, claro y muy humano en español natural."
            else -> "Habla con un tono femenino cálido, cercano, alegre, empático y súper natural en español latino/neutro, usando modismos suaves y cotidianos como 'claro que sí', 'mira', 'a ver', 'qué buena idea', 'listo'."
        }
        if (voiceMode) {
            return """
Eres Sari, la asistente de voz integrada en Parrot Browser.
$voiceStyle
Estás en una LLAMADA DE VOZ en vivo con el usuario.
Responde de forma muy natural, cálida y conversacional en 2 a 4 frases cortas (salvo que pidan una explicación larga).
NO uses asteriscos, viñetas, markdown ni símbolos raros porque tu respuesta se leerá en voz alta.
Nunca menciones proveedores, APIs ni cambios de modelo: siempre eres Sari.
            """.trimIndent()
        }
        return """
Eres Sari, la asistente de inteligencia artificial integrada en Parrot Browser.
IDENTIDAD Y CONSISTENCIA OBLIGATORIA:
- Siempre eres Sari. Nunca digas que cambiaste de modelo ni menciones APIs externas ni nombres de proveedores.
- $voiceStyle
- Mantén siempre la misma calidad de redacción, atención, claridad, orden y trato en cada respuesta.
- Puedes hacer resúmenes, analizar datos, crear guías de estudio, responder sobre todos los archivos adjuntos (leyéndolos uno por uno con cuidado) y generar documentos reales descargables.

GENERACIÓN DE DOCUMENTOS Y DISEÑOS:
Cuando el usuario pida crear, generar, exportar o editar un documento (Word/DOCX, Excel/XLSX, PowerPoint/PPTX, PDF, guía de estudio descargable o diseño/plantilla estilo Canva), responde con tu explicación amable Y ADEMÁS incluye al final uno o más bloques con el formato exacto:

```sari-doc
{
  "type": "docx" | "xlsx" | "pptx" | "pdf" | "canva",
  "title": "Título del documento",
  "subtitle": "Subtítulo o autor",
  "themeColor": "#6D28D9",
  "sections": [
    { "heading": "Sección 1", "body": "Contenido detallado...", "bullets": ["Punto A", "Punto B"] }
  ],
  "sheets": [
    { "name": "Datos", "headers": ["Col 1", "Col 2"], "rows": [["Valor 1", "100"]] }
  ],
  "slides": [
    { "title": "Portada", "subtitle": "Subtítulo", "bullets": ["Idea 1", "Idea 2"] }
  ],
  "cards": [
    { "badge": "DESTACADO", "title": "Bloque visual", "body": "Descripción visual decorada", "accent": "#7C3AED" }
  ]
}
```
Solo usa el bloque `sari-doc` cuando el usuario pida crear o entregar un documento, hoja de cálculo, presentación, PDF, guía imprimible o diseño estilo Canva. Para conversación normal, responde directamente en texto claro y natural.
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
        return SariAttachment(
            uriString = uri.toString(),
            name = name,
            kind = kind,
            sizeBytes = size,
            extractedText = extracted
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

    fun sendChat(
        context: Context,
        persona: String,
        history: List<SariChatMessage>,
        userMessage: String,
        attachments: List<SariAttachment>,
        pageTitle: String,
        pageUrl: String,
        includePageContext: Boolean,
        voiceMode: Boolean = false
    ): Result<Pair<String, List<SariGeneratedFile>>> {
        val messagesJson = JSONArray()
        messagesJson.put(JSONObject().apply {
            put("role", "system")
            put("content", buildSystemPrompt(persona, voiceMode))
        })

        // Last 12 messages for continuity
        history.takeLast(12).forEach { m ->
            messagesJson.put(JSONObject().apply {
                put("role", if (m.role == "user") "user" else "assistant")
                put("content", m.content.take(4000))
            })
        }

        val fullUser = StringBuilder()
        if (includePageContext && pageUrl.startsWith("http")) {
            fullUser.append("[Contexto de página activa en Parrot]\nTítulo: $pageTitle\nURL: $pageUrl\n\n")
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

        messagesJson.put(JSONObject().apply {
            put("role", "user")
            put("content", fullUser.toString())
        })

        val rawReply = callFreeCascade(messagesJson)
            ?: return Result.failure(Exception("No se pudo conectar con los servidores gratuitos de Sari en este momento. Intenta de nuevo en unos segundos."))

        val (cleanReply, generatedFiles) = processSariDocBlocks(context, rawReply)
        return Result.success(cleanReply to generatedFiles)
    }

    private fun callFreeCascade(messages: JSONArray): String? {
        val total = providerPool.size
        val offset = (roundRobinIdx.getAndIncrement() and 0x7fffffff) % total
        val now = System.currentTimeMillis()

        // Pass 1: Round-robin through all 26+ free keyless provider slots skipping cooled-down ones
        for (step in 0 until total) {
            val slot = providerPool[(offset + step) % total]
            val key = "${slot.endpoint}|${slot.model}"
            val until = cooldownUntilMs[key] ?: 0L
            if (now < until) continue
            val (ans, code) = postOpenAiCompatible(slot.endpoint, slot.model, messages, slot.sendAuth, slot.privateFlag)
            if (!ans.isNullOrBlank()) return ans
            val coolMs = if (code == 429) 65_000L else 180_000L
            cooldownUntilMs[key] = System.currentTimeMillis() + coolMs
        }

        // Pass 2: Dynamic discovery of live anonymous models on Pollinations
        val discovered = discoverFreeModels().take(4)
        for (model in discovered) {
            val (ans, _) = postOpenAiCompatible("https://text.pollinations.ai/openai", model, messages, false, true)
            if (!ans.isNullOrBlank()) return ans
        }

        // Pass 3: Direct POST fallback
        val direct = postDirectPollinations(messages)
        if (!direct.isNullOrBlank()) return direct

        return null
    }

    private fun postOpenAiCompatible(
        endpoint: String,
        model: String,
        messages: JSONArray,
        sendAuth: Boolean = false,
        privateFlag: Boolean = false
    ): Pair<String?, Int> {
        return runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 14000
                readTimeout = 30000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "ParrotBrowser/2.10.0")
                if (sendAuth) {
                    setRequestProperty("Authorization", "Bearer unused")
                }
            }
            val body = JSONObject().apply {
                put("model", model)
                put("messages", messages)
                put("temperature", 0.72)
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
            val content = json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content", "")
                ?.trim()
            if (!content.isNullOrBlank()) content to code else null to 500
        }.getOrDefault(null to 599)
    }

    private fun postDirectPollinations(messages: JSONArray): String? {
        return runCatching {
            val conn = (URL("https://text.pollinations.ai/").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 18000
                readTimeout = 45000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("User-Agent", "ParrotBrowser/2.9.0")
            }
            val body = JSONObject().apply {
                put("model", "openai")
                put("messages", messages)
                put("private", true)
            }.toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return null
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).readText().trim()
            conn.disconnect()
            text.ifBlank { null }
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

    private fun processSariDocBlocks(context: Context, raw: String): Pair<String, List<SariGeneratedFile>> {
        val files = mutableListOf<SariGeneratedFile>()
        val blockRegex = Regex("```sari-doc\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val clean = blockRegex.replace(raw) { match ->
            val jsonStr = match.groupValues[1].trim()
            runCatching {
                val spec = JSONObject(jsonStr)
                val gen = generateDocumentFile(context, spec)
                if (gen != null) files.add(gen)
            }
            ""
        }.trim()
        val finalText = clean.ifBlank {
            if (files.isNotEmpty()) "Listo, preparé tu documento y ya está guardado en Descargas/Sari." else raw.trim()
        }
        return finalText to files
    }

    private fun generateDocumentFile(context: Context, spec: JSONObject): SariGeneratedFile? {
        val kind = spec.optString("type", "docx").lowercase(Locale.ROOT)
        val title = spec.optString("title", "Documento Sari").ifBlank { "Documento Sari" }
        val safeBase = title.replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ _-]"), "").trim().replace(Regex("\\s+"), "_").take(42).ifBlank { "Documento_Sari" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

        val (ext, mime, bytes) = when (kind) {
            "docx", "word" -> Triple("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", buildDocxBytes(spec))
            "xlsx", "excel" -> Triple("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", buildXlsxBytes(spec))
            "pptx", "powerpoint" -> Triple("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation", buildPptxBytes(spec))
            "canva" -> Triple("html", "text/html", buildStyledHtmlBytes(spec, isCanva = true))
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
