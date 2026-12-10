package com.sergiocv.misgastos.model

import java.time.LocalDate

/** Cómo va el gasto del mes frente al presupuesto. Decide el color de la barra. */
enum class BudgetLevel { NORMAL, WARNING, OVER }

/**
 * Lo que enseña el bloque del presupuesto en la vista Mensual.
 * [remainingCents] es negativo si se ha pasado; [fraction] (0..1) es lo que se llena la barra;
 * [perDayCents] es null fuera del mes en curso o si ya no queda nada.
 */
data class BudgetStatus(
    val budgetCents: Long,
    val spentCents: Long,
    val remainingCents: Long,
    val level: BudgetLevel,
    val fraction: Float,
    val perDayCents: Long?,
)

/**
 * Calcula el estado del presupuesto del mes de [month] (cualquier día de ese mes).
 * Mismas reglas que budgetStatus() en web/js/model.js. [budgetCents] es siempre > 0.
 */
fun budgetStatus(budgetCents: Long, spentCents: Long, month: LocalDate, today: LocalDate): BudgetStatus {
    val remaining = budgetCents - spentCents
    return BudgetStatus(
        budgetCents = budgetCents,
        spentCents = spentCents,
        remainingCents = remaining,
        level = budgetLevel(budgetCents, spentCents),
        fraction = (spentCents.toFloat() / budgetCents).coerceAtMost(1f),
        perDayCents = perDay(remaining, month, today),
    )
}

/** Umbral del 80 % con enteros (5·S < 4·B), sin decimales: web y Android dan lo mismo siempre. */
private fun budgetLevel(budget: Long, spent: Long): BudgetLevel = when {
    spent > budget -> BudgetLevel.OVER
    5 * spent >= 4 * budget -> BudgetLevel.WARNING
    else -> BudgetLevel.NORMAL
}

/** Lo que queda repartido entre los días que faltan, contando hoy, redondeando hacia abajo. */
private fun perDay(remaining: Long, month: LocalDate, today: LocalDate): Long? {
    val sameMonth = month.year == today.year && month.monthValue == today.monthValue
    if (!sameMonth || remaining <= 0) return null
    val daysLeft = today.lengthOfMonth() - today.dayOfMonth + 1
    return remaining / daysLeft
}
