package bg.anastasov.gotvarnik.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import bg.anastasov.gotvarnik.data.Classify
import java.util.Calendar
import kotlin.math.ceil

@Composable
fun SubHeader(m: AppModel, title: String, sub: String, trailing: @Composable () -> Unit = {}) {
    val c = LocalColors.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(c.header)
            .statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Ic.back, { m.back() }, c.onHeader.copy(alpha = 0.18f), c.onHeader)
            Spacer(Modifier.weight(1f))
            trailing()
        }
        Spacer(Modifier.height(14.dp))
        Txt(title, T.big, c.onHeader)
        Txt(sub, T.label, c.onHeader.copy(alpha = 0.9f))
    }
}

@Composable
internal fun Stepper(label: String, sub: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val c = LocalColors.current
    Row(
        Modifier.fillMaxWidth().card(c, R18, 4.dp).padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Txt(label, T.bodyStrong, c.ink)
            Txt(sub, T.caption, c.inkMuted)
        }
        RoundIconButton(Ic.minus, onMinus, c.primarySoft, c.onPrimarySoft, size = 36.dp)
        Txt(value, T.title, c.ink, Modifier.width(72.dp), align = TextAlign.Center)
        RoundIconButton(Ic.plus, onPlus, c.primarySoft, c.onPrimarySoft, size = 36.dp)
    }
}

private fun hm(min: Int): String { val x = ((min % 1440) + 1440) % 1440; return "%d:%02d".format(x / 60, x % 60) }

/** Режим „Гости“: няколко ястия за много хора – продукти и кога да започнеш всяко. */
@Composable
fun GuestsScreen(m: AppModel) {
    val c = LocalColors.current
    var people by rememberSaveable { mutableIntStateOf(6) }
    var serve by rememberSaveable { mutableIntStateOf(19 * 60) }
    var picked by rememberSaveable { mutableStateOf(listOf<String>()) }
    val recipes = m.shown.sortedWith(compareByDescending<bg.anastasov.gotvarnik.data.Recipe> { it.id in picked }.thenByDescending { m.u(it.id).fav }.thenBy { it.title.lowercase() })
    val sel = picked.mapNotNull { m.recipe(it) }

    LazyColumn(Modifier.fillMaxSize().background(c.bg), contentPadding = PaddingValues(bottom = 40.dp)) {
        item { SubHeader(m, "Гости", "Избери ястията – ще сметна продуктите и кога да започнеш всяко") }
        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Stepper("Колко души", "Продуктите се умножават по порциите", "$people", { if (people > 1) people-- }, { if (people < 60) people++ })
                Stepper("Сервираш в", "Всичко да е готово по едно време", hm(serve), { serve -= 15 }, { serve += 15 })
            }
        }
        if (sel.isNotEmpty()) {
            item {
                Column(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(R22)
                        .background(Brush.linearGradient(listOf(c.primary, c.primary.copy(alpha = 0.85f)))).padding(18.dp).animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Txt("ПЛАН", T.kicker, c.onPrimary.copy(alpha = 0.85f))
                    val plan = sel.map { it to Classify.minutes(it) }.sortedBy { (_, mi) -> -(mi ?: 0) }
                    plan.forEach { (r, mi) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.width(58.dp).clip(Pill).background(c.onPrimary.copy(alpha = 0.16f)).padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                Txt(if (mi != null) hm(serve - mi) else "по-рано", T.labelBold, c.onPrimary)
                            }
                            Column(Modifier.weight(1f)) {
                                Txt("Започни: ${r.title}", T.bodyStrong, c.onPrimary, maxLines = 2)
                                Txt(if (mi != null) "${fmtDur(mi * 60)} до сервиране" else "Времето не е посочено в рецептата", T.caption, c.onPrimary.copy(alpha = 0.8f))
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.width(58.dp).clip(Pill).background(c.accent).padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                            Txt(hm(serve), T.labelBold, c.onAccent)
                        }
                        Txt("Сервиране за $people души", T.bodyStrong, c.onPrimary)
                    }
                    Spacer(Modifier.height(4.dp))
                    PillButton("Продуктите в списъка", {
                        sel.forEach { r ->
                            val base = Classify.portions(r) ?: 4
                            m.setMultiplier(r.id, ceil(people.toDouble() / base).toInt().coerceAtLeast(1))
                        }
                        m.showToast("${sel.size} ${if (sel.size == 1) "ястие" else "ястия"} за $people души – в списъка")
                    }, Modifier.fillMaxWidth(), kind = BtnKind.Ghost, icon = Ic.cart)
                }
            }
        }
        item { Txt("Какво ще има", T.heading, c.ink, Modifier.padding(start = 20.dp, top = 16.dp, bottom = 6.dp)) }
        if (recipes.isEmpty()) item { EmptyState(Ic.chef, "Още няма рецепти", "Първо добави рецепти.") }
        items(recipes, key = { it.id }) { r ->
            val on = r.id in picked
            val bg by animateColorAsState(if (on) c.primarySoft else c.surface, label = "g")
            val base = Classify.portions(r)
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth()
                    .press({ picked = if (on) picked - r.id else picked + r.id }, scaleTo = 0.98f).card(c, R18, 3.dp).background(bg).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RecipeArt(r, m.u(r.id).photo, 40.dp, R10)
                Column(Modifier.weight(1f)) {
                    Txt(r.title, T.bodyStrong, c.ink, maxLines = 2)
                    val k = ceil(people.toDouble() / (base ?: 4)).toInt().coerceAtLeast(1)
                    Txt(
                        listOfNotNull(Classify.minutes(r)?.let { fmtDur(it * 60) }, if (base != null) "$base порции → ×$k" else "×$k").joinToString(" · "),
                        T.caption, c.inkMuted,
                    )
                }
                CheckDot(on, 24.dp)
            }
        }
    }
}

/** История: календар на готвенето, най-готвени и забравени рецепти. */
@Composable
fun HistoryScreen(m: AppModel) {
    val c = LocalColors.current
    var monthOff by rememberSaveable { mutableIntStateOf(0) }
    var pickedDay by rememberSaveable { mutableIntStateOf(-1) }
    val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, monthOff) }
    val y = cal.get(Calendar.YEAR); val mo = cal.get(Calendar.MONTH)
    val months = listOf("Януари", "Февруари", "Март", "Април", "Май", "Юни", "Юли", "Август", "Септември", "Октомври", "Ноември", "Декември")
    val inMonth = m.log.filter { e -> Calendar.getInstance().apply { timeInMillis = e.at }.let { it.get(Calendar.YEAR) == y && it.get(Calendar.MONTH) == mo } }
    val byDay = inMonth.groupBy { Calendar.getInstance().apply { timeInMillis = it.at }.get(Calendar.DAY_OF_MONTH) }
    val top = m.log.groupingBy { it.id }.eachCount().entries.filter { m.recipe(it.key) != null }.sortedByDescending { it.value }.take(5)
    val now = System.currentTimeMillis()
    val forgotten = m.log.groupBy { it.id }.mapValues { (_, v) -> v.maxOf { it.at } }
        .filter { (id, last) -> m.recipe(id) != null && now - last > 45L * 86_400_000 }.entries.sortedBy { it.value }.take(5)

    LazyColumn(Modifier.fillMaxSize().background(c.bg), contentPadding = PaddingValues(bottom = 40.dp)) {
        item { SubHeader(m, "История", if (m.log.isEmpty()) "Тук ще се трупа какво си готвил" else "Общо ${m.log.size} ${if (m.log.size == 1) "готвене" else "готвения"}") }
        if (m.log.isEmpty()) {
            item { EmptyState(Ic.history, "Още нищо", "Когато стигнеш края на „Готвя“, ястието се записва тук.") }
            return@LazyColumn
        }
        item {
            Column(Modifier.padding(16.dp).fillMaxWidth().card(c).padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundIconButton(Ic.back, { monthOff--; pickedDay = -1 }, c.surfaceSoft, c.ink, size = 36.dp)
                    Txt("${months[mo]} $y", T.heading, c.ink, Modifier.weight(1f), align = TextAlign.Center)
                    RoundIconButton(Ic.chevron, { if (monthOff < 0) { monthOff++; pickedDay = -1 } }, c.surfaceSoft, if (monthOff < 0) c.ink else c.line, size = 36.dp)
                }
                Spacer(Modifier.height(10.dp))
                Row { listOf("П", "В", "С", "Ч", "П", "С", "Н").forEach { Txt(it, T.caption, c.inkMuted, Modifier.weight(1f), align = TextAlign.Center) } }
                val first = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // понеделник = 0
                val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val today = Calendar.getInstance()
                val isThisMonth = today.get(Calendar.YEAR) == y && today.get(Calendar.MONTH) == mo
                val cells = first + days
                (0 until (cells + 6) / 7).forEach { w ->
                    Row {
                        (0 until 7).forEach { d ->
                            val day = w * 7 + d - first + 1
                            Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                                if (day in 1..days) {
                                    val n = byDay[day]?.size ?: 0
                                    val sel = pickedDay == day
                                    val isToday = isThisMonth && today.get(Calendar.DAY_OF_MONTH) == day
                                    Box(
                                        Modifier.fillMaxSize().clip(CircleShape)
                                            .background(when { sel -> c.primary; n > 0 -> c.primarySoft; else -> Color.Transparent })
                                            .press({ pickedDay = if (sel) -1 else day }, enabled = n > 0, scaleTo = 0.9f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Txt("$day", if (n > 0 || isToday) T.labelBold else T.label, when { sel -> c.onPrimary; n > 0 -> c.onPrimarySoft; isToday -> c.primaryText; else -> c.inkMuted })
                                        if (n > 1) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).size(5.dp).clip(CircleShape).background(c.accent))
                                    }
                                }
                            }
                        }
                    }
                }
                val list = if (pickedDay > 0) byDay[pickedDay].orEmpty() else inMonth
                Spacer(Modifier.height(8.dp))
                Txt(
                    if (pickedDay > 0) "$pickedDay ${months[mo].lowercase()}" else if (inMonth.isEmpty()) "Нищо през този месец" else "${inMonth.size} ${if (inMonth.size == 1) "готвене" else "готвения"} този месец",
                    T.labelBold, c.inkMuted, Modifier.padding(start = 4.dp, bottom = 6.dp),
                )
                list.sortedByDescending { it.at }.forEach { e ->
                    val r = m.recipe(e.id) ?: return@forEach
                    Row(
                        Modifier.fillMaxWidth().press({ m.go(Screen.Detail(r.id)) }, scaleTo = 0.99f).padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RecipeArt(r, m.u(r.id).photo, 34.dp, R10)
                        Txt(r.title, T.bodyStrong, c.ink, Modifier.weight(1f), maxLines = 1)
                        Txt(Calendar.getInstance().apply { timeInMillis = e.at }.get(Calendar.DAY_OF_MONTH).toString() + " " + months[mo].take(3).lowercase(), T.caption, c.inkMuted)
                    }
                }
            }
        }
        if (top.isNotEmpty()) {
            item { Txt("Най-готвени", T.heading, c.ink, Modifier.padding(start = 20.dp, top = 4.dp, bottom = 6.dp)) }
            items(top, key = { "t" + it.key }) { (id, n) ->
                val r = m.recipe(id)!!
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth().press({ m.go(Screen.Detail(id)) }).card(c, R18, 3.dp).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RecipeArt(r, m.u(id).photo, 40.dp, R10)
                    Txt(r.title, T.bodyStrong, c.ink, Modifier.weight(1f), maxLines = 2)
                    Box(Modifier.clip(Pill).background(c.accent).padding(horizontal = 12.dp, vertical = 5.dp)) { Txt("×$n", T.labelBold, c.onAccent) }
                }
            }
        }
        if (forgotten.isNotEmpty()) {
            item { Txt("Отдавна не си правил", T.heading, c.ink, Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp)) }
            items(forgotten, key = { "f" + it.key }) { (id, last) ->
                val r = m.recipe(id)!!
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth().press({ m.go(Screen.Detail(id)) }).card(c, R18, 3.dp).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RecipeArt(r, m.u(id).photo, 40.dp, R10)
                    Column(Modifier.weight(1f)) {
                        Txt(r.title, T.bodyStrong, c.ink, maxLines = 2)
                        Txt(agoText(last), T.caption, c.inkMuted)
                    }
                    Icon(Ic.chevron, c.inkMuted, 18.dp)
                }
            }
        }
    }
}

/** Скрити рецепти от папката – връщат се с едно докосване. */
@Composable
fun HiddenScreen(m: AppModel) {
    val c = LocalColors.current
    val list = m.recipes.filter { it.source == "folder" && it.sourceId in m.hidden }
    LazyColumn(Modifier.fillMaxSize().background(c.bg).navigationBarsPadding(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item { SubHeader(m, "Скрити рецепти", "Стоят в папката в Drive, но не се показват тук") }
        if (list.isEmpty()) item { EmptyState(Ic.eyeOff, "Няма скрити", "Задръж върху рецепта от папката → „Скрий“.") }
        items(list, key = { it.id }) { r ->
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().card(c, R18, 3.dp).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RecipeArt(r, m.u(r.id).photo, 40.dp, R10)
                Txt(r.title, T.bodyStrong, c.ink, Modifier.weight(1f), maxLines = 2)
                PillButton("Върни", { m.unhide(r.sourceId) }, kind = BtnKind.Soft, compact = true)
            }
        }
    }
}
