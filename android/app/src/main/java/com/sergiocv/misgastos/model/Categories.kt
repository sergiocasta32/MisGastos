package com.sergiocv.misgastos.model

import java.text.Normalizer
import java.util.Locale

/** Largo máximo del nombre de una categoría propia (igual que en firestore.rules). */
const val CATEGORY_NAME_MAX = 30

/** Cuántas categorías propias puede tener el usuario como mucho. */
const val MAX_CUSTOM_CATEGORIES = 20

/** Iconos que se pueden elegir para una categoría propia (todos de un solo carácter, como en la web). */
val CATEGORY_ICONS: List<String> = listOf(
    "🐶", "🎁", "📚", "🛫", "💡", "👶", "🎓", "💼", "🎾", "🎮", "☕", "📱", "🧾", "🎵", "💈", "🌱",
)

/** Colores que se pueden elegir para una categoría propia (mismos valores que la web). */
val CATEGORY_COLORS: List<Long> = listOf(
    0xFF1F8A8A, 0xFFC2477F, 0xFF5B5FC7, 0xFF4F8A2F, 0xFF8A5A3C, 0xFF2A8FBD, 0xFF8E2C48, 0xFFA855C7,
)

/** Lo que el usuario rellena en la hoja de categoría. */
data class CategoryInput(val name: String, val icon: String, val colorArgb: Long)

/** Por qué no vale un nombre de categoría. */
enum class CategoryNameError { EMPTY, TOO_LONG, DUPLICATE }

/**
 * Lista completa en el orden en que se muestra: las 6 primeras fijas, luego las propias por orden
 * de creación (a igualdad, por id) y "Otros" siempre la última.
 */
fun allCategories(custom: List<Category>): List<Category> =
    Category.FIXED.dropLast(1) +
        custom.sortedWith(compareBy<Category>({ it.createdMs }, { it.id })) +
        Category.OTROS

/** Id guardado en un gasto → su categoría. Desconocido (p. ej. borrada) o null → "Otros". */
fun resolveCategory(id: String?, categories: List<Category>): Category =
    categories.firstOrNull { it.id == id } ?: Category.OTROS

/**
 * Comprueba el nombre de una categoría propia: no vacío (tras recortar espacios), como mucho
 * [CATEGORY_NAME_MAX] caracteres y sin repetir el de otra (sin distinguir mayúsculas ni tildes).
 * [editingId] es la categoría que se está editando: su propio nombre no cuenta como repetido.
 * Devuelve null si el nombre vale.
 */
fun validateCategoryName(name: String, categories: List<Category>, editingId: String?): CategoryNameError? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return CategoryNameError.EMPTY
    if (trimmed.length > CATEGORY_NAME_MAX) return CategoryNameError.TOO_LONG
    val key = comparableName(trimmed)
    val repeated = categories.any { it.id != editingId && comparableName(it.label) == key }
    return if (repeated) CategoryNameError.DUPLICATE else null
}

/** "  Máscotas" → "mascotas": sin espacios de los lados, en minúsculas y sin tildes. */
private fun comparableName(name: String): String =
    Normalizer.normalize(name.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        // NFD separa "á" en "a" + tilde; \p{Mn} son esas marcas sueltas, que se quitan.
        .replace(Regex("\\p{Mn}+"), "")

/** Color que se propone al crear una: el primero de la paleta que no use ninguna propia. */
fun defaultCategoryColor(custom: List<Category>): Long {
    val used = custom.map { it.colorArgb }.toSet()
    return CATEGORY_COLORS.firstOrNull { it !in used } ?: CATEGORY_COLORS.first()
}
