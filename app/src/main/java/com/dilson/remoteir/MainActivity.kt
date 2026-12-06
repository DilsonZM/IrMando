package com.dilson.remoteir

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dilson.remoteir.ui.AppViewModel
import com.dilson.remoteir.ui.DilApp
import com.dilson.remoteir.ui.theme.DilTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val container = appContainer
            val appViewModel: AppViewModel = viewModel(
                factory = AppViewModel.factory(container)
            )
            val settings by appViewModel.settings.collectAsStateWithLifecycle()
            DilTheme(settings = settings) {
                DilApp(container = container, appViewModel = appViewModel)
            }
        }
    }
}
