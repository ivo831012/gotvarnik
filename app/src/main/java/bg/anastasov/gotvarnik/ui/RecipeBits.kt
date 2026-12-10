package bg.anastasov.gotvarnik.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import bg.anastasov.gotvarnik.data.Classify
import bg.anastasov.gotvarnik.data.Recipe
import bg.anastasov.gotvarnik.sys.Photos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val photoCache = HashMap<String, ImageBitmap>()

/** Снимка от паметта (с кеш), зарежда се във фонов режим. */
@Composable
fun rememberPhoto(path: String, maxPx: Int = 900): ImageBitmap? {
    var bmp by remember(path) { mutableStateOf(photoCache["$path@$maxPx"]) }
    LaunchedEffect(path) {
        if (path.isNotEmpty() && bmp == null) {
            bmp = withContext(Dispatchers.IO) { Photos.load(path, maxPx)?.asImageBitmap() }?.also { photoCache["$path@$maxPx"] = it }
        }
    }
    return if (path.isEmpty()) null else bmp
}

/** Иконка на рецептата (или снимката ѝ). */
@Composable
fun RecipeArt(r: Recipe, photo: String, size: Dp, shape: Shape = R14, modifier: Modifier = Modifier) {
    val c = LocalColors.current
    val bmp = rememberPhoto(photo, 400)
    val (bg, fg) = tileColors(c, r.title)
    Box(modifier.size(size).clip(shape).background(bg), contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Ic.food(Classify.icon(r)), fg, size * 0.55f)
    }
}

@Composable
fun Stars(value: Int, size: Dp = 18.dp, onPick: ((Int) -> Unit)? = null) {
    val c = LocalColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(if (onPick != null) 6.dp else 2.dp)) {
        (1..5).forEach { i ->
            val on = i <= value
            val mod = if (onPick != null) Modifier.press({ onPick(if (value == i) 0 else i) }, scaleTo = 0.8f) else Modifier
            Icon(if (on) Ic.starFill else Ic.star, if (on) c.accent else c.line, size, mod)
        }
    }
}

/** Бързо меню за рецепта: задържане върху плочката или ⋮ в рецептата. */
@Composable
fun RecipeActionsSheet(m: AppModel, r: Recipe?, onDismiss: () -> Unit) {
    val c = LocalColors.current
    var days by remember(r?.id) { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(r != null) {
        if (r != null) m.navHidden = true
        onDispose { m.navHidden = false }
    }
    BottomSheet(r != null, { days = false; onDismiss() }) {
        val x = r ?: return@BottomSheet
        val close = { days = false; onDismiss() }
        Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RecipeArt(x, m.u(x.id).photo, 44.dp)
            Txt(x.title, T.title, c.ink, maxLines = 2)
        }
        if (!days) {
            val fav = m.u(x.id).fav
            SheetOption(if (fav) Ic.heartFill else Ic.heart, if (fav) "Махни от любими" else "Любима", "Излиза с филтъра „Любими“") { close(); m.toggleFav(x.id) }
            SheetOption(Ic.cart, if (m.inShop(x.id)) "Махни от списъка" else "Купи продуктите", "Списъкът за пазаруване") { close(); m.toggleShop(x) }
            SheetOption(Ic.calendar, "В менюто", "Избери ден от седмицата") { days = true }
            if (x.steps.isNotEmpty()) SheetOption(Ic.play, "Готвя", "Стъпка по стъпка") { close(); m.go(Screen.Cook(x.id)) }
            if (x.ingredients.none { it.isGroup }) SheetOption(Ic.pencil, "Промени", "Име, продукти и стъпки") { close(); m.go(Screen.Write(x.id)) }
            SheetOption(Ic.clipboard, "Редактирай като текст", "Махни излишни редове, поправи текста") { close(); m.go(Screen.Edit(x.id)) }
            if (x.source == "folder") SheetOption(Ic.close, "Скрий", "Остава в папката в Drive; връща се от Настройки", danger = true) { close(); m.remove(x) }
            else SheetOption(Ic.trash, "Изтрий", "Само от Готварник – файлът в Drive остава", danger = true) { close(); m.remove(x) }
        } else {
            (0..6).forEach { d ->
                val (name, date) = dayLabel(d)
                val inDay = x.id in m.menu[dayKey(d)].orEmpty()
                Row(
                    Modifier.fillMaxWidth().press({ if (inDay) m.removeFromMenu(dayKey(d), x.id) else m.addToMenu(dayKey(d), x.id); close() })
                        .card(c, R18, 3.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Txt(name, T.bodyStrong, c.ink, Modifier.weight(1f))
                    Txt(date, T.label, c.inkMuted)
                    if (inDay) Icon(Ic.check, c.primary, 20.dp, Modifier.padding(start = 10.dp))
                }
            }
        }
    }
}
