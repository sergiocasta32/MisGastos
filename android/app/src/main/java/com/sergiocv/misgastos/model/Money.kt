package com.sergiocv.misgastos.model

/** Importe máximo de un gasto: 1.000.000,00 € (igual que firestore.rules). */
const val MAX_CENTS = 100_000_000L

/** Longitud máxima del concepto (igual que firestore.rules). */
const val CONCEPT_MAX = 100

/** Hasta 7 cifras de euros y, opcionalmente, coma o punto con 1–2 decimales (igual que la web). */
private val AMOUNT_REGEX = Regex("""(\d{1,7})(?:[.,](\d{1,2}))?""")

/**
 * Texto del formulario ("12", "12,5", " 12.50 ") → céntimos.
 * Devuelve null si el texto no es un importe válido o está fuera de 1..[MAX_CENTS].
 */
fun parseEurosToCents(text: String): Long? {
    val match = AMOUNT_REGEX.matchEntire(text.trim()) ?: return null
    val euros = match.groupValues[1].toLong()
    // Grupo opcional sin coincidencia → "". "5" → "50" céntimos; "" → "00".
    val decimals = match.groupValues[2].padEnd(2, '0').toLong()
    val cents = euros * 100 + decimals
    return cents.takeIf { it in 1..MAX_CENTS }
}

/**
 * Céntimos → texto para la UI: 111519 → "1.115,19 €" (con espacio de no separación).
 * Se hace a mano y no con NumberFormat para que salga igual en los tests de la JVM y en el móvil.
 */
fun formatCents(cents: Long): String {
    val thousands = (cents / 100).toString()
        .reversed()
        .chunked(3)
        .joinToString(".")
        .reversed()
    return "$thousands,${twoDigitCents(cents)} €"
}

/** Céntimos → texto editable del formulario: 1250 → "12,50". */
fun centsToInput(cents: Long): String = "${cents / 100},${twoDigitCents(cents)}"

/** Los dos últimos dígitos (los céntimos) siempre con dos cifras: 5 → "05". */
private fun twoDigitCents(cents: Long): String = (cents % 100).toString().padStart(2, '0')
