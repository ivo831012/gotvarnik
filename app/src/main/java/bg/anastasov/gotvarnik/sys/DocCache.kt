package bg.anastasov.gotvarnik.sys

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import bg.anastasov.gotvarnik.data.DriveDoc
import bg.anastasov.gotvarnik.data.Recipe
import bg.anastasov.gotvarnik.data.RecipeParser
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Документ в папката в Drive – само това, което показва списъкът. */
data class DriveItem(val id: String, val title: String, val doc: Boolean, val modified: String) {
    /** id на рецептата в приложението */
    val rid get() = "d:$id"
}

/**
 * Временен кеш на отворените рецепти от Drive (cacheDir/drive/<id>/):
 * text.txt – текстът (няколко KB), images.txt – снимките, img_N – смалени до 1000 px.
 * Лимит за снимките: най-отдавна отваряните се изтриват първи. Системата може да изчисти кеша по всяко време.
 */
object DocCache {
    private const val IMG_LIMIT = 60L * 1024 * 1024
    private const val MAX_SIDE = 1000

    private fun root(ctx: Context) = File(ctx.cacheDir, "drive").apply { mkdirs() }
    fun dir(ctx: Context, id: String) = File(root(ctx), id.replace(Regex("[^\\w-]"), "_"))
    private fun listFile(ctx: Context) = File(ctx.filesDir, "drive-list.json")

    // ---------- списъкът (само имена и id) ----------
    fun saveList(ctx: Context, items: List<DriveItem>) = runCatching {
        val a = JSONArray(items.map { JSONObject().put("id", it.id).put("t", it.title).put("d", it.doc).put("m", it.modified) })
        val tmp = File(listFile(ctx).path + ".tmp"); tmp.writeText(a.toString()); tmp.renameTo(listFile(ctx))
    }

    fun loadList(ctx: Context): List<DriveItem> = runCatching {
        val f = listFile(ctx); if (!f.exists() || f.length() > 2_000_000) return emptyList()
        val a = JSONArray(f.readText())
        (0 until a.length()).map { a.getJSONObject(it) }.map { DriveItem(it.getString("id"), it.optString("t"), it.optBoolean("d", true), it.optString("m")) }
    }.getOrDefault(emptyList())

    fun clearList(ctx: Context) { listFile(ctx).delete() }

    // ---------- съдържание ----------
    /** Рецептата от кеша, ако документът не е променян оттогава. */
    fun cached(ctx: Context, it: DriveItem): Recipe? = runCatching {
        val d = dir(ctx, it.id)
        val t = File(d, "text.txt"); if (!t.exists()) return null
        if (File(d, "mod.txt").takeIf { f -> f.exists() }?.readText() != it.modified) return null
        val imgs = File(d, "images.txt").takeIf { f -> f.exists() }?.readLines().orEmpty()
            .filter { p -> p.startsWith("http") || File(p).exists() }
        parse(t.readText(), it, imgs)
    }.getOrNull()

    fun parse(text: String, it: DriveItem, images: List<String>): Recipe =
        RecipeParser.parse(text, it.title.substringBeforeLast('.', it.title), "folder", it.id, it.rid, 0L).copy(images = images)

    fun save(ctx: Context, it: DriveItem, text: String, images: List<String>) {
        val d = dir(ctx, it.id).apply { mkdirs() }
        File(d, "text.txt").writeText(text)
        File(d, "images.txt").writeText(images.joinToString("\n"))
        File(d, "mod.txt").writeText(it.modified)
        d.setLastModified(System.currentTimeMillis())
    }

    /** Моите рецепти + отворените от Drive, които са в списъка за пазаруване (за уиджета). */
    fun withDrive(ctx: Context, mine: List<Recipe>, ids: Collection<String>): List<Recipe> {
        val want = ids.filter { it.startsWith("d:") }.toSet()
        if (want.isEmpty()) return mine
        val have = mine.mapTo(HashSet()) { it.id }
        return mine + loadList(ctx).filter { it.rid in want && it.rid !in have }.mapNotNull { cached(ctx, it) }
    }

    fun touch(ctx: Context, id: String) { dir(ctx, id).setLastModified(System.currentTimeMillis()) }

    /** Първата снимка в кеша – за плочката. */
    fun firstImage(ctx: Context, id: String): File? = runCatching {
        File(dir(ctx, id), "images.txt").takeIf { it.exists() }?.readLines()?.firstOrNull { !it.startsWith("http") }?.let { File(it) }?.takeIf { it.exists() }
    }.getOrNull()

    /** Тегли документа: на части, снимките направо на диска и смалени. */
    fun download(ctx: Context, it: DriveItem): Pair<String, List<String>> {
        val d = dir(ctx, it.id)
        d.deleteRecursively(); d.mkdirs()
        val res = DriveDoc.fetch(it.id, d, maxImages = 12) { f -> shrink(f) }
        save(ctx, it, res.text, res.images)
        return res.text to res.images
    }

    /** Махаме изтритите/променените документи и пазим лимита за снимките. */
    fun prune(ctx: Context, items: List<DriveItem>) = runCatching {
        val byKey = items.associateBy { dir(ctx, it.id).name }
        val dirs = root(ctx).listFiles().orEmpty()
        for (d in dirs) {
            val it = byKey[d.name]
            val mod = File(d, "mod.txt").takeIf { f -> f.exists() }?.readText()
            if (it == null || mod != it.modified) d.deleteRecursively()
        }
        var total = 0L
        val alive = root(ctx).listFiles().orEmpty().sortedByDescending { it.lastModified() }
        for (d in alive) {
            val imgs = d.listFiles { f -> f.name.startsWith("img_") }.orEmpty()
            val size = imgs.sumOf { it.length() }
            if (total + size > IMG_LIMIT) { imgs.forEach { it.delete() } } else total += size
        }
    }

    /** Снимка до 1000 px по дългата страна, JPEG – на мястото на оригинала. */
    fun shrink(f: File) {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) { f.delete(); return }
        val big = maxOf(o.outWidth, o.outHeight)
        var sample = 1
        while (big / (sample * 2) >= MAX_SIDE) sample *= 2
        val bmp0 = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: run { f.delete(); return }
        val rot = runCatching {
            when (ExifInterface(f.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f; ExifInterface.ORIENTATION_ROTATE_180 -> 180f; ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f
            }
        }.getOrDefault(0f)
        val scale = MAX_SIDE.toFloat() / maxOf(bmp0.width, bmp0.height)
        val m = Matrix().apply { if (scale < 1f) postScale(scale, scale); if (rot != 0f) postRotate(rot) }
        val bmp = if (scale < 1f || rot != 0f) Bitmap.createBitmap(bmp0, 0, 0, bmp0.width, bmp0.height, m, true) else bmp0
        val tmp = File(f.path + ".tmp")
        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        if (bmp !== bmp0) bmp.recycle()
        bmp0.recycle()
        tmp.renameTo(f)
    }
}
