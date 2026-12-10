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

private data class TopLevel(val route: String, val label: String, val icon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.LIBRARY, "Library", Icons.AutoMirrored.Filled.List),
    TopLevel(Routes.FRIENDS, "Friends", Icons.Filled.People),
    TopLevel(Routes.SEARCH, "Discover", Icons.Filled.Explore),
    TopLevel(Routes.YOU, "You", Icons.Filled.AccountCircle),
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
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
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

    Column(Modifier.fillMaxSize()) {
        SharedTransitionLayout(Modifier.weight(1f)) {
            CompositionLocalProvider(LocalSharedScope provides this) {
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
            enter = slideInVertically(Motion.spec()) { it } + fadeIn(Motion.spec()),
            exit = slideOutVertically(Motion.spec()) { it } + fadeOut(Motion.spec(Motion.EXIT)),
        ) {
            // Slim custom bar: hairline on top, icon + small label, no pill.
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)) {
                androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().height(56.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    topLevel.forEach { item ->
                        val selected = route == item.route
                        val tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clickable { openTab(item.route) },
                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                        ) {
                            Icon(item.icon, contentDescription = item.label, tint = tint, modifier = Modifier.size(22.dp))
                            Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint)
                        }
                    }
                }
            }
        }
    }
}
