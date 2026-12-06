package com.dilson.remoteir.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dilson.remoteir.core.ir.IrSignal
import com.dilson.remoteir.core.ir.NecBitOrder
import com.dilson.remoteir.core.ir.NecEncoder
import com.dilson.remoteir.core.ir.NecCode
import com.dilson.remoteir.core.ir.RawEncoder
import com.dilson.remoteir.domain.model.CommandSpec
import com.dilson.remoteir.domain.model.IrProtocol
import com.dilson.remoteir.domain.model.VerificationState
import com.dilson.remoteir.ui.theme.LocalDilColors

/**
 * Editor del código infrarrojo de un botón.
 *
 * Todos los campos compatibles se mantienen sincronizados: escribir el byte de
 * comando recalcula complemento y trama completa con la cabecera del perfil;
 * pegar una trama completa actualiza cabecera, comando y complemento.
 *
 * La única transmisión permitida desde el editor es la acción explícita
 * "Probar señal".
 */
@Composable
fun IrCodeEditor(
    command: CommandSpec,
    defaultHeader: Int,
    onCommandChange: (CommandSpec) -> Unit,
    onTestSignal: (CommandSpec) -> Unit
) {
    val colors = LocalDilColors.current
    val clipboard = LocalClipboardManager.current

    val parsedFrame = remember(command.hex) {
        NecCode.parseFrame(command.hex).getOrNull()
    }
    var headerText by remember(command.hex) {
        mutableStateOf(
            if (parsedFrame != null) NecCode.toHex(NecCode.headerOf(parsedFrame).toLong())
                .takeLast(4)
            else NecCode.byteToHex((defaultHeader ushr 8) and 0xFF) +
                NecCode.byteToHex(defaultHeader and 0xFF)
        )
    }
    var frequencyText by remember(command.frequency) {
        mutableStateOf(command.frequency.toString())
    }
    var message by remember { mutableStateOf<String?>(null) }
    val necEncoder = remember { NecEncoder() }

    val header = headerText.toIntOrNull(16) ?: defaultHeader
    val commandByte = parsedFrame?.let { NecCode.commandOf(it) }
    val complement = commandByte?.let { NecCode.complementByte(it) }
    val decimal = parsedFrame?.let { NecCode.toUnsignedDecimal(it) }

    fun commit(value: Long, frequency: Int = frequencyText.toIntOrNull() ?: command.frequency) {
        onCommandChange(
            command.copy(
                protocol = IrProtocol.NEC,
                hex = NecCode.toHex(value),
                frequency = frequency.coerceIn(30_000, 60_000),
                state = command.state
            )
        )
    }

    /**
     * Acepta cualquier formato pegado:
     *  - Trama NEC: 807F12ED · 0x807F12ED · 80 7F 12 ED · 12 · decimal.
     *  - Captura RAW: "8892 4446 572 1638 572 ..." (microsegundos).
     * Si el texto parece RAW se cambia el protocolo y se guarda tal cual.
     */
    fun applyCode(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            message = null
            return
        }
        if (looksLikeRaw(trimmed)) {
            message = "Interpretado como datos RAW"
            onCommandChange(
                command.copy(
                    protocol = IrProtocol.RAW,
                    rawPattern = normalizeRaw(trimmed)
                )
            )
            return
        }
        // Al escribir una trama NEC se abandona el modo RAW.
        if (command.protocol == IrProtocol.RAW && !looksLikeRaw(trimmed)) {
            onCommandChange(command.copy(protocol = IrProtocol.NEC))
        }
        val parsed = NecCode.parseFrame(trimmed, header).getOrNull()
        if (parsed == null) {
            message = "Código no válido"
            return
        }
        headerText = NecCode.toHex(NecCode.headerOf(parsed).toLong()).takeLast(4)
        message = null
        commit(parsed)
    }

    fun applyCommandByte(text: String) {
        val cleaned = text.filter { it.isLetterOrDigit() }.take(3)
        val byte = NecCode.parseCommandByte(cleaned).getOrNull() ?: return
        message = null
        commit(NecCode.buildFrame(header, byte))
    }

    /**
     * Convierte la trama NEC actual en su captura RAW equivalente.
     *
     * Usa el codificador NEC real (9000/4500, 560/560 y 560/1690 µs), así que
     * el RAW generado es exactamente la señal que ya se transmitía: el radio
     * recibe los mismos pulsos. No es una aproximación.
     */
    fun necToRaw() {
        val frame = NecCode.parseFrame(command.hex, header).getOrNull()
        if (frame == null) {
            message = "No hay un código NEC válido que convertir"
            return
        }
        val pattern = necEncoder.encode(
            IrSignal.Nec(
                value = frame,
                frequency = frequencyText.toIntOrNull() ?: command.frequency,
                bitOrder = command.bitOrder
            )
        )
        onCommandChange(
            command.copy(
                protocol = IrProtocol.RAW,
                rawPattern = RawEncoder.toText(pattern),
                hex = NecCode.toHex(frame)
            )
        )
        message = "Convertido a RAW (${pattern.size} valores). El código NEC se conserva."
    }

    /**
     * Intenta recuperar la trama NEC desde el RAW actual.
     * Solo funciona si el RAW decodifica como NEC de 32 bits; si no, avisa.
     */
    fun rawToNec() {
        val decoded = RawEncoder.decodeNecMsbFirst(command.rawPattern)
            ?: RawEncoder.decodeNecLsbFirst(command.rawPattern)
        if (decoded == null) {
            message = "Este RAW no corresponde a una trama NEC de 32 bits"
            return
        }
        onCommandChange(
            command.copy(
                protocol = IrProtocol.NEC,
                hex = NecCode.toHex(decoded),
                bitOrder = if (RawEncoder.decodeNecMsbFirst(command.rawPattern) != null) {
                    NecBitOrder.MSB_FIRST
                } else {
                    NecBitOrder.LSB_FIRST
                }
            )
        )
        headerText = NecCode.toHex(NecCode.headerOf(decoded).toLong()).takeLast(4)
        message = "Interpretado como NEC ${NecCode.toHex(decoded)}"
    }

    Column(Modifier.fillMaxWidth()) {

        // ---------- Trama principal ----------
        Text(
            "Código infrarrojo",
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))

        val isRaw = command.protocol == IrProtocol.RAW

        // Selector de tipo de señal, siempre visible antes de nada.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SegmentButton(
                label = "NEC (32 bits)",
                selected = !isRaw,
                modifier = Modifier.weight(1f)
            ) {
                onCommandChange(command.copy(protocol = IrProtocol.NEC))
                message = null
            }
            SegmentButton(
                label = "RAW (microsegundos)",
                selected = isRaw,
                modifier = Modifier.weight(1f)
            ) {
                onCommandChange(command.copy(protocol = IrProtocol.RAW))
                message = "Pega o escribe la lista de tiempos"
            }
        }
        Text(
            if (isRaw) {
                "Se envía la lista de tiempos tal cual llegó del mando original."
            } else {
                "Se calcula la señal a partir del código hexadecimal."
            },
            color = colors.textSecondary,
            fontSize = 9.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
        )

        OutlinedTextField(
            value = if (isRaw) command.rawPattern else command.hex,
            onValueChange = { applyCode(it) },
            singleLine = !isRaw,
            maxLines = if (isRaw) 4 else 1,
            textStyle = androidx.compose.ui.text.TextStyle(
                fontSize = if (isRaw) 12.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = if (isRaw) 0.sp else 2.sp
            ),
            label = {
                Text(
                    if (isRaw) "Datos RAW (microsegundos)" else "Hexadecimal (32 bits)",
                    fontSize = 10.sp
                )
            },
            placeholder = {
                Text("807F12ED  ó  pega  8892 4446 572 …", fontSize = 13.sp)
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "Pega directamente un código NEC o una captura RAW completa.",
            color = colors.textSecondary,
            fontSize = 9.sp,
            modifier = Modifier.padding(top = 3.dp)
        )

        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniAction("Copiar") {
                clipboard.setText(
                    AnnotatedString(if (isRaw) command.rawPattern else command.hex)
                )
                message = "Código copiado"
            }
            MiniAction("Pegar") {
                val text = clipboard.getText()?.text
                if (text.isNullOrBlank()) {
                    message = "Portapapeles vacío"
                } else {
                    applyCode(text)
                }
            }
            MiniAction("Probar señal", accent = true) {
                val spec = command.copy(
                    frequency = frequencyText.toIntOrNull() ?: command.frequency
                )
                if (spec.toSignal() == null) {
                    message = "La señal no es válida"
                } else {
                    onTestSignal(spec)
                    message = "Señal enviada"
                }
            }
        }

        // Conversión entre formatos: ambos sentidos son posibles porque la
        // señal NEC es determinista y se puede codificar en microsegundos.
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isRaw) {
                MiniAction("Convertir NEC → RAW", partial = true) { necToRaw() }
            } else {
                MiniAction("Interpretar RAW → NEC", partial = true) { rawToNec() }
            }
        }

        message?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, color = colors.accent, fontSize = 10.sp)
        }

        Spacer(Modifier.height(12.dp))
        Text(
            "Acepta 807F12ED · 0x807F12ED · 80 7F 12 ED · 12",
            color = colors.textSecondary,
            fontSize = 9.sp
        )

        // ---------- Campos sincronizados (solo NEC) ----------
        if (!isRaw) {
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallField("Cabecera", headerText, Modifier.weight(1f)) { text ->
                headerText = text.filter { it.isLetterOrDigit() }.uppercase().take(4)
                val newHeader = headerText.toIntOrNull(16)
                if (newHeader != null && commandByte != null) {
                    commit(NecCode.buildFrame(newHeader, commandByte))
                }
            }
            SmallField("Comando", commandByte?.let(NecCode::byteToHex) ?: "", Modifier.weight(1f)) {
                applyCommandByte(it)
            }
            SmallField("Complemento", complement?.let(NecCode::byteToHex) ?: "", Modifier.weight(1f)) {}
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallField("Frecuencia (Hz)", frequencyText, Modifier.weight(1f), KeyboardType.Number) { text ->
                frequencyText = text.filter { it.isDigit() }.take(5)
                val parsed = frequencyText.toIntOrNull()
                if (parsed != null && parsed in 30_000..60_000 && parsedFrame != null) {
                    commit(parsedFrame, parsed)
                }
            }
            SmallField("Decimal", decimal?.toString() ?: "", Modifier.weight(1.4f)) {}
        }

        Spacer(Modifier.height(10.dp))
        Text("Orden de bits", color = colors.textSecondary, fontSize = 10.sp)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToggleChip(
                "MSB-first",
                command.bitOrder == NecBitOrder.MSB_FIRST,
                Modifier.weight(1f)
            ) { onCommandChange(command.copy(bitOrder = NecBitOrder.MSB_FIRST)) }
            ToggleChip(
                "LSB-first",
                command.bitOrder == NecBitOrder.LSB_FIRST,
                Modifier.weight(1f)
            ) { onCommandChange(command.copy(bitOrder = NecBitOrder.LSB_FIRST)) }
        }
        Text(
            "El perfil Soundstream usa MSB-first: es el orden que ya funciona en el radio.",
            color = colors.textSecondary,
            fontSize = 9.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
        }

        // ---------- Repeticiones ----------
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Repeticiones por pulsación", color = colors.textSecondary, fontSize = 10.sp)
            Text("${command.repeats}", color = colors.textPrimary, fontSize = 10.sp)
        }
        Slider(
            value = command.repeats.toFloat().coerceIn(1f, 10f),
            onValueChange = { onCommandChange(command.copy(repeats = it.toInt())) },
            valueRange = 1f..10f,
            steps = 8
        )

        // ---------- Estado ----------
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            VerificationState.entries.forEach { state ->
                ToggleChip(
                    state.label,
                    command.state == state,
                    Modifier.weight(1f)
                ) { onCommandChange(command.copy(state = state)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Solo marca «Confirmado» cuando el radio haya reaccionado físicamente.",
            color = colors.textSecondary,
            fontSize = 9.sp
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SmallField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Ascii,
    onChange: (String) -> Unit
) {
    val colors = LocalDilColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 9.sp) },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(
            fontSize = 13.sp,
            color = colors.textPrimary,
            fontFamily = FontFamily.Monospace
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier
    )
}

/** Selector de dos opciones con estado claro (NEC / RAW). */
@Composable
private fun SegmentButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalDilColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.accent.copy(alpha = 0.18f) else colors.button)
            .border(1.5.dp, if (selected) colors.accent else colors.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) colors.accent else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun MiniAction(
    text: String,
    accent: Boolean = false,
    /** Estilo secundario con borde de acento, para acciones destacadas. */
    partial: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalDilColors.current
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    accent -> colors.accent
                    partial -> colors.accent.copy(alpha = 0.15f)
                    else -> colors.button
                }
            )
            .then(
                if (partial) {
                    Modifier.border(
                        1.dp,
                        colors.accent.copy(alpha = 0.7f),
                        RoundedCornerShape(10.dp)
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text,
            color = when {
                accent -> Color(0xFF00201D)
                partial -> colors.accent
                else -> colors.textPrimary
            },
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
internal fun ToggleChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalDilColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) colors.accent.copy(alpha = 0.18f) else colors.button)
            .border(1.dp, if (selected) colors.accent else colors.border, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (selected) colors.accent else colors.textSecondary,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** Convierte el comando a señal, respetando el protocolo elegido. */
internal fun CommandSpec.previewSignal(): IrSignal? = toSignal()

/**
 * Detecta si un texto pegado es una captura RAW.
 *
 * Criterio: al menos 8 valores numéricos y la mayoría en el rango típico de
 * microsegundos NEC (300–12000). Así "80 7F 12 ED" sigue siendo NEC y
 * "8892 4446 572 1638 …" se reconoce como RAW.
 */
internal fun looksLikeRaw(text: String): Boolean {
    val tokens = text.trim()
        .split(' ', ',', ';', '\n', '\t', '|')
        .filter { it.isNotBlank() }
    if (tokens.size < 8) return false
    val values = tokens.mapNotNull { it.trim().toIntOrNull() }
    if (values.size != tokens.size) return false
    val plausible = values.count { it in 50..20_000 }
    return plausible >= tokens.size * 0.9 && plausible >= 8
}

/** Normaliza una captura RAW a la representación canónica separada por espacios. */
internal fun normalizeRaw(text: String): String = text.trim()
    .split(' ', ',', ';', '\n', '\t', '|')
    .filter { it.isNotBlank() }
    .joinToString(" ") { it.trim() }
