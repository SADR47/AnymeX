package com.anymex.app.ui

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
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkAdd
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
    val button = 48.dp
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

private const val SHARED_COVERS = false

/** The cover flies between list, search and title page. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedCover(type: MediaType, id: Long): Modifier {
    if (!SHARED_COVERS) return this
    val shared = LocalSharedScope.current ?: return this
    val anim = LocalNavScope.current ?: return this
    return with(shared) {
        this@sharedCover.sharedElement(
            rememberSharedContentState("cover-${type.name}-$id"),
            animatedVisibilityScope = anim,
            boundsTransform = BoundsTransform { _: Rect, _: Rect -> tween(Motion.MS, easing = Motion.easing) },
        )
    }
}

@Composable
fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Page background: the night base with a soft violet glow top-left and a warm one lower right. */
@Composable
fun Modifier.appBackground(): Modifier {
    val c = MaterialTheme.colorScheme
    val dark = isDarkTheme()
    val glow = c.primary.copy(alpha = if (dark) 0.16f else 0.10f)
    val warm = c.tertiary.copy(alpha = if (dark) 0.07f else 0.05f)
    return background(c.background).drawBehind {
        drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), Offset(size.width * 0.1f, 0f), size.width * 1.1f))
        drawRect(Brush.radialGradient(listOf(warm, Color.Transparent), Offset(size.width, size.height * 0.6f), size.width))
    }
}

/**
 * Quiet glass: a see-through tint with a hairline light edge.
 * With [blur], content behind it is frosted (Android 12+, plain tint before that).
 */
@Composable
fun Modifier.glass(shape: Shape, blur: Boolean = false): Modifier {
    val dark = isDarkTheme()
    val tint = if (dark) Color(0xFF1E2232).copy(alpha = 0.60f) else Color.White.copy(alpha = 0.68f)
    val edge = if (dark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
    val bg = MaterialTheme.colorScheme.background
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
    return filled.border(1.dp, edge, shape)
}

/** Squishes a little while pressed and springs back. */
@Composable
fun Modifier.squish(interaction: MutableInteractionSource, amount: Float = 0.92f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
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
    val c = MaterialTheme.colorScheme
    val tint = when {
        !enabled -> c.outline
        accent -> c.primary
        else -> c.onSurface
    }
    Box(
        modifier
            .size(44.dp)
            .squish(interaction, 0.86f)
            .glass(CircleShape)
            .clickable(interaction, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/**
 * The add-one button: a thin plus in a glass circle.
 * Tap: squish, a quarter turn into a check and back, a haptic tick.
 * [completes]: this tap finishes the show, so it bursts and gives a strong haptic.
 * [done]: finished; shows a check on the accent and can't be tapped.
 */
@Composable
fun PlusButton(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    completes: Boolean = false,
    done: Boolean = false,
    size: Dp = 44.dp,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val turn = remember { Animatable(0f) }
    val burst = remember { Animatable(1f) }
    var flash by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (done) c.primary else Color.Transparent, Motion.spec(), label = "fill")
    val ink by animateColorAsState(if (done) c.onPrimary else if (enabled) c.onSurface else c.outline, Motion.spec(), label = "ink")
    val check by animateFloatAsState(if (done || flash) 1f else 0f, Motion.bouncy(), label = "check")
    val sparks = listOf(c.primary, c.tertiary, c.onSurface)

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
            .squish(interaction, 0.84f)
            .glass(CircleShape)
            .background(fill, CircleShape)
            .clickable(interaction, LocalIndication.current, enabled = enabled && !done, role = Role.Button) {
                haptic.performHapticFeedback(if (completes) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
                onClick()
                scope.launch {
                    turn.snapTo(0f)
                    turn.animateTo(90f, Motion.bouncy())
                    turn.snapTo(0f)
                }
                scope.launch {
                    flash = true
                    delay(420)
                    flash = false
                }
                if (completes) scope.launch {
                    burst.snapTo(0f)
                    burst.animateTo(1f, tween(650, easing = LinearOutSlowInEasing))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.5f)) {
            val s = this.size.minDimension
            val w = 1.75.dp.toPx()
            val plus = 1f - check
            if (plus > 0.01f) rotate(turn.value) {
                val r = s * 0.36f * (0.6f + 0.4f * plus)
                val col = ink.copy(alpha = plus)
                drawLine(col, Offset(center.x - r, center.y), Offset(center.x + r, center.y), w, StrokeCap.Round)
                drawLine(col, Offset(center.x, center.y - r), Offset(center.x, center.y + r), w, StrokeCap.Round)
            }
            if (check > 0.01f) {
                val k = 0.6f + 0.4f * check
                val path = Path().apply {
                    moveTo(center.x - s * 0.30f * k, center.y + s * 0.02f * k)
                    lineTo(center.x - s * 0.08f * k, center.y + s * 0.24f * k)
                    lineTo(center.x + s * 0.32f * k, center.y - s * 0.20f * k)
                }
                drawPath(path, ink.copy(alpha = check.coerceIn(0f, 1f)), style = Stroke(w * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** Bookmark that morphs into a check with a bounce once added. */
@Composable
fun BookmarkButton(added: Boolean, description: String, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val c = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (added) c.primary else Color.Transparent, Motion.spec(), label = "fill")
    Box(
        modifier.size(40.dp).squish(interaction, 0.84f).glass(CircleShape, blur = false).background(fill, CircleShape)
            .clickable(interaction, LocalIndication.current, enabled = !added, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                if (a) Icons.Filled.Check else Icons.Outlined.BookmarkAdd,
                contentDescription = if (a) "In your list" else description,
                tint = if (a) c.onPrimary else c.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** A number that rolls up from zero the first time it shows, and rolls to each new value. */
@Composable
fun AnimatedCount(value: Float, format: (Float) -> String, style: TextStyle, modifier: Modifier = Modifier) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(value) { a.animateTo(value, tween(900, easing = Motion.easing)) }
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
class Stagger internal constructor() {
    internal val start = SystemClock.uptimeMillis()
}

@Composable
fun rememberStagger(vararg keys: Any?): Stagger = remember(*keys) { Stagger() }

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
        Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
    }
}

/** Small pill: accent when [selected], glass otherwise. */
@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(if (selected) c.primary else Color.Transparent, Motion.spec(), label = "bg")
    val fg by animateColorAsState(if (selected) c.onPrimary else c.onSurfaceVariant, Motion.spec(), label = "fg")
    Box(
        modifier.heightIn(min = 40.dp).squish(interaction).glass(RoundedCornerShape(50)).background(bg, RoundedCornerShape(50))
            .clickable(interaction, LocalIndication.current, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1) }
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
private fun statusStyle(status: String): Pair<String, Color> {
    val dark = isDarkTheme()
    fun pick(d: Long, l: Long) = Color(if (dark) d else l)
    return when (status) {
        "watching" -> "Watching" to MaterialTheme.colorScheme.primary
        "reading" -> "Reading" to MaterialTheme.colorScheme.primary
        "completed" -> "Completed" to pick(0xFF6FDCA4, 0xFF1E8A57)
        "on_hold" -> "On hold" to pick(0xFFFFC857, 0xFF9A6A00)
        "dropped" -> "Dropped" to pick(0xFFFF7A85, 0xFFC23445)
        "plan_to_watch" -> "Plan to watch" to pick(0xFF7FC8FF, 0xFF1D6FB0)
        "plan_to_read" -> "Plan to read" to pick(0xFF7FC8FF, 0xFF1D6FB0)
        else -> status.replace('_', ' ').replaceFirstChar { it.uppercase() } to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/** Anime | Manga glass switch; the accent slides to the chosen side. */
@Composable
fun TypeToggle(selected: MediaType, onSelect: (MediaType) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(modifier.glass(RoundedCornerShape(50)).padding(3.dp)) {
        MediaType.entries.forEach { t ->
            val on = t == selected
            val bg by animateColorAsState(if (on) c.primary else Color.Transparent, Motion.spec(), label = "bg")
            val fg by animateColorAsState(if (on) c.onPrimary else c.onSurfaceVariant, Motion.spec(), label = "fg")
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(bg)
                    .clickable(role = Role.Tab) { onSelect(t) }
                    .heightIn(min = 38.dp).padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t.name, style = MaterialTheme.typography.labelLarge, color = fg) }
        }
    }
}

/** Header area: sits on the page glow, clear of the status bar and camera cut-out. */
@Composable
fun HeaderBand(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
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
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val hi = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.13f)
    Column(Modifier.padding(horizontal = Dimens.screen), verticalArrangement = Arrangement.spacedBy(Dimens.gapM)) {
        repeat(count) {
            Row(
                Modifier.fillMaxWidth().height(Dimens.rowHeight).clip(RoundedCornerShape(Dimens.cardRadius))
                    .drawBehind {
                        drawRect(base)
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
    val haptics = LocalHapticFeedback.current
    val centered by remember {
        derivedStateOf {
            (state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0)
                .coerceIn(0, values.lastIndex)
        }
    }
    var auto by remember { mutableStateOf(false) }

    LaunchedEffect(centered) {
        if (!auto && centered != selectedIndex) {
            onSelected(centered)
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
        Box(
            Modifier.align(Alignment.Center).size(itemWidth - 6.dp, 48.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), RoundedCornerShape(50)),
        )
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
                        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
    backIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    actions: @Composable RowScope.() -> Unit = {},
    below: @Composable ColumnScope.() -> Unit = {},
) {
    HeaderBand {
        Row(
            Modifier.fillMaxWidth().height(Dimens.header).padding(horizontal = Dimens.screen),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
        ) {
            if (onBack != null) {
                RoundIconButton(backIcon, "Back", onBack)
                Spacer(Modifier.width(4.dp))
            }
            Text(
                title,
                style = if (onBack != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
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
                action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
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
        modifier.width(width).squish(interaction, 0.95f)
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
fun PosterRow(content: LazyListScope.() -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Dimens.screen),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
        content = content,
    )
}

/** Round picture, or the first letter on a violet tint. */
@Composable
fun Avatar(name: String, url: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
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
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().padding(start = Dimens.screen, end = Dimens.screen, bottom = Dimens.gapM)
            .glass(RoundedCornerShape(50)),
        singleLine = true,
        shape = RoundedCornerShape(50),
        textStyle = MaterialTheme.typography.bodyLarge,
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) { Icon(Icons.Filled.Close, contentDescription = "Clear") }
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

/** The one button: solid pill (filled), accent pill, or glass pill (outline). 48dp tall. */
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
    val bg = when {
        !filled -> Color.Transparent
        !enabled -> c.surfaceVariant
        accent -> c.primary
        else -> c.onSurface
    }
    val fg = when {
        !enabled -> c.outline
        !filled -> c.onSurface
        accent -> c.onPrimary
        else -> c.surface
    }
    Row(
        modifier.heightIn(min = Dimens.button).squish(interaction, 0.95f)
            .then(if (filled) Modifier.clip(shape).background(bg) else Modifier.glass(shape))
            .clickable(interaction, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(Dimens.gapS))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
    }
}

/** Solid rounded card. */
@Composable
fun Modifier.card(): Modifier =
    clip(RoundedCornerShape(Dimens.cardRadius)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
