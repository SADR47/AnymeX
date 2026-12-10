package com.anymex.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.outlined.AccountCircle as AccountCircleOutlined
import androidx.compose.material.icons.outlined.Explore as ExploreOutlined
import androidx.compose.material.icons.outlined.People as PeopleOutlined
import androidx.compose.material.icons.outlined.VideoLibrary as VideoLibraryOutlined
import androidx.compose.material.icons.filled.VideoLibrary
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.abs
import com.anymex.app.AnymeXApp
import com.anymex.app.data.MediaType
import com.anymex.app.ui.screens.DetailsScreen
import com.anymex.app.ui.screens.EditorScreen
import com.anymex.app.ui.screens.FriendScreen
import com.anymex.app.ui.screens.FriendsScreen
import com.anymex.app.ui.screens.YouScreen
import com.anymex.app.ui.screens.LibraryScreen
import com.anymex.app.ui.screens.LoginScreen
import com.anymex.app.ui.screens.SearchScreen
import com.anymex.app.ui.screens.SettingsScreen

object Routes {
    const val FRIENDS = "friends"
    const val YOU = "you"
    const val FRIEND = "friend/{id}"
    fun friend(id: String) = "friend/${android.net.Uri.encode(id)}"
    const val LIBRARY = "library"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val DETAILS = "details/{type}/{id}"
    const val EDIT = "edit/{type}/{id}"
    fun details(type: MediaType, id: Long) = "details/${type.name}/$id"
    fun edit(type: MediaType, id: Long) = "edit/${type.name}/$id"
}

private data class TopLevel(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.LIBRARY, "Library", Icons.Outlined.VideoLibraryOutlined, Icons.Filled.VideoLibrary),
    TopLevel(Routes.FRIENDS, "Friends", Icons.Outlined.PeopleOutlined, Icons.Filled.People),
    TopLevel(Routes.SEARCH, "Discover", Icons.Outlined.ExploreOutlined, Icons.Filled.Explore),
    TopLevel(Routes.YOU, "You", Icons.Outlined.AccountCircleOutlined, Icons.Filled.AccountCircle),
)

@Composable
fun AnymeXRoot(app: AnymeXApp) {
    val loggedIn by app.authStore.loggedIn.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(loggedIn) { if (loggedIn == true) app.library.sync() }
    when (loggedIn) {
        null -> Box(Modifier.fillMaxSize())
        false -> LoginScreen(app.auth)
        true -> AnymeXNavHost(app)
    }
}

@Composable
private fun AnimatedVisibilityScope.Scoped(content: @Composable () -> Unit) {
    // Every page is opaque, so a sliding page fully covers the one under it.
    CompositionLocalProvider(LocalNavScope provides this) {
        Box(Modifier.fillMaxSize().appBackground()) { content() }
    }
}

private val slide = tween<IntOffset>(300, easing = Motion.easing)
private val tabRoutes = setOf(Routes.LIBRARY, Routes.FRIENDS, Routes.SEARCH, Routes.YOU)
private fun bothTabs(a: String?, b: String?) = a in tabRoutes && b in tabRoutes

private val typeArgs = listOf(
    navArgument("type") { type = NavType.StringType },
    navArgument("id") { type = NavType.LongType },
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AnymeXNavHost(app: AnymeXApp, nav: NavHostController = rememberNavController()) {
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = route == null || topLevel.any { it.route == route }

    fun openTab(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    val haze = remember { HazeState() }
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barPad = if (showBar) navInset + 100.dp else 0.dp

    Box(Modifier.fillMaxSize()) {
        // Screens are the blur source; the floating glass tab bar frosts whatever scrolls under it.
        SharedTransitionLayout(Modifier.fillMaxSize().hazeSource(haze)) {
            CompositionLocalProvider(LocalSharedScope provides this, LocalBarPadding provides barPad) {
                NavHost(
                    navController = nav,
                    startDestination = Routes.LIBRARY,
                    // Tabs switch instantly. Pages slide in from the right over the old one (no fades, no black flash).
                    enterTransition = {
                        if (bothTabs(initialState.destination.route, targetState.destination.route)) EnterTransition.None
                        else slideInHorizontally(slide) { it }
                    },
                    exitTransition = {
                        val to = targetState.destination.route
                        when {
                            bothTabs(initialState.destination.route, to) -> ExitTransition.None
                            to == Routes.EDIT -> ExitTransition.KeepUntilTransitionsFinished
                            else -> slideOutHorizontally(slide) { -it / 4 }
                        }
                    },
                    popEnterTransition = {
                        val from = initialState.destination.route
                        when {
                            bothTabs(from, targetState.destination.route) -> EnterTransition.None
                            from == Routes.EDIT -> EnterTransition.None
                            else -> slideInHorizontally(slide) { -it / 4 }
                        }
                    },
                    popExitTransition = {
                        if (bothTabs(initialState.destination.route, targetState.destination.route)) ExitTransition.None
                        else slideOutHorizontally(slide) { it }
                    },
                ) {
                    composable(Routes.FRIENDS) {
                        Scoped {
                            FriendsScreen(
                                app,
                                onOpen = { t, id -> nav.navigate(Routes.details(t, id)) },
                                onFriend = { nav.navigate(Routes.friend(it)) },
                            )
                        }
                    }
                    composable(Routes.FRIEND, arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                        val id = e.arguments?.getString("id").orEmpty()
                        Scoped {
                            FriendScreen(
                                app, id,
                                onBack = { nav.popBackStack() },
                                onOpen = { t, mid -> nav.navigate(Routes.details(t, mid)) },
                            )
                        }
                    }
                    composable(Routes.YOU) {
                        Scoped {
                            YouScreen(
                                app,
                                onOpen = { t, id -> nav.navigate(Routes.details(t, id)) },
                                onSettings = { nav.navigate(Routes.SETTINGS) },
                            )
                        }
                    }
                    composable(Routes.LIBRARY) {
                        Scoped {
                            LibraryScreen(
                                app,
                                onOpen = { t, id -> nav.navigate(Routes.details(t, id)) },
                                onEdit = { t, id -> nav.navigate(Routes.edit(t, id)) },
                                onSearch = { openTab(Routes.SEARCH) },
                            )
                        }
                    }
                    composable(Routes.SEARCH) {
                        Scoped { SearchScreen(app, onOpen = { t, id -> nav.navigate(Routes.details(t, id)) }) }
                    }
                    composable(Routes.SETTINGS) { Scoped { SettingsScreen(app, onBack = { nav.popBackStack() }) } }
                    composable(Routes.DETAILS, arguments = typeArgs) { e ->
                        val type = MediaType.valueOf(e.arguments?.getString("type") ?: MediaType.Anime.name)
                        val id = e.arguments?.getLong("id") ?: 0L
                        Scoped {
                            DetailsScreen(
                                app, type, id,
                                onBack = { nav.popBackStack() },
                                onEdit = { nav.navigate(Routes.edit(type, id)) },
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
        AnimatedVisibility(
            visible = showBar,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(Motion.soft()) { it } + fadeIn(Motion.spec()),
            exit = slideOutVertically(Motion.spec(Motion.EXIT)) { it } + fadeOut(Motion.spec(Motion.EXIT)),
        ) {
            CompositionLocalProvider(LocalHaze provides haze) {
                GlassTabBar(route) { openTab(it) }
            }
        }
    }
}

/** Floating glass tab bar; a liquid pill slides (and stretches a little) to the chosen tab. */
@Composable
private fun GlassTabBar(route: String?, onOpen: (String) -> Unit) {
    val selected = topLevel.indexOfFirst { it.route == route }.coerceAtLeast(0)
    val pos by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.68f, stiffness = 380f), label = "pill")
    val c = MaterialTheme.colorScheme
    BoxWithConstraints(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp)
            .height(68.dp).glass(RoundedCornerShape(34.dp), blur = true).padding(6.dp),
    ) {
        val w = maxWidth / topLevel.size
        val stretch = 1f + abs(pos - selected).coerceAtMost(1f) * 0.35f
        Box(
            Modifier.offset(x = w * pos).width(w).fillMaxHeight()
                .graphicsLayer { scaleX = stretch; scaleY = 1f / (1f + (stretch - 1f) * 0.5f) }
                .clip(RoundedCornerShape(28.dp)).background(c.primary.copy(alpha = 0.18f)),
        )
        Row(Modifier.fillMaxSize()) {
            topLevel.forEachIndexed { i, item ->
                val on = i == selected
                val bounce = remember { Animatable(1f) }
                LaunchedEffect(on) {
                    if (on) {
                        bounce.snapTo(0.75f)
                        bounce.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
                    }
                }
                val tint by animateColorAsState(if (on) c.primary else c.onSurfaceVariant, Motion.spec(), label = "tint")
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(28.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpen(item.route) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        if (on) item.selectedIcon else item.icon, contentDescription = item.label, tint = tint,
                        modifier = Modifier.size(24.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value },
                    )
                    Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint)
                }
            }
        }
    }
}
