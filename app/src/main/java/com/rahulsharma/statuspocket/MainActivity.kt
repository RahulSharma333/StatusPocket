package com.rahulsharma.statuspocket

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rahulsharma.statuspocket.ads.AdsManager
import com.rahulsharma.statuspocket.ads.NativeAdPool
import com.rahulsharma.statuspocket.data.AppSettings
import com.rahulsharma.statuspocket.data.ThemeMode
import com.rahulsharma.statuspocket.ui.components.MessageToasts
import com.rahulsharma.statuspocket.ui.screens.MainScreen
import com.rahulsharma.statuspocket.ui.screens.StatusDetailScreen
import com.rahulsharma.statuspocket.ui.theme.StatusPocketTheme
import com.rahulsharma.statuspocket.viewmodels.StatusList
import com.rahulsharma.statuspocket.viewmodels.StatusViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // System splash screen (icon on brand colour) instead of a second, custom splash.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = AppSettings.get(this)

        setContent {
            val themeMode by settings.themeMode.collectAsStateWithLifecycle()
            val dynamicColor by settings.dynamicColor.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            // Status and navigation bar icons follow the app theme, not only the system setting.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme }
                )
                onDispose {}
            }

            StatusPocketTheme(darkTheme = darkTheme, dynamicColor = dynamicColor) {
                val navController = rememberNavController()
                val viewModel: StatusViewModel = viewModel()
                NavHost(
                    navController = navController,
                    startDestination = "main"
                ) {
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

        // Consent form (EEA/UK) when needed, then the Mobile Ads SDK.
        AdsManager.start(this, isNewLaunch = savedInstanceState == null)
    }

    override fun onDestroy() {
        if (isFinishing) NativeAdPool.clear()
        super.onDestroy()
    }

    private companion object {
        // Same scrims Android uses by default for 3-button navigation.
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
