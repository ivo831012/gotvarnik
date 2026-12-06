package bg.anastasov.gotvarnik.data

/** Приблизителни калории и белтъчини – по таблица на 100 г за често срещани продукти. */
object Nutrition {
    /** ключова дума → (ккал, белтъчини г, грама в 1 брой) */
    private data class F(val kcal: Int, val prot: Double, val piece: Int = 0)

    private val table: List<Pair<List<String>, F>> = listOf(
        listOf("кори за баница", "кори") to F(290, 8.0, 25),
        listOf("брашно") to F(350, 10.0),
        listOf("ориз") to F(350, 7.0),
        listOf("макарони", "спагети", "паста", "фиде") to F(355, 12.0),
        listOf("хляб", "филийк") to F(260, 9.0, 30),
        listOf("галета") to F(395, 13.0),
        listOf("овесени ядки", "овес") to F(375, 13.0),
        listOf("захар") to F(400, 0.0),
        listOf("мед") to F(305, 0.3),
        listOf("шоколад", "какао") to F(540, 6.0),
        listOf("яйца", "яйце", "жълтъ", "белтъ") to F(145, 12.5, 55),
        listOf("кисело мляко") to F(60, 3.5),
        listOf("прясно мляко", "мляко") to F(60, 3.3),
        listOf("сметана", "заквасена") to F(300, 2.5),
        listOf("извара") to F(110, 15.0),
        listOf("крема сирене", "крема сирен") to F(320, 6.0),
        listOf("кашкавал", "моцарела", "пармезан", "гауда", "чедър") to F(360, 26.0),
        listOf("сирене", "фета") to F(260, 17.0),
        listOf("масло") to F(735, 0.7),
        listOf("олио", "зехтин") to F(890, 0.0),
        listOf("свинск", "свинско") to F(240, 19.0),
        listOf("телешк", "говежд") to F(200, 26.0),
        listOf("агнешк") to F(280, 17.0),
        listOf("пилешки гърди", "пилешко филе") to F(115, 23.0),
        listOf("пиле", "пилешк", "бутче", "крилца") to F(190, 18.0, 150),
        listOf("пуешк") to F(140, 22.0),
        listOf("кайма") to F(250, 18.0),
        listOf("бекон") to F(450, 13.0),
        listOf("шунка") to F(130, 17.0),
        listOf("наденица", "кренвирш", "луканк") to F(300, 13.0, 50),
        listOf("сьомга") to F(205, 20.0),
        listOf("скумрия") to F(200, 18.0),
        listOf("риба", "пъстърва", "ципура", "лаврак", "хек") to F(120, 19.0),
        listOf("риба тон", "тон") to F(130, 26.0),
        listOf("скариди") to F(100, 20.0),
        listOf("картоф") to F(77, 2.0, 170),
        listOf("сладък картоф") to F(86, 1.6, 200),
        listOf("карфиол") to F(25, 1.9, 700),
        listOf("броколи") to F(34, 2.8, 400),
        listOf("моркови", "морков") to F(41, 0.9, 80),
        listOf("кромид", "лук") to F(40, 1.1, 110),
        listOf("пресен лук", "зелен лук") to F(32, 1.8, 15),
        listOf("чесън", "скилидк") to F(149, 6.4, 5),
        listOf("домат") to F(18, 0.9, 150),
        listOf("краставиц") to F(15, 0.7, 250),
        listOf("чушк", "пипер") to F(26, 1.0, 120),
        listOf("тиквичк") to F(17, 1.2, 250),
        listOf("тиква") to F(26, 1.0),
        listOf("патладжан") to F(25, 1.0, 300),
        listOf("спанак", "лапад") to F(23, 2.9),
        listOf("зеле") to F(25, 1.3, 1200),
        listOf("гъби", "печурк") to F(22, 3.1),
        listOf("грах") to F(81, 5.4),
        listOf("боб", "фасул") to F(330, 21.0),
        listOf("леща") to F(350, 25.0),
        listOf("нахут") to F(360, 19.0),
        listOf("царевица") to F(86, 3.3),
        listOf("маслини") to F(115, 0.8, 4),
        listOf("ябълк") to F(52, 0.3, 180),
        listOf("банан") to F(89, 1.1, 120),
        listOf("лимон") to F(29, 1.1, 100),
        listOf("ягоди", "малини", "боровинки") to F(35, 0.8),
        listOf("орехи", "бадеми", "лешници", "ядки") to F(640, 16.0),
        listOf("стафиди") to F(300, 3.0),
        listOf("бульон") to F(10, 1.0),
        listOf("доматено пюре", "доматен сос", "пасата") to F(35, 1.5),
        listOf("кетчуп") to F(110, 1.5),
        listOf("майонеза") to F(680, 1.0),
        listOf("мая") to F(100, 13.0, 0),
    )

    /** Грамове в единица. */
    private fun unitGrams(unit: String, f: F): Double? {
        val u = unit.lowercase().trim().trimEnd('.')
        return when {
            u.isEmpty() -> if (f.piece > 0) f.piece.toDouble() else null
            u == "г" || u == "гр" || u.startsWith("грам") -> 1.0
            u == "кг" || u.startsWith("килогр") -> 1000.0
            u == "мл" -> 1.0
            u == "л" || u.startsWith("литр") || u.startsWith("литър") -> 1000.0
            u.startsWith("с.л") || u.startsWith("с. л") || u.startsWith("супен") -> 15.0
            u.startsWith("ч.л") || u.startsWith("ч. л") || u.startsWith("чаена лъж") || u.startsWith("чаени лъж") || u.startsWith("лъжич") -> 5.0
            u.startsWith("ч.ч") || u.startsWith("чаена ч") || u.startsWith("чаени ч") || u.startsWith("чаш") -> 200.0
            u.startsWith("щипк") -> 0.5
            u.startsWith("бр") || u.startsWith("глав") || u.startsWith("скилидк") || u.startsWith("стр") -> if (f.piece > 0) f.piece.toDouble() else null
            u.startsWith("пакет") -> 400.0
            u.startsWith("кофичк") -> 400.0
            u.startsWith("кутия") || u.startsWith("консерв") -> 400.0
            u.startsWith("връзк") -> 50.0
            else -> if (f.piece > 0 && u.split(' ').size <= 2) f.piece.toDouble() else null
        }
    }

    private val qtyRx = Regex("""^(?:около\s+|~\s*)?(\d+\s+\d+/\d+|\d+(?:[.,]\d+)?(?:/\d+)?|½|¼|¾|⅓|⅔)(?:\s*[–-]\s*(\d+(?:[.,]\d+)?))?\s*([^\d(,;]*)""", RegexOption.IGNORE_CASE)

    data class Result(val kcal: Int, val protein: Int, val known: Int, val total: Int)

    fun of(r: Recipe): Result {
        var kcal = 0.0; var prot = 0.0; var known = 0; var total = 0
        for (ing in r.realIngredients) {
            val name = ing.name.lowercase()
            if (name.startsWith("сол") || name.startsWith("вода") || name.contains("по желание")) continue
            total++
            val f = table.firstOrNull { (keys, _) -> keys.any { name.contains(it) } }?.second ?: continue
            val q = Qty.main(ing.qty)
            val m = qtyRx.find(q.trim()) ?: continue
            val lo = Qty.parseNum(m.groupValues[1]) ?: continue
            val hi = m.groupValues[2].takeIf { it.isNotEmpty() }?.let { Qty.parseNum(it) } ?: lo
            val g = unitGrams(m.groupValues[3].trim(), f) ?: continue
            val grams = (lo + hi) / 2 * g
            kcal += grams * f.kcal / 100; prot += grams * f.prot / 100; known++
        }
        return Result(kcal.toInt(), prot.toInt(), known, total)
    }
}
