package bg.anastasov.gotvarnik.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import bg.anastasov.gotvarnik.data.Shopping

@Composable
fun HomeScreen(m: AppModel, onAdd: () -> Unit) {
    val c = LocalColors.current
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    val list = m.recipes.sortedBy { it.title.lowercase() }.filter { r ->
        query.isBlank() || r.title.contains(query.trim(), true) || r.ingredients.any { it.name.contains(query.trim(), true) }
    }
    val shopItems = Shopping.build(m.recipes, m.shop.selection)
    val left = shopItems.count { it.key !in m.shop.checked }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().background(c.bg),
        contentPadding = PaddingValues(bottom = 110.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Box {
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                        .background(c.header).statusBarsPadding()
                        .padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 66.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedVisibility(!searching, Modifier.weight(1f), enter = fadeIn(), exit = fadeOut()) {
                            Column {
                                Txt("Готварник", T.title, c.onHeader)
                                Txt(
                                    if (m.settings.folderName.isNotEmpty()) "Папка „${m.settings.folderName}“" else "Твоите рецепти",
                                    T.caption, c.onHeader.copy(alpha = 0.85f), maxLines = 1,
                                )
                            }
                        }
                        AnimatedVisibility(searching, Modifier.weight(1f), enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                            Box(
                                Modifier.fillMaxWidth().height(44.dp).clip(Pill).background(c.surface).padding(horizontal = 16.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (query.isEmpty()) Txt("Рецепта или продукт…", T.body, c.inkMuted)
                                BasicTextField(
                                    query, { query = it }, singleLine = true,
                                    textStyle = T.body.copy(color = c.ink), cursorBrush = SolidColor(c.primary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (m.settings.folderId.isNotEmpty() && !searching) {
                            RoundIconButton(Ic.refresh, { m.refresh() }, c.onHeader.copy(alpha = 0.18f), c.onHeader)
                        }
                        RoundIconButton(
                            if (searching) Ic.close else Ic.search,
                            { if (searching) { searching = false; query = "" } else searching = true },
                            c.onHeader.copy(alpha = 0.18f), c.onHeader,
                        )
                    }
                }
                // плаваща карта с пазаруването
                Row(
                    Modifier.align(Alignment.BottomCenter).offset(y = 44.dp).padding(horizontal = 16.dp).fillMaxWidth()
                        .press({ m.tab(Screen.Shop) }).card(c).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(48.dp).clip(R14).background(c.accent), contentAlignment = Alignment.Center) { Icon(Ic.cart, c.onAccent, 24.dp) }
                    Column(Modifier.weight(1f)) {
                        if (m.shop.selection.isEmpty()) {
                            Txt("Списъкът за пазаруване е празен", T.heading, c.ink, maxLines = 1)
                            Txt("Отвори рецепта и натисни „В списъка“", T.caption, c.inkMuted, maxLines = 1)
                        } else {
                            Txt(if (left == 0) "Всичко е взето" else "$left ${if (left == 1) "продукт" else "продукта"} за купуване", T.heading, c.ink, maxLines = 1)
                            val names = m.shop.selection.keys.mapNotNull { m.recipe(it)?.title }
                            Txt("от " + names.joinToString(", "), T.caption, c.inkMuted, maxLines = 1)
                        }
                    }
                    Icon(Ic.chevron, c.inkMuted, 18.dp)
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionTitle(
                if (query.isBlank()) "Рецепти · ${m.recipes.size}" else "Намерени · ${list.size}",
                Modifier.padding(start = 20.dp, end = 16.dp, top = 62.dp),
            ) { PillButton("Добави", onAdd, kind = BtnKind.Soft, icon = Ic.plus, compact = true) }
        }
        if (m.recipes.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(Ic.chef, "Още няма рецепти", "Свържи папка от Google Drive в Настройки или добави файлове с бутона „Добави“.") {
                    PillButton("Добави рецепта", onAdd, icon = Ic.plus)
                }
            }
        } else if (list.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Txt("Нищо не намерих за „$query“.", T.body, c.inkMuted, Modifier.padding(24.dp), align = TextAlign.Center)
            }
        }
        items(list.size, key = { list[it].id }) { i ->
            val r = list[i]
            val (tbg, tfg) = tileColors(c, r.title)
            Appear(i, Modifier.padding(start = if (i % 2 == 0) 16.dp else 0.dp, end = if (i % 2 == 1) 16.dp else 0.dp)) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 150.dp).press({ m.go(Screen.Detail(r.id)) }).card(c).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.size(44.dp).clip(R14).background(tbg), contentAlignment = Alignment.Center) {
                            Txt(r.title.trim().take(1).uppercase(), T.title.copy(fontSize = T.heading.fontSize * 1.2f), tfg)
                        }
                        Spacer(Modifier.weight(1f))
                        if (m.inShop(r.id)) {
                            Box(Modifier.size(28.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                                Icon(Ic.cart, c.onAccent, 16.dp)
                            }
                        }
                    }
                    Txt(r.title, T.bodyStrong.copy(fontWeight = T.heading.fontWeight), c.ink, Modifier.weight(1f, fill = false), maxLines = 3)
                    val sub = listOfNotNull(r.shortTime, "${r.realIngredients.size} продукта".takeIf { r.realIngredients.isNotEmpty() }).joinToString(" · ")
                    if (sub.isNotEmpty()) Txt(sub, T.caption, c.inkMuted, maxLines = 1)
                }
            }
        }
    }
}
