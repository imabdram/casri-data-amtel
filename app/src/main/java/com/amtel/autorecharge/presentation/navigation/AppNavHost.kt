package com.amtel.autorecharge.presentation.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.amtel.autorecharge.presentation.account.AccountScreen
import com.amtel.autorecharge.presentation.customers.CustomersScreen
import com.amtel.autorecharge.presentation.dashboard.DashboardScreen
import com.amtel.autorecharge.presentation.debt.DebtOverviewScreen
import com.amtel.autorecharge.presentation.settings.SettingsScreen
import com.amtel.autorecharge.presentation.theme.CasriMotion
import com.amtel.autorecharge.presentation.transactions.TransactionsScreen
import com.amtel.autorecharge.presentation.unknown.UnknownPaymentsScreen

/** Routes that are pushed on top of a tab and own the whole window. */
private val detailRoutes = setOf(Screen.Account.route, Screen.Debt.route)

/** Routes the bottom bar can select, also the only ones worth remembering. */
private val topLevelRoutes = bottomNavItems.map { it.first.route }.toSet()

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    // Reopen on the tab the operator last used, but only if it is still a top-level tab.
    val startDestination = remember(context) {
        LastTabStore.read(context)?.takeIf { it in topLevelRoutes }
            ?: Screen.Dashboard.route
    }
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    LaunchedEffect(currentRoute) {
        if (currentRoute != null && currentRoute in topLevelRoutes) {
            LastTabStore.write(context, currentRoute)
        }
    }

    Scaffold(
        bottomBar = {
            // Detail screens provide their own back action, so the tab bar would sit there
            // with nothing selected. Top-level screens keep it.
            if (currentRoute !in detailRoutes) {
                BottomNavBar(navController)
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = modifier
                .padding(innerPadding)
                // The bottom bar already covers the navigation-bar inset; screens must not add it again.
                .consumeWindowInsets(innerPadding),
            // Peer tabs crossfade quickly; they do not slide, because neither is "deeper".
            enterTransition = { fadeIn(tween(CasriMotion.FastMs, easing = CasriMotion.Curve)) },
            exitTransition = { fadeOut(tween(CasriMotion.FastMs, easing = CasriMotion.Curve)) },
            popEnterTransition = { fadeIn(tween(CasriMotion.FastMs, easing = CasriMotion.Curve)) },
            popExitTransition = { fadeOut(tween(CasriMotion.FastMs, easing = CasriMotion.Curve)) }
        ) {
            composable(Screen.Dashboard.route) { entry ->
                val reselectSignal by entry.savedStateHandle
                    .getStateFlow(TAB_RESELECT_KEY, 0L)
                    .collectAsStateWithLifecycle()
                DashboardScreen(
                    viewModel = hiltViewModel(),
                    onOpenCustomers = { navController.navigateToTopLevel(Screen.Customers.route) },
                    onOpenTransactions = { navController.navigateToTopLevel(Screen.Transactions.route) },
                    onOpenSettings = { navController.navigateToTopLevel(Screen.Settings.route) },
                    onOpenAccount = { navController.navigate(Screen.Account.route) },
                    reselectSignal = reselectSignal
                )
            }
            composable(Screen.Transactions.route) { entry ->
                val reselectSignal by entry.savedStateHandle
                    .getStateFlow(TAB_RESELECT_KEY, 0L)
                    .collectAsStateWithLifecycle()
                TransactionsScreen(
                    viewModel = hiltViewModel(),
                    reselectSignal = reselectSignal
                )
            }
            composable(Screen.Settings.route) { entry ->
                val reselectSignal by entry.savedStateHandle
                    .getStateFlow(TAB_RESELECT_KEY, 0L)
                    .collectAsStateWithLifecycle()
                SettingsScreen(
                    viewModel = hiltViewModel(),
                    onOpenAccount = { navController.navigate(Screen.Account.route) },
                    onOpenDebt = { navController.navigate(Screen.Debt.route) },
                    reselectSignal = reselectSignal
                )
            }
            composable(Screen.Debt.route) {
                DebtOverviewScreen(
                    viewModel = hiltViewModel(),
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Customers.route) { entry ->
                val reselectSignal by entry.savedStateHandle
                    .getStateFlow(TAB_RESELECT_KEY, 0L)
                    .collectAsStateWithLifecycle()
                CustomersScreen(
                    viewModel = hiltViewModel(),
                    reselectSignal = reselectSignal
                )
            }
            composable(Screen.UnknownPayments.route) { entry ->
                val reselectSignal by entry.savedStateHandle
                    .getStateFlow(TAB_RESELECT_KEY, 0L)
                    .collectAsStateWithLifecycle()
                UnknownPaymentsScreen(
                    viewModel = hiltViewModel(),
                    reselectSignal = reselectSignal
                )
            }
            composable(
                route = Screen.Account.route,
                // A detail screen enters like a receipt pulled from a drawer: a short
                // quarter-width slide with a fade, and leaves the same way.
                enterTransition = {
                    fadeIn(tween(CasriMotion.StandardMs, easing = CasriMotion.Curve)) +
                        slideInHorizontally(
                            animationSpec = tween(CasriMotion.StandardMs, easing = CasriMotion.Curve),
                            initialOffsetX = { it / 4 }
                        )
                },
                exitTransition = {
                    fadeOut(tween(CasriMotion.FastMs, easing = CasriMotion.Curve))
                },
                popEnterTransition = {
                    fadeIn(tween(CasriMotion.FastMs, easing = CasriMotion.Curve))
                },
                popExitTransition = {
                    fadeOut(tween(CasriMotion.FastMs, easing = CasriMotion.Curve)) +
                        slideOutHorizontally(
                            animationSpec = tween(CasriMotion.FastMs, easing = CasriMotion.Curve),
                            targetOffsetX = { it / 4 }
                        )
                }
            ) {
                AccountScreen(viewModel = hiltViewModel(), onBack = { navController.popBackStack() })
            }
        }
    }
}
