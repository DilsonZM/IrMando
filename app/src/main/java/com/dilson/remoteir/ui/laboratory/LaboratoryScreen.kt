package com.dilson.remoteir.ui.laboratory

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dilson.remoteir.AppContainer
import com.dilson.remoteir.core.ir.IrSignal
import com.dilson.remoteir.core.ir.NecBitOrder
import com.dilson.remoteir.core.ir.NecCode
import com.dilson.remoteir.core.ir.NecEncoder
import com.dilson.remoteir.data.entities.TestResultEntity
import com.dilson.remoteir.domain.model.ButtonStyle
import com.dilson.remoteir.domain.model.CellRole
import com.dilson.remoteir.domain.model.CommandSource
import com.dilson.remoteir.domain.model.CommandSpec
import com.dilson.remoteir.domain.model.ElementType
import com.dilson.remoteir.domain.model.RemoteCell
import com.dilson.remoteir.domain.model.RemoteElement
import com.dilson.remoteir.domain.model.RemoteProfile
import com.dilson.remoteir.domain.model.VerificationState
import com.dilson.remoteir.ui.icons.SymbolIcon
import com.dilson.remoteir.ui.theme.LocalDilColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Contexto del equipo donde se prueba el comando. */
enum class LabContext(val label: String) {
    GENERAL("General"),
    USB("USB"),
    BLUETOOTH("Bluetooth"),
    RADIO("Radio"),
    DVD("DVD"),
    HOME("Home"),
    CONFIG("Configuración"),
    FILES("Archivos")
}

private enum class LabFilter(val label: String) {
    ALL("Todos"),
    UNTESTED("Sin probar"),
    CONFIRMED("Confirmados"),
    DISCARDED("Descartados"),
    PENDING("Pendientes"),
    EVEN("Pares"),
    ODD("Impares")
}

/** Separación entre comandos de un lote, para que el equipo responda. */
private const val BATCH_GAP_MS = 700L

/** Bytes descartados históricamente por el propietario. */
private val HISTORICAL_DISCARDED = setOf(
    0x62, 0x72, 0xC2, 0xD2, 0xF2, 0x32, 0x38, 0x30, 0x90, 0xB0
)

@Composable
fun LaboratoryScreen(container: AppContainer, onClose: () -> Unit) {
    val colors = LocalDilColors.current
    val scope = rememberCoroutineScope()
    val encoder = remember { NecEncoder() }

    var profile by remember { mutableStateOf<RemoteProfile?>(null) }
    var results by remember { mutableStateOf<List<TestResultEntity>>(emptyList()) }

    var labContext by remember { mutableStateOf(LabContext.GENERAL) }
    var filter by remember { mutableStateOf(LabFilter.ALL) }
    var bitOrder by remember { mutableStateOf(NecBitOrder.MSB_FIRST) }
    var frequencyText by remember { mutableStateOf("38000") }
    var headerText by remember { mutableStateOf("807F") }
    var commandText by remember { mutableStateOf("12") }
    var hexText by remember { mutableStateOf("807F12ED") }
    var selectedByte by remember { mutableStateOf(0x12) }
    var autoAdvance by remember { mutableStateOf(false) }
    var showResultDialog by remember { mutableStateOf(false) }
    var lastFrame by remember { mutableStateOf<String?>(null) }
    var lastStatusMessage by remember { mutableStateOf<String?>(null) }

    // ---- Modo lote: probar 10 comandos y marcar cuál funcionó ----
    var batchOpen by remember { mutableStateOf(false) }
    var batchStart by remember { mutableStateOf(0x00) }
    var batchRunning by remember { mutableStateOf(false) }
    var batchIndex by remember { mutableStateOf(0) }
    var batchWorkingByte by remember { mutableStateOf<Int?>(null) }
    var batchClaimedAny by remember { mutableStateOf(false) }
    var batchNote by remember { mutableStateOf("") }
    var batchOpenByte by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        val profiles = container.remoteRepository.getAllProfiles()
        profile = profiles.firstOrNull { it.isDefault } ?: profiles.firstOrNull()
        val settings = container.settingsRepository.settings
        // El perfil activo se prioriza si está disponible.
        val activeId = settings.first().activeProfileId
        profile = profiles.firstOrNull { it.id == activeId } ?: profile
    }

    LaunchedEffect(profile?.id) {
        profile?.let { p ->
            container.remoteRepository.observeTestResults(p.id).collect { results = it }
        }
    }

    val header = headerText.toIntOrNull(16) ?: NecCode.DEFAULT_HEADER
    val commandByte = NecCode.parseCommandByte(commandText).getOrNull() ?: 0
    val frame = NecCode.parseFrame(hexText, header).getOrNull()
    val complement = NecCode.complementByte(commandByte)
    val decimal = frame?.let { NecCode.toUnsignedDecimal(it) }
    val frequency = frequencyText.toIntOrNull()?.takeIf { it in 30_000..60_000 } ?: 38_000
    val patternText = remember(frame, frequency, bitOrder) {
        frame?.let { value ->
            encoder.encode(IrSignal.Nec(value, frequency, bitOrder)).joinToString(" ")
        }
    }

    fun setByte(byte: Int) {
        selectedByte = byte
        commandText = NecCode.byteToHex(byte)
        hexText = NecCode.toHex(NecCode.buildFrame(header, byte))
    }

    fun applyHex(text: String) {
        hexText = text.filter { it.isLetterOrDigit() }.take(8).uppercase()
        val parsed = NecCode.parseFrame(hexText, header).getOrNull() ?: return
        selectedByte = NecCode.commandOf(parsed)
        commandText = NecCode.byteToHex(selectedByte)
    }

    fun statusOf(byte: Int): VerificationState {
        val key = NecCode.byteToHex(byte)
        val matches = results.filter { it.byteHex.equals(key, ignoreCase = true) }
        val contextual = matches.firstOrNull { it.context == labContext.name }
            ?: matches.firstOrNull { it.context == LabContext.GENERAL.name }
            ?: matches.firstOrNull()
        return when (contextual?.status) {
            "CONFIRMED" -> VerificationState.CONFIRMED
            "DISCARDED" -> VerificationState.DISCARDED
            "PENDING" -> VerificationState.PENDING
            "UNTESTED" -> VerificationState.UNTESTED
            else -> if (byte in HISTORICAL_DISCARDED) VerificationState.DISCARDED
            else VerificationState.UNTESTED
        }
    }

    fun transmit() {
        val value = NecCode.parseFrame(hexText, header).getOrNull()
        if (value == null) {
            lastStatusMessage = "Código no válido"
            return
        }
        scope.launch {
            val result = container.irManager.transmit(IrSignal.Nec(value, frequency, bitOrder))
            lastFrame = NecCode.toHex(value)
            lastStatusMessage = if (result.isSuccess) {
                "Transmisión aceptada por el teléfono"
            } else {
                result.exceptionOrNull()?.message ?: "Error de transmisión"
            }
            showResultDialog = true
        }
    }

    /**
     * Prueba automáticamente un lote de 10 bytes consecutivos.
     *
     * La app solo puede confirmar que el teléfono aceptó el envío; si el radio
     * reacciona lo decide el usuario. Por eso el lote se detiene, guarda el
     * resultado y pide marcar cuál de los 10 hizo efecto.
     */
    fun runBatch(start: Int) {
        if (batchRunning) return
        val safeStart = start.coerceIn(0, 246)
        batchStart = safeStart
        batchIndex = 0
        batchClaimedAny = false
        batchWorkingByte = null
        batchNote = ""
        batchRunning = true

        scope.launch {
            for (offset in 0 until 10) {
                val byte = (safeStart + offset).coerceAtMost(255)
                batchIndex = offset
                batchWorkingByte = byte
                val frame = NecCode.buildFrame(header, byte)
                container.irManager.transmit(
                    IrSignal.Nec(frame, frequency, bitOrder)
                )
                // Pausa para que el equipo pueda responder entre comandos.
                kotlinx.coroutines.delay(BATCH_GAP_MS)
            }
            batchWorkingByte = null
            batchRunning = false
        }
    }

    /** Guarda el byte elegido como el que funcionó en el lote. */
    fun confirmBatchWinner(byte: Int, functionName: String) {
        val p = profile ?: return
        val frame = NecCode.buildFrame(header, byte)
        scope.launch {
            container.remoteRepository.saveTestResult(
                profileId = p.id,
                byteHex = NecCode.byteToHex(byte),
                frameHex = NecCode.toHex(frame),
                context = labContext.name,
                status = VerificationState.CONFIRMED.name,
                functionName = functionName,
                notes = batchNote
            )
            // Los demás del lote quedan descartados: no produjeron reacción.
            for (offset in 0 until 10) {
                val other = (batchStart + offset).coerceAtMost(255)
                if (other == byte) continue
                container.remoteRepository.saveTestResult(
                    profileId = p.id,
                    byteHex = NecCode.byteToHex(other),
                    frameHex = NecCode.toHex(NecCode.buildFrame(header, other)),
                    context = labContext.name,
                    status = VerificationState.DISCARDED.name,
                    functionName = "",
                    notes = "Lote ${NecCode.byteToHex(batchStart)}–${NecCode.byteToHex((batchStart + 9).coerceAtMost(255))}"
                )
            }
            batchClaimedAny = true
            setByte(byte)
            lastStatusMessage = "Guardado ${NecCode.byteToHex(byte)} como $functionName"
        }
    }

    /** Descarta todo el lote: ninguno de los 10 hizo nada. */
    fun discardBatch() {
        val p = profile ?: return
        scope.launch {
            for (offset in 0 until 10) {
                val byte = (batchStart + offset).coerceAtMost(255)
                container.remoteRepository.saveTestResult(
                    profileId = p.id,
                    byteHex = NecCode.byteToHex(byte),
                    frameHex = NecCode.toHex(NecCode.buildFrame(header, byte)),
                    context = labContext.name,
                    status = VerificationState.DISCARDED.name,
                    functionName = "",
                    notes = batchNote
                )
            }
            batchClaimedAny = true
            lastStatusMessage = "Lote descartado completo"
        }
    }

    fun saveResult(status: VerificationState, functionName: String, notes: String) {
        val p = profile ?: return
        val value = NecCode.parseFrame(hexText, header).getOrNull() ?: return
        scope.launch {
            container.remoteRepository.saveTestResult(
                profileId = p.id,
                byteHex = NecCode.byteToHex(selectedByte),
                frameHex = NecCode.toHex(value),
                context = labContext.name,
                status = status.name,
                functionName = functionName,
                notes = notes
            )
            if (autoAdvance && selectedByte < 0xFF) setByte(selectedByte + 1)
            lastStatusMessage = "Resultado guardado: ${status.label}"
        }
    }

    fun addToControl(status: VerificationState, functionName: String, notes: String) {
        val p = profile ?: return
        val value = NecCode.parseFrame(hexText, header).getOrNull() ?: return
        val label = functionName.ifBlank { "Byte ${NecCode.byteToHex(selectedByte)}" }
        val firstPage = p.pages.firstOrNull() ?: return
        val overflowing = (firstPage.elements.maxOfOrNull { it.y + it.height } ?: 0f) > 0.84f
        val targetPage = if (overflowing) (p.pages.getOrNull(1) ?: firstPage) else firstPage
        val bottom = targetPage.elements.maxOfOrNull { it.y + it.height } ?: 0f
        val newElement = RemoteElement(
            type = ElementType.BUTTON,
            label = label,
            x = 0.05f,
            y = (bottom + 0.012f).coerceAtMost(0.88f),
            width = 0.21f,
            height = 0.1f,
            style = ButtonStyle.DEFAULT,
            cells = listOf(
                RemoteCell(
                    role = CellRole.OK,
                    label = label,
                    icon = "sensors",
                    command = CommandSpec(
                        hex = NecCode.toHex(value),
                        frequency = frequency,
                        bitOrder = bitOrder,
                        source = CommandSource.LABORATORY,
                        state = status,
                        notes = notes
                    )
                )
            )
        )
        val updatedPages = p.pages.map { page ->
            if (page.id == targetPage.id) page.copy(elements = page.elements + newElement) else page
        }
        scope.launch {
            container.remoteRepository.saveProfile(
                p.copy(pages = updatedPages, updatedAt = System.currentTimeMillis())
            )
            lastStatusMessage = "Añadido al control: $label"
        }
    }

    val filteredBytes = remember(filter, results, labContext) {
        (0..255).filter { byte ->
            when (filter) {
                LabFilter.ALL -> true
                LabFilter.UNTESTED -> statusOf(byte) == VerificationState.UNTESTED
                LabFilter.CONFIRMED -> statusOf(byte) == VerificationState.CONFIRMED
                LabFilter.DISCARDED -> statusOf(byte) == VerificationState.DISCARDED
                LabFilter.PENDING -> statusOf(byte) == VerificationState.PENDING
                LabFilter.EVEN -> byte % 2 == 0
                LabFilter.ODD -> byte % 2 == 1
            }
        }
    }

    val confirmedCount = remember(results, labContext) {
        (0..255).count { statusOf(it) == VerificationState.CONFIRMED }
    }
    val discardedCount = remember(results, labContext) {
        (0..255).count { statusOf(it) == VerificationState.DISCARDED }
    }
    val pendingCount = remember(results, labContext) {
        (0..255).count { statusOf(it) == VerificationState.PENDING }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                SymbolIcon("arrow_back", color = colors.textPrimary, size = 22.sp)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Laboratorio IR",
                    color = colors.textPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "${profile?.name ?: "Sin perfil"} · ${profile?.model.orEmpty()}",
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            }
            Text(
                "OK $confirmedCount   X $discardedCount   ? $pendingCount",
                color = colors.textSecondary,
                fontSize = 10.sp
            )
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            LabCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabField("Cabecera", headerText, Modifier.weight(1f)) { text ->
                        headerText = text.filter { it.isLetterOrDigit() }.take(4).uppercase()
                    }
                    LabField("Comando hex", commandText, Modifier.weight(1f)) { text ->
                        commandText = text.filter { it.isLetterOrDigit() }.take(2).uppercase()
                        NecCode.parseCommandByte(commandText).getOrNull()?.let { byte ->
                            selectedByte = byte
                            hexText = NecCode.toHex(NecCode.buildFrame(header, byte))
                        }
                    }
                    LabField(
                        "Frecuencia Hz",
                        frequencyText,
                        Modifier.weight(1.2f),
                        KeyboardType.Number
                    ) { text ->
                        frequencyText = text.filter { it.isDigit() }.take(5)
                    }
                }
                Spacer(Modifier.height(8.dp))
                LabField("Trama completa (32 bits hex)", hexText, Modifier.fillMaxWidth()) { applyHex(it) }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SmallInfo("Complemento", NecCode.byteToHex(complement))
                    SmallInfo("Decimal", decimal?.toString() ?: "—")
                    SmallInfo("Bits", if (bitOrder == NecBitOrder.MSB_FIRST) "MSB-first" else "LSB-first")
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabAction("MSB-first", bitOrder == NecBitOrder.MSB_FIRST, Modifier.weight(1f)) {
                        bitOrder = NecBitOrder.MSB_FIRST
                    }
                    LabAction("LSB-first", bitOrder == NecBitOrder.LSB_FIRST, Modifier.weight(1f)) {
                        bitOrder = NecBitOrder.LSB_FIRST
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "Patrón RAW (${patternText?.split(' ')?.size ?: 0} valores)",
                    color = colors.textSecondary,
                    fontSize = 10.sp
                )
                Text(
                    text = patternText?.take(240) ?: "—",
                    color = colors.textPrimary.copy(alpha = 0.8f),
                    fontSize = 9.sp,
                    lineHeight = 13.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabAction("◀ Anterior", false, Modifier.weight(1f)) {
                        if (selectedByte > 0) setByte(selectedByte - 1)
                    }
                    LabAction("▶ Siguiente", false, Modifier.weight(1f)) {
                        if (selectedByte < 0xFF) setByte(selectedByte + 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                LabAction("TRANSMITIR", true, Modifier.fillMaxWidth()) { transmit() }
                Spacer(Modifier.height(4.dp))
                Text(
                    lastStatusMessage ?: "0x${NecCode.byteToHex(selectedByte)} · ${lastFrame ?: "sin enviar"}",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(14.dp))
            Text(
                "Contexto de la prueba",
                color = colors.textSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            ContextRow(labContext) { labContext = it }

            Spacer(Modifier.height(10.dp))
            Text("Filtros", color = colors.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            FilterRow(filter) { filter = it }

            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Avanzar automáticamente tras registrar",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = autoAdvance, onCheckedChange = { autoAdvance = it })
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "${filteredBytes.size} bytes · ${labContext.label}",
                color = colors.textSecondary,
                fontSize = 10.sp
            )
            Spacer(Modifier.height(6.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(16),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(filteredBytes) { byte ->
                    ByteCell(
                        byte = byte,
                        status = statusOf(byte),
                        selected = byte == selectedByte,
                        onClick = { setByte(byte) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            LabAction("Registrar resultado / Guardar como botón", false, Modifier.fillMaxWidth()) {
                showResultDialog = true
            }

            // ---------------- Prueba por lotes ----------------
            Spacer(Modifier.height(16.dp))
            Text(
                "PRUEBA POR LOTES",
                color = colors.textSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            LabCard {
                Text(
                    "Envía 10 comandos seguidos (uno cada ${BATCH_GAP_MS} ms) y luego " +
                        "marca cuál de ellos hizo reaccionar el radio.",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
                Spacer(Modifier.height(8.dp))

                val batchEnd = (batchStart + 9).coerceAtMost(255)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Lote actual: ${NecCode.byteToHex(batchStart)} – ${NecCode.byteToHex(batchEnd)}",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    if (batchRunning) {
                        Text(
                            "Enviando ${batchIndex + 1}/10…",
                            color = colors.accent,
                            fontSize = 10.sp
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabAction("◀ Lote anterior", false, Modifier.weight(1f)) {
                        if (!batchRunning) batchStart = (batchStart - 10).coerceAtLeast(0)
                    }
                    LabAction("Lote siguiente ▶", false, Modifier.weight(1f)) {
                        if (!batchRunning) batchStart = (batchStart + 10).coerceAtMost(246)
                    }
                }
                Spacer(Modifier.height(6.dp))
                LabAction(
                    if (batchRunning) "Enviando…" else "PROBAR 10 COMANDOS",
                    true,
                    Modifier.fillMaxWidth()
                ) {
                    if (!batchRunning) runBatch(batchStart)
                }

                if (batchClaimedAny) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Lote registrado. Puedes marcar otro byte o pasar al siguiente lote.",
                        color = colors.accent,
                        fontSize = 9.sp
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "¿Cuál funcionó? (toca el byte que hizo efecto)",
                    color = colors.textSecondary,
                    fontSize = 10.sp
                )
                Spacer(Modifier.height(4.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items((batchStart..batchEnd).toList()) { byte ->
                        val verified = statusOf(byte) == VerificationState.CONFIRMED
                        Box(
                            Modifier
                                .aspectRatio(1.5f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when {
                                        byte == batchWorkingByte -> colors.accent.copy(alpha = 0.35f)
                                        verified -> Color(0xFF1B5E20)
                                        else -> colors.button
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (verified) Color(0xFF4CAF50) else colors.border,
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable { batchOpenByte = byte },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                NecCode.byteToHex(byte),
                                color = colors.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (batchOpenByte != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Byte ${NecCode.byteToHex(batchOpenByte!!)} → dile a la app qué función es",
                        color = colors.textPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = batchNote,
                        onValueChange = { batchNote = it },
                        placeholder = { Text("Nombre de la función (ej.: Play / Pausa)", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LabAction("Guardar como confirmado", true, Modifier.weight(1f)) {
                            confirmBatchWinner(batchOpenByte!!, batchNote)
                            batchOpenByte = null
                        }
                        LabAction("Descartar lote", false, Modifier.weight(1f)) {
                            discardBatch()
                            batchOpenByte = null
                        }
                    }
                } else {
                    Spacer(Modifier.height(6.dp))
                    LabAction("Ninguno funcionó (descartar los 10)", false, Modifier.fillMaxWidth()) {
                        discardBatch()
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            Spacer(Modifier.height(30.dp))
        }
    }

    if (showResultDialog) {
        ResultDialog(
            byte = selectedByte,
            frame = NecCode.parseFrame(hexText, header).getOrNull(),
            initialFunction = results.firstOrNull {
                it.byteHex.equals(NecCode.byteToHex(selectedByte), ignoreCase = true) &&
                    it.context == labContext.name
            }?.functionName.orEmpty(),
            onDismiss = { showResultDialog = false },
            onSave = { status, name, notes ->
                saveResult(status, name, notes)
                showResultDialog = false
            },
            onAddToControl = { status, name, notes ->
                addToControl(status, name, notes)
                showResultDialog = false
            }
        )
    }
}

@Composable
private fun LabCard(content: @Composable () -> Unit) {
    val colors = LocalDilColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(12.dp)
    ) { content() }
}

@Composable
private fun LabField(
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
        label = { Text(label, fontSize = 10.sp) },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = colors.textPrimary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier
    )
}

@Composable
private fun SmallInfo(label: String, value: String) {
    val colors = LocalDilColors.current
    Column {
        Text(label, color = colors.textSecondary, fontSize = 9.sp)
        Text(value, color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun LabAction(
    text: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalDilColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (primary) colors.accent else colors.button)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (primary) Color(0xFF00201D) else colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ContextRow(selected: LabContext, onSelect: (LabContext) -> Unit) {
    val colors = LocalDilColors.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LabContext.entries.forEach { item ->
            val active = item == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(10.dp))
                    .clickable { onSelect(item) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    item.label,
                    color = if (active) colors.accent else colors.textSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun FilterRow(selected: LabFilter, onSelect: (LabFilter) -> Unit) {
    val colors = LocalDilColors.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LabFilter.entries.forEach { item ->
            val active = item == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(10.dp))
                    .clickable { onSelect(item) }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(
                    item.label,
                    color = if (active) colors.accent else colors.textSecondary,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun ByteCell(
    byte: Int,
    status: VerificationState,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalDilColors.current
    val base = when (status) {
        VerificationState.CONFIRMED -> Color(0xFF1B5E20)
        VerificationState.DISCARDED -> Color(0xFF5C1A1A)
        VerificationState.PENDING -> Color(0xFF5C4A12)
        VerificationState.UNTESTED -> colors.button
    }
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(if (selected) Color(0xFF1A3E8C) else base)
            .border(
                1.dp,
                if (selected) Color(0xFF4FC3F7) else colors.border.copy(alpha = 0.4f),
                RoundedCornerShape(4.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = NecCode.byteToHex(byte),
            color = colors.textPrimary,
            fontSize = 8.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Diálogo de resultado, en formato de hoja inferior desplazable.
 *
 * Antes era un AlertDialog con dos filas de botones: en pantallas de 1116 px
 * los textos se cortaban y "Cancelar"/"Añadir al control" quedaban tapados.
 * Ahora es un panel a pantalla completa con contenido desplazable y acciones
 * siempre visibles.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ResultDialog(
    byte: Int,
    frame: Long?,
    initialFunction: String,
    onDismiss: () -> Unit,
    onSave: (VerificationState, String, String) -> Unit,
    onAddToControl: (VerificationState, String, String) -> Unit
) {
    val colors = LocalDilColors.current
    var name by remember { mutableStateOf(initialFunction) }
    var notes by remember { mutableStateOf("") }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
        ) {
            // Cabecera
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Resultado de la prueba",
                        color = colors.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Byte ${NecCode.byteToHex(byte)} · ${frame?.let(NecCode::toHex) ?: "—"}",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            HorizontalDivider(color = colors.border)

            // Contenido desplazable
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la función", fontSize = 10.sp) },
                    placeholder = { Text("Ej.: Play / Pausa", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas", fontSize = 10.sp) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Solo marca «Funcionó» si el equipo reaccionó físicamente.",
                    color = Color(0xFFFFC107),
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }

            HorizontalDivider(color = colors.border)

            // Acciones: una por fila, siempre visibles y sin recortes.
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DialogAction(
                        "Funcionó",
                        primary = true,
                        modifier = Modifier.weight(1f)
                    ) { onSave(VerificationState.CONFIRMED, name, notes) }
                    DialogAction(
                        "Sin respuesta",
                        modifier = Modifier.weight(1f)
                    ) { onSave(VerificationState.DISCARDED, name, notes) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DialogAction(
                        "Pendiente",
                        modifier = Modifier.weight(1f)
                    ) { onSave(VerificationState.PENDING, name, notes) }
                    DialogAction(
                        "Añadir al control",
                        primary = true,
                        modifier = Modifier.weight(1.4f)
                    ) { onAddToControl(VerificationState.CONFIRMED, name, notes) }
                }
                DialogAction("Cancelar", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

/** Botón de acción del diálogo, a prueba de textos largos. */
@Composable
private fun DialogAction(
    text: String,
    primary: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalDilColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (primary) colors.accent else colors.button)
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (primary) Color(0xFF00201D) else colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
