package com.sergiocv.misgastos.model

import kotlin.math.abs

/** Hacia dónde va el gasto frente al periodo anterior. Decide el color de la línea. */
enum class Trend { UP, DOWN, SAME }

/** Línea bajo el total: "▲ 12 % · noviembre: 381,00 €" y su tendencia. */
data class Comparison(val text: String, val trend: Trend)

/**
 * Compara el total del periodo visible con el del [previous] (el inmediatamente anterior).
 * Devuelve null si no hay nada que comparar (los dos a 0). Mismas reglas y textos que
 * compareTotals() en web/js/model.js.
 */
fun compareTotals(currentCents: Long, previousCents: Long, previous: Period): Comparison? {
    val name = previous.comparisonName()
    return when {
        currentCents == 0L && previousCents == 0L -> null
        previousCents == 0L -> Comparison("Sin gastos en $name", Trend.SAME)
        currentCents == previousCents -> Comparison("= que $name", Trend.SAME)
        else -> {
            val trend = if (currentCents > previousCents) Trend.UP else Trend.DOWN
            val arrow = if (trend == Trend.UP) "▲" else "▼"
            val percent = percentChange(currentCents, previousCents)
            //   = espacio de no separación: "12 %" nunca se parte en dos líneas.
            Comparison("$arrow $percent % · $name: ${formatCents(previousCents)}", trend)
        }
    }
}

/**
 * Variación en % redondeada al entero, mitades hacia arriba (12,5 → 13), solo con enteros:
 * (2·diff·100 + anterior) / (2·anterior) equivale a sumar 0,5 y truncar, sin coma flotante.
 * Nunca 0: si los importes son distintos, como mínimo "1 %". [previous] es siempre > 0.
 */
private fun percentChange(current: Long, previous: Long): Long {
    val diff = abs(current - previous)
    return ((2 * diff * 100 + previous) / (2 * previous)).coerceAtLeast(1)
}

/** "noviembre" o "2025": cómo se nombra el periodo anterior dentro de la frase. */
private fun Period.comparisonName(): String = when (mode) {
    ViewMode.MONTH -> MONTHS[start.monthValue - 1].lowercase()
    ViewMode.YEAR -> start.year.toString()
}
