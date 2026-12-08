package com.sergiocv.misgastos.ui.gastos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.formatCents
import com.sergiocv.misgastos.model.shortLabel
import com.sergiocv.misgastos.ui.theme.MisGastosTheme
import java.time.LocalDate

/** Un movimiento de la lista: icono de la categoría, concepto, "Hogar · 5 dic" e importe. */
@Composable
fun GastoRow(gasto: Gasto, modifier: Modifier = Modifier) {
    val notSynced = stringResource(R.string.row_not_synced)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(Color(gasto.category.colorArgb), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(gasto.category.icon, color = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(
                gasto.concept,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    append(gasto.category.label)
                    append(" · ")
                    append(gasto.date.shortLabel())
                    if (gasto.pending) append(" · ").append(notSynced)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            formatCents(gasto.amountCents),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun GastoRowPreview() {
    MisGastosTheme {
        GastoRow(
            Gasto("1", "Alquiler", 78000, Category.CASA, LocalDate.of(2026, 12, 5), 0, pending = true),
        )
    }
}
