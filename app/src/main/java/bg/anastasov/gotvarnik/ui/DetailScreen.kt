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
import bg.anastasov.gotvarnik.data.Recipe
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

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 120.dp)) {
            // шапка
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(c.header).statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundIconButton(Ic.back, { m.back() }, c.onHeader.copy(alpha = 0.18f), c.onHeader)
                    Spacer(Modifier.weight(1f))
                    RoundIconButton(Ic.share, { sheet = true }, c.onHeader.copy(alpha = 0.18f), c.onHeader)
                }
                Spacer(Modifier.height(14.dp))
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
            }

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
                        if (r.ingredients.isEmpty()) Txt("Не открих списък с продукти в тази рецепта.", T.body, c.inkMuted, Modifier.padding(8.dp))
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
                                        val main = bg.anastasov.gotvarnik.data.Qty.main(ing.qty)
                                        val note = ing.qty.removePrefix(main).trim().trimStart(',', ';').trim().let { n ->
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
                        if (r.steps.isEmpty()) Txt("Не открих стъпки в тази рецепта.", T.body, c.inkMuted, Modifier.padding(8.dp))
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
                    if (inShop) "В списъка" else "За пазаруване", { m.toggleShop(r) }, Modifier.weight(1f),
                    kind = BtnKind.Soft, icon = if (inShop) Ic.check else Ic.cart,
                )
                if (r.steps.isNotEmpty()) PillButton("Готвя", { m.go(Screen.Cook(r.id)) }, Modifier.weight(1f), icon = Ic.play)
            }
        }

        BottomSheet(sheet, { sheet = false }) {
            Txt("Сподели „${r.title}“", T.title, c.ink, Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp), maxLines = 2)
            SheetOption(Ic.image, "Като картинка", "Карта с продукти и стъпки") { sheet = false; Sharer.shareImage(ctx, r) }
            SheetOption(Ic.text, "Като текст", "Подреден, за чат или бележки") { sheet = false; Sharer.shareText(ctx, Sharer.recipeText(r), r.title) }
            SheetOption(Ic.pdf, "Като PDF", "За печат или имейл") { sheet = false; Sharer.sharePdf(ctx, r) }
            SheetOption(Ic.cart, "Само продуктите", "Списък за пазаруване") { sheet = false; Sharer.shareText(ctx, Sharer.productsText(r), r.title) }
            if (r.source == "manual") {
                SheetOption(Ic.trash, "Премахни от Готварник", "Файлът в Drive остава", danger = true) { sheet = false; confirmDelete = true }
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
