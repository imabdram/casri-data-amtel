package com.amtel.autorecharge.presentation.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination

/** Saved-state key a screen can observe to react when its tab is tapped again. */
const val TAB_RESELECT_KEY = "tab_reselect"

/**
 * The user tapped the tab they are already on. Keep the destination and its state, but bump a
 * signal the screen can act on, such as scrolling its list back to the top.
 */
fun NavController.signalTabReselect() {
    val entry = currentBackStackEntry ?: return
    val next = (entry.savedStateHandle.get<Long>(TAB_RESELECT_KEY) ?: 0L) + 1L
    entry.savedStateHandle[TAB_RESELECT_KEY] = next
}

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
