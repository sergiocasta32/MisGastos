package com.sergiocv.misgastos.model

/**
 * Categorías fijas de la v1. Mismos ids, nombres, colores e iconos que la web
 * (web/js/model.js): un gasto creado en un cliente se ve igual en el otro.
 * El orden de las entradas es el orden en que se muestran.
 *
 * Los nombres viven aquí y no en strings.xml a propósito, igual que los meses (Dates.kt) y
 * los textos de Period y GastoSummary: son datos del dominio compartidos con la web, y
 * model/ es Kotlin puro (sin Android) para poder testearlo en la JVM. Los textos de
 * interfaz (botones, títulos, errores) sí están en res/values/strings.xml.
 */
enum class Category(
    val id: String,
    val label: String,
    val colorArgb: Long,
    val icon: String,
) {
    COMIDA("comida", "Comida", 0xFFE0813A, "🍽"),
    CASA("casa", "Hogar", 0xFF2F6D5B, "🏠"),
    TRANSPORTE("transporte", "Transporte", 0xFF3A6EA0, "🚗"),
    OCIO("ocio", "Ocio", 0xFF8B5CA0, "🎉"),
    SALUD("salud", "Salud", 0xFFC0493D, "➕"),
    COMPRAS("compras", "Compras", 0xFFC99A2E, "🛍"),
    OTROS("otros", "Otros", 0xFF6B7280, "•");

    companion object {
        /** Id guardado en Firestore → categoría. Desconocido o null → [OTROS]. */
        fun fromId(id: String?): Category = entries.firstOrNull { it.id == id } ?: OTROS
    }
}
