package bg.anastasov.gotvarnik.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** Седмично меню: 7 дни напред, всичко от менюто → в списъка за пазаруване. */
@Composable
fun MenuScreen(m: AppModel) {
    val c = LocalColors.current
    var pickFor by remember { mutableStateOf<Int?>(null) }
    val days = (0..6).toList()
    val keys = days.map { dayKey(it) }
    androidx.compose.runtime.LaunchedEffect(pickFor) { m.navHidden = pickFor != null }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { m.navHidden = false } }
    val planned = keys.sumOf { k -> m.menu[k].orEmpty().count { m.recipe(it) != null } }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RoundIconButton(Ic.back, { m.back() }, c.surfaceSoft, c.ink)
                    Column(Modifier.weight(1f)) {
                        Txt("Меню", T.big, c.ink)
                        Txt(if (planned == 0) "Разпредели рецептите по дни" else "$planned ${if (planned == 1) "ястие" else "ястия"} за 7 дни", T.label, c.inkMuted)
                    }
                    PillButton("Гости", { m.go(Screen.Guests) }, kind = BtnKind.Soft, icon = Ic.users, compact = true)
                }
            }
            if (planned > 0) item {
                PillButton("Всичко от менюто в списъка", { m.menuToShop(keys) }, Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), icon = Ic.cart)
            }
            days.forEach { d ->
                item(key = keys[d]) {
                    val (name, date) = dayLabel(d)
                    val ids = m.menu[keys[d]].orEmpty().filter { m.recipe(it) != null }
                    Column(
                        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().card(c).animateContentSize().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(42.dp).clip(R14).background(if (d == 0) c.primary else c.primarySoft), contentAlignment = Alignment.Center) {
                                Icon(Ic.calendar, if (d == 0) c.onPrimary else c.onPrimarySoft, 20.dp)
                            }
                            Column(Modifier.weight(1f)) {
                                Txt(name, T.heading, c.ink)
                                Txt(date, T.caption, c.inkMuted)
                            }
                            RoundIconButton(Ic.plus, { pickFor = d }, c.primarySoft, c.onPrimarySoft, size = 38.dp)
                        }
                        ids.forEach { id ->
                            val r = m.recipe(id)!!
                            Row(
                                Modifier.fillMaxWidth().press({ m.go(Screen.Detail(id)) }, scaleTo = 0.99f).clip(R14).background(c.surfaceSoft).padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                RecipeArt(r, m.u(id).photo, 36.dp, R10)
                                Txt(r.title, T.bodyStrong, c.ink, Modifier.weight(1f), maxLines = 1)
                                Icon(Ic.close, c.inkMuted, 18.dp, Modifier.press({ m.removeFromMenu(keys[d], id) }, scaleTo = 0.8f))
                            }
                        }
                    }
                }
            }
        }

        BottomSheet(pickFor != null, { pickFor = null }) {
            val d = pickFor ?: 0
            Txt("Какво ще готвиш – ${dayLabel(d).first.lowercase()}?", T.title, c.ink, Modifier.padding(start = 4.dp, top = 4.dp))
            if (m.shown.isEmpty()) Txt("Още няма рецепти.", T.body, c.inkMuted, Modifier.padding(4.dp))
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                m.shown.sortedWith(compareByDescending<bg.anastasov.gotvarnik.data.Recipe> { m.u(it.id).fav }.thenBy { it.title.lowercase() }).forEach { r ->
                    val inDay = r.id in m.menu[dayKey(d)].orEmpty()
                    Row(
                        Modifier.fillMaxWidth().press({ if (inDay) m.removeFromMenu(dayKey(d), r.id) else m.addToMenu(dayKey(d), r.id); pickFor = null })
                            .card(c, R18, 3.dp).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RecipeArt(r, m.u(r.id).photo, 40.dp, R10)
                        Txt(r.title, T.bodyStrong, c.ink, Modifier.weight(1f), maxLines = 2)
                        if (inDay) Icon(Ic.check, c.primary, 20.dp)
                    }
                }
            }
        }
    }
}
