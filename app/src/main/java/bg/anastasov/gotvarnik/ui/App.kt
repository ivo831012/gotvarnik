package bg.anastasov.gotvarnik.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable
fun App(m: AppModel) {
    val sysDark = isSystemInDarkTheme()
    val dark = when (m.settings.themeMode) { 1 -> false; 2 -> true; else -> sysDark }
    val colors = Palettes.pick(m.settings.palette, dark)
    val clip = LocalClipboardManager.current
    var addSheet by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> m.importUris(uris) }
    val pickFiles = { addSheet = false; picker.launch(arrayOf("*/*")) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var pageUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val ocrCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) pageUri?.let { m.addPage(it) } }
    val ocrGallery = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { us -> m.importPhotos(us) }
    val shootPage = {
        runCatching {
            val n = m.pages.size
            if (n == 0) bg.anastasov.gotvarnik.sys.Photos.clearPages(ctx)
            val u = bg.anastasov.gotvarnik.sys.Photos.pageUri(ctx, n)
            pageUri = u
            ocrCamera.launch(u)
        }.onFailure { m.error = "Камерата не се отвори." }
        Unit
    }

    GotvarnikTheme(colors) {
        val c = LocalColors.current
        val bgAnim by animateColorAsState(c.bg, tween(300), label = "bg")
        BackHandler(enabled = m.drawer || m.stack.size > 1 || (m.screen != Screen.Home && m.screen != Screen.Onboard)) { if (m.drawer) m.drawer = false else m.back() }

        Box(Modifier.fillMaxSize().background(bgAnim)) {
            AnimatedContent(
                m.screen, label = "screens",
                transitionSpec = {
                    val d = m.direction
                    (slideInHorizontally(tween(300)) { it / 4 * d } + fadeIn(tween(300))) togetherWith
                        (slideOutHorizontally(tween(300)) { -it / 4 * d } + fadeOut(tween(200)))
                },
                contentKey = { s -> s },
            ) { s ->
                when (s) {
                    Screen.Home -> HomeScreen(m) { addSheet = true }
                    Screen.Shop -> ShopScreen(m)
                    Screen.Menu -> MenuScreen(m)
                    Screen.Pantry -> PantryScreen(m)
                    Screen.Guests -> GuestsScreen(m)
                    Screen.History -> HistoryScreen(m)
                    Screen.Hidden -> HiddenScreen(m)
                    Screen.Prefs -> SettingsScreen(m, pickFiles)
                    Screen.Onboard -> OnboardingScreen(m, pickFiles)
                    is Screen.Detail -> m.recipe(s.id)?.let { DetailScreen(m, it) } ?: Box(Modifier.fillMaxSize())
                    is Screen.Cook -> m.recipe(s.id)?.let { CookScreen(m, it) } ?: Box(Modifier.fillMaxSize())
                    is Screen.Write -> WriteScreen(m, s.id)
                    is Screen.Edit -> m.recipe(s.id)?.let { EditScreen(m, it) } ?: Box(Modifier.fillMaxSize())
                }
            }

            // странично меню
            Drawer(m) { addSheet = true }

            // рецепта на няколко снимки
            BottomSheet(m.pages.isNotEmpty(), { }) {
                val n = m.pages.size
                Txt(if (n == 1) "1 снимана страница" else "$n снимани страници", T.title, LocalColors.current.ink, Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                Txt("Ако рецептата продължава, снимай следващата страница.", T.caption, LocalColors.current.inkMuted, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp))
                SheetOption(Ic.camera, "Снимай още страница", "Страница ${n + 1}") { shootPage() }
                SheetOption(Ic.check, "Готово – разпознай", if (n == 1) "Само тази снимка" else "Всички $n страници в една рецепта") { m.finishPages() }
                SheetOption(Ic.close, "Откажи", "Снимките се изтриват", danger = true) { m.cancelPages() }
            }

            BottomSheet(addSheet, { addSheet = false }) {
                androidx.compose.foundation.layout.Column(Modifier.padding(start = 4.dp, top = 4.dp)) {
                    Txt("Добави рецепта", T.title, c.ink)
                    Txt("Файл, снимка или линк – от браузъра може и със „Сподели“", T.caption, c.inkMuted)
                }
                SheetOption(Ic.fileAdd, "Избери файлове", "Drive → папката → маркирай една или няколко", onClick = pickFiles)
                if (m.settings.folderId.isNotEmpty()) {
                    SheetOption(Ic.refresh, "Обнови от папката", "Новите рецепти в „${m.settings.folderName}“") { addSheet = false; m.refresh() }
                } else {
                    SheetOption(Ic.folder, "Свържи папка от Drive", "Рецептите ще идват сами") { addSheet = false; m.open(Screen.Prefs) }
                }
                SheetOption(Ic.pencil, "Напиши рецепта", "Име, продукти и стъпки – на ръка") { addSheet = false; m.go(Screen.Write()) }
                SheetOption(Ic.camera, "Снимай рецепта", "От книга или тефтер – може на няколко страници") {
                    addSheet = false; m.cancelPages(); shootPage()
                }
                SheetOption(Ic.image, "Рецепта от снимки", "От галерията – маркирай една или няколко страници") { addSheet = false; ocrGallery.launch("image/*") }
                SheetOption(Ic.clipboard, "Постави от клипборда", "Текст, линк към сайт с рецепта или Google Doc") {
                    addSheet = false
                    val t = clip.getText()?.text
                    if (t.isNullOrBlank()) m.error = "Клипбордът е празен." else m.importText(t)
                }
            }

            // грешка
            BottomSheet(m.error != null, { m.error = null }) {
                Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tile(Ic.close, c.surfaceSoft, c.danger)
                    Txt("Не се получи", T.title, c.ink)
                }
                Txt(m.error ?: "", T.body, c.ink, Modifier.padding(horizontal = 4.dp))
                if ((m.error ?: "").contains("Всеки с връзката")) {
                    Txt("В Drive: задръж върху папката → Споделяне → Общ достъп → „Всеки с връзката“.", T.label, c.inkMuted, Modifier.padding(horizontal = 4.dp))
                }
                PillButton("Добре", { m.error = null }, Modifier.fillMaxWidth())
            }

            // зареждане
            AnimatedVisibility(m.busy, Modifier.align(Alignment.TopCenter), enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
                Row(
                    Modifier.statusBarsPadding().padding(12.dp).shadow(12.dp, Pill).clip(Pill).background(c.surface).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Spinner(c.primary)
                    Txt(m.busyText, T.labelBold, c.ink)
                }
            }

            Toast(m.toast, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp), m.toastAction?.first) { m.runToastAction() }
        }
    }
}

@Composable
private fun Drawer(m: AppModel, onAdd: () -> Unit) {
    val c = LocalColors.current
    AnimatedVisibility(m.drawer, enter = fadeIn(tween(220)), exit = fadeOut(tween(220))) {
        Box(Modifier.fillMaxSize().background(Color(0x77000000)).press({ m.drawer = false }, scaleTo = 1f))
    }
    AnimatedVisibility(
        m.drawer,
        enter = slideInHorizontally(spring(0.85f, Spring.StiffnessMediumLow)) { -it },
        exit = slideOutHorizontally(tween(220)) { -it },
    ) {
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxHeight().width(300.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                .background(c.bg).press({}, scaleTo = 1f)
                .verticalScroll(rememberScrollState()),
        ) {
            // глава
            androidx.compose.foundation.layout.Column(
                Modifier.fillMaxWidth().background(c.header).statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp),
            ) {
                AppMark(52.dp)
                androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
                Txt("Готварник", T.title, c.onHeader)
                Txt("${m.shown.size} рецепти · версия ${bg.anastasov.gotvarnik.BuildConfig.VERSION_NAME}", T.caption, c.onHeader.copy(alpha = 0.85f))
            }
            androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
            val left = m.shop.selection.size + m.shop.extra.size
            val planned = (0..6).sumOf { d -> m.menu[dayKey(d)].orEmpty().size }
            DrawerItem(Ic.grid, "Рецепти", null, m.screen == Screen.Home) { m.open(Screen.Home) }
            DrawerItem(Ic.basket, "Какво да сготвя?", if (m.soon.isNotEmpty()) "${m.soon.size}" else null, m.screen == Screen.Pantry) { m.open(Screen.Pantry) }
            DrawerItem(Ic.cart, "Пазаруване", if (left > 0) "$left" else null, m.screen == Screen.Shop) { m.open(Screen.Shop) }
            DrawerItem(Ic.calendar, "Меню за седмицата", if (planned > 0) "$planned" else null, m.screen == Screen.Menu) { m.open(Screen.Menu) }
            DrawerItem(Ic.users, "Гости", null, m.screen == Screen.Guests) { m.open(Screen.Guests) }
            DrawerItem(Ic.history, "История", null, m.screen == Screen.History) { m.open(Screen.History) }
            Box(Modifier.padding(horizontal = 24.dp, vertical = 8.dp).fillMaxWidth().size(1.dp).background(c.line))
            DrawerItem(Ic.plus, "Добави рецепта", null, false) { m.drawer = false; onAdd() }
            DrawerItem(Ic.settings, "Настройки", null, m.screen == Screen.Prefs) { m.open(Screen.Prefs) }
            androidx.compose.foundation.layout.Spacer(Modifier.size(20.dp))
            Txt("Разработено от Ивайло Анастасов", T.caption, c.inkMuted, Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp))
        }
    }
}

@Composable
private fun DrawerItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, badge: String?, selected: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    val bg by animateColorAsState(if (selected) c.primarySoft else Color.Transparent, label = "di")
    Row(
        Modifier.padding(horizontal = 12.dp, vertical = 2.dp).fillMaxWidth().semantics { contentDescription = label }
            .press(onClick, scaleTo = 0.98f).clip(Pill).background(bg).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, if (selected) c.onPrimarySoft else c.ink, 22.dp)
        Txt(label, T.bodyStrong, if (selected) c.onPrimarySoft else c.ink, Modifier.weight(1f), maxLines = 1)
        if (badge != null) Box(Modifier.clip(Pill).background(c.accent).padding(horizontal = 9.dp, vertical = 3.dp)) { Txt(badge, T.labelBold, c.onAccent, maxLines = 1) }
    }
}

@Composable
fun Spinner(color: Color) {
    val t = rememberInfiniteTransition(label = "sp")
    val a by t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "spa")
    Canvas(Modifier.size(20.dp)) {
        drawArc(color.copy(alpha = 0.2f), 0f, 360f, false, style = Stroke(5f))
        drawArc(color, a, 90f, false, style = Stroke(5f, cap = StrokeCap.Round))
    }
}
