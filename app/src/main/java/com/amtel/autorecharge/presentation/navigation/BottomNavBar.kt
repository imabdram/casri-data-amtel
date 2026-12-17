package com.amtel.autorecharge.presentation.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState

@Composable
fun BottomNavBar(navController: NavController) {
    val items = listOf(
        Screen.Dashboard to Icons.Default.Dashboard,
        Screen.UnknownPayments to Icons.Default.HelpOutline,
        Screen.Customers to Icons.Default.People,
        Screen.Transactions to Icons.AutoMirrored.Filled.List,
        Screen.Settings to Icons.Default.Settings
    )
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val colors = MaterialTheme.colorScheme

    NavigationBar(
        containerColor = colors.surface,
        tonalElevation = 0.dp,
        // Keep the bar above gesture/three-button system navigation on every device.
        windowInsets = NavigationBarDefaults.windowInsets
    ) {
        items.forEach { (screen, icon) ->
            NavigationBarItem(
                modifier = androidx.compose.ui.Modifier.testTag("tab_${screen.route}"),
                icon = { Icon(imageVector = icon, contentDescription = screen.label) },
                label = {
                    Text(
                        text = screen.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // Five items share the width; a slightly tighter label keeps
                        // "Transactions" from becoming "Transactio…" on narrow phones.
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.sp
                        )
                    )
                },
                selected = currentRoute == screen.route,
                onClick = {
                    navController.navigateToTopLevel(screen.route)
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.onSecondaryContainer,
                    selectedTextColor = colors.primary,
                    indicatorColor = colors.secondaryContainer,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant
                )
            )
        }
    }
}
