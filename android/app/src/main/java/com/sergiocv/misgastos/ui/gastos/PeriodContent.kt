package com.sergiocv.misgastos.ui.gastos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
                CategoryTotalRow(it)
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
                GastoRow(gasto, Modifier.clickable { onEdit(gasto) })
            }
        }
    }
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
