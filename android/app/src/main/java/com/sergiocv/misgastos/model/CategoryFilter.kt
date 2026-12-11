package com.sergiocv.misgastos.model

/**
 * Filtro de la lista de movimientos: con [categoryId] null devuelve [items] tal cual; si no,
 * solo los gastos de esa categoría, en el mismo orden. Compara la categoría ya resuelta con
 * [categories]: filtrar por "otros" incluye los gastos de categorías que ya no existen.
 * Solo se aplica a la lista: el total y "Por categoría" siguen usando todos los gastos del periodo.
 */
fun filterByCategory(items: List<Gasto>, categoryId: String?, categories: List<Category>): List<Gasto> =
    if (categoryId == null) {
        items
    } else {
        items.filter { resolveCategory(it.categoryId, categories).id == categoryId }
    }
