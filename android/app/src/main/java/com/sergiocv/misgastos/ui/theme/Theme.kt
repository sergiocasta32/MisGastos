package com.sergiocv.misgastos.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Esquema de colores a partir de los 8 colores de la maqueta.
 * Se rellenan también los roles que Material 3 usa por dentro (chips, botones
 * segmentados, hojas inferiores...) para que ningún componente salga con el
 * morado por defecto de Material.
 */
private fun misGastosColors(
    dark: Boolean,
    primary: Color,
    onPrimary: Color,
    surface: Color,
    surface2: Color,
    surface3: Color,
    outline: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        secondary = primary,
        onSecondary = onPrimary,
        tertiary = primary,
        onTertiary = onPrimary,
        background = surface,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surface3,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface2,
        surfaceContainerHigh = surface3,
        surfaceContainerHighest = surface3,
        secondaryContainer = surface3,
        onSecondaryContainer = onSurface,
        outline = outline,
        outlineVariant = outline,
    )
}

private val LightColors = misGastosColors(
    dark = false,
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    surface = SurfaceLight,
    surface2 = Surface2Light,
    surface3 = Surface3Light,
    outline = OutlineLight,
    onSurface = OnSurfaceLight,
    onSurfaceVariant = OnSurfaceVariantLight,
)

private val DarkColors = misGastosColors(
    dark = true,
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    surface = SurfaceDark,
    surface2 = Surface2Dark,
    surface3 = Surface3Dark,
    outline = OutlineDark,
    onSurface = OnSurfaceDark,
    onSurfaceVariant = OnSurfaceVariantDark,
)

/** Tema de la app. Sin colores dinámicos (Material You): debe verse como la maqueta. */
@Composable
fun MisGastosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
