package bg.anastasov.gotvarnik.sys

import bg.anastasov.gotvarnik.data.Recipe
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Качва рецепта като Google Doc в папката – през малкия скрипт на потребителя в Google Apps Script. */
object DriveUp {

    fun valid(hook: String) = hook.trim().startsWith("https://script.google.com/")

    private fun body(r: Recipe, folderId: String, docId: String?) = JSONObject().apply {
        put("title", r.title)
        put("folderId", folderId)
        if (!docId.isNullOrEmpty()) put("docId", docId)
        put("meta", JSONArray(r.meta.map { "${it.key}: ${it.value}" }))
        put("intro", JSONArray(r.intro))
        put("ingredients", JSONArray(r.ingredients.map { JSONObject().put("name", it.name).put("qty", it.qty).put("group", it.isGroup) }))
        put("steps", JSONArray(r.steps.map { if (it.title.isNotEmpty()) it.title + ": " + it.text else it.text }))
        put("notes", JSONArray(r.notes))
    }.toString()

    /** Връща id на документа. Хвърля грешка с обяснение на български. */
    fun upload(hook: String, folderId: String, r: Recipe, docId: String? = null): String {
        val res = JSONObject(post(hook.trim(), body(r, folderId, docId)))
        if (!res.optBoolean("ok")) throw IllegalStateException("Drive: " + res.optString("error").take(120))
        return res.getString("id")
    }

    /** Проверка на линка от Настройки. */
    fun ping(hook: String): Boolean = runCatching { JSONObject(get(hook.trim())).optString("app") == "gotvarnik" }.getOrDefault(false)

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10000; readTimeout = 30000; instanceFollowRedirects = false
        setRequestProperty("User-Agent", "Gotvarnik")
    }

    private fun post(url: String, json: String): String {
        val c = open(url)
        c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.outputStream.use { it.write(json.toByteArray()) }
        return follow(c)
    }

    private fun get(url: String): String = follow(open(url))

    /** Apps Script отговаря с пренасочване към googleusercontent – следваме го с GET. */
    private fun follow(c0: HttpURLConnection): String {
        var c = c0
        repeat(5) {
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location") ?: error("Drive: празно пренасочване")
                c.disconnect(); c = open(loc)
            } else {
                if (code !in 200..299) error(if (code == 401 || code == 403) "Скриптът не е публикуван за „Anyone“" else "Drive отговори $code")
                val t = c.inputStream.use { String(it.readBytes(), Charsets.UTF_8) }
                c.disconnect()
                if (t.trimStart().startsWith("<")) error("Скриптът иска вход – при Deploy избери „Who has access: Anyone“")
                return t
            }
        }
        error("Drive: твърде много пренасочвания")
    }
}
