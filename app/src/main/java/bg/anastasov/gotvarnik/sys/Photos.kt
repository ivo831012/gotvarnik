package bg.anastasov.gotvarnik.sys

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File

/** Снимки на ястията – смалени до 1280 px и пазени в паметта на приложението. */
object Photos {
    fun dir(ctx: Context) = File(ctx.filesDir, "photos").apply { mkdirs() }

    /** Временен файл за камерата. */
    fun cameraUri(ctx: Context): Uri =
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", File(dir(ctx), "camera.jpg"))

    fun cameraFile(ctx: Context) = File(dir(ctx), "camera.jpg")

    /** Отделен файл за всяка страница, когато рецептата е на няколко снимки. */
    fun pageFile(ctx: Context, n: Int) = File(dir(ctx), "page_$n.jpg")
    fun pageUri(ctx: Context, n: Int): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", pageFile(ctx, n))
    fun clearPages(ctx: Context) { dir(ctx).listFiles()?.filter { it.name.startsWith("page_") }?.forEach { it.delete() } }

    fun importFrom(ctx: Context, src: Uri, recipeId: String): String {
        val bytes = ctx.contentResolver.openInputStream(src)?.use { it.readBytes() } ?: error("Снимката не се отвори")
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var sample = 1
        while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= 1280) sample *= 2
        var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("Това не е снимка")
        val rot = runCatching {
            when (ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f; ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f
            }
        }.getOrDefault(0f)
        if (rot != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rot) }, true)
        val f = File(dir(ctx), "$recipeId-${System.currentTimeMillis()}.jpg")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 86, it) }
        return f.absolutePath
    }

    fun load(path: String, maxPx: Int): Bitmap? {
        if (path.isEmpty() || !File(path).exists()) return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= maxPx) s *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = s })
    }
}
