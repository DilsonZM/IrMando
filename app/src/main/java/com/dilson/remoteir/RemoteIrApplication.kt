package com.dilson.remoteir

import android.app.Application
import android.content.Context
import com.dilson.remoteir.core.display.FrameStatsMonitor
import com.dilson.remoteir.core.ir.AndroidIrTransmitter
import com.dilson.remoteir.core.ir.IrTransmissionManager
import com.dilson.remoteir.data.database.AppDatabase
import com.dilson.remoteir.data.preferences.SettingsRepository
import com.dilson.remoteir.data.repository.RemoteRepository
import com.dilson.remoteir.domain.model.DefaultRemoteFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Contenedor de dependencias simple (sin librerías de DI adicionales). */
class AppContainer(context: Context) {

    val context: Context = context.applicationContext
    private val appContext = this.context

    val database: AppDatabase = AppDatabase.get(appContext)
    val remoteRepository: RemoteRepository = RemoteRepository(database)
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val transmitter = AndroidIrTransmitter(appContext)
    val irManager = IrTransmissionManager(transmitter)
    val frameMonitor = FrameStatsMonitor()

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun seedIfNeeded() {
        applicationScope.launch {
            remoteRepository.ensureSeeded { DefaultRemoteFactory.create() }
        }
    }
}

class RemoteIrApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        com.dilson.remoteir.core.ir.IrTxRecorder.install(this, BuildConfig.DEBUG)
        container.seedIfNeeded()
    }
}

/** Acceso rápido al contenedor desde composables y view models. */
val Context.appContainer: AppContainer
    get() = (applicationContext as RemoteIrApplication).container
