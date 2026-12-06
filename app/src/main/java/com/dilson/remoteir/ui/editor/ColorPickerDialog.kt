package com.dilson.remoteir.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dilson.remoteir.ui.theme.LocalDilColors
import com.dilson.remoteir.ui.theme.toComposeColor
import kotlin.math.roundToInt

/** Convierte ARGB Long a notación #AARRGGBB legible. */
fun Long.toHexString(): String = "#%08X".format(this and 0xFFFFFFFFL)

/** Interpreta un texto hex (#RRGGBB, #AARRGGBB o sin almohadilla). */
fun parseHexColor(text: String): Long? {
    val cleaned = text.trim().removePrefix("#").replace(" ", "")
    if (cleaned.isEmpty() || cleaned.any { it.digitToIntOrNull(16) == null }) return null
    return when (cleaned.length) {
        6 -> ("FF$cleaned").toLongOrNull(16)
        8 -> cleaned.toLongOrNull(16)
        3 -> {
            val expanded = cleaned.map { "$it$it" }.joinToString("")
            ("FF$expanded").toLongOrNull(16)
        }
        else -> null
    }
}

/**
 * Selector de color avanzado: cuadrado saturación/brillo, barra de tono,
 * transparencia, entrada hexadecimal y paletas predefinidas.
 */
@Composable
fun ColorPickerDialog(
    title: String,
    initialColor: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val colors = LocalDilColors.current
    val initial = initialColor.toComposeColor()
    var hue by remember { mutableStateOf(hsvHue(initial)) }
    var saturation by remember { mutableStateOf(hsvSaturation(initial)) }
    var value by remember { mutableStateOf(hsvValue(initial)) }
    var alpha by remember { mutableStateOf(initial.alpha) }
    var hexText by remember { mutableStateOf(initialColor.toHexString()) }

    val current = Color.hsv(hue, saturation, value).copy(alpha = alpha)

    fun syncHex() {
        hexText = current.toArgb().toLong().and(0xFFFFFFFFL).toHexString()
    }

    Box(
        Modifier.fillMaxSize().background(Color(0xCC000000)).clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                .padding(16.dp)
                .clickable(enabled = false) {}
        ) {
            Text(title, color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))

            // Cuadrado saturación / brillo
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                saturation = (offset.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                saturation = (change.position.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                            }
                        }
                ) {
                    drawRect(Color.hsv(hue, 1f, 1f))
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.White, Color.Transparent))
                    )
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black))
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 7f,
                        center = Offset(
                            saturation * size.width,
                            (1f - value) * size.height
                        )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Barra de tono
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(RoundedCornerShape(11.dp))
            ) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                hue = (offset.x / size.width * 360f).coerceIn(0f, 360f)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                hue = (change.position.x / size.width * 360f).coerceIn(0f, 360f)
                            }
                        }
                ) {
                    drawRect(
                        Brush.horizontalGradient(
                            (0..12).map { i -> Color.hsv(i * 30f, 1f, 1f) }
                        )
                    )
                    val x = hue / 360f * size.width
                    drawCircle(Color.White, radius = 9f, center = Offset(x, size.height / 2f))
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Transparencia ${(alpha * 100).roundToInt()}%", color = colors.textSecondary, fontSize = 11.sp)
            androidx.compose.material3.Slider(
                value = alpha,
                onValueChange = { alpha = it },
                valueRange = 0.1f..1f
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(current)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(10.dp))
                OutlinedTextField(
                    value = hexText,
                    onValueChange = { text ->
                        hexText = text
                        parseHexColor(text)?.let { parsed ->
                            val c = parsed.toComposeColor()
                            hue = hsvHue(c)
                            saturation = hsvSaturation(c)
                            value = hsvValue(c)
                            alpha = c.alpha
                        }
                    },
                    label = { Text("Hex", fontSize = 10.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))
            Text("Paletas", color = colors.textSecondary, fontSize = 10.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PresetColors.forEach { preset ->
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(preset.toComposeColor())
                            .border(1.dp, colors.border, CircleShape)
                            .clickable {
                                val c = preset.toComposeColor()
                                hue = hsvHue(c)
                                saturation = hsvSaturation(c)
                                value = hsvValue(c)
                                alpha = 1f
                                hexText = preset.toHexString()
                            }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetButton("Cancelar", false, Modifier.weight(1f), onDismiss)
                SheetButton("Aplicar", true, Modifier.weight(1f)) {
                    val argb = current.toArgb().toLong() and 0xFFFFFFFFL
                    onConfirm(argb)
                }
            }
        }
    }
}

internal val PresetColors = listOf(
    0xFF00E5D4, 0xFF00BFA5, 0xFF4FC3F7, 0xFF2979FF, 0xFF7C4DFF,
    0xFFD500F9, 0xFFFF4081, 0xFFFF3045, 0xFFFF6E40, 0xFFFFC107,
    0xFF00E676, 0xFFFFFFFF, 0xFFA5AAB4, 0xFF383E48, 0xFF282D35
)

@Composable
internal fun SheetButton(
    text: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalDilColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (primary) colors.accent else colors.button)
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (primary) Color(0xFF00201D) else colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

// ---------------- HSV helpers ----------------

internal fun hsvHue(color: Color): Float {
    val max = maxOf(color.red, color.green, color.blue)
    val min = minOf(color.red, color.green, color.blue)
    val delta = max - min
    if (delta == 0f) return 0f
    val h = when (max) {
        color.red -> 60f * (((color.green - color.blue) / delta) % 6f)
        color.green -> 60f * (((color.blue - color.red) / delta) + 2f)
        else -> 60f * (((color.red - color.green) / delta) + 4f)
    }
    return if (h < 0) h + 360f else h
}

internal fun hsvSaturation(color: Color): Float {
    val max = maxOf(color.red, color.green, color.blue)
    val min = minOf(color.red, color.green, color.blue)
    return if (max == 0f) 0f else (max - min) / max
}

internal fun hsvValue(color: Color): Float = maxOf(color.red, color.green, color.blue)
