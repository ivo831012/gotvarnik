package bg.anastasov.gotvarnik.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Линейни иконки 24×24, дебелина 2, заоблени краища. */
object Ic {
    private fun filled(name: String, d: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black)).build()

    private fun make(name: String, vararg d: String, stroke: Float = 2f): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        d.forEach {
            b.addPath(
                pathData = addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = stroke,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val search = make("search", "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z", "M20 20l-4-4")
    val back = make("back", "M15 6l-6 6 6 6")
    val chevron = make("chev", "M9 6l6 6-6 6")
    val chevronUp = make("chevup", "M6 15l6-6 6 6")
    val close = make("close", "M6 6l12 12M18 6L6 18")
    val plus = make("plus", "M12 5v14M5 12h14", stroke = 2.4f)
    val minus = make("minus", "M5 12h14", stroke = 2.4f)
    val check = make("check", "M5 12l5 5 9-10", stroke = 2.8f)
    val cart = make("cart", "M3 4h2l2.4 11h11L21 8H6.3", "M9 18.6a1.4 1.4 0 1 0 0 2.8a1.4 1.4 0 1 0 0-2.8z", "M18 18.6a1.4 1.4 0 1 0 0 2.8a1.4 1.4 0 1 0 0-2.8z")
    val grid = make("grid", "M6 4h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M15 4h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M6 13h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2z", "M15 13h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2z")
    val settings = make("settings", "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z", "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z")
    val share = make("share", "M18 2.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z", "M6 9.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z", "M18 16.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z", "M8.2 10.8l7.6-4.4M8.2 13.2l7.6 4.4")
    val refresh = make("refresh", "M20 11a8 8 0 0 0-14.3-4.9L4 8", "M4 3v5h5", "M4 13a8 8 0 0 0 14.3 4.9L20 16", "M20 21v-5h-5")
    val cloud = make("cloud", "M7 18.5a4.5 4.5 0 0 1-.7-8.9A6 6 0 0 1 17.8 8.6 5 5 0 0 1 17 18.5z")
    val phone = make("phone", "M8.5 3h7a1.5 1.5 0 0 1 1.5 1.5v15a1.5 1.5 0 0 1-1.5 1.5h-7A1.5 1.5 0 0 1 7 19.5v-15A1.5 1.5 0 0 1 8.5 3z", "M11 18h2")
    val folder = make("folder", "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z")
    val fileAdd = make("fileadd", "M7 3h7l5 5v13H7z", "M14 3v5h5", "M13 12v6M10 15h6")
    val image = make("image", "M6 4h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3z", "M9 8a2 2 0 1 0 0 4a2 2 0 1 0 0-4z", "M21 16l-5-5-9 9")
    val text = make("text", "M5 6h14M5 10h14M5 14h10M5 18h7")
    val pdf = make("pdf", "M7 3h7l5 5v13H7z", "M14 3v5h5", "M10 13h6M10 17h4")
    val trash = make("trash", "M4 7h16", "M10 11v6M14 11v6", "M6 7l1 13h10l1-13", "M9 7V4h6v3")
    val clock = make("clock", "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z", "M12 7v5l3 2")
    val chef = make("chef", "M7 14a4 4 0 0 1 1-7.8 5 5 0 0 1 8 0A4 4 0 0 1 17 14z", "M7 14v5h10v-5")
    val play = make("play", "M8 5l11 7-11 7z")
    val link = make("link", "M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1", "M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1")
    val clipboard = make("clip", "M9 4h6v3H9z", "M15 5h2a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2h2")
    val sun = make("sun", "M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8z", "M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4")

    // ---- общи ----
    private const val STAR = "M12 3l2.8 5.7 6.2.9-4.5 4.4 1 6.2L12 17.3 6.5 20.2l1-6.2L3 9.6l6.2-.9z"
    val star = make("star", STAR)
    val tag = make("tag", "M3 12V4h8l10 10-8 8z", "M7.5 8.5h.01")
    val starFill = filled("starf", STAR)
    private const val HEART = "M12 20s-7.5-4.6-7.5-10.2A4.2 4.2 0 0 1 12 7.3a4.2 4.2 0 0 1 7.5 2.5C19.5 15.4 12 20 12 20z"
    val heart = make("heart", HEART)
    val heartFill = filled("heartf", HEART)
    val timer = make("timer", "M12 7a7 7 0 1 0 0 14a7 7 0 1 0 0-14z", "M12 11v3.5l2.2 1.3", "M10 2.5h4", "M12 2.5V7", "M18.5 6.5l1.2-1.2")
    val volume = make("volume", "M4 9h4l5-4v14l-5-4H4z", "M16.5 9.5a3.5 3.5 0 0 1 0 5", "M19 7a7 7 0 0 1 0 10")
    val volumeOff = make("volumeoff", "M4 9h4l5-4v14l-5-4H4z", "M16.5 9.5l5 5M21.5 9.5l-5 5")
    val hand = make("hand", "M8 13V6a1.5 1.5 0 0 1 3 0v5", "M11 10.5V4.5a1.5 1.5 0 0 1 3 0V11", "M14 10.5V6a1.5 1.5 0 0 1 3 0v8a7 7 0 0 1-7 7h-.5a6 6 0 0 1-5-2.7L2.3 14.6a1.5 1.5 0 0 1 2.5-1.7L8 15.5")
    val camera = make("camera", "M4 8h3l2-3h6l2 3h3a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z", "M12 10a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7z")
    val calendar = make("calendar", "M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M3 10h18", "M8 3v4M16 3v4")
    val basket = make("basket", "M3 10h18l-2 10H5z", "M7 10l4-6M17 10l-4-6", "M9 14v3M12 14v3M15 14v3")
    val download = make("download", "M12 4v11", "M7 10l5 5 5-5", "M5 20h14")
    val menu = make("menu", "M4 7h16M4 12h16M4 17h10", stroke = 2.6f)
    val more = make("more", "M12 5h.01M12 12h.01M12 19h.01", stroke = 3.2f)
    val mic = make("mic", "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z", "M5.5 11a6.5 6.5 0 0 0 13 0", "M12 17.5V21")
    val micOff = make("micoff", "M15 9.5V6a3 3 0 0 0-5.6-1.5", "M9 9v2a3 3 0 0 0 4.6 2.5", "M5.5 11a6.5 6.5 0 0 0 10.4 5.2", "M18.5 11a6.4 6.4 0 0 1-.4 2.2", "M12 17.5V21", "M3 3l18 18")
    val users = make("users", "M9 11a3.5 3.5 0 1 0 0-7a3.5 3.5 0 1 0 0 7z", "M2.5 20a6.5 6.5 0 0 1 13 0", "M16 4.3a3.5 3.5 0 0 1 0 6.4", "M18 14a6.5 6.5 0 0 1 3.5 6")
    val history = make("history", "M3.5 12a8.5 8.5 0 1 0 2.5-6", "M3 4v4h4", "M12 8v4.5l3 2")
    val flame = make("flame", "M12 21c-4 0-6.5-2.8-6.5-6.3 0-3.7 3-5.4 3.5-9.2 2.6 1.6 4 3.6 4.3 6 .9-.7 1.4-1.8 1.5-3 2 1.8 3.7 4 3.7 6.4 0 3.5-2.5 6.1-6.5 6.1z")
    val eyeOff = make("eyeoff", "M3 3l18 18", "M10.6 6.1A9.8 9.8 0 0 1 12 6c5.5 0 9 6 9 6a16 16 0 0 1-2.8 3.5", "M6.6 6.6C4.2 8.2 3 12 3 12s3.5 6 9 6c1.6 0 3-.5 4.3-1.2", "M9.9 9.9a3 3 0 0 0 4.2 4.2")
    val pencil = make("pencil", "M4 20h4L19 9l-4-4L4 16z", "M13.5 6.5l4 4")

    // ---- храни ----
    val potato = make("potato", "M6.5 6.5c3-3.2 9.5-2.6 11.8 1.6 2.4 4.3-.3 10.7-5.5 11.6-5 .9-9-1.6-9.3-5.8-.2-2.9.9-5.2 3-7.4z", "M10 10h.01M14.5 12.5h.01M10.5 15.5h.01", stroke = 2.2f)
    val broccoli = make("broccoli", "M7.5 12a3.2 3.2 0 0 1 .6-6.3 4 4 0 0 1 7.8 0 3.2 3.2 0 0 1 .6 6.3z", "M10 12l.8 8h2.4l.8-8", "M12 16l-1.8-2M12 15l1.8-2")
    val mushroom = make("mushroom", "M3.5 12.5a8.5 7.5 0 0 1 17 0z", "M9.5 12.5v5.5a2.5 2.5 0 0 0 5 0v-5.5", "M9 8.5h.01M14.5 7.5h.01")
    val pizza = make("pizza", "M12 21.5L3.2 6.6a15 15 0 0 1 17.6 0z", "M5.3 10a11.5 11.5 0 0 1 13.4 0", "M10 12.5h.01M14 13.5h.01M12 17h.01")
    val bread = make("bread", "M6 11a3 3 0 0 1-.5-6H18.5a3 3 0 0 1-.5 6v8.5H6z", "M9.5 9.5l1.5 2M13.5 9.5l1.5 2")
    val pie = make("pie", "M3 13a9 6 0 0 1 18 0z", "M3.5 13l1.8 5h13.4l1.8-5", "M8.5 10.5l1-1.6M12 9.8V8M15.5 10.5l-1-1.6")
    val carrot = make("carrot", "M4 20c1-5 4.2-9.7 8.2-11.8l3.6 3.6C13.7 15.8 9 19 4 20z", "M15.8 8.2l4-4", "M15 6l.6-3M18 9l3-.6", "M8.3 15.7l1.4 1.4M11 12.3l1.4 1.4")
    val drumstick = make("drumstick", "M14 3.5a6.5 6.5 0 0 1 6.5 6.5c0 3.6-3.4 5.6-6.7 4.6L10 18.4", "M14 3.5c-3.6 0-6.4 3.4-4.6 7.3L5.6 14.6", "M10 18.4a2 2 0 1 1-3.2 2.2 2 2 0 1 1-3.4-2.4 2 2 0 1 1 2.2-3.6")
    val fish = make("fish", "M2.5 12c3-4.8 10-6.6 14.8-2.6L21 6.5v11l-3.7-2.9C12.5 18.6 5.5 16.8 2.5 12z", "M7.5 11.2h.01", stroke = 2.1f)
    val soup = make("soup", "M3 11h18a9 8 0 0 1-18 0z", "M8 21h8", "M9 3c-1 1.5 1 2.5 0 4.5M13 3c-1 1.5 1 2.5 0 4.5")
    val leaf = make("leaf", "M5 19C5 10 11 4.5 20 4.5c0 9-5.2 15-14 14.5", "M5 19l8.5-8.5")
    val cake = make("cake", "M4 21h16v-8H4z", "M4 16c2 1.5 4 1.5 6 0s4-1.5 6 0 3 1.5 4 0", "M12 13V9.5", "M12 7a1.2 1.2 0 0 1-1-1.8L12 3.5l1 1.7A1.2 1.2 0 0 1 12 7z")
    val egg = make("egg", "M12 3c4 0 7 6.2 7 11a7 7 0 0 1-14 0c0-4.8 3-11 7-11z")
    val pot = make("pot", "M4 10h16v7a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3z", "M2 10h2M20 10h2", "M5 7h14", "M10 4.5h4")

    fun food(key: String): ImageVector = when (key) {
        "potato" -> potato; "broccoli" -> broccoli; "mushroom" -> mushroom; "pizza" -> pizza; "bread" -> bread
        "pie" -> pie; "carrot" -> carrot; "drumstick" -> drumstick; "fish" -> fish; "soup" -> soup
        "leaf" -> leaf; "cake" -> cake; "egg" -> egg; else -> pot
    }
}

@Composable
fun Icon(v: ImageVector, tint: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    Image(rememberVectorPainter(v), contentDescription = null, modifier = modifier.size(size), colorFilter = ColorFilter.tint(tint))
}
