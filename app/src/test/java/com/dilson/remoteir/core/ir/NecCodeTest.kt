package com.dilson.remoteir.core.ir

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NecCodeTest {

    @Test
    fun `complemento es XOR 0xFF`() {
        assertEquals(0xED, NecCode.complementByte(0x12))
        assertEquals(0x2F, NecCode.complementByte(0xD0))
        assertEquals(0x7F, NecCode.complementByte(0x80))
    }

    @Test
    fun `volumen mas genera la trama 807F12ED`() {
        val frame = NecCode.buildFrame(NecCode.DEFAULT_HEADER, 0x12)
        assertEquals(0x807F12EDL, frame)
        assertEquals("807F12ED", NecCode.toHex(frame))
    }

    @Test
    fun `todas las tramas del perfil tienen complemento valido`() {
        val codes = listOf(
            "807F12ED", "807F10EF", "807FD02F", "807F0AF5", "807F7A85",
            "807FE817", "807F52AD", "807FE21D", "807FC03F", "807FA25D",
            "807F18E7", "807F22DD", "807FF00F", "807F8A75", "807F50AF",
            "807F7887", "807F708F", "807FCA35", "807F58A7", "807F807F",
            "807F02FD", "807FC837", "807FA857", "807FB847", "807F9867"
        )
        codes.forEach { hex ->
            val value = hex.toLong(16)
            assertTrue("Complemento inválido en $hex", NecCode.hasValidComplement(value))
        }
    }

    @Test
    fun `extrae cabecera comando y complemento`() {
        val value = 0x807F12EDL
        assertEquals(0x807F, NecCode.headerOf(value))
        assertEquals(0x12, NecCode.commandOf(value))
        assertEquals(0xED, NecCode.complementOf(value))
    }

    @Test
    fun `decimal sin signo no desborda Int`() {
        val value = 0x807F12EDL
        val decimal = NecCode.toUnsignedDecimal(value)
        assertEquals(2155811565L, decimal)
        assertTrue("Debe superar Int.MAX_VALUE", decimal > Int.MAX_VALUE.toLong())
    }

    @Test
    fun `parsea hexadecimal decimal y byte suelto`() {
        assertEquals(0x807F12EDL, NecCode.parseFrame("807F12ED").getOrThrow())
        assertEquals(0x807F12EDL, NecCode.parseFrame("0x807F12ED").getOrThrow())
        assertEquals(0x807F12EDL, NecCode.parseFrame("80 7F 12 ED").getOrThrow())
        assertEquals(0x807F12EDL, NecCode.parseFrame("2155811565").getOrThrow())
        // Un solo byte usa la cabecera por defecto y se lee como hexadecimal.
        assertEquals(0x807F12EDL, NecCode.parseFrame("12").getOrThrow())
        assertEquals("807F18E7", NecCode.toHex(NecCode.parseFrame("18", 0x807F).getOrThrow()))
        // Tres cifras se interpretan como decimal.
        assertEquals("807F12ED", NecCode.toHex(NecCode.parseFrame("018").getOrThrow()))
    }

    @Test
    fun `rechaza codigos invalidos`() {
        assertTrue(NecCode.parseFrame("").isFailure)
        assertTrue(NecCode.parseFrame("ZZZZ").isFailure)
        assertTrue(NecCode.parseFrame("807F12").isFailure)
    }

    @Test
    fun `parsea byte de comando en hex y decimal`() {
        assertEquals(0x12, NecCode.parseCommandByte("12").getOrThrow())
        assertEquals(0xD0, NecCode.parseCommandByte("D0").getOrThrow())
        // Tres cifras se leen en decimal.
        assertEquals(18, NecCode.parseCommandByte("018").getOrThrow())
        assertTrue(NecCode.parseCommandByte("300").isFailure)
    }

    @Test
    fun `formatea bytes con dos digitos`() {
        assertEquals("0A", NecCode.byteToHex(0x0A))
        assertEquals("FF", NecCode.byteToHex(0xFF))
        assertEquals("00", NecCode.byteToHex(0))
    }
}

class NecEncoderTest {

    private val encoder = NecEncoder()

    @Test
    fun `la trama NEC tiene 67 valores y tiempos nominales`() {
        val pattern = encoder.encode(IrSignal.Nec(0x807F12EDL))
        assertEquals(67, pattern.size)
        assertEquals(NecEncoder.HEADER_MARK, pattern[0])
        assertEquals(NecEncoder.HEADER_SPACE, pattern[1])
        assertEquals(NecEncoder.TRAILING_MARK, pattern.last())
    }

    @Test
    fun `un bit 1 usa espacio de 1690 y un bit 0 de 560`() {
        // 0xFFFFFFFF equivale a 32 bits a 1 en cualquier orden.
        val ones = encoder.encode(IrSignal.Nec(0xFFFFFFFFL, bitOrder = NecBitOrder.MSB_FIRST))
        val onesSpaces = (0 until 32).map { ones[3 + it * 2] }
        assertTrue(onesSpaces.all { it == NecEncoder.ONE_SPACE })

        val zeros = encoder.encode(IrSignal.Nec(0x00000000L, bitOrder = NecBitOrder.MSB_FIRST))
        val zeroSpaces = (0 until 32).map { zeros[3 + it * 2] }
        assertTrue(zeroSpaces.all { it == NecEncoder.ZERO_SPACE })
    }

    @Test
    fun `el orden de bits cambia el patron generado`() {
        val value = 0x807F12EDL
        val msb = encoder.encode(IrSignal.Nec(value, bitOrder = NecBitOrder.MSB_FIRST))
        val lsb = encoder.encode(IrSignal.Nec(value, bitOrder = NecBitOrder.LSB_FIRST))
        assertFalse("MSB y LSB deben diferir", msb.contentEquals(lsb))
        assertEquals(msb.size, lsb.size)
    }

    @Test
    fun `volumen mas produce 32 bits decodificables de vuelta`() {
        val value = 0x807F12EDL
        val pattern = encoder.encode(IrSignal.Nec(value, bitOrder = NecBitOrder.MSB_FIRST))
        var decoded = 0L
        for (index in 0 until 32) {
            val space = pattern[3 + index * 2]
            decoded = (decoded shl 1) or if (space == NecEncoder.ONE_SPACE) 1L else 0L
        }
        assertEquals("807F12ED", NecCode.toHex(decoded))
    }

    @Test
    fun `la repeticion NEC usa 9000 y 2250`() {
        val repeat = encoder.encodeRepeat(IrSignal.Nec(0x807F12EDL))
        assertEquals(3, repeat.size)
        assertEquals(9000, repeat[0])
        assertEquals(2250, repeat[1])
    }
}

class RawEncoderTest {

    @Test
    fun `parsea el patron de una captura real`() {
        val raw = "8892 4446 572 1638 572 546 572 546"
        val pattern = RawEncoder.parse(raw).getOrThrow()
        assertEquals(8, pattern.size)
        assertEquals(8892, pattern[0])
        assertEquals(4446, pattern[1])
    }

    @Test
    fun `la captura real decodifica como 807FE817 en MSB-first`() {
        val raw = "8892 4446 572 1638 572 546 572 546 546 546 572 546 572 546 546 546 " +
            "572 546 572 546 572 1638 572 1638 572 1638 546 1664 546 1664 546 1664 " +
            "546 1664 546 1664 546 1664 546 1664 546 546 572 1638 572 546 572 546 " +
            "572 546 546 546 572 546 572 546 546 1664 546 546 572 1638 572 1638 572 " +
            "1638 572 39728 8918 2210 546 39728"
        val pattern = RawEncoder.parse(raw).getOrThrow()
        var value = 0L
        var index = 2
        var bits = 0
        while (index + 1 < pattern.size && bits < 32) {
            val mark = pattern[index]
            val space = pattern[index + 1]
            if (mark !in 300..1200) break
            value = (value shl 1) or if (space > 1000) 1L else 0L
            index += 2
            bits++
        }
        assertEquals(32, bits)
        assertEquals("807FE817", NecCode.toHex(value))
    }

    @Test
    fun `rechaza valores no positivos`() {
        assertTrue(RawEncoder.parse("100 0 200").isFailure)
        assertTrue(RawEncoder.parse("100 -5 200").isFailure)
        assertTrue(RawEncoder.parse("").isFailure)
    }

    @Test
    fun `serializa y reparsea sin perdidas`() {
        val pattern = intArrayOf(9000, 4500, 560, 1690, 560, 560)
        val text = RawEncoder.toText(pattern)
        val parsed = RawEncoder.parse(text).getOrThrow()
        assertTrue(pattern.contentEquals(parsed))
    }
}

class LaboratoryGeneratorTest {

    @Test
    fun `genera las 256 tramas con complemento correcto`() {
        val frames = (0..255).map { NecCode.buildFrame(NecCode.DEFAULT_HEADER, it) }
        assertEquals(256, frames.size)
        assertEquals(256, frames.toSet().size)
        frames.forEach { frame ->
            assertTrue(NecCode.hasValidComplement(frame))
            assertEquals(0x807F, NecCode.headerOf(frame))
        }
    }

    @Test
    fun `el byte 12 corresponde al volumen mas`() {
        val frame = NecCode.buildFrame(NecCode.DEFAULT_HEADER, 0x12)
        assertEquals("807F12ED", NecCode.toHex(frame))
    }
}
