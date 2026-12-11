package com.dilson.remoteir.ui.settings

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dilson.remoteir.AppContainer
import com.dilson.remoteir.core.display.DisplayCapabilities
import com.dilson.remoteir.core.display.DisplayRefreshRateController
import com.dilson.remoteir.core.display.RefreshRateMode
import com.dilson.remoteir.data.preferences.ThemeMode
import com.dilson.remoteir.ui.AppViewModel
import com.dilson.remoteir.ui.icons.SymbolCatalog
import com.dilson.remoteir.ui.icons.SymbolIcon
import com.dilson.remoteir.ui.theme.LocalDilColors
import com.dilson.remoteir.ui.theme.toComposeColor

@Composable
fun SettingsScreen(
    appViewModel: AppViewModel,
    container: AppContainer,
    onClose: () -> Unit
) {
    val settings by appViewModel.settings.collectAsStateWithLifecycle()
    val colors = LocalDilColors.current
    val ir = remember { container.irManager.availability() }
    val accentPresets = listOf(
        0xFF00E5D4, 0xFF4FC3F7, 0xFF7C4DFF, 0xFFFF6E40,
        0xFFFFC107, 0xFF00E676, 0xFFFF4081, 0xFFB0BEC5
    )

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
            Text(
                "Ajustes",
                color = colors.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            SectionTitle("Emisor infrarrojo")
            SettingsCard {
                InfoRow(
                    "Servicio ConsumerIrManager",
                    if (ir.hasService) "Disponible" else "No disponible"
                )
                InfoRow(
                    "Emisor IR (hasIrEmitter)",
                    if (ir.hasEmitter) "Detectado" else "No detectado"
                )
                val ranges = ir.carrierFrequencies
                InfoRow(
                    "Frecuencias soportadas",
                    if (ranges.isEmpty()) "No reportadas"
                    else ranges.joinToString(", ") { "${it.first}–${it.last} Hz" }
                )
            }

            SectionTitle("Fluidez y rendimiento")
            SettingsCard {
                val activity = LocalContext.current as? android.app.Activity
                val capabilities = remember(activity) {
                    activity?.let { DisplayRefreshRateController.capabilities(it) }
                        ?: DisplayCapabilities(emptyList(), 0f)
                }
                val availableModes = remember(capabilities) { capabilities.selectableModes() }

                Text(
                    "Panel: ${DisplayRefreshRateController.describe(capabilities)}",
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
                Spacer(Modifier.size(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableModes.forEach { mode ->
                        RateOption(
                            mode = mode,
                            selected = settings.refreshRateMode == mode,
                            onClick = { appViewModel.setRefreshRateMode(mode) }
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                HorizontalDivider(color = colors.border)
                Spacer(Modifier.size(8.dp))
                SwitchRow(
                    title = "Monitor de rendimiento",
                    description = "Muestra Hz, FPS, jank y P95/P99 en pantalla",
                    checked = settings.performanceMonitor,
                    onChange = appViewModel::setPerformanceMonitor
                )
                if (availableModes.size <= 1) {
                    Text(
                        "Este panel solo reporta una frecuencia; las opciones se limitan a lo disponible.",
                        color = colors.textSecondary,
                        fontSize = 10.sp
                    )
                }
            }

            SectionTitle("Tema")
            SettingsCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            ThemeMode.DARK -> "Oscuro"
                            ThemeMode.LIGHT -> "Claro"
                            ThemeMode.SYSTEM -> "Sistema"
                        }
                        ChoiceChip(
                            text = label,
                            selected = settings.themeMode == mode,
                            onClick = { appViewModel.setThemeMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.size(12.dp))
                Text(
                    "Color de acento",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    accentPresets.forEach { value ->
                        val selected = settings.accentColor == value
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(value.toComposeColor())
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) colors.textPrimary else colors.border,
                                    shape = CircleShape
                                )
                                .clickable {
                                    appViewModel.setThemeColors(
                                        accent = value,
                                        background = settings.backgroundColor,
                                        surface = settings.surfaceColor,
                                        button = settings.buttonColor,
                                        border = settings.borderColor
                                    )
                                }
                        )
                    }
                }
            }

            SectionTitle("Respuesta táctil")
            SettingsCard {
                SwitchRow(
                    title = "Vibración",
                    description = "Respuesta háptica al pulsar botones",
                    checked = settings.hapticsEnabled,
                    onChange = appViewModel::setHaptics
                )
                if (settings.hapticsEnabled) {
                    Text(
                        "Intensidad: ${settings.hapticStrength}%",
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = settings.hapticStrength.toFloat(),
                        onValueChange = { appViewModel.setHapticStrength(it.toInt()) },
                        valueRange = 10f..100f
                    )
                }
            }

            SectionTitle("Notificación de control")
            SettingsCard {
                SwitchRow(
                    title = "Mostrar controles en la notificación",
                    description = "Play/Pausa, pista anterior y siguiente desde fuera de la app",
                    checked = settings.mediaNotification,
                    onChange = appViewModel::setMediaNotification
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    "Requiere asignar la \"Acción en la notificación\" a cada botón " +
                        "(Editor → botón → Opciones avanzadas).",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }

            SectionTitle("Pantalla")
            SettingsCard {
                SwitchRow(
                    title = "Mantener pantalla encendida",
                    description = "Útil mientras se usa como mando",
                    checked = settings.keepScreenOn,
                    onChange = appViewModel::setKeepScreenOn
                )
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                SwitchRow(
                    title = "Pantalla completa",
                    description = "Oculta las barras del sistema",
                    checked = settings.fullscreen,
                    onChange = appViewModel::setFullscreen
                )
            }

            SectionTitle("Editor")
            SettingsCard {
                SwitchRow(
                    title = "Mostrar cuadrícula",
                    description = "Puntos guía en el lienzo editable",
                    checked = settings.gridEnabled,
                    onChange = appViewModel::setGridEnabled
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 8, 12, 16).forEach { size ->
                        ChoiceChip(
                            text = "$size dp",
                            selected = settings.gridSizeDp == size,
                            onClick = { appViewModel.setGridSize(size) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                SwitchRow(
                    title = "Ajuste magnético a cuadrícula",
                    description = "Alinea los botones al moverlos",
                    checked = settings.snapToGrid,
                    onChange = appViewModel::setSnapToGrid
                )
            }

            SectionTitle("Acerca de")
            SettingsCard {
                InfoRow("Aplicación", "DIL Remote IR 1.0")
                InfoRow("Paquete", "com.dilson.remoteir")
                InfoRow("Catálogo de iconos", SymbolCatalog.VERSION)
                InfoRow("Funcionamiento", "100 % offline, sin telemetría")
                Spacer(Modifier.size(6.dp))
                Text(
                    "La transmisión IR es unidireccional: el teléfono no puede " +
                        "saber si el equipo reaccionó. Las funciones solo se marcan " +
                        "como confirmadas cuando el propietario lo verifica físicamente.",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            Spacer(Modifier.size(32.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    val colors = LocalDilColors.current
    Text(
        text = text.uppercase(),
        color = colors.textSecondary,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp, start = 4.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val colors = LocalDilColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        content()
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = LocalDilColors.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = colors.textSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            color = colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    val colors = LocalDilColors.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = 14.sp)
            Text(description, color = colors.textSecondary, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RateOption(
    mode: RefreshRateMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalDilColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.accent.copy(alpha = 0.14f) else colors.button)
            .border(
                1.dp,
                if (selected) colors.accent else colors.border,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                mode.label,
                color = if (selected) colors.accent else colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
            Text(
                mode.description,
                color = colors.textSecondary,
                fontSize = 10.sp
            )
        }
        Box(
            Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) colors.accent else colors.border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                )
            }
        }
    }
}

@Composable
private fun ChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalDilColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.accent.copy(alpha = 0.18f) else colors.button)
            .border(
                1.dp,
                if (selected) colors.accent else colors.border,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) colors.accent else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
