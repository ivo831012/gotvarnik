package bg.anastasov.gotvarnik.sys

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Гласът „Калина“ (Microsoft Azure, bg-BG-KalinaNeural) – същият като в „Тиха пауза“.
 * Всеки текст се изговаря веднъж през интернет и се пази в кеша, после свири и без връзка.
 */
object Kalina {
    const val VOICE = "bg-BG-KalinaNeural"
    const val RATE = "-8%"

    private fun hash(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    fun cached(ctx: Context, text: String): File = File(File(ctx.cacheDir, "kalina").apply { mkdirs() }, hash("$VOICE|$RATE|$text") + ".mp3")

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")

    /** Връща mp3 файла (от кеша или нов). Хвърля грешка с обяснение на български. */
    fun file(ctx: Context, key: String, region: String, text: String): File {
        val f = cached(ctx, text)
        if (f.exists() && f.length() > 0) return f
        val ssml = """<speak version="1.0" xml:lang="bg-BG"><voice name="$VOICE"><prosody rate="$RATE">${esc(text)}</prosody></voice></speak>"""
        val reg = region.trim().ifEmpty { "westeurope" }
        val c = URL("https://$reg.tts.speech.microsoft.com/cognitiveservices/v1").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.doOutput = true
            c.connectTimeout = 8000; c.readTimeout = 15000
            c.setRequestProperty("Ocp-Apim-Subscription-Key", key.trim())
            c.setRequestProperty("Content-Type", "application/ssml+xml")
            c.setRequestProperty("X-Microsoft-OutputFormat", "audio-24khz-48kbitrate-mono-mp3")
            c.setRequestProperty("User-Agent", "Gotvarnik")
            c.outputStream.use { it.write(ssml.toByteArray()) }
            when (val code = c.responseCode) {
                200 -> {}
                401, 403 -> throw IllegalStateException("Ключът за Калина не е приет – провери го в Настройки")
                429 -> throw IllegalStateException("Калина е заета (лимит) – чете гласът на телефона")
                else -> throw IllegalStateException("Калина не отговаря ($code)")
            }
            val tmp = File(f.path + ".part")
            c.inputStream.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
            if (tmp.length() < 100) { tmp.delete(); throw IllegalStateException("Калина върна празен звук") }
            tmp.renameTo(f)
            trim(f.parentFile!!)
            return f
        } finally { c.disconnect() }
    }

    /** Кешът да не расте безкрай: пазим около 40 MB. */
    private fun trim(dir: File) {
        val files = dir.listFiles()?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (f in files) { if (total < 40L * 1024 * 1024) break; total -= f.length(); f.delete() }
    }

    /** Пробно изречение от Настройки. onDone(null) = успех, иначе текст на грешката. */
    fun test(ctx: Context, key: String, region: String, onDone: (String?) -> Unit) {
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        Thread {
            val r = runCatching { file(ctx, key, region, "Здравей! Аз съм Калина и ще ти чета рецептите.") }
            main.post {
                r.onSuccess { f ->
                    runCatching {
                        android.media.MediaPlayer().apply {
                            setDataSource(f.path); setOnCompletionListener { it.release() }; prepare(); start()
                        }
                    }.onSuccess { onDone(null) }.onFailure { onDone("Звукът не тръгна") }
                }.onFailure { e -> onDone(if (e is java.io.IOException) "Няма връзка с Azure – провери интернета и региона" else e.message ?: "Грешка") }
            }
        }.start()
    }
}
