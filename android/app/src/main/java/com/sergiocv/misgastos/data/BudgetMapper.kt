package com.sergiocv.misgastos.data

import com.sergiocv.misgastos.model.MAX_CENTS

/**
 * Campos del documento `settings/budget` → presupuesto mensual en céntimos.
 * Devuelve null si no hay documento ([fields] null) o si `monthlyCents` no es un entero en
 * 1..[MAX_CENTS]: un documento raro cuenta como "sin presupuesto" y no rompe nada.
 * Firestore devuelve los enteros como Long; Int se acepta por si acaso.
 */
fun budgetFromFields(fields: Map<String, Any?>?): Long? {
    val cents = when (val value = fields?.get("monthlyCents")) {
        is Long -> value
        is Int -> value.toLong()
        else -> return null
    }
    return cents.takeIf { it in 1..MAX_CENTS }
}
