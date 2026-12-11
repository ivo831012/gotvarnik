package bg.anastasov.gotvarnik.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.xmlpull.v1.XmlPullParser
import android.util.Xml
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

class ImportException(message: String) : Exception(message)

/** Извлича текст от файлове и от Google Drive. Всичко тук се вика от фонова нишка. */
object Importer {

    // ---------- Файлове от телефона (избор на файл или „Сподели“) ----------

    fun displayName(ctx: Context, uri: Uri): String {
        var name = ""
        runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0) ?: ""
            }
        }
        if (name.isEmpty()) name = uri.lastPathSegment?.substringAfterLast('/') ?: ""
        return name.substringBeforeLast('.', name)
    }

    fun textFromUri(ctx: Context, uri: Uri): String {
        val cr = ctx.contentResolver
        val mime = cr.getType(uri) ?: ""
        // Google Docs в Drive са „виртуални“ файлове: искаме ги като текст или Word.
        if (mime.startsWith("application/vnd.google-apps")) {
            val types = cr.getStreamTypes(uri, "*/*")?.toList() ?: emptyList()
            val want = listOf("text/plain", "text/markdown",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/pdf", "application/rtf")
            val pick = want.firstOrNull { it in types } ?: types.firstOrNull()
                ?: throw ImportException("Този файл от Drive не може да се отвори.")
            val bytes = cr.openTypedAssetFileDescriptor(uri, pick, null)?.createInputStream()?.use { it.readBytes() }
                ?: throw ImportException("Не успях да прочета файла.")
            return textFromBytes(ctx, bytes)
        }
        val bytes = try {
            cr.openInputStream(uri)?.use { it.readBytes() }
        } catch (e: Exception) {
            val types = cr.getStreamTypes(uri, "*/*")?.toList() ?: emptyList()
            val pick = types.firstOrNull { it.startsWith("text/") } ?: types.firstOrNull() ?: throw e
            cr.openTypedAssetFileDescriptor(uri, pick, null)?.createInputStream()?.use { it.readBytes() }
        } ?: throw ImportException("Не успях да прочета файла.")
        return textFromBytes(ctx, bytes)
    }

    /** Познава вида по съдържанието: PDF, Word (.docx) или текст. */
    fun textFromBytes(ctx: Context, bytes: ByteArray): String {
        if (bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() && bytes[2] == 'D'.code.toByte()) {
            return pdfText(ctx, bytes)
        }
        if (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            return docxText(bytes)
        }
        var s = String(bytes, Charsets.UTF_8)
        if (s.startsWith("\uFEFF")) s = s.substring(1)
        if (s.trimStart().startsWith("{\\rtf")) s = rtfText(s)
        return s
    }

    const val RECIPE_KEY = "GotvarnikRecipe"

    /** Записва рецептата като текст в свойствата на PDF файла – друг Готварник я чете без грешки. */
    fun embedInPdf(ctx: Context, f: java.io.File, text: String) {
        PDFBoxResourceLoader.init(ctx.applicationContext)
        val tmp = java.io.File(f.path + ".tmp")
        PDDocument.load(f).use { doc ->
            doc.documentInformation.setCustomMetadataValue(RECIPE_KEY, text)
            doc.save(tmp)
        }
        tmp.renameTo(f)
    }

    private fun pdfText(ctx: Context, bytes: ByteArray): String {
        PDFBoxResourceLoader.init(ctx.applicationContext)
        PDDocument.load(bytes).use { doc ->
            // PDF от Готварник: точната рецепта е скрита в свойствата на файла
            runCatching { doc.documentInformation.getCustomMetadataValue(RECIPE_KEY) }.getOrNull()
                ?.takeIf { it.isNotBlank() }?.let { return it }
            val st = PDFTextStripper()
            st.sortByPosition = true
            return st.getText(doc)
        }
    }

    /** Word: заглавията стават „# …“, елементите от списъци – „- …“. */
    private fun docxText(bytes: ByteArray): String {
        var xml: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.name == "word/document.xml") { xml = z.readBytes(); break }
            }
        }
        val data = xml ?: throw ImportException("Файлът не е документ на Word.")
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        p.setInput(ByteArrayInputStream(data), "UTF-8")
        val out = StringBuilder()
        val para = StringBuilder()
        var heading = false
        var listItem = false
        var inText = false
        while (true) {
            when (p.next()) {
                XmlPullParser.END_DOCUMENT -> break
                XmlPullParser.START_TAG -> when (p.name) {
                    "w:p" -> { para.clear(); heading = false; listItem = false }
                    "w:pStyle" -> {
                        val v = p.getAttributeValue(null, "w:val")?.lowercase() ?: ""
                        if (v.startsWith("heading") || v.startsWith("title") || v.contains("заглавие")) heading = true
                        if (v.contains("list")) listItem = true
                    }
                    "w:numPr" -> listItem = true
                    "w:t" -> inText = true
                    "w:tab" -> para.append(' ')
                    "w:br" -> para.append('\n')
                }
                XmlPullParser.TEXT -> if (inText) para.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "w:t" -> inText = false
                    "w:p" -> {
                        val t = para.toString().trim()
                        if (t.isNotEmpty()) {
                            out.append(if (heading) "# " else if (listItem) "- " else "").append(t).append('\n')
                        }
                    }
                }
            }
        }
        return out.toString()
    }

    private fun rtfText(s: String): String =
        s.replace(Regex("""\\par[d]?"""), "\n").replace(Regex("""\\'[0-9a-f]{2}"""), "")
            .replace(Regex("""\\[a-z]+-?\d* ?"""), "").replace(Regex("[{}]"), "")

    // ---------- Google Drive по линк ----------

    data class DriveEntry(val id: String, val title: String, val kind: Kind, val modified: String = "")
    enum class Kind { DOC, FILE, FOLDER }

    fun folderIdFrom(link: String): String? {
        val t = link.trim()
        Regex("""folders/([\w-]{10,})""").find(t)?.let { return it.groupValues[1] }
        Regex("""[?&]id=([\w-]{10,})""").find(t)?.let { return it.groupValues[1] }
        if (Regex("""^[\w-]{20,}$""").matches(t)) return t
        return null
    }

    fun docIdFrom(text: String): String? =
        Regex("""docs\.google\.com/document/(?:u/\d+/)?d/([\w-]{10,})""").find(text)?.groupValues?.get(1)

    fun fileIdFrom(text: String): String? =
        Regex("""drive\.google\.com/(?:file/d/|open\?id=)([\w-]{10,})""").find(text)?.groupValues?.get(1)

    private fun get(url: String): Pair<String, ByteArray> {
        var u = URL(url)
        repeat(6) {
            val c = u.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15000; c.readTimeout = 30000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) Gotvarnik")
            c.setRequestProperty("Accept-Language", "bg,en;q=0.8")
            try {
                val code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location") ?: throw IOException("redirect")
                    if (loc.contains("accounts.google.com") || loc.contains("ServiceLogin")) throw ImportException(NOT_SHARED)
                    u = URL(u, loc); return@repeat
                }
                if (code == 401 || code == 403 || code == 404) throw ImportException(NOT_SHARED)
                if (code !in 200..299) throw IOException("HTTP $code")
                val type = c.contentType ?: ""
                if (c.contentLengthLong > MAX_BYTES) throw ImportException("Файлът е твърде голям (над 25 MB).")
                return type to c.inputStream.use { inp ->
                    val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(16384); var n = 0L
                    while (true) { val k = inp.read(buf); if (k < 0) break; n += k; if (n > MAX_BYTES) throw ImportException("Файлът е твърде голям (над 25 MB)."); out.write(buf, 0, k) }
                    out.toByteArray()
                }
            } finally { c.disconnect() }
        }
        throw IOException("Твърде много пренасочвания")
    }

    const val NOT_SHARED = DriveDoc.NOT_SHARED
    private const val MAX_BYTES = 25L * 1024 * 1024

    private fun unescape(s: String): String = s
        .replace(Regex("""&#(\d+);""")) { it.groupValues[1].toInt().toChar().toString() }
        .replace(Regex("""&#x([0-9a-fA-F]+);""")) { it.groupValues[1].toInt(16).toChar().toString() }
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

    /** Списък с файловете в споделена папка (без вход с Google). */
    fun listFolder(folderId: String): Pair<String, List<DriveEntry>> {
        val (_, bytes) = try { get("${DriveDoc.driveBase}/embeddedfolderview?id=$folderId#list") }
        catch (e: ImportException) { throw e }
        catch (e: Exception) { throw ImportException("Няма връзка с Google Drive. Провери интернета.") }
        val html = String(bytes, Charsets.UTF_8)
        if (html.contains("ServiceLogin") || html.contains("accounts.google.com/v3/signin")) throw ImportException(NOT_SHARED)
        val folderName = Regex("""<title>(.*?)</title>""", RegexOption.DOT_MATCHES_ALL).find(html)?.groupValues?.get(1)
            ?.let { unescape(it).replace(Regex("""\s*[–-]\s*Google Drive.*$"""), "").trim() } ?: ""
        val out = mutableListOf<DriveEntry>()
        val chunks = html.split("class=\"flip-entry\"").drop(1)
        for (ch in chunks) {
            val id = Regex("""id="entry-([\w-]+)"""").find(ch)?.groupValues?.get(1) ?: continue
            val href = Regex("""href="([^"]+)"""").find(ch)?.groupValues?.get(1) ?: ""
            val title = Regex("""flip-entry-title">(.*?)</div>""", RegexOption.DOT_MATCHES_ALL).find(ch)?.groupValues?.get(1)
                ?.let { unescape(it).trim() } ?: continue
            val kind = when {
                href.contains("/folders/") -> Kind.FOLDER
                href.contains("/document/") -> Kind.DOC
                else -> Kind.FILE
            }
            val mod = Regex("""flip-entry-last-modified"><div>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL).find(ch)?.groupValues?.get(1)?.let { unescape(it).trim() } ?: ""
            out += DriveEntry(id, title, kind, mod)
        }
        if (out.isEmpty() && !html.contains("flip-entries")) throw ImportException(NOT_SHARED)
        return folderName to out
    }

    /** Google Doc → Markdown (или обикновен текст, ако Markdown не мине). */
    fun docText(docId: String): String {
        // „md“ вгражда снимките като base64 (MB) – затова само чист текст
        for (fmt in listOf("txt")) {
            try {
                val (type, bytes) = get("${DriveDoc.docsBase}/document/d/$docId/export?format=$fmt")
                if (type.contains("text/html")) continue
                var s = String(bytes, Charsets.UTF_8)
                if (s.startsWith("\uFEFF")) s = s.substring(1)
                if (s.isNotBlank()) return s
            } catch (e: ImportException) {
                throw e
            } catch (_: Exception) {
            }
        }
        throw ImportException(NOT_SHARED)
    }

    /** Обикновен файл в Drive (PDF, Word, текст). */
    fun fileText(ctx: Context, fileId: String): String {
        val (type, bytes) = get("${DriveDoc.driveBase}/uc?export=download&id=$fileId")
        if (type.contains("text/html")) throw ImportException(NOT_SHARED)
        return textFromBytes(ctx, bytes)
    }
}
