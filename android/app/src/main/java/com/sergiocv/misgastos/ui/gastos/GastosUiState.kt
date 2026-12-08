package com.sergiocv.misgastos.ui.gastos

import com.sergiocv.misgastos.model.Comparison
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.GastoSummary
import com.sergiocv.misgastos.model.Period

/**
 * Todo lo que pinta la pantalla principal.
 * [summary], [comparison] y [monthlyTotals] siempre corresponden a [period]:
 * nunca se ven datos de otro periodo.
 */
data class GastosUiState(
    val period: Period,
    val summary: GastoSummary,
    /** true hasta que llega el primer resultado de Firestore para [period]. */
    val loading: Boolean,
    /** La escucha de [period] falló: la lista vacía no significa "sin gastos". */
    val loadFailed: Boolean = false,
    /** Línea bajo el total frente al periodo anterior (null = no se muestra). */
    val comparison: Comparison? = null,
    /** Total de cada mes (índice 0 = enero) para el gráfico; solo en la vista Anual, null en Mensual. */
    val monthlyTotals: List<Long>? = null,
    /** Hoja de añadir/editar abierta (null = cerrada). */
    val editing: EditorState? = null,
)

/** Hoja de añadir/editar abierta. [gasto] es null al crear uno nuevo. */
data class EditorState(val gasto: Gasto?)
