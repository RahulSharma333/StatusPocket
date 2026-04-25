package com.rahulsharma.statuspocket.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rahulsharma.statuspocket.ui.navigation.Screen
import com.rahulsharma.statuspocket.ui.navigation.bottomNavItems
import com.rahulsharma.statuspocket.viewmodels.StatusViewModel
import java.net.URLEncoder

@Composable
fun MainScreen(
    viewModel: StatusViewModel,
    rootNavController: NavHostController
) {
    val navController = rememberNavController()
    
    Scaffold(
        bottomBar = {
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination
                
                bottomNavItems.forEach { screen ->
                    val isSelected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
                    NavigationBarItem(
                        icon = {
                            Icon(
                                imageVector = if (isSelected) screen.selectedIcon else screen.unselectedIcon,
                                contentDescription = screen.title
                            )
                        },
                        label = { Text(screen.title) },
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
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.WhatsApp.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.WhatsApp.route) {
                HomeScreen(viewModel, onStatusClick = { status ->
                    val encodedUri = URLEncoder.encode(status.uri.toString(), "UTF-8")
                    rootNavController.navigate("status_detail?uri=$encodedUri&type=${status.type.name}")
                })
            }
            composable(Screen.Instagram.route) {
                InstagramStatusScreen()
            }
            composable(Screen.Tools.route) {
                ToolsScreen()
            }
            composable(Screen.Settings.route) {
                SettingsScreen()
            }
        }
    }
}
