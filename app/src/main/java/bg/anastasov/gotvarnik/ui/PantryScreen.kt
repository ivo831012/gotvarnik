package bg.anastasov.gotvarnik.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import bg.anastasov.gotvarnik.data.Classify
import bg.anastasov.gotvarnik.data.Shopping

/** „Какво да сготвя?“ – отбелязваш какво имаш, рецептите се подреждат по това колко от продуктите имаш. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantryScreen(m: AppModel) {
    val c = LocalColors.current
    var query by rememberSaveable { mutableStateOf("") }
    var all by rememberSaveable { mutableStateOf(false) }

    // всички продукти: ключ → име за показване, колко рецепти го ползват
    val products = remember(m.recipes) {
        val names = LinkedHashMap<String, String>(); val cnt = HashMap<String, Int>()
        m.recipes.forEach { r ->
            val keys = Classify.productKeys(r)
            r.realIngredients.forEach { ing ->
                val k = Shopping.keyOf(ing.name)
                if (k in keys && k !in names) names[k] = ing.name.replace(Regex("""\s*\(.*?\)"""), "").trim().replaceFirstChar { it.uppercase() }
            }
            keys.forEach { cnt[it] = (cnt[it] ?: 0) + 1 }
        }
        names.keys.sortedWith(compareByDescending<String> { cnt[it] ?: 0 }.thenBy { names[it] }).map { it to names[it]!! }
    }
    val q = query.trim()
    val shown = products.filter { (k, n) -> q.isEmpty() || n.contains(q, true) || k.contains(q, true) }
        .let { l -> if (all || q.isNotEmpty()) l else (l.filter { it.first in m.pantry } + l.filter { it.first !in m.pantry }.take(24)).distinct() }

    data class Match(val r: bg.anastasov.gotvarnik.data.Recipe, val have: Int, val total: Int, val missing: List<String>)
    val matches = if (m.pantry.isEmpty()) emptyList() else m.recipes.map { r ->
        val keys = Classify.productKeys(r)
        val miss = keys.filter { !pantryHas(m.pantry, it) }
        val names = miss.map { k -> r.realIngredients.firstOrNull { Shopping.keyOf(it.name) == k }?.name?.replace(Regex("""\s*\(.*?\)"""), "")?.trim() ?: k }
        Match(r, keys.size - miss.size, keys.size, names)
    }.filter { it.have > 0 }.sortedWith(compareBy<Match> { it.missing.size }.thenByDescending { it.have })

    LazyColumn(Modifier.fillMaxSize().background(c.bg), contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(c.header)
                    .statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 22.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundIconButton(Ic.back, { m.back() }, c.onHeader.copy(alpha = 0.18f), c.onHeader)
                    Spacer(Modifier.weight(1f))
                    if (m.pantry.isNotEmpty()) PillButton("Изчисти", { m.clearPantry() }, kind = BtnKind.Ghost, compact = true)
                }
                Spacer(Modifier.height(14.dp))
                Txt("Какво да сготвя?", T.big, c.onHeader)
                Txt("Отбележи продуктите, които имаш вкъщи", T.label, c.onHeader.copy(alpha = 0.9f))
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth().height(46.dp).clip(Pill).background(c.surface).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Ic.search, c.inkMuted, 18.dp)
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Txt("Търси продукт…", T.body, c.inkMuted)
                        BasicTextField(query, { query = it }, singleLine = true, textStyle = T.body.copy(color = c.ink), cursorBrush = SolidColor(c.primary), modifier = Modifier.fillMaxWidth())
                    }
                    if (query.isNotEmpty()) Icon(Ic.close, c.inkMuted, 18.dp, Modifier.press({ query = "" }))
                }
            }
        }
        if (products.isEmpty()) {
            item { EmptyState(Ic.basket, "Още няма продукти", "Първо добави рецепти – продуктите им ще се появят тук.") }
            return@LazyColumn
        }
        item {
            FlowRow(
                Modifier.fillMaxWidth().padding(16.dp).animateContentSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                shown.forEach { (k, n) -> HaveChip(n, k in m.pantry) { m.togglePantry(k) } }
                if (q.isEmpty() && products.size > 24) {
                    Box(Modifier.press({ all = !all }).clip(Pill).padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Txt(if (all) "По-малко" else "Още ${products.size - shown.size}…", T.labelBold, c.primaryText)
                    }
                }
            }
        }
        if (m.pantry.isNotEmpty()) {
            item {
                Txt(
                    if (matches.isEmpty()) "Няма рецепта с тези продукти" else "Можеш да сготвиш",
                    T.heading, c.ink, Modifier.padding(start = 20.dp, top = 4.dp, bottom = 8.dp),
                )
            }
            items(matches, key = { it.r.id }) { mt ->
                val full = mt.missing.isEmpty()
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().press({ m.go(Screen.Detail(mt.r.id)) }).card(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RecipeArt(mt.r, m.u(mt.r.id).photo, 44.dp)
                        Column(Modifier.weight(1f)) {
                            Txt(mt.r.title, T.heading, c.ink, maxLines = 2)
                            Txt(
                                if (full) "Имаш всичко!" else "Имаш ${mt.have} от ${mt.total}",
                                T.labelBold, if (full) c.success else c.primaryText,
                            )
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(Pill).background(c.line)) {
                        Box(Modifier.fillMaxWidth(mt.have.toFloat() / mt.total.coerceAtLeast(1)).height(6.dp).clip(Pill).background(if (full) c.success else c.primary))
                    }
                    if (!full) {
                        Txt("Липсва: " + mt.missing.joinToString(", "), T.label, c.inkMuted, maxLines = 3)
                        PillButton(
                            "Липсващите в списъка", { mt.missing.forEach { m.addExtra(it) }; m.showToast("${mt.missing.size} в списъка за пазаруване") },
                            kind = BtnKind.Soft, icon = Ic.cart, compact = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HaveChip(text: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    val bg by animateColorAsState(if (on) c.primary else c.surface, label = "hc")
    val fg by animateColorAsState(if (on) c.onPrimary else c.ink, label = "hcf")
    Row(
        Modifier.press(onClick, scaleTo = 0.94f).clip(Pill).background(bg).padding(start = if (on) 10.dp else 14.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (on) Icon(Ic.check, fg, 14.dp)
        Txt(text, T.labelBold, fg, maxLines = 1)
    }
}
