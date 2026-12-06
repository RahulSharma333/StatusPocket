package com.rahulsharma.statuspocket

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rahulsharma.statuspocket.ui.screens.HomeScreen
import com.rahulsharma.statuspocket.ui.screens.MainScreen
import com.rahulsharma.statuspocket.ui.screens.SplashScreen
import com.rahulsharma.statuspocket.ui.screens.StatusDetailScreen
import com.rahulsharma.statuspocket.viewmodels.StatusViewModel
import com.rahulsharma.statuspocket.ui.theme.StatusPocketTheme
import java.net.URLEncoder

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d("MainActivity", "onCreate: MainActivity initialized")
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
                        MainScreen(viewModel, navController)
                    }
                    composable(
                        route = "status_detail?uri={uri}&type={type}"
                    ) { backStackEntry ->
                        val statusUri = backStackEntry.arguments?.getString("uri") ?: ""
                        val statusType = backStackEntry.arguments?.getString("type") ?: ""
                        StatusDetailScreen(
                            statusUri = statusUri,
                            statusType = statusType,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}