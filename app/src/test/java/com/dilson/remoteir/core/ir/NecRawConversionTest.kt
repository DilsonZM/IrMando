package com.dilson.remoteir.core.ir

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La conversión NEC ↔ RAW tiene que ser exacta: el RAW generado debe reproducir
 * la misma señal que la trama NEC y, al decodificarlo, recuperar el mismo código.
 */
class NecRawConversionTest {

    private val encoder = NecEncoder()

    private fun nec(hex: String) = IrSignal.Nec(
        value = NecCode.parseFrame(hex).getOrThrow(),
        bitOrder = NecBitOrder.MSB_FIRST
    )

    @Test
    fun `NEC a RAW produce una senal con cabecera y cierre correctos`() {
        val pattern = encoder.encode(nec("807F12ED"))
        val text = RawEncoder.toText(pattern)

        assertEquals(67, pattern.size)
        assertEquals(9000, pattern.first())
        assertEquals(560, pattern.last())
        // 67 valores con separación simple.
        assertEquals(67, text.split(' ').size)
    }

    @Test
    fun `el RAW generado se puede transmitir`() {
        val pattern = encoder.encode(nec("807F12ED"))
        assertTrue(RawEncoder.isValid(pattern))
    }

    @Test
    fun `ida y vuelta NEC a RAW a NEC conserva la trama`() {
        val codes = listOf(
            "807F12ED", "807F10EF", "807FD02F", "807F52AD", "807FE21D",
            "807F28D7", "807FA25D", "807F58A7", "807FC03F"
        )
        codes.forEach { hex ->
            val pattern = encoder.encode(nec(hex))
            val text = RawEncoder.toText(pattern)
            val decoded = RawEncoder.decodeNecMsbFirst(text)
            assertNotNull("No se pudo decodificar $hex", decoded)
            assertEquals(hex, NecCode.toHex(decoded!!))
        }
    }

    @Test
    fun `un RAW ajeno a NEC no se decodifica`() {
        // Tiempos que no siguen el patrón marca/espacio NEC.
        assertNull(RawEncoder.decodeNecMsbFirst("9000 4500"))
        assertNull(RawEncoder.decodeNecMsbFirst(""))
    }

    @Test
    fun `la deteccion LSB recupera la trama cuando el orden es invertido`() {
        val hex = "807F12ED"
        val frame = NecCode.parseFrame(hex).getOrThrow()
        val pattern = encoder.encode(
            IrSignal.Nec(frame, bitOrder = NecBitOrder.LSB_FIRST)
        )
        val text = RawEncoder.toText(pattern)

        // Decodificando en LSB se recupera la trama original.
        val asLsb = RawEncoder.decodeNecLsbFirst(text)
        assertNotNull("El decodificador LSB debe reconocer la captura", asLsb)
        assertEquals(hex, NecCode.toHex(asLsb!!))
    }
}
