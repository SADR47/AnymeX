package com.anymex.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.anymex.app.data.MediaType
import com.anymex.app.data.SettingsRepository
import com.anymex.app.ui.screens.DetailsScreen
import com.anymex.app.ui.screens.LibraryScreen
import com.anymex.app.ui.screens.SearchScreen
import com.anymex.app.ui.screens.SettingsScreen

object Routes {
    const val LIBRARY = "library"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val DETAILS = "details/{type}/{id}"
    fun details(type: MediaType, id: Long) = "details/${type.name}/$id"
}

private data class TopLevel(val route: String, val label: String, val icon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.LIBRARY, "Library", Icons.AutoMirrored.Filled.List),
    TopLevel(Routes.SEARCH, "Search", Icons.Filled.Search),
    TopLevel(Routes.SETTINGS, "Settings", Icons.Filled.Settings),
)

@Composable
fun AnymeXNavHost(settings: SettingsRepository, nav: NavHostController = rememberNavController()) {
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = topLevel.any { it.route == route }

    Scaffold(
        bottomBar = {
            if (showBar) NavigationBar {
                topLevel.forEach { item ->
                    NavigationBarItem(
                        selected = route == item.route,
                        onClick = {
                            nav.navigate(item.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.LIBRARY,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(Routes.LIBRARY) {
                LibraryScreen(settings, onOpen = { t, id -> nav.navigate(Routes.details(t, id)) })
            }
            composable(Routes.SEARCH) {
                SearchScreen(onOpen = { t, id -> nav.navigate(Routes.details(t, id)) })
            }
            composable(Routes.SETTINGS) { SettingsScreen(settings) }
            composable(
                Routes.DETAILS,
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType },
                    navArgument("id") { type = NavType.LongType },
                ),
            ) { e ->
                val type = MediaType.valueOf(e.arguments?.getString("type") ?: MediaType.Anime.name)
                val id = e.arguments?.getLong("id") ?: 0L
                DetailsScreen(type, id, onBack = { nav.popBackStack() })
            }
        }
    }
}
