package com.sergiocv.misgastos.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

/** Nombres de los meses para la UI, en el mismo orden que la web. */
val MONTHS: List<String> = listOf(
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre",
)

/** "2026-12-05" (formato de Firestore) → fecha. Null si falta o no es una fecha real. */
fun parseIsoDate(text: String?): LocalDate? {
    if (text == null) return null
    return try {
        LocalDate.parse(text)
    } catch (e: DateTimeParseException) {
        null
    }
}

/** Fecha → "2026-12-05", el formato que se guarda en Firestore. */
fun LocalDate.toIso(): String = toString()

/** Fecha corta para la lista de movimientos: "5 dic". */
fun LocalDate.shortLabel(): String = "$dayOfMonth ${MONTHS[monthValue - 1].take(3).lowercase()}"

/**
 * Milisegundos que devuelve el DatePicker de Material 3 → fecha.
 * El DatePicker da la medianoche en UTC del día elegido: hay que leerlos en UTC,
 * nunca en la zona del móvil, o en algunas zonas saldría el día anterior.
 */
fun utcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** Fecha → milisegundos de su medianoche en UTC (lo que espera el DatePicker). */
fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
