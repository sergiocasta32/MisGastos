package com.sergiocv.misgastos.model

/**
 * Una categoría de gasto: una de las 7 fijas ([FIXED]) o una propia del usuario, guardada en
 * Firestore (`users/{uid}/categories/{id}`). Mismos ids, nombres, colores e iconos fijos que la
 * web (web/js/model.js): un gasto creado en un cliente se ve igual en el otro.
 *
 * Los nombres de las fijas viven aquí y no en strings.xml a propósito, igual que los meses
 * (Dates.kt) y los textos de Period y GastoSummary: son datos del dominio compartidos con la web,
 * y model/ es Kotlin puro (sin Android) para poder testearlo en la JVM. Los textos de interfaz
 * (botones, títulos, errores) sí están en res/values/strings.xml.
 *
 * @param createdMs momento de creación en ms; null en las fijas (así se distinguen de las propias).
 */
data class Category(
    val id: String,
    val label: String,
    val colorArgb: Long,
    val icon: String,
    val createdMs: Long? = null,
) {
    /** true si es una categoría del usuario (se puede cambiar y borrar); false si es fija. */
    val isCustom: Boolean get() = createdMs != null

    companion object {
        val COMIDA = Category("comida", "Comida", 0xFFE0813A, "🍽")
        val CASA = Category("casa", "Hogar", 0xFF2F6D5B, "🏠")
        val TRANSPORTE = Category("transporte", "Transporte", 0xFF3A6EA0, "🚗")
        val OCIO = Category("ocio", "Ocio", 0xFF8B5CA0, "🎉")
        val SALUD = Category("salud", "Salud", 0xFFC0493D, "➕")
        val COMPRAS = Category("compras", "Compras", 0xFFC99A2E, "🛍")
        val OTROS = Category("otros", "Otros", 0xFF6B7280, "•")

        /** Las 7 fijas, en el orden en que se muestran ("Otros" siempre la última). */
        val FIXED: List<Category> = listOf(COMIDA, CASA, TRANSPORTE, OCIO, SALUD, COMPRAS, OTROS)
    }
}
