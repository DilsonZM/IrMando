package com.dilson.remoteir.ui.remote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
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

/** Repetición mantenida: solo para controles que la declaran. */
private fun holdDelay(element: RemoteElement): Long =
    if (element.repeatOnHold || element.type == ElementType.ROCKER_V) 350L else 0L

/** Callbacks de interacción de un control. */
data class ElementActions(
    val onPress: (RemoteElement, RemoteCell) -> Unit,
    val onRelease: (RemoteElement, RemoteCell) -> Unit,
    val onLongPress: ((RemoteElement, RemoteCell) -> Unit)? = null,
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
    interactive: Boolean = true,
    elementSize: DpSize? = null
) {
    if (element.hidden) return
    val style = element.style
    when (element.type) {
        ElementType.BUTTON -> SingleButton(element, style, actions, modifier, interactive, elementSize)
        ElementType.BUTTON_ROW -> ButtonRow(element, actions, modifier, interactive, elementSize)
        ElementType.ROCKER_V -> Rocker(element, actions, modifier, interactive, true, elementSize)
        ElementType.ROCKER_H -> Rocker(element, actions, modifier, interactive, false, elementSize)
        ElementType.DPAD -> DPad(element, actions, modifier, interactive, elementSize)
        ElementType.NUMPAD -> Numpad(element, actions, modifier, interactive, elementSize)
        ElementType.MEDIA_ROW -> MediaRow(element, actions, modifier, interactive, elementSize)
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
    interactive: Boolean,
    size: DpSize?
) {
    val cell = element.primaryCell ?: RemoteCell()
    val cellStyle = cell.styleOverride ?: style
    Box(modifier) {
        IrButton(
            style = cellStyle,
            label = cell.label.ifBlank { element.label },
            icon = cell.icon,
            enabled = true,
            inputEnabled = interactive,
            selected = cellStyle.accent,
            modifier = Modifier.fillMaxSize(),
            availableHeight = size?.height,
            availableSize = size,
            holdDelayMs = holdDelay(element),
            onPress = { actions.onPress(element, cell) },
            onRelease = { actions.onRelease(element, cell) },
            onLongPress = actions.onLongPress?.let { { it(element, cell) } }
        )
    }
}

@Composable
private fun ButtonRow(
    element: RemoteElement,
    actions: ElementActions,
    modifier: Modifier,
    interactive: Boolean,
    size: DpSize?
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        element.cells.forEach { cell ->
            Box(Modifier.weight(1f).fillMaxSize()) {
                IrButton(
                    style = element.style,
                    label = cell.label,
                    icon = cell.icon,
                    enabled = true,
                    inputEnabled = interactive,
                    modifier = Modifier.fillMaxSize(),
                    availableHeight = size?.height,
                    holdDelayMs = holdDelay(element),
                    onPress = { actions.onPress(element, cell) },
                    onRelease = { actions.onRelease(element, cell) },
                    onLongPress = actions.onLongPress?.let { { it(element, cell) } }
                )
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
    vertical: Boolean,
    size: DpSize?
) {
    val cellHeight = if (size != null) size.height * 0.42f else null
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
                        enabled = true,
                        inputEnabled = interactive,
                        modifier = Modifier.fillMaxSize(),
                        availableHeight = cellHeight,
                        holdDelayMs = holdDelay(element),
                        onPress = { actions.onPress(element, plus) },
                        onRelease = { actions.onRelease(element, plus) },
                        onLongPress = actions.onLongPress?.let { { it(element, plus) } }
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
                        enabled = true,
                        inputEnabled = interactive,
                        modifier = Modifier.fillMaxSize(),
                        availableHeight = cellHeight,
                        holdDelayMs = holdDelay(element),
                        onPress = { actions.onPress(element, minus) },
                        onRelease = { actions.onRelease(element, minus) },
                        onLongPress = actions.onLongPress?.let { { it(element, minus) } }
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
                        enabled = true,
                        inputEnabled = interactive,
                        modifier = Modifier.fillMaxSize(),
                        availableHeight = cellHeight,
                        holdDelayMs = holdDelay(element),
                        onPress = { actions.onPress(element, minus) },
                        onRelease = { actions.onRelease(element, minus) },
                        onLongPress = actions.onLongPress?.let { { it(element, minus) } }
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
                        enabled = true,
                        inputEnabled = interactive,
                        modifier = Modifier.fillMaxSize(),
                        availableHeight = cellHeight,
                        holdDelayMs = holdDelay(element),
                        onPress = { actions.onPress(element, plus) },
                        onRelease = { actions.onRelease(element, plus) },
                        onLongPress = actions.onLongPress?.let { { it(element, plus) } }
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
    interactive: Boolean,
    boxSize: DpSize?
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
        val diameter = boxSize?.let { if (it.width < it.height) it.width else it.height }
            ?: (if (maxWidth < maxHeight) maxWidth else maxHeight)

        Spacer(
            modifier = Modifier
                .size(diameter)
                .drawWithCache {
                    // Los trazados de la cruceta se calculan una sola vez por
                    // tamaño; dibujar solo actualiza la capa.
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outer = min(size.width, size.height) / 2f * 0.98f
                    val inner = outer * 0.37f
                    val strokeWidth = style.borderWidth.coerceAtLeast(1.25f)

                    data class Segment(val role: String, val start: Float)
                    val segments = listOf(
                        Segment(CellRole.UP, -135f),
                        Segment(CellRole.RIGHT, -45f),
                        Segment(CellRole.DOWN, 45f),
                        Segment(CellRole.LEFT, 135f)
                    )
                    val paths = segments.associate { segment ->
                        segment.role to wedgePath(cx, cy, inner, outer * 0.985f, segment.start, 90f)
                    }
                    val separators = listOf(-135f, -45f, 45f, 135f).map { angle ->
                        val rad = Math.toRadians(angle.toDouble())
                        Offset(
                            cx + inner * cos(rad).toFloat(),
                            cy + inner * sin(rad).toFloat()
                        ) to Offset(
                            cx + outer * cos(rad).toFloat(),
                            cy + outer * sin(rad).toFloat()
                        )
                    }

                    onDrawBehind {
                        // Lecturas de estado dentro del bloque de dibujo: pulsar
                        // la cruceta no provoca recomposición.
                        val activeRole = pressedRole
                        val trackColor = colors.background.copy(alpha = 0.85f)

                        drawCircle(color = trackColor, radius = outer, center = Offset(cx, cy))

                        segments.forEach { segment ->
                            val active = activeRole == segment.role
                            val path = paths.getValue(segment.role)
                            drawPath(path, color = if (active) accent.copy(alpha = 0.30f) else baseColor)
                            drawPath(
                                path = path,
                                color = if (active) accent else borderColor,
                                style = Stroke(width = strokeWidth)
                            )
                        }

                        separators.forEach { (start, end) ->
                            drawLine(
                                color = borderColor,
                                start = start,
                                end = end,
                                strokeWidth = strokeWidth
                            )
                        }

                        val okActive = activeRole == CellRole.OK
                        drawCircle(
                            color = if (okActive) accent.copy(alpha = 0.35f) else baseColor,
                            radius = inner,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = if (okActive) accent else borderColor,
                            radius = inner,
                            center = Offset(cx, cy),
                            style = Stroke(width = strokeWidth)
                        )
                    }
                }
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
                                var angle = Math.toDegrees(
                                    atan2(dy.toDouble(), dx.toDouble())
                                ).toFloat()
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
        )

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
    interactive: Boolean,
    size: DpSize?
) {
    val cellHeight = if (size != null) size.height / 4f else null
    val cellWidth = if (size != null) size.width / 3f else null
    val cellSize = if (cellWidth != null && cellHeight != null) {
        DpSize(cellWidth, cellHeight)
    } else {
        null
    }
    val rows = element.cells.chunked(3)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        rows.forEach { rowCells ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                rowCells.forEach { cell ->
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        IrButton(
                            style = cell.styleOverride ?: element.style,
                            label = cell.label,
                            icon = cell.icon,
                            enabled = true,
                        inputEnabled = interactive,
                            modifier = Modifier.fillMaxSize(),
                            availableHeight = cellHeight,
                            availableSize = cellSize,
                            holdDelayMs = holdDelay(element),
                            onPress = { actions.onPress(element, cell) },
                            onRelease = { actions.onRelease(element, cell) },
                            onLongPress = actions.onLongPress?.let { { it(element, cell) } }
                        )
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
    interactive: Boolean,
    size: DpSize?
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        element.cells.forEach { cell ->
            val isPrimary = cell.role == CellRole.PLAY
            val cellStyle = cell.styleOverride ?: when {
                isPrimary -> element.style.copy(
                    shape = ButtonShape.CIRCLE,
                    accent = true,
                    backgroundColor = 0xFF14343A
                )
                else -> element.style.copy(shape = ButtonShape.CIRCLE)
            }
            Box(
                Modifier
                    .weight(if (isPrimary) 1.3f else 1f)
                    .fillMaxSize()
            ) {
                IrButton(
                    style = cellStyle,
                    label = "",
                    icon = cell.icon,
                    enabled = true,
                    inputEnabled = interactive,
                    modifier = Modifier.fillMaxSize(),
                    availableHeight = size?.height,
                    availableSize = size?.let { DpSize(it.width / 6.3f, it.height) },
                    holdDelayMs = holdDelay(element),
                    onPress = { actions.onPress(element, cell) },
                    onRelease = { actions.onRelease(element, cell) },
                    onLongPress = actions.onLongPress?.let { { it(element, cell) } }
                )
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
