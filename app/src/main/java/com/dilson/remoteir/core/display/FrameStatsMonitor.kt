package com.dilson.remoteir.core.display

import android.app.Activity
import android.os.Build
import android.view.FrameMetrics
import android.view.Window
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Métricas agregadas de renderizado. */
data class FrameStats(
    val active: Boolean = false,
    val requestedRate: Float = 0f,
    val displayRate: Float = 0f,
    val fps: Float = 0f,
    val frameTimeMs: Float = 0f,
    val p95Ms: Float = 0f,
    val p99Ms: Float = 0f,
    val jankPercent: Float = 0f,
    val droppedFrames: Int = 0,
    val totalFrames: Int = 0,
    val budgetMs: Float = 8.33f
)

/**
 * Monitor de rendimiento basado en [FrameMetrics].
 *
 * Agrega las métricas en un búfer pequeño y publica un resumen como máximo dos
 * veces por segundo, de modo que el propio monitor no introduce jank.
 * Desactivado por defecto.
 */
class FrameStatsMonitor {

    private val _stats = MutableStateFlow(FrameStats())
    val stats: StateFlow<FrameStats> = _stats.asStateFlow()

    private var window: Window? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null
    private var installed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N

    private var requestedRate = 0f
    private val durations = ArrayList<Long>(240)
    private var dropped = 0
    private var total = 0
    private var lastPublish = 0L
    private var lastFrameCount = 0
    private var windowStartNanos = 0L
    private val budgetNanos: Long = 8_333_333L

    fun setRequestedRate(rate: Float) {
        requestedRate = rate
    }

    /** Instala el listener en la ventana de la actividad. */
    fun attach(activity: Activity) {
        if (!installed) return
        detach()
        val target = activity.window ?: return
        val frameListener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            onFrame(metrics)
        }
        runCatching {
            target.addOnFrameMetricsAvailableListener(frameListener, null)
            window = target
            listener = frameListener
            windowStartNanos = System.nanoTime()
            _stats.value = _stats.value.copy(active = true)
        }
    }

    /** Quita el listener; deja de consumir recursos. */
    fun detach() {
        val target = window
        val current = listener
        if (target != null && current != null) {
            runCatching { target.removeOnFrameMetricsAvailableListener(current) }
        }
        window = null
        listener = null
        durations.clear()
        dropped = 0
        total = 0
        lastFrameCount = 0
        windowStartNanos = 0L
        _stats.value = FrameStats(active = false, requestedRate = requestedRate)
    }

    private fun onFrame(metrics: FrameMetrics) {
        total++
        // TOTAL_DURATION mide el tiempo completo del fotograma, que es lo que
        // se compara con el presupuesto de 8,33 ms a 120 Hz.
        val frameMs = metrics.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000.0
        if (frameMs > budgetNanos / 1_000_000.0) dropped++
        durations.add(frameMs.toLong())

        val now = System.nanoTime()
        if (now - lastPublish < PUBLISH_INTERVAL_NANOS) return
        lastPublish = now
        publish()
    }

    private fun publish() {
        if (durations.isEmpty()) return
        val elapsedSec = ((System.nanoTime() - windowStartNanos).coerceAtLeast(1L)) / 1_000_000_000.0
        val newFrames = total - lastFrameCount
        lastFrameCount = total
        val fps = if (elapsedSec > 0) (newFrames / elapsedSec).toFloat() else 0f

        val sorted = durations.sorted()
        val p95 = percentile(sorted, 0.95)
        val p99 = percentile(sorted, 0.99)
        val average = sorted.average()

        _stats.value = FrameStats(
            active = true,
            requestedRate = requestedRate,
            displayRate = _stats.value.displayRate,
            fps = fps,
            frameTimeMs = average.toFloat(),
            p95Ms = p95,
            p99Ms = p99,
            jankPercent = if (total > 0) dropped * 100f / total else 0f,
            droppedFrames = dropped,
            totalFrames = total,
            budgetMs = budgetNanos / 1_000_000f
        )

        // Ventana deslizante corta: conserva el estado reciente sin crecer.
        durations.clear()
        dropped = 0
        total = 0
        lastFrameCount = 0
        windowStartNanos = System.nanoTime()
    }

    private fun percentile(sorted: List<Long>, fraction: Double): Float {
        if (sorted.isEmpty()) return 0f
        val index = ((sorted.size - 1) * fraction).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[index].toFloat()
    }

    /** Actualiza la frecuencia de pantalla medida (se consulta aparte, no por frame). */
    fun updateDisplayRate(rate: Float) {
        if (_stats.value.displayRate != rate) {
            _stats.value = _stats.value.copy(displayRate = rate)
        }
    }

    companion object {
        private const val PUBLISH_INTERVAL_NANOS = 500_000_000L
    }
}
