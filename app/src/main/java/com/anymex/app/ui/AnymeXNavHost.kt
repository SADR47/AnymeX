package com.anymex.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.outlined.CollectionsBookmark as CollectionsBookmarkOutlined
import androidx.compose.material.icons.rounded.CollectionsBookmark

import com.anymex.app.UndoEvent
import com.anymex.app.ui.screens.ProfileScreen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.delay

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.key
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.outlined.AccountCircle as AccountCircleOutlined
import androidx.compose.material.icons.outlined.Explore as ExploreOutlined
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.anymex.app.AnymeXApp
import com.anymex.app.data.MediaType
import com.anymex.app.ui.screens.DetailsScreen
import com.anymex.app.ui.screens.EditorScreen
import com.anymex.app.ui.screens.FriendScreen
import com.anymex.app.ui.screens.FriendsScreen
import com.anymex.app.ui.screens.LibraryScreen
import com.anymex.app.ui.screens.LoginScreen
import com.anymex.app.ui.screens.SearchScreen
import com.anymex.app.ui.screens.SettingsScreen
import com.anymex.app.ui.screens.YouScreen
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.abs
import kotlin.math.floor
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val FRIENDS = "friends"
    const val FRIEND = "friend/{id}"
    fun friend(id: String) = "friend/${android.net.Uri.encode(id)}"
    const val SETTINGS = "settings"
    const val PROFILE = "profile"
    const val DETAILS = "details/{type}/{id}"
    const val EDIT = "edit/{type}/{id}"
    fun details(type: MediaType, id: Long) = "details/${type.name}/$id"
    fun edit(type: MediaType, id: Long) = "edit/${type.name}/$id"
}

private data class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val tabs = listOf(
    Tab("My list", Icons.Outlined.CollectionsBookmarkOutlined, Icons.Rounded.CollectionsBookmark),
    Tab("Discover", Icons.Outlined.ExploreOutlined, Icons.Rounded.Explore),
    Tab("You", Icons.Outlined.AccountCircleOutlined, Icons.Rounded.AccountCircle),
)

@Composable
fun AnymeXRoot(app: AnymeXApp) {
    val loggedIn by app.authStore.loggedIn.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(loggedIn) { if (loggedIn == true) app.library.sync() }
    when (loggedIn) {
        null -> Box(Modifier.fillMaxSize())
        false -> LoginScreen(app)
        true -> AnymeXNavHost(app)
    }
}

@Composable
private fun AnimatedVisibilityScope.Scoped(content: @Composable () -> Unit) {
    // Every page is opaque, so a page coming in fully covers the one under it.
    CompositionLocalProvider(LocalNavScope provides this) {
        Box(Modifier.fillMaxSize().appBackground()) { content()
            TopFade()
        }
    }
}

private val slide = tween<IntOffset>(300, easing = Motion.easing)

private val typeArgs = listOf(
    navArgument("type") { type = NavType.StringType },
    navArgument("id") { type = NavType.LongType },
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AnymeXNavHost(app: AnymeXApp, nav: NavHostController = rememberNavController()) {
    val open: (MediaType, Long) -> Unit = { t, id ->
        app.library.prefetch(t, id)
        nav.navigate(Routes.details(t, id))
    }
    Box(Modifier.fillMaxSize()) {
    SharedTransitionLayout(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSharedScope provides this) {
            NavHost(
                navController = nav,
                startDestination = Routes.HOME,
                // Inner pages slide in from the right; the back gesture slides them out.
                enterTransition = { slideInHorizontally(slide) { it } },
                exitTransition = { slideOutHorizontally(slide) { -it / 4 } },
                popEnterTransition = { slideInHorizontally(slide) { -it / 4 } },
                popExitTransition = { slideOutHorizontally(slide) { it } },
            ) {
                composable(
                    Routes.HOME,
                    // Opening a title: home stays put underneath while the card grows into the page.
                    exitTransition = {
                        if (targetState.destination.route.orEmpty() in grows) ExitTransition.KeepUntilTransitionsFinished
                        else slideOutHorizontally(slide) { -it / 4 }
                    },
                    popEnterTransition = {
                        if (initialState.destination.route.orEmpty() in grows) EnterTransition.None
                        else slideInHorizontally(slide) { -it / 4 }
                    },
                ) {
                    Scoped {
                        Home(
                            app,
                            onOpen = open,
                            onEdit = { t, id -> nav.navigate(Routes.edit(t, id)) },
                            onSettings = { nav.navigate(Routes.SETTINGS) },
                            onFriends = { nav.navigate(Routes.FRIENDS) },
                            onFriend = { nav.navigate(Routes.friend(it)) },
                            onProfile = { nav.navigate(Routes.PROFILE) },
                        )
                    }
                }
                composable(
                    Routes.PROFILE,
                    enterTransition = { fadeIn(tween(220)) + scaleIn(tween(320, easing = Motion.easing), initialScale = 0.92f) },
                    popExitTransition = { fadeOut(tween(200)) + scaleOut(tween(300, easing = Motion.easing), targetScale = 0.92f) },
                ) {
                    Scoped {
                        ProfileScreen(
                            app, onBack = { nav.popBackStack() }, onOpen = open,
                            onFriends = { nav.navigate(Routes.FRIENDS) }, onFriend = { nav.navigate(Routes.friend(it)) },
                        )
                    }
                }
                composable(Routes.FRIENDS) {
                    Scoped {
                        FriendsScreen(
                            app,
                            onBack = { nav.popBackStack() },
                            onOpen = open,
                            onFriend = { nav.navigate(Routes.friend(it)) },
                        )
                    }
                }
                composable(Routes.FRIEND, arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                    val id = e.arguments?.getString("id").orEmpty()
                    Scoped { FriendScreen(app, id, onBack = { nav.popBackStack() }, onOpen = open) }
                }
                composable(Routes.SETTINGS) { Scoped { SettingsScreen(app, onBack = { nav.popBackStack() }) } }
                composable(
                    Routes.DETAILS,
                    arguments = typeArgs,
                    // Like opening an app: the page grows out of the card you tapped, and shrinks back into it.
                    enterTransition = {
                        val a = targetState.arguments
                        if (TapOrigin.grewFromCard(targetState.id, a?.getString("type"), a?.getLong("id"))) fadeIn(tween(240))
                        else fadeIn(tween(180)) + scaleIn(tween(380, easing = Motion.easing), initialScale = 0.35f, transformOrigin = TapOrigin.open(targetState.id))
                    },
                    exitTransition = {
                        if (targetState.destination.route == Routes.EDIT) ExitTransition.KeepUntilTransitionsFinished
                        else slideOutHorizontally(slide) { -it / 4 }
                    },
                    popEnterTransition = {
                        if (initialState.destination.route == Routes.EDIT) EnterTransition.None
                        else slideInHorizontally(slide) { -it / 4 }
                    },
                    popExitTransition = {
                        val a = initialState.arguments
                        if (TapOrigin.grewFromCard(initialState.id, a?.getString("type"), a?.getLong("id"))) fadeOut(tween(300))
                        else fadeOut(tween(260, delayMillis = 60)) + scaleOut(tween(340, easing = Motion.easing), targetScale = 0.35f, transformOrigin = TapOrigin.close(initialState.id))
                    },
                ) { e ->
                    val type = MediaType.valueOf(e.arguments?.getString("type") ?: MediaType.Anime.name)
                    val id = e.arguments?.getLong("id") ?: 0L
                    Scoped {
                        DetailsScreen(
                            app, type, id,
                            onBack = { nav.popBackStack() },
                            onEdit = { nav.navigate(Routes.edit(type, id)) },
                            onOpen = open,
                        )
                    }
                }
                composable(
                    Routes.EDIT,
                    arguments = typeArgs,
                    // The editor slides up as a full page and slides back down.
                    enterTransition = { slideInVertically(slide) { it } },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { slideOutVertically(slide) { it } },
                ) { e ->
                    val type = MediaType.valueOf(e.arguments?.getString("type") ?: MediaType.Anime.name)
                    val id = e.arguments?.getLong("id") ?: 0L
                    Scoped { EditorScreen(app, type, id, onClose = { nav.popBackStack() }) }
                }
            }
        }
    }
    UndoBar(app, Modifier.align(Alignment.BottomCenter))
    }
}

private val grows = setOf(Routes.DETAILS, Routes.PROFILE)

/** Glass "Moved to Completed · Undo" bar; floats above the tab bar for a few seconds. */
@Composable
private fun UndoBar(app: AnymeXApp, modifier: Modifier = Modifier) {
    var current by remember { mutableStateOf<UndoEvent?>(null) }
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) {
        app.undo.collectLatest { e ->
            current = e
            delay(4000)
            current = null
        }
    }
    AnimatedVisibility(
        current != null,
        enter = slideInVertically(Motion.bouncy()) { it } + fadeIn(),
        exit = slideOutVertically(Motion.spec(Motion.EXIT)) { it } + fadeOut(),
        modifier = modifier.navigationBarsPadding().padding(bottom = 96.dp, start = 20.dp, end = 20.dp).contentWidth(480.dp),
    ) {
        val e = current
        Row(
            Modifier.fillMaxWidth().height(52.dp).glass(RoundedCornerShape(26.dp), blur = true).padding(start = 20.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(e?.message.orEmpty(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
            Text(
                "Undo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable {
                    haptics.confirm()
                    e?.undo?.invoke()
                    current = null
                }.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

/** The three tabs side by side. They change only from the tab bar (tap, or hold and slide): no swiping. */
@Composable
private fun Home(
    app: AnymeXApp,
    onOpen: (MediaType, Long) -> Unit,
    onEdit: (MediaType, Long) -> Unit,
    onSettings: () -> Unit,
    onFriends: () -> Unit,
    onFriend: (String) -> Unit,
    onProfile: () -> Unit,
) {
    // [page] is the tab you're on; [pos] is where the pages are drawn (it follows a finger sliding on the tab bar).
    var page by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    val pos = remember { Animatable(page.toFloat()) }
    val haptics = rememberHaptics()
    // Changing tab: a light tick, and the status bar comes back.
    LaunchedEffect(Unit) {
        snapshotFlow { page }.drop(1).collect {
            haptics.tick()
            StatusBar.show()
        }
    }
    val scope = rememberCoroutineScope()
    val haze = remember { HazeState() }
    val autoHide = rememberAutoHideStatusBar()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    fun go(i: Int) {
        page = i
        scope.launch { pos.animateTo(i.toFloat(), spring(dampingRatio = 0.85f, stiffness = 400f)) }
    }
    // A status tapped on You opens Library on that status.
    LaunchedEffect(Unit) { app.libraryFilter.collect { if (it != null) go(0) } }
    // Back from another tab goes to My list; only back from My list leaves the app.
    BackHandler(enabled = page != 0) { go(0) }

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalBarPadding provides navInset + 92.dp) {
            Box(Modifier.fillMaxSize().hazeSource(haze).nestedScroll(autoHide).clipToBounds()) {
                for (p in tabs.indices) {
                    key(p) {
                        Box(
                            Modifier.fillMaxSize()
                                .graphicsLayer {
                                    val off = p - pos.value
                                    translationX = off * size.width
                                    // Pages that are fully off screen aren't drawn.
                                    alpha = if (kotlin.math.abs(off) >= 1f) 0f else 1f
                                }
                                .appBackground(),
                        ) {
                            when (p) {
                        0 -> LibraryScreen(app, onOpen = onOpen, onEdit = onEdit, onSearch = { go(1) })
                        1 -> SearchScreen(app, onOpen = onOpen)
                        else -> YouScreen(app, onOpen = onOpen, onSettings = onSettings, onProfile = onProfile)
                            }
                        }
                    }
                }
            }
        }
        // The strip behind and under the tab bar blurs what scrolls beneath it, fading in from above.
        val bg = MaterialTheme.colorScheme.background
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(navInset + 92.dp)
                .hazeEffect(haze) {
                    blurRadius = 20.dp
                    backgroundColor = bg
                    tints = listOf(dev.chrisbanes.haze.HazeTint(bg.copy(alpha = 0.55f)))
                    noiseFactor = 0f
                    progressive = dev.chrisbanes.haze.HazeProgressive.verticalGradient(startIntensity = 0f, endIntensity = 1f)
                },
        )
        CompositionLocalProvider(LocalHaze provides haze) {
            GlassTabBar(
                position = pos.value,
                selected = page,
                onOpen = { go(it) },
                onDrag = { p -> scope.launch { pos.snapTo(p) } },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/**
 * Floating glass tab bar. The liquid pill follows your finger while swiping between tabs; when it moves,
 * the leading edge runs ahead and the trailing edge catches up, so it stretches a little.
 */
@Composable
private fun GlassTabBar(
    position: Float,
    selected: Int,
    onOpen: (Int) -> Unit,
    onDrag: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val drag by androidx.compose.runtime.rememberUpdatedState(onDrag)
    // Hold and slide: while a finger drags along the bar, the pill follows it (in tab units); letting go opens that tab.
    var dragPos by remember { mutableStateOf<Float?>(null) }
    val open by androidx.compose.runtime.rememberUpdatedState(onOpen)
    val haptics = rememberHaptics()
    BoxWithConstraints(
        modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp).contentWidth(440.dp)
            .height(60.dp).glass(RoundedCornerShape(30.dp), blur = true)
            // Press and hold, then slide along the bar, to pick a tab.
            .pointerInput(Unit) {
                val inset = 6.dp.toPx()
                fun at(x: Float): Float {
                    val unit = (size.width - inset * 2) / tabs.size
                    return ((x - inset) / unit - 0.5f).coerceIn(0f, (tabs.size - 1).toFloat())
                }
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragPos = at(it.x).also(drag) },
                    onDragEnd = {
                        dragPos?.let { open(kotlin.math.round(it).toInt()) }
                        dragPos = null
                    },
                    onDragCancel = { dragPos = null },
                ) { change, _ -> dragPos = at(change.position.x).also(drag) }
            }
            .padding(6.dp),
    ) {
        val w = maxWidth / tabs.size
        val dragging = dragPos
        val shown = dragging ?: position
        val pick = dragging?.let { kotlin.math.round(it).toInt() } ?: selected
        LaunchedEffect(pick) { if (dragging != null) haptics.tick() }
        val frac = shown - floor(shown)
        val stretch = 1f + (if (frac < 0.5f) frac else 1f - frac) * 0.5f
        Box(
            Modifier.offset(x = w * shown).width(w).fillMaxHeight()
                .graphicsLayer { scaleX = stretch; scaleY = 1f / (1f + (stretch - 1f) * 0.6f) }
                .pill(selected = true, shape = RoundedCornerShape(24.dp)),
        )
        Row(Modifier.fillMaxSize()) {
            tabs.forEachIndexed { i, item ->
                val on = i == pick
                val bounce = remember { Animatable(1f) }
                LaunchedEffect(on) {
                    if (on) {
                        bounce.snapTo(0.75f)
                        bounce.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
                    }
                }
                val near = 1f - abs(shown - i).coerceAtMost(1f)
                val tint by animateColorAsState(if (on) c.onPrimary else c.onSurfaceVariant, Motion.spec(), label = "tint")
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(24.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpen(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        if (on) item.selectedIcon else item.icon, contentDescription = item.label, tint = tint,
                        modifier = Modifier.size(Dimens.glyphL).graphicsLayer {
                            val s = bounce.value * (1f + near * 0.06f)
                            scaleX = s; scaleY = s
                        },
                    )
                    Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint)
                }
            }
        }
    }
}
