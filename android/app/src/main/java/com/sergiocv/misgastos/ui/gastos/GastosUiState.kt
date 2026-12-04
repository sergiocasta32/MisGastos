package com.sergiocv.misgastos.ui.gastos

import com.sergiocv.misgastos.model.GastoSummary
import com.sergiocv.misgastos.model.Period

/**
 * Todo lo que pinta la pantalla principal.
 * [summary] siempre corresponde a [period]: nunca se ven gastos de otro periodo.
 */
data class GastosUiState(
    val period: Period,
    val summary: GastoSummary,
    /** true hasta que llega el primer resultado de Firestore para [period]. */
    val loading: Boolean,
)
