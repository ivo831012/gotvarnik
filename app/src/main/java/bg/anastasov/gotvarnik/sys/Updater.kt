package bg.anastasov.gotvarnik.sys

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import bg.anastasov.gotvarnik.BuildConfig
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** „Провери за нова версия“: последният Release в GitHub → изтегляне → инсталиране. */
object Updater {
    const val REPO = "ivo831012/gotvarnik"
    const val PAGE = "https://github.com/$REPO/releases/latest"

    data class Release(val versionName: String, val code: Int, val apkUrl: String, val sizeMb: Double)

    class UpdateException(msg: String) : Exception(msg)

    fun latest(): Release? {
        val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.connectTimeout = 15000; c.readTimeout = 15000
        when (c.responseCode) {
            200 -> {}
            404 -> throw UpdateException("Провери на страницата с версиите в GitHub.")
            else -> throw UpdateException("GitHub отговори с код ${c.responseCode}. Опитай пак по-късно.")
        }
        val o = JSONObject(c.inputStream.bufferedReader().readText())
        val tag = o.optString("tag_name").removePrefix("v")
        val code = tag.substringAfterLast('.').toIntOrNull() ?: 0
        val assets = o.optJSONArray("assets")
        val apk = (0 until (assets?.length() ?: 0)).map { assets!!.getJSONObject(it) }.firstOrNull { it.optString("name").endsWith(".apk") }
            ?: throw UpdateException("В последната версия няма APK файл.")
        if (code <= BuildConfig.VERSION_CODE) return null
        return Release(tag, code, apk.getString("browser_download_url"), apk.optLong("size") / 1048576.0)
    }

    fun download(ctx: Context, r: Release, progress: (Float) -> Unit): File {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "gotvarnik-update.apk")
        var url = URL(r.apkUrl)
        var c: HttpURLConnection
        var hops = 0
        while (true) {
            c = url.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false; c.connectTimeout = 20000; c.readTimeout = 30000
            if (c.responseCode in 300..399 && hops++ < 5) { url = URL(url, c.getHeaderField("Location")); continue }
            break
        }
        if (c.responseCode != 200) throw UpdateException("Изтеглянето спря (код ${c.responseCode}).")
        val total = c.contentLengthLong.takeIf { it > 0 } ?: 1L
        c.inputStream.use { inp ->
            f.outputStream().use { out ->
                val buf = ByteArray(64 * 1024); var done = 0L
                while (true) {
                    val n = inp.read(buf); if (n < 0) break
                    out.write(buf, 0, n); done += n; progress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        return f
    }

    fun canInstall(ctx: Context) = ctx.packageManager.canRequestPackageInstalls()

    fun askPermission(ctx: Context) {
        ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun install(ctx: Context, f: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
