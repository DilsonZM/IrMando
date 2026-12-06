package com.dilson.remoteir.ui.editor

import com.dilson.remoteir.core.ir.RawEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifica que el campo de código acepte indistintamente una trama NEC o una
 * captura RAW pegada a mano desde cualquier fuente.
 */
class CodePasteDetectionTest {

    private val rawCapture =
        "8892 4446 572 1638 572 546 572 546 546 546 572 546 572 546 546 546 572 " +
            "546 572 546 572 1638 572 1638 572 1638 546 1664 546 1664 546 1664 546 " +
            "1664 546 1664 546 1664 546 1664 546 546 572 1638 572 546 572 546 572 " +
            "546 546 546 572 546 572 546 546 1664 546 546 572 1638 572 1638 572 1638 " +
            "572 39728 8918 2210 546 39728"

    @Test
    fun `una captura RAW se reconoce como RAW`() {
        assertTrue(looksLikeRaw(rawCapture))
    }

    @Test
    fun `una trama NEC no se confunde con RAW`() {
        assertFalse(looksLikeRaw("807F12ED"))
        assertFalse(looksLikeRaw("0x807F12ED"))
        assertFalse(looksLikeRaw("80 7F 12 ED"))
        assertFalse(looksLikeRaw("12"))
        assertFalse(looksLikeRaw("2155811565"))
    }

    @Test
    fun `RAW con separadores alternativos se normaliza`() {
        val messy = "8892,4446;572\n1638|572  546,572;546"
        assertEquals("8892 4446 572 1638 572 546 572 546", normalizeRaw(messy))
    }

    @Test
    fun `el RAW normalizado se puede transmitir`() {
        val normalized = normalizeRaw(rawCapture)
        val pattern = RawEncoder.parse(normalized).getOrThrow()
        assertEquals(72, pattern.size)
        assertTrue(RawEncoder.isValid(pattern))
    }

    @Test
    fun `texto con palabras no se toma por RAW`() {
        assertFalse(looksLikeRaw("hola mundo esto no es una captura"))
        assertFalse(looksLikeRaw("8892 4446 abc 1638"))
    }

    @Test
    fun `pocos valores no se consideran RAW`() {
        assertFalse(looksLikeRaw("9000 4500"))
        assertFalse(looksLikeRaw("9000 4500 560 1690"))
    }
}
