package com.dilson.remoteir.core.display

import android.app.Activity
import android.os.Build
import android.view.Display
import android.view.WindowManager
import kotlin.math.abs

/** Modos de fluidez disponibles en Ajustes. */
enum class RefreshRateMode(val id: String, val label: String, val description: String) {
    AUTO("auto", "Automático", "Deja que el sistema decida según la pantalla"),
    HZ_60("60", "60 Hz", "Ahorro de batería"),
    HZ_90("90", "90 Hz", "Equilibrado"),
    HZ_120("120", "120 Hz", "Alta fluidez"),
    MAX("max", "Máxima disponible", "Usa la frecuencia más alta del panel");

    companion object {
        fun fromId(value: String?): RefreshRateMode =
            entries.firstOrNull { it.id == value } ?: AUTO
    }
}

/** Capacidades reales del panel del dispositivo. */
data class DisplayCapabilities(
    val refreshRates: List<Float>,
    val currentRefreshRate: Float
) {
    val maxRefreshRate: Float get() = refreshRates.maxOrNull() ?: currentRefreshRate

    /** Indica si el panel soporta al menos esta frecuencia (con tolerancia). */
    fun supports(rate: Float): Boolean = refreshRates.any { abs(it - rate) < 1.5f }

    /**
     * Frecuencias que deben ofrecerse en Ajustes: siempre incluye la máxima,
     * y solo las estándar que el panel soporte realmente.
     */
    fun selectableModes(): List<RefreshRateMode> = buildList {
        add(RefreshRateMode.AUTO)
        listOf(60f, 90f, 120f, 144f, 165f).forEach { rate ->
            if (supports(rate)) {
                val mode = when (rate.toInt()) {
                    60 -> RefreshRateMode.HZ_60
                    90 -> RefreshRateMode.HZ_90
                    120 -> RefreshRateMode.HZ_120
                    else -> null
                }
                if (mode != null) add(mode)
            }
        }
        if (maxRefreshRate > 120.5f) add(RefreshRateMode.MAX)
    }.distinct()
}

/**
 * Aplica la frecuencia de actualización solicitada a la ventana.
 *
 * Estrategia por versión de Android:
 *  - API 23+: `preferredDisplayModeId` apuntando al modo con la frecuencia
 *    pedida, manteniendo la misma resolución nativa.
 *  - `preferredRefreshRate` como respaldo en todos los niveles.
 *  - API 35+: `View.setRequestedFrameRate` para que el compositor mantenga
 *    esa frecuencia de forma explícita durante la interacción.
 *
 * No modifica ajustes globales del sistema: solo la ventana de la aplicación.
 */
object DisplayRefreshRateController {

    /** Lee las frecuencias soportadas por el panel de la ventana actual. */
    fun capabilities(activity: Activity): DisplayCapabilities {
        val display: Display = activity.display
            ?: activity.windowManager.defaultDisplay
        val windowDensity = activity.resources.displayMetrics.densityDpi
        val nativeWidth = display.mode?.physicalWidth ?: 0
        val nativeHeight = display.mode?.physicalHeight ?: 0

        val modes = runCatching { display.supportedModes.toList() }.getOrDefault(emptyList())
        val rates = modes
            .filter { mode ->
                // Solo modos con la misma resolución física, para no cambiar la
                // resolución nativa del dispositivo.
                (nativeWidth == 0 || mode.physicalWidth == nativeWidth) &&
                    (nativeHeight == 0 || mode.physicalHeight == nativeHeight)
            }
            .map { it.refreshRate }
            .ifEmpty { modes.map { it.refreshRate } }
            .ifEmpty {
                @Suppress("DEPRECATION")
                display.supportedRefreshRates.toList()
            }
            .map { (it * 100f).toInt() / 100f }
            .distinct()
            .sorted()

        val current = runCatching { display.refreshRate }.getOrDefault(60f)
        // `windowDensity` se lee para forzar la inicialización de métricas antes
        // de consultar modos (evita valores inconsistentes en el primer frame).
        check(windowDensity > 0)

        return DisplayCapabilities(refreshRates = rates, currentRefreshRate = current)
    }

    /** Frecuencia objetivo para un modo, dentro de las disponibles. */
    fun targetRate(mode: RefreshRateMode, capabilities: DisplayCapabilities): Float? {
        val available = capabilities.refreshRates
        if (available.isEmpty()) return null
        return when (mode) {
            RefreshRateMode.AUTO -> null
            RefreshRateMode.MAX -> available.maxOrNull()
            RefreshRateMode.HZ_60 -> nearest(available, 60f)
            RefreshRateMode.HZ_90 -> nearest(available, 90f)
            RefreshRateMode.HZ_120 -> nearest(available, 120f)
        }
    }

    private fun nearest(available: List<Float>, target: Float): Float? =
        available.minByOrNull { abs(it - target) }

    /**
     * Aplica el modo a la actividad. Devuelve la frecuencia realmente
     * solicitada (null = automático).
     */
    fun apply(activity: Activity, mode: RefreshRateMode): Float? {
        val capabilities = capabilities(activity)
        val target = targetRate(mode, capabilities)
        val window = activity.window

        val attributes: WindowManager.LayoutParams = window.attributes
        if (target == null) {
            attributes.preferredRefreshRate = 0f
            attributes.preferredDisplayModeId = 0
        } else {
            attributes.preferredRefreshRate = target
            val display: Display = activity.display
                ?: activity.windowManager.defaultDisplay
            val nativeWidth = display.mode?.physicalWidth ?: 0
            val nativeHeight = display.mode?.physicalHeight ?: 0
            val bestMode = runCatching {
                display.supportedModes
                    .filter { abs(it.refreshRate - target) < 1.5f }
                    .filter { nativeWidth == 0 || it.physicalWidth == nativeWidth }
                    .filter { nativeHeight == 0 || it.physicalHeight == nativeHeight }
                    .maxByOrNull { it.refreshRate }
            }.getOrNull()
            attributes.preferredDisplayModeId = bestMode?.modeId ?: 0
        }
        runCatching { window.attributes = attributes }

        // API 35+: frecuencia de renderizado solicitada al compositor.
        if (Build.VERSION.SDK_INT >= 35) {
            runCatching {
                val decor = window.decorView
                decor.setRequestedFrameRate(target ?: 0f)
            }
        }

        return target
    }

    /** Frecuencia activa real del panel en este momento. */
    fun activeRefreshRate(activity: Activity): Float = runCatching {
        val display: Display = activity.display ?: activity.windowManager.defaultDisplay
        display.refreshRate
    }.getOrDefault(0f)

    /** Descripción legible de las capacidades detectadas. */
    fun describe(capabilities: DisplayCapabilities): String =
        if (capabilities.refreshRates.isEmpty()) {
            "No detectadas"
        } else {
            capabilities.refreshRates.joinToString(", ") { "${it.toInt()} Hz" }
        }
}
