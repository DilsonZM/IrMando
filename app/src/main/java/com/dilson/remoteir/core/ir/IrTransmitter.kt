package com.dilson.remoteir.core.ir

import android.content.Context
import android.hardware.ConsumerIrManager

/** Estado del hardware infrarrojo del teléfono. */
data class IrAvailability(
    val hasService: Boolean,
    val hasEmitter: Boolean,
    val carrierFrequencies: List<IntRange>
) {
    val isUsable: Boolean get() = hasService && hasEmitter
}

/** Abstracción del emisor infrarrojo para permitir pruebas y otros backends. */
interface IrTransmitter {
    fun availability(): IrAvailability
    fun transmit(frequency: Int, pattern: IntArray): Result<Unit>
}

/**
 * Implementación real sobre [ConsumerIrManager].
 * Las transmisiones se ejecutan fuera del hilo principal.
 */
class AndroidIrTransmitter(context: Context) : IrTransmitter {

    private val manager: ConsumerIrManager? =
        context.applicationContext.getSystemService(Context.CONSUMER_IR_SERVICE)
            as? ConsumerIrManager

    override fun availability(): IrAvailability {
        val service = manager
        if (service == null) {
            return IrAvailability(hasService = false, hasEmitter = false, carrierFrequencies = emptyList())
        }
        val emitter = runCatching { service.hasIrEmitter() }.getOrDefault(false)
        val ranges = if (emitter) {
            runCatching {
                service.carrierFrequencies
                    ?.map { it.minFrequency..it.maxFrequency }
                    ?.toList()
                    .orEmpty()
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        return IrAvailability(hasService = true, hasEmitter = emitter, carrierFrequencies = ranges)
    }

    override fun transmit(frequency: Int, pattern: IntArray): Result<Unit> {
        val service = manager
            ?: return Result.failure(IllegalStateException("El teléfono no expone ConsumerIrManager"))
        if (!runCatching { service.hasIrEmitter() }.getOrDefault(false)) {
            return Result.failure(IllegalStateException("El teléfono no tiene emisor infrarrojo"))
        }
        if (pattern.isEmpty()) {
            return Result.failure(IllegalArgumentException("Patrón vacío"))
        }
        return runCatching {
            service.transmit(frequency, pattern)
        }.recoverCatching { error ->
            throw IllegalStateException("Error de transmisión IR: ${error.message}", error)
        }
    }
}
