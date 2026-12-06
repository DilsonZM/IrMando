package com.dilson.remoteir.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dilson.remoteir.core.ir.NecBitOrder
import com.dilson.remoteir.core.ir.NecCode
import com.dilson.remoteir.domain.model.ButtonShape
import com.dilson.remoteir.domain.model.ButtonStyle
import com.dilson.remoteir.domain.model.ContentMode
import com.dilson.remoteir.domain.model.CommandSpec
import com.dilson.remoteir.domain.model.IrProtocol
import com.dilson.remoteir.domain.model.RemoteCell
import com.dilson.remoteir.domain.model.RemoteElement
import com.dilson.remoteir.domain.model.VerificationState
import com.dilson.remoteir.ui.components.ButtonContent
import com.dilson.remoteir.ui.theme.LocalDilColors
import com.dilson.remoteir.ui.theme.toComposeColor

private enum class PropTab(val label: String) {
    GENERAL("General"),
    IR("Código IR"),
    APPEARANCE("Apariencia"),
    ADVANCED("Avanzado")
}

/** Editor de propiedades de un elemento con vista previa en tiempo real. */
@Composable
fun ElementPropertiesSheet(
    element: RemoteElement,
    cellIndex: Int,
    initialTab: String? = null,
    onCellIndexChange: (Int) -> Unit,
    onChange: (RemoteElement) -> Unit,
    onPickIcon: (String) -> Unit,
    onTestSignal: (com.dilson.remoteir.domain.model.CommandSpec) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalDilColors.current
    var tab by remember(initialTab) {
        mutableStateOf(
            when (initialTab) {
                "ir" -> PropTab.IR
                "apariencia" -> PropTab.APPEARANCE
                "avanzado" -> PropTab.ADVANCED
                else -> PropTab.GENERAL
            }
        )
    }
    val cell = element.cells.getOrNull(cellIndex)

    Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(horizontal = 14.dp)) {
        // Vista previa en tiempo real
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(72.dp, 56.dp)) {
                com.dilson.remoteir.ui.components.IrButton(
                    style = element.style,
                    label = cell?.label ?: element.label,
                    icon = cell?.icon.orEmpty(),
                    enabled = false,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    onPress = {},
                    onRelease = {}
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    element.label.ifBlank { "Elemento" },
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    element.type.displayName + " · ${element.cells.size} zonas",
                    color = colors.textSecondary,
                    fontSize = 10.sp
                )
            }
            SheetButton("Guardar", true, Modifier.width(96.dp), onSave)
        }

        Spacer(Modifier.height(10.dp))
        if (element.cells.size > 1) {
            Text("Zona a editar", color = colors.textSecondary, fontSize = 10.sp)
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                element.cells.forEachIndexed { index, item ->
                    val active = index == cellIndex
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(8.dp))
                            .clickable { onCellIndexChange(index) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            item.role.ifBlank { "#$index" },
                            color = if (active) colors.accent else colors.textSecondary,
                            fontSize = 9.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            PropTab.entries.forEach { item ->
                val active = item == tab
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) colors.accent.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable { tab = item }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        item.label,
                        color = if (active) colors.accent else colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
        HorizontalDivider(color = colors.border)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 10.dp)
        ) {
            when (tab) {
                PropTab.GENERAL -> GeneralTab(element, cell, onChange, onPickIcon)
                PropTab.IR -> IrCodeEditor(
                    command = cell?.command ?: CommandSpec(),
                    defaultHeader = NecCode.DEFAULT_HEADER,
                    onCommandChange = { updated ->
                        if (cell != null) {
                            onChange(
                                element.copy(
                                    cells = element.cells.map {
                                        if (it.id == cell.id) it.copy(command = updated) else it
                                    }
                                )
                            )
                        }
                    },
                    onTestSignal = onTestSignal
                )
                PropTab.APPEARANCE -> AppearanceTab(element.style) { style ->
                    onChange(element.copy(style = style))
                }
                PropTab.ADVANCED -> Column {
                    DimensionsTab(element, onChange)
                    Spacer(Modifier.height(8.dp))
                    BehaviorTab(element, cell, onChange)
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        HorizontalDivider(color = colors.border)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetButton("Cancelar", false, Modifier.weight(1f), onCancel)
            SheetButton("Duplicar", false, Modifier.weight(1f), onDuplicate)
            SheetButton("Eliminar", false, Modifier.weight(1f), onDelete)
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun GeneralTab(
    element: RemoteElement,
    cell: RemoteCell?,
    onChange: (RemoteElement) -> Unit,
    onPickIcon: (String) -> Unit
) {
    val colors = LocalDilColors.current
    val accent = colors.accent

    FieldRow("Texto visible") {
        OutlinedTextField(
            value = cell?.label ?: element.label,
            onValueChange = { value ->
                val updatedCells = element.cells.map { c ->
                    if (c.id == cell?.id) c.copy(label = value) else c
                }
                onChange(element.copy(label = value, cells = updatedCells))
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    FieldRow("Nombre interno") {
        OutlinedTextField(
            value = element.label,
            onValueChange = { onChange(element.copy(label = it)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    FieldRow("Descripción") {
        OutlinedTextField(
            value = cell?.command?.notes.orEmpty(),
            onValueChange = { value ->
                val updatedCells = element.cells.map { c ->
                    if (c.id == cell?.id) c.copy(command = c.command.copy(notes = value)) else c
                }
                onChange(element.copy(cells = updatedCells))
            },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
    }

    FieldRow("Icono") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.button)
                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                    .clickable { onPickIcon(cell?.icon.orEmpty()) },
                contentAlignment = Alignment.Center
            ) {
                com.dilson.remoteir.ui.icons.SymbolIcon(
                    name = cell?.icon.orEmpty(),
                    color = accent,
                    size = 20.sp,
                    fallbackText = "?"
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                cell?.icon?.ifBlank { "sin icono" } ?: "—",
                color = colors.textSecondary,
                fontSize = 11.sp
            )
        }
    }

    FieldRow("Contenido") {
        ChoiceRow(
            options = listOf(
                ContentMode.ICON_AND_TEXT to "Icono+Texto",
                ContentMode.ICON_ONLY to "Solo icono",
                ContentMode.TEXT_ONLY to "Solo texto"
            ),
            selected = element.style.contentMode
        ) { mode -> onChange(element.copy(style = element.style.copy(contentMode = mode))) }
    }

    FieldRow("Estado") {
        Column {
            SwitchLine("Oculto", element.hidden) { onChange(element.copy(hidden = it)) }
            SwitchLine("Bloqueado", element.locked) { onChange(element.copy(locked = it)) }
        }
    }
}

@Composable
private fun AppearanceTab(style: ButtonStyle, onChange: (ButtonStyle) -> Unit) {
    val colors = LocalDilColors.current
    var editingColor by remember { mutableStateOf<String?>(null) }

    FieldRow("Forma") {
        ChoiceRow(
            options = ButtonShape.entries.map { it to shapeLabel(it) },
            selected = style.shape,
            scrollable = true
        ) { shape -> onChange(style.copy(shape = shape)) }
    }

    FieldRow("Color de fondo") {
        ColorRow(style.backgroundColor) { editingColor = "bg" }
    }
    FieldRow("Color del icono") {
        ColorRow(style.iconColor) { editingColor = "icon" }
    }
    FieldRow("Color del texto") {
        ColorRow(style.textColor) { editingColor = "text" }
    }
    FieldRow("Color del borde") {
        ColorRow(style.borderColor) { editingColor = "border" }
    }
    FieldRow("Degradado (opcional)") {
        val has = style.gradientEndColor != null
        Column {
            SwitchLine("Activar degradado", has) {
                onChange(style.copy(gradientEndColor = if (it) style.backgroundColor else null))
            }
            if (has) ColorRow(style.gradientEndColor ?: 0) { editingColor = "gradient" }
        }
    }

    SliderField("Grosor del borde", style.borderWidth, 0f, 6f) { onChange(style.copy(borderWidth = it)) }
    SliderField("Radio de esquinas", style.cornerRadius, 0f, 60f) { onChange(style.copy(cornerRadius = it)) }
    SliderField("Opacidad", style.opacity, 0.1f, 1f) { onChange(style.copy(opacity = it)) }
    SliderField("Elevación", style.elevation, 0f, 16f) { onChange(style.copy(elevation = it)) }
    SliderField("Tamaño del icono", style.iconSize, 8f, 64f) { onChange(style.copy(iconSize = it)) }
    SliderField("Tamaño de fuente", style.fontSize, 6f, 32f) { onChange(style.copy(fontSize = it)) }
    SliderField("Peso de fuente", style.fontWeight.toFloat(), 100f, 900f) {
        onChange(style.copy(fontWeight = (it / 100f).toInt() * 100))
    }

    editingColor?.let { key ->
        val initial = when (key) {
            "bg" -> style.backgroundColor
            "icon" -> style.iconColor
            "text" -> style.textColor
            "border" -> style.borderColor
            else -> style.gradientEndColor ?: style.backgroundColor
        }
        ColorPickerDialog(
            title = "Seleccionar color",
            initialColor = initial,
            onDismiss = { editingColor = null },
            onConfirm = { picked ->
                when (key) {
                    "bg" -> onChange(style.copy(backgroundColor = picked))
                    "icon" -> onChange(style.copy(iconColor = picked))
                    "text" -> onChange(style.copy(textColor = picked))
                    "border" -> onChange(style.copy(borderColor = picked))
                    else -> onChange(style.copy(gradientEndColor = picked))
                }
                editingColor = null
            }
        )
    }
}

@Composable
private fun DimensionsTab(element: RemoteElement, onChange: (RemoteElement) -> Unit) {
    SliderField("Posición X", element.x, 0f, 1f) {
        onChange(element.copy(x = it.coerceAtMost(1f - element.width)))
    }
    SliderField("Posición Y", element.y, 0f, 1f) {
        onChange(element.copy(y = it.coerceAtMost(1f - element.height)))
    }
    SliderField("Ancho", element.width, 0.04f, 1f) {
        onChange(element.copy(width = it.coerceAtMost(1f - element.x)))
    }
    SliderField("Alto", element.height, 0.04f, 1f) {
        onChange(element.copy(height = it.coerceAtMost(1f - element.y)))
    }
    SliderField("Rotación", element.rotation, -180f, 180f) { onChange(element.copy(rotation = it)) }

    val colors = LocalDilColors.current
    Text(
        "${(element.width * 100).toInt()}% × ${(element.height * 100).toInt()}%  ·  " +
            "X ${(element.x * 100).toInt()}%  Y ${(element.y * 100).toInt()}%",
        color = colors.textSecondary,
        fontSize = 10.sp,
        modifier = Modifier.padding(vertical = 6.dp)
    )
}

@Composable
private fun BehaviorTab(
    element: RemoteElement,
    cell: RemoteCell?,
    onChange: (RemoteElement) -> Unit
) {
    val colors = LocalDilColors.current
    val command = cell?.command

    SwitchLine("Repetición al mantener pulsado", element.repeatOnHold) {
        onChange(element.copy(repeatOnHold = it))
    }
    if (element.repeatOnHold) {
        SliderField("Intervalo de repetición", element.repeatIntervalMs.toFloat(), 60f, 400f) {
            onChange(element.copy(repeatIntervalMs = it.toLong()))
        }
    }
    SwitchLine("Vibración", element.hapticEnabled) { onChange(element.copy(hapticEnabled = it)) }
    SwitchLine("Sonido", element.soundEnabled) { onChange(element.copy(soundEnabled = it)) }

    HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
    Text("Código infrarrojo", color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))

    FieldRow("Protocolo") {
        ChoiceRow(
            options = listOf(IrProtocol.NEC to "NEC", IrProtocol.RAW to "RAW"),
            selected = command?.protocol ?: IrProtocol.NEC
        ) { protocol ->
            if (cell != null) {
                onChange(
                    element.copy(
                        cells = element.cells.map {
                            if (it.id == cell.id) it.copy(command = it.command.copy(protocol = protocol))
                            else it
                        }
                    )
                )
            }
        }
    }

    if (command?.protocol == IrProtocol.RAW) {
        FieldRow("Patrón RAW (µs)") {
            OutlinedTextField(
                value = command.rawPattern,
                onValueChange = { value ->
                    if (cell != null) {
                        onChange(
                            element.copy(
                                cells = element.cells.map {
                                    if (it.id == cell.id) it.copy(command = it.command.copy(rawPattern = value))
                                    else it
                                }
                            )
                        )
                    }
                },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }
    } else {
        FieldRow("Hexadecimal (32 bits)") {
            var text by remember(command?.hex) { mutableStateOf(command?.hex.orEmpty()) }
            OutlinedTextField(
                value = text,
                onValueChange = { value ->
                    text = value
                    val normalized = NecCode.parseFrame(value).getOrNull()?.let(NecCode::toHex)
                    if (cell != null && normalized != null) {
                        onChange(
                            element.copy(
                                cells = element.cells.map {
                                    if (it.id == cell.id) {
                                        it.copy(command = it.command.copy(hex = normalized))
                                    } else {
                                        it
                                    }
                                }
                            )
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                modifier = Modifier.fillMaxWidth()
            )
        }
        FieldRow("Byte de comando") {
            val cmd = command?.hex?.let { NecCode.parseFrame(it).getOrNull() }
                ?.let { NecCode.byteToHex(NecCode.commandOf(it)) }.orEmpty()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(cmd, color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(12.dp))
                if (cmd.isNotBlank()) {
                    val complement = NecCode.byteToHex(NecCode.complementByte(cmd.toInt(16)))
                    Text("complemento $complement", color = colors.textSecondary, fontSize = 10.sp)
                }
            }
        }
        FieldRow("Orden de bits") {
            ChoiceRow(
                options = listOf(
                    NecBitOrder.MSB_FIRST to "MSB-first",
                    NecBitOrder.LSB_FIRST to "LSB-first"
                ),
                selected = command?.bitOrder ?: NecBitOrder.MSB_FIRST
            ) { order ->
                if (cell != null) {
                    onChange(
                        element.copy(
                            cells = element.cells.map {
                                if (it.id == cell.id) it.copy(command = it.command.copy(bitOrder = order))
                                else it
                            }
                        )
                    )
                }
            }
        }
    }

    SliderField("Repeticiones por pulsación", (command?.repeats ?: 1).toFloat(), 1f, 10f) { value ->
        if (cell != null) {
            onChange(
                element.copy(
                    cells = element.cells.map {
                        if (it.id == cell.id) {
                            it.copy(command = it.command.copy(repeats = value.toInt()))
                        } else {
                            it
                        }
                    }
                )
            )
        }
    }

    FieldRow("Estado de verificación") {
        ChoiceRow(
            options = VerificationState.entries.map { it to it.label },
            selected = command?.state ?: VerificationState.UNTESTED,
            scrollable = true
        ) { state ->
            if (cell != null) {
                onChange(
                    element.copy(
                        cells = element.cells.map {
                            if (it.id == cell.id) it.copy(command = it.command.copy(state = state))
                            else it
                        }
                    )
                )
            }
        }
    }
}

// ---------------- Componentes auxiliares ----------------

@Composable
private fun FieldRow(label: String, content: @Composable () -> Unit) {
    val colors = LocalDilColors.current
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(label, color = colors.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        content()
    }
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
        Slider(value = value.coerceIn(min, max), onValueChange = onChange, valueRange = min..max)
    }
}

@Composable
private fun SwitchLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalDilColors.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = colors.textPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ColorRow(color: Long, onClick: () -> Unit) {
    val colors = LocalDilColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(38.dp, 30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(color.toComposeColor())
                .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
        )
        Spacer(Modifier.width(10.dp))
        Text(color.toHexString(), color = colors.textSecondary, fontSize = 11.sp)
    }
}

@Composable
private fun <T> ChoiceRow(
    options: List<Pair<T, String>>,
    selected: T,
    scrollable: Boolean = false,
    onSelect: (T) -> Unit
) {
    val colors = LocalDilColors.current
    val modifier = if (scrollable) {
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
    } else {
        Modifier.fillMaxWidth()
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            val active = value == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(9.dp))
                    .clickable { onSelect(value) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    label,
                    color = if (active) colors.accent else colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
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
