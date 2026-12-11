package bg.anastasov.gotvarnik.data

import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/**
 * Google Doc от папката → текст + снимки.
 * Документът се чете на части (поток): вградените снимки (base64, по няколко MB) отиват направо във файлове
 * на диска и никога не стоят цели в паметта. В паметта остава само текстът – няколко KB.
 */
object DriveDoc {
    /** Адресите – подменят се само за тест на емулатор с фалшива папка. */
    @Volatile var docsBase = "https://docs.google.com"
    @Volatile var driveBase = "https://drive.google.com"

    fun exportUrl(id: String) = "$docsBase/document/d/$id/export?format=html"
    fun thumbUrl(id: String) = "$driveBase/thumbnail?id=$id&sz=w400"

    /** text – за RecipeParser; images – пътища до файлове или https адреси, по реда в документа. */
    class Result(val text: String, val images: List<String>)

    const val NOT_SHARED = "Папката или файлът не са споделени „Всеки с връзката“."
    private const val MAX_LINE = 20_000
    private const val MAX_LINES = 3_000

    /** Сваля и чете документа. [onImage] получава всеки записан файл (за смаляване). */
    fun fetch(id: String, dir: File, maxImages: Int = 12, onImage: (File) -> Unit = {}): Result {
        var u = URL(exportUrl(id))
        repeat(6) {
            val c = u.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15000; c.readTimeout = 45000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) Gotvarnik")
            try {
                val code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location") ?: throw IOException("redirect")
                    if (loc.contains("accounts.google.com") || loc.contains("ServiceLogin")) throw ImportException(NOT_SHARED)
                    u = URL(u, loc); return@repeat
                }
                if (code == 401 || code == 403 || code == 404) throw ImportException(NOT_SHARED)
                if (code !in 200..299) throw IOException("HTTP $code")
                return c.inputStream.use { parse(it, dir, maxImages, onImage) }
            } finally { c.disconnect() }
        }
        throw IOException("Твърде много пренасочвания")
    }

    private enum class Block { NONE, P, H1, H2, LI }

    /** Чете HTML на Google Docs знак по знак. */
    fun parse(input: InputStream, dir: File, maxImages: Int = 12, onImage: (File) -> Unit = {}): Result {
        val r = BufferedReader(InputStreamReader(input, Charsets.UTF_8), 32 * 1024)
        val lines = ArrayList<String>()
        val images = ArrayList<String>()
        val lists = ArrayDeque<Boolean>() // true = номериран списък
        val buf = StringBuilder()
        var block = Block.NONE
        var ordered = false
        var skipDepth = 0 // в <style>, <script>, <title>
        dir.mkdirs()

        fun emit() {
            if (block == Block.NONE) { buf.setLength(0); return }
            val t = Html.decode(buf.toString()).replace(Regex("""[\s ]+"""), " ").trim()
            buf.setLength(0)
            val b = block; block = Block.NONE
            if (t.isEmpty() || lines.size >= MAX_LINES) return
            lines += when (b) {
                Block.H1, Block.H2 -> if (t.trimEnd(':').trim().equals("Снимки", true)) return else if (b == Block.H1) "# $t" else "## $t"
                Block.LI -> if (ordered) (if (Regex("""^\d{1,2}[.)]\s""").containsMatchIn(t)) t else "1. $t") else "- $t"
                else -> t
            }
        }

        fun start(b: Block) { if (block != Block.NONE) emit(); block = b }

        while (true) {
            val ch = r.read()
            if (ch < 0) break
            if (ch != '<'.code) {
                if (skipDepth == 0 && buf.length < MAX_LINE) buf.append(ch.toChar())
                continue
            }
            // таг
            val name = StringBuilder()
            var c = r.read()
            if (c == '!'.code) { skipComment(r); continue }
            while (c >= 0 && !Character.isWhitespace(c) && c != '>'.code && !(c == '/'.code && name.isNotEmpty())) {
                if (name.length < 16) name.append(c.toChar().lowercaseChar()); c = r.read()
            }
            val tag = name.toString()
            if (tag == "img") {
                if (c != '>'.code) readImg(r, dir, images, maxImages, onImage)
                continue
            }
            if (c != '>'.code) skipTag(r)
            when (tag) {
                "style", "script", "title" -> skipDepth++
                "/style", "/script", "/title" -> if (skipDepth > 0) skipDepth--
                "h1" -> start(Block.H1)
                "h2", "h3", "h4", "h5", "h6" -> start(Block.H2)
                "/h1", "/h2", "/h3", "/h4", "/h5", "/h6" -> emit()
                "ul" -> lists.addLast(false)
                "ol" -> lists.addLast(true)
                "/ul", "/ol" -> { emit(); lists.removeLastOrNull() }
                "li" -> { start(Block.LI); ordered = lists.lastOrNull() ?: false }
                "/li" -> emit()
                "p" -> if (block != Block.LI) start(Block.P)
                "/p" -> if (block == Block.P) emit()
                "br" -> if (buf.length < MAX_LINE) buf.append(' ')
                "/tr" -> emit()
                "td" -> if (block == Block.NONE) block = Block.P else buf.append(" ")
            }
        }
        emit()
        return Result(lines.joinToString("\n"), images)
    }

    private fun skipComment(r: BufferedReader) {
        var a = 0; var b = 0
        while (true) {
            val c = r.read(); if (c < 0) return
            if (c == '>'.code && a == '-'.code && b == '-'.code) return
            a = b; b = c
        }
    }

    /** До края на тага, като пропуска стойностите в кавички (може да са дълги). */
    private fun skipTag(r: BufferedReader) {
        var q = 0
        while (true) {
            val c = r.read(); if (c < 0) return
            if (q != 0) { if (c == q) q = 0; continue }
            if (c == '"'.code || c == '\''.code) q = c
            else if (c == '>'.code) return
        }
    }

    /** Атрибутите на <img>: src="data:…;base64,…" → файл; src="https://…" → адрес. */
    private fun readImg(r: BufferedReader, dir: File, images: MutableList<String>, max: Int, onImage: (File) -> Unit) {
        val attr = StringBuilder()
        while (true) {
            val c = r.read(); if (c < 0) return
            when {
                c == '>'.code -> return
                c == '"'.code || c == '\''.code -> {
                    val isSrc = attr.toString().trim().trimEnd('=').trim().endsWith("src")
                    attr.setLength(0)
                    if (!isSrc) { while (true) { val d = r.read(); if (d < 0 || d == c) break } ; continue }
                    // начало на стойността
                    val head = StringBuilder()
                    var d = r.read()
                    while (d >= 0 && d != c && head.length < 64 && d != ','.code) { head.append(d.toChar()); d = r.read() }
                    val h = head.toString()
                    if (h.startsWith("data:") && d == ','.code) {
                        val ext = if (h.contains("png")) "png" else if (h.contains("gif")) "gif" else if (h.contains("webp")) "webp" else "jpg"
                        if (images.size < max) {
                            val f = File(dir, "img_${images.size}.$ext")
                            val ok = runCatching { FileOutputStream(f).use { out -> decodeB64(r, c, out) } }.isSuccess
                            if (ok && f.length() > 0) { runCatching { onImage(f) }; images += f.absolutePath } else f.delete()
                        } else decodeB64(r, c, null)
                    } else {
                        val url = StringBuilder(h)
                        if (d >= 0 && d != c) url.append(d.toChar())
                        while (d >= 0 && d != c) { d = r.read(); if (d >= 0 && d != c && url.length < 4096) url.append(d.toChar()) }
                        val s = Html.decode(url.toString())
                        if (s.startsWith("http") && images.size < max) images += s
                    }
                }
                else -> if (attr.length < 64) attr.append(c.toChar()) else { attr.delete(0, 32); attr.append(c.toChar()) }
            }
        }
    }

    /** base64 до затварящата кавичка → поток; на парчета, без да събира всичко. */
    private fun decodeB64(r: BufferedReader, quote: Int, out: OutputStream?) {
        val dec = Base64.getDecoder()
        val chunk = CharArray(16 * 1024)
        var n = 0
        while (true) {
            val c = r.read()
            if (c < 0 || c == quote) break
            val ch = c.toChar()
            if (ch.isLetterOrDigit() || ch == '+' || ch == '/' || ch == '=') {
                chunk[n++] = ch
                if (n == chunk.size) { out?.write(dec.decode(String(chunk, 0, n))); n = 0 }
            }
        }
        if (n > 0 && out != null) {
            val s = String(chunk, 0, n).trimEnd('=')
            val pad = (4 - s.length % 4) % 4
            if (s.length % 4 != 1) out.write(dec.decode(s + "=".repeat(pad)))
        }
    }
}

/** HTML същности → текст. */
object Html {
    fun decode(s: String): String {
        if (!s.contains('&')) return s
        return s
            .replace(Regex("""&#(\d+);""")) { it.groupValues[1].toIntOrNull()?.let { c -> String(Character.toChars(c)) } ?: "" }
            .replace(Regex("""&#x([0-9a-fA-F]+);""")) { it.groupValues[1].toIntOrNull(16)?.let { c -> String(Character.toChars(c)) } ?: "" }
            .replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&bdquo;", "„").replace("&ldquo;", "“").replace("&rdquo;", "”")
            .replace("&ndash;", "–").replace("&mdash;", "—").replace("&deg;", "°").replace("&amp;", "&")
    }
}
