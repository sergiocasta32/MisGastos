package com.sergiocv.misgastos.model

/**
 * Filtro de la lista de movimientos: con [category] null devuelve [items] tal cual; si no,
 * solo los gastos de esa categoría, en el mismo orden. Solo se aplica a la lista: el total y
 * "Por categoría" siguen usando todos los gastos del periodo.
 */
fun filterByCategory(items: List<Gasto>, category: Category?): List<Gasto> =
    if (category == null) items else items.filter { it.category == category }
