package com.sergiocv.misgastos.ui.gastos

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.CategoryTotal
import com.sergiocv.misgastos.model.formatCents
import com.sergiocv.misgastos.ui.theme.MisGastosTheme
import com.sergiocv.misgastos.ui.theme.misGastosColors

private const val SHARE_ANIM_MS = 250

/**
 * "Por categoría" del rediseño B: una barra repartida por colores (qué parte del total se lleva
 * cada categoría) y debajo un chip por categoría con icono, nombre e importe (de mayor a menor).
 * [animate] = false en la primera carga del periodo: entonces nada se anima.
 * Tocar un chip filtra la lista de movimientos por esa categoría ([onToggle], con su id);
 * [selected] es el id del filtro (null = sin filtro), que sale marcado.
 * [categories] es la lista vigente (fijas + propias): da el orden de los tramos de la barra.
 */
@Composable
fun CategorySummary(
    byCategory: List<CategoryTotal>,
    categories: List<Category>,
    animate: Boolean,
    selected: String?,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        ShareBar(byCategory, categories, animate)
        Spacer(Modifier.height(10.dp))
        FlowRow(
            // Si aparece o desaparece un chip, la tarjeta crece o encoge suave.
            modifier = if (animate) Modifier.animateContentSize(tween(SHARE_ANIM_MS)) else Modifier,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            byCategory.forEach { item ->
                CategoryChip(
                    item = item,
                    selected = item.category.id == selected,
                    onClick = { onToggle(item.category.id) },
                )
            }
        }
    }
}

/**
 * Barra repartida. Los tramos van en el orden de [categories] (no por importe): así cada
 * categoría ocupa siempre su sitio y, si cambia su importe, su tramo cambia de ancho suave en
 * vez de saltar de posición. Las categorías sin gastos no ocupan sitio.
 */
@Composable
private fun ShareBar(byCategory: List<CategoryTotal>, categories: List<Category>, animate: Boolean) {
    val total = byCategory.sumOf { it.cents }.coerceAtLeast(1L)
    val spec = if (animate) tween<Float>(SHARE_ANIM_MS) else snap()
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape),
    ) {
        // Ancho disponible, leído aquí: dentro de la Row, maxWidth (del BoxWithConstraints de
        // fuera) no se puede usar sin receptor explícito (Compose limita los ámbitos anidados).
        val barWidth = maxWidth
        Row(Modifier.fillMaxSize()) {
            var anyBefore = false
            categories.forEach { category ->
                // key: Compose identifica cada animación por su id y no por su posición, así que
                // crear o borrar una categoría propia no mezcla las animaciones de las demás.
                // Se llama para TODAS las categorías aunque su tramo no se pinte.
                val fraction by key(category.id) {
                    val cents = byCategory.firstOrNull { it.category == category }?.cents ?: 0L
                    animateFloatAsState(
                        targetValue = cents.toFloat() / total,
                        animationSpec = spec,
                        label = "share-${category.id}",
                    )
                }
                if (fraction > 0f) {
                    Box(
                        Modifier
                            .width(barWidth * fraction)
                            .fillMaxHeight()
                            // 2 dp de hueco antes de cada tramo salvo el primero (padding ANTES
                            // del fondo: el hueco queda sin pintar y se ve la tarjeta).
                            .padding(start = if (anyBefore) 2.dp else 0.dp)
                            .background(Color(category.colorArgb)),
                    )
                    anyBefore = true
                }
            }
        }
    }
}

/**
 * Chip: círculo del color de la categoría con su icono, nombre e importe. Pulsable: filtra la
 * lista. Marcado ([selected]) lleva un borde del color de la categoría.
 */
@Composable
private fun CategoryChip(item: CategoryTotal, selected: Boolean, onClick: () -> Unit) {
    val color = Color(item.category.colorArgb)
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = misGastosColors().chipTintAlpha))
            .then(if (selected) Modifier.border(1.5.dp, color, CircleShape) else Modifier)
            // selectable: TalkBack lo anuncia como "seleccionado" cuando es el filtro.
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .padding(start = 3.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(20.dp)
                .background(color, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(item.category.icon, fontSize = 10.sp, color = Color.White)
        }
        // Texto en el color normal (no en el de la categoría): contraste garantizado siempre.
        Text(
            item.category.label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 6.dp, end = 4.dp),
        )
        Text(
            formatCents(item.cents),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun CategorySummaryPreview() {
    MisGastosTheme {
        CategorySummary(
            byCategory = listOf(
                CategoryTotal(Category.CASA, 78000, 70),
                CategoryTotal(Category.COMIDA, 21500, 19),
                CategoryTotal(Category.OCIO, 12019, 11),
            ),
            categories = Category.FIXED,
            animate = false,
            selected = Category.COMIDA.id,
            onToggle = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
