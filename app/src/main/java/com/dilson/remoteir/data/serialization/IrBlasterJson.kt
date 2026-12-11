package com.dilson.remoteir.data.serialization

import com.dilson.remoteir.core.ir.NecCode
import com.dilson.remoteir.domain.model.ButtonShape
import com.dilson.remoteir.domain.model.ButtonStyle
import com.dilson.remoteir.domain.model.CellRole
import com.dilson.remoteir.domain.model.CommandSource
import com.dilson.remoteir.domain.model.CommandSpec
import com.dilson.remoteir.domain.model.ElementType
import com.dilson.remoteir.domain.model.IrProtocol
import com.dilson.remoteir.domain.model.RemoteCell
import com.dilson.remoteir.domain.model.RemoteElement
import com.dilson.remoteir.domain.model.RemotePage
import com.dilson.remoteir.domain.model.RemoteProfile
import com.dilson.remoteir.domain.model.VerificationState
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.util.UUID

/**
 * Compatibilidad con el formato de IR Blaster (`irblaster.share`, versión 1).
 *
 * Se conservan todos los campos desconocidos en [IrBlasterButton.extra] para no
 * perder información que todavía no se interpreta.
 */
@Serializable
data class IrBlasterExport(
    val schema: String = "irblaster.share",
    val version: Int = 1,
    val kind: String = "collection",
    val remotes: List<IrBlasterRemote> = emptyList()
)

@Serializable
data class IrBlasterRemote(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Control",
    val buttons: List<IrBlasterButton> = emptyList(),
    val useNewStyle: Boolean = true
)

@Serializable
data class IrBlasterButton(
    val id: String = UUID.randomUUID().toString(),
    val code: Long? = null,
    val rawData: String? = null,
    val frequency: Int? = null,
    val protocol: String? = null,
    val protocolParams: IrBlasterProtocolParams? = null,
    val necBitOrder: String? = null,
    val image: String = "",
    val isImage: Boolean = false,
    val iconCodePoint: Int? = null,
    val iconFontFamily: String? = null,
    val iconFontPackage: String? = null,
    val iconColor: Long? = null,
    val buttonColor: Long? = null,
    /** Campos no interpretados que se conservan tal cual. */
    val extra: Map<String, JsonElement> = emptyMap()
)

@Serializable
data class IrBlasterProtocolParams(
    val hex: String? = null,
    val address: String? = null,
    val command: String? = null,
    val extra: Map<String, JsonElement> = emptyMap()
)

/**
 * Conversión entre el formato de IR Blaster y el modelo de dominio.
 */
/** Descripción de función lista para exportar (vacía si no aporta nada). */
private fun com.dilson.remoteir.domain.model.RemoteCell.functionDescriptionIfAny(): String? =
    functionName.trim()
        .takeIf { it.isNotBlank() && it != label && it != role && it.length <= 48 }

object IrBlasterMapper {

    /**
     * Iconos FontAwesome observados en los exports del propietario, traducidos
     * al catálogo Material Symbols incluido en la aplicación.
     */
    private val fontAwesomeToMaterial = mapOf(
        0xF011 to "power_settings_new",   // power off
        0xF015 to "home",                 // home
        0xF027 to "volume_down",          // volume down
        0xF028 to "volume_up",            // volume up
        0xF131 to "volume_off",           // volume off
        0xF137 to "chevron_left",         // chevron left
        0xF138 to "chevron_right",
        0xF048 to "play_arrow",
        0xF04C to "play_arrow",
        0xF04D to "pause",
        0xF04E to "stop",
        0xF04A to "fast_forward",
        0xF04B to "fast_rewind",
        0xF051 to "skip_previous",
        0xF052 to "skip_next",
        0xF074 to "shuffle",
        0xF079 to "repeat",
        0xF028 + 0 to "volume_up"
    )

    private fun materialIconFor(codePoint: Int?, family: String?): String {
        if (codePoint == null) return ""
        if (family?.contains("Material", ignoreCase = true) == true) {
            // Los codepoints de MaterialIcons coinciden con Material Symbols en
            // la mayoría de iconos clásicos; si no existe se usa un fallback.
            return when (codePoint) {
                0xE88A -> "menu"
                0xE5D2 -> "menu"
                else -> ""
            }
        }
        return fontAwesomeToMaterial[codePoint] ?: ""
    }

    /** Convierte un botón importado en el estilo de la aplicación. */
    private fun styleOf(button: IrBlasterButton): ButtonStyle {
        val iconColor = button.iconColor?.let { it and 0xFFFFFFFFL } ?: 0xFFFFFFFF
        val background = button.buttonColor?.let { it and 0xFFFFFFFFL } ?: 0xFF282D35
        return ButtonStyle.DEFAULT.copy(
            shape = ButtonShape.ROUNDED_RECT,
            backgroundColor = background,
            iconColor = iconColor,
            textColor = iconColor,
            iconSize = 24f
        )
    }

    /**
     * Convierte un botón a especificación de comando.
     * Prioridad: protocolo NEC explícito > código decimal > captura RAW.
     */
    private fun commandOf(button: IrBlasterButton): CommandSpec {
        val frequency = button.frequency ?: 38_000
        val bitOrder = when (button.necBitOrder?.uppercase()) {
            "MSB", "MSB_FIRST" -> com.dilson.remoteir.core.ir.NecBitOrder.MSB_FIRST
            else -> com.dilson.remoteir.core.ir.NecBitOrder.MSB_FIRST
        }

        val hexFromParams = button.protocolParams?.hex?.takeIf { it.isNotBlank() }
        if (hexFromParams != null) {
            val frame = NecCode.parseFrame(hexFromParams).getOrNull()
            if (frame != null) {
                return CommandSpec(
                    protocol = IrProtocol.NEC,
                    hex = NecCode.toHex(frame),
                    frequency = frequency,
                    bitOrder = bitOrder,
                    source = CommandSource.IR_BLASTER,
                    state = VerificationState.UNTESTED,
                    sourceId = button.id
                )
            }
        }

        val code = button.code
        if (code != null && code > 0) {
            val value = code and NecCode.MASK_32
            val raw = button.rawData?.takeIf { it.isNotBlank() }
            if (raw != null) {
                // Ambos presentes: se conserva la captura RAW y se anota el
                // hexadecimal calculado como alternativa.
                return CommandSpec(
                    protocol = IrProtocol.RAW,
                    rawPattern = raw,
                    frequency = frequency,
                    source = CommandSource.RAW_CAPTURE,
                    state = VerificationState.UNTESTED,
                    sourceId = button.id,
                    alternativeHex = NecCode.toHex(value),
                    notes = "Código decimal ${value} (0x${NecCode.toHex(value)})"
                )
            }
            return CommandSpec(
                protocol = IrProtocol.NEC,
                hex = NecCode.toHex(value),
                frequency = frequency,
                bitOrder = bitOrder,
                source = CommandSource.IR_BLASTER,
                state = VerificationState.UNTESTED,
                sourceId = button.id,
                notes = if (button.image.isNotBlank()) button.image else ""
            )
        }

        val raw = button.rawData
        if (raw != null && raw.isNotBlank()) {
            // Se conserva la captura original y se anota el hexadecimal que
            // resulta de decodificarla en MSB-first, solo como referencia.
            val decoded = com.dilson.remoteir.core.ir.RawEncoder.decodeNecMsbFirst(raw)
            return CommandSpec(
                protocol = IrProtocol.RAW,
                rawPattern = raw,
                frequency = frequency,
                source = CommandSource.RAW_CAPTURE,
                state = VerificationState.UNTESTED,
                sourceId = button.id,
                alternativeHex = decoded?.let(NecCode::toHex).orEmpty(),
                notes = if (button.image.isNotBlank()) button.image else ""
            )
        }

        return CommandSpec(state = VerificationState.UNTESTED, sourceId = button.id)
    }

    private fun labelOf(button: IrBlasterButton): String {
        val image = button.image?.takeIf { it.isNotBlank() && !it.contains('/') && it.length <= 24 }
        return image ?: ""
    }

    /**
     * Descripción de la función enviada en `image`.
     * Se aceptan textos de hasta 48 caracteres; los iconos se distinguen
     * porque no contienen espacios ni barras.
     */
    private fun descriptionOf(button: IrBlasterButton): String {
        val image = button.image?.trim().orEmpty()
        if (image.isEmpty()) return ""
        if (image.contains('/') || image.length > 48) return ""
        return image
    }

    /** Convierte un control de IR Blaster en un perfil de la aplicación. */
    fun toProfile(remote: IrBlasterRemote): RemoteProfile {
        val columns = 4
        val cellWidth = 0.215f
        val cellHeight = 0.108f
        val gapX = 0.017f
        val gapY = 0.022f
        val startX = 0.04f
        val startY = 0.02f
        val perPage = 26

        val chunks = remote.buttons.chunked(perPage)
        val pages = chunks.mapIndexed { pageIndex, chunk ->
            RemotePage(
                name = if (pageIndex == 0) "Principal" else "Página ${pageIndex + 1}",
                order = pageIndex,
                elements = chunk.mapIndexed { index, button ->
                    val column = index % columns
                    val row = index / columns
                    RemoteElement(
                        type = ElementType.BUTTON,
                        label = labelOf(button),
                        x = (startX + column * (cellWidth + gapX)).coerceAtMost(1f - cellWidth),
                        y = (startY + row * (cellHeight + gapY)).coerceAtMost(1f - cellHeight),
                        width = cellWidth,
                        height = cellHeight,
                        style = styleOf(button),
                        cells = listOf(
                            RemoteCell(
                                role = CellRole.OK,
                                label = labelOf(button),
                                icon = materialIconFor(button.iconCodePoint, button.iconFontFamily),
                                functionName = descriptionOf(button),
                                command = commandOf(button)
                            )
                        )
                    )
                }
            )
        }.ifEmpty {
            listOf(RemotePage(name = "Principal", order = 0))
        }

        return RemoteProfile(
            id = UUID.randomUUID().toString(),
            name = remote.name,
            model = "",
            isDefault = false,
            pages = pages
        )
    }

    fun toProfile(export: IrBlasterExport, index: Int = 0): RemoteProfile? {
        val remote = export.remotes.getOrNull(index) ?: return null
        return toProfile(remote)
    }

    /** Convierte un perfil al formato de IR Blaster. */
    fun fromProfile(profile: RemoteProfile): IrBlasterExport {
        val buttons = profile.pages.flatMap { page ->
            page.elements.flatMap { element ->
                val cells = element.cells.ifEmpty { listOf(RemoteCell()) }
                cells.map { cell ->
                    val command = cell.command
                    val hex = command.hex.takeIf { it.isNotBlank() }
                    val frame = hex?.let { NecCode.parseFrame(it).getOrNull() }
                    IrBlasterButton(
                        id = if (command.sourceId.isNotBlank()) command.sourceId else UUID.randomUUID().toString(),
                        code = frame?.let { NecCode.toUnsignedDecimal(it) },
                        rawData = command.rawPattern.takeIf { it.isNotBlank() },
                        frequency = command.frequency,
                        protocol = if (command.protocol == IrProtocol.NEC) "nec" else null,
                        protocolParams = frame?.let { IrBlasterProtocolParams(hex = NecCode.toHex(it)) },
                        necBitOrder = if (command.bitOrder == com.dilson.remoteir.core.ir.NecBitOrder.MSB_FIRST) {
                            "msb"
                        } else {
                            "lsb"
                        },
                        // El campo `image` transporta la descripción de la
                        // función: así al reimportar se sabe qué es el botón.
                        image = cell.functionDescriptionIfAny()
                            ?: cell.label.ifBlank { element.label },
                        isImage = false,
                        iconColor = element.style.iconColor,
                        buttonColor = element.style.backgroundColor
                    )
                }
            }
        }
        return IrBlasterExport(
            remotes = listOf(
                IrBlasterRemote(
                    id = profile.id,
                    name = "${profile.name} ${profile.model}".trim(),
                    buttons = buttons
                )
            )
        )
    }
}
