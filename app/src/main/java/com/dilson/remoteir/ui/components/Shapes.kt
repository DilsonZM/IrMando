package com.dilson.remoteir.ui.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.dilson.remoteir.domain.model.ButtonShape

/** Convierte la forma de dominio en una [Shape] de Compose. */
fun ButtonShape.toShape(cornerRadius: Float = 16f): Shape = when (this) {
    ButtonShape.CIRCLE -> CircleShape
    ButtonShape.SQUARE -> RoundedCornerShape(0.dp)
    ButtonShape.RECT -> RoundedCornerShape(2.dp)
    ButtonShape.ROUNDED_RECT -> RoundedCornerShape(cornerRadius.dp)
    ButtonShape.CAPSULE_H, ButtonShape.CAPSULE_V -> RoundedCornerShape(50)
    ButtonShape.TRIANGLE -> TriangleShape()
    ButtonShape.DIAMOND -> DiamondShape()
    ButtonShape.ARC_SEGMENT -> RoundedCornerShape(cornerRadius.dp)
    ButtonShape.ROCKER_V, ButtonShape.ROCKER_H -> RoundedCornerShape(cornerRadius.dp)
    ButtonShape.TRANSPARENT, ButtonShape.ICON_ONLY -> RoundedCornerShape(cornerRadius.dp)
}

/** Triángulo equilátero apuntando hacia arriba. */
class TriangleShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path().apply {
            moveTo(size.width / 2f, 0f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Rombo inscrito en el rectángulo. */
class DiamondShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path().apply {
            moveTo(size.width / 2f, 0f)
            lineTo(size.width, size.height / 2f)
            lineTo(size.width / 2f, size.height)
            lineTo(0f, size.height / 2f)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Rectángulo redondeado sin dependencia de dp (para usar en Canvas). */
internal fun roundedRectPath(rect: Rect, radius: Float): Path = Path().apply {
    addRoundRect(
        androidx.compose.ui.geometry.RoundRect(
            rect,
            androidx.compose.ui.geometry.CornerRadius(radius, radius)
        )
    )
}
