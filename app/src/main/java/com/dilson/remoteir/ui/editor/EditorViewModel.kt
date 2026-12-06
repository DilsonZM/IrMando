package com.dilson.remoteir.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.dilson.remoteir.AppContainer
import com.dilson.remoteir.domain.model.ButtonStyle
import com.dilson.remoteir.domain.model.CellRole
import com.dilson.remoteir.domain.model.CommandSpec
import com.dilson.remoteir.domain.model.ElementType
import com.dilson.remoteir.domain.model.RemoteCell
import com.dilson.remoteir.domain.model.RemoteElement
import com.dilson.remoteir.domain.model.RemotePage
import com.dilson.remoteir.domain.model.RemoteProfile
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Estado completo de una sesión de edición. */
data class EditorUiState(
    val loading: Boolean = true,
    val profile: RemoteProfile? = null,
    val pageIndex: Int = 0,
    val selectedIds: Set<String> = emptySet(),
    val dirty: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val sheetElementId: String? = null,
    val iconPickerForElementId: String? = null,
    val message: String? = null
) {
    val page: RemotePage? get() = profile?.pages?.getOrNull(pageIndex)
    val primarySelection: RemoteElement?
        get() = page?.elements?.firstOrNull { it.id in selectedIds }
    val sheetElement: RemoteElement?
        get() = page?.elements?.firstOrNull { it.id == sheetElementId }
}

/**
 * ViewModel del editor visual.
 *
 * Mantiene una copia de trabajo del perfil y dos pilas de historial. Nada se
 * guarda en base de datos hasta que el usuario confirma "Guardar".
 */
class EditorViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<RemoteProfile>()
    private val redoStack = ArrayDeque<RemoteProfile>()

    init {
        viewModelScope.launch {
            val profiles = container.remoteRepository.getAllProfiles()
            val settings = container.settingsRepository.settings
            var active = profiles.firstOrNull { it.isDefault } ?: profiles.firstOrNull()
            _state.value = EditorUiState(loading = false, profile = active)
        }
    }

    fun load(profileId: String) {
        viewModelScope.launch {
            val profile = container.remoteRepository.getProfile(profileId)
            if (profile != null) {
                undoStack.clear()
                redoStack.clear()
                _state.value = EditorUiState(loading = false, profile = profile)
            }
        }
    }

    // ---------------- Selección ----------------

    fun select(id: String, additive: Boolean = false) {
        _state.value = _state.value.let { s ->
            val selection = if (additive) {
                if (id in s.selectedIds) s.selectedIds - id else s.selectedIds + id
            } else {
                setOf(id)
            }
            s.copy(selectedIds = selection)
        }
    }

    fun clearSelection() {
        _state.value = _state.value.copy(selectedIds = emptySet())
    }

    fun selectAll() {
        val page = _state.value.page ?: return
        _state.value = _state.value.copy(selectedIds = page.elements.map { it.id }.toSet())
    }

    // ---------------- Página ----------------

    fun selectPage(index: Int) {
        val s = _state.value
        val count = s.profile?.pages?.size ?: 0
        if (index in 0 until count) {
            _state.value = s.copy(pageIndex = index, selectedIds = emptySet())
        }
    }

    fun addPage() {
        edit { profile ->
            val page = RemotePage(name = "Página ${profile.pages.size + 1}", order = profile.pages.size)
            profile.copy(pages = profile.pages + page)
        }
        _state.value = _state.value.copy(pageIndex = (_state.value.profile?.pages?.size ?: 1) - 1)
    }

    fun renamePage(index: Int, name: String) = edit { profile ->
        profile.copy(
            pages = profile.pages.mapIndexed { i, page ->
                if (i == index) page.copy(name = name.ifBlank { "Página ${i + 1}" }) else page
            }
        )
    }

    fun deletePage(index: Int) {
        val profile = _state.value.profile ?: return
        if (profile.pages.size <= 1) {
            _state.value = _state.value.copy(message = "Debe existir al menos una página")
            return
        }
        edit { p ->
            p.copy(pages = p.pages.filterIndexed { i, _ -> i != index })
        }
        _state.value = _state.value.copy(pageIndex = index.coerceAtMost((profile.pages.size - 2).coerceAtLeast(0)))
    }

    fun duplicatePage(index: Int) = edit { p ->
        val page = p.pages.getOrNull(index) ?: return@edit p
        val copy = page.copy(
            id = UUID.randomUUID().toString(),
            name = "${page.name} (copia)",
            elements = page.elements.map { it.copy(id = UUID.randomUUID().toString()) }
        )
        p.copy(pages = p.pages.toMutableList().apply { add(index + 1, copy) })
    }

    fun movePage(from: Int, to: Int) {
        val size = _state.value.profile?.pages?.size ?: return
        if (from !in 0 until size || to !in 0 until size || from == to) return
        edit { p ->
            val list = p.pages.toMutableList()
            val item = list.removeAt(from)
            list.add(to, item)
            p.copy(pages = list.mapIndexed { i, page -> page.copy(order = i) })
        }
        _state.value = _state.value.copy(pageIndex = to)
    }

    // ---------------- Elementos ----------------

    fun moveBy(id: String, dxFraction: Float, dyFraction: Float) {
        mutateElement(id) { element ->
            element.copy(
                x = (element.x + dxFraction).coerceIn(0f, 1f - element.width),
                y = (element.y + dyFraction).coerceIn(0f, 1f - element.height)
            )
        }
    }

    fun setPosition(id: String, x: Float, y: Float) = mutateElement(id) { element ->
        element.copy(
            x = x.coerceIn(0f, 1f - element.width),
            y = y.coerceIn(0f, 1f - element.height)
        )
    }

    fun resizeBy(id: String, dw: Float, dh: Float, keepAspect: Boolean = false) {
        mutateElement(id) { element ->
            var w = (element.width + dw).coerceIn(0.04f, 1f - element.x)
            var h = (element.height + dh).coerceIn(0.04f, 1f - element.y)
            if (keepAspect) {
                val ratio = element.width / element.height
                h = (w / ratio).coerceAtMost(1f - element.y)
                w = (h * ratio).coerceAtMost(1f - element.x)
            }
            element.copy(width = w, height = h)
        }
    }

    fun setSize(id: String, w: Float, h: Float) = mutateElement(id) { element ->
        element.copy(
            width = w.coerceIn(0.04f, 1f - element.x),
            height = h.coerceIn(0.04f, 1f - element.y)
        )
    }

    fun setRotation(id: String, degrees: Float) = mutateElement(id) { it.copy(rotation = degrees) }

    fun updateElement(updated: RemoteElement) {
        val s = _state.value
        val profile = s.profile ?: return
        val page = s.page ?: return
        pushHistory(profile)
        val newPage = page.copy(
            elements = page.elements.map { if (it.id == updated.id) updated else it }
        )
        _state.value = s.copy(
            profile = profile.copy(
                pages = profile.pages.mapIndexed { i, p -> if (i == s.pageIndex) newPage else p },
                updatedAt = System.currentTimeMillis()
            ),
            dirty = true
        )
        refreshHistoryFlags()
    }

    fun addElement(element: RemoteElement) {
        edit { profile ->
            val s = _state.value
            val page = s.page ?: return@edit profile
            profile.copy(
                pages = profile.pages.mapIndexed { i, p ->
                    if (i == s.pageIndex) p.copy(elements = p.elements + element) else p
                }
            )
        }
        _state.value = _state.value.copy(selectedIds = setOf(element.id))
    }

    /**
     * Crea un botón vacío, lo selecciona y abre su editor: el flujo completo
     * (nombre → icono → código → probar → guardar) queda a un solo toque.
     */
    fun addButton() {
        val count = _state.value.page?.elements?.size ?: 0
        val style = _state.value.primarySelection?.style ?: ButtonStyle.DEFAULT
        val element = RemoteElement(
            type = ElementType.BUTTON,
            label = "Nuevo",
            x = 0.08f,
            y = ((count % 8) * 0.11f + 0.02f).coerceAtMost(0.85f),
            width = 0.2f,
            height = 0.124f,
            style = style.copy(shape = com.dilson.remoteir.domain.model.ButtonShape.CIRCLE),
            cells = listOf(
                RemoteCell(
                    role = CellRole.OK,
                    label = "Nuevo",
                    icon = "radio_button_unchecked",
                    command = CommandSpec()
                )
            )
        )
        addElement(element)
        _state.value = _state.value.copy(sheetElementId = element.id)
    }

    fun addComponent(type: ElementType) {
        val element = when (type) {
            ElementType.DPAD -> RemoteElement(
                type = ElementType.DPAD,
                label = "Cruceta",
                x = 0.2f, y = 0.2f, width = 0.6f, height = 0.35f,
                cells = listOf(
                    RemoteCell(role = CellRole.UP, icon = "keyboard_arrow_up"),
                    RemoteCell(role = CellRole.DOWN, icon = "keyboard_arrow_down"),
                    RemoteCell(role = CellRole.LEFT, icon = "keyboard_arrow_left"),
                    RemoteCell(role = CellRole.RIGHT, icon = "keyboard_arrow_right"),
                    RemoteCell(role = CellRole.OK, label = "OK", icon = "check")
                )
            )

            ElementType.NUMPAD -> RemoteElement(
                type = ElementType.NUMPAD,
                label = "Teclado",
                x = 0.05f, y = 0.6f, width = 0.9f, height = 0.3f,
                cells = (1..9).map { n ->
                    RemoteCell(role = n.toString(), label = n.toString(), icon = "")
                } + listOf(
                    RemoteCell(role = "band", label = "BAND", icon = ""),
                    RemoteCell(role = "0", label = "0", icon = ""),
                    RemoteCell(role = "eq", label = "EQ", icon = "")
                )
            )

            ElementType.ROCKER_V, ElementType.ROCKER_H -> RemoteElement(
                type = type,
                label = if (type == ElementType.ROCKER_V) "Volumen" else "Pista",
                x = 0.05f, y = 0.2f,
                width = if (type == ElementType.ROCKER_V) 0.15f else 0.5f,
                height = if (type == ElementType.ROCKER_V) 0.3f else 0.1f,
                cells = listOf(
                    RemoteCell(role = CellRole.PLUS, icon = "add"),
                    RemoteCell(role = CellRole.LABEL, label = "VOL"),
                    RemoteCell(role = CellRole.MINUS, icon = "remove")
                )
            )

            ElementType.MEDIA_ROW -> RemoteElement(
                type = ElementType.MEDIA_ROW,
                label = "Multimedia",
                x = 0.05f, y = 0.5f, width = 0.9f, height = 0.08f,
                cells = listOf(
                    RemoteCell(role = CellRole.SHUFFLE, icon = "shuffle"),
                    RemoteCell(role = CellRole.REWIND, icon = "fast_rewind"),
                    RemoteCell(role = CellRole.PLAY, icon = "play_arrow"),
                    RemoteCell(role = CellRole.FORWARD, icon = "fast_forward"),
                    RemoteCell(role = CellRole.REPEAT, icon = "repeat"),
                    RemoteCell(role = CellRole.STOP, icon = "stop")
                )
            )

            ElementType.LABEL -> RemoteElement(
                type = ElementType.LABEL,
                label = "Etiqueta",
                x = 0.2f, y = 0.45f, width = 0.6f, height = 0.05f
            )

            else -> RemoteElement(
                type = ElementType.BUTTON_ROW,
                label = "Fila",
                x = 0.05f, y = 0.05f, width = 0.9f, height = 0.08f,
                cells = List(3) { RemoteCell(role = "cell$it", label = "", icon = "circle") }
            )
        }
        addElement(element)
    }

    fun duplicateSelection() {
        val s = _state.value
        val page = s.page ?: return
        val copies = page.elements.filter { it.id in s.selectedIds }.map { element ->
            element.copy(
                id = UUID.randomUUID().toString(),
                x = (element.x + 0.02f).coerceAtMost(1f - element.width),
                y = (element.y + 0.02f).coerceAtMost(1f - element.height),
                cells = element.cells.map { it.copy(id = UUID.randomUUID().toString()) }
            )
        }
        if (copies.isEmpty()) return
        edit { profile ->
            profile.copy(
                pages = profile.pages.mapIndexed { i, p ->
                    if (i == s.pageIndex) p.copy(elements = p.elements + copies) else p
                }
            )
        }
        _state.value = _state.value.copy(selectedIds = copies.map { it.id }.toSet())
    }

    fun deleteSelection() {
        val s = _state.value
        if (s.selectedIds.isEmpty()) return
        edit { profile ->
            profile.copy(
                pages = profile.pages.mapIndexed { i, p ->
                    if (i == s.pageIndex) {
                        p.copy(elements = p.elements.filterNot { it.id in s.selectedIds })
                    } else {
                        p
                    }
                }
            )
        }
        _state.value = _state.value.copy(selectedIds = emptySet())
    }

    fun toggleLock(id: String) = mutateElement(id) { it.copy(locked = !it.locked) }

    fun toggleHidden(id: String) = mutateElement(id) { it.copy(hidden = !it.hidden) }

    fun bringToFront(id: String) = mutateElement(id) { element ->
        val maxZ = _state.value.page?.elements?.maxOfOrNull { it.zIndex } ?: 0
        element.copy(zIndex = maxZ + 1)
    }

    fun sendToBack(id: String) = mutateElement(id) { element ->
        val minZ = _state.value.page?.elements?.minOfOrNull { it.zIndex } ?: 0
        element.copy(zIndex = minZ - 1)
    }

    // ---------------- Alineación ----------------

    enum class HorizontalAlign { LEFT, CENTER, RIGHT }
    enum class VerticalAlign { TOP, MIDDLE, BOTTOM }

    fun alignHorizontal(align: HorizontalAlign) {
        val s = _state.value
        val page = s.page ?: return
        val targets = page.elements.filter { it.id in s.selectedIds && !it.locked }
        if (targets.isEmpty()) return
        edit { profile ->
            profile.copy(
                pages = profile.pages.mapIndexed { i, p ->
                    if (i != s.pageIndex) p else p.copy(
                        elements = p.elements.map { element ->
                            if (element.id !in s.selectedIds || element.locked) element
                            else when (align) {
                                HorizontalAlign.LEFT -> element.copy(x = 0f)
                                HorizontalAlign.CENTER -> element.copy(x = (1f - element.width) / 2f)
                                HorizontalAlign.RIGHT -> element.copy(x = 1f - element.width)
                            }
                        }
                    )
                }
            )
        }
    }

    fun alignVertical(align: VerticalAlign) {
        val s = _state.value
        edit { profile ->
            profile.copy(
                pages = profile.pages.mapIndexed { i, p ->
                    if (i != s.pageIndex) p else p.copy(
                        elements = p.elements.map { element ->
                            if (element.id !in s.selectedIds || element.locked) element
                            else when (align) {
                                VerticalAlign.TOP -> element.copy(y = 0f)
                                VerticalAlign.MIDDLE -> element.copy(y = (1f - element.height) / 2f)
                                VerticalAlign.BOTTOM -> element.copy(y = 1f - element.height)
                            }
                        }
                    )
                }
            )
        }
    }

    /** Distribuye horizontalmente los elementos seleccionados. */
    fun distributeHorizontally() {
        val s = _state.value
        val page = s.page ?: return
        val targets = page.elements.filter { it.id in s.selectedIds }.sortedBy { it.x }
        if (targets.size < 3) {
            _state.value = s.copy(message = "Selecciona al menos 3 elementos")
            return
        }
        val total = targets.sumOf { it.width.toDouble() }.toFloat()
        val gap = (1f - total) / (targets.size - 1)
        var cursor = 0f
        val positions = targets.associate { element ->
            val position = cursor
            cursor += element.width + gap
            element.id to position
        }
        edit { profile ->
            profile.copy(
                pages = profile.pages.mapIndexed { i, p ->
                    if (i != s.pageIndex) p else p.copy(
                        elements = p.elements.map { element ->
                            positions[element.id]?.let { element.copy(x = it.coerceAtLeast(0f)) } ?: element
                        }
                    )
                }
            )
        }
    }

    // ---------------- Estilos masivos ----------------

    fun applyStyleToSelection(transform: (ButtonStyle) -> ButtonStyle) {
        val s = _state.value
        if (s.selectedIds.isEmpty()) return
        edit { profile ->
            profile.copy(
                pages = profile.pages.mapIndexed { i, p ->
                    if (i != s.pageIndex) p else p.copy(
                        elements = p.elements.map { element ->
                            if (element.id in s.selectedIds) {
                                element.copy(style = transform(element.style))
                            } else {
                                element
                            }
                        }
                    )
                }
            )
        }
    }

    fun applyStyleToPage(transform: (ButtonStyle) -> ButtonStyle) {
        val s = _state.value
        edit { profile ->
            profile.copy(
                pages = profile.pages.mapIndexed { i, p ->
                    if (i != s.pageIndex) p else p.copy(
                        elements = p.elements.map { it.copy(style = transform(it.style)) }
                    )
                }
            )
        }
    }

    fun applyStyleToAll(transform: (ButtonStyle) -> ButtonStyle) {
        edit { profile ->
            profile.copy(
                pages = profile.pages.map { page ->
                    page.copy(elements = page.elements.map { it.copy(style = transform(it.style)) })
                }
            )
        }
    }

    // ---------------- Historial ----------------

    private fun pushHistory(profile: RemoteProfile) {
        undoStack.addLast(profile)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        refreshHistoryFlags()
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        val current = _state.value.profile
        if (current != null) redoStack.addLast(current)
        _state.value = _state.value.copy(profile = previous, dirty = true)
        refreshHistoryFlags()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        val current = _state.value.profile
        if (current != null) undoStack.addLast(current)
        _state.value = _state.value.copy(profile = next, dirty = true)
        refreshHistoryFlags()
    }

    private fun refreshHistoryFlags() {
        _state.value = _state.value.copy(
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )
    }

    // ---------------- Persistencia ----------------

    fun save(onDone: () -> Unit) {
        val profile = _state.value.profile ?: return
        viewModelScope.launch {
            container.remoteRepository.saveProfile(
                profile.copy(updatedAt = System.currentTimeMillis())
            )
            _state.value = _state.value.copy(dirty = false, message = "Diseño guardado")
            onDone()
        }
    }

    fun cancel() {
        _state.value = _state.value.copy(dirty = false)
    }

    fun resetToDefault() {
        pushHistory(_state.value.profile ?: return)
        _state.value = _state.value.copy(
            profile = com.dilson.remoteir.domain.model.DefaultRemoteFactory.create(),
            pageIndex = 0,
            selectedIds = emptySet(),
            dirty = true
        )
    }

    fun openSheet(elementId: String?) {
        _state.value = _state.value.copy(sheetElementId = elementId)
    }

    fun openIconPicker(elementId: String?) {
        _state.value = _state.value.copy(iconPickerForElementId = elementId)
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    // ---------------- Internos ----------------

    private fun mutateElement(id: String, transform: (RemoteElement) -> RemoteElement) {
        val s = _state.value
        val profile = s.profile ?: return
        val page = s.page ?: return
        val target = page.elements.firstOrNull { it.id == id } ?: return
        val newPage = page.copy(
            elements = page.elements.map { if (it.id == id) transform(target) else it }
        )
        _state.value = s.copy(
            profile = profile.copy(
                pages = profile.pages.mapIndexed { i, p -> if (i == s.pageIndex) newPage else p },
                updatedAt = System.currentTimeMillis()
            ),
            dirty = true
        )
    }

    /** Aplica una transformación al perfil registrando un paso de historial. */
    private fun edit(transform: (RemoteProfile) -> RemoteProfile) {
        val s = _state.value
        val profile = s.profile ?: return
        pushHistory(profile)
        _state.value = s.copy(
            profile = transform(profile).copy(updatedAt = System.currentTimeMillis()),
            dirty = true
        )
    }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { EditorViewModel(container) }
        }
    }
}
