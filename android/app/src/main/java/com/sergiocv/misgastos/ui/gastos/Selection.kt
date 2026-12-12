package com.sergiocv.misgastos.ui.gastos

/*
 * Reglas del modo selección de la lista de movimientos (igual que en web/js/model.js).
 * La selección es el conjunto de ids marcados: vacío = fuera del modo.
 * "Visibles" son los gastos que se ven en la lista (con el filtro por categoría aplicado).
 */

/** Marca [id] si no lo estaba y lo desmarca si lo estaba. */
fun toggleSelection(selected: Set<String>, id: String): Set<String> =
    if (id in selected) selected - id else selected + id

/**
 * "Todo": si ya están marcados todos los visibles, no deja ninguno (y se sale del modo); si no,
 * marca exactamente los visibles (los marcados que no se ven se quitan).
 */
fun selectAllOrNone(selected: Set<String>, visibleIds: List<String>): Set<String> =
    if (selected.containsAll(visibleIds)) emptySet() else visibleIds.toSet()

/**
 * Quita los marcados que ya no se ven (por el filtro, o porque el gasto ha desaparecido):
 * así nunca se mueve ni se borra algo que el usuario no está viendo.
 */
fun pruneSelection(selected: Set<String>, visibleIds: List<String>): Set<String> =
    selected intersect visibleIds.toSet()
