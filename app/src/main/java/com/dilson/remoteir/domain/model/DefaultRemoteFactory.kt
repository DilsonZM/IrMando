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
        command: CommandSpec,
        functionName: String = "",
        mediaRole: MediaRole = MediaRole.NONE
    ) = RemoteCell(
        role = role,
        label = label,
        icon = icon,
        functionName = functionName.ifBlank { label },
        mediaRole = mediaRole,
        command = command
    )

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

    // ---- Estilos del mando físico ----

    /** Encendido: círculo rojo. */
    private val powerStyle = ButtonStyle(
        shape = ButtonShape.CIRCLE,
        backgroundColor = 0xFFFF3045,
        iconColor = 0xFFFFFFFF,
        textColor = 0xFFFFFFFF,
        borderColor = 0xFF8E1424,
        borderWidth = 1.5f,
        iconSize = 30f,
        contentMode = ContentMode.ICON_ONLY
    )

    /** Fuente: rectángulo redondeado ancho. */
    private val sourceStyle = ButtonStyle(
        shape = ButtonShape.ROUNDED_RECT,
        backgroundColor = 0xFF2A3038,
        borderColor = 0xFF3E4551,
        cornerRadius = 24f,
        iconSize = 26f,
        contentMode = ContentMode.ICON_ONLY
    )

    /** Silencio: círculo neutro. */
    private val muteStyle = ButtonStyle(
        shape = ButtonShape.CIRCLE,
        backgroundColor = 0xFF2A3038,
        borderColor = 0xFF3E4551,
        iconSize = 27f,
        contentMode = ContentMode.ICON_ONLY
    )

    /** Home / Lista / Atrás: círculos pequeños. */
    private val navStyle = ButtonStyle(
        shape = ButtonShape.CIRCLE,
        backgroundColor = 0xFF1F242B,
        borderColor = 0xFF363D47,
        iconSize = 23f,
        contentMode = ContentMode.ICON_ONLY
    )

    /** Balancines laterales. */
    private val rockerStyle = ButtonStyle(
        shape = ButtonShape.ROUNDED_RECT,
        backgroundColor = 0xFF272D36,
        borderColor = 0xFF3B424D,
        cornerRadius = 26f,
        iconSize = 26f,
        contentMode = ContentMode.ICON_ONLY
    )

    /** Cruceta. */
    private val dpadStyle = ButtonStyle(
        shape = ButtonShape.CIRCLE,
        backgroundColor = 0xFF232830,
        borderColor = 0xFF3A414C,
        borderWidth = 1.5f,
        iconSize = 26f,
        contentMode = ContentMode.ICON_ONLY
    )

    /** Teclado numérico: teclas circulares. */
    private val numpadStyle = ButtonStyle(
        shape = ButtonShape.CIRCLE,
        backgroundColor = 0xFF252B33,
        borderColor = 0xFF3A414C,
        iconColor = 0xFFFFFFFF,
        textColor = 0xFFFFFFFF,
        fontSize = 18f,
        fontWeight = 500,
        contentMode = ContentMode.TEXT_ONLY
    )

    private fun circle(
        label: String,
        icon: String,
        command: CommandSpec,
        x: Float,
        y: Float,
        size: Float,
        style: ButtonStyle,
        functionName: String = ""
    ) = RemoteElement(
        type = ElementType.BUTTON,
        label = label,
        x = x,
        y = y,
        width = size,
        // Para una forma circular el alto debe ser cuadrado en píxeles:
        // el lienzo es 0,62 veces más alto que ancho (alto = ancho / 0,62).
        height = size * CANVAS_ASPECT,
        style = style,
        cells = listOf(cell(CellRole.OK, label, icon, command, functionName))
    )

    private fun rounded(
        label: String,
        icon: String,
        command: CommandSpec,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        style: ButtonStyle,
        functionName: String = ""
    ) = RemoteElement(
        type = ElementType.BUTTON,
        label = label,
        x = x,
        y = y,
        width = width,
        height = height,
        style = style,
        cells = listOf(cell(CellRole.OK, label, icon, command, functionName))
    )

    fun create(): RemoteProfile {
        val principal = RemotePage(
            name = "Principal",
            order = 0,
            elements = buildList {
                // ---------- Fila 1: encendido / fuente / silencio ----------
                add(
                    circle(
                        label = "Encendido",
                        icon = "power_settings_new",
                        command = nec(
                            SoundstreamCodes.POWER_EXPORT, PENDING,
                            alternative = SoundstreamCodes.POWER_DOC,
                            sourceId = "ddfc0d8e",
                            notes = "El export usa 807F28D7; el documento indica 807F807F."
                        ),
                        x = 0.05f, y = 0.012f, size = 0.165f, style = powerStyle,
                        functionName = "Encendido / Apagado"
                    )
                )
                add(
                    rounded(
                        label = "Fuente",
                        icon = "source",
                        command = nec(
                            SoundstreamCodes.MODE, CONFIRMED, sourceId = "23612a54"
                        ),
                        x = 0.262f, y = 0.028f, width = 0.476f, height = 0.083f,
                        style = sourceStyle,
                        functionName = "Fuente / Mode"
                    )
                )
                add(
                    circle(
                        label = "Silencio",
                        icon = "volume_off",
                        command = nec(
                            SoundstreamCodes.MUTE, CONFIRMED, sourceId = "18bde737"
                        ),
                        x = 0.785f, y = 0.012f, size = 0.165f, style = muteStyle,
                        functionName = "Silencio (Mute)"
                    )
                )

                // ---------- Fila 2: home / lista / atrás ----------
                add(
                    circle(
                        label = "Home",
                        icon = "home",
                        command = nec(
                            SoundstreamCodes.HOME, PENDING, sourceId = "32c282ca"
                        ),
                        x = 0.115f, y = 0.128f, size = 0.145f, style = navStyle,
                        functionName = "Home / Inicio"
                    )
                )
                add(
                    circle(
                        label = "Lista",
                        icon = "list",
                        command = nec("", UNTESTED, notes = "Lista de archivos pendiente"),
                        x = 0.428f, y = 0.128f, size = 0.145f, style = navStyle,
                        functionName = "Lista de archivos"
                    )
                )
                add(
                    circle(
                        label = "Atrás",
                        icon = "arrow_back",
                        command = nec(
                            SoundstreamCodes.BACK_LEFT, PENDING, sourceId = "a90c3045",
                            notes = "Candidato por icono chevron-left del export."
                        ),
                        x = 0.741f, y = 0.128f, size = 0.145f, style = navStyle,
                        functionName = "Atrás"
                    )
                )

                // ---------- Balancín de volumen (izquierda) ----------
                add(
                    RemoteElement(
                        type = ElementType.ROCKER_V,
                        label = "Volumen",
                        x = 0.018f, y = 0.258f, width = 0.165f, height = 0.315f,
                        style = rockerStyle,
                        cells = listOf(
                            cell(
                                CellRole.PLUS, "VOL +", "add",
                                nec(SoundstreamCodes.VOL_UP, CONFIRMED, sourceId = "e02c077b"),
                                functionName = "Volumen +"
                            ),
                            cell(CellRole.LABEL, "VOL", "", CommandSpec()),
                            cell(
                                CellRole.MINUS, "VOL -", "remove",
                                nec(
                                    SoundstreamCodes.VOL_DOWN, PENDING, sourceId = "b314187e",
                                    notes = "El documento describe Vol- como captura RAW."
                                ),
                                functionName = "Volumen -"
                            )
                        )
                    )
                )

                // ---------- Cruceta (centro) ----------
                add(
                    RemoteElement(
                        type = ElementType.DPAD,
                        label = "Cruceta",
                        x = 0.20f, y = 0.238f, width = 0.60f, height = 0.60f * CANVAS_ASPECT,
                        style = dpadStyle,
                        cells = listOf(
                            cell(
                                CellRole.UP, "", "keyboard_arrow_up",
                                nec(
                                    SoundstreamCodes.NAV_UP, PENDING, sourceId = "28c8b5af",
                                    notes = "El propietario ya tiene arriba funcional; confirmar asignación."
                                )
                            ),
                            cell(
                                CellRole.DOWN, "", "keyboard_arrow_down",
                                nec(
                                    SoundstreamCodes.NAV_DOWN, PENDING, sourceId = "929d2f9f",
                                    notes = "El propietario ya tiene abajo funcional; confirmar asignación."
                                )
                            ),
                            cell(
                                CellRole.LEFT, "", "keyboard_arrow_left",
                                nec("", UNTESTED, notes = "Dirección izquierda pendiente")
                            ),
                            cell(
                                CellRole.RIGHT, "", "keyboard_arrow_right",
                                nec("", UNTESTED, notes = "Dirección derecha pendiente")
                            ),
                            cell(
                                CellRole.OK, "OK", "check",
                                nec("", UNTESTED, notes = "Enter pendiente")
                            )
                        )
                    )
                )

                // ---------- Balancín de pista (derecha) ----------
                add(
                    RemoteElement(
                        type = ElementType.ROCKER_V,
                        label = "Pista",
                        x = 0.817f, y = 0.258f, width = 0.165f, height = 0.315f,
                        style = rockerStyle,
                        cells = listOf(
                            cell(
                                CellRole.PLUS, "PISTA +", "skip_next",
                                nec(
                                    SoundstreamCodes.NEXT, PENDING, sourceId = "2c122cbb",
                                    notes = "Icono angle-double-right del export."
                                ),
                                functionName = "Pista siguiente",
                                mediaRole = MediaRole.NEXT
                            ),
                            cell(CellRole.LABEL, "PISTA", "", CommandSpec()),
                            cell(
                                CellRole.MINUS, "PISTA -", "skip_previous",
                                nec(
                                    SoundstreamCodes.PREVIOUS, PENDING, sourceId = "c6f40584",
                                    notes = "Icono angle-double-left del export."
                                ),
                                functionName = "Pista anterior",
                                mediaRole = MediaRole.PREVIOUS
                            )
                        )
                    )
                )

                // ---------- Multimedia ----------
                add(
                    RemoteElement(
                        type = ElementType.MEDIA_ROW,
                        label = "Multimedia",
                        x = 0.04f, y = 0.628f, width = 0.92f, height = 0.082f,
                        style = rockerStyle,
                        cells = listOf(
                            cell(
                                CellRole.SHUFFLE, "", "shuffle",
                                nec(SoundstreamCodes.RANDOM, CONFIRMED, sourceId = "44007c5c"),
                                functionName = "Aleatorio"
                            ),
                            cell(
                                CellRole.REWIND, "", "fast_rewind",
                                nec(SoundstreamCodes.REWIND, CONFIRMED, sourceId = ""),
                                functionName = "Retroceso rápido"
                            ),
                            cell(
                                CellRole.PLAY, "", "play_arrow",
                                nec(SoundstreamCodes.PLAY_PAUSE, CONFIRMED, sourceId = "894864df"),
                                functionName = "Play / Pausa",
                                mediaRole = MediaRole.PLAY_PAUSE
                            ),
                            cell(
                                CellRole.FORWARD, "", "fast_forward",
                                nec(SoundstreamCodes.FORWARD, CONFIRMED, sourceId = ""),
                                functionName = "Avance rápido"
                            ),
                            cell(
                                CellRole.REPEAT, "", "repeat",
                                nec(SoundstreamCodes.REPEAT_AB, CONFIRMED, sourceId = "e4c13c9e"),
                                functionName = "Repetir A-B"
                            ),
                            cell(
                                CellRole.STOP, "", "stop",
                                nec(
                                    SoundstreamCodes.STOP_CANDIDATE, PENDING, sourceId = "485b38ad",
                                    notes = "El documento indica que Stop es captura RAW."
                                ),
                                functionName = "Detener"
                            )
                        )
                    )
                )

                // ---------- Teclado numérico ----------
                add(
                    RemoteElement(
                        type = ElementType.NUMPAD,
                        label = "Teclado",
                        x = 0.04f, y = 0.722f, width = 0.92f, height = 0.272f,
                        style = numpadStyle,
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
            }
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

    /**
     * Relación ancho/alto del lienzo del control: `RemoteScreen` usa
     * `aspectRatio(0.62f)`, así que el alto es ancho / 0,62.
     * Sirve para que un botón circular tenga lados iguales en píxeles:
     * una fracción de ancho `f` necesita una fracción de alto `f * 0,62`.
     */
    const val CANVAS_ASPECT = 0.54f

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
