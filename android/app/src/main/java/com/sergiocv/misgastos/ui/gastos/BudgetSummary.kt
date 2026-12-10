package com.sergiocv.misgastos.ui.gastos

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.BudgetLevel
import com.sergiocv.misgastos.model.BudgetStatus
import com.sergiocv.misgastos.model.formatCents
import com.sergiocv.misgastos.ui.theme.MisGastosTheme
import com.sergiocv.misgastos.ui.theme.misGastosColors
import com.sergiocv.misgastos.ui.theme.totalBrush

/**
 * Bloque del presupuesto dentro del bloque verde del total (por eso el texto va en blanco).
 * - [BudgetUiState.Set]: "Te quedan X de Y" (o "Te has pasado…"), la barra y, si toca, "≈ Z al día".
 * - [BudgetUiState.NotSet]: el enlace "Fijar presupuesto mensual".
 * - [BudgetUiState.Hidden]: nada.
 * Tocarlo abre la hoja del presupuesto ([onClick]).
 */
@Composable
fun BudgetSummary(budget: BudgetUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    when (budget) {
        BudgetUiState.Hidden -> Unit
        BudgetUiState.NotSet -> Text(
            stringResource(R.string.budget_set_link),
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            textDecoration = TextDecoration.Underline,
            modifier = modifier
                // 48 dp de alto como mínimo: se toca bien aunque el texto sea pequeño.
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 14.dp),
        )
        is BudgetUiState.Set -> BudgetStatusBlock(budget.status, onClick, modifier)
    }
}

@Composable
private fun BudgetStatusBlock(status: BudgetStatus, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val budgetText = formatCents(status.budgetCents)
    val headline = if (status.remainingCents >= 0) {
        stringResource(R.string.budget_remaining, formatCents(status.remainingCents), budgetText)
    } else {
        stringResource(R.string.budget_over, formatCents(-status.remainingCents), budgetText)
    }
    // clickable junta los textos de dentro en un solo elemento: TalkBack lo lee de una vez.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Text(
            headline,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
        BudgetBar(status, Modifier.padding(vertical = 6.dp))
        status.perDayCents?.let { perDay ->
            Text(
                stringResource(R.string.budget_per_day, formatCents(perDay)),
                style = MaterialTheme.typography.bodySmall,
                // Blanco puro: al 90 % daba 4,14:1 abajo del degradado claro (< 4,5); así, 4,70.
                color = Color.White,
            )
        }
    }
}

/**
 * Barra de lo gastado: carril oscuro y relleno del color del nivel. El relleno crece suave al
 * cambiar (como las barras de la tanda 6). Semántica de progreso para los lectores de pantalla.
 */
@Composable
private fun BudgetBar(status: BudgetStatus, modifier: Modifier = Modifier) {
    val brand = misGastosColors()
    val fill = when (status.level) {
        BudgetLevel.NORMAL -> brand.budgetNormal
        BudgetLevel.WARNING -> brand.budgetWarning
        BudgetLevel.OVER -> brand.budgetOver
    }
    val fraction by animateFloatAsState(status.fraction, tween(BAR_MS), label = "budgetBar")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            // Negro translúcido: oscurece el verde de detrás, sea el tema claro o el oscuro.
            .background(Color.Black.copy(alpha = 0.28f))
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(status.fraction, 0f..1f) },
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .clip(RoundedCornerShape(50))
                .background(fill),
        )
    }
}

private const val BAR_MS = 400

@Preview
@Composable
private fun BudgetSummaryPreview() {
    MisGastosTheme {
        Column(
            Modifier
                .background(misGastosColors().totalBrush())
                .padding(20.dp),
        ) {
            BudgetSummary(
                budget = BudgetUiState.Set(
                    BudgetStatus(80000, 67000, 13000, BudgetLevel.WARNING, 0.8375f, 590),
                ),
                onClick = {},
            )
            BudgetSummary(budget = BudgetUiState.NotSet, onClick = {})
        }
    }
}
