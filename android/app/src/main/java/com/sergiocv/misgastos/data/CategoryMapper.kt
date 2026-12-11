package com.sergiocv.misgastos.data

import com.sergiocv.misgastos.model.CATEGORY_NAME_MAX
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.CategoryInput
import java.util.Locale

/** Largo máximo de `icon` (como en firestore.rules): un emoji puede ocupar varios caracteres. */
private const val ICON_MAX = 8

/**
 * Campos de un documento `users/{uid}/categories/{id}` → [Category] propia.
 * Devuelve null si el nombre o el icono no son válidos, para omitirla sin que la app se cierre.
 * Un color que no sea `#rrggbb` usa el gris de "Otros".
 *
 * @param createdMs momento de creación en ms (lo saca el repositorio del timestamp `createdAt`).
 */
fun categoryFromFields(id: String, fields: Map<String, Any?>, createdMs: Long): Category? {
    val name = (fields["name"] as? String)?.trim() ?: return null
    if (name.isEmpty() || name.length > CATEGORY_NAME_MAX) return null
    val icon = fields["icon"] as? String ?: return null
    if (icon.isEmpty() || icon.length > ICON_MAX) return null
    val color = hexToColor(fields["color"] as? String) ?: Category.OTROS.colorArgb
    return Category(id, name, color, icon, createdMs)
}

/**
 * [CategoryInput] → campos para guardar en Firestore.
 * Sin `createdAt`/`updatedAt`: los añade el repositorio.
 */
fun CategoryInput.toFields(): Map<String, Any> = mapOf(
    "name" to name,
    "icon" to icon,
    "color" to colorToHex(colorArgb),
)

/** 0xFF1F8A8A → "#1f8a8a" (sin el canal alfa, en minúsculas, como la web). */
fun colorToHex(argb: Long): String = "#%06x".format(Locale.ROOT, argb and 0xFFFFFF)

private val HEX_COLOR = Regex("^#[0-9a-fA-F]{6}$")

/** "#1f8a8a" → 0xFF1F8A8A (opaco); null si no tiene la forma `#rrggbb`. */
fun hexToColor(hex: String?): Long? =
    if (hex != null && HEX_COLOR.matches(hex)) 0xFF000000 or hex.substring(1).toLong(16) else null
