package com.dilson.remoteir.data.serialization

import com.dilson.remoteir.core.ir.NecCode
import com.dilson.remoteir.domain.model.DefaultRemoteFactory
import com.dilson.remoteir.domain.model.IrProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IrBlasterImportTest {

    private fun readResource(name: String): String =
        javaClass.classLoader!!.getResourceAsStream(name)!!
            .bufferedReader()
            .use { it.readText() }

    private fun parse(name: String): IrBlasterExport =
        AppJson.instance.decodeFromString(
            IrBlasterExport.serializer(),
            readResource(name)
        )

    @Test
    fun `importa el control final con 32 botones`() {
        val export = parse("SoundStream_VR651B_Final.json")
        assertEquals("irblaster.share", export.schema)
        assertEquals(1, export.remotes.size)
        assertEquals(32, export.remotes[0].buttons.size)
        assertEquals("SoundStream VR-651B Final", export.remotes[0].name)
    }

    @Test
    fun `el control importado conserva codigos y capturas raw`() {
        val profile = IrBlasterMapper.toProfile(parse("SoundStream_VR651B_Final.json").remotes[0])
        val cells = profile.pages.flatMap { page -> page.elements.flatMap { it.cells } }
        assertEquals(32, cells.size)

        val nec = cells.count { it.command.protocol == IrProtocol.NEC }
        val raw = cells.count { it.command.protocol == IrProtocol.RAW }
        assertEquals(3, raw)
        assertTrue("Debe haber códigos NEC importados", nec >= 20)
    }

    @Test
    fun `volumen mas importado coincide con 807F12ED`() {
        val profile = IrBlasterMapper.toProfile(parse("SoundStream_VR651B_Final.json").remotes[0])
        val cells = profile.pages.flatMap { page -> page.elements.flatMap { it.cells } }
        val volumeUp = cells.firstOrNull {
            it.command.sourceId.startsWith("e02c077b")
        }
        assertNotNull("Debe existir el botón Vol +", volumeUp)
        assertEquals("807F12ED", volumeUp!!.command.hex.uppercase())
    }

    @Test
    fun `las capturas raw se conservan y decodifican como MSB-first`() {
        val profile = IrBlasterMapper.toProfile(parse("SoundStream_VR651B_Final.json").remotes[0])
        val cells = profile.pages.flatMap { page -> page.elements.flatMap { it.cells } }
        val raws = cells.filter { it.command.protocol == IrProtocol.RAW }

        val scan = raws.firstOrNull { it.command.sourceId.startsWith("8e3da57f") }
        assertNotNull(scan)
        assertEquals("807FE817", scan!!.command.alternativeHex)

        val random = raws.firstOrNull { it.command.sourceId.startsWith("72eaf65f") }
        assertNotNull(random)
        assertEquals("807FE21D", random!!.command.alternativeHex)
    }

    @Test
    fun `todas las tramas nec importadas tienen complemento valido`() {
        val profile = IrBlasterMapper.toProfile(parse("SoundStream_VR651B_Final.json").remotes[0])
        val cells = profile.pages.flatMap { page -> page.elements.flatMap { it.cells } }
        cells.filter { it.command.protocol == IrProtocol.NEC && it.command.hex.isNotBlank() }
            .forEach { cell ->
                val value = NecCode.parseFrame(cell.command.hex).getOrThrow()
                assertTrue(
                    "Complemento inválido en ${cell.command.hex}",
                    NecCode.hasValidComplement(value)
                )
            }
    }

    @Test
    fun `importa el control de navegacion con 22 botones`() {
        val export = parse("SoundStream_Navegacion_IR.json")
        assertEquals(1, export.remotes.size)
        assertEquals(22, export.remotes[0].buttons.size)
    }

    @Test
    fun `exportar y reimportar conserva el numero de botones`() {
        val profile = DefaultRemoteFactory.create()
        val export = IrBlasterMapper.fromProfile(profile)
        val expected = profile.pages.sumOf { page -> page.elements.sumOf { it.cells.size } }
        val exportedButtons = export.remotes[0].buttons.size
        assertEquals(expected, exportedButtons)

        val reimported = IrBlasterMapper.toProfile(export.remotes[0])
        val reimportedCells = reimported.pages.sumOf { it.elements.sumOf { e -> e.cells.size } }
        assertEquals(exportedButtons, reimportedCells)
    }

    @Test
    fun `exportar conserva el codigo de volumen mas`() {
        val export = IrBlasterMapper.fromProfile(DefaultRemoteFactory.create())
        val volumeUp = export.remotes[0].buttons.firstOrNull {
            it.protocolParams?.hex?.uppercase() == "807F12ED"
        }
        assertNotNull("El export debe contener Volumen +", volumeUp)
        assertEquals(
            NecCode.buildFrame(0x807F, 0x12),
            volumeUp!!.code
        )
    }

    @Test
    fun `los json nativos se serializan de ida y vuelta`() {
        val profile = DefaultRemoteFactory.create()
        val text = AppJson.instance.encodeToString(
            com.dilson.remoteir.domain.model.RemoteProfile.serializer(),
            profile
        )
        val restored = AppJson.instance.decodeFromString(
            com.dilson.remoteir.domain.model.RemoteProfile.serializer(),
            text
        )
        assertEquals(profile.pages.size, restored.pages.size)
        assertEquals(
            profile.pages.sumOf { it.elements.size },
            restored.pages.sumOf { it.elements.size }
        )
        assertEquals(profile.name, restored.name)
    }
}
