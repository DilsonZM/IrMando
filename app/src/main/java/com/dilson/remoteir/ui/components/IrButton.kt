package com.dilson.remoteir.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
/**
 * Botón principal del control remoto.
 *
 * Gestión de gestos profesional:
 *  - El comando NO se transmite al tocar la pantalla. Se confirma al soltar,
 *    una vez verificado que el gesto fue un clic válido.
 *  - Si el dedo supera el `touchSlop` o el contenedor reclama el gesto
 *    (scroll o cambio de página), se cancela todo: sin transmisión, sin
 *    vibración pendiente y sin animación de hundimiento.
 *  - `holdDelayMs > 0` activa la repetición mantenida (350 ms por defecto en
 *    volumen y navegación).
 */
@Composable
fun IrButton(
    style: ButtonStyle,
    label: String,
    icon: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    holdDelayMs: Long = 0L,
    longPressMs: Long = 600L,
    onPress: () -> Unit,
    onRelease: () -> Unit = {},
    onLongPress: (() -> Unit)? = null,
    contentColorOverride: Color? = null,
    availableHeight: Dp? = null,
    iconContent: (@Composable () -> Unit)? = null
) {
    val colors = LocalDilColors.current
    // mutableFloatStateOf evita boxing y no requiere recomposición del padre.
    var pressed by remember { mutableStateOf(false) }
    // Spring de alta rigidez: respuesta perceptible en ~70-100 ms y retorno
    // suave, sincronizado con el reloj de fotogramas del sistema.
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessHigh
        ),
        label = "buttonScale"
    )
    val gestureScope = rememberCoroutineScope()
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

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
            // Solo transformación: ni sombra ni capa extra por botón. Con 25+
            // botones por página, el shadow() creaba un nodo de render por cada
            // uno y dominaba el tiempo de fotograma.
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(brush)
            .border(width = style.borderWidth.dp, color = borderColor, shape = shape)
            .semantics {
                contentDescription = label.ifBlank { icon }.ifBlank { "Botón" }
                role = Role.Button
            }
            .pointerInput(enabled, holdDelayMs) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    // No se consume el DOWN: el contenedor debe poder hacer scroll.
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var holdTriggered = false
                    var longPressTriggered = false
                    var disposed = false

                    // Hundimiento ligeramente retrasado: si el gesto resulta ser
                    // un desplazamiento, el botón nunca llega a hundirse.
                    val visualJob = gestureScope.launch {
                        delay(VISUAL_DELAY_MS)
                        if (!disposed) {
                            pressed = true
                        }
                    }

                    // Repetición mantenida (solo si el botón la admite).
                    val holdJob = if (holdDelayMs > 0L) gestureScope.launch {
                        delay(holdDelayMs)
                        if (!disposed) {
                            holdTriggered = true
                            pressed = true
                            currentOnPress()
                        }
                    } else {
                        null
                    }

                    // Menú contextual: solo en botones sin repetición mantenida.
                    val longPressJob = if (holdDelayMs <= 0L && currentOnLongPress != null) {
                        gestureScope.launch {
                            delay(longPressMs)
                            if (!disposed) {
                                longPressTriggered = true
                                pressed = false
                                currentOnLongPress?.invoke()
                            }
                        }
                    } else {
                        null
                    }

                    // Espera al up. Devuelve null si el gesto se cancela
                    // (scroll, pager, otro consumidor o salida del área).
                    val up = waitForUpOrCancellation()

                    disposed = true
                    visualJob.cancel()
                    holdJob?.cancel()
                    longPressJob?.cancel()
                    pressed = false

                    if (up == null) {
                        // Gesto cancelado (scroll, pager, cancelación táctil):
                        // no se transmite nada.
                        if (holdTriggered) currentOnRelease()
                        return@awaitEachGesture
                    }

                    up.consume()
                    when {
                        longPressTriggered -> {
                            // El menú ya se abrió; no ejecutar el comando.
                        }
                        holdTriggered -> {
                            // La repetición ya envió la primera trama; detener.
                            currentOnRelease()
                        }
                        else -> {
                            // Clic válido: un único comando, al soltar.
                            currentOnPress()
                            currentOnRelease()
                        }
                    }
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
            availableHeight = availableHeight,
            iconContent = iconContent
        )
    }
}

/**
 * Contenido interno del botón.
 *
 * Ajusta icono y texto a la altura disponible sin usar BoxWithConstraints:
 * un SubcomposeLayout por botón resultaba demasiado caro con decenas de
 * botones por página (decenas de milisegundos por composición).
 */
@Composable
fun ButtonContent(
    style: ButtonStyle,
    label: String,
    icon: String,
    colorOverride: Color? = null,
    availableHeight: Dp? = null,
    iconContent: (@Composable () -> Unit)? = null
) {
    val heightDp = availableHeight?.value
    val hasIcon = icon.isNotBlank() || iconContent != null
    val hasText = label.isNotBlank()
    val showBoth = hasIcon && hasText && style.contentMode == ContentMode.ICON_AND_TEXT

    val effectiveIconSize = if (heightDp != null && heightDp > 0f) {
        val factor = if (showBoth) 0.46f else 0.62f
        minOf(style.iconSize, heightDp * factor).coerceAtLeast(10f)
    } else {
        style.iconSize
    }
    val effectiveFontSize = if (heightDp != null && heightDp > 0f) {
        val factor = if (showBoth) 0.26f else 0.42f
        minOf(style.fontSize, heightDp * factor).coerceAtLeast(7f)
    } else {
        style.fontSize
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

/** Retraso del hundimiento visual: evita parpadeos al iniciar un scroll. */
private const val VISUAL_DELAY_MS = 70L

/** Forma estándar para contenedores de sección. */
val SectionShape = RoundedCornerShape(20.dp)
