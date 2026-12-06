package bg.anastasov.gotvarnik.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import bg.anastasov.gotvarnik.data.Classify
import bg.anastasov.gotvarnik.data.Recipe

@Composable
fun HomeScreen(m: AppModel, onAdd: () -> Unit) {
    val c = LocalColors.current
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    /** "all", "fav", "quick" или името на вида */
    var filter by rememberSaveable { mutableStateOf("all") }
    var actionsFor by remember { mutableStateOf<String?>(null) }

    val kinds = remember(m.shown) { m.shown.associate { it.id to Classify.kind(it) } }
    val mins = remember(m.shown) { m.shown.associate { it.id to Classify.minutes(it) } }
    val q = query.trim()
    val list = m.shown.sortedBy { it.title.lowercase() }.filter { r ->
        (q.isEmpty() || r.title.contains(q, true) || r.ingredients.any { it.name.contains(q, true) }) &&
            when (filter) {
                "all" -> true
                "fav" -> m.u(r.id).fav
                "quick" -> (mins[r.id] ?: Int.MAX_VALUE) <= 30
                else -> kinds[r.id]?.name == filter
            }
    }
    val kindCounts = kinds.values.groupingBy { it }.eachCount().toList().sortedByDescending { it.second }
    val anyFav = m.shown.any { m.u(it.id).fav }
    val anyQuick = mins.values.any { (it ?: Int.MAX_VALUE) <= 30 }
    val recent = m.shown.filter { m.u(it.id).lastCooked > 0 }.sortedByDescending { m.u(it.id).lastCooked }.take(8)
    val canCook = if (m.pantry.isEmpty()) 0 else m.shown.count { r ->
        val keys = Classify.productKeys(r); keys.isNotEmpty() && keys.count { k -> pantryHas(m.pantry, k) } * 2 >= keys.size
    }

    Box(Modifier.fillMaxSize()) {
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
                        .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 66.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedVisibility(!searching, Modifier.weight(1f), enter = fadeIn(), exit = fadeOut()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AppMark(42.dp)
                                Column {
                                    Txt("Готварник", T.title, c.onHeader)
                                    Txt(
                                        if (m.settings.folderName.isNotEmpty()) "Папка „${m.settings.folderName}“" else "Твоите рецепти",
                                        T.caption, c.onHeader.copy(alpha = 0.85f), maxLines = 1,
                                    )
                                }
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
                // „Какво да сготвя?“
                Row(
                    Modifier.align(Alignment.BottomCenter).offset(y = 44.dp).padding(horizontal = 16.dp).fillMaxWidth()
                        .press({ m.go(Screen.Pantry) }).card(c).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(48.dp).clip(R14).background(c.accent), contentAlignment = Alignment.Center) { Icon(Ic.basket, c.onAccent, 24.dp) }
                    Column(Modifier.weight(1f)) {
                        Txt("Какво да сготвя?", T.heading, c.ink, maxLines = 1)
                        val soonNames = m.soon.size
                        Txt(
                            if (soonNames > 0) "$soonNames ${if (soonNames == 1) "продукт изтича" else "продукта изтичат"} · виж какво да сготвиш"
                            else if (m.pantry.isEmpty()) "Отбележи какво имаш вкъщи"
                            else "Имаш ${m.pantry.size} ${if (m.pantry.size == 1) "продукт" else "продукта"} · $canCook ${if (canCook == 1) "рецепта става" else "рецепти стават"}",
                            T.caption, c.inkMuted, maxLines = 1,
                        )
                    }
                    Icon(Ic.chevron, c.inkMuted, 18.dp)
                }
            }
        }

        // място за плаващата карта
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(46.dp)) }

        // филтри
        if (m.shown.size > 1) item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow( contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { Chip("Всички", filter == "all") { filter = "all" } }
                if (anyFav || filter == "fav") item { Chip("♥ Любими", filter == "fav") { filter = if (filter == "fav") "all" else "fav" } }
                if (anyQuick) item { Chip("До 30 мин", filter == "quick") { filter = if (filter == "quick") "all" else "quick" } }
                kindCounts.forEach { (k, n) ->
                    item { Chip("${k.label} · $n", filter == k.name) { filter = if (filter == k.name) "all" else k.name } }
                }
            }
        }

        // последно готвени
        if (recent.isNotEmpty() && filter == "all" && q.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 4.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Txt("Последно готвени", T.heading, c.ink, Modifier.weight(1f))
                        Row(Modifier.press({ m.go(Screen.History) }).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Txt("История", T.labelBold, c.primaryText); Icon(Ic.chevron, c.primaryText, 16.dp)
                        }
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recent, key = { "r" + it.id }) { r ->
                            Row(
                                Modifier.width(210.dp).press({ m.go(Screen.Detail(r.id)) }).card(c, R18, 4.dp).padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                RecipeArt(r, m.u(r.id).photo, 40.dp, R10)
                                Column(Modifier.weight(1f)) {
                                    Txt(r.title, T.labelBold, c.ink, maxLines = 1)
                                    Txt(agoText(m.u(r.id).lastCooked), T.caption, c.inkMuted, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionTitle(
                when {
                    q.isNotEmpty() || filter != "all" -> "Намерени · ${list.size}"
                    else -> "Рецепти · ${m.shown.size}"
                },
                Modifier.padding(start = 20.dp, end = 16.dp, top = 4.dp),
            ) { PillButton("Добави", onAdd, kind = BtnKind.Soft, icon = Ic.plus, compact = true) }
        }
        if (m.shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(Ic.chef, "Още няма рецепти", "Свържи папка от Google Drive в Настройки или добави файлове с бутона „Добави“.") {
                    PillButton("Добави рецепта", onAdd, icon = Ic.plus)
                }
            }
        } else if (list.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Txt(if (q.isNotEmpty()) "Нищо не намерих за „$q“." else "Няма рецепти с този филтър.", T.body, c.inkMuted, Modifier.padding(24.dp), align = TextAlign.Center)
            }
        }
        items(list.size, key = { list[it].id }) { i ->
            val r = list[i]
            Appear(i, Modifier.padding(start = if (i % 2 == 0) 16.dp else 0.dp, end = if (i % 2 == 1) 16.dp else 0.dp)) {
                RecipeTile(m, r, mins[r.id]) { actionsFor = r.id }
            }
        }
    }
    RecipeActionsSheet(m, actionsFor?.let { m.recipe(it) }) { actionsFor = null }
    }
}

@Composable
private fun RecipeTile(m: AppModel, r: Recipe, minutes: Int?, onLong: () -> Unit) {
    val c = LocalColors.current
    val u = m.u(r.id)
    val photo = rememberPhoto(u.photo, 600)
    Column(Modifier.fillMaxWidth().heightIn(min = 150.dp).pressLong({ m.go(Screen.Detail(r.id)) }, onLong).card(c)) {
        if (photo != null) {
            Box(Modifier.fillMaxWidth().height(96.dp)) {
                Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Row(Modifier.align(Alignment.TopEnd).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { Badges(m, r) }
            }
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (photo == null) Row(verticalAlignment = Alignment.Top) {
                RecipeArt(r, "", 44.dp)
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { Badges(m, r) }
            }
            Txt(r.title, T.bodyStrong.copy(fontWeight = T.heading.fontWeight), c.ink, maxLines = 3)
            val time = minutes?.let { if (it >= 60) "${it / 60} ч" + (if (it % 60 > 0) " ${it % 60} мин" else "") else "$it мин" } ?: r.shortTime
            val sub = listOfNotNull(time, "${r.realIngredients.size} продукта".takeIf { r.realIngredients.isNotEmpty() }).joinToString(" · ")
            if (sub.isNotEmpty()) Txt(sub, T.caption, c.inkMuted, maxLines = 1)
            if (u.rating > 0) Stars(u.rating, 14.dp)
        }
    }
}

@Composable
private fun Badges(m: AppModel, r: Recipe) {
    val c = LocalColors.current
    if (m.u(r.id).fav) Box(Modifier.size(28.dp).clip(CircleShape).background(c.surface), contentAlignment = Alignment.Center) {
        Icon(Ic.heartFill, c.danger, 15.dp)
    }
    if (m.inShop(r.id)) Box(Modifier.size(28.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
        Icon(Ic.cart, c.onAccent, 16.dp)
    }
}

fun agoText(t: Long): String {
    val d = ((System.currentTimeMillis() - t) / 86_400_000L).toInt()
    return when {
        d <= 0 -> "готвено днес"
        d == 1 -> "готвено вчера"
        d < 7 -> "преди $d дни"
        d < 14 -> "преди седмица"
        d < 60 -> "преди ${d / 7} седмици"
        else -> "преди ${d / 30} месеца"
    }
}

/** Има ли продукта в килера: „яйца“ съвпада с „яйца“, „яйце“, „пресни яйца“… */
fun pantryHas(pantry: Set<String>, key: String): Boolean =
    key in pantry || pantry.any { p -> stem(p).let { s -> s.length >= 3 && (stem(key).startsWith(s) || key.split(' ').any { w -> stem(w) == s }) } }

private fun stem(w: String): String = w.trim().let { if (it.length > 4) it.dropLast(1) else it }
