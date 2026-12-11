package bg.anastasov.gotvarnik.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import bg.anastasov.gotvarnik.data.Classify

private class IngRow(name: String, qty: String) {
    var name by mutableStateOf(name)
    var qty by mutableStateOf(qty)
}

private class StepRow(text: String) {
    var text by mutableStateOf(text)
}

/** Ръчно писане на рецепта: име, продукти и стъпки. С id – промяна на съществуваща. */
@Composable
fun WriteScreen(m: AppModel, id: String?) {
    val c = LocalColors.current
    val old = id?.let { m.recipe(it) }
    var title by remember { mutableStateOf(old?.title ?: "") }
    var portions by remember { mutableIntStateOf(old?.let { Classify.portions(it) } ?: 4) }
    var minutes by remember { mutableStateOf(old?.let { Classify.minutes(it) }?.toString() ?: "") }
    var chosen by remember { mutableStateOf(old?.let { m.catsOf(it) } ?: emptyList()) }
    val ings = remember {
        mutableStateListOf<IngRow>().apply {
            old?.ingredients?.filter { !it.isGroup }?.forEach { add(IngRow(it.name, it.qty)) }
            repeat((3 - size).coerceAtLeast(0)) { add(IngRow("", "")) }
        }
    }
    val steps = remember {
        mutableStateListOf<StepRow>().apply {
            old?.steps?.forEach { add(StepRow(if (it.title.isNotEmpty()) it.title + ": " + it.text else it.text)) }
            repeat((2 - size).coerceAtLeast(0)) { add(StepRow("")) }
        }
    }

    Column(Modifier.fillMaxSize().background(c.bg).imePadding()) {
        SubHeader(m, if (old == null) "Нова рецепта" else "Промени рецептата", "Име, продукти и стъпки")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Label("Име на рецептата")
            Field(title, { title = it }, "напр. Мусака на баба", Modifier.fillMaxWidth(), big = true)

            Spacer(Modifier.height(14.dp))
            Stepper("Порции", "за колко души", if (portions == 0) "–" else "$portions", { if (portions > 0) portions-- }, { if (portions < 40) portions++ })
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Txt("Време", T.bodyStrong, c.ink)
                    Txt("общо, в минути (по желание)", T.caption, c.inkMuted)
                }
                Field(minutes, { v -> minutes = v.filter { it.isDigit() }.take(4) }, "мин", Modifier.width(110.dp), number = true)
            }

            Spacer(Modifier.height(20.dp))
            Label("Категория")
            CategoryPicker(m, chosen) { cat -> chosen = if (cat in chosen) chosen - cat else chosen + cat }

            Spacer(Modifier.height(20.dp))
            Label("Продукти")
            ings.forEachIndexed { i, row ->
                Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(row.name, { row.name = it }, "продукт", Modifier.weight(1f))
                    Field(row.qty, { row.qty = it }, "количество", Modifier.width(120.dp))
                    RoundIconButton(Ic.close, { ings.removeAt(i); if (ings.isEmpty()) ings.add(IngRow("", "")) }, c.surfaceSoft, c.inkMuted, size = 36.dp)
                }
            }
            PillButton("Добави продукт", { ings.add(IngRow("", "")) }, Modifier.fillMaxWidth(), BtnKind.Soft, icon = Ic.plus, compact = true)

            Spacer(Modifier.height(20.dp))
            Label("Стъпки за приготвяне")
            steps.forEachIndexed { i, row ->
                Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.padding(top = 10.dp).width(28.dp)) { Txt("${i + 1}.", T.bodyStrong, c.primaryText) }
                    Field(row.text, { row.text = it }, "Какво се прави…", Modifier.weight(1f), multi = true)
                    RoundIconButton(Ic.close, { steps.removeAt(i); if (steps.isEmpty()) steps.add(StepRow("")) }, c.surfaceSoft, c.inkMuted, size = 36.dp)
                }
            }
            PillButton("Добави стъпка", { steps.add(StepRow("")) }, Modifier.fillMaxWidth(), BtnKind.Soft, icon = Ic.plus, compact = true)
            Spacer(Modifier.height(8.dp))
            Txt("Време в стъпка (напр. „печи 40 минути“) става таймер в режим „Готвя“.", T.caption, c.inkMuted)
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Отказ", { m.back() }, Modifier.weight(1f), BtnKind.Ghost)
            PillButton("Запази", {
                m.saveWritten(
                    id, title, portions, minutes.toIntOrNull() ?: 0,
                    ings.map { it.name.trim() to it.qty.trim() }.filter { it.first.isNotEmpty() },
                    steps.map { it.text.trim() }.filter { it.isNotEmpty() },
                    chosen,
                )
            }, Modifier.weight(1f), icon = Ic.check, enabled = title.isNotBlank())
        }
    }
}

@Composable
private fun Label(t: String) {
    Txt(t, T.heading, LocalColors.current.ink, Modifier.padding(bottom = 8.dp))
}

@Composable
private fun Field(
    v: String, on: (String) -> Unit, hint: String, modifier: Modifier,
    big: Boolean = false, multi: Boolean = false, number: Boolean = false,
) {
    val c = LocalColors.current
    val style = if (big) T.title else T.body
    BasicTextField(
        v, on, singleLine = !multi, textStyle = style.copy(color = c.ink), cursorBrush = SolidColor(c.primary),
        keyboardOptions = KeyboardOptions(
            capitalization = if (number) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
            keyboardType = if (number) KeyboardType.Number else KeyboardType.Text,
        ),
        modifier = modifier,
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().clip(R18).background(c.surface).padding(horizontal = 14.dp, vertical = 12.dp)) {
                if (v.isEmpty()) Txt(hint, style, c.inkMuted, maxLines = 1)
                inner()
            }
        },
    )
}
