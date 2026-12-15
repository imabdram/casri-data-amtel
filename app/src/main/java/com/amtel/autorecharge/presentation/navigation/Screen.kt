package com.amtel.autorecharge.presentation.navigation

sealed class Screen(val route: String, val label: String, val icon: String) {
    data object Dashboard : Screen("dashboard", "Dashboard", "Dashboard")
    data object Transactions : Screen("transactions", "Transactions", "Transactions")
    data object Automation : Screen("automation", "Automation", "Automation")
    data object Settings : Screen("settings", "Settings", "Settings")
    data object Customers : Screen("customers", "Customers", "Customers")
    data object UnknownPayments : Screen("unknown_payments", "Unknown", "UnknownPayments")
    data object Account : Screen("account", "Account", "Account")
}
