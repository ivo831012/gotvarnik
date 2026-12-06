package bg.anastasov.gotvarnik.data

/**
 * Разчита рецепта от текст (Markdown от Google Docs, обикновен текст, PDF или Word).
 * Очаква свободен формат: заглавие, редове „Ключ: стойност“, секция с продукти и
 * секция с начин на приготвяне. Работи и без заглавия на секциите, доколкото може.
 */
object RecipeParser {

    private enum class Sec { HEAD, ING, STEPS, NOTES }

    private val ingWords = listOf("продукти", "съставки", "необходими", "необходимо", "ще ви трябва", "ще ти трябва", "трябва ти")
    private val stepWords = listOf("приготвяне", "начин на", "стъпки", "изпълнение", "приготвя", "рецепта:")
    private val noteWords = listOf("бележк", "съвет", "сервиран", "забележк", "съхранение", "вариации")

    private val bulletRx = Regex("""^(?:[-*•●▪◦·–—+]|\d{1,2}[.)]|\(\d{1,2}\))\s*""")
    private val numRx = Regex("""^(?:\d{1,2}[.)]|\(\d{1,2}\))\s*""")

    fun parse(raw: String, fallbackTitle: String, source: String, sourceId: String, id: String, addedAt: Long): Recipe {
        val lines = raw.replace("\r", "").replace(' ', ' ').replace("﻿", "")
            .split('\n')
            .map { cleanInline(it) }

        var title = ""
        val meta = mutableListOf<Meta>()
        val intro = mutableListOf<String>()
        val ingredients = mutableListOf<Ingredient>()
        val steps = mutableListOf<Step>()
        val notes = mutableListOf<String>()

        var sec = Sec.HEAD
        // Сурови редове за стъпките – обработват се накрая, за да се слепят пренесените редове.
        val stepRaw = mutableListOf<Pair<Boolean, String>>()

        for (l0 in lines) {
            var l = l0.trim()
            if (l.isEmpty()) continue
            val isHeading = l.startsWith("#")
            if (isHeading) l = l.trimStart('#').trim()
            if (l.isEmpty()) continue
            if (Regex("""^[-_=*]{3,}$""").matches(l)) continue

            val bare = l.replace(bulletRx, "").trim().trimEnd(':').trim()
            val low = bare.lowercase()
            val shortLine = bare.length <= 40
            val looksHeader = isHeading || (shortLine && !l.contains(": ") && !bulletRx.containsMatchIn(l.take(3)))

            if (looksHeader && shortLine) {
                when {
                    ingWords.any { low.contains(it) } -> { sec = Sec.ING; continue }
                    stepWords.any { low.contains(it) } -> { sec = Sec.STEPS; continue }
                    noteWords.any { low.contains(it) } -> { sec = Sec.NOTES; continue }
                }
            }

            if (title.isEmpty() && sec == Sec.HEAD && (isHeading || !l.contains(':'))) {
                title = bare; continue
            }

            when (sec) {
                Sec.HEAD -> {
                    val kv = splitKv(bare)
                    if (kv != null && kv.first.length <= 32) meta += Meta(kv.first, kv.second) else intro += bare
                }
                Sec.ING -> {
                    val groupLine = isHeading || (l.endsWith(":") && l.count { it == ':' } == 1 && bare.length <= 40)
                    ingredients += if (groupLine) Ingredient(bare, "", isGroup = true) else ingredientOf(bare)
                }
                Sec.STEPS -> {
                    if (isHeading) stepRaw += true to bare
                    else stepRaw += numRx.containsMatchIn(l) to bare
                }
                Sec.NOTES -> notes += bare
            }
        }

        // Стъпки: ако има номерирани редове, неномерираните се лепят към предишната стъпка.
        val anyNumbered = stepRaw.any { it.first }
        val merged = mutableListOf<String>()
        for ((numbered, text) in stepRaw) {
            if (anyNumbered && !numbered && merged.isNotEmpty()) merged[merged.size - 1] = merged.last() + " " + text
            else merged += text
        }
        merged.forEach { steps += stepOf(it) }

        // Нищо не е разпознато – целият текст става бележка, за да не се загуби.
        if (ingredients.isEmpty() && steps.isEmpty() && notes.isEmpty() && intro.isNotEmpty()) {
            notes += intro; intro.clear()
        }

        return Recipe(
            id = id,
            title = title.ifBlank { fallbackTitle }.ifBlank { "Рецепта" },
            meta = meta, intro = intro, ingredients = ingredients, steps = steps, notes = notes,
            source = source, sourceId = sourceId, addedAt = addedAt,
        )
    }

    /** Текст за ръчна редакция – после се чете обратно с parse(). */
    fun editText(r: Recipe): String = buildString {
        appendLine("# " + r.title)
        r.meta.forEach { appendLine("${it.key}: ${it.value}") }
        r.intro.forEach { appendLine(it) }
        appendLine(); appendLine("## Продукти")
        r.ingredients.forEach {
            if (it.isGroup) appendLine("## " + it.name)
            else appendLine("- " + it.name + if (it.qty.isNotEmpty()) " – ${it.qty}" else "")
        }
        appendLine(); appendLine("## Приготвяне")
        r.steps.forEachIndexed { i, st -> appendLine("${i + 1}. " + (if (st.title.isNotEmpty()) st.title + ": " else "") + st.text) }
        if (r.notes.isNotEmpty()) {
            appendLine(); appendLine("## Бележки")
            r.notes.forEach { appendLine(it) }
        }
    }

    /** Маха Markdown: удебеляване, курсив, екраниране, връзки. */
    fun cleanInline(s: String): String {
        var t = s
        t = t.replace("**", "").replace("__", "")
        t = t.replace(Regex("""\\([\\`*_{}\[\]()#+\-.!>~|])"""), "$1")
        t = t.replace(Regex("""\[([^\]]+)]\([^)]*\)"""), "$1")
        t = t.replace(Regex("""(^|\s)\*(\S[^*]*\S|\S)\*(?=\s|$|[.,;:])"""), "$1$2")
        return t.trimEnd()
    }

    private fun splitKv(s: String): Pair<String, String>? {
        val i = s.indexOf(':')
        if (i <= 0 || i == s.length - 1) return null
        val k = s.substring(0, i).trim(); val v = s.substring(i + 1).trim()
        if (k.isEmpty() || v.isEmpty()) return null
        return k to v
    }

    fun ingredientOf(s: String): Ingredient {
        splitKv(s)?.let { (k, v) -> if (k.length <= 60) return Ingredient(k, v) }
        for (sep in listOf(" – ", " — ", " - ")) {
            val i = s.indexOf(sep)
            if (i > 0) return Ingredient(s.substring(0, i).trim(), s.substring(i + sep.length).trim())
        }
        // „200 г брашно“ → количество отпред
        val m = Regex("""^(\d+(?:[.,/]\d+)?(?:\s*[–-]\s*\d+(?:[.,/]\d+)?)?\s*(?:г|гр|кг|мл|л|бр\.?|броя|с\.л\.|ч\.л\.|ч\.ч\.|чаши?|щипка|скилидк[аи])\.?)\s+(.+)$""", RegexOption.IGNORE_CASE).find(s)
        if (m != null) return Ingredient(m.groupValues[2].trim(), m.groupValues[1].trim())
        return Ingredient(s, "")
    }

    private fun stepOf(s: String): Step {
        val i = s.indexOf(':')
        if (i in 2..60 && i < s.length - 1) {
            val head = s.substring(0, i).trim()
            if (head.split(' ').size <= 7) return Step(head, s.substring(i + 1).trim())
        }
        return Step("", s)
    }
}
