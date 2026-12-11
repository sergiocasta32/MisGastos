package com.sergiocv.misgastos.widget

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

/** Lo que pinta el widget: el mes del título y qué va en lugar del importe (del mismo día). */
data class WidgetData(val month: String, val state: WidgetState)

/*
 * Por qué se guarda en el estado de Glance (Preferences) en vez de pasarlo directo al dibujo:
 * tras pintarse, el widget sigue "despierto" unos 45 s. Si en ese rato se pide actualizarlo, Glance
 * solo lo vuelve a dibujar con su ESTADO, sin volver a leer los datos. Guardando aquí lo leído y
 * pintando siempre desde aquí, ninguna actualización se pierde (p. ej. guardar un gasto justo
 * después de abrir la app desde el "+", o cambiar de cuenta).
 */
private val MONTH = stringPreferencesKey("month")
private val KIND = stringPreferencesKey("kind")
private val CENTS = longPreferencesKey("cents")

private const val KIND_TOTAL = "total"
private const val KIND_SIGNED_OUT = "signed_out"
private const val KIND_UNAVAILABLE = "unavailable"

/** Guarda [data], sustituyendo lo anterior (también el total de otra cuenta). */
fun MutablePreferences.putWidgetData(data: WidgetData) {
    this[MONTH] = data.month
    when (val state = data.state) {
        is WidgetState.Total -> {
            this[KIND] = KIND_TOTAL
            this[CENTS] = state.cents
        }
        WidgetState.SignedOut -> {
            this[KIND] = KIND_SIGNED_OUT
            remove(CENTS)
        }
        WidgetState.Unavailable -> {
            this[KIND] = KIND_UNAVAILABLE
            remove(CENTS)
        }
    }
}

/** Lo guardado, o null si aún no hay nada (widget recién puesto) o está incompleto. */
fun Preferences.widgetData(): WidgetData? {
    val month = this[MONTH] ?: return null
    val state = when (this[KIND]) {
        KIND_TOTAL -> WidgetState.Total(this[CENTS] ?: return null)
        KIND_SIGNED_OUT -> WidgetState.SignedOut
        KIND_UNAVAILABLE -> WidgetState.Unavailable
        else -> return null
    }
    return WidgetData(month, state)
}
