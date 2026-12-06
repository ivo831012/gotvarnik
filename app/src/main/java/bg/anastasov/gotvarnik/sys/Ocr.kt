package bg.anastasov.gotvarnik.sys

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

/** Текст от снимка на рецепта (Tesseract, български), изцяло на телефона. */
object Ocr {
    private fun dataDir(ctx: Context): File {
        val dir = File(ctx.filesDir, "ocr")
        val td = File(dir, "tessdata").apply { mkdirs() }
        val f = File(td, "bul.traineddata")
        if (!f.exists() || f.length() == 0L) {
            ctx.assets.open("tessdata/bul.traineddata").use { inp -> f.outputStream().use { inp.copyTo(it) } }
        }
        return dir
    }

    private fun load(ctx: Context, uri: Uri): Bitmap {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Снимката не се отвори")
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= 2200) s *= 2
        var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s }) ?: error("Това не е снимка")
        val rot = runCatching {
            when (ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f; ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f
            }
        }.getOrDefault(0f)
        if (rot != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rot) }, true)
        // сиво и по-контрастно
        val out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        val cm = ColorMatrix().apply { setSaturation(0f) }
        val k = 1.35f; val t = -0.175f * 255
        cm.postConcat(ColorMatrix(floatArrayOf(k, 0f, 0f, 0f, t, 0f, k, 0f, 0f, t, 0f, 0f, k, 0f, t, 0f, 0f, 0f, 1f, 0f)))
        Canvas(out).drawBitmap(bmp, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
        return out
    }

    fun read(ctx: Context, uri: Uri, progress: (Int) -> Unit = {}): String {
        val bmp = load(ctx, uri)
        val api = TessBaseAPI { p -> progress(p.percent) }
        try {
            if (!api.init(dataDir(ctx).absolutePath, "bul")) error("Разпознаването не тръгна")
            api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
            api.setImage(bmp)
            api.getHOCRText(0) // пуска разпознаването с отчитане на напредъка
            return (api.getUTF8Text() ?: "")
                .lines().map { it.trim() }
                .joinToString("\n")
                .replace(Regex("""\n{3,}"""), "\n\n")
        } finally {
            api.recycle()
        }
    }
}
