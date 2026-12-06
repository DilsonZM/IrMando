package com.dilson.remoteir.ui.remote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dilson.remoteir.domain.model.ButtonShape
import com.dilson.remoteir.domain.model.ButtonStyle
import com.dilson.remoteir.domain.model.CellRole
import com.dilson.remoteir.domain.model.ContentMode
import com.dilson.remoteir.domain.model.ElementType
import com.dilson.remoteir.domain.model.RemoteCell
import com.dilson.remoteir.domain.model.RemoteElement
import com.dilson.remoteir.ui.components.IrButton
import com.dilson.remoteir.ui.icons.SymbolIcon
import com.dilson.remoteir.ui.theme.LocalDilColors
import com.dilson.remoteir.ui.theme.toComposeColor
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Callbacks de interacción de un control. */
data class ElementActions(
    val onPress: (RemoteElement, RemoteCell) -> Unit,
    val onRelease: (RemoteElement, RemoteCell) -> Unit,
    val onTapCell: ((RemoteElement, RemoteCell) -> Unit)? = null
)

/**
 * Dibuja cualquier elemento del control remoto.
 * En modo edición ([interactive] = false) no se transmiten comandos.
 */
@Composable
fun ElementView(
    element: RemoteElement,
    actions: ElementActions,
    modifier: Modifier = Modifier,
    interactive: Boolean = true
) {
    if (element.hidden) return
    val style = element.style
    when (element.type) {
        ElementType.BUTTON -> SingleButton(element, style, actions, modifier, interactive)
        ElementType.BUTTON_ROW -> ButtonRow(element, actions, modifier, interactive)
        ElementType.ROCKER_V -> Rocker(element, actions, modifier, interactive, vertical = true)
        ElementType.ROCKER_H -> Rocker(element, actions, modifier, interactive, vertical = false)
        ElementType.DPAD -> DPad(element, actions, modifier, interactive)
        ElementType.NUMPAD -> Numpad(element, actions, modifier, interactive)
        ElementType.MEDIA_ROW -> MediaRow(element, actions, modifier, interactive)
        ElementType.LABEL -> Text(
            text = element.label,
            color = style.textColor.toComposeColor(),
            fontSize = style.fontSize.sp,
            fontWeight = FontWeight(style.fontWeight),
            modifier = modifier.fillMaxSize().padding(4.dp),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SingleButton(
    element: RemoteElement,
    style: ButtonStyle,
    actions: ElementActions,
    modifier: Modifier,
    interactive: Boolean
) {
    val cell = element.primaryCell ?: RemoteCell()
    Box(modifier) {
        IrButton(
            style = style,
            label = cell.label.ifBlank { element.label },
            icon = cell.icon,
            enabled = interactive,
            selected = style.accent,
            modifier = Modifier.fillMaxSize(),
            onPress = { actions.onPress(element, cell) },
            onRelease = { actions.onRelease(element, cell) }
        )
        CellStatusBadge(cell, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun ButtonRow(
    element: RemoteElement,
    actions: ElementActions,
    modifier: Modifier,
    interactive: Boolean
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        element.cells.forEach { cell ->
            Box(Modifier.weight(1f).fillMaxSize()) {
                IrButton(
                    style = element.style,
                    label = cell.label,
                    icon = cell.icon,
                    enabled = interactive,
                    modifier = Modifier.fillMaxSize(),
                    onPress = { actions.onPress(element, cell) },
                    onRelease = { actions.onRelease(element, cell) }
                )
                CellStatusBadge(cell, Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

@Composable
private fun Rocker(
    element: RemoteElement,
    actions: ElementActions,
    modifier: Modifier,
    interactive: Boolean,
    vertical: Boolean
) {
    val plus = element.cellByRole(CellRole.PLUS) ?: element.cells.getOrNull(0)
    val minus = element.cellByRole(CellRole.MINUS) ?: element.cells.getOrNull(2)
    val middleCell = element.cellByRole(CellRole.LABEL)
    val style = element.style
    val colors = LocalDilColors.current

    if (vertical) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (plus != null) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    IrButton(
                        style = style,
                        label = "",
                        icon = plus.icon.ifBlank { "add" },
                        enabled = interactive,
                        modifier = Modifier.fillMaxSize(),
                        onPress = { actions.onPress(element, plus) },
                        onRelease = { actions.onRelease(element, plus) }
                    )
                }
            }
            Text(
                text = middleCell?.label ?: element.label,
                color = colors.textSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth().height(16.dp)
            )
            if (minus != null) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    IrButton(
                        style = style,
                        label = "",
                        icon = minus.icon.ifBlank { "remove" },
                        enabled = interactive,
                        modifier = Modifier.fillMaxSize(),
                        onPress = { actions.onPress(element, minus) },
                        onRelease = { actions.onRelease(element, minus) }
                    )
                }
            }
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (minus != null) {
                Box(Modifier.weight(1f).fillMaxSize()) {
                    IrButton(
                        style = style,
                        label = "",
                        icon = minus.icon.ifBlank { "remove" },
                        enabled = interactive,
                        modifier = Modifier.fillMaxSize(),
                        onPress = { actions.onPress(element, minus) },
                        onRelease = { actions.onRelease(element, minus) }
                    )
                }
            }
            Text(
                text = middleCell?.label ?: element.label,
                color = colors.textSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            if (plus != null) {
                Box(Modifier.weight(1f).fillMaxSize()) {
                    IrButton(
                        style = style,
                        label = "",
                        icon = plus.icon.ifBlank { "add" },
                        enabled = interactive,
                        modifier = Modifier.fillMaxSize(),
                        onPress = { actions.onPress(element, plus) },
                        onRelease = { actions.onRelease(element, plus) }
                    )
                }
            }
        }
    }
}

/** Cruceta circular con cuatro segmentos curvos independientes y OK central. */
@Composable
private fun DPad(
    element: RemoteElement,
    actions: ElementActions,
    modifier: Modifier,
    interactive: Boolean
) {
    val colors = LocalDilColors.current
    val style = element.style
    val up = element.cellByRole(CellRole.UP)
    val down = element.cellByRole(CellRole.DOWN)
    val left = element.cellByRole(CellRole.LEFT)
    val right = element.cellByRole(CellRole.RIGHT)
    val ok = element.cellByRole(CellRole.OK)

    var pressedRole by remember { mutableStateOf<String?>(null) }
    val currentActions by rememberUpdatedState(actions)

    val roleCells = mapOf(
        CellRole.UP to up,
        CellRole.RIGHT to right,
        CellRole.DOWN to down,
        CellRole.LEFT to left,
        CellRole.OK to ok
    )

    val baseColor = style.backgroundColor.toComposeColor()
    val accent = colors.accent
    val borderColor = style.borderColor.toComposeColor()

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val diameter = if (maxWidth < maxHeight) maxWidth else maxHeight

        Canvas(
            modifier = Modifier
                .size(diameter)
                .pointerInput(interactive) {
                    if (!interactive) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outer = min(size.width, size.height) / 2f * 0.98f
                        val inner = outer * 0.37f
                        val dx = down.position.x - cx
                        val dy = down.position.y - cy
                        val distance = sqrt(dx * dx + dy * dy)
                        val role = when {
                            distance > outer * 1.05f -> null
                            distance <= inner -> CellRole.OK
                            else -> {
                                var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                if (angle < 0) angle += 360f
                                when {
                                    angle >= 315f || angle < 45f -> CellRole.RIGHT
                                    angle < 135f -> CellRole.DOWN
                                    angle < 225f -> CellRole.LEFT
                                    else -> CellRole.UP
                                }
                            }
                        }
                        val cell = role?.let { roleCells[it] }
                        if (cell != null) {
                            pressedRole = role
                            currentActions.onPress(element, cell)
                        }
                        waitForUpOrCancellation()
                        if (cell != null) {
                            currentActions.onRelease(element, cell)
                        }
                        pressedRole = null
                    }
                }
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outer = min(size.width, size.height) / 2f * 0.98f
            val inner = outer * 0.37f
            val stroke = style.borderWidth.coerceAtLeast(1.25f)

            // Pista oscura para que los segmentos se distingan entre sí.
            drawCircle(color = colors.background.copy(alpha = 0.85f), radius = outer, center = Offset(cx, cy))

            data class Segment(val role: String, val start: Float)
            val segments = listOf(
                Segment(CellRole.UP, -135f),
                Segment(CellRole.RIGHT, -45f),
                Segment(CellRole.DOWN, 45f),
                Segment(CellRole.LEFT, 135f)
            )
            segments.forEach { segment ->
                val active = pressedRole == segment.role
                val fill = if (active) accent.copy(alpha = 0.30f) else baseColor
                drawPath(
                    path = wedgePath(cx, cy, inner, outer * 0.985f, segment.start, 90f),
                    color = fill
                )
                drawPath(
                    path = wedgePath(cx, cy, inner, outer * 0.985f, segment.start, 90f),
                    color = if (active) accent else borderColor,
                    style = Stroke(width = stroke)
                )
            }

            // Separadores entre segmentos.
            listOf(-135f, -45f, 45f, 135f).forEach { angle ->
                val rad = Math.toRadians(angle.toDouble())
                drawLine(
                    color = borderColor,
                    start = Offset(cx + inner * cos(rad).toFloat(), cy + inner * sin(rad).toFloat()),
                    end = Offset(cx + outer * cos(rad).toFloat(), cy + outer * sin(rad).toFloat()),
                    strokeWidth = stroke
                )
            }

            val okActive = pressedRole == CellRole.OK
            drawCircle(
                color = if (okActive) accent.copy(alpha = 0.35f) else baseColor,
                radius = inner,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = if (okActive) accent else borderColor,
                radius = inner,
                center = Offset(cx, cy),
                style = Stroke(width = stroke)
            )
        }

        val iconSize = (element.style.iconSize * (diameter.value / 220f)).coerceIn(14f, 40f).sp
        val iconColor = style.iconColor.toComposeColor()

        DPadIcon(
            cell = up,
            label = "Arriba",
            x = 0f,
            y = -0.30f,
            diameterDp = diameter,
            iconSize = iconSize,
            tint = iconColor,
            active = pressedRole == CellRole.UP
        )
        DPadIcon(
            cell = down,
            label = "Abajo",
            x = 0f,
            y = 0.30f,
            diameterDp = diameter,
            iconSize = iconSize,
            tint = iconColor,
            active = pressedRole == CellRole.DOWN
        )
        DPadIcon(
            cell = left,
            label = "Izquierda",
            x = -0.30f,
            y = 0f,
            diameterDp = diameter,
            iconSize = iconSize,
            tint = iconColor,
            active = pressedRole == CellRole.LEFT
        )
        DPadIcon(
            cell = right,
            label = "Derecha",
            x = 0.30f,
            y = 0f,
            diameterDp = diameter,
            iconSize = iconSize,
            tint = iconColor,
            active = pressedRole == CellRole.RIGHT
        )
        DPadIcon(
            cell = ok,
            label = ok?.label ?: "OK",
            x = 0f,
            y = 0f,
            diameterDp = diameter,
            iconSize = iconSize,
            tint = if (ok != null) accent else iconColor,
            active = pressedRole == CellRole.OK,
            forceLabel = ok?.label.orEmpty()
        )
    }
}

@Composable
private fun DPadIcon(
    cell: RemoteCell?,
    label: String,
    x: Float,
    y: Float,
    diameterDp: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.TextUnit,
    tint: Color,
    active: Boolean,
    forceLabel: String = ""
) {
    if (cell == null) return
    Box(
        modifier = Modifier
            .offset(x = diameterDp * x, y = diameterDp * y)
            .size(diameterDp * 0.22f),
        contentAlignment = Alignment.Center
    ) {
        val text = forceLabel.ifBlank { cell.label }
        if (cell.icon.isNotBlank()) {
            SymbolIcon(
                name = cell.icon,
                color = if (active) tint else tint.copy(alpha = 0.9f),
                size = iconSize,
                fallbackText = text.ifBlank { label }
            )
        } else {
            Text(
                text = text.ifBlank { label.take(1) },
                color = tint,
                fontSize = (iconSize.value * 0.62f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun Numpad(
    element: RemoteElement,
    actions: ElementActions,
    modifier: Modifier,
    interactive: Boolean
) {
    val rows = element.cells.chunked(3)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        rows.forEach { rowCells ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                rowCells.forEach { cell ->
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        IrButton(
                            style = element.style,
                            label = cell.label,
                            icon = cell.icon,
                            enabled = interactive,
                            modifier = Modifier.fillMaxSize(),
                            onPress = { actions.onPress(element, cell) },
                            onRelease = { actions.onRelease(element, cell) }
                        )
                        CellStatusBadge(cell, Modifier.align(Alignment.TopEnd))
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaRow(
    element: RemoteElement,
    actions: ElementActions,
    modifier: Modifier,
    interactive: Boolean
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        element.cells.forEach { cell ->
            Box(Modifier.weight(1f).fillMaxSize()) {
                IrButton(
                    style = element.style,
                    label = "",
                    icon = cell.icon,
                    enabled = interactive,
                    modifier = Modifier.fillMaxSize(),
                    onPress = { actions.onPress(element, cell) },
                    onRelease = { actions.onRelease(element, cell) }
                )
                CellStatusBadge(cell, Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

/**
 * Indicador discreto del estado del comando:
 *  - Ámbar: pendiente de verificar.
 *  - Gris: sin probar.
 *  - Rojo: descartado.
 *  - Sin punto: confirmado.
 */
@Composable
fun CellStatusBadge(cell: RemoteCell, modifier: Modifier = Modifier) {
    val state = cell.command.state
    val color = when {
        cell.command.isEmpty -> Color(0xFF8A8F99)
        state == com.dilson.remoteir.domain.model.VerificationState.CONFIRMED -> Color.Transparent
        state == com.dilson.remoteir.domain.model.VerificationState.PENDING -> Color(0xFFFFC107)
        state == com.dilson.remoteir.domain.model.VerificationState.DISCARDED -> Color(0xFFFF5A5F)
        else -> Color(0xFF8A8F99)
    }
    if (color == Color.Transparent) return
    Box(
        modifier = modifier
            .padding(5.dp)
            .size(5.dp)
            .clip(RoundedCornerShape(50))
            .then(Modifier)
    ) {
        Canvas(Modifier.fillMaxSize()) { drawCircle(color = color) }
    }
}

/** Construye el camino de un segmento circular (anillo). */
internal fun wedgePath(
    cx: Float,
    cy: Float,
    inner: Float,
    outer: Float,
    startAngle: Float,
    sweepAngle: Float
): Path {
    val path = Path()
    val outerRect = Rect(cx - outer, cy - outer, cx + outer, cy + outer)
    path.arcTo(outerRect, startAngle, sweepAngle, forceMoveTo = true)

    val endRad = Math.toRadians((startAngle + sweepAngle).toDouble())
    val outerEnd = Offset(
        cx + outer * cos(endRad).toFloat(),
        cy + outer * sin(endRad).toFloat()
    )
    val innerEnd = Offset(
        cx + inner * cos(endRad).toFloat(),
        cy + inner * sin(endRad).toFloat()
    )
    path.lineTo(innerEnd.x, innerEnd.y)

    val innerRect = Rect(cx - inner, cy - inner, cx + inner, cy + inner)
    path.arcTo(innerRect, startAngle + sweepAngle, -sweepAngle, forceMoveTo = false)
    path.close()
    return path
}
