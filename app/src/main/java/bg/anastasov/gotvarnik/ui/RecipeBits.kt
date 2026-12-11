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

/** снимките, които сам си сложил – в паметта най-много ~24 MB */
private val photoCache = object : android.util.LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}

/** Снимка от паметта (с кеш), зарежда се във фонов режим. */
@Composable
fun rememberPhoto(path: String, maxPx: Int = 900): ImageBitmap? {
    var bmp by remember(path) { mutableStateOf(photoCache["$path@$maxPx"]) }
    LaunchedEffect(path) {
        if (path.isNotEmpty() && bmp == null) {
            bmp = withContext(Dispatchers.IO) { Photos.load(path, maxPx)?.asImageBitmap() }?.also { photoCache.put("$path@$maxPx", it) }
        }
    }
    return if (path.isEmpty()) null else bmp
}

/**
 * Снимка от файл или адрес през Coil: смалена до [px], кеш на диска с лимит.
 * Докато се зарежда или ако няма – [placeholder].
 */
@Composable
fun NetImage(src: String, modifier: Modifier, px: Int, contentScale: ContentScale = ContentScale.Crop, placeholder: @Composable () -> Unit = {}) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var ok by remember(src) { mutableStateOf(false) }
    Box(modifier) {
        if (!ok) placeholder()
        if (src.isNotEmpty()) coil.compose.AsyncImage(
            model = remember(src, px) {
                coil.request.ImageRequest.Builder(ctx).data(if (src.startsWith("http")) src else java.io.File(src))
                    .size(px).crossfade(200).build()
            },
            contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = contentScale,
            onSuccess = { ok = true }, onError = { ok = false },
        )
    }
}

/** Голям фон с иконка – когато рецептата няма снимка. */
@Composable
fun ArtPlaceholder(r: Recipe, iconSize: Dp = 40.dp) {
    val c = LocalColors.current
    val (bg, fg) = tileColors(c, r.title)
    Box(Modifier.fillMaxSize().background(bg), contentAlignment = Alignment.Center) { Icon(Ic.food(Classify.icon(r)), fg.copy(alpha = 0.8f), iconSize) }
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
    var catMode by remember(r?.id) { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(r != null) {
        if (r != null) m.navHidden = true
        onDispose { m.navHidden = false }
    }
    BottomSheet(r != null, { days = false; catMode = false; onDismiss() }) {
        val x = r ?: return@BottomSheet
        val close = { days = false; catMode = false; onDismiss() }
        Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RecipeArt(x, m.u(x.id).photo, 44.dp)
            Txt(x.title, T.title, c.ink, maxLines = 2)
        }
        if (catMode) {
            CategoryPicker(m, m.catsOf(x), { cat -> m.toggleCat(x, cat) })
            PillButton("Готово", close, Modifier.fillMaxWidth().padding(top = 10.dp), compact = true)
        } else if (!days) {
            val fav = m.u(x.id).fav
            SheetOption(if (fav) Ic.heartFill else Ic.heart, if (fav) "Махни от любими" else "Любима", "Излиза с филтъра „Любими“") { close(); m.toggleFav(x.id) }
            SheetOption(Ic.cart, if (m.inShop(x.id)) "Махни от списъка" else "Купи продуктите", "Списъкът за пазаруване") { close(); m.toggleShop(x) }
            SheetOption(Ic.calendar, "В менюто", "Избери ден от седмицата") { days = true }
            SheetOption(Ic.tag, "Категории", m.catsOf(x).joinToString(", ").ifEmpty { "Закуски, основни, десерти…" }) { catMode = true }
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

/** Избор на категории: докосваш, за да сложиш или махнеш; отдолу – нова категория. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CategoryPicker(m: AppModel, selected: List<String>, onToggle: (String) -> Unit) {
    val c = LocalColors.current
    var name by remember { mutableStateOf("") }
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        m.cats.forEach { cat -> Chip(if (cat in selected) "✓ $cat" else cat, cat in selected) { onToggle(cat) } }
    }
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).clip(R18).background(c.surface).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
            if (name.isEmpty()) Txt("Нова категория, напр. Постни", T.body, c.inkMuted, maxLines = 1)
            androidx.compose.foundation.text.BasicTextField(
                name, { name = it }, singleLine = true, textStyle = T.body.copy(color = c.ink),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary), modifier = Modifier.fillMaxWidth(),
            )
        }
        RoundIconButton(Ic.plus, { m.addCategory(name)?.let { if (it !in selected) onToggle(it) }; name = "" },
            if (name.isBlank()) c.surfaceSoft else c.primary, if (name.isBlank()) c.inkMuted else c.onPrimary, size = 40.dp)
    }
}
