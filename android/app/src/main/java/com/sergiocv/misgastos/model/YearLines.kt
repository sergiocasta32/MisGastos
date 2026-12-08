package com.sergiocv.misgastos.model

import java.time.LocalDate

/** Cuántos años se pueden superponer al visible en el gráfico anual (3 líneas en total). */
const val MAX_COMPARED_YEARS = 2

/** Una línea del gráfico anual: un año y su total por mes (12 valores; null = mes aún sin dato). */
data class YearLine(val year: Int, val totals: List<Long?>)

/**
 * Años que se pueden elegir en los chips, del más reciente al más antiguo: desde el del gasto más
 * antiguo hasta el año actual (y el visible, si queda fuera). Sin gasto más antiguo (no hay
 * gastos, aún no se sabe o falló la consulta), solo el visible.
 */
fun availableYears(oldestYear: Int?, currentYear: Int, visibleYear: Int): List<Int> {
    if (oldestYear == null) return listOf(visibleYear)
    // downTo: rango que cuenta hacia atrás (2026, 2025, …), ya en el orden de los chips.
    return (maxOf(currentYear, visibleYear) downTo minOf(oldestYear, visibleYear)).toList()
}

/** Años encendidos por defecto además del visible: el anterior, si se puede elegir. */
fun defaultComparedYears(visibleYear: Int, available: List<Int>): List<Int> =
    listOf(visibleYear - 1).filter { it in available }

/**
 * Encender o apagar [year]. [compared] va en orden de encendido (el primero es el más antiguo).
 * El visible no se toca. Si se pasa del límite, se apaga el que lleva más tiempo encendido.
 */
fun toggleComparedYear(compared: List<Int>, year: Int, visibleYear: Int): List<Int> = when (year) {
    visibleYear -> compared
    in compared -> compared - year
    // takeLast se queda con los últimos: el primero de la lista (el más antiguo) es el que sale.
    else -> (compared + year).takeLast(MAX_COMPARED_YEARS)
}

/**
 * Total por mes de [year] (índice 0 = enero). En el año en curso, los meses posteriores al de
 * [today] son null (aún no han llegado); un año futuro es todo null. Un 0 en un mes pasado es real.
 */
fun yearSeries(gastos: List<Gasto>, year: Int, today: LocalDate): List<Long?> {
    val totals = monthlyTotals(gastos.filter { it.date.year == year })
    // Cuántos meses de ese año ya han llegado: todos, los de hasta hoy o ninguno.
    val monthsWithData = when {
        year < today.year -> 12
        year == today.year -> today.monthValue
        else -> 0
    }
    return totals.mapIndexed { index, cents -> if (index < monthsWithData) cents else null }
}

/**
 * Lo que anuncia el lector de pantalla en un mes del gráfico, con [lines] en orden (la visible
 * primero): "Marzo: 2026, 780,00 €; 2025, 900,00 €". Sin dato en ningún año: "Abril: sin datos".
 */
fun monthAccessibilityLabel(monthIndex: Int, lines: List<YearLine>): String {
    val parts = lines.mapNotNull { line ->
        line.totals[monthIndex]?.let { cents -> "${line.year}, ${formatCents(cents)}" }
    }
    val values = if (parts.isEmpty()) "sin datos" else parts.joinToString("; ")
    return "${MONTHS[monthIndex]}: $values"
}
