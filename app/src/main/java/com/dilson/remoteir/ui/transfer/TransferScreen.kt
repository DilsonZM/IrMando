package com.dilson.remoteir.ui.transfer

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dilson.remoteir.AppContainer
import com.dilson.remoteir.data.serialization.AppJson
import com.dilson.remoteir.data.serialization.IrBlasterExport
import com.dilson.remoteir.data.serialization.IrBlasterMapper
import com.dilson.remoteir.domain.model.RemoteProfile
import com.dilson.remoteir.ui.icons.SymbolIcon
import com.dilson.remoteir.ui.theme.LocalDilColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.util.UUID

/** Formato nativo de copia de seguridad. */
@Serializable
data class NativeBackup(
    val schema: String = "dil.remoteir.backup",
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val profiles: List<RemoteProfile> = emptyList()
)

@Composable
fun TransferScreen(container: AppContainer, onClose: () -> Unit) {
    val colors = LocalDilColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var message by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<List<RemoteProfile>?>(null) }
    var showHelp by remember { mutableStateOf(false) }

    fun notify(text: String) {
        message = text
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("No se pudo leer el archivo")
                }
            }
            result.onSuccess { text ->
                val profiles = parseImport(text)
                if (profiles.isEmpty()) {
                    notify("No se encontraron controles válidos en el archivo")
                } else {
                    pendingImport = profiles
                }
            }.onFailure { error ->
                notify("Error al leer: ${error.message}")
            }
        }
    }

    val exportNativeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val profiles = container.remoteRepository.getAllProfiles()
            val backup = NativeBackup(profiles = profiles)
            val text = AppJson.instance.encodeToString(NativeBackup.serializer(), backup)
            writeTo(context, uri, text) { ok, error ->
                notify(if (ok) "Copia de seguridad exportada (${profiles.size} controles)" else "Error: $error")
            }
        }
    }

    val exportIrBlasterLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val profiles = container.remoteRepository.getAllProfiles()
            val merged = profiles.flatMap { profile ->
                IrBlasterMapper.fromProfile(profile).remotes
            }
            val export = IrBlasterExport(remotes = merged)
            val text = AppJson.instance.encodeToString(IrBlasterExport.serializer(), export)
            writeTo(context, uri, text) { ok, error ->
                notify(if (ok) "Exportado en formato IR Blaster" else "Error: $error")
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                SymbolIcon("arrow_back", color = colors.textPrimary, size = 22.sp)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Importar / Exportar",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Compatible con IR Blaster",
                    color = colors.textSecondary,
                    fontSize = 10.sp
                )
            }
            IconButton(onClick = { showHelp = true }) {
                SymbolIcon("help", color = colors.textSecondary, size = 20.sp)
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            SectionTitle("Importar")
            ActionCard(
                icon = "upload_file",
                title = "Importar control",
                subtitle = "Archivos JSON de IR Blaster o copias nativas",
                accent = true
            ) {
                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }

            SectionTitle("Exportar")
            ActionCard(
                icon = "save",
                title = "Copia de seguridad nativa",
                subtitle = "Conserva posiciones, estilos, páginas y estados de verificación"
            ) {
                exportNativeLauncher.launch("dil_remote_ir_backup.json")
            }
            ActionCard(
                icon = "share",
                title = "Formato IR Blaster",
                subtitle = "Compatible con la aplicación IR Blaster"
            ) {
                exportIrBlasterLauncher.launch("irblaster_export.json")
            }

            SectionTitle("Información")
            InfoCard(
                "El formato nativo conserva todo el diseño. El formato IR Blaster " +
                    "solo transporta códigos, capturas RAW e iconos, por lo que las " +
                    "posiciones se recalculan al reimportar."
            )
            Spacer(Modifier.height(10.dp))
            InfoCard(
                "Al importar se crean controles nuevos. Tus controles actuales " +
                    "nunca se sobrescriben automáticamente."
            )

            message?.let { text ->
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(text, color = colors.textPrimary, fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }

    pendingImport?.let { profiles ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            containerColor = colors.surface,
            title = { Text("Vista previa de importación", color = colors.textPrimary, fontSize = 15.sp) },
            text = {
                Column(Modifier.height(300.dp).verticalScroll(rememberScrollState())) {
                    profiles.forEach { profile ->
                        val total = profile.pages.sumOf { it.elements.size }
                        val withCode = profile.pages.sumOf { page ->
                            page.elements.count { element ->
                                element.cells.any { !it.command.isEmpty }
                            }
                        }
                        Text(
                            profile.name,
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${profile.pages.size} páginas · $total botones · $withCode con código",
                            color = colors.textSecondary,
                            fontSize = 10.sp
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val list = profiles
                    pendingImport = null
                    scope.launch {
                        list.forEach { profile ->
                            container.remoteRepository.saveProfile(
                                profile.copy(id = UUID.randomUUID().toString(), isDefault = false)
                            )
                        }
                        notify("Importados ${list.size} controles")
                    }
                }) { Text("Importar", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) {
                    Text("Cancelar", color = colors.textSecondary)
                }
            }
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            containerColor = colors.surface,
            title = { Text("Formatos admitidos", color = colors.textPrimary, fontSize = 15.sp) },
            text = {
                Column(Modifier.height(340.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        "IR Blaster (lectura y escritura):\n" +
                            "schema, version, kind, remotes, buttons, id, code, rawData, " +
                            "frequency, protocol, protocolParams, necBitOrder, image, isImage, " +
                            "iconCodePoint, iconFontFamily, iconFontPackage, iconColor, buttonColor.\n\n" +
                            "Los códigos decimales se convierten a hexadecimal de 32 bits y se " +
                            "valida el complemento NEC.\n\n" +
                            "Cuando un botón incluye código y captura RAW a la vez, se conserva " +
                            "la captura original y el hexadecimal calculado queda como alternativa " +
                            "para comparar.\n\n" +
                            "Formato nativo (dil.remoteir.backup): conserva páginas, posiciones, " +
                            "estilos, iconos, macros y estados de verificación.",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) {
                    Text("Entendido", color = colors.accent)
                }
            }
        )
    }
}

/** Interpreta el contenido de un archivo y devuelve los perfiles detectados. */
private fun parseImport(text: String): List<RemoteProfile> {
    // Formato nativo
    runCatching {
        val backup = AppJson.instance.decodeFromString(NativeBackup.serializer(), text)
        if (backup.profiles.isNotEmpty()) return backup.profiles
    }
    // Formato IR Blaster
    runCatching {
        val export = AppJson.instance.decodeFromString(IrBlasterExport.serializer(), text)
        return export.remotes.map { IrBlasterMapper.toProfile(it) }
    }
    // Perfil suelto
    runCatching {
        val profile = AppJson.instance.decodeFromString(RemoteProfile.serializer(), text)
        return listOf(profile)
    }
    return emptyList()
}

private fun writeTo(
    context: android.content.Context,
    uri: android.net.Uri,
    text: String,
    onResult: (Boolean, String?) -> Unit
) {
    val result = runCatching {
        // "wt" trunca el archivo existente en lugar de dejar bytes sobrantes.
        context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
            stream.write(text.toByteArray(Charsets.UTF_8))
        } ?: error("No se pudo abrir el destino")
    }
    if (result.isSuccess) onResult(true, null) else onResult(false, result.exceptionOrNull()?.message)
}

@Composable
private fun SectionTitle(text: String) {
    val colors = LocalDilColors.current
    Text(
        text.uppercase(),
        color = colors.textSecondary,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp, start = 4.dp)
    )
}

@Composable
private fun ActionCard(
    icon: String,
    title: String,
    subtitle: String,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalDilColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(
                1.dp,
                if (accent) colors.accent.copy(alpha = 0.6f) else colors.border.copy(alpha = 0.6f),
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SymbolIcon(icon, color = if (accent) colors.accent else colors.textPrimary, size = 22.sp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = colors.textSecondary, fontSize = 10.sp, lineHeight = 14.sp)
        }
        SymbolIcon("chevron_right", color = colors.textSecondary, size = 18.sp)
    }
}

@Composable
private fun InfoCard(text: String) {
    val colors = LocalDilColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface.copy(alpha = 0.6f))
            .padding(12.dp)
    ) {
        Text(text, color = colors.textSecondary, fontSize = 11.sp, lineHeight = 16.sp)
    }
}
