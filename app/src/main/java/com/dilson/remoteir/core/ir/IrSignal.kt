package com.dilson.remoteir.core.ir

import kotlinx.serialization.Serializable

/** Orden de emisión de bits de una trama NEC. */
@Serializable
enum class NecBitOrder {
    /** Estándar NEC: bit menos significativo primero. */
    LSB_FIRST,

    /** Bit más significativo primero (algunos emisores propietarios). */
    MSB_FIRST
}

/**
 * Señal infrarroja lista para transmitir.
 *
 * Se modela como un tipo sellado para que el motor distinga claramente entre
 * una trama NEC calculada y una captura RAW original del mando.
 */
sealed interface IrSignal {

    val frequency: Int

    /**
     * Trama NEC de 32 bits. [value] contiene la trama completa
     * (cabecera + comando + complemento), por ejemplo 0x807F12ED.
     */
    data class Nec(
        val value: Long,
        override val frequency: Int = DEFAULT_FREQUENCY,
        val bitOrder: NecBitOrder = NecBitOrder.LSB_FIRST,
        val repeats: Int = 1
    ) : IrSignal {

        /** Representación hexadecimal canónica de 8 dígitos. */
        val hex: String get() = NecCode.toHex(value)

        companion object {
            const val DEFAULT_FREQUENCY = 38_000
        }
    }

    /**
     * Captura RAW en microsegundos. El primer elemento es una marca (encendido).
     */
    data class Raw(
        val pattern: IntArray,
        override val frequency: Int = 38_000,
        val repeats: Int = 1
    ) : IrSignal {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Raw) return false
            return frequency == other.frequency &&
                repeats == other.repeats &&
                pattern.contentEquals(other.pattern)
        }

        override fun hashCode(): Int {
            var result = pattern.contentHashCode()
            result = 31 * result + frequency
            result = 31 * result + repeats
            return result
        }
    }
}
