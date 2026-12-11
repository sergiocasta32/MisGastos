package com.sergiocv.misgastos.ui.categories

import androidx.annotation.StringRes
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.CategoryNameError
import com.sergiocv.misgastos.model.MAX_CUSTOM_CATEGORIES

/** Lo que pintan la pantalla "Categorías" y la hoja de categoría. */
data class CategoriesUiState(
    /** Lista completa (fijas + propias) en el orden en que se muestra. */
    val categories: List<Category>,
    /** true hasta que llega la primera lista de Firestore. */
    val loading: Boolean,
    /** Hoja de categoría abierta (null = cerrada). */
    val editor: CategoryEditorState? = null,
) {
    /** Solo las del usuario. */
    val custom: List<Category> get() = categories.filter { it.isCustom }

    /** Si se puede crear otra (ya cargadas y por debajo del máximo). */
    val canAdd: Boolean get() = !loading && custom.size < MAX_CUSTOM_CATEGORIES
}

/**
 * Hoja de categoría abierta.
 * @param category la que se edita; null = nueva.
 * @param forGasto true si se abrió con "➕ Nueva" desde la hoja de un gasto: al guardar, la
 *   nueva queda elegida en ese gasto.
 * @param defaultColor color propuesto para una nueva.
 */
data class CategoryEditorState(
    val category: Category?,
    val forGasto: Boolean,
    val defaultColor: Long,
)

/** Resultado de guardar la hoja de categoría. */
sealed interface CategorySaveResult {
    /** El nombre no vale: la hoja sigue abierta y muestra [error]. */
    data class Invalid(val error: CategoryNameError) : CategorySaveResult

    /** Guardada (sin esperar al servidor) con este [id]. */
    data class Saved(val id: String) : CategorySaveResult
}

/** Avisos de una sola vez para el Snackbar de la pantalla "Categorías". */
sealed interface CategoriesMessage {
    data class Error(@param:StringRes val textRes: Int) : CategoriesMessage

    /** "Categoría borrada" con la acción Deshacer. */
    data object Deleted : CategoriesMessage
}
