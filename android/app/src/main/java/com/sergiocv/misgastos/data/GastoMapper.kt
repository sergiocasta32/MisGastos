package com.sergiocv.misgastos.data

import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.GastoInput
import com.sergiocv.misgastos.model.isValidGasto
import com.sergiocv.misgastos.model.parseIsoDate
import com.sergiocv.misgastos.model.toIso

/**
 * Campos de un documento de Firestore → [Gasto].
 * Devuelve null si el documento no es válido (campo ausente, tipo incorrecto, fecha mala...),
 * para omitirlo sin que la app se cierre. El id de la categoría se guarda tal cual (puede ser
 * de una categoría propia y se resuelve al pintar); si falta o no es texto, "otros".
 *
 * @param createdMs momento de creación en ms (lo saca el repositorio del timestamp `createdAt`).
 * @param pending true si la escritura aún no ha llegado al servidor.
 */
fun gastoFromFields(
    id: String,
    fields: Map<String, Any?>,
    createdMs: Long,
    pending: Boolean,
): Gasto? {
    val concept = fields["concept"] as? String ?: return null
    val amountCents = when (val amount = fields["amountCents"]) {
        is Long -> amount
        is Int -> amount.toLong()
        else -> return null
    }
    val date = parseIsoDate(fields["date"] as? String) ?: return null
    val categoryId = fields["category"] as? String ?: Category.OTROS.id

    val input = GastoInput(concept, amountCents, categoryId, date)
    if (!isValidGasto(input)) return null

    return Gasto(id, concept, amountCents, categoryId, date, createdMs, pending)
}

/**
 * [GastoInput] → campos para guardar en Firestore.
 * Sin `createdAt`/`updatedAt`: los añade el repositorio con serverTimestamp().
 */
fun GastoInput.toFields(): Map<String, Any> = mapOf(
    "concept" to concept,
    "amountCents" to amountCents,
    "category" to categoryId,
    "date" to date.toIso(),
)
