package com.dilson.remoteir.ui.remote

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.dilson.remoteir.AppContainer
import com.dilson.remoteir.core.ir.IrAvailability
import com.dilson.remoteir.core.ir.IrFeedback
import com.dilson.remoteir.data.preferences.AppSettings
import com.dilson.remoteir.domain.model.RemoteCell
import com.dilson.remoteir.domain.model.RemoteElement
import com.dilson.remoteir.domain.model.RemoteProfile
import com.dilson.remoteir.domain.model.VerificationState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map

/** Estado de la pantalla del control. */
data class RemoteUiState(
    val loading: Boolean = true,
    val profiles: List<RemoteProfile> = emptyList(),
    val activeProfile: RemoteProfile? = null,
    val pageIndex: Int = 0,
    val settings: AppSettings = AppSettings(),
    val ir: IrAvailability = IrAvailability(false, false, emptyList()),
    val feedback: IrFeedback? = null,
    val feedbackCounter: Int = 0
)

class RemoteViewModel(private val container: AppContainer) : ViewModel() {

    private val haptics = com.dilson.remoteir.ui.components.Haptics(container.context)

    private val feedbackState = MutableStateFlow<IrFeedback?>(null)
    private val feedbackCounter = MutableStateFlow(0)
    private val irState = MutableStateFlow(container.irManager.availability())
    private val requestedPage = MutableStateFlow<Int?>(null)

    val state: StateFlow<RemoteUiState> = combine(
        container.remoteRepository.observeProfiles(),
        container.settingsRepository.settings,
        feedbackState,
        feedbackCounter,
        requestedPage
    ) { profiles, settings, feedback, counter, overridePage ->
        val active = profiles.firstOrNull { it.id == settings.activeProfileId }
            ?: profiles.firstOrNull { it.isDefault }
            ?: profiles.firstOrNull()
        val pageCount = active?.pages?.size ?: 0
        val page = (overridePage ?: settings.lastPageIndex)
            .coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        RemoteUiState(
            loading = false,
            profiles = profiles,
            activeProfile = active,
            pageIndex = page,
            settings = settings,
            ir = irState.value,
            feedback = feedback,
            feedbackCounter = counter
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        RemoteUiState()
    )

    init {
        viewModelScope.launch {
            container.irManager.feedback.collect { event ->
                feedbackState.value = event
                feedbackCounter.value += 1
            }
        }
    }

    fun selectProfile(id: String) {
        viewModelScope.launch { container.settingsRepository.setActiveProfile(id) }
        requestedPage.value = 0
    }

    fun selectPage(index: Int) {
        requestedPage.value = index
        viewModelScope.launch { container.settingsRepository.setLastPage(index) }
    }

    fun refreshIrAvailability() {
        irState.value = container.irManager.availability()
    }

    fun onPress(element: RemoteElement, cell: RemoteCell) {
        if (element.hapticEnabled) {
            haptics.tick(state.value.settings.hapticStrength)
        }
        val signal = cell.command.toSignal() ?: return
        if (element.repeatOnHold) {
            container.irManager.startRepeating(signal, cell.id)
        } else {
            viewModelScope.launch {
                container.irManager.transmit(signal)
            }
        }
    }

    fun onRelease(element: RemoteElement, cell: RemoteCell) {
        if (element.repeatOnHold) {
            container.irManager.stopRepeating()
        }
    }

    fun stopTransmission() {
        container.irManager.stopRepeating()
    }

    fun clearFeedback() {
        feedbackState.value = null
    }

    /** Guarda un comando confirmado desde el laboratorio directamente en el perfil. */
    fun markCellState(
        profile: RemoteProfile,
        elementId: String,
        cellId: String,
        newState: VerificationState
    ) {
        val updated = profile.copy(
            pages = profile.pages.map { page ->
                page.copy(
                    elements = page.elements.map { element ->
                        if (element.id != elementId) element
                        else element.copy(
                            cells = element.cells.map { cell ->
                                if (cell.id != cellId) cell
                                else cell.copy(command = cell.command.copy(state = newState))
                            }
                        )
                    }
                )
            },
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch { container.remoteRepository.saveProfile(updated) }
    }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { RemoteViewModel(container) }
        }
    }
}

/** Lienzo que posiciona los elementos según coordenadas relativas. */
@Composable
fun RemoteCanvas(
    elements: List<RemoteElement>,
    actions: ElementActions,
    modifier: Modifier = Modifier,
    interactive: Boolean = true
) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val width = maxWidth
        val height = maxHeight
        elements.sortedBy { it.zIndex }.forEach { element ->
            if (element.hidden) return@forEach
            Box(
                modifier = Modifier
                    .offset(x = width * element.x, y = height * element.y)
                    .size(width = width * element.width, height = height * element.height)
                    .rotate(element.rotation)
            ) {
                ElementView(
                    element = element,
                    actions = actions,
                    modifier = Modifier.fillMaxSize(),
                    interactive = interactive
                )
            }
        }
    }
}
