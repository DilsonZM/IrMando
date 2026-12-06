package com.dilson.remoteir.domain.model

import kotlinx.serialization.Serializable

/** Formas disponibles para los botones. */
@Serializable
enum class ButtonShape {
    CIRCLE,
    SQUARE,
    RECT,
    ROUNDED_RECT,
    CAPSULE_H,
    CAPSULE_V,
    TRIANGLE,
    DIAMOND,
    ARC_SEGMENT,
    ROCKER_V,
    ROCKER_H,
    TRANSPARENT,
    ICON_ONLY
}

/** Modo de contenido del botón. */
@Serializable
enum class ContentMode {
    ICON_ONLY,
    TEXT_ONLY,
    ICON_AND_TEXT
}

/**
 * Estilo visual completo de un botón. Se serializa a JSON dentro de la entidad
 * de Room para permitir añadir propiedades sin migraciones destructivas.
 */
@Serializable
data class ButtonStyle(
    val shape: ButtonShape = ButtonShape.ROUNDED_RECT,
    val backgroundColor: Long = 0xFF282D35,
    val iconColor: Long = 0xFFFFFFFF,
    val textColor: Long = 0xFFFFFFFF,
    val borderColor: Long = 0xFF383E48,
    val borderWidth: Float = 1f,
    val opacity: Float = 1f,
    val cornerRadius: Float = 16f,
    val elevation: Float = 2f,
    val gradientEndColor: Long? = null,
    val iconSize: Float = 26f,
    val fontSize: Float = 12f,
    val fontWeight: Int = 500,
    val contentMode: ContentMode = ContentMode.ICON_AND_TEXT,
    val accent: Boolean = false
) {
    companion object {
        val DEFAULT = ButtonStyle()
    }
}

/** Paleta base de la aplicación. */
object DilPalette {
    const val BACKGROUND = 0xFF0C0F14
    const val SURFACE = 0xFF171B22
    const val BUTTON = 0xFF282D35
    const val BORDER = 0xFF383E48
    const val PRIMARY = 0xFF00E5D4
    const val POWER = 0xFFFF3045
    const val TEXT_PRIMARY = 0xFFFFFFFF
    const val TEXT_SECONDARY = 0xFFA5AAB4
}
