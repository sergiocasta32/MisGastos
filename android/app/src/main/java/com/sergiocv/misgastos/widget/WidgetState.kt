package com.sergiocv.misgastos.widget

import com.sergiocv.misgastos.data.gastoFromFields
import com.sergiocv.misgastos.model.MONTHS
import java.time.LocalDate

/** Qué enseña el widget en lugar del importe. */
sealed interface WidgetState {
    /** Sin sesión: "Inicia sesión". */
    data object SignedOut : WidgetState

    /** No se ha podido leer el mes: "—". Nunca un 0 falso. */
    data object Unavailable : WidgetState

    data class Total(val cents: Long) : WidgetState
}

/**
 * Resultado de la lectura puntual del mes en Firestore: los campos de cada documento y si vienen
 * de la caché del móvil (sin conexión) en vez del servidor.
 */
data class MonthRead(val documents: List<Map<String, Any?>>, val fromCache: Boolean)

/**
 * Estado del widget para el usuario [uid] (null = sin sesión) a partir de [read] (null = la
 * lectura falló o tardó demasiado). Vacío y de caché cuenta como "no se sabe": sin red y sin nada
 * guardado, la caché devuelve vacío aunque el mes tenga gastos. Los documentos que no son un gasto
 * válido no suman (mismas reglas que la lista de la app).
 */
fun widgetState(uid: String?, read: MonthRead?): WidgetState = when {
    uid == null -> WidgetState.SignedOut
    read == null -> WidgetState.Unavailable
    read.fromCache && read.documents.isEmpty() -> WidgetState.Unavailable
    else -> WidgetState.Total(
        read.documents.sumOf { fields ->
            gastoFromFields(id = "", fields = fields, createdMs = 0, pending = false)?.amountCents ?: 0L
        },
    )
}

/** Nombre del mes de [today] para el título: "Diciembre". Sale del mismo día que la lectura. */
fun widgetTitleMonth(today: LocalDate): String = MONTHS[today.monthValue - 1]
