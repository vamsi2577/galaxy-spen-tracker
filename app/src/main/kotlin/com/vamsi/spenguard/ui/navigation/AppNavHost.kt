package com.vamsi.spenguard.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vamsi.spenguard.ui.history.HistoryScreen
import com.vamsi.spenguard.ui.home.HomeScreen
import com.vamsi.spenguard.ui.map.MapDetailScreen
import com.vamsi.spenguard.ui.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val MAP_DETAIL = "map/{eventId}"
    const val SETTINGS = "settings"

    fun mapDetail(eventId: Long) = "map/$eventId"
}

@Composable
fun AppNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onNavigateToHistory = { navController.navigate(Routes.HISTORY) },
                onNavigateToMap = { eventId -> navController.navigate(Routes.mapDetail(eventId)) },
                onNavigateToSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.HISTORY) {
            HistoryScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToMap = { eventId -> navController.navigate(Routes.mapDetail(eventId)) }
            )
        }

        composable(
            route = Routes.MAP_DETAIL,
            arguments = listOf(navArgument("eventId") { type = NavType.LongType })
        ) { backStackEntry ->
            val eventId = backStackEntry.arguments!!.getLong("eventId")
            MapDetailScreen(
                eventId = eventId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(onNavigateBack = { navController.popBackStack() })
        }
    }
}
