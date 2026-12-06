package com.dilson.remoteir.core.ir

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Evento emitido tras cada intento de transmisión. */
data class IrFeedback(
    val hex: String?,
    val success: Boolean,
    val message: String?,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Gestor único de transmisión.
 *
 * - Serializa todas las transmisiones con un [Mutex] para evitar envíos
 *   simultáneos (el emisor es un recurso exclusivo).
 * - Cancela cualquier repetición en curso antes de un nuevo envío.
 * - Expone el resultado para dar respuesta visual discreta en la interfaz.
 *
 * IMPORTANTE: que `ConsumerIrManager` acepte la transmisión no confirma que el
 * equipo físico haya reaccionado. La confirmación real solo la puede dar el
 * usuario observando el dispositivo.
 */
class IrTransmissionManager(
    private val transmitter: IrTransmitter,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    private val encoder = NecEncoder()
    private val mutex = Mutex()

    private var repeatJob: Job? = null
    private var activeButtonId: String? = null

    private val _feedback = MutableSharedFlow<IrFeedback>(extraBufferCapacity = 8)
    val feedback: SharedFlow<IrFeedback> = _feedback.asSharedFlow()

    private val _isTransmitting = MutableStateFlow(false)
    val isTransmitting: StateFlow<Boolean> = _isTransmitting.asStateFlow()

    /** Estado del hardware, refrescado bajo demanda. */
    fun availability(): IrAvailability = transmitter.availability()

    /** Patrón que se enviaría para una señal (útil para diagnóstico). */
    fun patternOf(signal: IrSignal): IntArray = when (signal) {
        is IrSignal.Nec -> encoder.encode(signal)
        is IrSignal.Raw -> signal.pattern
    }

    /** Envía una señal una sola vez fuera del hilo principal. */
    suspend fun transmit(signal: IrSignal): Result<Unit> = mutex.withLock {
        stopRepeatLocked()
        _isTransmitting.value = true
        try {
            when (signal) {
                is IrSignal.Nec -> {
                    val pattern = encoder.encode(signal)
                    val times = signal.repeats.coerceIn(1, MAX_REPEATS)
                    var result: Result<Unit> = Result.success(Unit)
                    repeat(times) {
                        result = transmitter.transmit(signal.frequency, pattern)
                        if (result.isFailure) return@repeat
                        if (it < times - 1) activeSleep(NecEncoder.REPEAT_INTERVAL_MS)
                    }
                    report(signal, result)
                    result
                }

                is IrSignal.Raw -> {
                    val times = signal.repeats.coerceIn(1, MAX_REPEATS)
                    var result: Result<Unit> = Result.success(Unit)
                    repeat(times) {
                        result = transmitter.transmit(signal.frequency, signal.pattern)
                        if (result.isFailure) return@repeat
                        if (it < times - 1) activeSleep(NecEncoder.REPEAT_INTERVAL_MS)
                    }
                    report(signal, result)
                    result
                }
            }
        } finally {
            _isTransmitting.value = false
        }
    }

    /**
     * Inicia repetición mientras el usuario mantiene pulsado un botón.
     * La primera trama se envía de inmediato.
     */
    fun startRepeating(signal: IrSignal, buttonId: String? = null) {
        IrTxRecorder.mark("startRepeating")
        stopRepeating()
        activeButtonId = buttonId
        repeatJob = scope.launch {
            _isTransmitting.value = true
            try {
                mutex.withLock {
                    val initial = when (signal) {
                        is IrSignal.Nec -> encoder.encode(signal)
                        is IrSignal.Raw -> signal.pattern
                    }
                    val result = transmitter.transmit(signal.frequency, initial)
                    report(signal, result)
                    if (result.isFailure) return@withLock

                    while (isActive) {
                        activeSleep(NecEncoder.REPEAT_INTERVAL_MS)
                        IrTxRecorder.mark("repeat-tick")
                        val repeatPattern = when (signal) {
                            is IrSignal.Nec -> encoder.encodeRepeat(signal)
                            is IrSignal.Raw -> signal.pattern
                        }
                        val repeatResult = transmitter.transmit(signal.frequency, repeatPattern)
                        IrTxRecorder.record(
                            (signal as? IrSignal.Nec)?.hex ?: "RAW-repeat",
                            repeatResult.isSuccess
                        )
                        if (repeatResult.isFailure) {
                            report(signal, repeatResult)
                            break
                        }
                    }
                }
            } finally {
                _isTransmitting.value = false
            }
        }
    }

    /** Detiene la repetición activa (soltar botón, segundo plano, editor...). */
    fun stopRepeating() {
        repeatJob?.cancel()
        repeatJob = null
        activeButtonId = null
        _isTransmitting.value = false
    }

    fun activeRepeatButtonId(): String? = activeButtonId

    private suspend fun stopRepeatLocked() {
        repeatJob?.cancel()
        repeatJob = null
        activeButtonId = null
    }

    private suspend fun report(signal: IrSignal, result: Result<Unit>) {
        val hex = when (signal) {
            is IrSignal.Nec -> signal.hex
            is IrSignal.Raw -> null
        }
        // Registro verificable (solo en builds de depuración).
        IrTxRecorder.record(hex ?: "RAW", result.isSuccess)
        _feedback.emit(
            IrFeedback(
                hex = hex,
                success = result.isSuccess,
                message = result.exceptionOrNull()?.message
            )
        )
    }

    private suspend fun activeSleep(millis: Long) {
        delay(millis)
    }

    companion object {
        private const val MAX_REPEATS = 10
    }
}
