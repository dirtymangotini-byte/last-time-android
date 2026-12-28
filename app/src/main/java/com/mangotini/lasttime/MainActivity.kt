package com.mangotini.lasttime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mangotini.lasttime.ui.HomeScreen
import com.mangotini.lasttime.ui.ItemDetailScreen
import com.mangotini.lasttime.ui.ItemEditScreen
import com.mangotini.lasttime.ui.LastTimeTheme
import com.mangotini.lasttime.ui.SettingsScreen
import com.mangotini.lasttime.ui.UpdateDialog
import com.mangotini.lasttime.ui.WhatsNewScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LastTimeTheme {
                val viewModel: MainViewModel = viewModel()
                LifecycleRefresh(viewModel)
                LastTimeRoot(viewModel)
            }
        }
    }
}

/** Refreshes date labels and install permission when the app returns to the screen. */
@Composable
private fun LifecycleRefresh(viewModel: MainViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshNow()
                viewModel.refreshInstallPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun LastTimeRoot(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val update by viewModel.update.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        composable("home") {
            HomeScreen(
                viewModel = viewModel,
                onOpenItem = { id -> navController.navigate("detail/$id") },
                onAdd = { navController.navigate("edit") },
                onOpenSettings = { navController.navigate("settings") }
            )
        }
        composable(
            route = "detail/{itemId}",
            arguments = listOf(navArgument("itemId") { type = NavType.LongType })
        ) { entry ->
            val itemId = entry.arguments?.getLong("itemId") ?: -1L
            ItemDetailScreen(
                viewModel = viewModel,
                itemId = itemId,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate("edit?itemId=$itemId") }
            )
        }
        composable(
            route = "edit?itemId={itemId}",
            arguments = listOf(
                navArgument("itemId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) { entry ->
            ItemEditScreen(
                viewModel = viewModel,
                itemId = entry.arguments?.getLong("itemId") ?: -1L,
                onBack = { navController.popBackStack() }
            )
        }
        composable("settings") {
            SettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onWhatsNew = { navController.navigate("whats_new") }
            )
        }
        composable("whats_new") {
            WhatsNewScreen(onBack = { navController.popBackStack() })
        }
    }

    UpdateDialog(
        state = update,
        onDismiss = viewModel::dismissUpdate,
        onDownload = viewModel::downloadUpdate,
        onInstall = viewModel::installDownloadedUpdate,
        onOpenSettings = viewModel::openInstallSettings
    )
}
