package bg.anastasov.gotvarnik.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

data class ShopItem(
    val key: String,
    val name: String,
    val qty: String,
    val from: List<String>,
)

/** Количества: мащабиране (×2) и сумиране на еднакви продукти. */
object Qty {
    private const val NUM = """(\d+\s+\d+/\d+|\d+(?:[.,]\d+)?(?:/\d+)?|½|¼|¾|⅓|⅔)"""
    private val numRx = Regex(NUM)
    private val rangeRx = Regex("""^(?:около\s+|~\s*|към\s+)?$NUM(?:\s*[–-]\s*$NUM)?\s*(.*)$""", RegexOption.IGNORE_CASE)

    fun parseNum(s: String): Double? {
        when (s) {
            "½" -> return 0.5; "¼" -> return 0.25; "¾" -> return 0.75; "⅓" -> return 1.0 / 3; "⅔" -> return 2.0 / 3
        }
        val mixed = Regex("""^(\d+)\s+(\d+/\d+)$""").matchEntire(s.trim())
        if (mixed != null) return (mixed.groupValues[1].toDouble()) + (parseNum(mixed.groupValues[2]) ?: return null)
        if (s.contains('/')) {
            val (a, b) = s.split('/')
            val bb = b.toDoubleOrNull() ?: return null
            if (bb == 0.0) return null
            val aa = a.replace(',', '.').toDoubleOrNull() ?: return null
            return aa / bb
        }
        return s.replace(',', '.').toDoubleOrNull()
    }

    fun fmt(v: Double): String {
        val whole = floor(v + 1e-9).toLong()
        val frac = v - whole
        val fr = when {
            abs(frac) < 0.02 -> ""
            abs(frac - 0.5) < 0.02 -> "½"
            abs(frac - 0.25) < 0.02 -> "¼"
            abs(frac - 0.75) < 0.02 -> "¾"
            abs(frac - 1.0 / 3) < 0.02 -> "⅓"
            abs(frac - 2.0 / 3) < 0.02 -> "⅔"
            else -> null
        }
        if (fr == null) {
            val r = (v * 10).roundToLong() / 10.0
            return if (r == floor(r)) r.toLong().toString() else String.format(Locale.US, "%.1f", r).replace('.', ',')
        }
        return if (whole == 0L && fr.isNotEmpty()) fr else "$whole$fr"
    }

    /** Основната част на количеството, без бележките в скоби. */
    fun main(q: String): String = q.substringBefore('(').trim().trimEnd(',', ';').trim()

    fun scale(q: String, k: Int): String = scale(q, k.toDouble())

    fun scale(q: String, k: Double): String {
        if (abs(k - 1.0) < 1e-9) return q
        return numRx.replace(q) { m -> parseNum(m.value)?.let { fmt(it * k) } ?: m.value }
    }

    private fun unitKey(u: String): String {
        val x = u.lowercase().trim().trimEnd('.')
        return when (x) {
            "бр", "броя", "брой" -> "бр."
            "г", "гр", "грама" -> "г"
            "кг", "килограма" -> "кг"
            "мл" -> "мл"
            "л", "литра", "литър" -> "л"
            "с.л", "с. л", "супени лъжици", "супена лъжица" -> "с.л."
            "ч.л", "ч. л", "чаени лъжички", "чаена лъжичка" -> "ч.л."
            else -> x
        }
    }

    private data class P(val lo: Double, val hi: Double, val unit: String, val unitShown: String)

    private fun parse(q: String): P? {
        val m = rangeRx.matchEntire(q.trim()) ?: return null
        val lo = parseNum(m.groupValues[1]) ?: return null
        val hi = m.groupValues[2].takeIf { it.isNotEmpty() }?.let { parseNum(it) ?: return null } ?: lo
        val unit = m.groupValues[3].trim()
        if (unit.length > 24) return null
        return P(lo, hi, unitKey(unit), unit)
    }

    /** Сумира списък от количества за един и същ продукт. */
    fun sum(parts: List<String>): String {
        val clean = parts.map { it.trim() }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return ""
        val byUnit = LinkedHashMap<String, P>()
        val other = LinkedHashSet<String>()
        for (q in clean) {
            val p = parse(q)
            if (p == null) { other += q; continue }
            val prev = byUnit[p.unit]
            byUnit[p.unit] = if (prev == null) p else prev.copy(lo = prev.lo + p.lo, hi = prev.hi + p.hi)
        }
        val nums = byUnit.values.map { p ->
            val n = if (abs(p.hi - p.lo) < 1e-9) fmt(p.lo) else "${fmt(p.lo)}–${fmt(p.hi)}"
            if (p.unitShown.isEmpty()) n else "$n ${p.unitShown}"
        }
        return (nums + other).joinToString(" + ")
    }
}

object Shopping {
    fun keyOf(name: String): String =
        name.lowercase().replace(Regex("""\(.*?\)"""), "").replace(Regex("""[^\p{L}\p{N} ]"""), " ")
            .replace(Regex("""\s+"""), " ").trim()

    fun build(recipes: List<Recipe>, selection: Map<String, Int>): List<ShopItem> {
        data class Acc(val name: String, val parts: MutableList<String>, val from: LinkedHashSet<String>)
        val acc = LinkedHashMap<String, Acc>()
        for ((rid, k) in selection) {
            val r = recipes.firstOrNull { it.id == rid } ?: continue
            for (ing in r.realIngredients) {
                val key = keyOf(ing.name)
                if (key.isEmpty()) continue
                val a = acc.getOrPut(key) { Acc(ing.name.replace(Regex("""\s*\(.*?\)"""), "").trim(), mutableListOf(), LinkedHashSet()) }
                val main = Qty.main(ing.qty)
                if (main.isNotEmpty()) a.parts += Qty.scale(main, k)
                a.from += r.title
            }
        }
        return acc.map { (key, a) -> ShopItem(key, a.name, Qty.sum(a.parts), a.from.toList()) }
    }

    /** Всичко за купуване: от рецептите + ръчно добавените („x:хляб“). */
    fun full(recipes: List<Recipe>, shop: ShopState): List<ShopItem> =
        build(recipes, shop.selection) + shop.extra.map { ShopItem("x:$it", it, "", emptyList()) }
}
