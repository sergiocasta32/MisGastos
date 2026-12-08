package com.sergiocv.misgastos.ui.gastos

import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.Gasto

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
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        // Hueco al final para que el botón Añadir no tape el último movimiento.
        contentPadding = PaddingValues(bottom = 88.dp),
    ) {
        item(key = "total") {
            TotalCard(
                caption = state.period.totalCaption,
                totalCents = summary.totalCents,
                countLabel = summary.countLabel,
                comparison = state.comparison,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
        // Solo en la vista Anual (en Mensual monthlyTotals es null).
        state.monthlyTotals?.let { totals ->
            item(key = "year-chart") {
                YearChart(
                    totals = totals,
                    onMonthClick = onMonthClick,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            }
        }
        if (summary.byCategory.isNotEmpty()) {
            item(key = "categories-label") { SectionLabel(stringResource(R.string.gastos_by_category)) }
            items(summary.byCategory, key = { "category-${it.category.id}" }) {
                CategoryTotalRow(it, rowAnimation(rowsReady))
            }
            item(key = "categories-space") { Spacer(Modifier.height(16.dp)) }
        }
        item(key = "list-label") { SectionLabel(stringResource(R.string.gastos_movements)) }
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
                        .padding(vertical = 32.dp),
                )
            }
        } else {
            items(summary.items, key = { it.id }) { gasto ->
                GastoRow(gasto, rowAnimation(rowsReady).clickable { onEdit(gasto) })
            }
        }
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
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
    )
}
