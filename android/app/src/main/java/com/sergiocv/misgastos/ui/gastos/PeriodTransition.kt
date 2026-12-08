package com.sergiocv.misgastos.ui.gastos

import com.sergiocv.misgastos.model.Period

/** Cómo entra el contenido de un periodo nuevo: desde la derecha, desde la izquierda o con fundido. */
enum class PeriodTransition { FORWARD, BACKWARD, FADE }

/**
 * Tipo de transición al pasar de [from] a [to]. Igual que periodTransition() en web/js/model.js.
 * Cambiar de vista (Mensual ↔ Anual) es FADE: no hay un "lado" del que venir.
 */
fun periodTransition(from: Period, to: Period): PeriodTransition = when {
    from.mode != to.mode -> PeriodTransition.FADE
    to.start > from.start -> PeriodTransition.FORWARD
    to.start < from.start -> PeriodTransition.BACKWARD
    else -> PeriodTransition.FADE
}
