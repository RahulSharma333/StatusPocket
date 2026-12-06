package com.rahulsharma.statuspocket

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rahulsharma.statuspocket.ui.components.MessageToasts
import com.rahulsharma.statuspocket.ui.screens.MainScreen
import com.rahulsharma.statuspocket.ui.screens.SplashScreen
import com.rahulsharma.statuspocket.ui.screens.StatusDetailScreen
import com.rahulsharma.statuspocket.ui.theme.StatusPocketTheme
import com.rahulsharma.statuspocket.viewmodels.StatusList
import com.rahulsharma.statuspocket.viewmodels.StatusViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StatusPocketTheme {
                val navController = rememberNavController()
                val viewModel: StatusViewModel = viewModel()
                NavHost(
                    navController = navController,
                    startDestination = "splash"
                ) {
                    composable("splash") {
                        SplashScreen(
                            onNavigateToHome = {
                                navController.navigate("main") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            }
                        )
                    }
                    composable("main") {
                        MainScreen(
                            viewModel = viewModel,
                            onOpenStatus = { list, index -> navController.navigate("viewer/${list.name}/$index") }
                        )
                    }
                    composable(
                        route = "viewer/{list}/{index}",
                        arguments = listOf(
                            navArgument("list") { type = NavType.StringType },
                            navArgument("index") { type = NavType.IntType }
                        )
                    ) { entry ->
                        val list = entry.arguments?.getString("list")
                            ?.let { runCatching { StatusList.valueOf(it) }.getOrNull() }
                            ?: StatusList.IMAGES
                        val index = entry.arguments?.getInt("index") ?: 0
                        MessageToasts(viewModel.messages)
                        StatusDetailScreen(
                            list = list,
                            startIndex = index,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
