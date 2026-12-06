package com.dilson.remoteir.domain.model

import com.dilson.remoteir.core.ir.NecBitOrder

/**
 * Códigos del Soundstream VR-651B.
 *
 * Orden de bits: las capturas RAW del export de IR Blaster decodifican
 * correctamente en orden MSB-first (por ejemplo 8e3da57f -> 807FE817), por lo
 * que el perfil usa [NecBitOrder.MSB_FIRST] para reproducir las señales que ya
 * funcionan en el equipo.
 *
 * Solo los códigos de la tabla confirmada por el propietario se marcan como
 * [VerificationState.CONFIRMED]. El resto queda como candidato pendiente y
 * conserva su alternativa cuando los documentos discrepan.
 */
object SoundstreamCodes {

    const val VOL_UP = "807F12ED"
    const val VOL_DOWN = "807FAA55" // export: icono volume-down
    const val MODE = "807F10EF"
    const val MUTE = "807FD02F"
    const val BASS_BRIGHT = "807F0AF5"
    const val LOUDNESS = "807F7A85"
    const val SCAN_AMS = "807FE817"
    const val PLAY_PAUSE = "807F52AD"
    const val RANDOM = "807FE21D"
    const val REPEAT_AB = "807FC03F"
    const val REWIND = "807FA857"
    const val FORWARD = "807FC837"
    const val MENU_OSD = "807F02FD"
    const val POWER_EXPORT = "807F28D7"
    const val POWER_DOC = "807F807F"
    const val HOME = "807FF807"
    const val BACK_LEFT = "807F9A65"
    const val NAV_UP = "807F9867"
    const val NAV_DOWN = "807F8877"
    const val NEXT = "807FB847"
    const val PREVIOUS = "807F48B7"
    const val STOP_CANDIDATE = "807F00FF"
    const val FOLDER_PLUS = "807FB847"
    const val FOLDER_MINUS = "807F48B7"

    val DIGITS = mapOf(
        0 to "807FA25D",
        1 to "807F18E7",
        2 to "807F22DD",
        3 to "807FF00F",
        4 to "807F8A75",
        5 to "807F50AF",
        6 to "807F7887",
        7 to "807F708F",
        8 to "807FCA35",
        9 to "807F58A7"
    )

    /** Capturas RAW originales conservadas del export de IR Blaster. */
    val RAW_CAPTURES = listOf(
        RawCapture(
            id = "8e3da57f",
            decodedMsb = "807FE817",
            data = "8892 4446 572 1638 572 546 572 546 546 546 572 546 572 546 546 546 572 546 572 546 572 1638 572 1638 572 1638 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 546 572 1638 572 546 572 546 572 546 546 546 572 546 572 546 546 1664 546 546 572 1638 572 1638 572 1638 572 39728 8918 2210 546 39728"
        ),
        RawCapture(
            id = "1c3bfa4c",
            decodedMsb = "807FD827",
            data = "8892 4446 546 1664 546 546 572 546 572 546 546 546 572 546 572 546 546 572 546 546 572 1638 572 1638 572 1638 572 1638 572 1638 572 1638 572 1638 572 1638 572 1638 572 546 572 1638 572 1638 546 572 546 546 572 546 572 546 546 546 572 1638 572 546 572 546 546 1664 546 1664 546 1664 546 39676 8866 2210 572 39676"
        ),
        RawCapture(
            id = "72eaf65f",
            decodedMsb = "807FE21D",
            data = "8892 4446 572 1638 572 546 546 546 572 546 572 546 546 572 546 546 572 546 572 546 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 1664 546 546 572 546 572 546 546 1664 546 546 572 546 572 546 546 546 572 1638 572 1638 572 1638 572 546 572 1638 572 39676 8892 2210 546 39676"
        )
    )

    data class RawCapture(val id: String, val decodedMsb: String, val data: String)
}

/** Construye el perfil Soundstream VR-651B por defecto. */
object DefaultRemoteFactory {

    private val CONFIRMED = VerificationState.CONFIRMED
    private val PENDING = VerificationState.PENDING
    private val UNTESTED = VerificationState.UNTESTED

    private fun nec(
        hex: String,
        state: VerificationState,
        alternative: String = "",
        sourceId: String = "",
        notes: String = ""
    ): CommandSpec = if (hex.isBlank()) {
        CommandSpec(state = state, notes = notes, sourceId = sourceId)
    } else {
        CommandSpec.nec(
            hex = hex,
            state = state,
            source = if (sourceId.isNotBlank()) CommandSource.IR_BLASTER else CommandSource.MANUAL,
            alternativeHex = alternative,
            sourceId = sourceId,
            notes = notes,
            bitOrder = NecBitOrder.MSB_FIRST
        )
    }

    private fun cell(
        role: String,
        label: String,
        icon: String,
        command: CommandSpec
    ) = RemoteCell(role = role, label = label, icon = icon, command = command)

    private fun button(
        label: String,
        icon: String,
        command: CommandSpec,
        x: Float,
        y: Float,
        width: Float = 0.2f,
        height: Float = 0.1f,
        style: ButtonStyle = ButtonStyle.DEFAULT,
        shape: ButtonShape = ButtonShape.ROUNDED_RECT
    ) = RemoteElement(
        type = ElementType.BUTTON,
        label = label,
        x = x,
        y = y,
        width = width,
        height = height,
        style = style.copy(shape = shape),
        cells = listOf(cell(CellRole.OK, label, icon, command))
    )

    fun create(): RemoteProfile {
        val principal = RemotePage(
            name = "Principal",
            order = 0,
            elements = listOf(
                // Fila 1: encendido / fuente / silencio
                RemoteElement(
                    type = ElementType.BUTTON_ROW,
                    label = "Fila superior",
                    x = 0.05f, y = 0.012f, width = 0.90f, height = 0.072f,
                    cells = listOf(
                        cell(
                            "power", "", "power_settings_new",
                            nec(
                                SoundstreamCodes.POWER_EXPORT, PENDING,
                                alternative = SoundstreamCodes.POWER_DOC,
                                sourceId = "ddfc0d8e",
                                notes = "El export usa 807F28D7; el documento indica 807F807F."
                            )
                        ),
                        cell(
                            "source", "", "devices",
                            nec(SoundstreamCodes.MODE, CONFIRMED, sourceId = "23612a54")
                        ),
                        cell(
                            "mute", "", "volume_off",
                            nec(SoundstreamCodes.MUTE, CONFIRMED, sourceId = "18bde737")
                        )
                    )
                ),
                // Fila 2: Home / lista / atrás
                RemoteElement(
                    type = ElementType.BUTTON_ROW,
                    label = "Fila navegación",
                    x = 0.05f, y = 0.098f, width = 0.90f, height = 0.072f,
                    cells = listOf(
                        cell(
                            "home", "", "home",
                            nec(SoundstreamCodes.HOME, PENDING, sourceId = "32c282ca")
                        ),
                        cell(
                            "files", "", "folder",
                            nec("", UNTESTED, notes = "Función pendiente de descubrir")
                        ),
                        cell(
                            "back", "", "arrow_back",
                            nec(
                                SoundstreamCodes.BACK_LEFT, PENDING, sourceId = "a90c3045",
                                notes = "Candidato por icono chevron-left del export."
                            )
                        )
                    )
                ),
                // Balancín de volumen
                RemoteElement(
                    type = ElementType.ROCKER_V,
                    label = "Volumen",
                    x = 0.012f, y = 0.205f, width = 0.15f, height = 0.34f,
                    cells = listOf(
                        cell(
                            CellRole.PLUS, "VOL +", "add",
                            nec(SoundstreamCodes.VOL_UP, CONFIRMED, sourceId = "e02c077b")
                        ),
                        cell(CellRole.LABEL, "VOL", "", CommandSpec()),
                        cell(
                            CellRole.MINUS, "VOL -", "remove",
                            nec(
                                SoundstreamCodes.VOL_DOWN, PENDING, sourceId = "b314187e",
                                notes = "El documento describe Vol- como captura RAW."
                            )
                        )
                    )
                ),
                // Cruceta
                RemoteElement(
                    type = ElementType.DPAD,
                    label = "Cruceta",
                    x = 0.19f, y = 0.195f, width = 0.62f, height = 0.36f,
                    cells = listOf(
                        cell(
                            CellRole.UP, "", "keyboard_arrow_up",
                            nec(
                                SoundstreamCodes.NAV_UP, PENDING, sourceId = "28c8b5af",
                                notes = "El propietario ya tiene arriba funcional; confirmar asignación."
                            )
                        ),
                        cell(CellRole.DOWN, "", "keyboard_arrow_down",
                            nec(
                                SoundstreamCodes.NAV_DOWN, PENDING, sourceId = "929d2f9f",
                                notes = "El propietario ya tiene abajo funcional; confirmar asignación."
                            )
                        ),
                        cell(CellRole.LEFT, "", "keyboard_arrow_left",
                            nec("", UNTESTED, notes = "Dirección izquierda pendiente")
                        ),
                        cell(CellRole.RIGHT, "", "keyboard_arrow_right",
                            nec("", UNTESTED, notes = "Dirección derecha pendiente")
                        ),
                        cell(CellRole.OK, "OK", "check", nec("", UNTESTED, notes = "Enter pendiente"))
                    )
                ),
                // Balancín de pista
                RemoteElement(
                    type = ElementType.ROCKER_V,
                    label = "Pista",
                    x = 0.838f, y = 0.205f, width = 0.15f, height = 0.34f,
                    cells = listOf(
                        cell(
                            CellRole.PLUS, "PISTA +", "skip_next",
                            nec(
                                SoundstreamCodes.NEXT, PENDING, sourceId = "2c122cbb",
                                notes = "Icono angle-double-right del export."
                            )
                        ),
                        cell(CellRole.LABEL, "PISTA", "", CommandSpec()),
                        cell(
                            CellRole.MINUS, "PISTA -", "skip_previous",
                            nec(
                                SoundstreamCodes.PREVIOUS, PENDING, sourceId = "c6f40584",
                                notes = "Icono angle-double-left del export."
                            )
                        )
                    )
                ),
                // Controles multimedia
                RemoteElement(
                    type = ElementType.MEDIA_ROW,
                    label = "Multimedia",
                    x = 0.05f, y = 0.583f, width = 0.90f, height = 0.07f,
                    cells = listOf(
                        cell(
                            CellRole.SHUFFLE, "", "shuffle",
                            nec(SoundstreamCodes.RANDOM, CONFIRMED, sourceId = "44007c5c")
                        ),
                        cell(
                            CellRole.REWIND, "", "fast_rewind",
                            nec(SoundstreamCodes.REWIND, CONFIRMED, sourceId = "")
                        ),
                        cell(
                            CellRole.PLAY, "", "play_arrow",
                            nec(SoundstreamCodes.PLAY_PAUSE, CONFIRMED, sourceId = "894864df")
                        ),
                        cell(
                            CellRole.FORWARD, "", "fast_forward",
                            nec(SoundstreamCodes.FORWARD, CONFIRMED, sourceId = "")
                        ),
                        cell(
                            CellRole.REPEAT, "", "repeat",
                            nec(SoundstreamCodes.REPEAT_AB, CONFIRMED, sourceId = "e4c13c9e")
                        ),
                        cell(
                            CellRole.STOP, "", "stop",
                            nec(
                                SoundstreamCodes.STOP_CANDIDATE, PENDING, sourceId = "485b38ad",
                                notes = "El documento indica que Stop es captura RAW."
                            )
                        )
                    )
                ),
                // Teclado numérico
                RemoteElement(
                    type = ElementType.NUMPAD,
                    label = "Teclado",
                    x = 0.05f, y = 0.665f, width = 0.90f, height = 0.30f,
                    cells = buildList {
                        for (digit in 1..9) {
                            add(
                                cell(
                                    digit.toString(), digit.toString(), "",
                                    nec(SoundstreamCodes.DIGITS.getValue(digit), CONFIRMED)
                                )
                            )
                        }
                        add(cell("band", "BAND", "", nec("", UNTESTED, notes = "Band pendiente")))
                        add(
                            cell(
                                "0", "0", "",
                                nec(SoundstreamCodes.DIGITS.getValue(0), CONFIRMED)
                            )
                        )
                        add(cell("eq", "EQ", "", nec("", UNTESTED, notes = "EQ pendiente")))
                    }
                )
            )
        )

        val functions = RemotePage(
            name = "Funciones",
            order = 1,
            elements = buildFunctionGrid()
        )

        val rawPage = RemotePage(
            name = "Capturas RAW",
            order = 2,
            elements = SoundstreamCodes.RAW_CAPTURES.mapIndexed { index, capture ->
                button(
                    label = "RAW ${capture.id.take(4)}",
                    icon = "sensors",
                    command = CommandSpec.raw(
                        pattern = capture.data,
                        state = PENDING,
                        sourceId = capture.id,
                        notes = "Decodifica como ${capture.decodedMsb} en MSB-first."
                    ),
                    x = 0.05f + (index % 2) * 0.475f,
                    y = 0.03f + (index / 2) * 0.16f,
                    width = 0.45f,
                    height = 0.13f
                )
            }
        )

        return RemoteProfile(
            name = "Soundstream",
            model = "VR-651B",
            isDefault = true,
            pages = listOf(principal, functions, rawPage)
        )
    }

    private fun buildFunctionGrid(): List<RemoteElement> {
        data class Fn(
            val label: String,
            val icon: String,
            val command: CommandSpec
        )

        val entries = listOf(
            Fn("Bluetooth", "bluetooth", nec("", UNTESTED, notes = "Desconectar/parear por descubrir")),
            Fn("Desconectar BT", "bluetooth_disabled", nec("", UNTESTED)),
            Fn("Contestar", "call", nec("", UNTESTED)),
            Fn("Colgar", "call_end", nec("", UNTESTED)),
            Fn("USB", "usb", nec("", UNTESTED)),
            Fn("Radio", "radio", nec("", UNTESTED)),
            Fn("DVD", "album", nec("", UNTESTED)),
            Fn("Audio", "audiotrack", nec("", UNTESTED)),
            Fn("Video", "movie", nec("", UNTESTED)),
            Fn("Fotos", "photo_library", nec("", UNTESTED)),
            Fn("Setup", "settings", nec(SoundstreamCodes.MENU_OSD, CONFIRMED, sourceId = "ae36dcdb")),
            Fn("Menu", "menu", nec(SoundstreamCodes.MENU_OSD, CONFIRMED, sourceId = "ae36dcdb")),
            Fn("Return", "undo", nec(SoundstreamCodes.BACK_LEFT, PENDING)),
            Fn("Carpetas", "folder_open", nec(SoundstreamCodes.FOLDER_PLUS, PENDING)),
            Fn("Scan / AMS", "search", nec(SoundstreamCodes.SCAN_AMS, CONFIRMED, sourceId = "00178c79")),
            Fn("Loudness", "volume_up", nec(SoundstreamCodes.LOUDNESS, CONFIRMED, sourceId = "b0f188bf")),
            Fn("Brillo", "brightness_6", nec(SoundstreamCodes.BASS_BRIGHT, CONFIRMED, sourceId = "55ef1746")),
            Fn("Ecualizador", "equalizer", nec(SoundstreamCodes.BASS_BRIGHT, CONFIRMED)),
            Fn("Rep A-B", "repeat", nec(SoundstreamCodes.REPEAT_AB, CONFIRMED)),
            Fn("Expulsar", "eject", nec("", UNTESTED)),
            Fn("Aleatorio", "shuffle", nec(SoundstreamCodes.RANDOM, CONFIRMED)),
            Fn("Loud ON/OFF", "graphic_eq", nec(SoundstreamCodes.LOUDNESS, CONFIRMED)),
            Fn("Bajo / Brillo", "tune", nec(SoundstreamCodes.BASS_BRIGHT, CONFIRMED)),
            Fn("Power", "power_settings_new", nec(SoundstreamCodes.POWER_EXPORT, PENDING))
        )

        val columns = 4
        val cellWidth = 0.205f
        val cellHeight = 0.105f
        val gapX = 0.027f
        val gapY = 0.028f
        val startX = 0.05f
        val startY = 0.02f

        return entries.mapIndexed { index, fn ->
            val column = index % columns
            val row = index / columns
            button(
                label = fn.label,
                icon = fn.icon,
                command = fn.command,
                x = startX + column * (cellWidth + gapX),
                y = startY + row * (cellHeight + gapY),
                width = cellWidth,
                height = cellHeight
            )
        }
    }
}
