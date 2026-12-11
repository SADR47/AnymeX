package com.anymex.app.ui

import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Size

import androidx.compose.ui.focus.onFocusChanged

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState

import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.anymex.app.data.MediaType
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One set of sizes for every screen. Roomy and readable. */
object Dimens {
    val screen = 16.dp
    val gapS = 8.dp
    val gapM = 12.dp
    val gapL = 16.dp
    val section = 28.dp
    val coverRadius = 12.dp
    val cardRadius = 18.dp
    val poster = 112.dp
    val posterLarge = 132.dp
    val avatarS = 40.dp
    val avatarL = 56.dp
    val rowHeight = 134.dp
    val coverWidth = 80.dp
    val button = 44.dp
    val control = 34.dp
    val icon = 40.dp
    /** Every icon is one of two sizes: [glyph] in buttons and rows, [glyphL] in the tab bar. */
    val glyph = 20.dp
    val glyphL = 24.dp
    val bar = 5.dp
    val corner = 6.dp
    val header = 64.dp
}

/** One motion curve for every screen, plus the springs the glass uses. */
object Motion {
    val easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val MS = 260
    const val EXIT = 170
    fun <T> spec(ms: Int = MS): FiniteAnimationSpec<T> = tween(ms, easing = easing)
    fun <T> bouncy(): SpringSpec<T> = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
    fun <T> soft(): SpringSpec<T> = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalNavScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Blur source behind the floating glass (tab bar). Null where there is nothing to blur. */
val LocalHaze = staticCompositionLocalOf<HazeState?> { null }

/** Space lists leave at the bottom so the floating tab bar never covers the last row. */
val LocalBarPadding = compositionLocalOf { 0.dp }

/** Widest content gets on big or sideways screens; wider than this and it sits centred. */
val MaxContentWidth = 720.dp

/** Centres content and caps its width (landscape, tablets). */
fun Modifier.contentWidth(max: Dp = MaxContentWidth): Modifier = fillMaxWidth().wrapContentWidth().widthIn(max = max)

/**
 * Small vibrations, using Android's own feedback types so each phone plays them the way its maker tuned them
 * (and they follow the phone's touch-feedback setting). [enabled] mirrors the Haptics switch in Settings.
 */
class Haptics(private val view: android.view.View) {
    /** A selection moved (pill, tab, status). */
    fun tick() = play(android.view.HapticFeedbackConstants.CLOCK_TICK)
    /** A button press. */
    fun tap() = play(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
    /** Something was saved or added. */
    fun confirm() = play(if (android.os.Build.VERSION.SDK_INT >= 30) android.view.HapticFeedbackConstants.CONFIRM else android.view.HapticFeedbackConstants.VIRTUAL_KEY)
    /** Long press, or finishing a title. */
    fun heavy() = play(android.view.HapticFeedbackConstants.LONG_PRESS)

    private fun play(type: Int) {
        if (enabled) view.performHapticFeedback(type)
    }

    companion object {
         var enabled = true
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

/** Shows or hides the status bar; swiping down from the top edge brings it back for a moment. */
object StatusBar {
    private var controller: androidx.core.view.WindowInsetsControllerCompat? = null
    var hidden by mutableStateOf(false)
        private set

    fun attach(window: android.view.Window, view: android.view.View) {
        controller = androidx.core.view.WindowCompat.getInsetsController(window, view).also {
            it.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    /** The app is full screen: the status bar stays hidden (a swipe down from the top peeks at it). */
    fun hide() {
        hidden = true
        controller?.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
    }

    /** Kept for call sites; the status bar no longer comes back while the app is open. */
    fun show() {}
}

/** Put on a scrolling list: scrolling down hides the status bar, scrolling up brings it back. */
@Composable
fun rememberAutoHideStatusBar(): androidx.compose.ui.input.nestedscroll.NestedScrollConnection = remember {
    object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
        private var travel = 0f
        override fun onPreScroll(
            available: Offset,
            source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
        ): Offset {
            if (kotlin.math.abs(available.y) < kotlin.math.abs(available.x)) return Offset.Zero
            travel = if ((travel < 0) == (available.y < 0)) travel + available.y else available.y
            if (travel < -40f) StatusBar.hide() else if (travel > 40f) StatusBar.show()
            return Offset.Zero
        }
    }
}

/** Starting to scroll, or tapping empty space, closes the keyboard. */
@Composable
fun Modifier.dismissKeyboard(): Modifier {
    val focus = LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val connection = remember(focus) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
            ): Offset {
                if (available != Offset.Zero) {
                    keyboard?.hide()
                    focus.clearFocus()
                }
                return Offset.Zero
            }
        }
    }
    return this
        .pointerInput(focus) {
            detectTapGestures {
                keyboard?.hide()
                focus.clearFocus()
            }
        }
        .nestedScroll(connection)
}

/** Kept for call sites; covers no longer fly on their own (the whole card grows instead, see [sharedCard]). */
@Composable
fun Modifier.sharedCover(@Suppress("UNUSED_PARAMETER") type: MediaType, @Suppress("UNUSED_PARAMETER") id: Long): Modifier = this

/**
 * Marks a card or poster as something a title page can grow out of: when a finger lands on it, its place on
 * screen is remembered, and the page that opens starts at exactly that spot and size.
 */
@Composable
fun Modifier.growSource(corner: Dp = Dimens.cardRadius): Modifier {
    val box = remember { arrayOf<androidx.compose.ui.geometry.Rect?>(null) }
    val density = LocalDensity.current
    return onGloballyPositioned { box[0] = it.boundsInRoot() }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                box[0]?.let { TapOrigin.rect = it; TapOrigin.corner = with(density) { corner.toPx() } }
            }
        }
}

/** Kept for call sites (the card grows as a whole, see [growSource]). */
@Composable
fun Modifier.sharedCard(@Suppress("UNUSED_PARAMETER") type: MediaType, @Suppress("UNUSED_PARAMETER") id: Long, corner: Dp = Dimens.cardRadius): Modifier =
    growSource(corner)

/**
 * The title page grows out of the card or poster that was tapped and shrinks back into it when closed; the back
 * swipe drags the shrink. Drawn as a moving, scaling picture of the page (no re-layout), so it stays smooth.
 * Without a card (opened from somewhere else) it grows gently from the middle.
 */
@OptIn(androidx.compose.animation.ExperimentalAnimationApi::class)
@Composable
fun Modifier.growIntoPage(): Modifier {
    val start = remember { TapOrigin.rect.also { TapOrigin.rect = null } }
    val corner = remember { TapOrigin.corner }
    val scope = LocalNavScope.current ?: return this
    val p by scope.transition.animateFloat(
        transitionSpec = { tween(420, easing = Motion.easing) },
        label = "grow",
    ) { if (it == androidx.compose.animation.EnterExitState.Visible) 1f else 0f }
    return graphicsLayer {
        val t = p
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@graphicsLayer
        if (start == null || start.width <= 0f) {
            val s = 0.9f + 0.1f * t
            scaleX = s; scaleY = s
            alpha = t
            return@graphicsLayer
        }
        // Same scale both ways (nothing gets squashed); the clip shows only the card-sized part at first.
        val s0 = start.width / w
        val s = s0 + (1f - s0) * t
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
        scaleX = s; scaleY = s
        translationX = start.left * (1f - t)
        translationY = start.top * (1f - t)
        val visibleH = (start.height / s0) + (h - start.height / s0) * t
        val radius = (corner / s0) * (1f - t)
        shape = object : Shape {
            override fun createOutline(size: Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
                androidx.compose.ui.graphics.Outline.Rounded(
                    androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, visibleH.coerceAtMost(size.height), androidx.compose.ui.geometry.CornerRadius(radius)),
                )
        }
        clip = true
        // The page fades in over the card during the first part, so the card seems to open up.
        alpha = (t * 2.5f).coerceAtMost(1f)
    }
}

@Composable
fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Page background: the night base with a soft accent glow top-left and a warm one lower right. */
@Composable
fun Modifier.appBackground(): Modifier {
    val c = MaterialTheme.colorScheme
    val dark = isDarkTheme()
    val glow = c.primary.copy(alpha = if (dark) 0.05f else 0.04f)
    val warm = Color.Transparent
    return background(c.background).drawBehind {
        drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), Offset(size.width * 0.1f, 0f), size.width * 1.1f))
        drawRect(Brush.radialGradient(listOf(warm, Color.Transparent), Offset(size.width, size.height * 0.6f), size.width))
    }
}

/**
 * Liquid glass: a see-through tint, a bright edge along the top that catches the light and fades lower down,
 * and a soft sheen. [selected] tints it with the accent and a lighter accent edge (the accent never paints solid).
 * With [blur], content behind it is frosted (Android 12+, plain tint before that).
 */
@Composable
fun Modifier.glass(shape: Shape, blur: Boolean = false, selected: Boolean = false, floating: Boolean = blur): Modifier {
    val dark = isDarkTheme()
    val c = MaterialTheme.colorScheme
    // Quiet boxes: things that sit in the page get only a faint fill (no edge, no sheen) so they blend in.
    // Real glass is kept for what floats above content: the tab bar, the undo bar, buttons over covers.
    if (!floating) {
        val fill = if (dark) Color.White.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.8f)
        val tint = if (selected) c.primary.copy(alpha = if (dark) 0.14f else 0.10f).compositeOver(fill) else fill
        return clip(shape).background(tint)
    }
    val base = if (dark) Color(0xFF1C1C20).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.62f)
    val tint = if (selected) c.primary.copy(alpha = if (dark) 0.22f else 0.16f).compositeOver(base) else base
    val top = when {
        selected -> c.primary.copy(alpha = 0.55f)
        dark -> Color.White.copy(alpha = 0.22f)
        else -> Color.White
    }
    val bottom = when {
        selected -> c.primary.copy(alpha = 0.18f)
        dark -> Color.White.copy(alpha = 0.04f)
        else -> Color.Black.copy(alpha = 0.06f)
    }
    val sheen = Color.White.copy(alpha = if (dark) 0.05f else 0.25f)
    val bg = c.background
    val haze = LocalHaze.current
    val clipped = clip(shape)
    val filled = if (blur && haze != null) {
        clipped.hazeEffect(haze) {
            blurRadius = 24.dp
            backgroundColor = bg
            tints = listOf(HazeTint(tint))
            noiseFactor = 0f
        }
    } else {
        clipped.background(tint)
    }
    return filled
        .drawBehind { drawRect(Brush.verticalGradient(listOf(sheen, Color.Transparent), endY = size.height * 0.5f)) }
        .border(1.dp, Brush.verticalGradient(listOf(top, bottom)), shape)
}

/** Squishes a little while pressed and springs back. */
@Composable
fun Modifier.squish(interaction: MutableInteractionSource, amount: Float = 0.94f, haptic: Boolean = false): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    // Buttons buzz the moment the finger lands, not when it lifts, so the feel matches the squish.
    if (haptic) {
        val haptics = rememberHaptics()
        LaunchedEffect(pressed) { if (pressed) haptics.tap() }
    }
    val s by animateFloatAsState(if (pressed) amount else 1f, Motion.bouncy(), label = "squish")
    return graphicsLayer { scaleX = s; scaleY = s }
}

@Composable
fun Cover(url: String?, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(Dimens.coverRadius)) {
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(200).build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

/** Round glass icon button, 44dp; squishes when pressed. */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    val c = MaterialTheme.colorScheme
    val tint = when {
        !enabled -> c.outline
        accent -> c.onPrimaryContainer
        else -> c.onSurface
    }
    Box(
        modifier
            .size(Dimens.icon)
            .squish(interaction, 0.86f, haptic = true)
            .glass(CircleShape)
            .clickable(interaction, LocalIndication.current, enabled = enabled, role = Role.Button) {
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(Dimens.glyph))
    }
}

/** Plus, minus and check: the same rounded Material icons as everywhere else, so every button matches. */
enum class Glyph { Plus, Minus, Check }

@Composable
fun GlyphIcon(glyph: Glyph, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    val icon = when (glyph) {
        Glyph.Plus -> Icons.Rounded.Add
        Glyph.Minus -> Icons.Rounded.Remove
        Glyph.Check -> Icons.Rounded.Check
    }
    Icon(icon, contentDescription = null, tint = color, modifier = modifier.size(Dimens.glyph))
}

/** Round glass button with a thin hand-drawn glyph (− in steppers, etc.). */
@Composable
fun GlyphButton(glyph: Glyph, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    Box(
        modifier.size(Dimens.icon).squish(interaction, 0.86f, haptic = true).glass(CircleShape)
            .semantics { contentDescription = description }
            .clickable(interaction, LocalIndication.current, enabled = enabled, role = Role.Button) {
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline)
    }
}

/** Glass spinner for pull to refresh: an accent arc that turns inside a small glass circle. */
@Composable
fun GlassSpinner(progress: Float, spinning: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "spin")
    val turn by t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "turn")
    val arc = MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        modifier.size(Dimens.icon).graphicsLayer {
            val s = if (spinning) 1f else progress.coerceIn(0f, 1f)
            scaleX = s; scaleY = s; alpha = s
        }.glass(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(20.dp)) {
            val w = 2.dp.toPx()
            val sweep = if (spinning) 270f else 300f * progress.coerceIn(0f, 1f)
            val start = if (spinning) turn else -90f
            drawArc(arc, start, sweep, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
        }
    }
}

/**
 * The add-one button: a thin plus in a glass circle that fills with accent liquid from the bottom.
 * The level shows how far through the title you are; each tap raises it with a little wave.
 * [completes]: this tap finishes the show (strong haptic + burst). [done]: full, shows a check, can't be tapped.
 */
@Composable
fun PlusButton(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fraction: Float = 0f,
    enabled: Boolean = true,
    completes: Boolean = false,
    done: Boolean = false,
    size: Dp = Dimens.icon,
    liquid: Boolean = false,
) {
    val haptics = rememberHaptics()
    var lastTap by remember { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val level by animateFloatAsState(if (done) 1f else fraction.coerceIn(0f, 1f), Motion.soft(), label = "level")
    val wave = remember { Animatable(0f) }
    val burst = remember { Animatable(1f) }
    val phase = rememberInfiniteTransition(label = "wave")
    val shift by phase.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "shift")
    val c = MaterialTheme.colorScheme
    val liquidTop = c.onPrimaryContainer.copy(alpha = 0.55f)
    val liquidBottom = c.primary.copy(alpha = 0.65f)
    val ink = if (enabled || done) c.onSurface else c.outline
    val sparks = listOf(c.primary, c.onPrimaryContainer, c.tertiary)

    Box(
        modifier
            .size(size)
            .semantics { contentDescription = description }
            .drawBehind {
                val p = burst.value
                if (p < 1f) {
                    val r0 = this.size.minDimension / 2f
                    repeat(10) { i ->
                        val a = Math.toRadians(i * 36.0 + 18.0)
                        val d = r0 + p * r0 * 0.9f
                        drawCircle(
                            sparks[i % sparks.size].copy(alpha = 1f - p),
                            radius = 3.dp.toPx() * (1f - p * 0.6f),
                            center = Offset(center.x + d * cos(a).toFloat(), center.y + d * sin(a).toFloat()),
                        )
                    }
                }
            }
            .squish(interaction, 0.84f, haptic = true)
            .glass(CircleShape, selected = done)
            .drawBehind {
                if (liquid && level > 0.001f) {
                    val w = this.size.width
                    val h = this.size.height
                    val y = h * (1f - level)
                    val amp = (2.dp.toPx() + wave.value * 4.dp.toPx()) * (if (level >= 0.999f) 0f else 1f)
                    val path = Path().apply {
                        moveTo(0f, y)
                        val steps = 16
                        for (i in 0..steps) {
                            val x = w * i / steps
                            lineTo(x, y + amp * sin(shift + i * 6.2832f / steps).toFloat())
                        }
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(path, Brush.verticalGradient(listOf(liquidTop, liquidBottom), startY = y, endY = h))
                }
            }
            .clickable(interaction, LocalIndication.current, enabled = enabled && !done, role = Role.Button) {
                // Quick double taps count once, so a shaky tap can't add two episodes.
                val now = SystemClock.uptimeMillis()
                if (now - lastTap < 350) return@clickable
                lastTap = now
                if (completes) haptics.heavy()
                onClick()
                scope.launch {
                    wave.snapTo(1f)
                    wave.animateTo(0f, tween(900, easing = LinearOutSlowInEasing))
                }
                if (completes) scope.launch {
                    burst.snapTo(0f)
                    burst.animateTo(1f, tween(650, easing = LinearOutSlowInEasing))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(if (done) Glyph.Check else Glyph.Plus, color = ink)
    }
}

/** Bookmark that morphs into a check with a bounce once added. */
@Composable
fun BookmarkButton(added: Boolean, description: String, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    val c = MaterialTheme.colorScheme
    Box(
        modifier.size(36.dp).squish(interaction, 0.84f, haptic = true).glass(CircleShape, selected = added, floating = true)
            .clickable(interaction, LocalIndication.current, enabled = !added, role = Role.Button) {
                onAdd()
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            added,
            transitionSpec = {
                (scaleIn(Motion.bouncy(), initialScale = 0.4f) + fadeIn(Motion.spec())) togetherWith
                    (scaleOut(Motion.spec(Motion.EXIT), targetScale = 0.4f) + fadeOut(Motion.spec(Motion.EXIT)))
            },
            label = "bookmark",
        ) { a ->
            Icon(
                if (a) Icons.Rounded.Check else Icons.Rounded.BookmarkAdd,
                contentDescription = if (a) "In your list" else description,
                tint = if (a) c.onPrimaryContainer else c.onSurface,
                modifier = Modifier.size(Dimens.glyph),
            )
        }
    }
}

private val countedOnce = mutableSetOf<String>()

/**
 * A number that rolls up from zero the first time it shows, and rolls to each new value.
 * With a [key] it counts up only once per app run; scrolling back to it just shows the number.
 */
@Composable
fun AnimatedCount(value: Float, format: (Float) -> String, style: TextStyle, modifier: Modifier = Modifier, key: String? = null) {
    // Numbers just show; no count-up (it replayed every launch and looked odd with zeros).
    val play = false
    val a = remember { Animatable(value) }
    LaunchedEffect(value) { a.snapTo(value) }
    Text(format(a.value), style = style, modifier = modifier)
}

/** Rolls a changing number up (or down) like an odometer. */
@Composable
fun RollingNumber(value: Int, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val up = targetState > initialState
            (slideInVertically(Motion.soft()) { if (up) it else -it } + fadeIn(Motion.spec())) togetherWith
                (slideOutVertically(Motion.soft()) { if (up) -it else it } + fadeOut(Motion.spec(Motion.EXIT)))
        },
        label = "roll",
        modifier = modifier,
    ) { v -> Text("$v", style = style, color = color) }
}

/** Rows fade and slide up one after another the first time a list shows. */
class Stagger internal constructor(internal val start: Long)

@Composable
fun rememberStagger(vararg keys: Any?): Stagger {
    // Saved with the page, so coming back to it (e.g. from a title) shows the list as it was instead of fading it in again.
    val start = androidx.compose.runtime.saveable.rememberSaveable(*keys) { SystemClock.uptimeMillis() }
    return remember(start) { Stagger(start) }
}

@Composable
fun Modifier.stagger(s: Stagger, index: Int): Modifier {
    val play = remember { index < 12 && SystemClock.uptimeMillis() - s.start < 700 }
    val p = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (play) {
            delay(index * 45L)
            p.animateTo(1f, tween(380, easing = Motion.easing))
        }
    }
    return graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * 28.dp.toPx()
    }
}

/** Rounded progress bar in the accent; grows with a soft spring. */
@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), Motion.soft(), label = "progress")
    Box(
        modifier.fillMaxWidth().height(Dimens.bar).clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
    ) {
        val c = MaterialTheme.colorScheme
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(f).clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(c.primary.copy(alpha = 0.75f), c.onPrimaryContainer))),
        )
    }
}

/** Small pill; tinted with the accent when [selected]. */
@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    val fg by animateColorAsState(if (selected) c.onPrimary else c.onSurfaceVariant, Motion.spec(), label = "fg")
    Box(
        modifier.height(Dimens.control).squish(interaction).pill(selected, plain = true)
            .clickable(interaction, LocalIndication.current, role = Role.Tab) {
                if (!selected) haptics.tick()
                onClick()
            }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1) }
}

/**
 * Row of options with one liquid glass pill behind the chosen one. When the choice changes the pill slides
 * over; its leading edge moves first and the trailing edge catches up, so it stretches like liquid.
 */
@Composable
fun LiquidPillRow(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    fill: Boolean = false,
    height: Dp = Dimens.control,
    framed: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val bounds = remember(options) { mutableStateListOf<Pair<Float, Float>>().apply { repeat(options.size) { add(0f to 0f) } } }
    val target = bounds.getOrNull(selected) ?: (0f to 0f)
    val movingRight = remember { mutableStateOf(true) }
    var last by remember { mutableIntStateOf(selected) }
    if (last != selected) {
        movingRight.value = selected > last
        last = selected
    }
    val fast = spring<Float>(dampingRatio = 0.8f, stiffness = 900f)
    val slow = spring<Float>(dampingRatio = 0.75f, stiffness = 260f)
    val left by animateFloatAsState(target.first, if (movingRight.value) slow else fast, label = "l")
    val right by animateFloatAsState(target.first + target.second, if (movingRight.value) fast else slow, label = "r")
    val scroll = rememberScrollState()
    Box(
        modifier
            .then(if (framed) Modifier.pillTrack().padding(3.dp) else Modifier)
            .then(if (scrollable) Modifier.horizontalScroll(scroll) else Modifier),
    ) {
        if (right > left) {
            Box(
                Modifier.offset { IntOffset(left.toInt(), 0) }
                    .width(with(density) { (right - left).toDp() }).height(height)
                    .pill(selected = true),
            )
        }
        Row(
            if (fill) Modifier.fillMaxWidth() else Modifier,
            horizontalArrangement = if (fill) Arrangement.SpaceEvenly else Arrangement.spacedBy(if (framed) 0.dp else Dimens.gapS),
        ) {
            options.forEachIndexed { i, label ->
                val on = i == selected
                val fg by animateColorAsState(if (on) c.onPrimary else c.onSurfaceVariant, Motion.spec(), label = "fg")
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .then(if (fill) Modifier.weight(1f) else Modifier)
                        .height(height)
                        .onPlaced { bounds[i] = it.positionInParent().x to it.size.width.toFloat() }
                        .squish(interaction)
                        .clip(RoundedCornerShape(50))
                        .clickable(interaction, indication = null, role = Role.Tab) {
                            if (i != selected) haptics.tick()
                            onSelect(i)
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1) }
            }
        }
    }
}
/** Tinted status label (Watching, Completed, ...). */
@Composable
fun StatusChip(status: String, modifier: Modifier = Modifier) {
    val (label, color) = statusStyle(status)
    Text(
        label, style = MaterialTheme.typography.labelMedium, color = color,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun statusStyle(status: String): Pair<String, Color> {
    val dark = isDarkTheme()
    fun pick(d: Long, l: Long) = Color(if (dark) d else l)
    return when (status) {
        "watching" -> "Watching" to MaterialTheme.colorScheme.primary
        "reading" -> "Reading" to MaterialTheme.colorScheme.primary
        "completed" -> "Completed" to pick(0xFF6FDCA4, 0xFF1E8A57)
        "on_hold" -> "On hold" to pick(0xFFFFC857, 0xFF9A6A00)
        "dropped" -> "Dropped" to pick(0xFFA0A4B8, 0xFF6B7085)
        "plan_to_watch" -> "Plan to watch" to pick(0xFF7FC8FF, 0xFF1D6FB0)
        "plan_to_read" -> "Plan to read" to pick(0xFF7FC8FF, 0xFF1D6FB0)
        else -> status.replace('_', ' ').replaceFirstChar { it.uppercase() } to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/** Anime | Manga glass switch; a liquid pill slides to the chosen side. */
@Composable
fun TypeToggle(selected: MediaType, onSelect: (MediaType) -> Unit, modifier: Modifier = Modifier) {
    LiquidPillRow(
        MediaType.entries.map { it.name },
        MediaType.entries.indexOf(selected),
        onSelect = { onSelect(MediaType.entries[it]) },
        modifier = modifier,
        scrollable = false,
        framed = true,
        height = 30.dp,
    )
}
/**
 * Header area: sits on the page glow, clear of the status bar and camera cut-out. Keeps the same gap when
 * the status bar hides, so nothing jumps.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeaderBand(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
        content = content,
    )
}

@Composable
fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

/** Placeholder cards with a slow shimmer while the list loads. */
@Composable
fun SkeletonRows(count: Int = 6) {
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "x")
    val hi = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Column(Modifier.padding(horizontal = Dimens.screen), verticalArrangement = Arrangement.spacedBy(Dimens.gapM)) {
        repeat(count) {
            Row(
                Modifier.fillMaxWidth().height(Dimens.rowHeight).glass(RoundedCornerShape(Dimens.cardRadius))
                    .drawBehind {
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, hi, Color.Transparent),
                                start = Offset(size.width * x - size.width * 0.4f, 0f),
                                end = Offset(size.width * x + size.width * 0.4f, size.height),
                            ),
                        )
                    },
            ) {}
        }
    }
}

/**
 * MAL-style horizontal number picker: swipe or tap; the centred value sits in an accent bubble.
 * Snaps to whole items and ticks with a light haptic.
 */
@Composable
fun <T> HorizontalPicker(
    values: List<T>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
) {
    val itemWidth = 64.dp
    val itemPx = with(LocalDensity.current) { itemWidth.toPx() }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, values.lastIndex))
    val haptics = rememberHaptics()
    val centered by remember {
        derivedStateOf {
            (state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0)
                .coerceIn(0, values.lastIndex)
        }
    }
    var auto by remember { mutableStateOf(false) }

    LaunchedEffect(centered) {
        // A tick for every number that passes the centre while scrolling.
        if (state.isScrollInProgress) haptics.tick()
        if (!auto && centered != selectedIndex) {
            onSelected(centered)
        }
    }
    LaunchedEffect(selectedIndex) {
        if (centered != selectedIndex && !state.isScrollInProgress) {
            auto = true
            try { state.animateScrollToItem(selectedIndex.coerceIn(0, values.lastIndex)) } finally { auto = false }
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(56.dp)) {
        val side = (maxWidth - itemWidth) / 2
        Box(Modifier.align(Alignment.Center).size(itemWidth - 6.dp, 44.dp).pill(selected = true))
        LazyRow(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(horizontal = side),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(values.size) { i ->
                val on = i == centered
                val scale by animateFloatAsState(if (on) 1.15f else 1f, Motion.bouncy(), label = "pick")
                Box(
                    Modifier.width(itemWidth).fillMaxHeight()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            onSelected(i)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(values[i]),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
                    )
                }
            }
        }
    }
}

/** The one header for every screen: optional glass back button, big title, actions; extra content below. */
@Composable
fun ScreenHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    backIcon: ImageVector = Icons.AutoMirrored.Rounded.ArrowBack,
    actions: @Composable RowScope.() -> Unit = {},
    below: @Composable ColumnScope.() -> Unit = {},
) {
    HeaderBand {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Dimens.screen),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
        ) {
            if (onBack != null) {
                RoundIconButton(backIcon, "Back", onBack)
                Spacer(Modifier.width(4.dp))
            }
            Text(
                title, style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            actions()
        }
        below()
    }
}

/** Section title used on every screen. [inset] adds the screen side padding. */
@Composable
fun SectionHeader(
    text: String,
    trailing: String? = null,
    inset: Boolean = true,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = if (inset) Dimens.screen else 0.dp)
            .padding(top = Dimens.section, bottom = Dimens.gapM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (action != null) {
            Text(
                action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onAction)
                    .padding(horizontal = Dimens.gapS, vertical = 6.dp),
            )
        }
    }
}

/** Cover with a title and a grey line under it; every horizontal shelf uses this. */
@Composable
fun Poster(
    cover: String?,
    title: String,
    line: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = Dimens.poster,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier.width(width).growSource(Dimens.coverRadius).squish(interaction, 0.95f)
            .clickable(interaction, indication = null, onClick = onClick),
    ) {
        Box {
            Cover(cover, Modifier.fillMaxWidth().aspectRatio(0.7f))
            overlay()
        }
        Text(
            title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Dimens.gapS),
        )
        if (line != null) {
            Text(
                line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Horizontal shelf of posters with the screen side padding. */
@Composable
fun PosterRow(userScrollEnabled: Boolean = true, content: LazyListScope.() -> Unit) {
    LazyRow(
        userScrollEnabled = userScrollEnabled,
        contentPadding = PaddingValues(horizontal = Dimens.screen),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
        content = content,
    )
}

/** Round picture in a glass ring, or the first letter on tinted glass. */
@Composable
fun Avatar(name: String, url: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).glass(CircleShape, selected = url == null).padding(if (url != null) 2.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            Cover(url, Modifier.fillMaxSize(), CircleShape)
        } else {
            Text(
                name.take(1).uppercase(), color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.42f).sp,
            )
        }
    }
}

/** Avatar, name and one grey line; under the header on You and a friend's page. */
@Composable
fun ProfileBlock(name: String, picture: String?, line: String?) {
    Row(
        Modifier.fillMaxWidth().padding(start = Dimens.screen, end = Dimens.screen, top = Dimens.gapS, bottom = Dimens.gapL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(name, picture, Dimens.avatarL)
        Column(Modifier.weight(1f).padding(start = Dimens.gapL)) {
            Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (line != null) {
                Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The one search field: a glass pill under a header. */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onFocusChange: (Boolean) -> Unit = {},
) {
    val focus = LocalFocusManager.current
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().padding(start = Dimens.screen, end = Dimens.screen, bottom = Dimens.gapM)
            .heightIn(min = 52.dp)
            .pill()
            .onFocusChanged { onFocusChange(it.isFocused) },
        singleLine = true,
        shape = RoundedCornerShape(50),
        textStyle = MaterialTheme.typography.bodyLarge,
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(Dimens.glyph)) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(Dimens.glyph))
                }
            }
        },
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

/** The one button: a soft pill; [accent] tints it with the accent. 44dp tall. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accent: Boolean = false,
) {
    val shape = RoundedCornerShape(50)
    val c = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    val fg = when {
        !enabled -> c.outline
        accent -> c.onPrimary
        else -> c.onSurface
    }
    Row(
        modifier.heightIn(min = Dimens.button).squish(interaction, 0.95f, haptic = true)
            .pill(selected = accent && enabled)
            .clickable(interaction, LocalIndication.current, enabled = enabled, role = Role.Button) {
                onClick()
            }
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(Dimens.glyph))
            Spacer(Modifier.width(Dimens.gapS))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
    }
}

/** Glass rounded card. */
@Composable
fun Modifier.card(): Modifier = glass(RoundedCornerShape(Dimens.cardRadius))


/** The gap under the (hidden) status bar and camera cut-out; content never goes above it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopInset() {
    Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)))
}

/**
 * The one pill look, for every pill in the app: a faint fill with no edge, so it sits in the page instead of on
 * top of it. [selected] is solid white (ink in light mode) with dark text ([MaterialTheme] onPrimary) on it.
 * [plain]: an unselected option in a group is just text, no fill.
 */
@Composable
fun Modifier.pill(selected: Boolean = false, shape: Shape = RoundedCornerShape(50), plain: Boolean = false): Modifier {
    val dark = isDarkTheme()
    val c = MaterialTheme.colorScheme
    val fill = when {
        selected -> c.primary
        plain -> Color.Transparent
        dark -> Color.White.copy(alpha = 0.06f)
        else -> Color.Black.copy(alpha = 0.045f)
    }
    return clip(shape).background(fill)
}

/** The groove a group of pills sits in (status bar, Anime | Manga): slightly darker than the page, no edge. */
@Composable
fun Modifier.pillTrack(shape: Shape = RoundedCornerShape(50)): Modifier {
    // No fill: the options sit straight on the page; only the selected one is solid.
    return clip(shape)
}

/** Index of the item whose centre is closest to [x]; items are (left, width) pairs. */
fun nearestIndex(bounds: List<Pair<Float, Float>>, x: Float): Int =
    bounds.indices.minByOrNull { kotlin.math.abs(x - (bounds[it].first + bounds[it].second / 2f)) } ?: 0


/**
 * A soft fade over the top edge (under the hidden status bar and camera), so content scrolling up melts away
 * there instead of being cut off by the camera cut-out.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopFade(modifier: Modifier = Modifier) {
    val bg = MaterialTheme.colorScheme.background
    Box(
        modifier.fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout))
            .padding(bottom = 0.dp)
            .drawBehind {
                // Reaches a little below the inset so the fade feels gradual.
                val h = size.height + 18.dp.toPx()
                drawRect(
                    Brush.verticalGradient(0f to bg, 0.55f to bg.copy(alpha = 0.85f), 1f to Color.Transparent, endY = h),
                    size = Size(size.width, h),
                )
            },
    )
}

/** Where the last touch landed (0..1 of the screen); title pages grow out of it and shrink back into it. */
object TapOrigin {
    /** Where the tapped card or poster is on screen (set on touch by [growSource], taken by [growIntoPage]). */
    @Volatile var rect: androidx.compose.ui.geometry.Rect? = null
    @Volatile var corner = 0f

    @Volatile private var x = 0.5f
    @Volatile private var y = 0.5f
    private val byEntry = HashMap<String, androidx.compose.ui.graphics.TransformOrigin>()

    /** Title cards on screen right now (key -> count), so a title page knows whether it can grow out of one. */
    val cards = HashMap<String, Int>()

    fun hasCard(type: String?, id: Long?) = (cards["card-$type-$id"] ?: 0) > 0

    fun set(fx: Float, fy: Float) {
        x = fx.coerceIn(0f, 1f); y = fy.coerceIn(0f, 1f)
    }

    /** Taken when a page opens, and kept for that page so it closes back into the same spot. */
    fun open(entryId: String) = byEntry.getOrPut(entryId) { androidx.compose.ui.graphics.TransformOrigin(x, y) }

    /** Whether this page grew out of a card (decided once, when it opened). */
    private val grew = HashMap<String, Boolean>()
    fun grewFromCard(entryId: String, type: String?, id: Long?) = grew.getOrPut(entryId) { hasCard(type, id) }

    fun close(entryId: String) = byEntry[entryId] ?: androidx.compose.ui.graphics.TransformOrigin.Center
}

/** Loading placeholder: a soft light band sweeps across, so waiting looks alive instead of frozen. */
@Composable
fun Modifier.shimmer(shape: Shape = RoundedCornerShape(Dimens.coverRadius)): Modifier {
    val dark = isDarkTheme()
    val base = if (dark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f)
    val shine = if (dark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.09f)
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "x")
    return clip(shape).background(base).drawBehind {
        val w = size.width
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, shine, Color.Transparent),
                start = Offset(w * x - w * 0.6f, 0f),
                end = Offset(w * x, size.height),
            ),
        )
    }
}
