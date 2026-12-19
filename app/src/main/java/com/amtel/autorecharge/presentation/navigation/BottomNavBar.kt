package com.amtel.autorecharge.presentation.navigation

import android.view.HapticFeedbackConstants
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState

/** The five top-level destinations, also used to validate the remembered tab. */
internal val bottomNavItems = listOf(
    Screen.Dashboard to Icons.Outlined.Dashboard,
    Screen.UnknownPayments to Icons.AutoMirrored.Outlined.ReceiptLong,
    Screen.Customers to Icons.Outlined.People,
    Screen.Transactions to Icons.AutoMirrored.Outlined.List,
    Screen.Settings to Icons.Outlined.Settings
)

@Composable
fun BottomNavBar(navController: NavController) {
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current

    NavigationBar(
        containerColor = colors.surface,
        tonalElevation = 0.dp,
        // Keep the bar above gesture/three-button system navigation on every device.
        windowInsets = NavigationBarDefaults.windowInsets
    ) {
        bottomNavItems.forEach { (screen, icon) ->
            NavigationBarItem(
                modifier = androidx.compose.ui.Modifier.testTag("tab_${screen.route}"),
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = screen.label,
                        modifier = Modifier.size(20.dp)
                    )
                },
                label = {
                    Text(
                        text = screen.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // Five items share the width; a slightly tighter label keeps
                        // "Transactions" from becoming "Transactio…" on narrow phones.
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            letterSpacing = 0.sp
                        )
                    )
                },
                selected = currentRoute == screen.route,
                onClick = {
                    // A light tick confirms the tap; the system setting decides whether the
                    // phone actually vibrates.
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    if (currentRoute == screen.route) {
                        navController.signalTabReselect()
                    } else {
                        navController.navigateToTopLevel(screen.route)
                    }
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.primary,
                    selectedTextColor = colors.primary,
                    indicatorColor = colors.surfaceVariant,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant
                )
            )
        }
    }
}
