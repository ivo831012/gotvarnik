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
    val items = Shopping.build(m.recipes, m.shop.selection)
    val todo = items.filter { it.key !in m.shop.checked }
    val got = items.filter { it.key in m.shop.checked }
    val sel = m.shop.selection.entries.mapNotNull { (id, k) -> m.recipe(id)?.let { it to k } }
    val progress by animateFloatAsState(if (items.isEmpty()) 0f else got.size.toFloat() / items.size, label = "pr")

    LazyColumn(Modifier.fillMaxSize().background(c.bg), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 120.dp)) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Txt("Пазаруване", T.big, c.ink)
                    Txt(
                        if (items.isEmpty()) "Списъкът е празен"
                        else "От ${sel.size} ${if (sel.size == 1) "рецепта" else "рецепти"} · ${got.size} от ${items.size} взети",
                        T.label, c.inkMuted,
                    )
                }
                if (items.isNotEmpty()) RoundIconButton(Ic.share, {
                    Sharer.shareText(ctx, Sharer.shoppingText(items, m.shop.checked, sel.map { it.first.title }), "За пазаруване")
                }, c.primarySoft, c.onPrimarySoft)
            }
        }
        if (items.isEmpty()) {
            item {
                EmptyState(Ic.cart, "Няма какво да купуваш", "Отвори рецепта и натисни „За пазаруване“. Продуктите от всички избрани рецепти се събират тук.") {
                    PillButton("Към рецептите", { m.tab(Screen.Home) }, icon = Ic.grid)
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
                        }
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
