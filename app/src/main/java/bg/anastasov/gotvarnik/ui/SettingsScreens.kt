package bg.anastasov.gotvarnik.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import bg.anastasov.gotvarnik.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Поле за линк към папката + „Постави“ + стъпките в Drive. */
@Composable
fun FolderLinkForm(m: AppModel, initial: String = "", onConnected: () -> Unit = {}) {
    val c = LocalColors.current
    val clip = LocalClipboardManager.current
    var link by rememberSaveable { mutableStateOf(initial) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth().card(c).padding(horizontal = 16.dp, vertical = 4.dp)) {
            listOf(
                "В Drive задръж върху папката с рецептите → „Споделяне“",
                "Общ достъп: „Всеки с връзката“ – преглеждащ",
                "„Копиране на връзката“ и я постави тук",
            ).forEachIndexed { i, s ->
                Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) { Txt("${i + 1}", T.labelBold, c.onPrimary) }
                    Txt(s, T.bodyStrong, c.ink, Modifier.weight(1f))
                }
                if (i < 2) Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
            }
        }
        Txt("Можеш и направо: в Drive → Сподели → Готварник.", T.caption, c.inkMuted, Modifier.padding(horizontal = 6.dp))
        Column(Modifier.fillMaxWidth().clip(R18).background(c.primarySoft).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Txt("Линк към папката", T.labelBold, c.onPrimarySoft)
            Box(Modifier.fillMaxWidth().clip(R14).background(c.surface).padding(horizontal = 14.dp, vertical = 13.dp)) {
                if (link.isEmpty()) Txt("drive.google.com/drive/folders/…", T.body, c.inkMuted, maxLines = 1)
                BasicTextField(link, { link = it }, singleLine = true, textStyle = T.bodyStrong.copy(color = c.ink),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary), modifier = Modifier.fillMaxWidth())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Постави", { clip.getText()?.text?.let { link = it.trim() } }, Modifier.weight(1f), kind = BtnKind.Soft, icon = Ic.clipboard)
            PillButton("Зареди", { m.connectFolder(link) { ok -> if (ok) onConnected() } }, Modifier.weight(1.3f), icon = Ic.refresh, enabled = link.isNotBlank() && !m.busy)
        }
    }
}

@Composable
fun SettingsScreen(m: AppModel, onPickFiles: () -> Unit) {
    val c = LocalColors.current
    val s = m.settings
    var changing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(c.bg).verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 40.dp)) {
        Row(Modifier.padding(top = 16.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundIconButton(Ic.back, { m.back() }, c.surfaceSoft, c.ink)
            Txt("Настройки", T.big, c.ink)
        }

        // папка
        Column(Modifier.fillMaxWidth().card(c).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Ic.folder, c.primarySoft, c.onPrimarySoft)
                Column(Modifier.weight(1f)) {
                    if (s.folderId.isEmpty()) {
                        Txt("Няма свързана папка", T.heading, c.ink)
                        Txt("Рецептите се добавят ръчно", T.caption, c.inkMuted)
                    } else {
                        val n = m.recipes.count { it.source == "folder" }
                        Txt(s.folderName.ifEmpty { "Папка в Drive" }, T.heading, c.ink, maxLines = 1)
                        val t = if (s.lastSync > 0) SimpleDateFormat("d MMM, HH:mm", Locale("bg")).format(Date(s.lastSync)) else "—"
                        Txt("$n ${if (n == 1) "рецепта" else "рецепти"} · обновено $t", T.caption, c.inkMuted)
                    }
                }
            }
            if (s.folderId.isNotEmpty() && !changing) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Обнови сега", { m.refresh() }, Modifier.weight(1f), icon = Ic.refresh, compact = true, enabled = !m.busy)
                    PillButton("Смени папката", { changing = true }, Modifier.weight(1f), kind = BtnKind.Soft, compact = true)
                }
                PillButton("Откачи папката", { m.disconnectFolder() }, Modifier.fillMaxWidth(), kind = BtnKind.Danger, compact = true)
            }
        }
        if (s.folderId.isEmpty() || changing) {
            Spacer(Modifier.height(12.dp))
            FolderLinkForm(m, if (changing) "" else s.folderLink) { changing = false }
            if (changing) PillButton("Откажи", { changing = false }, Modifier.fillMaxWidth().padding(top = 8.dp), kind = BtnKind.Ghost)
        }

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().press(onPickFiles).card(c).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Tile(Ic.fileAdd, c.primarySoft, c.onPrimarySoft)
            Column(Modifier.weight(1f)) {
                Txt("Добави файлове", T.heading, c.ink)
                val n = m.recipes.count { it.source == "manual" }
                Txt("Google Docs, PDF, Word или текст · ръчно добавени: $n", T.caption, c.inkMuted)
            }
            Icon(Ic.chevron, c.inkMuted, 18.dp)
        }

        if (s.folderId.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            DriveCard(m)
        }
        Spacer(Modifier.height(12.dp))
        CatsCard(m)
        Spacer(Modifier.height(12.dp))
        NavCard(Ic.history, "История на готвенето", if (m.log.isEmpty()) "Още нищо не е сготвено" else "${m.log.size} ${if (m.log.size == 1) "готвене" else "готвения"}") { m.go(Screen.History) }
        val hiddenN = m.recipes.count { it.source == "folder" && it.sourceId in m.hidden }
        if (hiddenN > 0) {
            Spacer(Modifier.height(12.dp))
            NavCard(Ic.eyeOff, "Скрити рецепти", "$hiddenN от папката · докосни, за да ги върнеш") { m.go(Screen.Hidden) }
        }

        // изглед
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().card(c).padding(16.dp)) {
            Txt("Тема", T.heading, c.ink)
            Spacer(Modifier.height(10.dp))
            Segmented(listOf("Като телефона", "Светла", "Тъмна"), s.themeMode) { v -> m.updateSettings { it.copy(themeMode = v) } }
            Spacer(Modifier.height(16.dp))
            Txt("Цвят", T.heading, c.ink)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(Color(0xFF5B5FEF) to "Перивинкъл", Color(0xFF1B8069) to "Мента", Color(0xFFF2747F) to "Корал").forEachIndexed { i, (col, name) ->
                    val sel = s.palette == i
                    val ring by animateDpAsState(if (sel) 3.dp else 0.dp, label = "ring")
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(44.dp).press({ m.updateSettings { it.copy(palette = i) } }, scaleTo = 0.9f)
                                .then(if (ring > 0.5.dp) Modifier.border(ring, c.ink, CircleShape) else Modifier).padding(5.dp).clip(CircleShape).background(col),
                        )
                        Txt(name, T.caption, if (sel) c.ink else c.inkMuted)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().press({ m.updateSettings { it.copy(keepScreenOn = !it.keepScreenOn) } }, scaleTo = 0.99f).card(c).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Txt("Екранът не заспива при готвене", T.bodyStrong, c.ink)
                Txt("В режим „Готвя“", T.caption, c.inkMuted)
            }
            Toggle(s.keepScreenOn)
        }

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().press({ m.updateSettings { it.copy(voice = !it.voice) } }, scaleTo = 0.99f).card(c).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Tile(Ic.volume, c.primarySoft, c.onPrimarySoft)
            Column(Modifier.weight(1f)) {
                Txt("Чети стъпките на глас", T.bodyStrong, c.ink)
                Txt("Български глас в режим „Готвя“", T.caption, c.inkMuted)
            }
            Toggle(s.voice)
        }
        if (s.voice) {
            Spacer(Modifier.height(12.dp))
            KalinaCard(m)
        }
        Spacer(Modifier.height(12.dp))
        val micPerm = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
            if (ok) m.updateSettings { it.copy(listen = true) }
        }
        val ctx = androidx.compose.ui.platform.LocalContext.current
        Row(
            Modifier.fillMaxWidth().press({
                if (s.listen) m.updateSettings { it.copy(listen = false) }
                else if (ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) micPerm.launch(android.Manifest.permission.RECORD_AUDIO)
                else m.updateSettings { it.copy(listen = true) }
            }, scaleTo = 0.99f).card(c).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Tile(Ic.mic, c.primarySoft, c.onPrimarySoft)
            Column(Modifier.weight(1f)) {
                Txt("Гласови команди", T.bodyStrong, c.ink)
                Txt("„Следваща“, „назад“, „повтори“, „таймер“ – без да пипаш екрана", T.caption, c.inkMuted)
            }
            Toggle(s.listen)
        }

        // обновяване
        Spacer(Modifier.height(12.dp))
        UpdateCard(m)

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().clip(R22).background(c.primarySoft).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Ic.grid, c.onPrimarySoft, 22.dp)
            Txt("Уиджет: задръж празно място на началния екран → Уиджети → Готварник. Показва списъка за пазаруване с отметки.", T.label, c.ink, Modifier.weight(1f))
        }

        Spacer(Modifier.height(28.dp))
        Txt("Разработено от Ивайло Анастасов", T.label, c.inkMuted, Modifier.fillMaxWidth(), align = TextAlign.Center)
        Txt("версия ${BuildConfig.VERSION_NAME}", T.caption, c.inkMuted, Modifier.fillMaxWidth(), align = TextAlign.Center)
    }
}

@Composable
private fun UpdateCard(m: AppModel) {
    val c = LocalColors.current
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val st = m.update
    Column(Modifier.fillMaxWidth().card(c).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(Ic.download, if (st is UpdateState.Available) c.accent else c.primarySoft, if (st is UpdateState.Available) c.onAccent else c.onPrimarySoft)
            Column(Modifier.weight(1f)) {
                Txt(
                    when (st) {
                        is UpdateState.Available -> "Има нова версия ${st.r.versionName}"
                        UpdateState.Latest -> "Имаш последната версия"
                        is UpdateState.Downloading -> "Изтеглям… ${(st.p * 100).toInt()}%"
                        else -> "Нова версия"
                    }, T.heading, c.ink,
                )
                Txt(
                    when (st) {
                        UpdateState.Checking -> "Проверявам в GitHub…"
                        is UpdateState.Failed -> st.msg + " Сега: ${BuildConfig.VERSION_NAME}"
                        is UpdateState.Available -> "%.1f MB · инсталира се върху тази".format(st.r.sizeMb).replace('.', ',')
                        else -> "Сега: ${BuildConfig.VERSION_NAME}"
                    }, T.caption, if (st is UpdateState.Failed) c.danger else c.inkMuted,
                )
            }
            if (st == UpdateState.Checking) Spinner(c.primary)
        }
        if (st is UpdateState.Downloading) {
            Box(Modifier.fillMaxWidth().height(8.dp).clip(Pill).background(c.line)) {
                Box(Modifier.fillMaxWidth(st.p).height(8.dp).clip(Pill).background(c.primary))
            }
        }
        when (st) {
            is UpdateState.Available -> PillButton("Изтегли и инсталирай", { m.installUpdate(st.r) }, Modifier.fillMaxWidth(), icon = Ic.download)
            is UpdateState.Downloading, UpdateState.Checking -> {}
            is UpdateState.Failed -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Отвори в GitHub", { uri.openUri(bg.anastasov.gotvarnik.sys.Updater.PAGE) }, Modifier.weight(1.4f), icon = Ic.download)
                PillButton("Пак", { m.checkUpdate() }, Modifier.weight(1f), kind = BtnKind.Soft, icon = Ic.refresh)
            }
            else -> PillButton("Провери за нова версия", { m.checkUpdate() }, Modifier.fillMaxWidth(), kind = BtnKind.Soft, icon = Ic.refresh)
        }
    }
}

@Composable
fun NavCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    val c = LocalColors.current
    Row(
        Modifier.fillMaxWidth().press(onClick).card(c).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Tile(icon, c.primarySoft, c.onPrimarySoft)
        Column(Modifier.weight(1f)) {
            Txt(title, T.heading, c.ink)
            Txt(sub, T.caption, c.inkMuted)
        }
        Icon(Ic.chevron, c.inkMuted, 18.dp)
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalColors.current
    Row(Modifier.fillMaxWidth().clip(Pill).background(c.surfaceSoft).padding(4.dp)) {
        options.forEachIndexed { i, o ->
            val bg by animateColorAsState(if (i == selected) c.surface else Color.Transparent, label = "seg")
            Box(
                Modifier.weight(1f).press({ onSelect(i) }).clip(Pill).background(bg).padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Txt(o, T.labelBold, if (i == selected) c.ink else c.inkMuted, maxLines = 1) }
        }
    }
}

@Composable
fun Toggle(on: Boolean) {
    val c = LocalColors.current
    val x by animateDpAsState(if (on) 20.dp else 0.dp, androidx.compose.animation.core.spring(0.6f), label = "tg")
    val bg by animateColorAsState(if (on) c.primary else c.line, label = "tgb")
    Box(Modifier.width(48.dp).height(28.dp).clip(Pill).background(bg).padding(4.dp)) {
        Box(Modifier.offset(x = x).size(20.dp).clip(CircleShape).background(Color.White))
    }
}

/** Първо пускане: откъде да идват рецептите. */
@Composable
fun OnboardingScreen(m: AppModel, onPickFiles: () -> Unit) {
    val c = LocalColors.current
    var step by rememberSaveable { mutableStateOf(0) }
    var choice by rememberSaveable { mutableStateOf(0) }
    AnimatedContent(
        step, label = "onb",
        transitionSpec = {
            val d = if (targetState > initialState) 1 else -1
            (slideInHorizontally { it / 3 * d } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 * d } + fadeOut())
        },
    ) { st ->
        Box(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
            if (st == 0) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 90.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(48.dp))
                    AppMark(112.dp)
                    Spacer(Modifier.height(28.dp))
                    Txt("Добре дошъл в Готварник", T.display, c.ink, align = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Txt("Откъде да взимам рецептите?", T.body, c.inkMuted, align = TextAlign.Center)
                    Spacer(Modifier.height(28.dp))
                    OnbChoice(Ic.folder, "Папка в Google Drive", "Свързваш я веднъж, новите рецепти идват сами", choice == 0) { choice = 0 }
                    Spacer(Modifier.height(12.dp))
                    OnbChoice(Ic.fileAdd, "Ръчно, рецепта по рецепта", "Избираш файлове или ги споделяш от Drive", choice == 1) { choice = 1 }
                }
                PillButton("Напред", { step = choice + 1 }, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp))
            } else if (st == 1) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 90.dp)) {
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RoundIconButton(Ic.back, { step = 0 }, c.surface, c.ink)
                        Txt("Стъпка 2 от 2", T.labelBold, c.inkMuted)
                    }
                    Txt("Свържи папката", T.big, c.ink, Modifier.padding(start = 4.dp, top = 16.dp))
                    Txt("Три докосвания в приложението Drive:", T.body, c.inkMuted, Modifier.padding(start = 4.dp, top = 6.dp, bottom = 16.dp))
                    FolderLinkForm(m) { m.finishOnboarding() }
                }
                PillButton("Пропусни засега", { m.finishOnboarding() }, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp), kind = BtnKind.Ghost)
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 150.dp)) {
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RoundIconButton(Ic.back, { step = 0 }, c.surface, c.ink)
                        Txt("Стъпка 2 от 2", T.labelBold, c.inkMuted)
                    }
                    Txt("Добави рецепти", T.big, c.ink, Modifier.padding(start = 4.dp, top = 16.dp, bottom = 16.dp))
                    Column(Modifier.fillMaxWidth().card(c).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        HowRow(Ic.fileAdd, "От приложението", "„Избери файлове“ → Drive → папката → маркираш една или няколко рецепти.")
                        HowRow(Ic.share, "От Drive", "При рецептата: ⋮ → „Изпращане на копие“ (или „Сподели“) → Готварник.")
                        HowRow(Ic.text, "Като текст", "Сподели текста на рецепта от което и да е приложение към Готварник.")
                    }
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Избери файлове", onPickFiles, Modifier.fillMaxWidth(), icon = Ic.fileAdd)
                    PillButton("Към приложението", { m.finishOnboarding() }, Modifier.fillMaxWidth(), kind = BtnKind.Ghost)
                }
            }
        }
    }
}

@Composable
private fun OnbChoice(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    val br by animateColorAsState(if (selected) c.primary else Color.Transparent, label = "oc")
    Row(
        Modifier.fillMaxWidth().press(onClick).card(c).border(2.dp, br, R22).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Tile(icon, c.primarySoft, c.onPrimarySoft)
        Column(Modifier.weight(1f)) {
            Txt(title, T.heading, c.ink)
            Txt(sub, T.caption, c.inkMuted)
        }
        CheckDot(selected)
    }
}

@Composable
private fun HowRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String) {
    val c = LocalColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(icon, c.primarySoft, c.onPrimarySoft)
        Column(Modifier.weight(1f)) {
            Txt(title, T.heading, c.ink)
            Txt(text, T.body, c.inkMuted)
        }
    }
}

/** Иконката на приложението (лист и вилица), нарисувана в Compose. */
@Composable
fun AppMark(size: androidx.compose.ui.unit.Dp) {
    androidx.compose.foundation.Canvas(Modifier.size(size).clip(androidx.compose.foundation.shape.RoundedCornerShape(size * 0.28f)).background(Color(0xFF1E2140))) {
        val u = this.size.width / 64f
        drawRoundRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(12 * u, 10 * u), size = androidx.compose.ui.geometry.Size(30 * u, 42 * u), cornerRadius = androidx.compose.ui.geometry.CornerRadius(6 * u))
        val ink = Color(0xFF1E2140)
        val st = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.5f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        listOf(22f to 35f, 30f to 35f, 38f to 29f).forEach { (y, x2) ->
            drawLine(ink, androidx.compose.ui.geometry.Offset(19 * u, y * u), androidx.compose.ui.geometry.Offset(x2 * u, y * u), 3.5f * u, androidx.compose.ui.graphics.StrokeCap.Round)
        }
        val fork = androidx.compose.ui.graphics.Path().apply {
            moveTo(50 * u, 10 * u); lineTo(50 * u, 24 * u)
            arcTo(androidx.compose.ui.geometry.Rect(42 * u, 20 * u, 50 * u, 28 * u), 0f, 180f, false)
            lineTo(42 * u, 10 * u)
            moveTo(46 * u, 10 * u); lineTo(46 * u, 54 * u)
        }
        drawPath(fork, Color(0xFFFFB547), style = st)
    }
}

@Composable
private fun KalinaCard(m: AppModel) {
    val c = LocalColors.current
    val s = m.settings
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var key by rememberSaveable { mutableStateOf(s.azureKey) }
    var region by rememberSaveable { mutableStateOf(s.azureRegion) }
    var status by rememberSaveable { mutableStateOf("") }
    var testing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().card(c).padding(16.dp)) {
        Row(Modifier.fillMaxWidth().press({ m.updateSettings { it.copy(kalina = !it.kalina) } }, scaleTo = 0.99f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(Ic.volume, c.primarySoft, c.onPrimarySoft)
            Column(Modifier.weight(1f)) {
                Txt("Глас „Калина“", T.bodyStrong, c.ink)
                Txt("Женски глас · Microsoft Azure, като в „Тиха пауза“. Иска интернет; изречените стъпки се пазят.", T.caption, c.inkMuted)
            }
            Toggle(s.kalina)
        }
        if (s.kalina) {
            Spacer(Modifier.height(12.dp))
            Txt("Ключ от Azure (Speech)", T.label, c.inkMuted)
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().clip(R18).background(c.surfaceSoft).padding(14.dp)) {
                if (key.isEmpty()) Txt("Постави ключа тук", T.body, c.inkMuted)
                BasicTextField(
                    key, { key = it.trim(); m.updateSettings { st -> st.copy(azureKey = key) } }, singleLine = true,
                    textStyle = T.body.copy(color = c.ink), cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary),
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(10.dp))
            Txt("Регион", T.label, c.inkMuted)
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().clip(R18).background(c.surfaceSoft).padding(14.dp)) {
                BasicTextField(
                    region, { region = it.trim().lowercase(); m.updateSettings { st -> st.copy(azureRegion = region) } }, singleLine = true,
                    textStyle = T.body.copy(color = c.ink), cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))
            PillButton(if (testing) "Свързвам се…" else "Чуй Калина", {
                if (key.isBlank()) { status = "Първо постави ключа"; return@PillButton }
                testing = true; status = ""
                bg.anastasov.gotvarnik.sys.Kalina.test(ctx, key, region) { err -> testing = false; status = err ?: "Работи ✓" }
            }, Modifier.fillMaxWidth(), BtnKind.Soft, icon = Ic.play, enabled = !testing, compact = true)
            if (status.isNotEmpty()) Txt(status, T.caption, if (status.endsWith("✓")) c.success else c.danger, Modifier.padding(top = 8.dp))
            if (key.isBlank()) Txt("Без ключ чете гласът на телефона. Ключът е същият като за „Тиха пауза“ (Azure → Speech service → Keys and Endpoint).", T.caption, c.inkMuted, Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun DriveCard(m: AppModel) {
    val c = LocalColors.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var hook by rememberSaveable { mutableStateOf(m.settings.driveHook) }
    var status by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf(m.settings.driveHook.isEmpty()) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val manual = m.recipes.count { it.source == "manual" }
    Column(Modifier.fillMaxWidth().card(c).padding(16.dp)) {
        Row(Modifier.fillMaxWidth().press({ open = !open }, scaleTo = 0.99f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(Ic.folder, c.primarySoft, c.onPrimarySoft)
            Column(Modifier.weight(1f)) {
                Txt("Записвай рецептите в Drive", T.bodyStrong, c.ink)
                Txt(if (m.driveOn) "Включено – новите рецепти отиват в „${m.settings.folderName}“" else "Новите и променените рецепти – като Google Doc в папката", T.caption, c.inkMuted)
            }
            Icon(Ic.chevron, c.inkMuted, 18.dp)
        }
        if (open) {
            Spacer(Modifier.height(12.dp))
            Txt(
                "Веднъж, от компютър или телефон:\n" +
                    "1. Натисни „Копирай скрипта“.\n" +
                    "2. Отвори script.google.com → New project, изтрий всичко и постави.\n" +
                    "3. Deploy → New deployment → Web app. Execute as: Me, Who has access: Anyone → Deploy → разреши достъпа.\n" +
                    "4. Копирай линка (Web app URL) и го постави тук.",
                T.caption, c.ink,
            )
            Spacer(Modifier.height(10.dp))
            PillButton("Копирай скрипта", {
                val code = runCatching { ctx.assets.open("drive-script.js").use { String(it.readBytes()) } }.getOrDefault("")
                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Готварник скрипт", code))
                status = "Скриптът е копиран"
            }, Modifier.fillMaxWidth(), BtnKind.Soft, icon = Ic.clipboard, compact = true)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().clip(R18).background(c.surfaceSoft).padding(14.dp)) {
                if (hook.isEmpty()) Txt("https://script.google.com/macros/s/…/exec", T.body, c.inkMuted, maxLines = 1)
                BasicTextField(
                    hook, { hook = it.trim(); m.updateSettings { st -> st.copy(driveHook = hook) } }, singleLine = true,
                    textStyle = T.body.copy(color = c.ink), cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Провери", {
                    status = "Проверявам…"
                    scope.launch {
                        val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { bg.anastasov.gotvarnik.sys.DriveUp.ping(hook) }
                        status = if (ok) "Работи ✓" else "Не отговаря – провери линка и „Anyone“"
                    }
                }, Modifier.weight(1f), BtnKind.Ghost, compact = true, enabled = hook.isNotEmpty())
                if (manual > 0) PillButton(if (m.driveBusy) "Качвам…" else "Качи ръчните ($manual)", { m.pushAllManual() }, Modifier.weight(1f), compact = true, enabled = m.driveOn && !m.driveBusy)
            }
            if (status.isNotEmpty()) Txt(status, T.caption, if (status.endsWith("✓") || status.contains("копиран")) c.success else c.inkMuted, Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun CatsCard(m: AppModel) {
    val c = LocalColors.current
    var open by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().card(c).padding(16.dp)) {
        Row(Modifier.fillMaxWidth().press({ open = !open }, scaleTo = 0.99f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(Ic.tag, c.primarySoft, c.onPrimarySoft)
            Column(Modifier.weight(1f)) {
                Txt("Категории", T.bodyStrong, c.ink)
                Txt(m.cats.joinToString(" · ").ifEmpty { "Няма" }, T.caption, c.inkMuted, maxLines = 2)
            }
            Icon(Ic.chevron, c.inkMuted, 18.dp)
        }
        if (open) {
            Spacer(Modifier.height(8.dp))
            m.cats.forEachIndexed { i, cat ->
                val n = m.recipes.count { cat in m.catsOf(it) }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Txt(cat, T.body, c.ink, Modifier.weight(1f))
                    Txt("$n", T.caption, c.inkMuted)
                    if (i > 0) RoundIconButton(Ic.chevronUp, { m.moveCategory(cat, -1) }, c.surfaceSoft, c.ink, size = 34.dp)
                    RoundIconButton(Ic.close, { m.removeCategory(cat) }, c.surfaceSoft, c.danger, size = 34.dp)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(R18).background(c.surfaceSoft).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (name.isEmpty()) Txt("Нова категория", T.body, c.inkMuted, maxLines = 1)
                    BasicTextField(
                        name, { name = it }, singleLine = true, textStyle = T.body.copy(color = c.ink),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary), modifier = Modifier.fillMaxWidth(),
                    )
                }
                RoundIconButton(Ic.plus, { m.addCategory(name); name = "" }, if (name.isBlank()) c.surface else c.primary, if (name.isBlank()) c.inkMuted else c.onPrimary, size = 40.dp)
            }
            Txt("Рецепта без избрана категория получава отгатната. Слагаш категория от ⋮ на рецептата или със задържане.", T.caption, c.inkMuted, Modifier.padding(top = 8.dp))
        }
    }
}
