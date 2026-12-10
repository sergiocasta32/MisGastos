package com.sergiocv.misgastos.model

import java.time.LocalDate

/** Un gasto tal y como lo usa la app (ya leído de Firestore). */
data class Gasto(
    val id: String,
    val concept: String,
    val amountCents: Long,
    val category: Category,
    val date: LocalDate,
    /** Momento de creación en ms, para ordenar gastos del mismo día. */
    val createdMs: Long,
    /** true mientras la escritura no ha llegado al servidor ("sin sincronizar"). */
    val pending: Boolean,
)

/** Lo que el usuario rellena en la hoja de añadir/editar, ya validado. */
data class GastoInput(
    val concept: String,
    val amountCents: Long,
    val category: Category,
    val date: LocalDate,
)

/** Los campos que el usuario puede editar (sin id, fecha de creación ni estado de sincronización). */
fun Gasto.toInput(): GastoInput = GastoInput(concept, amountCents, category, date)

/** Mismas comprobaciones que isValidGasto() en firestore.rules. */
fun isValidGasto(input: GastoInput): Boolean =
    input.concept.length in 1..CONCEPT_MAX && input.amountCents in 1..MAX_CENTS

/**
 * Textos del formulario → [GastoInput], o null si el importe no es válido.
 * El concepto se recorta, se limita a [CONCEPT_MAX] caracteres y, si queda vacío, pasa a "Gasto".
 */
fun buildGastoInput(
    conceptText: String,
    amountText: String,
    category: Category,
    date: LocalDate,
): GastoInput? {
    val cents = parseEurosToCents(amountText) ?: return null
    val concept = conceptText.trim().take(CONCEPT_MAX).ifEmpty { "Gasto" }
    return GastoInput(concept, cents, category, date)
}
