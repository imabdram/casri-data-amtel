package com.amtel.autorecharge.presentation.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination

/**
 * Navigates to a top-level destination using the same state-preserving pattern as the bottom bar:
 * single instance, saved/restored tab state, and the start destination kept on the back stack.
 */
fun NavController.navigateToTopLevel(route: String) {
    if (currentDestination?.route == route) return
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
