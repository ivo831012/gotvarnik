package bg.anastasov.gotvarnik.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.anastasov.gotvarnik.data.Recipe
import kotlinx.coroutines.launch

/** Готвене стъпка по стъпка: едър текст, плъзгане, екранът не заспива. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CookScreen(m: AppModel, r: Recipe) {
    val c = LocalColors.current
    val view = LocalView.current
    val keep = m.settings.keepScreenOn
    DisposableEffect(keep) {
        val old = view.keepScreenOn
        if (keep) view.keepScreenOn = true
        onDispose { view.keepScreenOn = old }
    }
    val n = r.steps.size
    val pager = rememberPagerState { n + 1 }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Ic.close, { m.back() }, c.surfaceSoft, c.ink)
            Txt(
                if (pager.currentPage < n) "Стъпка ${pager.currentPage + 1} от $n" else "Готово",
                T.labelBold, c.inkMuted, Modifier.weight(1f), align = TextAlign.Center,
            )
            Spacer(Modifier.width(44.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(n) { i ->
                val col by animateColorAsState(if (i <= pager.currentPage) c.primary else c.line, label = "seg")
                Box(Modifier.weight(1f).height(6.dp).clip(Pill).background(col))
            }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { p ->
            if (p < n) {
                val st = r.steps[p]
                val needs = r.realIngredients.filter { ing ->
                    val stem = ing.name.lowercase().split(' ', ',').firstOrNull { it.length >= 3 }?.let { w -> w.take(maxOf(4, w.length - 2)) } ?: return@filter false
                    (st.title + " " + st.text).lowercase().contains(stem)
                }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.size(64.dp).clip(R22).background(c.primary), contentAlignment = Alignment.Center) {
                        Txt("${p + 1}", T.display, c.onPrimary)
                    }
                    Spacer(Modifier.height(22.dp))
                    if (st.title.isNotEmpty()) {
                        Txt(st.title, T.display.copy(fontSize = 28.sp, lineHeight = 34.sp), c.ink)
                        Spacer(Modifier.height(14.dp))
                    }
                    Txt(st.text, T.body.copy(fontSize = 21.sp, lineHeight = 31.sp), if (st.title.isEmpty()) c.ink else c.ink.copy(alpha = 0.85f))
                    if (needs.isNotEmpty()) {
                        Spacer(Modifier.height(24.dp))
                        Column(Modifier.fillMaxWidth().card(c).padding(16.dp)) {
                            Txt("ТРЯБВА ТИ", T.kicker, c.inkMuted)
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                needs.forEach { ing ->
                                    Box(Modifier.clip(Pill).background(c.surfaceSoft).padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Txt(if (ing.qty.isNotEmpty()) "${ing.name} · ${ing.qty.substringBefore('(').trim()}" else ing.name, T.label, c.ink)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            } else {
                Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(96.dp).clip(R28).background(c.primary), contentAlignment = Alignment.Center) { Icon(Ic.check, c.onPrimary, 48.dp) }
                    Spacer(Modifier.height(20.dp))
                    Txt("Добър апетит!", T.display, c.ink, align = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Txt(r.title, T.body, c.inkMuted, align = TextAlign.Center)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Назад", { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } }, Modifier.weight(1f), kind = BtnKind.Ghost, enabled = pager.currentPage > 0)
            PillButton(
                when { pager.currentPage < n - 1 -> "Следваща стъпка"; pager.currentPage == n - 1 -> "Готово"; else -> "Затвори" },
                { if (pager.currentPage < n) scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } else m.back() },
                Modifier.weight(2f),
            )
        }
    }
}
