package com.sergiocv.misgastos.ui.gastos

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.ui.theme.misGastosColors

/**
 * Todo lo que depende del periodo visible: total (con la comparación), gráfico anual,
 * desglose por categoría y lista de movimientos. Es lo que entra deslizándose al cambiar de
 * periodo; el selector Mensual/Anual y ‹ Mes › quedan fuera, fijos (ver GastosScreen).
 */
@Composable
fun PeriodContent(
    state: GastosUiState,
    onMonthClick: (Int) -> Unit,
    onEdit: (Gasto) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = state.summary
    // Las filas solo se animan con el periodo ya cargado: la primera carga no anima ninguna
    // (si no, al llegar los datos entrarían todas a la vez). LaunchedEffect corre DESPUÉS de
    // pintar, así que el primer pintado con datos aún sale sin animación. Como AnimatedContent
    // crea un PeriodContent nuevo por periodo, este remember vuelve a false en cada periodo.
    var rowsReady by remember { mutableStateOf(false) }
    LaunchedEffect(state.loading) {
        if (!state.loading) rowsReady = true
    }
    val hasCard = state.yearChart != null || summary.byCategory.isNotEmpty()
    // Sin padding lateral en la lista: el bloque del total va de borde a borde. Cada uno de los
    // demás elementos se pone su propio margen de 16 dp.
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        // Hueco al final para que el botón Añadir no tape el último movimiento.
        contentPadding = PaddingValues(bottom = 88.dp),
    ) {
        item(key = "total") {
            TotalCard(
                caption = state.period.totalCaption,
                totalCents = summary.totalCents,
                countLabel = summary.countLabel,
                comparison = state.comparison,
            )
        }
        if (hasCard) {
            item(key = "floating-card") {
                FloatingCard(
                    state = state,
                    animate = rowsReady,
                    onMonthClick = onMonthClick,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .overlapAbove(FloatingCardOverlap),
                )
            }
        }
        item(key = "list-label") {
            SectionLabel(
                stringResource(R.string.gastos_movements),
                Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
            )
        }
        if (summary.items.isEmpty()) {
            item(key = "empty") {
                Text(
                    if (state.loading) {
                        stringResource(R.string.gastos_loading)
                    } else {
                        stringResource(R.string.gastos_empty)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 32.dp),
                )
            }
        } else {
            items(summary.items, key = { it.id }) { gasto ->
                GastoRow(
                    gasto = gasto,
                    onClick = { onEdit(gasto) },
                    modifier = rowAnimation(rowsReady).padding(horizontal = 16.dp, vertical = 3.dp),
                )
            }
        }
    }
}

private val FloatingCardShape = RoundedCornerShape(18.dp)

/**
 * Tarjeta blanca que "flota" sobre el borde de abajo del bloque del total: en la vista Anual el
 * gráfico de 12 barras y, si hay gastos, "Por categoría" (barra repartida + chips).
 */
@Composable
private fun FloatingCard(
    state: GastosUiState,
    animate: Boolean,
    onMonthClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, FloatingCardShape)
            .background(misGastosColors().card, FloatingCardShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        state.yearChart?.let { chart ->
            // Provisional (tanda 8, tarea 2): las barras de siempre con la línea del año visible;
            // los meses sin dato, a 0. La tarea 3 lo cambia por el gráfico de líneas.
            YearChart(totals = chart.visible.totals.map { it ?: 0L }, onMonthClick = onMonthClick)
        }
        val byCategory = state.summary.byCategory
        if (byCategory.isNotEmpty()) {
            SectionLabel(
                stringResource(R.string.gastos_by_category),
                Modifier.padding(top = if (state.yearChart != null) 12.dp else 0.dp),
            )
            CategorySummary(byCategory, animate = animate)
        }
    }
}

/**
 * Sube el elemento [overlap] por encima de donde le toca y descuenta ese mismo alto de lo que
 * ocupa: se monta sobre el elemento anterior SIN dejar un hueco vacío debajo (un offset solo
 * lo movería y dejaría el hueco). Funciona porque la lista pinta en orden: este va encima.
 */
private fun Modifier.overlapAbove(overlap: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val overlapPx = overlap.roundToPx()
    layout(placeable.width, (placeable.height - overlapPx).coerceAtLeast(0)) {
        placeable.place(0, -overlapPx)
    }
}

private const val ROW_ENTER_MS = 250
private const val ROW_EXIT_MS = 150

/**
 * Fila que aparece con fundido, se va con fundido y se recoloca suave cuando cambia el orden.
 * Funciona gracias a las `key` de los items: así la lista sabe qué fila es cuál entre un
 * pintado y el siguiente. Es una extensión de LazyItemScope porque animateItem() solo existe
 * dentro de un item de la lista.
 */
private fun LazyItemScope.rowAnimation(enabled: Boolean): Modifier =
    if (enabled) {
        Modifier.animateItem(
            fadeInSpec = tween(ROW_ENTER_MS),
            placementSpec = tween(ROW_ENTER_MS),
            fadeOutSpec = tween(ROW_EXIT_MS),
        )
    } else {
        Modifier
    }

/** Título de sección en mayúsculas pequeñas: "POR CATEGORÍA", "MOVIMIENTOS". */
@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 2.dp, bottom = 8.dp),
    )
}
