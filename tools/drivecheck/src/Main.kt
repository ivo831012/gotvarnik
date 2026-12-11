import bg.anastasov.gotvarnik.data.DriveDoc
import bg.anastasov.gotvarnik.data.RecipeParser
import java.io.File
import java.lang.management.ManagementFactory

/**
 * Тегли всички документи от списъка (id<TAB>doc|file) и ги чете като приложението.
 * Печата САМО бройки – без имена и съдържание.
 */
fun main(args: Array<String>) {
    val ids = File(args[0]).readLines().filter { it.isNotBlank() }.map { it.split('\t') }
    if (args.size > 1) DriveDoc.docsBase = args[1]
    val work = File("build/docs").apply { deleteRecursively(); mkdirs() }
    val mem = ManagementFactory.getMemoryMXBean()
    var ok = 0; var noIng = 0; var noSteps = 0; var files = 0
    var imgs = 0; var imgBytes = 0L; var maxImg = 0L; var urlImgs = 0; var maxText = 0; var withMeta = 0; var withCats = 0
    var maxMs = 0L; var totalMs = 0L; var peak = 0L; var docs = 0
    val fails = HashMap<String, Int>()
    for ((i, row) in ids.withIndex()) {
        val id = row[0]
        if (row.getOrElse(1) { "doc" } != "doc") { files++; continue }
        docs++
        val dir = File(work, "d$i")
        val t0 = System.nanoTime()
        try {
            val res = DriveDoc.fetch(id, dir)
            val ms = (System.nanoTime() - t0) / 1_000_000
            maxMs = maxOf(maxMs, ms); totalMs += ms
            val r = RecipeParser.parse(res.text, "x", "folder", id, "d:$id", 0)
            if (r.realIngredients.isNotEmpty() && r.steps.isNotEmpty()) ok++
            if (r.realIngredients.isEmpty()) noIng++
            if (r.steps.isEmpty()) noSteps++
            if (r.meta.isNotEmpty()) withMeta++
            if (r.meta.any { it.key.startsWith("Категори") }) withCats++
            maxText = maxOf(maxText, res.text.length)
            for (p in res.images) {
                if (p.startsWith("http")) { urlImgs++; continue }
                imgs++; val n = File(p).length(); imgBytes += n; maxImg = maxOf(maxImg, n)
            }
        } catch (e: Throwable) {
            val k = e.javaClass.simpleName + ": " + (e.message ?: "").take(60)
            fails[k] = (fails[k] ?: 0) + 1
        }
        dir.deleteRecursively()
        peak = maxOf(peak, mem.heapMemoryUsage.used)
        if ((i + 1) % 25 == 0) println("… ${i + 1} от ${ids.size}")
    }
    println("==== РЕЗУЛТАТ ====")
    println("документи: $docs, други файлове: $files")
    println("прочетени с продукти и стъпки: $ok; без продукти: $noIng; без стъпки: $noSteps; с детайли: $withMeta; с „Категории“: $withCats")
    println("грешки: ${fails.values.sum()} ${fails}")
    println("снимки (base64 → файл): $imgs, общо ${imgBytes / 1024 / 1024} MB, най-голяма ${maxImg / 1024} KB; снимки като адрес: $urlImgs")
    println("най-дълъг текст: $maxText знака; време: средно ${if (docs > 0) totalMs / docs else 0} ms, най-бавно $maxMs ms")
    println("памет (heap) най-много: ${peak / 1024 / 1024} MB при лимит ${Runtime.getRuntime().maxMemory() / 1024 / 1024} MB")
}
