package com.dilson.remoteir.core.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import android.support.v4.media.session.MediaSessionCompat
import com.dilson.remoteir.MainActivity
import com.dilson.remoteir.R
import com.dilson.remoteir.appContainer
import com.dilson.remoteir.domain.model.MediaRole
import com.dilson.remoteir.domain.model.RemoteProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Notificación persistente con los controles multimedia del mando.
 *
 * Cada acción envía el comando infrarrojo del botón que el usuario haya marcado
 * con esa «Acción en la notificación» (Play/Pausa, Pista anterior, Pista
 * siguiente). La app no sabe si el radio obedeció: el aviso solo confirma el
 * envío.
 */
class MediaNotificationService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var session: MediaSessionCompat

    override fun onCreate() {
        super.onCreate()
        createChannel()
        session = MediaSessionCompat(this, "DilRemoteIr").apply {
            setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS)
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> transmit(MediaRole.PLAY_PAUSE)
            ACTION_PREVIOUS -> transmit(MediaRole.PREVIOUS)
            ACTION_NEXT -> transmit(MediaRole.NEXT)
            ACTION_STOP -> {
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
        }
        startForegroundCompat()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        runCatching { session.release() }
        super.onDestroy()
    }

    // ---------------- Envío IR ----------------

    private fun transmit(role: MediaRole) {
        scope.launch {
            val container = applicationContext.appContainer
            val command = findCommand(container, role) ?: return@launch
            command.toSignal()?.let { signal ->
                container.irManager.transmit(signal)
            }
        }
    }

    /** Busca el comando del botón marcado con ese rol en el perfil activo. */
    private suspend fun findCommand(
        container: com.dilson.remoteir.AppContainer,
        role: MediaRole
    ): com.dilson.remoteir.domain.model.CommandSpec? {
        val profiles: List<RemoteProfile> = container.remoteRepository.getAllProfiles()
        val settings = container.settingsRepository.settings.first()
        val active = profiles.firstOrNull { it.id == settings.activeProfileId }
            ?: profiles.firstOrNull { it.isDefault }
            ?: profiles.firstOrNull()
            ?: return null

        for (page in active.pages) {
            for (element in page.elements) {
                for (cell in element.cells) {
                    if (cell.mediaRole == role && !cell.command.isEmpty) {
                        return cell.command
                    }
                }
            }
        }
        return null
    }

    // ---------------- Notificación ----------------

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return

        // La importancia de un canal no se puede cambiar después de crearlo.
        // El canal anterior usaba IMPORTANCE_LOW y este ROM lo archivaba en el
        // apartado de notificaciones silenciosas ("Administrar"), por lo que
        // los controles no se veían. Se crea un canal nuevo con importancia
        // normal y se elimina el antiguo.
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Control del mando",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Controles rápidos de reproducción por infrarrojos"
            setShowBadge(true)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_ID) }
    }

    private fun buildNotification(): Notification {
        val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            pendingFlags
        )

        fun action(actionId: String, requestCode: Int): PendingIntent =
            PendingIntent.getService(
                this,
                requestCode,
                Intent(this, MediaNotificationService::class.java).setAction(actionId),
                pendingFlags
            )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Soundstream VR-651B")
            .setContentText("Controles del mando por infrarrojos")
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(R.drawable.ic_skip_previous, "Pista anterior", action(ACTION_PREVIOUS, 1))
            .addAction(R.drawable.ic_play_pause, "Play / Pausa", action(ACTION_PLAY_PAUSE, 2))
            .addAction(R.drawable.ic_skip_next, "Pista siguiente", action(ACTION_NEXT, 3))
            .setStyle(
                MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    0
                }
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    companion object {
        const val CHANNEL_ID = "remote_controls_v2"

        /** Canal antiguo de importancia baja; se elimina al arrancar. */
        private const val LEGACY_CHANNEL_ID = "remote_controls"
        const val NOTIFICATION_ID = 7301

        const val ACTION_PLAY_PAUSE = "com.dilson.remoteir.PLAY_PAUSE"
        const val ACTION_PREVIOUS = "com.dilson.remoteir.PREVIOUS"
        const val ACTION_NEXT = "com.dilson.remoteir.NEXT"
        const val ACTION_STOP = "com.dilson.remoteir.STOP_NOTIFICATION"

        fun start(context: Context) {
            val intent = Intent(context, MediaNotificationService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, MediaNotificationService::class.java)
                    .setAction(ACTION_STOP)
            )
        }
    }
}
