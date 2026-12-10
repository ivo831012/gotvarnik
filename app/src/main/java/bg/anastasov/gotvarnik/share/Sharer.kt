package bg.anastasov.gotvarnik.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import bg.anastasov.gotvarnik.R
import bg.anastasov.gotvarnik.data.Recipe
import bg.anastasov.gotvarnik.data.ShopItem
import java.io.File

/** Споделяне на рецепта: подреден текст, картинка или PDF. */
object Sharer {

    fun recipeText(r: Recipe): String = buildString {
        appendLine(r.title.uppercase())
        r.meta.forEach { appendLine("${it.key}: ${it.value}") }
        r.intro.forEach { appendLine(it) }
        if (r.ingredients.isNotEmpty()) {
            appendLine(); appendLine("ПРОДУКТИ")
            r.ingredients.forEach {
                if (it.isGroup) { appendLine(); appendLine(it.name + ":") }
                else appendLine("• " + it.name + if (it.qty.isNotEmpty()) " – ${it.qty}" else "")
            }
        }
        if (r.steps.isNotEmpty()) {
            appendLine(); appendLine("ПРИГОТВЯНЕ")
            r.steps.forEachIndexed { i, s ->
                appendLine("${i + 1}. " + (if (s.title.isNotEmpty()) s.title + ": " else "") + s.text)
            }
        }
        if (r.notes.isNotEmpty()) {
            appendLine(); appendLine("БЕЛЕЖКИ")
            r.notes.forEach { appendLine(it) }
        }
        appendLine(); append("— изпратено от Готварник")
    }

    fun productsText(r: Recipe): String = buildString {
        appendLine("За пазаруване – ${r.title}")
        r.realIngredients.forEach { appendLine("☐ " + it.name + if (it.qty.isNotEmpty()) " – ${it.qty}" else "") }
    }.trimEnd()

    fun shoppingText(items: List<ShopItem>, checked: Set<String>, recipes: List<String>): String = buildString {
        appendLine("ЗА ПАЗАРУВАНЕ")
        if (recipes.isNotEmpty()) appendLine("(" + recipes.joinToString(", ") + ")")
        appendLine()
        items.filter { it.key !in checked }.forEach { appendLine("☐ " + it.name + if (it.qty.isNotEmpty()) " – ${it.qty}" else "") }
        val done = items.filter { it.key in checked }
        if (done.isNotEmpty()) {
            appendLine(); appendLine("Вече взети:")
            done.forEach { appendLine("☑ " + it.name) }
        }
    }.trimEnd()

    fun shareText(ctx: Context, text: String, subject: String) {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        ctx.startActivity(Intent.createChooser(i, "Сподели").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun shareFile(ctx: Context, file: File, mime: String, subject: String) {
        val uri: Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            clipData = ClipData.newRawUri(subject, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Сподели").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    private fun shareDir(ctx: Context) = File(ctx.cacheDir, "share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }

    private fun safeName(s: String) = s.replace(Regex("""[^\p{L}\p{N} _-]"""), "").trim().take(60).ifEmpty { "recepta" }

    // ---------- Рисуване ----------

    private class Pal(val header: Int, val onHeader: Int, val accent: Int, val ink: Int, val muted: Int, val soft: Int, val bg: Int, val line: Int)

    private val pal = Pal(
        header = Color.parseColor("#5B5FEF"), onHeader = Color.WHITE, accent = Color.parseColor("#E08A00"),
        ink = Color.parseColor("#1E2140"), muted = Color.parseColor("#5E6180"), soft = Color.parseColor("#E6E7FD"),
        bg = Color.parseColor("#F3F4FB"), line = Color.parseColor("#E2E4F3"),
    )

    private fun font(ctx: Context): Typeface = runCatching { ctx.resources.getFont(R.font.manrope) }.getOrDefault(Typeface.SANS_SERIF)

    private fun tp(ctx: Context, size: Float, weight: Int, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font(ctx); textSize = size; this.color = color
        fontVariationSettings = "'wght' $weight"
        if (weight >= 700 && typeface == Typeface.SANS_SERIF) isFakeBoldText = true
    }

    private fun layout(text: CharSequence, p: TextPaint, w: Int, spacing: Float = 1.15f): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, p, w).setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, spacing).setIncludePad(false).build()

    /** Блокове от съдържание, общи за картинката и PDF-а. */
    private sealed class Block {
        class Label(val l: StaticLayout) : Block()
        class Ing(val name: StaticLayout, val qty: StaticLayout?) : Block()
        class StepB(val num: Int, val l: StaticLayout) : Block()
        class Para(val l: StaticLayout) : Block()
    }

    private fun blocks(ctx: Context, r: Recipe, w: Int, s: Float): List<Block> {
        val out = mutableListOf<Block>()
        val label = tp(ctx, 26f * s, 800, pal.accent).apply { letterSpacing = 0.08f }
        val body = tp(ctx, 30f * s, 600, pal.ink)
        val qtyP = tp(ctx, 28f * s, 800, Color.parseColor("#4A4EE0"))
        val stepP = tp(ctx, 29f * s, 500, pal.ink)
        val groupP = tp(ctx, 28f * s, 800, pal.muted)
        if (r.intro.isNotEmpty()) out += Block.Para(layout(r.intro.joinToString("\n"), stepP, w))
        if (r.ingredients.isNotEmpty()) {
            out += Block.Label(layout("ПРОДУКТИ", label, w))
            r.ingredients.forEach {
                if (it.isGroup) out += Block.Para(layout(it.name, groupP, w))
                else {
                    val q = if (it.qty.isNotEmpty()) layout(it.qty, qtyP, (w * 0.42f).toInt()) else null
                    out += Block.Ing(layout(it.name, body, (w * 0.55f).toInt()), q)
                }
            }
        }
        if (r.steps.isNotEmpty()) {
            out += Block.Label(layout("ПРИГОТВЯНЕ", label, w))
            r.steps.forEachIndexed { i, st ->
                val sb = android.text.SpannableStringBuilder()
                if (st.title.isNotEmpty()) {
                    sb.append(st.title + ". ")
                    sb.setSpan(android.text.style.StyleSpan(Typeface.BOLD), 0, sb.length, 0)
                }
                sb.append(st.text)
                out += Block.StepB(i + 1, layout(sb, stepP, w - (64 * s).toInt()))
            }
        }
        if (r.notes.isNotEmpty()) {
            out += Block.Label(layout("БЕЛЕЖКИ", label, w))
            r.notes.forEach { out += Block.Para(layout(it, stepP, w)) }
        }
        return out
    }

    private fun blockHeight(b: Block, s: Float): Float = when (b) {
        is Block.Label -> b.l.height + 34f * s
        is Block.Ing -> maxOf(b.name.height, b.qty?.height ?: 0) + 22f * s
        is Block.StepB -> maxOf(b.l.height.toFloat(), 44f * s) + 22f * s
        is Block.Para -> b.l.height + 16f * s
    }

    private fun drawBlock(c: Canvas, b: Block, x: Float, y0: Float, w: Int, s: Float, ctx: Context) {
        var y = y0
        when (b) {
            is Block.Label -> { y += 22f * s; c.save(); c.translate(x, y); b.l.draw(c); c.restore() }
            is Block.Ing -> {
                c.save(); c.translate(x, y + 6f * s); b.name.draw(c); c.restore()
                b.qty?.let { q ->
                    val qw = (0 until q.lineCount).maxOf { q.getLineWidth(it) }
                    c.save(); c.translate(x + w - qw, y + 8f * s); q.draw(c); c.restore()
                }
                val h = maxOf(b.name.height, b.qty?.height ?: 0) + 16f * s
                val lp = Paint().apply { color = pal.line; strokeWidth = 2f * s; pathEffect = android.graphics.DashPathEffect(floatArrayOf(6f * s, 6f * s), 0f) }
                c.drawLine(x, y + h + 3f * s, x + w, y + h + 3f * s, lp)
            }
            is Block.StepB -> {
                val r = 22f * s
                val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.header }
                c.drawCircle(x + r, y + 6f * s + r, r, cp)
                val np = tp(ctx, 22f * s, 800, Color.WHITE).apply { textAlign = Paint.Align.CENTER }
                c.drawText(b.num.toString(), x + r, y + 6f * s + r + 8f * s, np)
                c.save(); c.translate(x + 64f * s, y + 6f * s); b.l.draw(c); c.restore()
            }
            is Block.Para -> { c.save(); c.translate(x, y + 6f * s); b.l.draw(c); c.restore() }
        }
    }

    private fun drawHeader(ctx: Context, c: Canvas, r: Recipe, width: Int, s: Float, round: Boolean): Float {
        val pad = 56f * s
        val kick = layout("ГОТВАРНИК · РЕЦЕПТА", tp(ctx, 24f * s, 800, Color.argb(220, 255, 255, 255)).apply { letterSpacing = 0.1f }, (width - 2 * pad).toInt())
        val title = layout(r.title, tp(ctx, 60f * s, 800, pal.onHeader), (width - 2 * pad).toInt(), 1.05f)
        val metaText = r.meta.joinToString("   ·   ") { "${it.key}: ${it.value}" }
        val meta = if (metaText.isNotEmpty()) layout(metaText, tp(ctx, 26f * s, 600, Color.argb(235, 255, 255, 255)), (width - 2 * pad).toInt()) else null
        val h = pad + kick.height + 14f * s + title.height + (meta?.let { 20f * s + it.height } ?: 0f) + pad
        val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.header }
        if (round) c.drawRoundRect(RectF(0f, -60f * s, width.toFloat(), h), 56f * s, 56f * s, hp) else c.drawRect(0f, 0f, width.toFloat(), h, hp)
        var y = pad
        c.save(); c.translate(pad, y); kick.draw(c); c.restore(); y += kick.height + 14f * s
        c.save(); c.translate(pad, y); title.draw(c); c.restore(); y += title.height
        meta?.let { y += 20f * s; c.save(); c.translate(pad, y); it.draw(c); c.restore() }
        return h
    }

    fun shareImage(ctx: Context, r: Recipe) {
        val width = 1080
        val s = 1f
        val pad = 56f
        val inner = (width - 2 * pad).toInt()
        val bl = blocks(ctx, r, inner, s)
        // височина на шапката: рисуваме пробно върху малко платно
        val probe = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        val headerH = drawHeader(ctx, Canvas(probe), r, width, s, true)
        probe.recycle()
        val footerH = 90f
        val bodyH = bl.sumOf { blockHeight(it, s).toDouble() }.toFloat()
        val total = (headerH + 24f + bodyH + 32f + footerH).toInt().coerceAtMost(12000)
        val bmp = Bitmap.createBitmap(width, total, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(pal.bg)
        drawHeader(ctx, c, r, width, s, true)
        var y = headerH + 24f
        for (b in bl) { drawBlock(c, b, pad, y, inner, s, ctx); y += blockHeight(b, s) }
        val fp = Paint().apply { color = pal.soft }
        c.drawRect(0f, total - footerH, width.toFloat(), total.toFloat(), fp)
        val ft = tp(ctx, 24f, 700, Color.parseColor("#3A3DB8"))
        c.drawText("Споделено от Готварник", pad, total - footerH / 2 + 9f, ft)
        val f = File(shareDir(ctx), safeName(r.title) + ".png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        shareFile(ctx, f, "image/png", r.title)
    }

    fun sharePdf(ctx: Context, r: Recipe) {
        val pw = 595; val ph = 842
        val s = 0.5f
        val pad = 40f
        val inner = (pw - 2 * pad).toInt()
        val bl = blocks(ctx, r, inner, s)
        val doc = PdfDocument()
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, pageNo).create())
        var c = page.canvas
        var y = drawHeader(ctx, c, r, pw, s, false) + 16f
        for (b in bl) {
            val bh = blockHeight(b, s)
            if (y + bh > ph - pad) {
                doc.finishPage(page); pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, pageNo).create())
                c = page.canvas; y = pad
            }
            drawBlock(c, b, pad, y, inner, s, ctx); y += bh
        }
        doc.finishPage(page)
        val f = File(shareDir(ctx), safeName(r.title) + ".pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        runCatching { bg.anastasov.gotvarnik.data.Importer.embedInPdf(ctx, f, bg.anastasov.gotvarnik.data.RecipeParser.editText(r)) }
        shareFile(ctx, f, "application/pdf", r.title)
    }

    /** Направо във Viber; ако го няма – обикновеното споделяне. */
    fun shareViber(ctx: android.content.Context, text: String) {
        val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_TEXT, text).setPackage("com.viber.voip")
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(i) } catch (_: android.content.ActivityNotFoundException) { shareText(ctx, text, "За пазаруване") }
    }
}
