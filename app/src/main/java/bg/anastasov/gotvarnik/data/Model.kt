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
    /** снимки от документа в Drive: пътища до файлове в кеша или адреси */
    val images: List<String> = emptyList(),
    /** рецепта от Drive, още неотворена – знаем само името */
    val stub: Boolean = false,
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
    private val hm = Regex("""(\d+)\s*(?:часа|час|ч)\.?\s*(?:и\s*)?(\d+)\s*мин""", RegexOption.IGNORE_CASE)
    private val h = Regex("""(\d+(?:[.,]\d+)?)\s*(?:час|часа|ч(?![а-я.]))""", RegexOption.IGNORE_CASE)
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

/** Лични данни за рецепта – пазят се отделно, за да оцелеят при обновяване от Drive. */
data class RecipeUser(
    val fav: Boolean = false,
    val rating: Int = 0,
    val note: String = "",
    val lastCooked: Long = 0L,
    val photo: String = "",
    /** категории, избрани ръчно (празно = отгатнати) */
    val cats: List<String> = emptyList(),
)

/** Вид на ястието и иконка – познава се по думите в рецептата. */
object Classify {
    enum class Kind(val label: String) {
        PIE("Баници"), DOUGH("Тестени"), VEG("Зеленчуци"), MEAT("Месо"), FISH("Риба"),
        SOUP("Супи"), SALAD("Салати"), DESSERT("Десерти"), EGG("Яйца"), OTHER("Други")
    }

    private val rules: List<Pair<Kind, List<String>>> = listOf(
        Kind.DESSERT to listOf("торта", "кекс", "сладкиш", "бисквит", "крем", "палачинк", "мъфин", "шоколад", "десерт", "сладолед", "баклава"),
        Kind.PIE to listOf("баница", "банички", "кори за баница", "зелник", "тиквеник", "милинк"),
        Kind.SOUP to listOf("супа", "чорба", "бульон", "таратор", "крем супа"),
        Kind.SALAD to listOf("салата"),
        Kind.FISH to listOf("риба", "сьомга", "скумрия", "пъстърва", "ципура", "лаврак", "тон", "скариди", "миди"),
        Kind.MEAT to listOf("пиле", "пилешк", "свинск", "телешк", "агнешк", "кайма", "месо", "кюфте", "наденица", "бекон", "шунка", "пуешк"),
        Kind.DOUGH to listOf("пица", "хляб", "питка", "тесто", "пърленка", "мекици", "кифл", "погача", "брашно"),
        Kind.EGG to listOf("омлет", "яйца на очи", "бъркани яйца", "яйца по панагюрски", "мише гнездо"),
        Kind.VEG to listOf("карфиол", "броколи", "картоф", "тиквичк", "спанак", "патладжан", "чушк", "гъби", "печурк", "зеле", "моркови", "домат", "боб", "леща", "грах"),
    )

    val defaultCats = listOf("Закуски", "Супи", "Салати", "Основни", "Тестени", "Десерти")

    /** Отгатната категория, ако потребителят не е избрал – само от тези в списъка му. */
    fun guessCat(r: Recipe, cats: List<String>): String? {
        val t = r.title.lowercase()
        val want = when {
            listOf("закуска", "палачинк", "мекици", "попара", "омлет", "катми", "гофрет").any { t.contains(it) } -> "Закуски"
            else -> when (kind(r)) {
                Kind.SALAD -> "Салати"
                Kind.SOUP -> "Супи"
                Kind.DESSERT -> "Десерти"
                Kind.PIE, Kind.EGG -> "Закуски"
                Kind.DOUGH -> "Тестени"
                Kind.MEAT, Kind.FISH, Kind.VEG -> "Основни"
                Kind.OTHER -> null
            }
        }
        return want?.takeIf { it in cats }
    }

    fun kind(r: Recipe): Kind {
        val title = r.title.lowercase()
        rules.firstOrNull { (_, w) -> w.any { title.contains(it) } }?.let { return it.first }
        val ings = r.realIngredients.joinToString(" ") { it.name.lowercase() }
        rules.firstOrNull { (k, w) -> k != Kind.DOUGH && w.any { ings.contains(it) } }?.let { return it.first }
        if (ings.contains("брашно") || ings.contains("кори")) return Kind.DOUGH
        return Kind.OTHER
    }

    /** Иконка: по-конкретна от вида (картоф, карфиол, яйце…). */
    fun icon(r: Recipe): String {
        val t = r.title.lowercase()
        return when {
            t.contains("картоф") -> "potato"
            t.contains("карфиол") || t.contains("броколи") -> "broccoli"
            t.contains("гъби") || t.contains("печурк") -> "mushroom"
            t.contains("пица") -> "pizza"
            t.contains("хляб") || t.contains("питка") || t.contains("погача") -> "bread"
            else -> when (kind(r)) {
                Kind.PIE -> "pie"; Kind.DOUGH -> "bread"; Kind.VEG -> "carrot"; Kind.MEAT -> "drumstick"
                Kind.FISH -> "fish"; Kind.SOUP -> "soup"; Kind.SALAD -> "leaf"; Kind.DESSERT -> "cake"
                Kind.EGG -> "egg"; Kind.OTHER -> "pot"
            }
        }
    }

    /** Общо време в минути (сбор от редовете с време; при диапазон – горната граница). */
    fun minutes(r: Recipe): Int? {
        val lines = r.meta.filter { m -> Regex("""(мин|час|\d\s*ч(?![а-я.]))""", RegexOption.IGNORE_CASE).containsMatchIn(m.value) }
        if (lines.isEmpty()) return null
        lines.firstOrNull { it.key.contains("общо", true) }?.let { return toMin(it.value) }
        val sum = lines.mapNotNull { toMin(it.value) }.sum()
        return if (sum > 0) sum else null
    }

    private fun toMin(s: String): Int? {
        var total = 0; var found = false
        Regex("""(\d+)(?:\s*[–-]\s*(\d+))?\s*(?:час|часа|ч(?![а-я.]))""", RegexOption.IGNORE_CASE).findAll(s).forEach {
            total += (it.groupValues[2].ifEmpty { it.groupValues[1] }).toInt() * 60; found = true
        }
        Regex("""(\d+)(?:\s*[–-]\s*(\d+))?\s*мин""", RegexOption.IGNORE_CASE).findAll(s).forEach {
            total += (it.groupValues[2].ifEmpty { it.groupValues[1] }).toInt(); found = true
        }
        return if (found) total else null
    }

    /** Порции от „Порции: 4 порции“ или „за 6 души“. */
    fun portions(r: Recipe): Int? {
        r.meta.firstOrNull { it.key.contains("порци", true) || it.key.contains("брой", true) }?.let {
            Regex("""\d+""").find(it.value)?.value?.toIntOrNull()?.let { n -> if (n in 1..50) return n }
        }
        val all = (r.meta.map { it.key + " " + it.value } + r.intro).joinToString(" ")
        Regex("""(\d+)\s*(?:порции|души|човека)""").find(all)?.groupValues?.get(1)?.toIntOrNull()?.let { if (it in 1..50) return it }
        return null
    }

    /** Таймер в стъпка: „30 минути“, „4–5 минути“, „1 час“ → секунди (горната граница). */
    fun timerSeconds(text: String): Int? {
        Regex("""(\d+)(?:\s*[–-]\s*(\d+))?\s*(?:час|часа|ч(?![а-я.]))""", RegexOption.IGNORE_CASE).find(text)?.let {
            return (it.groupValues[2].ifEmpty { it.groupValues[1] }).toInt() * 3600
        }
        Regex("""(\d+)(?:\s*[–-]\s*(\d+))?\s*мин""", RegexOption.IGNORE_CASE).find(text)?.let {
            val m = (it.groupValues[2].ifEmpty { it.groupValues[1] }).toInt()
            return if (m in 1..600) m * 60 else null
        }
        return null
    }

    /** Ключове на продуктите (за „Какво да сготвя?“) – без сол, вода и подправки на вкус. */
    private val basics = setOf("сол", "вода", "черен пипер", "по желание", "захар на вкус")
    fun productKeys(r: Recipe): List<String> =
        r.realIngredients.map { Shopping.keyOf(it.name) }.filter { it.isNotEmpty() && it !in basics }.distinct()
}
