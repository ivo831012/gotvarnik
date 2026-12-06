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
    val ocrCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) m.importPhoto(bg.anastasov.gotvarnik.sys.Photos.cameraUri(ctx)) }
    val ocrGallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> u?.let { m.importPhoto(it) } }

    GotvarnikTheme(colors) {
        val c = LocalColors.current
        val bgAnim by animateColorAsState(c.bg, tween(300), label = "bg")
        BackHandler(enabled = m.stack.size > 1 || (m.screen != Screen.Home && m.screen != Screen.Onboard)) { m.back() }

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
                }
            }

            // долно меню
            val tabs = (m.screen == Screen.Home || m.screen == Screen.Shop || m.screen == Screen.Prefs || m.screen == Screen.Menu)
            AnimatedVisibility(
                tabs && !m.navHidden, Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spring(0.75f, Spring.StiffnessMediumLow)) { it * 2 } + fadeIn(),
                exit = slideOutVertically(tween(200)) { it * 2 } + fadeOut(),
            ) {
                Row(
                    Modifier.navigationBarsPadding().padding(16.dp).fillMaxWidth()
                        .shadow(16.dp, Pill, ambientColor = c.shadow, spotColor = c.shadow)
                        .clip(Pill).background(c.nav).padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val left = m.shop.selection.size + m.shop.extra.size
                    val w = { sel: Boolean -> if (sel) 2.2f else 1f }
                    NavTab("Рецепти", Ic.grid, m.screen == Screen.Home, Modifier.weight(w(m.screen == Screen.Home))) { m.tab(Screen.Home) }
                    NavTab("Меню", Ic.calendar, m.screen == Screen.Menu, Modifier.weight(w(m.screen == Screen.Menu))) { m.tab(Screen.Menu) }
                    NavTab("Пазаруване", Ic.cart, m.screen == Screen.Shop, Modifier.weight(w(m.screen == Screen.Shop)), badge = left) { m.tab(Screen.Shop) }
                    NavTab("Настройки", Ic.settings, m.screen == Screen.Prefs, Modifier.weight(w(m.screen == Screen.Prefs))) { m.tab(Screen.Prefs) }
                }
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
                    SheetOption(Ic.folder, "Свържи папка от Drive", "Рецептите ще идват сами") { addSheet = false; m.tab(Screen.Prefs) }
                }
                SheetOption(Ic.camera, "Снимай рецепта", "От книга или тефтер – текстът се разпознава") {
                    addSheet = false
                    runCatching { bg.anastasov.gotvarnik.sys.Photos.cameraFile(ctx).delete(); ocrCamera.launch(bg.anastasov.gotvarnik.sys.Photos.cameraUri(ctx)) }
                        .onFailure { m.error = "Камерата не се отвори." }
                }
                SheetOption(Ic.image, "Рецепта от снимка", "Вече снимана – от галерията") { addSheet = false; ocrGallery.launch("image/*") }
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

            Toast(m.toast, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (tabs) 76.dp else 70.dp), m.toastAction?.first) { m.runToastAction() }
        }
    }
}

@Composable
private fun NavTab(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, modifier: Modifier, badge: Int = 0, onClick: () -> Unit) {
    val c = LocalColors.current
    val bg by animateColorAsState(if (selected) c.primary else Color.Transparent, label = "tab")
    val fg by animateColorAsState(if (selected) c.onPrimary else c.onNav, label = "tabfg")
    Row(
        modifier.semantics { contentDescription = label }.press(onClick).clip(Pill).background(bg).padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Icon(icon, fg, 18.dp)
            if (badge > 0 && !selected) Box(
                Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-6).dp).size(16.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.accent),
                contentAlignment = Alignment.Center,
            ) { Txt("$badge", T.caption.copy(fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp)), c.onAccent, maxLines = 1) }
        }
        AnimatedVisibility(selected, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
            Txt(label, T.labelBold, fg, maxLines = 1)
        }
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
