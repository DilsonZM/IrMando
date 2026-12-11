package com.dilson.remoteir.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dilson.remoteir.core.ir.NecBitOrder
import com.dilson.remoteir.core.ir.NecCode
import com.dilson.remoteir.domain.model.ButtonShape
import com.dilson.remoteir.domain.model.ButtonStyle
import com.dilson.remoteir.domain.model.CommandSpec
import com.dilson.remoteir.domain.model.ContentMode
import com.dilson.remoteir.domain.model.RemoteCell
import com.dilson.remoteir.domain.model.RemoteElement
import com.dilson.remoteir.domain.model.VerificationState
import com.dilson.remoteir.ui.icons.SymbolIcon
import com.dilson.remoteir.ui.theme.LocalDilColors
import com.dilson.remoteir.ui.theme.toComposeColor

/**
 * Editor de un botón.
 *
 * Una sola vista desplazable: las propiedades principales quedan visibles y las
 * avanzadas se despliegan bajo demanda. Sin pestañas internas.
 */
@Composable
fun ElementPropertiesSheet(
    element: RemoteElement,
    cellIndex: Int,
    onCellIndexChange: (Int) -> Unit,
    onChange: (RemoteElement) -> Unit,
    onPickIcon: (String) -> Unit,
    onTestSignal: (CommandSpec) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    initialTab: String? = null
) {
    val colors = LocalDilColors.current
    val safeIndex = cellIndex.coerceIn(0, (element.cells.size - 1).coerceAtLeast(0))
    val cell: RemoteCell? = element.cells.getOrNull(safeIndex)
    var advancedOpen by remember { mutableStateOf(initialTab == "avanzado") }
    var colorTarget by remember { mutableStateOf<String?>(null) }

    fun updateCell(transform: (RemoteCell) -> RemoteCell) {
        if (cell == null) return
        onChange(
            element.copy(
                cells = element.cells.map { if (it.id == cell.id) transform(it) else it }
            )
        )
    }

    fun updateStyle(transform: (ButtonStyle) -> ButtonStyle) {
        onChange(element.copy(style = transform(element.style)))
    }

    Column(
        Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
    ) {
        // ---------- Cabecera con vista previa ----------
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(78.dp, 58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.background)
                    .border(1.dp, colors.border, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                com.dilson.remoteir.ui.components.IrButton(
                    style = element.style,
                    label = cell?.label ?: element.label,
                    icon = cell?.icon.orEmpty(),
                    enabled = false,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    availableHeight = 50.dp,
                    availableSize = DpSize(74.dp, 54.dp),
                    onPress = {},
                    onRelease = {}
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    (cell?.label ?: element.label).ifBlank { "Botón" },
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    element.type.displayName,
                    color = colors.textSecondary,
                    fontSize = 10.sp
                )
            }
            SheetButton("Guardar", true, Modifier.width(96.dp), onSave)
        }

        // Selector de zona para componentes con varias celdas.
        if (element.cells.size > 1) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                element.cells.forEachIndexed { index, item ->
                    val active = index == safeIndex
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(8.dp))
                            .clickable { onCellIndexChange(index) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            item.label.ifBlank { item.role }.ifBlank { "#$index" },
                            color = if (active) colors.accent else colors.textSecondary,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }

        // ---------- Contenido único desplazable ----------
        Column(
            Modifier
                .fillMaxWidth()
                .height(430.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp, bottom = 16.dp)
        ) {
            // Texto que se dibuja en el botón.
            FieldLabel("Texto en el botón")
            OutlinedTextField(
                value = cell?.label ?: element.label,
                onValueChange = { value ->
                    // Un único onChange: actualizar celdas y luego reenviar el
                    // `element` original borraba lo escrito (datos obsoletos).
                    onChange(
                        element.copy(
                            label = value,
                            cells = element.cells.map {
                                if (it.id == cell?.id) it.copy(label = value) else it
                            }
                        )
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            // Descripción de la función: no se dibuja, sirve para saber qué es
            // el botón al exportar y para enlazarlo con la notificación.
            FieldLabel("Descripción de la función")
            OutlinedTextField(
                value = cell?.functionName.orEmpty(),
                onValueChange = { value ->
                    updateCell { it.copy(functionName = value) }
                },
                singleLine = true,
                placeholder = { Text("Ej.: Play / Pausa", fontSize = 12.sp) },
                supportingText = {
                    Text(
                        "No se muestra en el control. Sirve para identificar el botón al exportar.",
                        fontSize = 9.sp
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            FieldLabel("Icono")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.button)
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .clickable { onPickIcon(cell?.icon.orEmpty()) },
                    contentAlignment = Alignment.Center
                ) {
                    SymbolIcon(
                        name = cell?.icon.orEmpty(),
                        color = colors.accent,
                        size = 24.sp,
                        fallbackText = "?"
                    )
                }
                Spacer(Modifier.width(12.dp))
                SheetButton("Cambiar icono", false, Modifier.weight(1f)) {
                    onPickIcon(cell?.icon.orEmpty())
                }
            }

            Spacer(Modifier.height(12.dp))

            FieldLabel("Color de fondo")
            ColorRow(element.style.backgroundColor) { colorTarget = "bg" }
            FieldLabel("Color del icono")
            ColorRow(element.style.iconColor) { colorTarget = "icon" }
            FieldLabel("Color del texto")
            ColorRow(element.style.textColor) { colorTarget = "text" }
            FieldLabel("Color del borde")
            ColorRow(element.style.borderColor) { colorTarget = "border" }

            Spacer(Modifier.height(12.dp))

            FieldLabel("Forma")
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ButtonShape.entries.forEach { shape ->
                    val active = element.style.shape == shape
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(9.dp))
                            .clickable { updateStyle { it.copy(shape = shape) } }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            shapeLabel(shape),
                            color = if (active) colors.accent else colors.textSecondary,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            FieldLabel(
                "Tamaño (${(element.width * 100).toInt()}% × ${(element.height * 100).toInt()}%)"
            )
            Slider(
                value = element.width.coerceIn(0.04f, 1f),
                onValueChange = { w ->
                    val ratio = if (element.width > 0f) element.height / element.width else 1f
                    onChange(
                        element.copy(
                            width = w.coerceAtMost(1f - element.x),
                            height = (w * ratio).coerceAtMost(1f - element.y)
                        )
                    )
                },
                valueRange = 0.04f..1f,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            HorizontalDivider(color = colors.border)
            Spacer(Modifier.height(10.dp))
            IrCodeEditor(
                command = cell?.command ?: CommandSpec(),
                defaultHeader = NecCode.DEFAULT_HEADER,
                onCommandChange = { updated -> updateCell { it.copy(command = updated) } },
                onTestSignal = onTestSignal
            )

            HorizontalDivider(color = colors.border)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { advancedOpen = !advancedOpen }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SymbolIcon(
                    name = if (advancedOpen) "expand_less" else "expand_more",
                    color = colors.textSecondary,
                    size = 18.sp
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Opciones avanzadas",
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            AnimatedVisibility(visible = advancedOpen) {
                Column {
                    SliderField("Rotación", element.rotation, -180f, 180f) {
                        onChange(element.copy(rotation = it))
                    }
                    SliderField("Opacidad", element.style.opacity, 0.1f, 1f) {
                        updateStyle { s -> s.copy(opacity = it) }
                    }
                    SliderField("Grosor del borde", element.style.borderWidth, 0f, 6f) {
                        updateStyle { s -> s.copy(borderWidth = it) }
                    }
                    SliderField("Radio de esquinas", element.style.cornerRadius, 0f, 60f) {
                        updateStyle { s -> s.copy(cornerRadius = it) }
                    }
                    SliderField("Tamaño del icono", element.style.iconSize, 8f, 64f) {
                        updateStyle { s -> s.copy(iconSize = it) }
                    }
                    SliderField("Tamaño del texto", element.style.fontSize, 6f, 32f) {
                        updateStyle { s -> s.copy(fontSize = it) }
                    }
                    FieldLabel("Contenido")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            ContentMode.ICON_AND_TEXT to "Icono+Texto",
                            ContentMode.ICON_ONLY to "Solo icono",
                            ContentMode.TEXT_ONLY to "Solo texto"
                        ).forEach { (mode, label) ->
                            val active = element.style.contentMode == mode
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(9.dp))
                                    .clickable { updateStyle { s -> s.copy(contentMode = mode) } }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    label,
                                    color = if (active) colors.accent else colors.textSecondary,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SwitchLine("Repetición al mantener pulsado", element.repeatOnHold) {
                        onChange(element.copy(repeatOnHold = it))
                    }
                    SwitchLine("Vibración", element.hapticEnabled) {
                        onChange(element.copy(hapticEnabled = it))
                    }
                    SwitchLine("Oculto", element.hidden) {
                        onChange(element.copy(hidden = it))
                    }
                    SwitchLine("Bloqueado", element.locked) {
                        onChange(element.copy(locked = it))
                    }

                    FieldLabel("Acción en la notificación")
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.dilson.remoteir.domain.model.MediaRole.entries.forEach { role ->
                            val active = cell?.mediaRole == role
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(9.dp))
                                    .clickable { updateCell { it.copy(mediaRole = role) } }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    role.label,
                                    color = if (active) colors.accent else colors.textSecondary,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                    Text(
                        "Los botones con acción aparecen en la notificación de control.",
                        color = colors.textSecondary,
                        fontSize = 9.sp
                    )

                    FieldLabel("Estado de verificación")
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VerificationState.entries.forEach { state ->
                            val active = cell?.command?.state == state
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(9.dp))
                                    .clickable {
                                        updateCell { it.copy(command = it.command.copy(state = state)) }
                                    }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    state.label,
                                    color = if (active) colors.accent else colors.textSecondary,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }

                    FieldLabel("Orden de bits")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            NecBitOrder.MSB_FIRST to "MSB-first",
                            NecBitOrder.LSB_FIRST to "LSB-first"
                        ).forEach { (order, label) ->
                            val active = cell?.command?.bitOrder == order
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(9.dp))
                                    .clickable {
                                        updateCell { it.copy(command = it.command.copy(bitOrder = order)) }
                                    }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    label,
                                    color = if (active) colors.accent else colors.textSecondary,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        HorizontalDivider(color = colors.border)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SheetButton("Cancelar", false, Modifier.weight(1f), onCancel)
            SheetButton("Duplicar", false, Modifier.weight(1f), onDuplicate)
            SheetButton("Eliminar", false, Modifier.weight(1f), onDelete)
        }
    }

    colorTarget?.let { target ->
        val initial = when (target) {
            "bg" -> element.style.backgroundColor
            "icon" -> element.style.iconColor
            "text" -> element.style.textColor
            else -> element.style.borderColor
        }
        ColorPickerDialog(
            title = "Seleccionar color",
            initialColor = initial,
            onDismiss = { colorTarget = null },
            onConfirm = { picked ->
                updateStyle { style ->
                    when (target) {
                        "bg" -> style.copy(backgroundColor = picked)
                        "icon" -> style.copy(iconColor = picked)
                        "text" -> style.copy(textColor = picked)
                        else -> style.copy(borderColor = picked)
                    }
                }
                colorTarget = null
            }
        )
    }
}

// ---------------- Componentes auxiliares ----------------

@Composable
private fun FieldLabel(text: String) {
    val colors = LocalDilColors.current
    Text(
        text,
        color = colors.textSecondary,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(bottom = 5.dp, top = 2.dp)
    )
}

@Composable
private fun SliderField(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    onChange: (Float) -> Unit
) {
    val colors = LocalDilColors.current
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = colors.textSecondary, fontSize = 10.sp)
            Text(
                if (max > 10f) value.toInt().toString() else "%.2f".format(value),
                color = colors.textPrimary,
                fontSize = 10.sp
            )
        }
        Slider(
            value = value.coerceIn(min, max),
            onValueChange = onChange,
            valueRange = min..max
        )
    }
}

@Composable
private fun SwitchLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalDilColors.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = colors.textPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ColorRow(color: Long, onClick: () -> Unit) {
    val colors = LocalDilColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.button.copy(alpha = 0.5f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(30.dp, 24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(color.toComposeColor())
                .border(1.dp, colors.border, RoundedCornerShape(6.dp))
        )
        Spacer(Modifier.width(10.dp))
        Text(color.toHexString(), color = colors.textSecondary, fontSize = 11.sp)
    }
}

private fun shapeLabel(shape: ButtonShape): String = when (shape) {
    ButtonShape.CIRCLE -> "Círculo"
    ButtonShape.SQUARE -> "Cuadrado"
    ButtonShape.RECT -> "Rectángulo"
    ButtonShape.ROUNDED_RECT -> "Redondeado"
    ButtonShape.CAPSULE_H -> "Cápsula H"
    ButtonShape.CAPSULE_V -> "Cápsula V"
    ButtonShape.TRIANGLE -> "Triángulo"
    ButtonShape.DIAMOND -> "Rombo"
    ButtonShape.ARC_SEGMENT -> "Segmento"
    ButtonShape.ROCKER_V -> "Balancín V"
    ButtonShape.ROCKER_H -> "Balancín H"
    ButtonShape.TRANSPARENT -> "Transparente"
    ButtonShape.ICON_ONLY -> "Sin fondo"
}
