package bg.anastasov.gotvarnik.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

val R10 = RoundedCornerShape(10.dp)
val R14 = RoundedCornerShape(14.dp)
val R18 = RoundedCornerShape(18.dp)
val R22 = RoundedCornerShape(22.dp)
val R28 = RoundedCornerShape(28.dp)
val Pill = RoundedCornerShape(50)

@Composable
fun Txt(
    text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE, align: TextAlign? = null, strike: Boolean = false,
) {
    BasicText(
        text, modifier,
        style = style.copy(color = color, textAlign = align ?: TextAlign.Start, textDecoration = if (strike) TextDecoration.LineThrough else null),
        maxLines = maxLines, overflow = TextOverflow.Ellipsis,
    )
}

/** Натискане: свиване до 97% с пружина. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Modifier.pressLong(onClick: () -> Unit, onLong: () -> Unit, scaleTo: Float = 0.96f): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val s by animateFloatAsState(if (pressed) scaleTo else 1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), label = "pressl")
    return this.scale(s).combinedClickable(src, indication = null, role = Role.Button, onClick = onClick,
        onLongClick = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); onLong() })
}

@Composable
fun Modifier.press(onClick: () -> Unit, enabled: Boolean = true, scaleTo: Float = 0.97f): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) scaleTo else 1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), label = "press")
    return this.scale(s).clickable(src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

fun Modifier.card(c: IvoColors, shape: Shape = R22, elevation: Dp = 10.dp): Modifier =
    this.shadow(elevation, shape, ambientColor = c.shadow, spotColor = c.shadow).clip(shape).background(c.surface)

enum class BtnKind { Primary, Soft, Ghost, Danger }

@Composable
fun PillButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: BtnKind = BtnKind.Primary,
    icon: ImageVector? = null, enabled: Boolean = true, compact: Boolean = false,
) {
    val c = LocalColors.current
    val (bg, fg) = when (kind) {
        BtnKind.Primary -> c.primary to c.onPrimary
        BtnKind.Soft -> c.primarySoft to c.onPrimarySoft
        BtnKind.Ghost -> c.surfaceSoft to c.ink
        BtnKind.Danger -> c.surfaceSoft to c.danger
    }
    Row(
        modifier
            .press(onClick, enabled)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .clip(Pill).background(bg)
            .padding(horizontal = if (compact) 14.dp else 20.dp, vertical = if (compact) 10.dp else 15.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, fg, if (compact) 18.dp else 20.dp)
        Txt(text, if (compact) T.labelBold else T.button, fg, maxLines = 1)
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector, onClick: () -> Unit, bg: Color, fg: Color, modifier: Modifier = Modifier, size: Dp = 44.dp,
) {
    Box(modifier.size(size).press(onClick, scaleTo = 0.9f).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, fg, 20.dp)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    val bg by animateColorAsState(if (selected) c.primary else c.surfaceSoft, label = "chip")
    val fg by animateColorAsState(if (selected) c.onPrimary else c.ink, label = "chipfg")
    Box(Modifier.press(onClick).clip(Pill).background(bg).padding(horizontal = 16.dp, vertical = 9.dp)) {
        Txt(text, T.labelBold, fg, maxLines = 1)
    }
}

/** Кръгла отметка с пружина. */
@Composable
fun CheckDot(checked: Boolean, size: Dp = 24.dp, round: Boolean = true) {
    val c = LocalColors.current
    val bg by animateColorAsState(if (checked) c.primary else Color.Transparent, tween(180), label = "cb")
    val br by animateColorAsState(if (checked) c.primary else c.inkMuted.copy(alpha = 0.45f), tween(180), label = "cbb")
    val shape = if (round) CircleShape else RoundedCornerShape(8.dp)
    Box(Modifier.size(size).clip(shape).background(bg).border(2.dp, br, shape), contentAlignment = Alignment.Center) {
        AnimatedVisibility(checked, enter = scaleIn(spring(0.45f, Spring.StiffnessMedium)) + fadeIn(), exit = scaleOut() + fadeOut()) {
            Icon(Ic.check, c.onPrimary, size * 0.62f)
        }
    }
}

/** Плавно появяване: издигане с 8dp, едно след друго. */
@Composable
fun Appear(index: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!shown) { delay(40L * index.coerceAtMost(12)); shown = true } }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, .8f, .2f, 1f)), label = "appear")
    Box(modifier.graphicsLayer { alpha = a; translationY = (1f - a) * 8.dp.toPx() * 2 }) { content() }
}

/** Лист отдолу с пружина. */
@Composable
fun BottomSheet(visible: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalColors.current
    if (visible) BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
            Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss))
        }
        AnimatedVisibility(
            visible, modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { it },
            exit = slideOutVertically(tween(220)) { it },
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(c.bg)
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(5.dp).clip(Pill).background(c.line))
                content()
            }
        }
    }
}

@Composable
fun SheetOption(icon: ImageVector, title: String, sub: String, danger: Boolean = false, onClick: () -> Unit) {
    val c = LocalColors.current
    Row(
        Modifier.fillMaxWidth().press(onClick).card(c, R18, 3.dp).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Tile(icon, if (danger) c.surfaceSoft else c.primarySoft, if (danger) c.danger else c.onPrimarySoft)
        Column(Modifier.weight(1f)) {
            Txt(title, T.heading.copy(fontSize = T.bodyStrong.fontSize), if (danger) c.danger else c.ink)
            if (sub.isNotEmpty()) Txt(sub, T.caption, c.inkMuted)
        }
    }
}

@Composable
fun Tile(icon: ImageVector, bg: Color, fg: Color, size: Dp = 42.dp) {
    Box(Modifier.size(size).clip(R14).background(bg), contentAlignment = Alignment.Center) { Icon(icon, fg, 22.dp) }
}

/** Кратко съобщение долу („Добавено в списъка“). */
@Composable
fun Toast(msg: String?, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val c = LocalColors.current
    AnimatedVisibility(
        msg != null, modifier = modifier,
        enter = slideInVertically(spring(0.6f)) { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        var last by remember { mutableStateOf("") }
        if (msg != null) last = msg
        Row(
            Modifier.padding(16.dp).shadow(12.dp, Pill).clip(Pill).background(c.nav).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) { Icon(Ic.check, c.onPrimary, 14.dp) }
            Txt(last, T.labelBold, Color.White, Modifier.weight(1f, fill = false), maxLines = 2)
            var lastAction by remember { mutableStateOf<String?>(null) }
            if (msg != null) lastAction = action
            lastAction?.let { a ->
                Box(Modifier.press(onAction).clip(Pill).background(c.accent).padding(horizontal = 14.dp, vertical = 7.dp)) {
                    Txt(a, T.labelBold, c.onAccent)
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    val c = LocalColors.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Txt(text, T.heading, c.ink, Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    val c = LocalColors.current
    Column(modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp).clip(R28).background(c.primarySoft), contentAlignment = Alignment.Center) { Icon(icon, c.onPrimarySoft, 38.dp) }
        Spacer(Modifier.height(18.dp))
        Txt(title, T.title, c.ink, align = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Txt(text, T.body, c.inkMuted, align = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        action()
    }
}

/** Цвят за плочката на рецепта – по първата буква. */
fun tileColors(c: IvoColors, seed: String): Pair<Color, Color> {
    val light = listOf(
        Color(0xFFE6E7FD) to Color(0xFF3A3DB8), Color(0xFFFFF0D6) to Color(0xFF7A4A00),
        Color(0xFFE3F4EA) to Color(0xFF17784B), Color(0xFFFDE3E6) to Color(0xFFA8303E),
        Color(0xFFE0F1FA) to Color(0xFF1B5E85),
    )
    val dark = listOf(
        Color(0xFF2C2F6B) to Color(0xFFC9CBFF), Color(0xFF4A3510) to Color(0xFFFFD699),
        Color(0xFF1E4A35) to Color(0xFFA8EBC6), Color(0xFF4A2238) to Color(0xFFFFC3C9),
        Color(0xFF16405A) to Color(0xFFAEDCF5),
    )
    val l = if (c.dark) dark else light
    return l[(seed.hashCode() and 0x7fffffff) % l.size]
}
