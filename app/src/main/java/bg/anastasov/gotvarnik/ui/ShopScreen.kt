package bg.anastasov.gotvarnik.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import bg.anastasov.gotvarnik.data.Shopping
import bg.anastasov.gotvarnik.share.Sharer

@Composable
fun ShopScreen(m: AppModel) {
    val c = LocalColors.current
    val ctx = LocalContext.current
    val items = Shopping.full(m.recipes, m.shop)
    var extra by rememberSaveable { mutableStateOf("") }
    val awake = m.settings.shopAwake
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(awake) {
        val old = view.keepScreenOn
        if (awake) view.keepScreenOn = true
        onDispose { view.keepScreenOn = old }
    }
    val todo = items.filter { it.key !in m.shop.checked }
    val got = items.filter { it.key in m.shop.checked }
    val sel = m.shop.selection.entries.mapNotNull { (id, k) -> m.recipe(id)?.let { it to k } }
    val progress by animateFloatAsState(if (items.isEmpty()) 0f else got.size.toFloat() / items.size, label = "pr")

    LazyColumn(Modifier.fillMaxSize().background(c.bg), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 40.dp)) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundIconButton(Ic.back, { m.back() }, c.surfaceSoft, c.ink)
                Column(Modifier.weight(1f)) {
                    Txt("Пазаруване", T.big, c.ink)
                    Txt(
                        if (items.isEmpty()) "Списъкът е празен"
                        else (if (sel.isNotEmpty()) "От ${sel.size} ${if (sel.size == 1) "рецепта" else "рецепти"} · " else "") + "${got.size} от ${items.size} взети",
                        T.label, c.inkMuted,
                    )
                }
                if (items.isNotEmpty()) RoundIconButton(Ic.share, {
                    Sharer.shareText(ctx, Sharer.shoppingText(items, m.shop.checked, sel.map { it.first.title }), "За пазаруване")
                }, c.primarySoft, c.onPrimarySoft)
            }
        }
        if (items.isNotEmpty()) item {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    if (awake) "Пазарувам…" else "Пазарувам", { m.updateSettings { it.copy(shopAwake = !it.shopAwake) }; if (!awake) m.showToast("Екранът няма да заспи, докато пазаруваш") },
                    Modifier.weight(1f), kind = if (awake) BtnKind.Primary else BtnKind.Soft, icon = if (awake) Ic.check else Ic.basket, compact = true,
                )
                PillButton("Viber", { Sharer.shareViber(ctx, Sharer.shoppingText(items, m.shop.checked, sel.map { it.first.title })) },
                    Modifier.weight(1f), kind = BtnKind.Soft, icon = Ic.share, compact = true)
            }
        }
        item {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().card(c, R18, 3.dp).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    if (extra.isEmpty()) Txt("Добави продукт, напр. хляб", T.body, c.inkMuted)
                    BasicTextField(
                        extra, { extra = it }, singleLine = true, textStyle = T.body.copy(color = c.ink), cursorBrush = SolidColor(c.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { m.addExtra(extra); extra = "" }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                RoundIconButton(Ic.plus, { m.addExtra(extra); extra = "" }, if (extra.isBlank()) c.surfaceSoft else c.primary, if (extra.isBlank()) c.inkMuted else c.onPrimary, size = 40.dp)
            }
        }
        if (items.isEmpty()) {
            item {
                EmptyState(Ic.cart, "Няма какво да купуваш", "Отвори рецепта и натисни „Пазаруване“ или добави продукт горе. Може и от „Меню“ – цялата седмица наведнъж.") {
                    PillButton("Към рецептите", { m.open(Screen.Home) }, icon = Ic.grid)
                }
            }
            return@LazyColumn
        }
        item {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().height(8.dp).clip(Pill).background(c.line)) {
                Box(Modifier.fillMaxWidth(progress).height(8.dp).clip(Pill).background(c.primary))
            }
        }
        items(sel, key = { "m" + it.first.id }) { (r, k) ->
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().card(c, R18, 3.dp).padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Txt(r.title, T.labelBold.copy(fontSize = T.body.fontSize * 0.95f), c.ink, Modifier.weight(1f).press({ m.go(Screen.Detail(r.id)) }, scaleTo = 0.99f), maxLines = 1)
                RoundIconButton(if (k <= 1) Ic.close else Ic.minus, { m.setMultiplier(r.id, k - 1) }, c.primarySoft, c.onPrimarySoft, size = 34.dp)
                Txt("×$k", T.heading, c.ink, Modifier.width(34.dp), align = TextAlign.Center)
                RoundIconButton(Ic.plus, { m.setMultiplier(r.id, k + 1) }, c.primarySoft, c.onPrimarySoft, size = 34.dp)
            }
        }
        item {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().card(c).animateContentSize().padding(horizontal = 14.dp, vertical = 4.dp)) {
                (todo + got).forEachIndexed { i, it ->
                    val on = it.key in m.shop.checked
                    Row(
                        Modifier.fillMaxWidth().press({ m.toggleChecked(it.key) }, scaleTo = 0.99f).padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CheckDot(on, 24.dp)
                        Column(Modifier.weight(1f)) {
                            Txt(it.name, T.bodyStrong, if (on) c.inkMuted else c.ink, strike = on)
                            val longQty = it.qty.length > 16
                            if (longQty) Txt(it.qty, T.caption, if (on) c.inkMuted else c.primaryText)
                            if (it.from.size > 1) Txt(it.from.joinToString(" · "), T.caption, c.inkMuted, maxLines = 1)
                            if (it.key.startsWith("x:")) Txt("добавено от теб", T.caption, c.inkMuted, maxLines = 1)
                        }
                        if (it.key.startsWith("x:")) Icon(Ic.close, c.inkMuted, 18.dp, Modifier.press({ m.removeExtra(it.name) }, scaleTo = 0.8f))
                        if (it.qty.isNotEmpty() && it.qty.length <= 16) Txt(it.qty, T.labelBold, if (on) c.inkMuted else c.primaryText, Modifier.weight(0.7f, fill = false), align = TextAlign.End)
                    }
                    if (i < items.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                }
            }
        }
        item {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Отмаркирай", { m.clearChecked() }, Modifier.weight(1f), kind = BtnKind.Soft, enabled = got.isNotEmpty())
                PillButton("Изчисти всичко", { m.clearShop() }, Modifier.weight(1f), kind = BtnKind.Danger)
            }
        }
    }
}
