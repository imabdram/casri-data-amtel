package com.amtel.autorecharge.presentation.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.amtel.autorecharge.presentation.automation.AutomationScreen
import com.amtel.autorecharge.presentation.customers.CustomersScreen
import com.amtel.autorecharge.presentation.dashboard.DashboardScreen
import com.amtel.autorecharge.presentation.settings.SettingsScreen
import com.amtel.autorecharge.presentation.transactions.TransactionsScreen
import com.amtel.autorecharge.presentation.unknown.UnknownPaymentsScreen
import com.amtel.autorecharge.presentation.account.AccountScreen

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    Scaffold(
        bottomBar = { BottomNavBar(navController) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            modifier = modifier.padding(innerPadding)
        ) {
            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    viewModel = hiltViewModel(),
                    onOpenUnknownPayments = { navController.navigate(Screen.UnknownPayments.route) },
                    onOpenCustomers = { navController.navigate(Screen.Customers.route) },
                    onOpenTransactions = { navController.navigate(Screen.Transactions.route) },
                    onOpenSettings = { navController.navigate(Screen.Settings.route) },
                    onOpenAccount = { navController.navigate(Screen.Account.route) }
                )
            }
            composable(Screen.Transactions.route) {
                TransactionsScreen(viewModel = hiltViewModel())
            }
            composable(Screen.Automation.route) {
                AutomationScreen(viewModel = hiltViewModel())
            }
            composable(Screen.Settings.route) {
                SettingsScreen(viewModel = hiltViewModel(), onOpenAccount = { navController.navigate(Screen.Account.route) })
            }
            composable(Screen.Customers.route) {
                CustomersScreen(viewModel = hiltViewModel())
            }
            composable(Screen.UnknownPayments.route) {
                UnknownPaymentsScreen(viewModel = hiltViewModel())
            }
            composable(Screen.Account.route) {
                AccountScreen(viewModel = hiltViewModel(), onBack = { navController.popBackStack() })
            }
        }
    }
}
