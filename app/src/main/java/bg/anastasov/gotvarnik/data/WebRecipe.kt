package bg.anastasov.gotvarnik.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Рецепта от уеб страница: първо schema.org/Recipe (JSON-LD), иначе текстът на страницата. */
object WebRecipe {
    private val urlRx = Regex("""https?://[^\s"'<>]+""")

    fun urlIn(text: String): String? = urlRx.find(text)?.value?.trimEnd('.', ',', ')')

    fun fetch(url: String): String {
        var u = URL(url); var hops = 0
        while (true) {
            val c = u.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15000; c.readTimeout = 20000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130 Mobile Safari/537.36")
            c.setRequestProperty("Accept-Language", "bg,en;q=0.7")
            val code = c.responseCode
            if (code in 300..399 && hops++ < 6) { u = URL(u, c.getHeaderField("Location")); continue }
            if (code != 200) throw ImportException("Страницата не се отвори (код $code).")
            val bytes = c.inputStream.use { it.readBytes() }
            val cs = Regex("""charset=([\w-]+)""").find(c.contentType ?: "")?.groupValues?.get(1)
                ?: Regex("""<meta[^>]+charset=["']?([\w-]+)""", RegexOption.IGNORE_CASE).find(String(bytes, Charsets.ISO_8859_1).take(4000))?.groupValues?.get(1)
                ?: "UTF-8"
            return String(bytes, runCatching { charset(cs) }.getOrDefault(Charsets.UTF_8))
        }
    }

    fun parse(html: String, url: String, id: String, now: Long): Recipe {
        fromJsonLd(html, url, id, now)?.let { return it }
        val title = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)
            ?.groupValues?.get(1)?.let { decode(it) }?.substringBefore(" | ")?.substringBefore(" - ")?.trim() ?: ""
        val h1 = Regex("""<h1[^>]*>(.*?)</h1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)
            ?.groupValues?.get(1)?.let { decode(it.replace(Regex("<[^>]+>"), "")).trim() }?.takeIf { it.isNotEmpty() }
        fromMicrodata(html, h1 ?: title, url, id, now)?.let { return it }
        val full = htmlToText(html, marks = true)
        var r = RecipeParser.parse(recipePart(full), h1 ?: title, "manual", url, id, now)
        if (r.ingredients.size < 2 || r.steps.isEmpty()) r = RecipeParser.parse(recipePart(full, useMarks = false), h1 ?: title, "manual", url, id, now)
        if (r.ingredients.isEmpty() && r.steps.isEmpty()) throw ImportException("Не открих рецепта на тази страница.")
        return r.copy(
            title = h1 ?: r.title,
            intro = emptyList(),
            ingredients = r.ingredients.map { if (!it.isGroup && it.qty.isEmpty()) splitIngredient(it.name) else it },
            notes = r.notes.take(6),
            meta = r.meta.filter { it.key.length <= 20 && it.value.length <= 40 }.take(6),
        )
    }

    // ---------- Microdata (itemprop) ----------
    private fun fromMicrodata(html: String, title: String, url: String, id: String, now: Long): Recipe? {
        fun items(prop: String) = Regex("""<(\w+)[^>]*itemprop=["'](?:$prop)["'][^>]*>(.*?)</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(html).map { it.groupValues[2] }.toList()
        val ings = items("recipeIngredient|ingredients").map { decode(it.replace(Regex("<[^>]+>"), " ")).replace(Regex("""\s+"""), " ").trim() }.filter { it.isNotEmpty() }
        if (ings.size < 2) return null
        val steps = items("recipeInstructions").flatMap { htmlToText(it).lines() }
            .map { it.removePrefix("* ").trim() }.filter { it.length > 2 }
            .map { Step("", it.replace(Regex("""^\d{1,2}[.)]\s*"""), "")) }
        return Recipe(
            id = id, title = title.ifBlank { "Рецепта" }, meta = listOf(Meta("Източник", hostOf(url))), intro = emptyList(),
            ingredients = ings.map { splitIngredient(it) }, steps = steps, notes = emptyList(),
            source = "manual", sourceId = url, addedAt = now,
        )
    }

    private fun hostOf(url: String) = url.substringAfter("://").substringBefore('/').removePrefix("www.")

    private const val STOP = "@@КРАЙ@@"

    /** Заглавия, след които на сайтовете идват коментари, реклами и други рецепти. */
    private val stopRx = Regex(
        """^(коментар|добави коментар|напиши коментар|остави коментар|мнения|отзиви|подобни рецепти|още рецепти|още от|свързани|вижте още|виж още|прочетете още|може да харесате|може да ви хареса|последни рецепти|популярни|най-четени|сподели|споделете|оцен|абонирай|етикети|тагове|категории|comments?|leave a (reply|comment)|related|you may also like|more recipes|share this|reviews?)""",
        RegexOption.IGNORE_CASE,
    )
    private val ingHeadRx = Regex("""^(необходими продукти|продукти|съставки|необходимо|ще ви трябва|ingredients)(?![\p{L}])""", RegexOption.IGNORE_CASE)

    /** Оставя само частта от „Продукти“ до първия коментар / „Подобни рецепти“. */
    fun recipePart(text: String, useMarks: Boolean = true): String {
        val lines = text.lines()
        val start = lines.indexOfFirst { val b = it.removePrefix("* ").trim().trimEnd(':'); b.length <= 40 && ingHeadRx.containsMatchIn(b) }
        val from = if (start >= 0) start else 0
        var end = lines.size
        for (i in from + 1 until lines.size) {
            val l = lines[i].removePrefix("* ").trim()
            if ((useMarks && l == STOP) || (l.length <= 40 && stopRx.containsMatchIn(l))) { end = i; break }
        }
        return lines.subList(from, end).filter { it != STOP }.joinToString("\n")
    }

    // ---------- JSON-LD ----------
    private fun fromJsonLd(html: String, url: String, id: String, now: Long): Recipe? {
        val blocks = Regex("""<script[^>]+application/ld\+json[^>]*>(.*?)</script>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(html).map { it.groupValues[1].trim() }
        for (b in blocks) {
            val any = runCatching { if (b.startsWith("[")) JSONArray(b) else JSONObject(b) }.getOrNull() ?: continue
            val rec = findRecipe(any) ?: continue
            return toRecipe(rec, url, id, now)
        }
        return null
    }

    private fun isRecipe(o: JSONObject): Boolean {
        val t = o.opt("@type")
        return when (t) {
            is String -> t.equals("Recipe", true)
            is JSONArray -> (0 until t.length()).any { t.optString(it).equals("Recipe", true) }
            else -> false
        }
    }

    private fun findRecipe(x: Any?): JSONObject? = when (x) {
        is JSONObject -> if (isRecipe(x)) x else findRecipe(x.opt("@graph")) ?: findRecipe(x.opt("mainEntity"))
        is JSONArray -> (0 until x.length()).firstNotNullOfOrNull { findRecipe(x.opt(it)) }
        else -> null
    }

    private fun strs(x: Any?): List<String> = when (x) {
        null -> emptyList()
        is String -> listOf(x)
        is JSONArray -> (0 until x.length()).flatMap { strs(x.opt(it)) }
        is JSONObject -> listOfNotNull(x.optString("text").ifEmpty { x.optString("name") }.ifEmpty { null })
        else -> listOf(x.toString())
    }

    private fun steps(x: Any?): List<Step> = when (x) {
        null -> emptyList()
        is String -> htmlToText(x).split('\n').map { it.trim().replace(Regex("""^\d+[.)]\s*"""), "") }.filter { it.isNotEmpty() }.map { Step("", it) }
        is JSONArray -> (0 until x.length()).flatMap { steps(x.opt(it)) }
        is JSONObject -> when {
            x.optString("@type").equals("HowToSection", true) -> {
                val inner = steps(x.opt("itemListElement"))
                val name = decode(x.optString("name"))
                if (name.isNotEmpty() && inner.isNotEmpty()) listOf(inner[0].copy(title = name)) + inner.drop(1) else inner
            }
            else -> {
                val t = decode(htmlToText(x.optString("text").ifEmpty { x.optString("description") }))
                val n = decode(x.optString("name"))
                if (t.isEmpty()) emptyList() else listOf(Step(if (n.isNotEmpty() && !t.startsWith(n.take(20))) n else "", t))
            }
        }
        else -> emptyList()
    }

    /** ISO 8601 „PT1H20M“ → „1 ч 20 мин“. */
    fun isoDur(s: String): String? {
        val m = Regex("""P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?""").matchEntire(s.trim()) ?: return null
        val h = (m.groupValues[1].toIntOrNull() ?: 0) * 24 + (m.groupValues[2].toIntOrNull() ?: 0)
        val mi = m.groupValues[3].toIntOrNull() ?: 0
        if (h == 0 && mi == 0) return null
        return when { h > 0 && mi > 0 -> "$h ч $mi мин"; h > 0 -> "$h ч"; else -> "$mi мин" }
    }

    private fun toRecipe(o: JSONObject, url: String, id: String, now: Long): Recipe {
        val ings = strs(o.opt("recipeIngredient")).ifEmpty { strs(o.opt("ingredients")) }
            .map { decode(htmlToText(it)).trim() }.filter { it.isNotEmpty() }.map { splitIngredient(it) }
        val meta = mutableListOf<Meta>()
        isoDur(o.optString("prepTime"))?.let { meta += Meta("Подготовка", it) }
        isoDur(o.optString("cookTime"))?.let { meta += Meta("Готвене", it) }
        isoDur(o.optString("totalTime"))?.let { meta += Meta("Общо време", it) }
        strs(o.opt("recipeYield")).firstOrNull()?.let { y ->
            val n = Regex("""\d+""").find(y)?.value
            if (n != null) meta += Meta("Порции", "$n порции")
        }
        val desc = decode(htmlToText(o.optString("description"))).trim()
        val host = runCatching { URL(url).host.removePrefix("www.") }.getOrDefault("")
        return Recipe(
            id = id, title = decode(o.optString("name")).trim().ifEmpty { "Рецепта" }, meta = meta,
            intro = listOfNotNull(desc.takeIf { it.isNotEmpty() }?.take(400)),
            ingredients = ings, steps = steps(o.opt("recipeInstructions")),
            notes = listOfNotNull(host.takeIf { it.isNotEmpty() }?.let { "Източник: $it" }),
            source = "manual", sourceId = url, addedAt = now,
        )
    }

    /** „200 г брашно“ → (брашно, 200 г); „Брашно - 200 г“ → (Брашно, 200 г). */
    fun splitIngredient(s: String): Ingredient {
        Regex("""^(.+?)\s*[-–—:]\s*(\d.*|½.*|¼.*|¾.*|на вкус.*|по вкус.*)$""").matchEntire(s)?.let { return Ingredient(it.groupValues[1].trim(), it.groupValues[2].trim()) }
        Regex("""^((?:\d+\s+\d+/\d+|\d+(?:[.,]\d+)?(?:/\d+)?|½|¼|¾)(?:\s*[-–]\s*\d+(?:[.,]\d+)?)?\s*(?:кг|гр\.?|г\.?|мл\.?|л\.?|бр\.?|броя|брой|пак\.?|пакетче|пакетчета|с\.\s?л\.?|ч\.\s?л\.?|ч\.ч\.?|супени лъжици|супена лъжица|чаени лъжички|чаена лъжичка|чаени чаши|чаена чаша|чаша|щипка|глава|глави|скилидки|скилидка|пакет|пакета|връзка|стрък|стръка|кутия|кофичка|кофички)?\.?)\s+(.+)$""", RegexOption.IGNORE_CASE)
            .matchEntire(s)?.let { return Ingredient(it.groupValues[2].trim().replaceFirstChar { c -> c.uppercase() }, it.groupValues[1].trim()) }
        return Ingredient(s, "")
    }

    // ---------- HTML → текст ----------
    fun htmlToText(html: String, marks: Boolean = false): String {
        var s = html
        s = s.replace(Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL), " ")
        s = s.replace(Regex("""<(script|style|noscript|svg|nav|footer|header|aside|form|iframe|button|select)[^>]*>.*?</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
        if (marks) s = s.replace(
            Regex("""<\w+[^>]*\b(?:id|class)=["'][^"']*(?:comment|disqus|respond|related|similar|newsletter|subscribe)[^"']*["'][^>]*>""", RegexOption.IGNORE_CASE),
            "\n$STOP\n",
        )
        s = s.replace(Regex("""<li[^>]*>""", RegexOption.IGNORE_CASE), "\n* ")
        s = s.replace(Regex("""<(br|/p|/div|/h\d|h\d[^>]*|/li|/tr|/section|/article)\s*/?>""", RegexOption.IGNORE_CASE), "\n")
        s = s.replace(Regex("""<[^>]+>"""), " ")
        s = decode(s)
        return s.lines().map { it.replace(Regex("""[ \t\u00a0]+"""), " ").trim() }.filter { it.isNotEmpty() }.joinToString("\n")
    }

    fun decode(s: String): String = s
        .replace(Regex("""&#(\d+);""")) { it.groupValues[1].toIntOrNull()?.let { c -> String(Character.toChars(c)) } ?: "" }
        .replace(Regex("""&#x([0-9a-fA-F]+);""")) { it.groupValues[1].toIntOrNull(16)?.let { c -> String(Character.toChars(c)) } ?: "" }
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&bdquo;", "„").replace("&ldquo;", "“").replace("&rdquo;", "”")
        .replace("&ndash;", "–").replace("&mdash;", "—").replace("&deg;", "°").replace("&frac12;", "½")
}
