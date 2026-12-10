package com.sergiocv.misgastos.ui.gastos

import com.sergiocv.misgastos.model.ViewMode
import com.sergiocv.misgastos.model.budgetStatus
import java.time.LocalDate

/** Cómo va la escucha del presupuesto: cargando, cargado (null = sin presupuesto) o fallida. */
sealed interface BudgetLoad {
    data object Loading : BudgetLoad
    data class Loaded(val cents: Long?) : BudgetLoad
    data object Failed : BudgetLoad
}

/**
 * Qué enseña el bloque del presupuesto para [state] (el estado del periodo visible).
 * Solo en la vista Mensual y solo cuando el mes y el presupuesto han llegado bien: así nunca se ve
 * "Te quedan 800,00 €" con un total de 0 que aún no es real. Usa el total del mes entero
 * ([GastosUiState.summary]), no la lista filtrada por categoría.
 */
fun budgetUiState(state: GastosUiState, load: BudgetLoad, today: LocalDate): BudgetUiState {
    if (state.period.mode != ViewMode.MONTH || state.loading || state.loadFailed) return BudgetUiState.Hidden
    if (load !is BudgetLoad.Loaded) return BudgetUiState.Hidden
    val cents = load.cents ?: return BudgetUiState.NotSet
    return BudgetUiState.Set(budgetStatus(cents, state.summary.totalCents, state.period.start, today))
}
