package com.anymex.app.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.anymex.app.data.MediaType
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

/** One set of sizes for every screen. */
object Dimens {
    val screen = 16.dp
    val gapS = 8.dp
    val gapM = 12.dp
    val gapL = 16.dp
    val section = 24.dp
    val coverRadius = 8.dp
    val cardRadius = 12.dp
    val poster = 96.dp
    val posterLarge = 112.dp
    val avatarS = 36.dp
    val avatarL = 48.dp
    val rowHeight = 100.dp
    val coverWidth = 74.dp
    val button = 40.dp
    val bar = 3.dp
    val corner = 4.dp
    val header = 52.dp
}

/** One motion curve for every screen: snappy in (~220 ms), quicker out (~150 ms). */
object Motion {
    val easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val MS = 220
    const val EXIT = 150
    fun <T> spec(ms: Int = MS): FiniteAnimationSpec<T> = tween(ms, easing = easing)
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalNavScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

private const val SHARED_COVERS = false

/** The cover flies between list, search and title page. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedCover(type: MediaType, id: Long): Modifier {
    // Disabled: flying covers looked messy (they also jumped between tabs). Screens slide instead.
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
fun Cover(url: String?, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(Dimens.coverRadius)) {
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(150).build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

/** Round, borderless icon button with a soft tint; springs when pressed. 44dp visual, 48dp touch. */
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
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.86f else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
        label = "press",
    )
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.outline
        accent -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val bg = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(
        modifier
            .size(36.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

/** Rounded progress bar, animates with a soft spring. */
@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(
        fraction.coerceIn(0f, 1f),
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "progress",
    )
    Box(
        modifier.fillMaxWidth().height(Dimens.bar).clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
    }
}

/** Anime | Manga pill, top right of the list (like MAL's switch). */
@Composable
fun TypeToggle(selected: MediaType, onSelect: (MediaType) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant).padding(3.dp),
    ) {
        MediaType.entries.forEach { t ->
            val on = t == selected
            val bg by animateColorAsState(
                if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, Motion.spec(), label = "bg",
            )
            val fg by animateColorAsState(
                if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                Motion.spec(), label = "fg",
            )
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(bg)
                    .clickable(role = Role.Tab) { onSelect(t) }
                    .heightIn(min = 40.dp).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t.name, style = MaterialTheme.typography.labelLarge, color = fg) }
        }
    }
}

/** Header band behind the status bar; content stays clear of the status bar and camera cut-out. */
@Composable
fun HeaderBand(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        content = content,
    )
}

@Composable
fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

/** Pulsing placeholder rows while the list loads. */
@Composable
fun SkeletonRows(count: Int = 6) {
    val t = rememberInfiniteTransition(label = "skeleton")
    val alpha by t.animateFloat(
        0.35f, 0.75f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse), label = "a",
    )
    val c = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)
    Column {
        repeat(count) {
            Row(Modifier.fillMaxWidth().height(Dimens.rowHeight)) {
                Box(Modifier.width(Dimens.coverWidth).fillMaxHeight().background(c))
                Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.fillMaxWidth(0.7f).height(16.dp).background(c))
                    Box(Modifier.fillMaxWidth(0.4f).height(12.dp).background(c))
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.fillMaxWidth().height(Dimens.bar).background(c))
                }
            }
            Divider()
        }
    }
}

/**
 * MAL-style horizontal number picker: swipe or tap; the centred value is boxed.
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

    BoxWithConstraints(modifier.fillMaxWidth().height(52.dp)) {
        val side = (maxWidth - itemWidth) / 2
        // Soft bubble behind the chosen value.
        Box(
            Modifier.align(Alignment.Center).size(itemWidth - 8.dp, 44.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(50)),
        )
        LazyRow(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(horizontal = side),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(values.size) { i ->
                val on = i == centered
                Box(
                    Modifier.width(itemWidth).fillMaxHeight()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            onSelected(i)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(values[i]),
                        style = if (on) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The one header for every screen: optional back, title, actions; extra content (search, tabs, profile) below. */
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
            Modifier.fillMaxWidth().height(Dimens.header)
                .padding(start = if (onBack != null) 4.dp else Dimens.screen, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) IconButton(onClick = onBack) { Icon(backIcon, contentDescription = "Back") }
            Text(
                title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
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
            .padding(top = Dimens.section, bottom = Dimens.gapS),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (action != null) {
            Text(
                action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onAction)
                    .padding(horizontal = Dimens.gapS, vertical = 4.dp),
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
    Column(modifier.width(width).clip(RoundedCornerShape(Dimens.coverRadius)).clickable(onClick = onClick)) {
        Box {
            Cover(cover, Modifier.fillMaxWidth().aspectRatio(0.7f))
            overlay()
        }
        Text(
            title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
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

/** Round picture, or the first letter on grey. */
@Composable
fun Avatar(name: String, url: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            Cover(url, Modifier.fillMaxSize(), CircleShape)
        } else {
            Text(
                name.take(1).uppercase(), color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.42f).sp,
            )
        }
    }
}

/** Avatar, name and one grey line; under the header on You and a friend's page. */
@Composable
fun ProfileBlock(name: String, picture: String?, line: String?) {
    Row(
        Modifier.fillMaxWidth().padding(start = Dimens.screen, end = Dimens.screen, bottom = Dimens.gapL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(name, picture, Dimens.avatarL)
        Column(Modifier.weight(1f).padding(start = Dimens.gapM)) {
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (line != null) {
                Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The one search field: grey pill under a header. */
@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().padding(start = Dimens.screen, end = Dimens.screen, bottom = Dimens.gapM),
        singleLine = true,
        shape = RoundedCornerShape(50),
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) { Icon(Icons.Filled.Close, contentDescription = "Clear") }
            }
        },
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

/** The one button: white pill (filled) or outlined pill. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(50)
    val c = MaterialTheme.colorScheme
    val bg = when {
        !filled -> Color.Transparent
        enabled -> c.onSurface
        else -> c.surfaceVariant
    }
    val fg = when {
        !enabled -> c.outline
        filled -> c.surface
        else -> c.onSurface
    }
    Row(
        modifier.heightIn(min = Dimens.button).clip(shape).background(bg)
            .then(if (filled) Modifier else Modifier.border(1.dp, c.outline, shape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Dimens.gapL),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Dimens.gapS))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
    }
}

/** Grey rounded card background. */
@Composable
fun Modifier.card(): Modifier =
    clip(RoundedCornerShape(Dimens.cardRadius)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
