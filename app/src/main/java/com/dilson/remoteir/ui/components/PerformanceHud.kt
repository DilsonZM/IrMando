package com.dilson.remoteir.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dilson.remoteir.core.display.FrameStatsMonitor

/**
 * HUD de diagnóstico. Desactivado por defecto; se coloca en una esquina y se
 * actualiza como máximo 2 veces por segundo para no afectar la medición.
 */
@Composable
fun PerformanceHud(
    monitor: FrameStatsMonitor,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val stats by monitor.stats.collectAsStateWithLifecycle()
    if (!stats.active) return

    val jankColor = when {
        stats.jankPercent < 1f -> Color(0xFF00E676)
        stats.jankPercent < 5f -> Color(0xFFFFC107)
        else -> Color(0xFFFF5A5F)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xCC0C0F14))
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("Hz", if (stats.displayRate > 0) stats.displayRate.toInt().toString() else "—")
            Metric("FPS", stats.fps.toInt().toString())
            Metric("Jank", "%.1f%%".format(stats.jankPercent), jankColor)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("P95", "%.1fms".format(stats.p95Ms))
            Metric("P99", "%.1fms".format(stats.p99Ms))
            Metric("Frames", stats.totalFrames.toString())
        }
    }
}

@Composable
private fun Metric(label: String, value: String, valueColor: Color = Color(0xFFA5AAB4)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$label ",
            color = Color(0xFF6B7280),
            fontSize = 7.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            value,
            color = valueColor,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
