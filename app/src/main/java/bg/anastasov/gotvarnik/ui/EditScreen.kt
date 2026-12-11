package bg.anastasov.gotvarnik.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import bg.anastasov.gotvarnik.data.Recipe
import bg.anastasov.gotvarnik.data.RecipeParser

/** Редакция на рецепта като обикновен текст – махаш излишни редове, поправяш грешки от снимка. */
@Composable
fun EditScreen(m: AppModel, r: Recipe) {
    val c = LocalColors.current
    var title by rememberSaveable(r.id) { mutableStateOfText(r.title) }
    var text by rememberSaveable(r.id) { mutableStateOfText(RecipeParser.editText(r).substringAfter('\n').trimStart('\n')) }
    Column(Modifier.fillMaxSize().background(c.bg).imePadding()) {
        SubHeader(m, "Редактирай", if (r.source == "folder") "Ще се запази като твоя рецепта (и в Drive, ако е включено)" else "Изтрий излишните редове и поправи грешките")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Txt("Име на рецептата", T.heading, c.ink, Modifier.padding(bottom = 8.dp))
            BasicTextField(
                title, { title = it.replace("\n", " ") }, singleLine = true,
                textStyle = T.title.copy(color = c.ink), cursorBrush = SolidColor(c.primary),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().clip(R18).background(c.surface).padding(14.dp)) {
                        if (title.isEmpty()) Txt("напр. Мусака на баба", T.title, c.inkMuted)
                        inner()
                    }
                },
            )
            Spacer(Modifier.height(16.dp))
            Txt("Редовете с „- “ са продукти (име – количество), номерираните са стъпки, „## “ отделя група.", T.caption, c.inkMuted)
            BasicTextField(
                text, { text = it },
                textStyle = T.body.copy(color = c.ink), cursorBrush = SolidColor(c.primary),
                modifier = Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 300.dp).clip(R18).background(c.surface).padding(14.dp),
            )
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Отказ", { m.back() }, Modifier.weight(1f), BtnKind.Ghost)
            PillButton("Запази", { m.saveEdit(r.id, "# " + title.trim().ifEmpty { r.title } + "\n" + text) }, Modifier.weight(1f), icon = Ic.check)
        }
    }
}

private fun mutableStateOfText(s: String) = androidx.compose.runtime.mutableStateOf(s)
