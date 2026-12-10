package com.sergiocv.misgastos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Colores propios de MisGastos que Material 3 no tiene como "rol": el degradado de la cabecera,
 * el fondo de pantalla, las tarjetas y el rojo de "gastas más". Un solo sitio para todos.
 */
@Immutable
data class MisGastosColors(
    val gradientTop: Color,
    val gradientSeam: Color,
    val gradientBottom: Color,
    val screenBackground: Color,
    val card: Color,
    val trendUp: Color,
    /** Opacidad del color de la categoría en el fondo de sus chips (más alta en oscuro). */
    val chipTintAlpha: Float,
    /** Línea del 1.er año comparado del gráfico anual (ocre, discontinua). */
    val compareLine1: Color,
    /** Línea del 2.º año comparado del gráfico anual (azul, de puntos). */
    val compareLine2: Color,
    /** Barra del presupuesto: por debajo del 80 %, del 80 al 100 % y pasado (sobre el bloque verde). */
    val budgetNormal: Color = BudgetNormal,
    val budgetWarning: Color = BudgetWarning,
    val budgetOver: Color = BudgetOver,
)

private val LightBrand = MisGastosColors(
    gradientTop = GradientTopLight,
    gradientSeam = GradientSeamLight,
    gradientBottom = GradientBottomLight,
    screenBackground = ScreenBackgroundLight,
    card = CardLight,
    trendUp = TrendUpLight,
    chipTintAlpha = 0.12f,
    compareLine1 = CompareLine1Light,
    compareLine2 = CompareLine2Light,
)

private val DarkBrand = MisGastosColors(
    gradientTop = GradientTopDark,
    gradientSeam = GradientSeamDark,
    gradientBottom = GradientBottomDark,
    screenBackground = ScreenBackgroundDark,
    card = CardDark,
    trendUp = TrendUpDark,
    chipTintAlpha = 0.24f,
    compareLine1 = CompareLine1Dark,
    compareLine2 = CompareLine2Dark,
)

/**
 * Colores de marca del tema activo. MaterialTheme no dice si el tema es oscuro; una superficie
 * con poca luminancia lo es. @ReadOnlyComposable: solo lee del tema, no pinta nada (más barato).
 */
@Composable
@ReadOnlyComposable
fun misGastosColors(): MisGastosColors =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) DarkBrand else LightBrand

/**
 * Parte fija de la cabecera: de arriba hasta el tono intermedio. El bloque del total empieza
 * justo en ese tono ([totalBrush]): por eso, a la vista, los dos son un solo degradado sin corte.
 */
fun MisGastosColors.headerBrush(): Brush = Brush.verticalGradient(listOf(gradientTop, gradientSeam))

/** Bloque del total: del tono intermedio hasta abajo (continúa a [headerBrush]). */
fun MisGastosColors.totalBrush(): Brush = Brush.verticalGradient(listOf(gradientSeam, gradientBottom))

/** El degradado completo, para fondos de una sola pieza (login, botón Añadir). */
fun MisGastosColors.fullBrush(): Brush =
    Brush.verticalGradient(listOf(gradientTop, gradientSeam, gradientBottom))
