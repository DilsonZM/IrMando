package com.dilson.remoteir

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dilson.remoteir.core.display.DisplayRefreshRateController
import com.dilson.remoteir.core.display.RefreshRateMode
import com.dilson.remoteir.core.notification.MediaNotificationService
import com.dilson.remoteir.ui.AppViewModel
import com.dilson.remoteir.ui.DilApp
import com.dilson.remoteir.ui.theme.DilTheme

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { /* El usuario decide; la app sigue funcionando sin el aviso. */ }

    /** Pide permiso de notificaciones una sola vez en Android 13+. */
    private fun ensureNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) return
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Último modo aplicado, para reaplicarlo al volver a primer plano. */
    private var appliedMode: RefreshRateMode = RefreshRateMode.AUTO

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // El atributo de ventana debe existir antes del primer frame.
        window.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)

        setContent {
            val container = appContainer
            val appViewModel: AppViewModel = viewModel(
                factory = AppViewModel.factory(container)
            )
            val settings by appViewModel.settings.collectAsStateWithLifecycle()

            val mode = settings.refreshRateMode
            LaunchedEffect(mode) {
                appliedMode = mode
                DisplayRefreshRateController.apply(this@MainActivity, mode)
            }

            val monitorEnabled = settings.performanceMonitor
            LaunchedEffect(monitorEnabled, mode) {
                if (!monitorEnabled) {
                    container.frameMonitor.detach()
                    return@LaunchedEffect
                }
                val caps = DisplayRefreshRateController.capabilities(this@MainActivity)
                container.frameMonitor.setRequestedRate(
                    DisplayRefreshRateController.targetRate(mode, caps) ?: caps.currentRefreshRate
                )
                container.frameMonitor.attach(this@MainActivity)
            }

            // La frecuencia de pantalla se consulta en intervalos amplios, nunca
            // por fotograma, para no afectar al rendimiento medido.
            LaunchedEffect(monitorEnabled) {
                if (!monitorEnabled) return@LaunchedEffect
                while (true) {
                    container.frameMonitor.updateDisplayRate(
                        DisplayRefreshRateController.activeRefreshRate(this@MainActivity)
                    )
                    kotlinx.coroutines.delay(1_000)
                }
            }

            DisposableEffect(Unit) {
                onDispose { container.frameMonitor.detach() }
            }

            // Notificación de control: se muestra al abrir la app y se retira
            // al desactivarla en Ajustes.
            val mediaNotification = settings.mediaNotification
            LaunchedEffect(mediaNotification) {
                if (mediaNotification) {
                    MediaNotificationService.start(this@MainActivity)
                } else {
                    MediaNotificationService.stop(this@MainActivity)
                }
            }

            LaunchedEffect(Unit) { ensureNotificationPermission() }

            DilTheme(settings = settings) {
                DilApp(container = container, appViewModel = appViewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Algunos fabricantes restablecen el modo al cambiar de tarea.
        if (appliedMode != RefreshRateMode.AUTO) {
            DisplayRefreshRateController.apply(this, appliedMode)
        }
    }
}
