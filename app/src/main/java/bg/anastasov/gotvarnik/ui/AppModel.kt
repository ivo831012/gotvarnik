package bg.anastasov.gotvarnik.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import bg.anastasov.gotvarnik.data.AppData
import bg.anastasov.gotvarnik.data.Classify
import bg.anastasov.gotvarnik.data.CookLog
import bg.anastasov.gotvarnik.data.WebRecipe
import bg.anastasov.gotvarnik.sys.Ocr
import bg.anastasov.gotvarnik.data.ImportException
import bg.anastasov.gotvarnik.data.RecipeUser
import bg.anastasov.gotvarnik.sys.CookTimer
import bg.anastasov.gotvarnik.sys.Photos
import bg.anastasov.gotvarnik.sys.DriveUp
import bg.anastasov.gotvarnik.sys.DocCache
import bg.anastasov.gotvarnik.sys.DriveItem
import bg.anastasov.gotvarnik.sys.ShopWidget
import bg.anastasov.gotvarnik.sys.TimerBus
import bg.anastasov.gotvarnik.sys.Timers
import bg.anastasov.gotvarnik.sys.Updater
import bg.anastasov.gotvarnik.sys.WidgetBus
import bg.anastasov.gotvarnik.data.Importer
import bg.anastasov.gotvarnik.data.Recipe
import bg.anastasov.gotvarnik.data.RecipeParser
import bg.anastasov.gotvarnik.data.Step
import bg.anastasov.gotvarnik.data.Ingredient
import bg.anastasov.gotvarnik.data.Meta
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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.UUID

sealed interface Screen {
    data object Home : Screen
    data object Shop : Screen
    data object Prefs : Screen
    data object Menu : Screen
    data object Pantry : Screen
    data object Guests : Screen
    data object History : Screen
    data object Hidden : Screen
    data class Detail(val id: String) : Screen
    data class Cook(val id: String) : Screen
    data class Edit(val id: String) : Screen
    data class Write(val id: String? = null) : Screen
    data object Onboard : Screen
}

class AppModel(private val ctx: Context, private val scope: CoroutineScope) {
    private val store = Store(ctx)

    /** моите рецепти + рецептите от папката в Drive (неотворените са „празни“ – само име) */
    var recipes by mutableStateOf<List<Recipe>>(emptyList()); private set
    /** моите рецепти – само те се пазят в приложението */
    private var mine: List<Recipe> = emptyList()
        set(v) { field = v; rebuild() }
    /** какво има в папката – само имена и id */
    var driveItems by mutableStateOf<List<DriveItem>>(emptyList()); private set
    /** отворените рецепти от Drive (текстът е малък; снимките са на диска) */
    private var parsed: Map<String, Pair<DriveItem, Recipe>> = emptyMap()
    var loading by mutableStateOf<Set<String>>(emptySet()); private set
    var loadErr by mutableStateOf<Map<String, String>>(emptyMap()); private set
    /** чете се списъкът на папката */
    var listing by mutableStateOf(false); private set
    private val gate = Semaphore(3)
    var settings by mutableStateOf(Settings()); private set
    var shop by mutableStateOf(ShopState()); private set
    var user by mutableStateOf<Map<String, RecipeUser>>(emptyMap()); private set
    var menu by mutableStateOf<Map<String, List<String>>>(emptyMap()); private set
    var pantry by mutableStateOf<Set<String>>(emptySet()); private set
    var soon by mutableStateOf<Set<String>>(emptySet()); private set
    var hidden by mutableStateOf<Set<String>>(emptySet()); private set
    var log by mutableStateOf<List<CookLog>>(emptyList()); private set
    var cats by mutableStateOf(Classify.defaultCats); private set
    /** рецептите без скритите */
    val shown: List<Recipe> get() = if (hidden.isEmpty()) recipes else recipes.filter { it.source != "folder" || it.sourceId !in hidden }
    var timers by mutableStateOf<List<CookTimer>>(emptyList()); private set
    /** обновяване: null – нищо; иначе текст на състоянието */
    var update by mutableStateOf<UpdateState>(UpdateState.Idle)

    val stack = mutableStateListOf<Screen>(Screen.Home)
    val screen: Screen get() = stack.last()
    /** +1 – напред, -1 – назад (за посоката на анимацията) */
    var direction by mutableStateOf(1)
    /** скрива долното меню, докато е отворен лист отдолу */
    var navHidden by mutableStateOf(false)
    /** страничното меню */
    var drawer by mutableStateOf(false)

    var busy by mutableStateOf(false); private set
    var busyText by mutableStateOf(""); private set
    var toast by mutableStateOf<String?>(null); private set
    /** бутон в съобщението, напр. „Отмени“ */
    var toastAction by mutableStateOf<Pair<String, () -> Unit>?>(null); private set
    var error by mutableStateOf<String?>(null)
    private var toastJob: Job? = null

    init {
        val (m0, moved) = store.loadMigrating()
        apply(store.load())
        if (moved.isNotEmpty()) remap(moved.mapValues { "d:" + it.value })
        driveItems = DocCache.loadList(ctx)
        mine = m0
        if (moved.isNotEmpty()) persist()
        if (!settings.onboarded && recipes.isEmpty()) stack[0] = Screen.Onboard
        scope.launch {
            val items = driveItems
            val c = withContext(Dispatchers.IO) { items.mapNotNull { i -> DocCache.cached(ctx, i)?.let { i.rid to (i to it) } }.toMap() }
            parsed = c + parsed; rebuild()
            ensureLoaded(shop.selection.keys)
            if (settings.folderId.isNotEmpty()) syncFolder(settings.folderId, settings.folderLink, quiet = true)
        }
        timers = Timers.list(ctx)
        TimerBus.changed = { scope.launch { timers = Timers.list(ctx) } }
        WidgetBus.changed = { scope.launch { reloadState() } }
    }

    private fun apply(d: AppData) {
        settings = d.settings; shop = d.shop; user = d.user; menu = d.menu; pantry = d.pantry
        soon = d.soon; hidden = d.hidden; log = d.log; cats = d.cats
    }

    /** Старите версии пазеха рецептите от папката с други id – местим любими, менюто, списъка, историята. */
    private fun remap(ids: Map<String, String>) {
        fun k(x: String) = ids[x] ?: x
        user = user.entries.associate { k(it.key) to it.value }
        menu = menu.mapValues { (_, v) -> v.map(::k).distinct() }
        shop = shop.copy(selection = shop.selection.entries.associate { k(it.key) to it.value })
        log = log.map { if (it.id in ids) it.copy(id = k(it.id)) else it }
    }

    private fun rebuild() {
        val ids = mine.mapTo(HashSet()) { it.id }
        val src = mine.mapNotNullTo(HashSet()) { it.sourceId.ifEmpty { null } }
        recipes = mine + driveItems.filter { it.rid !in ids && it.id !in src }.map { i ->
            parsed[i.rid]?.takeIf { it.first == i }?.second
                ?: Recipe(i.rid, i.title.substringBeforeLast('.', i.title), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), "folder", i.id, 0L, stub = true)
        }
    }

    /** При връщане в приложението – уиджетът може да е отметнал нещо. */
    fun reloadState() {
        scope.launch {
            val d = withContext(Dispatchers.IO) { store.load() }
            shop = d.shop
            timers = Timers.list(ctx)
        }
    }

    // ---------- навигация ----------
    fun go(s: Screen) { direction = 1; stack.add(s) }
    /** От страничното меню: всичко се отваря над началния екран, „назад“ връща там. */
    fun open(s: Screen) {
        drawer = false
        if (s == Screen.Home) { if (screen != Screen.Home) { direction = -1; stack.clear(); stack.add(Screen.Home) }; return }
        if (screen == s) return
        direction = 1; stack.clear(); stack.add(Screen.Home); stack.add(s)
    }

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
    private fun tabIndex(s: Screen) = when (s) { Screen.Home -> 0; Screen.Menu -> 1; Screen.Shop -> 2; Screen.Prefs -> 3; else -> 0 }

    fun showToast(msg: String, action: Pair<String, () -> Unit>? = null) {
        toastJob?.cancel()
        toast = msg; toastAction = action
        toastJob = scope.launch { delay(if (action != null) 6000 else 2200); toast = null; toastAction = null }
    }

    fun runToastAction() {
        val a = toastAction ?: return
        toastJob?.cancel(); toast = null; toastAction = null
        a.second()
    }

    // ---------- запис ----------
    private fun persist() {
        val r = mine; val d = AppData(settings, shop, user, menu, pantry, soon, hidden, log, cats)
        scope.launch(Dispatchers.IO) {
            synchronized(Store::class.java) { store.saveRecipes(r); store.save(d) }
            runCatching { ShopWidget.refresh(ctx) }
        }
    }

    fun updateSettings(f: (Settings) -> Settings) { settings = f(settings); persist() }

    fun finishOnboarding() {
        updateSettings { it.copy(onboarded = true) }
        direction = 1; stack.clear(); stack.add(Screen.Home)
    }

    fun recipe(id: String) = recipes.firstOrNull { it.id == id }

    // ---------- пазаруване ----------
    fun inShop(id: String) = shop.selection.containsKey(id)

    fun toggleShop(r: Recipe, times: Int = 1) {
        if (r.stub) loadDoc(r.id)
        shop = if (inShop(r.id)) shop.copy(selection = shop.selection - r.id)
        else shop.copy(selection = shop.selection + (r.id to times.coerceIn(1, 20)))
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
        val items = Shopping.full(recipes, shop).map { it.key }.toSet()
        shop = shop.copy(checked = shop.checked - items.intersect(shop.checked)); persist()
    }

    fun clearShop() { shop = ShopState(); persist() }

    fun addExtra(text: String) {
        val t = text.trim().replaceFirstChar { it.uppercase() }
        if (t.isEmpty() || t in shop.extra) return
        shop = shop.copy(extra = shop.extra + t); persist()
    }

    fun removeExtra(text: String) {
        shop = shop.copy(extra = shop.extra - text, checked = shop.checked - "x:$text"); persist()
    }

    // ---------- лични данни ----------
    fun u(id: String) = user[id] ?: RecipeUser()
    private fun editUser(id: String, f: (RecipeUser) -> RecipeUser) { user = user + (id to f(u(id))); persist() }

    // ---------- категории ----------
    /** Избраните категории на рецептата, иначе отгатнатата. */
    fun catsOf(r: Recipe): List<String> {
        val x = u(r.id).cats
        if (x.isNotEmpty()) return x.filter { it in cats }
        // „Категории: Закуски, Десерти“ в документа
        val words = r.meta.filter { it.key.startsWith("Категори", true) || it.key.equals("Ястие", true) }
            .flatMap { it.value.split(',', ';', '/', '|') }.map { it.trim().lowercase() }.filter { it.length > 2 }
        val fromDoc = cats.filter { c -> val cl = c.lowercase(); words.any { w -> w == cl || w.startsWith(cl.take(5)) || cl.startsWith(w.take(5)) } }
        return fromDoc.ifEmpty { listOfNotNull(Classify.guessCat(r, cats)) }
    }

    fun toggleCat(r: Recipe, cat: String) {
        val now = catsOf(r)
        val next = if (cat in now) now - cat else now + cat
        editUser(r.id) { it.copy(cats = next.ifEmpty { listOf("") }) }
    }

    fun setCats(id: String, list: List<String>) { editUser(id) { it.copy(cats = list.ifEmpty { listOf("") }) } }

    fun addCategory(name: String): String? {
        val n = name.trim().replaceFirstChar { it.uppercase() }
        if (n.isEmpty()) return null
        if (cats.none { it.equals(n, true) }) { cats = cats + n; persist() }
        return cats.first { it.equals(n, true) }
    }

    fun removeCategory(name: String) {
        cats = cats - name
        user = user.mapValues { (_, x) -> if (name in x.cats) x.copy(cats = (x.cats - name).ifEmpty { listOf("") }) else x }
        persist()
    }

    fun moveCategory(name: String, dir: Int) {
        val i = cats.indexOf(name); val j = i + dir
        if (i < 0 || j !in cats.indices) return
        cats = cats.toMutableList().apply { add(j, removeAt(i)) }; persist()
    }

    fun toggleFav(id: String) {
        val now = !u(id).fav
        editUser(id) { it.copy(fav = now) }
        showToast(if (now) "Добавена в любими" else "Махната от любими")
    }

    fun markCooked(id: String) {
        val now = System.currentTimeMillis()
        // едно готвене не се брои два пъти, ако отвориш края отново до 3 часа
        if (log.none { it.id == id && now - it.at < 3 * 3600_000L }) log = log + CookLog(id, now)
        editUser(id) { it.copy(lastCooked = now) }
    }
    fun setRating(id: String, stars: Int) = editUser(id) { it.copy(rating = stars) }
    fun setNote(id: String, note: String) = editUser(id) { it.copy(note = note.trim()) }

    fun setPhoto(id: String, src: Uri) {
        scope.launch {
            val path = work("Слагам снимката…") { Photos.importFrom(ctx, src, id) } ?: return@launch
            val old = u(id).photo
            editUser(id) { it.copy(photo = path) }
            if (old.isNotEmpty() && old != path) withContext(Dispatchers.IO) { java.io.File(old).delete() }
            showToast("Снимката е сложена")
        }
    }

    fun removePhoto(id: String) {
        val old = u(id).photo
        editUser(id) { it.copy(photo = "") }
        if (old.isNotEmpty()) scope.launch(Dispatchers.IO) { java.io.File(old).delete() }
    }

    // ---------- седмично меню ----------
    fun addToMenu(day: String, id: String) {
        val l = menu[day].orEmpty()
        if (id in l) return
        menu = menu + (day to (l + id)); persist()
        showToast("Добавено в менюто")
    }

    fun removeFromMenu(day: String, id: String) {
        val l = menu[day].orEmpty() - id
        menu = if (l.isEmpty()) menu - day else menu + (day to l); persist()
    }

    /** Всички рецепти от менюто за дните → в списъка (по колко пъти се срещат). */
    fun menuToShop(days: List<String>) {
        val counts = days.flatMap { menu[it].orEmpty() }.filter { recipe(it) != null }.groupingBy { it }.eachCount()
        if (counts.isEmpty()) { showToast("Менюто е празно"); return }
        val sel = shop.selection.toMutableMap()
        counts.forEach { (id, n) -> sel[id] = maxOf(sel[id] ?: 0, n) }
        shop = shop.copy(selection = sel); persist()
        ensureLoaded(counts.keys)
        showToast("${counts.size} ${if (counts.size == 1) "рецепта" else "рецепти"} в списъка")
    }

    // ---------- какво да сготвя ----------
    /** Три състояния: няма → имам → изтича скоро → няма. */
    fun togglePantry(key: String) {
        when {
            key !in pantry -> pantry = pantry + key
            key !in soon -> soon = soon + key
            else -> { pantry = pantry - key; soon = soon - key }
        }
        persist()
    }
    fun clearPantry() { pantry = emptySet(); soon = emptySet(); persist() }

    // ---------- таймери ----------
    fun startTimer(label: String, seconds: Int) {
        Timers.start(ctx, label, seconds)
        timers = Timers.list(ctx)
        showToast("Таймер: ${fmtDur(seconds)}")
    }

    fun stopTimer(id: Int) { Timers.cancel(ctx, id); timers = Timers.list(ctx) }
    fun pruneTimers() { val now = System.currentTimeMillis(); if (timers.any { it.endAt <= now }) timers = timers.filter { it.endAt > now } }

    // ---------- обновяване ----------
    fun checkUpdate() {
        if (update is UpdateState.Checking || update is UpdateState.Downloading) return
        update = UpdateState.Checking
        scope.launch {
            try {
                val r = withContext(Dispatchers.IO) { Updater.latest() }
                update = if (r == null) UpdateState.Latest else UpdateState.Available(r)
            } catch (e: Updater.UpdateException) {
                update = UpdateState.Failed(e.message ?: "")
            } catch (e: Exception) {
                update = UpdateState.Failed("Няма връзка с GitHub. Провери интернета.")
            }
        }
    }

    fun installUpdate(r: Updater.Release) {
        if (!Updater.canInstall(ctx)) { Updater.askPermission(ctx); showToast("Разреши инсталиране, после натисни пак"); return }
        update = UpdateState.Downloading(0f)
        scope.launch {
            try {
                val f = withContext(Dispatchers.IO) { Updater.download(ctx, r) { p -> scope.launch { update = UpdateState.Downloading(p) } } }
                update = UpdateState.Available(r)
                Updater.install(ctx, f)
            } catch (e: Exception) {
                update = UpdateState.Failed(e.message ?: "Изтеглянето не стана.")
            }
        }
    }

    // ---------- рецепти ----------
    /** Изтрива (ръчно добавена) или скрива (от папката) – с „Отмени“. */
    fun remove(r: Recipe) {
        val oldMine = mine; val oldShop = shop; val oldMenu = menu; val oldHidden = hidden
        if (stack.lastOrNull() == Screen.Detail(r.id)) back()
        shop = shop.copy(selection = shop.selection - r.id)
        menu = menu.mapValues { (_, v) -> v - r.id }.filterValues { it.isNotEmpty() }
        val folder = r.source == "folder"
        if (folder) hidden = hidden + r.sourceId else mine = mine.filter { it.id != r.id }
        persist()
        showToast(if (folder) "Скрита: ${r.title}" else "Изтрита: ${r.title}", "Отмени" to {
            mine = oldMine; shop = oldShop; menu = oldMenu; hidden = oldHidden; persist()
        })
    }

    fun delete(r: Recipe) = remove(r)

    fun unhide(sourceId: String) { hidden = hidden - sourceId; persist(); showToast("Рецептата е върната") }

    fun toggleSoon(key: String) {
        soon = if (key in soon) soon - key else soon + key
        if (key in soon && key !in pantry) pantry = pantry + key
        persist()
    }

    private fun upsert(newOnes: List<Recipe>) {
        val list = mine.toMutableList()
        for (n in newOnes) {
            val i = list.indexOfFirst { (n.sourceId.isNotEmpty() && it.sourceId == n.sourceId) || (it.source == "manual" && n.source == "manual" && it.title == n.title) }
            if (i >= 0) list[i] = n.copy(id = list[i].id, addedAt = list[i].addedAt) else list += n
        }
        mine = list
    }

    private fun newId() = UUID.randomUUID().toString().take(12)

    private suspend fun <T> work(text: String, block: suspend () -> T): T? {
        busy = true; busyText = text; error = null
        return try {
            withContext(Dispatchers.IO) { block() }
        } catch (e: ImportException) {
            error = e.message; null
        } catch (e: SecurityException) {
            error = "Нямам достъп до файла. Опитай пак през „Добави“."; null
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

    /**
     * Чете само списъка на папката (имена, id, дата) – без съдържанието.
     * Каквото е в Drive, това се вижда: изтритите документи изчезват.
     */
    private suspend fun syncFolder(folderId: String, link: String, quiet: Boolean = false): Boolean {
        if (listing) return false
        listing = true
        val res = try {
            if (quiet) runCatching { withContext(Dispatchers.IO) { listAll(folderId) } }.getOrNull()
            else work("Чета папката…") { listAll(folderId) }
        } finally { listing = false }
        res ?: return false
        val (name, items) = res
        driveItems = items
        parsed = parsed.filter { (rid, p) -> items.any { it.rid == rid && it == p.first } }
        loadErr = emptyMap()
        rebuild()
        val alive = recipes.mapTo(HashSet()) { it.id }
        shop = shop.copy(selection = shop.selection.filterKeys { it in alive })
        settings = settings.copy(folderId = folderId, folderLink = link, folderName = name.ifEmpty { "Рецепти" }, lastSync = System.currentTimeMillis(), onboarded = true)
        persist()
        withContext(Dispatchers.IO) { DocCache.saveList(ctx, items); DocCache.prune(ctx, items) }
        if (!quiet) showToast(if (items.isEmpty()) "Папката е празна" else "В папката: ${items.size} рецепти")
        return true
    }

    private fun listAll(folderId: String): Pair<String, List<DriveItem>> {
        val (name, entries) = Importer.listFolder(folderId)
        // една стъпка навътре в подпапките
        val all = entries.filter { it.kind != Importer.Kind.FOLDER }.toMutableList()
        entries.filter { it.kind == Importer.Kind.FOLDER }.take(10).forEach { f ->
            runCatching { Importer.listFolder(f.id).second }.getOrNull()?.let { sub -> all += sub.filter { it.kind != Importer.Kind.FOLDER } }
        }
        return name to all.distinctBy { it.id }.map { DriveItem(it.id, it.title, it.kind == Importer.Kind.DOC, it.modified) }
    }

    /** Отваряне на рецепта от Drive: тегли се едва сега, асинхронно. */
    fun loadDoc(rid: String) {
        val item = driveItems.firstOrNull { it.rid == rid } ?: return
        if (rid in loading || parsed[rid]?.first == item) return
        loading = loading + rid; loadErr = loadErr - rid
        scope.launch {
            val r = try {
                gate.withPermit { withContext(Dispatchers.IO) { DocCache.cached(ctx, item) ?: fetch(item) } }
            } catch (e: ImportException) { loadErr = loadErr + (rid to (e.message ?: "")); null
            } catch (e: OutOfMemoryError) { loadErr = loadErr + (rid to "Документът е твърде голям."); null
            } catch (e: Exception) { loadErr = loadErr + (rid to "Няма връзка с Google Drive. Провери интернета."); null }
            loading = loading - rid
            if (r != null) { parsed = parsed + (rid to (item to r)); rebuild() }
        }
    }

    private fun fetch(item: DriveItem): Recipe {
        if (item.doc) {
            val (text, imgs) = DocCache.download(ctx, item)
            return DocCache.parse(text, item, imgs)
        }
        val text = Importer.fileText(ctx, item.id)
        DocCache.save(ctx, item, text, emptyList())
        return DocCache.parse(text, item, emptyList())
    }

    /** За списъка за пазаруване и т.н. – нужни са продуктите. */
    fun ensureLoaded(ids: Collection<String>) {
        ids.filter { it.startsWith("d:") && recipe(it)?.stub == true }.forEach { loadDoc(it) }
    }

    fun disconnectFolder() {
        driveItems = emptyList(); parsed = emptyMap(); rebuild()
        shop = shop.copy(selection = shop.selection.filterKeys { k -> recipes.any { it.id == k } })
        settings = settings.copy(folderId = "", folderLink = "", folderName = "", lastSync = 0)
        persist()
        scope.launch(Dispatchers.IO) { DocCache.clearList(ctx); DocCache.prune(ctx, emptyList()) }
        showToast("Папката е откачена")
    }

    /** Файлове, избрани от телефона или споделени към приложението. */
    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        var rough = false
        scope.launch {
            val res = work("Добавям…") {
                val now = System.currentTimeMillis()
                var failed = 0
                val list = uris.mapIndexedNotNull { i, u ->
                    busyText = if (uris.size > 1) "Добавям ${i + 1} от ${uris.size}…" else "Добавям…"
                    try {
                        val name = Importer.displayName(ctx, u)
                        val text = Importer.textFromUri(ctx, u)
                        if (!text.startsWith("# ")) rough = true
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
            afterImport(list, failed, edit = rough && list.size == 1)
            pushNew(list)
            if (rough && list.size == 1) showToast("Провери името и текста")
        }
    }

    /** Споделен текст: линк към Google Doc/папка или самата рецепта като текст. */
    fun importText(text: String) {
        val folder = if (text.contains("/folders/")) Importer.folderIdFrom(text) else null
        if (folder != null) { connectFolder(text) { if (it && screen == Screen.Onboard) finishOnboarding() }; return }
        val docId = Importer.docIdFrom(text)
        val web = WebRecipe.urlIn(text)?.takeIf { text.replace(it, "").lines().count { l -> l.isNotBlank() } < 3 }
        val fileId = Importer.fileIdFrom(text)
        scope.launch {
            val r = work("Добавям…") {
                val now = System.currentTimeMillis()
                when {
                    docId != null -> RecipeParser.parse(Importer.docText(docId), "", "manual", docId, newId(), now)
                    fileId != null -> RecipeParser.parse(Importer.fileText(ctx, fileId), "", "manual", fileId, newId(), now)
                    web != null -> { busyText = "Чета страницата…"; WebRecipe.parse(WebRecipe.fetch(web), web, newId(), now) }
                    text.lines().count { it.isNotBlank() } >= 3 -> RecipeParser.parse(text, "", "manual", "", newId(), now)
                    else -> throw ImportException("Споделеният текст не прилича на рецепта.")
                }
            } ?: return@launch
            upsert(listOf(r))
            settings = settings.copy(onboarded = true)
            persist()
            afterImport(listOf(r), 0, edit = web != null)
            if (r.source == "manual" && r.sourceId.isEmpty() || web != null) pushNew(listOf(r))
            if (web != null) showToast("Провери рецептата и махни излишното")
        }
    }

    /** Снимки от камерата, които чакат да се разпознаят заедно (рецепта на няколко страници). */
    var pages by mutableStateOf<List<Uri>>(emptyList())

    fun addPage(u: Uri) { pages = pages + u }
    fun cancelPages() { pages = emptyList(); runCatching { Photos.clearPages(ctx) } }
    fun finishPages() { val p = pages; pages = emptyList(); if (p.isNotEmpty()) importPhotos(p) }

    fun importPhoto(uri: Uri) = importPhotos(listOf(uri))

    /** Една или няколко снимки на рецепта от книга или тефтер → текст → една рецепта. */
    fun importPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val r = work("Разпознавам текста…") {
                val n = uris.size
                val text = uris.mapIndexed { i, u ->
                    val head = if (n > 1) "Снимка ${i + 1} от $n · " else ""
                    Ocr.read(ctx, u) { p -> scope.launch { busyText = "${head}Разпознавам текста… $p%" } }
                }.joinToString("\n")
                if (text.lines().count { it.isNotBlank() } < 3) throw ImportException("Не успях да прочета текст от снимката. Снимай отблизо, на светло и равно.")
                RecipeParser.parse(text, "Рецепта от снимка", "manual", "", newId(), System.currentTimeMillis()).let { r ->
                    r.copy(ingredients = r.ingredients.map { if (!it.isGroup && it.qty.isEmpty()) WebRecipe.splitIngredient(it.name) else it })
                }
            } ?: return@launch
            runCatching { Photos.clearPages(ctx) }
            upsert(listOf(r))
            settings = settings.copy(onboarded = true)
            persist()
            afterImport(listOf(r), 0, edit = true)
            showToast("Провери текста – снимките понякога се четат с грешки")
            pushNew(listOf(r))
        }
    }

    // ---------- запис в Drive ----------
    val driveOn get() = DriveUp.valid(settings.driveHook) && settings.folderId.isNotEmpty()
    var driveBusy by mutableStateOf(false)
    private var driveWarned = false

    /** Качва (или обновява) рецепта като Google Doc в папката. Ръчната рецепта после става рецепта от папката. */
    fun pushToDrive(id: String, quiet: Boolean = false, onDone: (Boolean) -> Unit = {}) {
        val r = recipe(id) ?: return onDone(false)
        if (!driveOn) return onDone(false)
        val hook = settings.driveHook; val folder = settings.folderId
        // документът е в папката → обновяваме него; иначе – нов документ
        val docId = r.sourceId.takeIf { s -> s.isNotEmpty() && driveItems.any { it.id == s } }
        scope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { DriveUp.upload(hook, folder, r, docId) } }
            res.onSuccess { newId ->
                if (r.source == "manual" && r.sourceId != newId) {
                    // остава моя; копието в Drive не се показва втори път
                    mine = mine.map { if (it.id == id) it.copy(sourceId = newId) else it }
                    persist()
                }
                onDone(true)
            }.onFailure { e ->
                if (r.source == "manual" && !quiet && !driveWarned) { driveWarned = true; showToast("Не се записа в Drive: ${e.message ?: "грешка"}") }
                onDone(false)
            }
        }
    }

    /** Нови рецепти от приложението → в Drive. */
    private fun pushNew(list: List<Recipe>) {
        if (!driveOn) return
        list.forEach { n -> recipes.firstOrNull { it.source == "manual" && it.title == n.title }?.let { pushToDrive(it.id) } }
    }

    /** Всички ръчно добавени рецепти наведнъж (от Настройки). */
    fun pushAllManual() {
        val inFolder = driveItems.mapTo(HashSet()) { it.id }
        val ids = mine.filter { it.sourceId !in inFolder }.map { it.id }
        if (ids.isEmpty() || !driveOn) return
        driveBusy = true
        var left = ids.size; var ok = 0
        ids.forEach { id -> pushToDrive(id, quiet = true) { s -> if (s) ok++; left--; if (left == 0) { driveBusy = false; showToast("В Drive: $ok от ${ids.size}") } } }
    }

    /** Запис от формата „Нова рецепта“. */
    fun saveWritten(id: String?, title: String, portions: Int, minutes: Int, ings: List<Pair<String, String>>, steps: List<String>, chosen: List<String>? = null) {
        val t = title.trim()
        if (t.isEmpty()) { showToast("Напиши име на рецептата"); return }
        if (ings.isEmpty() && steps.isEmpty()) { showToast("Добави поне един продукт или стъпка"); return }
        val old = id?.let { recipe(it) }
        val keep = old?.meta.orEmpty().filterNot { it.key.contains("порци", true) || it.key.contains("време", true) || it.key.contains("общо", true) }
        val meta = buildList {
            if (portions > 0) add(Meta("Порции", "$portions"))
            if (minutes > 0) add(Meta("Време", if (minutes >= 60) "${minutes / 60} ч ${minutes % 60} мин".replace(" 0 мин", "") else "$minutes мин"))
            addAll(keep)
        }
        val ingredients = ings.map { (n, q) -> Ingredient(n.replaceFirstChar { it.uppercase() }, q) }
        val st = steps.map { RecipeParser.parse("## Приготвяне\n1. $it", "", "", "", "", 0).steps.firstOrNull() ?: Step("", it) }
        if (old != null) {
            putMine(old.copy(title = t, meta = meta, ingredients = ingredients, steps = st))
            if (chosen != null) setCats(old.id, chosen)
            persist(); back(); showToast("Запазено")
            pushToDrive(old.id, quiet = true)
        } else {
            val r = Recipe(id = newId(), title = t, meta = meta, intro = emptyList(), ingredients = ingredients, steps = st, notes = emptyList(),
                source = "manual", sourceId = "", addedAt = System.currentTimeMillis())
            mine = mine + r
            if (chosen != null) setCats(r.id, chosen)
            settings = settings.copy(onboarded = true)
            persist()
            pushToDrive(r.id)
            direction = 1; stack.clear(); stack.add(Screen.Home); stack.add(Screen.Detail(r.id))
            showToast("Добавена: $t")
        }
    }

    /** Запис от екрана за редакция. */
    fun saveEdit(id: String, text: String) {
        val old = recipe(id) ?: return
        val p = RecipeParser.parse(text, old.title, old.source, old.sourceId, id, old.addedAt)
        if (p.ingredients.isEmpty() && p.steps.isEmpty()) { showToast("Няма продукти и стъпки – провери текста"); return }
        putMine(old.copy(title = p.title, meta = p.meta, intro = p.intro, ingredients = p.ingredients, steps = p.steps, notes = p.notes))
        persist(); back(); showToast("Запазено")
        pushToDrive(id, quiet = true)
    }

    fun renameRecipe(id: String, title: String) {
        val t = title.trim(); if (t.isEmpty()) return
        recipe(id)?.let { putMine(it.copy(title = t)) }; persist()
    }

    /** Запис на моя рецепта. Поправена рецепта от Drive става мое копие със същото id (любими, менюто остават). */
    private fun putMine(r: Recipe) {
        val x = if (r.source == "folder") r.copy(source = "manual", stub = false, addedAt = System.currentTimeMillis()) else r
        mine = if (mine.any { it.id == x.id }) mine.map { if (it.id == x.id) x else it } else mine + x
    }

    private fun afterImport(list: List<Recipe>, failed: Int, edit: Boolean = false) {
        if (screen == Screen.Onboard) { direction = 1; stack.clear(); stack.add(Screen.Home) }
        if (list.size == 1 && failed == 0) {
            val id = recipes.firstOrNull { it.title == list[0].title && (it.sourceId == list[0].sourceId) }?.id
            showToast("Добавена: ${list[0].title}")
            if (id != null) { go(Screen.Detail(id)); if (edit) go(Screen.Edit(id)) }
        } else showToast("Добавени ${list.size}" + if (failed > 0) ", неуспешни $failed" else "")
    }
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Latest : UpdateState
    data class Available(val r: Updater.Release) : UpdateState
    data class Downloading(val p: Float) : UpdateState
    data class Failed(val msg: String) : UpdateState
}

fun fmtDur(sec: Int): String {
    val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
    return when {
        h > 0 -> "$h ч" + if (m > 0) " $m мин" else ""
        s == 0 -> "$m мин"
        else -> "%d:%02d".format(m, s)
    }
}

/** Ключ на ден: „2026-12-08“. */
fun dayKey(offset: Int): String {
    val c = java.util.Calendar.getInstance(); c.add(java.util.Calendar.DAY_OF_YEAR, offset)
    return "%04d-%02d-%02d".format(c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH))
}

/** „Днес“, „Утре“, „Сряда, 9 дек“. */
fun dayLabel(offset: Int): Pair<String, String> {
    val c = java.util.Calendar.getInstance(); c.add(java.util.Calendar.DAY_OF_YEAR, offset)
    val names = listOf("Неделя", "Понеделник", "Вторник", "Сряда", "Четвъртък", "Петък", "Събота")
    val months = listOf("яну", "фев", "мар", "апр", "май", "юни", "юли", "авг", "сеп", "окт", "ное", "дек")
    val wd = names[c.get(java.util.Calendar.DAY_OF_WEEK) - 1]
    val date = "${c.get(java.util.Calendar.DAY_OF_MONTH)} ${months[c.get(java.util.Calendar.MONTH)]}"
    return when (offset) { 0 -> "Днес" to "$wd, $date"; 1 -> "Утре" to "$wd, $date"; else -> wd to date }
}
