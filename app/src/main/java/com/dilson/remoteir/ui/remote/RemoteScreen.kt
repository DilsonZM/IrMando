package com.dilson.remoteir.ui.remote

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dilson.remoteir.ui.icons.SymbolIcon
import com.dilson.remoteir.ui.theme.LocalDilColors
import com.dilson.remoteir.ui.theme.toComposeColor
import kotlinx.coroutines.delay

/**
 * Pantalla principal del control remoto.
 */
@Composable
fun RemoteScreen(
    viewModel: RemoteViewModel,
    onOpenEditor: () -> Unit,
    onOpenLaboratory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTransfer: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalDilColors.current
    val profile = state.activeProfile

    val actions = remember(viewModel) {
        ElementActions(
            onPress = viewModel::onPress,
            onRelease = viewModel::onRelease
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        RemoteHeader(
            name = profile?.name ?: "DIL Remote IR",
            model = profile?.model ?: "Sin perfil",
            profiles = state.profiles.map { it.name to it.id },
            activeId = profile?.id,
            irUsable = state.ir.isUsable,
            onSelectProfile = viewModel::selectProfile,
            onEdit = onOpenEditor,
            onLaboratory = onOpenLaboratory,
            onSettings = onOpenSettings,
            onTransfer = onOpenTransfer
        )

        val pages = profile?.pages.orEmpty()
        if (pages.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Preparando control remoto…",
                    color = colors.textSecondary
                )
            }
        } else {
            val pagerState = rememberPagerState(
                initialPage = state.pageIndex.coerceIn(0, pages.lastIndex),
                pageCount = { pages.size }
            )

            LaunchedEffect(state.pageIndex, pages.size) {
                if (pages.isNotEmpty() && pagerState.currentPage != state.pageIndex) {
                    pagerState.scrollToPage(state.pageIndex.coerceIn(0, pages.lastIndex))
                }
            }
            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.settledPage }.collect { page ->
                    if (page != state.pageIndex) viewModel.selectPage(page)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f),
                pageSpacing = 12.dp
            ) { pageIndex ->
                val page = pages.getOrNull(pageIndex) ?: return@HorizontalPager
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.62f)
                    ) {
                        RemoteCanvas(
                            elements = page.elements,
                            actions = actions,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                }
            }

            PageIndicator(
                pageNames = pages.map { it.name },
                current = pagerState.currentPage,
                onSelect = { index -> viewModel.selectPage(index) }
            )
        }
    }

    TransmissionFeedback(
        message = state.feedback?.hex,
        success = state.feedback?.success ?: true,
        errorMessage = state.feedback?.message,
        trigger = state.feedbackCounter
    )
}

@Composable
private fun RemoteHeader(
    name: String,
    model: String,
    profiles: List<Pair<String, String>>,
    activeId: String?,
    irUsable: Boolean,
    onSelectProfile: (String) -> Unit,
    onEdit: () -> Unit,
    onLaboratory: () -> Unit,
    onSettings: () -> Unit,
    onTransfer: () -> Unit
) {
    val colors = LocalDilColors.current
    var profileMenu by remember { mutableStateOf(false) }
    var optionsMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    color = colors.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                if (!irUsable) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "SIN IR",
                        color = Color(0xFFFFC107),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x33FFC107))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = model,
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Box {
            IconButton(onClick = { profileMenu = true }) {
                SymbolIcon(name = "expand_more", color = colors.textSecondary, size = 22.sp)
            }
            DropdownMenu(expanded = profileMenu, onDismissRequest = { profileMenu = false }) {
                profiles.forEach { (profileName, id) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = profileName,
                                color = if (id == activeId) colors.accent else colors.textPrimary
                            )
                        },
                        onClick = {
                            onSelectProfile(id)
                            profileMenu = false
                        }
                    )
                }
            }
        }

        IconButton(onClick = onEdit) {
            SymbolIcon(name = "edit", color = colors.accent, size = 22.sp)
        }

        Box {
            IconButton(onClick = { optionsMenu = true }) {
                SymbolIcon(name = "more_vert", color = colors.textSecondary, size = 22.sp)
            }
            DropdownMenu(expanded = optionsMenu, onDismissRequest = { optionsMenu = false }) {
                DropdownMenuItem(
                    text = { Text("Laboratorio IR", color = colors.textPrimary) },
                    leadingIcon = { SymbolIcon("science", color = colors.textSecondary, size = 20.sp) },
                    onClick = {
                        optionsMenu = false
                        onLaboratory()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Importar / Exportar", color = colors.textPrimary) },
                    leadingIcon = { SymbolIcon("swap_vert", color = colors.textSecondary, size = 20.sp) },
                    onClick = {
                        optionsMenu = false
                        onTransfer()
                    }
                )
                HorizontalDivider(color = colors.border)
                DropdownMenuItem(
                    text = { Text("Ajustes", color = colors.textPrimary) },
                    leadingIcon = { SymbolIcon("settings", color = colors.textSecondary, size = 20.sp) },
                    onClick = {
                        optionsMenu = false
                        onSettings()
                    }
                )
            }
        }
    }
}

@Composable
private fun PageIndicator(
    pageNames: List<String>,
    current: Int,
    onSelect: (Int) -> Unit
) {
    val colors = LocalDilColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = pageNames.getOrNull(current) ?: "",
            color = colors.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.size(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pageNames.indices.forEach { index ->
                val selected = index == current
                Box(
                    modifier = Modifier
                        .size(if (selected) 18.dp else 6.dp, 6.dp)
                        .clip(CircleShape)
                        .background(if (selected) colors.accent else colors.border)
                        .clickable { onSelect(index) }
                )
            }
        }
    }
}

/** Respuesta visual discreta; aclara que el envío no confirma el equipo. */
@Composable
private fun TransmissionFeedback(
    message: String?,
    success: Boolean,
    errorMessage: String?,
    trigger: Int
) {
    val colors = LocalDilColors.current
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        visible = true
        delay(1200)
        visible = false
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Row(
                modifier = Modifier
                    .padding(bottom = 42.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.surface.copy(alpha = 0.94f))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SymbolIcon(
                    name = if (success) "sensors" else "error",
                    color = if (success) colors.accent else colors.power,
                    size = 15.sp
                )
                Text(
                    text = errorMessage
                        ?: message?.let { "IR $it enviado" }
                        ?: "Señal enviada",
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}
