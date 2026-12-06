package com.dilson.remoteir.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dilson.remoteir.domain.model.ButtonStyle
import com.dilson.remoteir.domain.model.ContentMode
import com.dilson.remoteir.ui.icons.SymbolIcon
import com.dilson.remoteir.ui.theme.LocalDilColors
import com.dilson.remoteir.ui.theme.toComposeColor

/**
 * Botón principal del control remoto.
 *
 * La pulsación se emite en el instante del toque ([onPress]) y la liberación en
 * [onRelease], lo que permite repetir mientras se mantiene pulsado sin esperar
 * al evento de click.
 */
@Composable
fun IrButton(
    style: ButtonStyle,
    label: String,
    icon: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    onPress: () -> Unit,
    onRelease: () -> Unit = {},
    contentColorOverride: Color? = null,
    iconContent: (@Composable () -> Unit)? = null
) {
    val colors = LocalDilColors.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        label = "buttonScale"
    )
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)

    val shape: Shape = style.shape.toShape(style.cornerRadius)
    val background = style.backgroundColor.toComposeColor()
    val gradientEnd = style.gradientEndColor?.toComposeColor()
    val brush = if (gradientEnd != null) {
        Brush.linearGradient(listOf(background, gradientEnd))
    } else {
        Brush.linearGradient(listOf(background, background))
    }
    val borderColor = when {
        !enabled -> colors.border.copy(alpha = 0.4f)
        pressed || selected || style.accent -> colors.accent
        else -> style.borderColor.toComposeColor()
    }

    Box(
        modifier = modifier
            .alpha(if (enabled) style.opacity.coerceIn(0.1f, 1f) else 0.35f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = if (pressed) 0f else style.elevation * 2f
                this.shape = shape
                clip = true
            }
            .shadow(elevation = style.elevation.dp, shape = shape, clip = false)
            .clip(shape)
            .background(brush)
            .border(width = style.borderWidth.dp, color = borderColor, shape = shape)
            .semantics {
                contentDescription = label.ifBlank { icon }.ifBlank { "Botón" }
                role = Role.Button
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    currentOnPress()
                    val up = waitForUpOrCancellation()
                    pressed = false
                    currentOnRelease()
                    up?.consume()
                }
            }
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        ButtonContent(
            style = style,
            label = label,
            icon = icon,
            colorOverride = contentColorOverride,
            iconContent = iconContent
        )
    }
}

/** Contenido interno del botón, reutilizado por la vista previa del editor. */
@Composable
fun ButtonContent(
    style: ButtonStyle,
    label: String,
    icon: String,
    colorOverride: Color? = null,
    iconContent: (@Composable () -> Unit)? = null
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val maxIconPx = maxHeight.value * 0.46f
        val maxTextPx = maxHeight.value * 0.26f
        val hasIcon = icon.isNotBlank() || iconContent != null
        val hasText = label.isNotBlank()
        val showBoth = hasIcon && hasText && style.contentMode == ContentMode.ICON_AND_TEXT

        // Ajuste a la altura real del botón para evitar recortes en rejillas densas.
        val effectiveIconSize = if (showBoth) {
            minOf(style.iconSize, maxIconPx).coerceAtLeast(10f)
        } else {
            minOf(style.iconSize, maxHeight.value * 0.62f).coerceAtLeast(10f)
        }
        val effectiveFontSize = if (showBoth) {
            minOf(style.fontSize, maxTextPx).coerceAtLeast(7f)
        } else {
            minOf(style.fontSize, maxHeight.value * 0.42f).coerceAtLeast(7f)
        }

        val iconTint = colorOverride ?: style.iconColor.toComposeColor()
        val textTint = colorOverride ?: style.textColor.toComposeColor()
        val fontWeight = FontWeight(style.fontWeight.coerceIn(100, 900))

        when {
            showBoth -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (iconContent != null) {
                        iconContent()
                    } else {
                        SymbolIcon(
                            name = icon,
                            color = iconTint,
                            size = effectiveIconSize.sp,
                            fallbackText = label
                        )
                    }
                    Text(
                        text = label,
                        color = textTint,
                        fontSize = effectiveFontSize.sp,
                        fontWeight = fontWeight,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }

            hasText && (!hasIcon || style.contentMode == ContentMode.TEXT_ONLY) -> {
                Text(
                    text = label,
                    color = textTint,
                    fontSize = effectiveFontSize.sp,
                    fontWeight = fontWeight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }

            hasIcon -> {
                if (iconContent != null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { iconContent() }
                } else {
                    SymbolIcon(
                        name = icon,
                        color = iconTint,
                        size = effectiveIconSize.sp,
                        fallbackText = label
                    )
                }
            }
        }
    }
}

/** Forma estándar para contenedores de sección. */
val SectionShape = RoundedCornerShape(20.dp)
