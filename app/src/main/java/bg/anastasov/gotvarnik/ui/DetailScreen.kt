package bg.anastasov.gotvarnik.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import bg.anastasov.gotvarnik.data.Classify
import bg.anastasov.gotvarnik.data.Qty
import bg.anastasov.gotvarnik.data.Recipe
import bg.anastasov.gotvarnik.sys.Photos
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.roundToInt
import bg.anastasov.gotvarnik.share.Sharer

@Composable
fun DetailScreen(m: AppModel, r: Recipe) {
    val c = LocalColors.current
    val ctx = LocalContext.current
    var tab by rememberSaveable(r.id) { mutableStateOf(if (r.ingredients.isEmpty() && r.steps.isNotEmpty()) 1 else 0) }
    var have by remember(r.id) { mutableStateOf(setOf<Int>()) }
    var done by remember(r.id) { mutableStateOf(setOf<Int>()) }
    var sheet by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var photoSheet by remember { mutableStateOf(false) }
    var menuSheet by remember { mutableStateOf(false) }
    var actions by remember { mutableStateOf(false) }
    val u = m.u(r.id)
    val base = remember(r.id) { Classify.portions(r) }
    var portions by rememberSaveable(r.id) { mutableStateOf(base ?: 1) }
    val k = if (base != null) portions.toDouble() / base else portions.toDouble()
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) m.setPhoto(r.id, Photos.cameraUri(ctx)) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let { m.setPhoto(r.id, it) } }
    val photo = rememberPhoto(u.photo, 1200)
    // без своя снимка – първата снимка от документа в Drive
    val docImg = if (u.photo.isEmpty()) r.images.firstOrNull() else null
    val hasBanner = photo != null || docImg != null
    androidx.compose.runtime.LaunchedEffect(r.id, r.stub) { if (r.stub) m.loadDoc(r.id) }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 120.dp)) {
            // шапка
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(c.header).padding(bottom = 24.dp),
            ) {
                Box(Modifier.fillMaxWidth()) {
                    if (hasBanner) {
                        if (photo != null) Image(photo, null, Modifier.fillMaxWidth().height(260.dp), contentScale = ContentScale.Crop)
                        else NetImage(docImg!!, Modifier.fillMaxWidth().height(260.dp), 1000) { ArtPlaceholder(r, 64.dp) }
                        Box(Modifier.fillMaxWidth().height(260.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent, Color.Transparent, c.header))))
                    }
                    Row(Modifier.statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val btnBg = if (hasBanner) Color.Black.copy(alpha = 0.35f) else c.onHeader.copy(alpha = 0.18f)
                        val btnFg = if (hasBanner) Color.White else c.onHeader
                        RoundIconButton(Ic.back, { m.back() }, btnBg, btnFg)
                        Spacer(Modifier.weight(1f))
                        RoundIconButton(if (u.fav) Ic.heartFill else Ic.heart, { m.toggleFav(r.id) }, btnBg, if (u.fav) Color(0xFFFF6B7A) else btnFg)
                        RoundIconButton(Ic.camera, { photoSheet = true }, btnBg, btnFg)
                        RoundIconButton(Ic.share, { sheet = true }, btnBg, btnFg)
                        RoundIconButton(Ic.more, { actions = true }, btnBg, btnFg)
                    }
                }
                Column(Modifier.padding(start = 20.dp, end = 16.dp)) {
                Spacer(Modifier.height(if (hasBanner) 0.dp else 14.dp))
                Txt(r.title, T.big, c.onHeader)
                if (r.meta.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        r.meta.forEach { mt ->
                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Ic.clock, c.onHeader.copy(alpha = 0.85f), 16.dp, Modifier.padding(top = 2.dp))
                                Txt("${mt.key}: ${mt.value}", T.label, c.onHeader.copy(alpha = 0.92f))
                            }
                        }
                    }
                }
                r.intro.forEach { Spacer(Modifier.height(8.dp)); Txt(it, T.body, c.onHeader.copy(alpha = 0.92f)) }
                if (u.rating > 0 || u.lastCooked > 0) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (u.rating > 0) Box(Modifier.clip(Pill).background(c.surface).padding(horizontal = 10.dp, vertical = 6.dp)) { Stars(u.rating, 16.dp) }
                        if (u.lastCooked > 0) Txt(agoText(u.lastCooked).replaceFirstChar { it.uppercase() }, T.labelBold, c.onHeader.copy(alpha = 0.9f))
                    }
                }
                }
            }

            if (u.note.isNotEmpty()) {
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).fillMaxWidth().clip(R22).background(c.primarySoft).padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Ic.pencil, c.onPrimarySoft, 20.dp)
                    Column {
                        Txt("ТВОЯТА БЕЛЕЖКА", T.kicker, c.onPrimarySoft)
                        Txt(u.note, T.body, c.ink)
                    }
                }
            }

            if (r.stub) DocLoading(m, r)

            // порции
            if (r.realIngredients.isNotEmpty()) {
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).fillMaxWidth().card(c, R18, 4.dp).padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Txt(if (base != null) "Порции" else "Количество", T.bodyStrong, c.ink)
                        Txt(
                            if (base != null) (if (portions == base) "както е в рецептата" else "от $base в рецептата") else (if (portions == 1) "както е в рецептата" else "×$portions от рецептата"),
                            T.caption, c.inkMuted,
                        )
                    }
                    RoundIconButton(Ic.minus, { if (portions > 1) portions-- }, c.primarySoft, c.onPrimarySoft, size = 36.dp)
                    Txt(if (base != null) "$portions" else "×$portions", T.title, c.ink, Modifier.padding(horizontal = 4.dp), align = TextAlign.Center)
                    RoundIconButton(Ic.plus, { if (portions < 40) portions++ }, c.primarySoft, c.onPrimarySoft, size = 36.dp)
                }
            }

            // хранителна стойност
            val nut = remember(r) { bg.anastasov.gotvarnik.data.Nutrition.of(r) }
            if (nut.known > 0 && nut.kcal > 0) {
                val per = base?.let { it.toDouble() } ?: 1.0
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp).fillMaxWidth().clip(R18).background(c.surfaceSoft).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Ic.flame, c.primaryText, 20.dp)
                    Column(Modifier.weight(1f)) {
                        fun g(v: Int) = (v / per).roundToInt()
                        Txt("≈ ${g(nut.kcal)} ккал", T.bodyStrong, c.ink)
                        Txt(
                            "Белтъчини ${g(nut.protein)} г · Въглехидрати ${g(nut.carbs)} г (захари ${g(nut.sugar)} г) · Мазнини ${g(nut.fat)} г · Фибри ${g(nut.fiber)} г",
                            T.caption, c.ink,
                        )
                        Txt(
                            (if (base != null) "на порция" else "за цялата рецепта") + " · приблизително" +
                                (if (nut.known < nut.total) ", по ${nut.known} от ${nut.total} продукта" else ""),
                            T.caption, c.inkMuted,
                        )
                    }
                }
            }

            // снимките от документа
            val gallery = if (docImg != null) r.images.drop(1) else r.images
            if (gallery.isNotEmpty()) Gallery(gallery)

            // раздели
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Продукти · ${r.realIngredients.size}", tab == 0) { tab = 0 }
                Chip("Приготвяне · ${r.steps.size}", tab == 1) { tab = 1 }
            }

            AnimatedContent(
                tab, label = "tab",
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(280)) { it / 5 * dir } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220)) { -it / 5 * dir } + fadeOut(tween(160)))
                },
            ) { t ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (t == 0) {
                        if (r.ingredients.isEmpty()) { if (!r.stub) Txt("Не открих списък с продукти в тази рецепта.", T.body, c.inkMuted, Modifier.padding(8.dp)) }
                        else Column(Modifier.fillMaxWidth().card(c).padding(horizontal = 16.dp, vertical = 4.dp)) {
                            r.ingredients.forEachIndexed { i, ing ->
                                if (ing.isGroup) {
                                    Txt(ing.name.uppercase(), T.kicker, c.primaryText, Modifier.padding(top = 14.dp, bottom = 4.dp))
                                } else {
                                    val on = i in have
                                    Row(
                                        Modifier.fillMaxWidth().press({ have = if (on) have - i else have + i }, scaleTo = 0.99f).padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        CheckDot(on, round = false)
                                        val main0 = Qty.main(ing.qty)
                                        val main = Qty.scale(main0, k)
                                        val note = ing.qty.removePrefix(main0).trim().trimStart(',', ';').trim().let { n ->
                                            if (n.startsWith("(") && n.indexOf(')') == n.length - 1) n.substring(1, n.length - 1) else n
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Txt(ing.name, T.bodyStrong, if (on) c.inkMuted else c.ink, strike = on)
                                            if (note.isNotEmpty()) Txt(note, T.caption, c.inkMuted)
                                        }
                                        if (main.isNotEmpty()) Txt(main, T.labelBold, c.primaryText, Modifier.weight(0.5f, fill = false), align = androidx.compose.ui.text.style.TextAlign.End)
                                    }
                                    if (i < r.ingredients.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                                }
                            }
                        }
                        if (r.ingredients.isNotEmpty()) Txt("Докосни продукт, който вече имаш вкъщи.", T.caption, c.inkMuted, Modifier.padding(start = 6.dp))
                    } else {
                        if (r.steps.isEmpty() && !r.stub) Txt("Не открих стъпки в тази рецепта.", T.body, c.inkMuted, Modifier.padding(8.dp))
                        r.steps.forEachIndexed { i, st ->
                            val d = i in done
                            val numBg by animateColorAsState(if (d) c.primary else c.primarySoft, label = "n")
                            Appear(i) {
                                Row(
                                    Modifier.fillMaxWidth().press({ done = if (d) done - i else done + i }, scaleTo = 0.98f)
                                        .graphicsLayer { alpha = if (d) 0.6f else 1f }.card(c).padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(Modifier.size(32.dp).clip(CircleShape).background(numBg), contentAlignment = Alignment.Center) {
                                        if (d) Icon(Ic.check, c.onPrimary, 16.dp) else Txt("${i + 1}", T.labelBold.copy(fontSize = T.body.fontSize), c.onPrimarySoft)
                                    }
                                    Column(Modifier.weight(1f)) {
                                        if (st.title.isNotEmpty()) Txt(st.title, T.bodyStrong.copy(fontWeight = T.heading.fontWeight), c.ink)
                                        Txt(st.text, T.body.copy(fontSize = T.label.fontSize * 1.08f), if (st.title.isEmpty()) c.ink else c.inkMuted)
                                    }
                                }
                            }
                        }
                    }
                    if (r.notes.isNotEmpty() && (t == 1 || r.steps.isEmpty())) {
                        Column(Modifier.fillMaxWidth().clip(R22).background(c.primarySoft).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Txt("БЕЛЕЖКИ", T.kicker, c.onPrimarySoft)
                            r.notes.forEach { Txt(it, T.body, c.ink) }
                        }
                    }
                }
            }
        }

        // долни бутони
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, c.bg, c.bg)))
                .navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val inShop = m.inShop(r.id)
                PillButton(
                    if (inShop) "В списъка" else "Купи", { m.toggleShop(r, k.let { x -> if (x > 1) x.roundToInt() else 1 }) }, Modifier.weight(1f),
                    kind = BtnKind.Soft, icon = if (inShop) Ic.check else Ic.cart,
                )
                Box(Modifier.size(52.dp).press({ menuSheet = true }, scaleTo = 0.9f).clip(CircleShape).background(c.primarySoft), contentAlignment = Alignment.Center) {
                    Icon(Ic.calendar, c.onPrimarySoft, 22.dp)
                }
                if (r.steps.isNotEmpty()) PillButton("Готвя", { m.go(Screen.Cook(r.id)) }, Modifier.weight(1f), icon = Ic.play)
            }
        }

        BottomSheet(sheet, { sheet = false }) {
            Txt("Сподели „${r.title}“", T.title, c.ink, Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp), maxLines = 2)
            SheetOption(Ic.image, "Като картинка", "Карта с продукти и стъпки") { sheet = false; Sharer.shareImage(ctx, r) }
            SheetOption(Ic.text, "Като текст", "Подреден, за чат или бележки") { sheet = false; Sharer.shareText(ctx, Sharer.recipeText(r), r.title) }
            SheetOption(Ic.pdf, "Като PDF", "За печат или имейл") { sheet = false; Sharer.sharePdf(ctx, r) }
            SheetOption(Ic.cart, "Само продуктите", "Списък за пазаруване") { sheet = false; Sharer.shareText(ctx, Sharer.productsText(r), r.title) }
        }
        RecipeActionsSheet(m, if (actions) r else null) { actions = false }
        BottomSheet(photoSheet, { photoSheet = false }) {
            Txt("Снимка на ястието", T.title, c.ink, Modifier.padding(start = 4.dp, top = 4.dp))
            SheetOption(Ic.camera, "Снимай", "С камерата на телефона") {
                photoSheet = false
                runCatching { Photos.cameraFile(ctx).delete(); camera.launch(Photos.cameraUri(ctx)) }.onFailure { m.error = "Камерата не се отвори." }
            }
            SheetOption(Ic.image, "Избери снимка", "От галерията или от Google Drive") { photoSheet = false; gallery.launch("image/*") }
            if (u.photo.isNotEmpty()) SheetOption(Ic.trash, "Махни снимката", "Връща иконката", danger = true) { photoSheet = false; m.removePhoto(r.id) }
        }
        BottomSheet(menuSheet, { menuSheet = false }) {
            Txt("Кога ще го готвиш?", T.title, c.ink, Modifier.padding(start = 4.dp, top = 4.dp))
            (0..6).forEach { d ->
                val (name, date) = dayLabel(d)
                val inDay = r.id in m.menu[dayKey(d)].orEmpty()
                Row(
                    Modifier.fillMaxWidth().press({ if (inDay) m.removeFromMenu(dayKey(d), r.id) else m.addToMenu(dayKey(d), r.id); menuSheet = false })
                        .card(c, R18, 3.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Txt(name, T.bodyStrong, c.ink, Modifier.weight(1f))
                    Txt(date, T.label, c.inkMuted)
                    if (inDay) Icon(Ic.check, c.primary, 20.dp, Modifier.padding(start = 10.dp))
                }
            }
        }
        BottomSheet(confirmDelete, { confirmDelete = false }) {
            Txt("Да премахна ли „${r.title}“?", T.title, c.ink, Modifier.padding(4.dp))
            Txt("Рецептата ще изчезне от приложението. Оригиналът в Drive не се пипа.", T.body, c.inkMuted, Modifier.padding(horizontal = 4.dp))
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Откажи", { confirmDelete = false }, Modifier.weight(1f), kind = BtnKind.Ghost)
                PillButton("Премахни", { confirmDelete = false; m.delete(r); m.back() }, Modifier.weight(1f), kind = BtnKind.Danger, icon = Ic.trash)
            }
        }
    }
}

/** Рецепта от Drive, която още се тегли (или не стана). */
@Composable
private fun DocLoading(m: AppModel, r: Recipe) {
    val c = LocalColors.current
    val err = m.loadErr[r.id]
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).fillMaxWidth().card(c).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (err == null) {
            Spinner(c.primary)
            Txt("Зареждам рецептата от Google Drive…", T.body, c.inkMuted, align = TextAlign.Center)
        } else {
            Icon(Ic.cloud, c.danger, 28.dp)
            Txt(err, T.body, c.ink, align = TextAlign.Center)
            PillButton("Опитай пак", { m.loadDoc(r.id) }, icon = Ic.refresh, compact = true)
        }
    }
}

/** „Снимки“ – умалени, зареждат се, когато се покажат; докосване – на цял екран. */
@Composable
private fun Gallery(images: List<String>) {
    val c = LocalColors.current
    var open by remember { mutableStateOf<String?>(null) }
    Txt("СНИМКИ", T.kicker, c.primaryText, Modifier.padding(start = 22.dp, top = 18.dp, bottom = 8.dp))
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(images.size) { i ->
            val src = images[i]
            NetImage(src, Modifier.size(150.dp, 120.dp).clip(RoundedCornerShape(16.dp)).press({ open = src }, scaleTo = 0.97f), 500) {
                Box(Modifier.fillMaxSize().background(c.surfaceSoft))
            }
        }
    }
    open?.let { src ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { open = null }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).press({ open = null }, scaleTo = 1f), contentAlignment = Alignment.Center) {
                NetImage(src, Modifier.fillMaxSize(), 1000, ContentScale.Fit)
            }
        }
    }
}
