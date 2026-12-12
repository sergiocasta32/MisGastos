package com.sergiocv.misgastos.ui.gastos

import com.sergiocv.misgastos.model.BudgetStatus
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.Comparison
import com.sergiocv.misgastos.model.filterByCategory
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.GastoSummary
import com.sergiocv.misgastos.model.Period
import com.sergiocv.misgastos.model.YearLine
import com.sergiocv.misgastos.model.allCategories
import com.sergiocv.misgastos.model.resolveCategory

/**
 * Todo lo que pinta la pantalla principal.
 * [summary], [comparison] y [yearChart] siempre corresponden a [period]:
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
    /** Gráfico anual de líneas; solo en la vista Anual, null en Mensual. */
    val yearChart: YearChartState? = null,
    /** Hoja de añadir/editar abierta (null = cerrada). */
    val editing: EditorState? = null,
    /** Id de la categoría elegida en "Por categoría" (null = sin filtro). Solo afecta a la lista. */
    val categoryFilter: String? = null,
    /** Lista vigente de categorías (fijas + propias), en el orden en que se muestran. */
    val categories: List<Category> = allCategories(emptyList()),
    /** Bloque del presupuesto bajo el total (solo en la vista Mensual). */
    val budget: BudgetUiState = BudgetUiState.Hidden,
    /** Hoja del presupuesto abierta (null = cerrada). */
    val budgetEditor: BudgetEditorState? = null,
    /** Ids de los gastos marcados en el modo selección (vacío = fuera del modo). */
    val selection: Set<String> = emptySet(),
    /** Hoja "Mover a…" abierta (solo en el modo selección). */
    val moveSheetOpen: Boolean = false,
) {
    /** true mientras se están marcando gastos (hay al menos uno marcado). */
    val selecting: Boolean get() = selection.isNotEmpty()

    /** Lo que muestra la lista de movimientos: [summary] filtrado por [categoryFilter]. */
    val listItems: List<Gasto> get() = filterByCategory(summary.items, categoryFilter, categories)

    /** Categoría con la que se pinta [gasto] (si ya no existe, "Otros"). */
    fun categoryOf(gasto: Gasto): Category = resolveCategory(gasto.categoryId, categories)
}

/**
 * Lo que pinta el gráfico anual.
 * - [visible]: la línea del año que se ve (siempre).
 * - [compared]: las líneas de los años comparados YA cargadas, en orden de encendido (la primera
 *   es la ocre discontinua, la segunda la azul de puntos).
 * - [availableYears]: los chips, del más reciente al más antiguo.
 * - [comparedYears]: chips encendidos además del visible (incluye los que aún cargan; no los
 *   que fallaron).
 */
data class YearChartState(
    val visible: YearLine,
    val compared: List<YearLine>,
    val availableYears: List<Int>,
    val comparedYears: List<Int>,
)

/** Hoja de añadir/editar abierta. [gasto] es null al crear uno nuevo. */
data class EditorState(val gasto: Gasto?)

/** Qué enseña el bloque del presupuesto. */
sealed interface BudgetUiState {
    /** Nada: cargando, algo falló o vista Anual. */
    data object Hidden : BudgetUiState

    /** Sin presupuesto: enlace "Fijar presupuesto mensual". */
    data object NotSet : BudgetUiState

    data class Set(val status: BudgetStatus) : BudgetUiState
}

/** Hoja del presupuesto abierta. [currentCents] es null si aún no hay presupuesto. */
data class BudgetEditorState(val currentCents: Long?)
