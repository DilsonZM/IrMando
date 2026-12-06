package com.dilson.remoteir.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.dilson.remoteir.AppContainer
import com.dilson.remoteir.ui.editor.EditorScreen
import com.dilson.remoteir.ui.laboratory.LaboratoryScreen
import com.dilson.remoteir.ui.remote.RemoteScreen
import com.dilson.remoteir.ui.remote.RemoteViewModel
import com.dilson.remoteir.ui.settings.SettingsScreen
import com.dilson.remoteir.ui.transfer.TransferScreen

@Composable
fun DilApp(container: AppContainer, appViewModel: AppViewModel) {
    val navController = rememberNavController()
    val settings by appViewModel.settings.collectAsStateWithLifecycle()
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Mantener pantalla encendida y modo inmersivo configurable.
    DisposableEffect(settings.keepScreenOn) {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            if (settings.keepScreenOn) {
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            if (window != null) {
                window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    DisposableEffect(settings.fullscreen) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (settings.fullscreen) {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    // Cancelar repeticiones al pasar a segundo plano.
    DisposableEffect(lifecycleOwner, container) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                container.irManager.stopRepeating()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    NavHost(navController = navController, startDestination = "remote") {
        composable("remote") {
            val remoteViewModel: RemoteViewModel = viewModel(
                factory = RemoteViewModel.factory(container)
            )
            RemoteScreen(
                viewModel = remoteViewModel,
                onOpenEditor = { navController.navigate("editor") },
                onOpenLaboratory = { navController.navigate("laboratory") },
                onOpenSettings = { navController.navigate("settings") },
                onOpenTransfer = { navController.navigate("transfer") }
            )
        }
        composable("editor") {
            EditorScreen(
                container = container,
                appSettings = settings,
                onClose = { navController.popBackStack() }
            )
        }
        composable("laboratory") {
            LaboratoryScreen(
                container = container,
                onClose = { navController.popBackStack() }
            )
        }
        composable("settings") {
            SettingsScreen(
                appViewModel = appViewModel,
                container = container,
                onClose = { navController.popBackStack() }
            )
        }
        composable("transfer") {
            TransferScreen(
                container = container,
                onClose = { navController.popBackStack() }
            )
        }
    }
}
