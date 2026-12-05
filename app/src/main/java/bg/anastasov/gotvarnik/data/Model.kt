package bg.anastasov.gotvarnik.data

import org.json.JSONArray
import org.json.JSONObject

data class Ingredient(val name: String, val qty: String, val isGroup: Boolean = false)

data class Step(val title: String, val text: String)

data class Meta(val key: String, val value: String)

/** Една рецепта, вече разчетена от Google Doc, PDF, Word или текст. */
data class Recipe(
    val id: String,
    val title: String,
    val meta: List<Meta>,
    val intro: List<String>,
    val ingredients: List<Ingredient>,
    val steps: List<Step>,
    val notes: List<String>,
    /** "folder" – идва от свързаната папка; "manual" – добавена ръчно */
    val source: String,
    val sourceId: String,
    val addedAt: Long,
) {
    val realIngredients get() = ingredients.filter { !it.isGroup }

    /** Кратко време за плочката, напр. „30 мин“ или „1 ч 20 мин“. */
    val shortTime: String?
        get() {
            val all = meta.joinToString(" ") { it.key + " " + it.value }
            val total = meta.firstOrNull { it.key.contains("общо", true) }
            return Times.extract(total?.value ?: "") ?: Times.extract(all)
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("title", title); put("source", source); put("sourceId", sourceId); put("addedAt", addedAt)
        put("meta", JSONArray(meta.map { JSONArray(listOf(it.key, it.value)) }))
        put("intro", JSONArray(intro))
        put("ingredients", JSONArray(ingredients.map { JSONArray(listOf(it.name, it.qty, it.isGroup)) }))
        put("steps", JSONArray(steps.map { JSONArray(listOf(it.title, it.text)) }))
        put("notes", JSONArray(notes))
    }

    companion object {
        fun fromJson(o: JSONObject): Recipe {
            fun strs(a: JSONArray?) = (0 until (a?.length() ?: 0)).map { a!!.getString(it) }
            fun arrs(a: JSONArray?) = (0 until (a?.length() ?: 0)).map { a!!.getJSONArray(it) }
            return Recipe(
                id = o.getString("id"),
                title = o.getString("title"),
                meta = arrs(o.optJSONArray("meta")).map { Meta(it.getString(0), it.getString(1)) },
                intro = strs(o.optJSONArray("intro")),
                ingredients = arrs(o.optJSONArray("ingredients")).map { Ingredient(it.getString(0), it.getString(1), it.optBoolean(2)) },
                steps = arrs(o.optJSONArray("steps")).map { Step(it.getString(0), it.getString(1)) },
                notes = strs(o.optJSONArray("notes")),
                source = o.optString("source", "manual"),
                sourceId = o.optString("sourceId", ""),
                addedAt = o.optLong("addedAt", 0L),
            )
        }
    }
}

object Times {
    private val hm = Regex("""(\d+)\s*(?:ч|час|часа)\.?\s*(?:и\s*)?(\d+)\s*мин""", RegexOption.IGNORE_CASE)
    private val h = Regex("""(\d+(?:[.,]\d+)?)\s*(?:ч|час|часа)(?![а-я])""", RegexOption.IGNORE_CASE)
    private val m = Regex("""(\d+)(?:\s*[–-]\s*(\d+))?\s*мин""", RegexOption.IGNORE_CASE)

    fun extract(s: String): String? {
        hm.find(s)?.let { return "${it.groupValues[1]} ч ${it.groupValues[2]} мин" }
        m.find(s)?.let { r ->
            val a = r.groupValues[1]; val b = r.groupValues[2]
            return if (b.isNotEmpty()) "$a–$b мин" else "$a мин"
        }
        h.find(s)?.let { return "${it.groupValues[1]} ч" }
        return null
    }
}
