package com.sergiocv.misgastos.model

import kotlin.math.roundToInt

/** Total de una categoría dentro del periodo y su porcentaje redondeado (0–100). */
data class CategoryTotal(
    val category: Category,
    val cents: Long,
    val percent: Int,
)

/** Todo lo que la pantalla principal muestra a partir de los gastos del periodo. */
data class GastoSummary(
    /** Gastos ordenados: fecha más reciente primero; el mismo día, el último creado primero. */
    val items: List<Gasto>,
    val totalCents: Long,
    /** Solo categorías con gastos, de mayor a menor importe. */
    val byCategory: List<CategoryTotal>,
    /** "Sin movimientos", "1 movimiento", "3 movimientos". */
    val countLabel: String,
)

/**
 * Calcula el resumen del periodo, igual que render() en web/js/ui.js. [categories] es la lista
 * vigente (fijas + propias): con ella se resuelve la categoría de cada gasto (desconocida → Otros).
 */
fun summarize(gastos: List<Gasto>, categories: List<Category>): GastoSummary {
    val items = gastos.sortedWith(
        compareByDescending<Gasto> { it.date }.thenByDescending { it.createdMs },
    )
    val total = items.sumOf { it.amountCents }

    val byCategory = items
        .groupBy { resolveCategory(it.categoryId, categories) }
        .map { (category, list) ->
            val cents = list.sumOf { it.amountCents }
            CategoryTotal(category, cents, percentOf(cents, total))
        }
        .sortedByDescending { it.cents }

    val countLabel = when (items.size) {
        0 -> "Sin movimientos"
        1 -> "1 movimiento"
        else -> "${items.size} movimientos"
    }

    return GastoSummary(items, total, byCategory, countLabel)
}

/** Total de cada mes en céntimos: siempre 12 valores, índice 0 = enero. Para el gráfico anual. */
fun monthlyTotals(gastos: List<Gasto>): List<Long> {
    val totals = LongArray(12)
    gastos.forEach { totals[it.date.monthValue - 1] += it.amountCents }
    return totals.toList()
}

/** Porcentaje entero de [part] sobre [total]; 0 si el total es 0 (evita dividir entre cero). */
private fun percentOf(part: Long, total: Long): Int =
    if (total == 0L) 0 else (part * 100.0 / total).roundToInt()
