package bg.anastasov.gotvarnik.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import bg.anastasov.gotvarnik.R

/** Цветовете от „Стилът на Иво“ – еднакви имена във всички теми. */
@Immutable
data class IvoColors(
    val bg: Color, val surface: Color, val surfaceSoft: Color,
    val ink: Color, val inkMuted: Color, val line: Color,
    val primary: Color, val onPrimary: Color, val primaryText: Color,
    val primarySoft: Color, val onPrimarySoft: Color,
    val header: Color, val onHeader: Color,
    val accent: Color, val onAccent: Color,
    val success: Color, val danger: Color,
    val nav: Color, val onNav: Color,
    val shadow: Color, val dark: Boolean,
)

private fun c(hex: Long) = Color(0xFF000000 or hex)

object Palettes {
    val periwinkleLight = IvoColors(
        bg = c(0xf3f4fb), surface = c(0xffffff), surfaceSoft = c(0xe9eaf8), ink = c(0x1e2140), inkMuted = c(0x5e6180), line = c(0xe2e4f3),
        primary = c(0x5b5fef), onPrimary = c(0xffffff), primaryText = c(0x4a4ee0), primarySoft = c(0xe6e7fd), onPrimarySoft = c(0x3a3db8),
        header = c(0x5b5fef), onHeader = c(0xffffff), accent = c(0xffb547), onAccent = c(0x4a2e00), success = c(0x17784b), danger = c(0xcc3640),
        nav = c(0x1e2140), onNav = c(0xc9cbe6), shadow = Color(0x241E215A), dark = false,
    )
    val periwinkleDark = IvoColors(
        bg = c(0x12132b), surface = c(0x1c1e3d), surfaceSoft = c(0x262a55), ink = c(0xecedfb), inkMuted = c(0xa3a6c8), line = c(0x2e3263),
        primary = c(0x8c8fff), onPrimary = c(0x12133a), primaryText = c(0x8c8fff), primarySoft = c(0x2c2f6b), onPrimarySoft = c(0xc9cbff),
        header = c(0x2a2d7a), onHeader = c(0xffffff), accent = c(0xffc266), onAccent = c(0x3d2600), success = c(0x4fd08f), danger = c(0xff7a80),
        nav = c(0x262a55), onNav = c(0xc9cbe6), shadow = Color(0x66000000), dark = true,
    )
    val mintLight = IvoColors(
        bg = c(0xf7fbf9), surface = c(0xffffff), surfaceSoft = c(0xeef6f3), ink = c(0x173b35), inkMuted = c(0x4f6e68), line = c(0xddebe6),
        primary = c(0x1b8069), onPrimary = c(0xffffff), primaryText = c(0x177060), primarySoft = c(0xddf3ec), onPrimarySoft = c(0x145f4f),
        header = c(0xcdede5), onHeader = c(0x173b35), accent = c(0xf08a6e), onAccent = c(0x4a1a0c), success = c(0x17784b), danger = c(0xcc3640),
        nav = c(0x173b35), onNav = c(0xcfe6df), shadow = Color(0x1F173B35), dark = false,
    )
    val mintDark = IvoColors(
        bg = c(0x0f1e1b), surface = c(0x172b27), surfaceSoft = c(0x1f3a34), ink = c(0xe6f4f0), inkMuted = c(0x93b3ac), line = c(0x274540),
        primary = c(0x5fd3b8), onPrimary = c(0x07302a), primaryText = c(0x5fd3b8), primarySoft = c(0x1e4a41), onPrimarySoft = c(0xa8ebdc),
        header = c(0x1a3631), onHeader = c(0xe6f4f0), accent = c(0xf5a08a), onAccent = c(0x4a1a0c), success = c(0x4fd08f), danger = c(0xff7a80),
        nav = c(0x1f3a34), onNav = c(0xcfe6df), shadow = Color(0x66000000), dark = true,
    )
    val coralLight = IvoColors(
        bg = c(0xefeef8), surface = c(0xffffff), surfaceSoft = c(0xf6f5fc), ink = c(0x1f1b4d), inkMuted = c(0x5c5985), line = c(0xe0def0),
        primary = c(0xf2747f), onPrimary = c(0x231e5c), primaryText = c(0xb3303f), primarySoft = c(0xfde3e6), onPrimarySoft = c(0xa8303e),
        header = c(0x3e37a8), onHeader = c(0xffffff), accent = c(0x3e37a8), onAccent = c(0xffffff), success = c(0x17784b), danger = c(0xcc3640),
        nav = c(0x1f1b4d), onNav = c(0xd2d0ec), shadow = Color(0x241F1B4D), dark = false,
    )
    val coralDark = IvoColors(
        bg = c(0x15132e), surface = c(0x1f1c42), surfaceSoft = c(0x2a2656), ink = c(0xeeedf8), inkMuted = c(0xa9a6cc), line = c(0x332f66),
        primary = c(0xff8a94), onPrimary = c(0x2a0f1a), primaryText = c(0xff8a94), primarySoft = c(0x4a2238), onPrimarySoft = c(0xffc3c9),
        header = c(0x2b2580), onHeader = c(0xffffff), accent = c(0x8f88ff), onAccent = c(0x15123a), success = c(0x4fd08f), danger = c(0xff7a80),
        nav = c(0x2a2656), onNav = c(0xd2d0ec), shadow = Color(0x66000000), dark = true,
    )

    fun pick(palette: Int, dark: Boolean): IvoColors = when (palette) {
        1 -> if (dark) mintDark else mintLight
        2 -> if (dark) coralDark else coralLight
        else -> if (dark) periwinkleDark else periwinkleLight
    }
}

val LocalColors = staticCompositionLocalOf { Palettes.periwinkleLight }

@OptIn(ExperimentalTextApi::class)
private fun mf(w: Int) = Font(R.font.manrope, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Manrope = FontFamily(mf(500), mf(600), mf(700), mf(800))

object T {
    val display = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(800), fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.02).em)
    val title = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(800), fontSize = 22.sp, lineHeight = 28.sp)
    val big = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(800), fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.01).em)
    val heading = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(700), fontSize = 17.sp, lineHeight = 24.sp)
    val body = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(500), fontSize = 15.sp, lineHeight = 22.sp)
    val bodyStrong = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 15.sp, lineHeight = 21.sp)
    val button = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(700), fontSize = 15.sp, lineHeight = 20.sp)
    val label = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 13.sp, lineHeight = 18.sp)
    val labelBold = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(700), fontSize = 13.sp, lineHeight = 18.sp)
    val caption = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(500), fontSize = 12.sp, lineHeight = 16.sp)
    val kicker = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(800), fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.08.em)
}

@Composable
fun GotvarnikTheme(colors: IvoColors, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalColors provides colors, content = content)
}
