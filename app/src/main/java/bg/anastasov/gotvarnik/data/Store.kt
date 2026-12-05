package bg.anastasov.gotvarnik.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Settings(
    val folderLink: String = "",
    val folderId: String = "",
    val folderName: String = "",
    val lastSync: Long = 0L,
    /** 0 – като телефона, 1 – светла, 2 – тъмна */
    val themeMode: Int = 0,
    /** 0 – Перивинкъл, 1 – Мента, 2 – Индиго и корал */
    val palette: Int = 0,
    val keepScreenOn: Boolean = true,
    val onboarded: Boolean = false,
)

data class ShopState(
    /** id на рецепта → по колко пъти */
    val selection: Map<String, Int> = emptyMap(),
    /** ключове на взетите продукти */
    val checked: Set<String> = emptySet(),
)

/** Всичко се пази като JSON файлове в паметта на приложението. */
class Store(context: Context) {
    private val dir = context.filesDir
    private val recipesFile = File(dir, "recipes.json")
    private val stateFile = File(dir, "state.json")

    fun loadRecipes(): List<Recipe> = try {
        if (!recipesFile.exists()) emptyList() else {
            val a = JSONArray(recipesFile.readText())
            (0 until a.length()).mapNotNull { runCatching { Recipe.fromJson(a.getJSONObject(it)) }.getOrNull() }
        }
    } catch (_: Exception) { emptyList() }

    fun saveRecipes(list: List<Recipe>) {
        writeAtomic(recipesFile, JSONArray(list.map { it.toJson() }).toString())
    }

    fun loadState(): Pair<Settings, ShopState> = try {
        if (!stateFile.exists()) Settings() to ShopState() else {
            val o = JSONObject(stateFile.readText())
            val s = o.optJSONObject("settings") ?: JSONObject()
            val settings = Settings(
                folderLink = s.optString("folderLink"),
                folderId = s.optString("folderId"),
                folderName = s.optString("folderName"),
                lastSync = s.optLong("lastSync"),
                themeMode = s.optInt("themeMode", 0),
                palette = s.optInt("palette", 0),
                keepScreenOn = s.optBoolean("keepScreenOn", true),
                onboarded = s.optBoolean("onboarded", false),
            )
            val sh = o.optJSONObject("shop") ?: JSONObject()
            val sel = sh.optJSONObject("selection") ?: JSONObject()
            val selection = sel.keys().asSequence().associateWith { sel.optInt(it, 1) }
            val ch = sh.optJSONArray("checked") ?: JSONArray()
            val checked = (0 until ch.length()).map { ch.getString(it) }.toSet()
            settings to ShopState(selection, checked)
        }
    } catch (_: Exception) { Settings() to ShopState() }

    fun saveState(settings: Settings, shop: ShopState) {
        val o = JSONObject()
        o.put("settings", JSONObject().apply {
            put("folderLink", settings.folderLink); put("folderId", settings.folderId); put("folderName", settings.folderName)
            put("lastSync", settings.lastSync); put("themeMode", settings.themeMode); put("palette", settings.palette)
            put("keepScreenOn", settings.keepScreenOn); put("onboarded", settings.onboarded)
        })
        o.put("shop", JSONObject().apply {
            put("selection", JSONObject().apply { shop.selection.forEach { (k, v) -> put(k, v) } })
            put("checked", JSONArray(shop.checked.toList()))
        })
        writeAtomic(stateFile, o.toString())
    }

    private fun writeAtomic(f: File, text: String) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) { f.writeText(text); tmp.delete() }
    }
}
