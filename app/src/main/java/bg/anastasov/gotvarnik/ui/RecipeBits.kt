package bg.anastasov.gotvarnik.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
