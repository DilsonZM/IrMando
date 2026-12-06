package com.dilson.remoteir.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dilson.remoteir.data.preferences.AppSettings
import com.dilson.remoteir.data.preferences.ThemeMode
import com.dilson.remoteir.domain.model.DilPalette

/** Convierte un color ARGB almacenado como Long a [Color]. */
fun Long.toComposeColor(): Color = Color(this.toInt())

/** Paleta activa, personalizable desde ajustes. */
data class DilColors(
    val background: Color,
    val surface: Color,
    val button: Color,
    val border: Color,
    val accent: Color,
    val power: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

val LocalDilColors = staticCompositionLocalOf {
    DilColors(
        background = DilPalette.BACKGROUND.toComposeColor(),
        surface = DilPalette.SURFACE.toComposeColor(),
        button = DilPalette.BUTTON.toComposeColor(),
        border = DilPalette.BORDER.toComposeColor(),
        accent = DilPalette.PRIMARY.toComposeColor(),
        power = DilPalette.POWER.toComposeColor(),
        textPrimary = DilPalette.TEXT_PRIMARY.toComposeColor(),
        textSecondary = DilPalette.TEXT_SECONDARY.toComposeColor()
    )
}

private val DilTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 30.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 24.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 13.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 10.sp)
)

@Composable
fun DilTheme(
    settings: AppSettings = AppSettings(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val colors = if (dark) {
        DilColors(
            background = settings.backgroundColor.toComposeColor(),
            surface = settings.surfaceColor.toComposeColor(),
            button = settings.buttonColor.toComposeColor(),
            border = settings.borderColor.toComposeColor(),
            accent = settings.accentColor.toComposeColor(),
            power = DilPalette.POWER.toComposeColor(),
            textPrimary = DilPalette.TEXT_PRIMARY.toComposeColor(),
            textSecondary = DilPalette.TEXT_SECONDARY.toComposeColor()
        )
    } else {
        DilColors(
            background = Color(0xFFF4F6F9),
            surface = Color(0xFFFFFFFF),
            button = Color(0xFFE6EAF0),
            border = Color(0xFFC7CED8),
            accent = settings.accentColor.toComposeColor(),
            power = Color(0xFFD81B36),
            textPrimary = Color(0xFF10141A),
            textSecondary = Color(0xFF5D6470)
        )
    }

    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = Color(0xFF00201D),
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.button,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            error = colors.power
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.button,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            error = colors.power
        )
    }

    CompositionLocalProvider(LocalDilColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = DilTypography,
            content = content
        )
    }
}
