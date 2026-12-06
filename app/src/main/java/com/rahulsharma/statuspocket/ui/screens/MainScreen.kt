package com.rahulsharma.statuspocket.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rahulsharma.statuspocket.BuildConfig
import com.rahulsharma.statuspocket.ads.BannerAd
import com.rahulsharma.statuspocket.ui.components.MessageToasts
import com.rahulsharma.statuspocket.ui.navigation.Screen
import com.rahulsharma.statuspocket.ui.navigation.bottomNavItems
import com.rahulsharma.statuspocket.viewmodels.StatusList
import com.rahulsharma.statuspocket.viewmodels.StatusViewModel

@OptIn(ExperimentalLayoutApi::class) // consumeWindowInsets on older Compose versions
@Composable
fun MainScreen(
    viewModel: StatusViewModel,
    onOpenStatus: (list: StatusList, index: Int) -> Unit
) {
    val navController = rememberNavController()
    MessageToasts(viewModel.messages)

    Scaffold(
        bottomBar = {
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = navBackStackEntry?.destination
            Column {
                // Banner above the navigation bar on Editor, Tools and Settings (never on the status grid).
                if (currentDestination?.route in BANNER_ROUTES) {
                    BannerAd(adUnitId = BuildConfig.AD_UNIT_BANNER)
                }
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    bottomNavItems.forEach { screen ->
                        val isSelected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
                        val title = stringResource(screen.titleRes)
                        NavigationBarItem(
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) screen.selectedIcon else screen.unselectedIcon,
                                    contentDescription = title
                                )
                            },
                            label = { Text(title) },
                            selected = isSelected,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Statuses.route,
            // Each tab has its own Scaffold. Consuming the outer padding stops them from adding the
            // navigation-bar and status-bar insets a second time (that left an empty strip above the tabs).
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            composable(Screen.Statuses.route) {
                HomeScreen(viewModel = viewModel, onOpen = onOpenStatus)
            }
            composable(Screen.Editor.route) {
                EditorScreen()
            }
            composable(Screen.Tools.route) {
                ToolsScreen(viewModel)
            }
            composable(Screen.Settings.route) {
                SettingsScreen(onChangeFolder = viewModel::forgetFolder)
            }
        }
    }
}

private val BANNER_ROUTES = setOf(Screen.Editor.route, Screen.Tools.route, Screen.Settings.route)
