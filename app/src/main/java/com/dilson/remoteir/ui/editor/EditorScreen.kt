package com.dilson.remoteir.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dilson.remoteir.AppContainer
import com.dilson.remoteir.data.preferences.AppSettings
import com.dilson.remoteir.domain.model.ElementType
import com.dilson.remoteir.domain.model.RemoteElement
import com.dilson.remoteir.ui.icons.SymbolIcon
import com.dilson.remoteir.ui.remote.ElementActions
import com.dilson.remoteir.ui.remote.ElementView
import com.dilson.remoteir.ui.theme.LocalDilColors
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Editor visual de controles.
 *
 * Durante la edición toda transmisión está desactivada: los elementos se
 * dibujan con `interactive = false` y los gestos se dedican a seleccionar,
 * arrastrar y redimensionar.
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)
@Composable
fun EditorScreen(
    container: AppContainer,
    appSettings: AppSettings,
    focusElementId: String? = null,
    focusTab: String? = null,
    onClose: () -> Unit
) {
    val viewModel: EditorViewModel = viewModel(factory = EditorViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalDilColors.current

    var showAddMenu by remember { mutableStateOf(false) }
    var showAlignMenu by remember { mutableStateOf(false) }
    var showPageMenu by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var cellIndex by remember { mutableStateOf(0) }
    var pageNameDialog by remember { mutableStateOf<Int?>(null) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    BackHandler {
        if (state.dirty) confirmExit = true else onClose()
    }
    LaunchedEffect(state.sheetElementId) { cellIndex = 0 }

    // Abrir directamente el elemento indicado desde el menú contextual.
    LaunchedEffect(focusElementId, state.loading) {
        if (!state.loading && focusElementId != null) {
            val exists = state.profile?.pages
                ?.any { page -> page.elements.any { it.id == focusElementId } } == true
            if (exists) viewModel.openSheet(focusElementId)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconAction("close", colors.textSecondary) {
                if (state.dirty) confirmExit = true else onClose()
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Editor",
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(state.page?.name ?: "", color = colors.textSecondary, fontSize = 10.sp)
            }
            IconAction("undo", if (state.canUndo) colors.textPrimary else colors.border) {
                if (state.canUndo) viewModel.undo()
            }
            IconAction("redo", if (state.canRedo) colors.textPrimary else colors.border) {
                if (state.canRedo) viewModel.redo()
            }
            // Crear un botón nuevo: abre su editor directamente.
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accent.copy(alpha = 0.15f))
                    .border(1.dp, colors.accent, RoundedCornerShape(10.dp))
                    .clickable { viewModel.addButton() }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SymbolIcon("add", color = colors.accent, size = 15.sp)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "Botón",
                        color = colors.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (state.dirty) colors.accent else colors.button)
                    .clickable { viewModel.save { onClose() } }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    "Guardar",
                    color = if (state.dirty) Color(0xFF00201D) else colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Flechas explícitas: siempre hay forma de cambiar de página sin
            // depender de un gesto sobre el lienzo.
            IconAction(
                "chevron_left",
                if (state.pageIndex > 0) colors.textPrimary else colors.border
            ) {
                if (state.pageIndex > 0) viewModel.selectPage(state.pageIndex - 1)
            }

            state.profile?.pages?.forEachIndexed { index, page ->
                val active = index == state.pageIndex
                Box(
                    Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.button)
                        .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(9.dp))
                        .combinedClickable(
                            onClick = { viewModel.selectPage(index) },
                            onLongClick = { pageNameDialog = index }
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        page.name,
                        color = if (active) colors.accent else colors.textSecondary,
                        fontSize = 10.sp
                    )
                }
            }

            IconAction(
                "chevron_right",
                if (state.pageIndex < (state.profile?.pages?.size ?: 1) - 1) colors.textPrimary
                else colors.border
            ) {
                if (state.pageIndex < (state.profile?.pages?.size ?: 1) - 1) {
                    viewModel.selectPage(state.pageIndex + 1)
                }
            }
            IconAction("add", colors.textSecondary) { viewModel.addPage() }
            IconAction("tune", colors.textSecondary) { showPageMenu = true }
        }

        // El lienzo mantiene la apariencia exacta del control real. Un pager
        // horizontal permite deslizar entre páginas desde cualquier zona libre;
        // arrastrar un botón sigue moviéndolo, porque el botón consume el gesto.
        val pages = state.profile?.pages.orEmpty()
        val pagerState = rememberPagerState(
            initialPage = state.pageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
            pageCount = { pages.size.coerceAtLeast(1) }
        )

        LaunchedEffect(state.pageIndex, pages.size) {
            val target = state.pageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
            if (pages.isNotEmpty() && pagerState.currentPage != target) {
                pagerState.scrollToPage(target)
            }
        }
        LaunchedEffect(pagerState, pages.size) {
            snapshotFlow { pagerState.settledPage }.collect { page ->
                if (pages.isNotEmpty() && page in pages.indices && page != state.pageIndex) {
                    viewModel.selectPage(page)
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1
            ) { pageIndex ->
                val page = pages.getOrNull(pageIndex)
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .pointerInput(pageIndex) {
                            detectTapGestures(onTap = { viewModel.clearSelection() })
                        }
                ) {
                    if (page != null) {
                        EditorCanvas(
                            elements = page.elements,
                            selectedIds = state.selectedIds,
                            gridEnabled = appSettings.gridEnabled,
                            gridDp = appSettings.gridSizeDp,
                            snap = appSettings.snapToGrid,
                            onSelect = viewModel::select,
                            onMove = { _, _, _ -> },
                            onResize = { _, _, _, _ -> },
                            onPersistMove = viewModel::moveBy,
                            onPersistResize = { id, dw, dh -> viewModel.resizeBy(id, dw, dh) },
                            // Un toque selecciona y abre el editor de ese botón.
                            onOpenProperties = { id ->
                                viewModel.select(id, false)
                                viewModel.openSheet(id)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(
                                    com.dilson.remoteir.domain.model.DefaultRemoteFactory.CANVAS_ASPECT
                                )
                        )
                    }
                    Spacer(Modifier.height(96.dp))
                }
            }

            if (state.loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Cargando…", color = colors.textSecondary, fontSize = 12.sp)
                }
            }

        }

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolAction("add_box", "Añadir", accent = true) { showAddMenu = true }
            ToolAction("content_copy", "Duplicar", enabled = state.selectedIds.isNotEmpty()) {
                viewModel.duplicateSelection()
            }
            ToolAction("delete", "Eliminar", enabled = state.selectedIds.isNotEmpty()) {
                viewModel.deleteSelection()
            }
            ToolAction("lock", "Bloquear", enabled = state.primarySelection != null) {
                state.primarySelection?.let { viewModel.toggleLock(it.id) }
            }
            ToolAction("visibility_off", "Ocultar", enabled = state.primarySelection != null) {
                state.primarySelection?.let { viewModel.toggleHidden(it.id) }
            }
            ToolAction("align_horizontal_center", "Alinear", enabled = state.selectedIds.isNotEmpty()) {
                showAlignMenu = true
            }
            ToolAction("flip_to_front", "Traer", enabled = state.primarySelection != null) {
                state.primarySelection?.let { viewModel.bringToFront(it.id) }
            }
            ToolAction("flip_to_back", "Enviar", enabled = state.primarySelection != null) {
                state.primarySelection?.let { viewModel.sendToBack(it.id) }
            }
            ToolAction("select_all", "Todo") { viewModel.selectAll() }
            ToolAction("restart_alt", "Restaurar") { showResetDialog = true }
        }

        Text(
            text = when {
                state.selectedIds.size > 1 -> "${state.selectedIds.size} elementos seleccionados"
                state.primarySelection != null ->
                    "Seleccionado: ${state.primarySelection?.label ?: "elemento"} · doble toque para propiedades"
                else -> "Toca para seleccionar · arrastra para mover · doble toque abre propiedades"
            },
            color = colors.textSecondary,
            fontSize = 9.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
    }

    if (showAddMenu) {
        AlertDialog(
            onDismissRequest = { showAddMenu = false },
            containerColor = colors.surface,
            title = { Text("Añadir al lienzo", color = colors.textPrimary, fontSize = 15.sp) },
            text = {
                Column(Modifier.height(420.dp).verticalScroll(rememberScrollState())) {
                    listOf(
                        ElementType.BUTTON to ("Botón" to "smart_button"),
                        ElementType.BUTTON_ROW to ("Fila de botones" to "view_week"),
                        ElementType.DPAD to ("Cruceta" to "control_camera"),
                        ElementType.ROCKER_V to ("Balancín vertical" to "swap_vert"),
                        ElementType.ROCKER_H to ("Balancín horizontal" to "swap_horiz"),
                        ElementType.NUMPAD to ("Teclado numérico" to "dialpad"),
                        ElementType.MEDIA_ROW to ("Controles multimedia" to "play_circle"),
                        ElementType.LABEL to ("Etiqueta" to "title")
                    ).forEach { (type, info) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    viewModel.addComponent(type)
                                    showAddMenu = false
                                }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SymbolIcon(info.second, color = colors.accent, size = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(info.first, color = colors.textPrimary, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addButton()
                    showAddMenu = false
                }) { Text("Botón simple", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showAddMenu = false }) {
                    Text("Cerrar", color = colors.textSecondary)
                }
            }
        )
    }

    if (showAlignMenu) {
        AlertDialog(
            onDismissRequest = { showAlignMenu = false },
            containerColor = colors.surface,
            title = { Text("Alinear y distribuir", color = colors.textPrimary, fontSize = 15.sp) },
            text = {
                Column {
                    AlignRow("Izquierda", "align_horizontal_left") {
                        viewModel.alignHorizontal(EditorViewModel.HorizontalAlign.LEFT)
                        showAlignMenu = false
                    }
                    AlignRow("Centro horizontal", "align_horizontal_center") {
                        viewModel.alignHorizontal(EditorViewModel.HorizontalAlign.CENTER)
                        showAlignMenu = false
                    }
                    AlignRow("Derecha", "align_horizontal_right") {
                        viewModel.alignHorizontal(EditorViewModel.HorizontalAlign.RIGHT)
                        showAlignMenu = false
                    }
                    HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 4.dp))
                    AlignRow("Arriba", "align_vertical_top") {
                        viewModel.alignVertical(EditorViewModel.VerticalAlign.TOP)
                        showAlignMenu = false
                    }
                    AlignRow("Centro vertical", "align_vertical_center") {
                        viewModel.alignVertical(EditorViewModel.VerticalAlign.MIDDLE)
                        showAlignMenu = false
                    }
                    AlignRow("Abajo", "align_vertical_bottom") {
                        viewModel.alignVertical(EditorViewModel.VerticalAlign.BOTTOM)
                        showAlignMenu = false
                    }
                    HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 4.dp))
                    AlignRow("Distribuir horizontalmente", "horizontal_distribute") {
                        viewModel.distributeHorizontally()
                        showAlignMenu = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAlignMenu = false }) {
                    Text("Cerrar", color = colors.textSecondary)
                }
            }
        )
    }

    if (showPageMenu) {
        AlertDialog(
            onDismissRequest = { showPageMenu = false },
            containerColor = colors.surface,
            title = { Text("Páginas", color = colors.textPrimary, fontSize = 15.sp) },
            text = {
                Column {
                    AlignRow("Renombrar página actual", "edit") {
                        pageNameDialog = state.pageIndex
                        showPageMenu = false
                    }
                    AlignRow("Duplicar página", "content_copy") {
                        viewModel.duplicatePage(state.pageIndex)
                        showPageMenu = false
                    }
                    AlignRow("Mover a la izquierda", "arrow_back") {
                        viewModel.movePage(state.pageIndex, state.pageIndex - 1)
                        showPageMenu = false
                    }
                    AlignRow("Mover a la derecha", "arrow_forward") {
                        viewModel.movePage(state.pageIndex, state.pageIndex + 1)
                        showPageMenu = false
                    }
                    AlignRow("Eliminar página", "delete") {
                        viewModel.deletePage(state.pageIndex)
                        showPageMenu = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addPage()
                    showPageMenu = false
                }) { Text("Añadir", color = colors.accent) }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = colors.surface,
            title = { Text("Restaurar diseño", color = colors.textPrimary, fontSize = 15.sp) },
            text = {
                Text(
                    "Se reemplazará el diseño actual por el predeterminado. " +
                        "No se guardará hasta que pulses Guardar.",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetToDefault()
                    showResetDialog = false
                }) { Text("Restaurar", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancelar", color = colors.textSecondary)
                }
            }
        )
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            containerColor = colors.surface,
            title = { Text("Cambios sin guardar", color = colors.textPrimary, fontSize = 15.sp) },
            text = {
                Text(
                    "Si sales ahora se perderán los cambios de esta sesión.",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    onClose()
                }) { Text("Salir sin guardar", color = colors.power) }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) {
                    Text("Seguir editando", color = colors.accent)
                }
            }
        )
    }

    pageNameDialog?.let { index ->
        var name by remember(index) {
            mutableStateOf(state.profile?.pages?.getOrNull(index)?.name.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { pageNameDialog = null },
            containerColor = colors.surface,
            title = { Text("Nombre de la página", color = colors.textPrimary, fontSize = 15.sp) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renamePage(index, name)
                    pageNameDialog = null
                }) { Text("Guardar", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pageNameDialog = null }) {
                    Text("Cancelar", color = colors.textSecondary)
                }
            }
        )
    }

    val sheetElement = state.sheetElement
    if (sheetElement != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.openSheet(null) },
            sheetState = sheetState,
            containerColor = colors.surface
        ) {
            ElementPropertiesSheet(
                element = sheetElement,
                cellIndex = cellIndex.coerceIn(0, (sheetElement.cells.size - 1).coerceAtLeast(0)),
                initialTab = focusTab,
                onCellIndexChange = { cellIndex = it },
                onChange = viewModel::updateElement,
                onPickIcon = { viewModel.openIconPicker(sheetElement.id) },
                onTestSignal = { spec ->
                    // Única transmisión permitida desde el editor: acción explícita.
                    spec.toSignal()?.let { signal ->
                        scope.launch { container.irManager.transmit(signal) }
                    }
                },
                onSave = { viewModel.save { viewModel.openSheet(null) } },
                onCancel = { viewModel.openSheet(null) },
                onDuplicate = {
                    viewModel.duplicateSelection()
                    viewModel.openSheet(null)
                },
                onDelete = {
                    viewModel.deleteSelection()
                    viewModel.openSheet(null)
                }
            )
        }
    }

    val iconElementId = state.iconPickerForElementId
    if (iconElementId != null) {
        val element = state.page?.elements?.firstOrNull { it.id == iconElementId }
        if (element != null) {
            val cell = element.cells.getOrNull(cellIndex) ?: element.primaryCell
            ModalBottomSheet(
                onDismissRequest = { viewModel.openIconPicker(null) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.surface
            ) {
                IconPickerSheet(
                    settings = appSettings,
                    currentIcon = cell?.icon.orEmpty(),
                    onToggleFavorite = {},
                    onPick = { name ->
                        val updated = element.copy(
                            cells = element.cells.map {
                                if (it.id == cell?.id) it.copy(icon = name) else it
                            }
                        )
                        viewModel.updateElement(updated)
                        viewModel.openIconPicker(null)
                    },
                    onDismiss = { viewModel.openIconPicker(null) }
                )
            }
        }
    }

    state.message?.let { message ->
        LaunchedEffect(message) {
            delay(2000)
            viewModel.clearMessage()
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Text(
                message,
                color = colors.accent,
                fontSize = 11.sp,
                modifier = Modifier
                    .padding(bottom = 120.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.surface)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun EditorCanvas(
    elements: List<RemoteElement>,
    selectedIds: Set<String>,
    gridEnabled: Boolean,
    gridDp: Int,
    snap: Boolean,
    onSelect: (String, Boolean) -> Unit,
    onMove: (String, Float, Float) -> Unit,
    onResize: (String, Float, Float, Boolean) -> Unit,
    onPersistMove: (String, Float, Float) -> Unit,
    onPersistResize: (String, Float, Float) -> Unit,
    onOpenProperties: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalDilColors.current
    val density = LocalDensity.current
    val accent = colors.accent
    val noopActions = remember { ElementActions(onPress = { _, _ -> }, onRelease = { _, _ -> }) }

    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val gridStepPx = with(density) { gridDp.dp.toPx() }
        val gridStepX = (gridStepPx / widthPx).coerceAtLeast(0.0001f)
        val gridStepY = (gridStepPx / heightPx).coerceAtLeast(0.0001f)

        // Cuadrícula opcional y discreta (desactivada por defecto en Ajustes).
        if (gridEnabled) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val step = gridStepPx.coerceAtLeast(8f)
                        val dotColor = Color(0x1AFFFFFF)
                        val radius = 1.2f
                        onDrawBehind {
                            var x = step
                            while (x < size.width) {
                                var y = step
                                while (y < size.height) {
                                    drawCircle(dotColor, radius, Offset(x, y))
                                    y += step
                                }
                                x += step
                            }
                        }
                    }
            )
        }

        val ordered = remember(elements) { elements.sortedBy { it.zIndex } }

        ordered.forEach { element ->
            if (element.hidden) return@forEach
            key(element.id) {
                val selected = element.id in selectedIds
                val gesture = remember(element.id) { ElementGestureState() }
                val widthDp = (element.width * widthPx).toDp(density)
                val heightDp = (element.height * heightPx).toDp(density)

                Box(
                    Modifier
                        .offset(
                            x = (element.x * widthPx).toDp(density),
                            y = (element.y * heightPx).toDp(density)
                        )
                        .size(widthDp, heightDp)
                        // El gesto se resuelve en la fase de capa: ni
                        // recomposición ni medida por fotograma.
                        .graphicsLayer {
                            translationX = gesture.dxFraction * widthPx
                            translationY = gesture.dyFraction * heightPx
                            val sx = (element.width + gesture.dwFraction) / element.width
                            val sy = (element.height + gesture.dhFraction) / element.height
                            scaleX = sx.coerceIn(0.2f, 6f)
                            scaleY = sy.coerceIn(0.2f, 6f)
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                ) {
                    Box(Modifier.fillMaxSize().rotate(element.rotation)) {
                        ElementView(
                            element = element,
                            actions = noopActions,
                            modifier = Modifier.fillMaxSize(),
                            interactive = false,
                            elementSize = DpSize(widthDp, heightDp)
                        )
                    }

                    // Borde turquesa: única señal visual de selección.
                    if (selected) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawRect(
                                color = accent,
                                style = Stroke(
                                    width = 2.5f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                                )
                            )
                        }
                    }

                    // Un toque selecciona y abre las propiedades.
                    // Arrastrar mueve el elemento; el consumo del gesto impide
                    // que el contenedor haga scroll al mismo tiempo.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(element.id, element.locked) {
                                detectTapGestures(
                                    onTap = {
                                        onSelect(element.id, false)
                                        onOpenProperties(element.id)
                                    }
                                )
                            }
                            .pointerInput(element.id, element.locked, snap, gridStepX, gridStepY) {
                                if (element.locked) return@pointerInput
                                detectDragGestures(
                                    onDragStart = { onSelect(element.id, false) },
                                    onDrag = { change, drag ->
                                        change.consume()
                                        var dx = drag.x / widthPx
                                        var dy = drag.y / heightPx
                                        if (snap) {
                                            val rawX = element.x + gesture.dxFraction + dx
                                            val snappedX = (rawX / gridStepX).roundToInt() * gridStepX
                                            dx = snappedX - element.x - gesture.dxFraction
                                            val rawY = element.y + gesture.dyFraction + dy
                                            val snappedY = (rawY / gridStepY).roundToInt() * gridStepY
                                            dy = snappedY - element.y - gesture.dyFraction
                                        }
                                        gesture.dxFraction += dx
                                        gesture.dyFraction += dy
                                    },
                                    onDragEnd = {
                                        val finalDx = gesture.dxFraction
                                        val finalDy = gesture.dyFraction
                                        gesture.reset()
                                        onPersistMove(element.id, finalDx, finalDy)
                                    },
                                    onDragCancel = {
                                        val finalDx = gesture.dxFraction
                                        val finalDy = gesture.dyFraction
                                        gesture.reset()
                                        onPersistMove(element.id, finalDx, finalDy)
                                    }
                                )
                            }
                    )

                    // Mangos de redimensionado en las cuatro esquinas.
                    if (selected && !element.locked) {
                        CornerHandles(
                            element = element,
                            gesture = gesture,
                            widthPx = widthPx,
                            heightPx = heightPx,
                            snap = snap,
                            gridStepX = gridStepX,
                            gridStepY = gridStepY,
                            accent = accent,
                            onResize = onResize,
                            onPersistResize = onPersistResize
                        )
                    }

                    if (element.locked) {
                        Box(Modifier.align(Alignment.TopStart).padding(3.dp)) {
                            SymbolIcon("lock", color = accent, size = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Cuatro controladores de esquina. Cada uno ajusta tamaño y posición para que el
 * vértice opuesto quede fijo, como en un editor gráfico convencional.
 */
@Composable
private fun BoxScope.CornerHandles(
    element: RemoteElement,
    gesture: ElementGestureState,
    widthPx: Float,
    heightPx: Float,
    snap: Boolean,
    gridStepX: Float,
    gridStepY: Float,
    accent: Color,
    onResize: (String, Float, Float, Boolean) -> Unit,
    onPersistResize: (String, Float, Float) -> Unit
) {
    data class Corner(val alignment: Alignment, val sx: Float, val sy: Float)

    val corners = listOf(
        Corner(Alignment.TopStart, -1f, -1f),
        Corner(Alignment.TopEnd, 1f, -1f),
        Corner(Alignment.BottomStart, -1f, 1f),
        Corner(Alignment.BottomEnd, 1f, 1f)
    )

    corners.forEach { corner ->
        Box(
            Modifier
                .align(corner.alignment)
                .size(30.dp)
                .pointerInput(element.id, corner.alignment) {
                    detectDragGestures(
                        onDrag = { change, drag ->
                            change.consume()
                            var dw = (drag.x / widthPx) * corner.sx
                            var dh = (drag.y / heightPx) * corner.sy
                            if (snap) {
                                val newWidth = element.width + gesture.dwFraction + dw
                                dw = (newWidth / gridStepX).roundToInt() * gridStepX -
                                    element.width - gesture.dwFraction
                                val newHeight = element.height + gesture.dhFraction + dh
                                dh = (newHeight / gridStepY).roundToInt() * gridStepY -
                                    element.height - gesture.dhFraction
                            }
                            gesture.dwFraction += dw
                            gesture.dhFraction += dh
                        },
                        onDragEnd = {
                            val dw = gesture.dwFraction
                            val dh = gesture.dhFraction
                            gesture.reset()
                            onPersistResize(element.id, dw, dh)
                        },
                        onDragCancel = {
                            val dw = gesture.dwFraction
                            val dh = gesture.dhFraction
                            gesture.reset()
                            onPersistResize(element.id, dw, dh)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(14.dp)) {
                drawCircle(color = accent)
                drawCircle(color = Color(0xFF00201D), radius = 2.6f)
            }
        }
    }
}

/**
 * Estado transitorio de un gesto sobre un elemento.
 *
 * Se lee únicamente dentro de bloques de fase de layout/capa, de modo que
 * arrastrar o redimensionar no provoca recomposición: solo se vuelve a medir y
 * colocar el elemento afectado.
 */
private class ElementGestureState {
    var dxFraction by mutableFloatStateOf(0f)
    var dyFraction by mutableFloatStateOf(0f)
    var dwFraction by mutableFloatStateOf(0f)
    var dhFraction by mutableFloatStateOf(0f)

    fun reset() {
        dxFraction = 0f
        dyFraction = 0f
        dwFraction = 0f
        dhFraction = 0f
    }
}
@Composable
private fun IconAction(name: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        SymbolIcon(name = name, color = tint, size = 20.sp)
    }
}

@Composable
private fun ToolAction(
    icon: String,
    label: String,
    enabled: Boolean = true,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalDilColors.current
    Column(
        Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (accent) colors.accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SymbolIcon(
            name = icon,
            color = when {
                !enabled -> colors.border
                accent -> colors.accent
                else -> colors.textPrimary
            },
            size = 19.sp
        )
        Text(
            label,
            color = if (enabled) colors.textSecondary else colors.border,
            fontSize = 8.sp,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AlignRow(label: String, icon: String, onClick: () -> Unit) {
    val colors = LocalDilColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SymbolIcon(icon, color = colors.accent, size = 17.sp)
        Spacer(Modifier.width(10.dp))
        Text(label, color = colors.textPrimary, fontSize = 12.sp)
    }
}

private fun Float.toDp(density: Density): Dp = with(density) { this@toDp.toDp() }
