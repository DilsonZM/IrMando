package com.dilson.remoteir.domain.model

import kotlinx.serialization.Serializable
import java.util.UUID

/** Tipo de componente compuesto que se dibuja en el lienzo. */
@Serializable
enum class ElementType {
    BUTTON,
    BUTTON_ROW,
    DPAD,
    ROCKER_V,
    ROCKER_H,
    NUMPAD,
    MEDIA_ROW,
    LABEL;

    val displayName: String
        get() = when (this) {
            BUTTON -> "Botón"
            BUTTON_ROW -> "Fila de botones"
            DPAD -> "Cruceta"
            ROCKER_V -> "Balancín vertical"
            ROCKER_H -> "Balancín horizontal"
            NUMPAD -> "Teclado numérico"
            MEDIA_ROW -> "Controles multimedia"
            LABEL -> "Etiqueta"
        }
}

/** Roles internos de las celdas de un componente. */
object CellRole {
    const val UP = "up"
    const val DOWN = "down"
    const val LEFT = "left"
    const val RIGHT = "right"
    const val OK = "ok"
    const val PLUS = "plus"
    const val MINUS = "minus"
    const val LABEL = "label"
    const val PLAY = "play"
    const val SHUFFLE = "shuffle"
    const val REWIND = "rewind"
    const val FORWARD = "forward"
    const val REPEAT = "repeat"
    const val STOP = "stop"
}

/**
 * Celda interactiva de un componente. Cada celda tiene su propio comando,
 * icono y estado de verificación.
 */
@Serializable
data class RemoteCell(
    val id: String = UUID.randomUUID().toString(),
    val role: String = CellRole.OK,
    val label: String = "",
    val icon: String = "",
    val command: CommandSpec = CommandSpec(),
    val styleOverride: ButtonStyle? = null
)

/**
 * Elemento del lienzo. Las posiciones y dimensiones son fracciones (0..1) del
 * tamaño del lienzo, de modo que el diseño se conserva en cualquier resolución.
 */
@Serializable
data class RemoteElement(
    val id: String = UUID.randomUUID().toString(),
    val type: ElementType = ElementType.BUTTON,
    val label: String = "",
    val x: Float = 0.1f,
    val y: Float = 0.1f,
    val width: Float = 0.2f,
    val height: Float = 0.1f,
    val rotation: Float = 0f,
    val zIndex: Int = 0,
    val locked: Boolean = false,
    val hidden: Boolean = false,
    val groupId: String? = null,
    val style: ButtonStyle = ButtonStyle(),
    val repeatOnHold: Boolean = false,
    val repeatIntervalMs: Long = 110,
    val hapticEnabled: Boolean = true,
    val soundEnabled: Boolean = false,
    val cells: List<RemoteCell> = emptyList()
) {
    /**
     * Indica si el elemento debe repetir mientras se mantiene pulsado.
     * Los balancines de volumen y pista repiten por naturaleza; el resto solo
     * si el usuario lo activa explícitamente.
     */
    fun supportsRepeat(): Boolean = repeatOnHold ||
        type == ElementType.ROCKER_V ||
        type == ElementType.ROCKER_H

    val primaryCell: RemoteCell? get() = cells.firstOrNull()

    fun cellByRole(role: String): RemoteCell? = cells.firstOrNull { it.role == role }
}

/** Página del control remoto (deslizamiento horizontal). */
@Serializable
data class RemotePage(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Principal",
    val order: Int = 0,
    val elements: List<RemoteElement> = emptyList()
)

/** Perfil completo de un dispositivo. */
@Serializable
data class RemoteProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Soundstream",
    val model: String = "VR-651B",
    val isDefault: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pages: List<RemotePage> = emptyList()
) {
    fun pageAt(index: Int): RemotePage? = pages.getOrNull(index)
}

/** Paso de una macro: comando y espera posterior. */
@Serializable
data class MacroStep(
    val id: String = UUID.randomUUID().toString(),
    val command: CommandSpec = CommandSpec(),
    val delayAfterMs: Long = 500,
    val label: String = ""
)

/** Macro: secuencia de comandos con esperas. */
@Serializable
data class Macro(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Nueva macro",
    val steps: List<MacroStep> = emptyList()
)
