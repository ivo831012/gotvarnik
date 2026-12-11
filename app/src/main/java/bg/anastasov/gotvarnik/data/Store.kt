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
    /** Гласово водене в режим „Готвя“ */
    val voice: Boolean = false,
    /** Махване над екрана = следваща стъпка (вече не се ползва) */
    val wave: Boolean = false,
    /** Гласови команди в „Готвя“: „следваща“, „назад“, „повтори“, „таймер“ */
    val listen: Boolean = false,
    /** Режим „Пазарувам“: екранът не заспива в списъка */
    val shopAwake: Boolean = false,
    /** Глас „Калина“ (Azure) вместо гласа на телефона */
    val kalina: Boolean = true,
    val azureKey: String = "",
    val azureRegion: String = "westeurope",
    /** Линк към скрипта в Google Apps Script, който записва рецептите в папката */
    val driveHook: String = "",
)

data class ShopState(
    /** id на рецепта → по колко пъти */
    val selection: Map<String, Int> = emptyMap(),
    /** ключове на взетите продукти */
    val checked: Set<String> = emptySet(),
    /** ръчно добавени продукти („хляб“) */
    val extra: List<String> = emptyList(),
)

data class AppData(
    val settings: Settings = Settings(),
    val shop: ShopState = ShopState(),
    val user: Map<String, RecipeUser> = emptyMap(),
    /** дата „2026-12-08“ → id-та на рецепти */
    val menu: Map<String, List<String>> = emptyMap(),
    /** продуктите, отбелязани в „Какво да сготвя?“ */
    val pantry: Set<String> = emptySet(),
    /** продукти, които изтичат скоро */
    val soon: Set<String> = emptySet(),
    /** скрити рецепти от папката (по sourceId) */
    val hidden: Set<String> = emptySet(),
    /** кога какво е готвено */
    val log: List<CookLog> = emptyList(),
    /** списъкът с категории на потребителя */
    val cats: List<String> = Classify.defaultCats,
)

data class CookLog(val id: String, val at: Long)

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

    fun load(): AppData = try {
        if (!stateFile.exists()) AppData() else parse(JSONObject(stateFile.readText()))
    } catch (_: Exception) { AppData() }

    companion object {
        fun parse(o: JSONObject): AppData {
            val s = o.optJSONObject("settings") ?: JSONObject()
            val settings = Settings(
                folderLink = s.optString("folderLink"), folderId = s.optString("folderId"), folderName = s.optString("folderName"),
                lastSync = s.optLong("lastSync"), themeMode = s.optInt("themeMode", 0), palette = s.optInt("palette", 0),
                keepScreenOn = s.optBoolean("keepScreenOn", true), onboarded = s.optBoolean("onboarded", false),
                voice = s.optBoolean("voice", false), wave = false,
                listen = s.optBoolean("listen", false), shopAwake = s.optBoolean("shopAwake", false),
                kalina = s.optBoolean("kalina", true), azureKey = s.optString("azureKey"), azureRegion = s.optString("azureRegion", "westeurope"),
                driveHook = s.optString("driveHook"),
            )
            val sh = o.optJSONObject("shop") ?: JSONObject()
            val sel = sh.optJSONObject("selection") ?: JSONObject()
            val selection = sel.keys().asSequence().associateWith { sel.optInt(it, 1) }
            val ch = sh.optJSONArray("checked") ?: JSONArray()
            val ex = sh.optJSONArray("extra") ?: JSONArray()
            val shop = ShopState(selection, (0 until ch.length()).map { ch.getString(it) }.toSet(), (0 until ex.length()).map { ex.getString(it) })
            val u = o.optJSONObject("user") ?: JSONObject()
            val user = u.keys().asSequence().associateWith { k ->
                val x = u.getJSONObject(k)
                RecipeUser(x.optBoolean("fav"), x.optInt("rating"), x.optString("note"), x.optLong("lastCooked"), x.optString("photo"),
                    (x.optJSONArray("cats") ?: JSONArray()).let { a -> (0 until a.length()).map { a.getString(it) } })
            }
            val m = o.optJSONObject("menu") ?: JSONObject()
            val menu = m.keys().asSequence().associateWith { k -> val a = m.getJSONArray(k); (0 until a.length()).map { a.getString(it) } }
            val p = o.optJSONArray("pantry") ?: JSONArray()
            fun set(n: String) = (o.optJSONArray(n) ?: JSONArray()).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
            val lg = o.optJSONArray("log") ?: JSONArray()
            val log = (0 until lg.length()).map { lg.getJSONArray(it) }.map { CookLog(it.getString(0), it.getLong(1)) }
            val cats = o.optJSONArray("cats")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: Classify.defaultCats
            return AppData(settings, shop, user, menu, (0 until p.length()).map { p.getString(it) }.toSet(), set("soon"), set("hidden"), log, cats)
        }

        fun toJson(d: AppData): JSONObject {
            val st = d.settings
            return JSONObject().apply {
                put("settings", JSONObject().apply {
                    put("folderLink", st.folderLink); put("folderId", st.folderId); put("folderName", st.folderName)
                    put("lastSync", st.lastSync); put("themeMode", st.themeMode); put("palette", st.palette)
                    put("keepScreenOn", st.keepScreenOn); put("onboarded", st.onboarded); put("voice", st.voice); put("listen", st.listen); put("shopAwake", st.shopAwake)
                    put("kalina", st.kalina); put("azureKey", st.azureKey); put("azureRegion", st.azureRegion); put("driveHook", st.driveHook)
                })
                put("shop", JSONObject().apply {
                    put("selection", JSONObject().apply { d.shop.selection.forEach { (k, v) -> put(k, v) } })
                    put("checked", JSONArray(d.shop.checked.toList()))
                    put("extra", JSONArray(d.shop.extra))
                })
                put("user", JSONObject().apply {
                    d.user.forEach { (k, x) ->
                        put(k, JSONObject().apply { put("fav", x.fav); put("rating", x.rating); put("note", x.note); put("lastCooked", x.lastCooked); put("photo", x.photo); if (x.cats.isNotEmpty()) put("cats", JSONArray(x.cats)) })
                    }
                })
                put("menu", JSONObject().apply { d.menu.forEach { (k, v) -> put(k, JSONArray(v)) } })
                put("pantry", JSONArray(d.pantry.toList()))
                put("soon", JSONArray(d.soon.toList()))
                put("hidden", JSONArray(d.hidden.toList()))
                put("log", JSONArray(d.log.map { JSONArray(listOf(it.id, it.at)) }))
                put("cats", JSONArray(d.cats))
            }
        }
    }

    fun save(d: AppData) = writeAtomic(stateFile, toJson(d).toString())

    private fun writeAtomic(f: File, text: String) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) { f.writeText(text); tmp.delete() }
    }
}
