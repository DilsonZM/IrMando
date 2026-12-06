package com.dilson.remoteir.core.ir

/**
 * Codificador NEC 32 bits.
 *
 * Tiempos nominales (microsegundos):
 *  - Cabecera: 9000 / 4500
 *  - Bit 0:    560 / 560
 *  - Bit 1:    560 / 1690
 *  - Cierre:   560
 */
class NecEncoder {

    fun encode(signal: IrSignal.Nec): IntArray {
        val bits = when (signal.bitOrder) {
            NecBitOrder.LSB_FIRST -> 0 until 32
            NecBitOrder.MSB_FIRST -> 31 downTo 0
        }
        val pattern = IntArray(2 + 32 * 2 + 1)
        var index = 0
        pattern[index++] = HEADER_MARK
        pattern[index++] = HEADER_SPACE
        for (bitIndex in bits) {
            val bit = (signal.value ushr bitIndex) and 1L
            pattern[index++] = BIT_MARK
            pattern[index++] = if (bit == 1L) ONE_SPACE else ZERO_SPACE
        }
        pattern[index] = TRAILING_MARK
        return pattern
    }

    /** Trama de repetición NEC: cabecera de 9000/2250 y pulso final. */
    fun encodeRepeat(signal: IrSignal.Nec): IntArray = intArrayOf(
        HEADER_MARK,
        REPEAT_SPACE,
        TRAILING_MARK
    )

    companion object {
        const val HEADER_MARK = 9000
        const val HEADER_SPACE = 4500
        const val BIT_MARK = 560
        const val ZERO_SPACE = 560
        const val ONE_SPACE = 1690
        const val TRAILING_MARK = 560
        const val REPEAT_SPACE = 2250

        /** Intervalo entre tramas de repetición (ms), ~108 ms NEC. */
        const val REPEAT_INTERVAL_MS = 110L
    }
}
