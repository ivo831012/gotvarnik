package bg.anastasov.gotvarnik.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import bg.anastasov.gotvarnik.data.ImportException
import bg.anastasov.gotvarnik.data.Importer
import bg.anastasov.gotvarnik.data.Recipe
import bg.anastasov.gotvarnik.data.RecipeParser
import bg.anastasov.gotvarnik.data.Settings
import bg.anastasov.gotvarnik.data.ShopState
import bg.anastasov.gotvarnik.data.Shopping
import bg.anastasov.gotvarnik.data.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface Screen {
    data object Home : Screen
    data object Shop : Screen
    data object Prefs : Screen
    data class Detail(val id: String) : Screen
    data class Cook(val id: String) : Screen
    data object Onboard : Screen
}

class AppModel(private val ctx: Context, private val scope: CoroutineScope) {
    private val store = Store(ctx)

    var recipes by mutableStateOf<List<Recipe>>(emptyList()); private set
    var settings by mutableStateOf(Settings()); private set
    var shop by mutableStateOf(ShopState()); private set

    val stack = mutableStateListOf<Screen>(Screen.Home)
    val screen: Screen get() = stack.last()
    /** +1 – напред, -1 – назад (за посоката на анимацията) */
    var direction by mutableStateOf(1)

    var busy by mutableStateOf(false); private set
    var busyText by mutableStateOf(""); private set
    var toast by mutableStateOf<String?>(null); private set
    var error by mutableStateOf<String?>(null)
    private var toastJob: Job? = null

    init {
        recipes = store.loadRecipes()
        val (s, sh) = store.loadState()
        settings = s; shop = sh
        if (!s.onboarded && recipes.isEmpty()) stack[0] = Screen.Onboard
    }

    // ---------- навигация ----------
    fun go(s: Screen) { direction = 1; stack.add(s) }
    fun tab(s: Screen) {
        direction = if (tabIndex(s) >= tabIndex(screen)) 1 else -1
        stack.clear(); stack.add(s)
    }
    fun back(): Boolean {
        if (stack.size <= 1) {
            if (screen != Screen.Home && screen != Screen.Onboard) { direction = -1; stack[0] = Screen.Home; return true }
            return false
        }
        direction = -1; stack.removeAt(stack.lastIndex); return true
    }
    private fun tabIndex(s: Screen) = when (s) { Screen.Home -> 0; Screen.Shop -> 1; Screen.Prefs -> 2; else -> 0 }

    fun showToast(msg: String) {
        toastJob?.cancel()
        toast = msg
        toastJob = scope.launch { delay(2200); toast = null }
    }

    // ---------- запис ----------
    private fun persist() {
        val r = recipes; val s = settings; val sh = shop
        scope.launch(Dispatchers.IO) { store.saveRecipes(r); store.saveState(s, sh) }
    }

    fun updateSettings(f: (Settings) -> Settings) { settings = f(settings); persist() }

    fun finishOnboarding() {
        updateSettings { it.copy(onboarded = true) }
        direction = 1; stack.clear(); stack.add(Screen.Home)
    }

    fun recipe(id: String) = recipes.firstOrNull { it.id == id }

    // ---------- пазаруване ----------
    fun inShop(id: String) = shop.selection.containsKey(id)

    fun toggleShop(r: Recipe) {
        shop = if (inShop(r.id)) shop.copy(selection = shop.selection - r.id)
        else shop.copy(selection = shop.selection + (r.id to 1))
        persist()
        showToast(if (inShop(r.id)) "Добавено в списъка" else "Махнато от списъка")
    }

    fun setMultiplier(id: String, k: Int) {
        shop = if (k <= 0) shop.copy(selection = shop.selection - id) else shop.copy(selection = shop.selection + (id to k.coerceAtMost(20)))
        persist()
    }

    fun toggleChecked(key: String) {
        shop = shop.copy(checked = if (key in shop.checked) shop.checked - key else shop.checked + key)
        persist()
    }

    fun clearChecked() {
        val items = Shopping.build(recipes, shop.selection).map { it.key }.toSet()
        shop = shop.copy(checked = shop.checked - items.intersect(shop.checked)); persist()
    }

    fun clearShop() { shop = ShopState(); persist() }

    // ---------- рецепти ----------
    fun delete(r: Recipe) {
        recipes = recipes.filter { it.id != r.id }
        shop = shop.copy(selection = shop.selection - r.id)
        persist()
        showToast("Рецептата е премахната")
    }

    private fun upsert(newOnes: List<Recipe>) {
        val list = recipes.toMutableList()
        for (n in newOnes) {
            val i = list.indexOfFirst { (n.sourceId.isNotEmpty() && it.sourceId == n.sourceId) || (it.source == "manual" && n.source == "manual" && it.title == n.title) }
            if (i >= 0) list[i] = n.copy(id = list[i].id, addedAt = list[i].addedAt) else list += n
        }
        recipes = list
    }

    private fun newId() = UUID.randomUUID().toString().take(12)

    private suspend fun <T> work(text: String, block: suspend () -> T): T? {
        busy = true; busyText = text; error = null
        return try {
            withContext(Dispatchers.IO) { block() }
        } catch (e: ImportException) {
            error = e.message; null
        } catch (e: Exception) {
            error = "Нещо се обърка: " + (e.message ?: e.javaClass.simpleName); null
        } finally {
            busy = false
        }
    }

    /** Свързва папка по линк и зарежда рецептите от нея. */
    fun connectFolder(link: String, onDone: (Boolean) -> Unit = {}) {
        val id = Importer.folderIdFrom(link)
        if (id == null) { error = "Това не прилича на линк към папка в Google Drive."; onDone(false); return }
        scope.launch {
            val ok = syncFolder(id, link)
            onDone(ok)
        }
    }

    fun refresh() {
        val id = settings.folderId
        if (id.isEmpty()) { showToast("Няма свързана папка"); return }
        scope.launch { syncFolder(id, settings.folderLink) }
    }

    private suspend fun syncFolder(folderId: String, link: String): Boolean {
        val result = work("Чета папката…") {
            val (name, entries) = Importer.listFolder(folderId)
            // една стъпка навътре в подпапките
            val all = entries.filter { it.kind != Importer.Kind.FOLDER }.toMutableList()
            entries.filter { it.kind == Importer.Kind.FOLDER }.take(10).forEach { f ->
                runCatching { Importer.listFolder(f.id).second }.getOrNull()?.let { sub -> all += sub.filter { it.kind != Importer.Kind.FOLDER } }
            }
            val now = System.currentTimeMillis()
            val parsed = mutableListOf<Recipe>()
            var failed = 0
            all.forEachIndexed { i, e ->
                busyText = "Зареждам ${i + 1} от ${all.size}…"
                try {
                    val text = if (e.kind == Importer.Kind.DOC) Importer.docText(e.id) else Importer.fileText(ctx, e.id)
                    val title = e.title.substringBeforeLast('.', e.title)
                    parsed += RecipeParser.parse(text, title, "folder", e.id, newId(), now)
                } catch (_: Exception) { failed++ }
            }
            Triple(name, parsed, failed)
        } ?: return false
        val (name, parsed, failed) = result
        // рецептите от папката: заменяме, махаме изтритите, ръчните остават
        val keepIds = parsed.map { it.sourceId }.toSet()
        val before = recipes.filter { it.source == "folder" && it.sourceId !in keepIds }.map { it.id }.toSet()
        recipes = recipes.filter { it.id !in before }
        upsert(parsed)
        shop = shop.copy(selection = shop.selection.filterKeys { k -> recipes.any { it.id == k } })
        settings = settings.copy(folderId = folderId, folderLink = link, folderName = name.ifEmpty { "Рецепти" }, lastSync = System.currentTimeMillis(), onboarded = true)
        persist()
        showToast(
            if (failed > 0) "Заредени ${parsed.size}, неуспешни $failed"
            else if (parsed.isEmpty()) "Папката е празна" else "Заредени ${parsed.size} рецепти"
        )
        return true
    }

    fun disconnectFolder() {
        recipes = recipes.filter { it.source != "folder" }
        shop = shop.copy(selection = shop.selection.filterKeys { k -> recipes.any { it.id == k } })
        settings = settings.copy(folderId = "", folderLink = "", folderName = "", lastSync = 0)
        persist()
        showToast("Папката е откачена")
    }

    /** Файлове, избрани от телефона или споделени към приложението. */
    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val res = work("Добавям…") {
                val now = System.currentTimeMillis()
                var failed = 0
                val list = uris.mapIndexedNotNull { i, u ->
                    busyText = if (uris.size > 1) "Добавям ${i + 1} от ${uris.size}…" else "Добавям…"
                    try {
                        val name = Importer.displayName(ctx, u)
                        val text = Importer.textFromUri(ctx, u)
                        RecipeParser.parse(text, name, "manual", "", newId(), now)
                    } catch (_: Exception) { failed++; null }
                }
                list to failed
            } ?: return@launch
            val (list, failed) = res
            if (list.isEmpty()) { error = "Не успях да прочета ${if (uris.size > 1) "файловете" else "файла"}."; return@launch }
            upsert(list)
            settings = settings.copy(onboarded = true)
            persist()
            afterImport(list, failed)
        }
    }

    /** Споделен текст: линк към Google Doc/папка или самата рецепта като текст. */
    fun importText(text: String) {
        val folder = if (text.contains("/folders/")) Importer.folderIdFrom(text) else null
        if (folder != null) { connectFolder(text) { if (it && screen == Screen.Onboard) finishOnboarding() }; return }
        val docId = Importer.docIdFrom(text)
        val fileId = Importer.fileIdFrom(text)
        scope.launch {
            val r = work("Добавям…") {
                val now = System.currentTimeMillis()
                when {
                    docId != null -> RecipeParser.parse(Importer.docText(docId), "", "manual", docId, newId(), now)
                    fileId != null -> RecipeParser.parse(Importer.fileText(ctx, fileId), "", "manual", fileId, newId(), now)
                    text.lines().count { it.isNotBlank() } >= 3 -> RecipeParser.parse(text, "", "manual", "", newId(), now)
                    else -> throw ImportException("Споделеният текст не прилича на рецепта.")
                }
            } ?: return@launch
            upsert(listOf(r))
            settings = settings.copy(onboarded = true)
            persist()
            afterImport(listOf(r), 0)
        }
    }

    private fun afterImport(list: List<Recipe>, failed: Int) {
        if (screen == Screen.Onboard) { direction = 1; stack.clear(); stack.add(Screen.Home) }
        if (list.size == 1 && failed == 0) {
            val id = recipes.firstOrNull { it.title == list[0].title && (it.sourceId == list[0].sourceId) }?.id
            showToast("Добавена: ${list[0].title}")
            if (id != null) go(Screen.Detail(id))
        } else showToast("Добавени ${list.size}" + if (failed > 0) ", неуспешни $failed" else "")
    }
}
