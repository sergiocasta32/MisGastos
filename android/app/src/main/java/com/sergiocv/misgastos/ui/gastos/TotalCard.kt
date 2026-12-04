package com.sergiocv.misgastos.ui.gastos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.model.formatCents
import com.sergiocv.misgastos.ui.theme.MisGastosTheme

/** Tarjeta de color primario con el total del periodo ("TOTAL · DICIEMBRE", importe, nº de movimientos). */
@Composable
fun TotalCard(
    caption: String,
    totalCents: Long,
    countLabel: String,
    modifier: Modifier = Modifier,
) {
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Text(
            caption.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = onPrimary.copy(alpha = 0.85f),
        )
        Text(
            formatCents(totalCents),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
            color = onPrimary,
        )
        Text(
            countLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = onPrimary.copy(alpha = 0.9f),
        )
    }
}

@Preview
@Composable
private fun TotalCardPreview() {
    MisGastosTheme {
        TotalCard(caption = "Total · Diciembre", totalCents = 111519, countLabel = "8 movimientos")
    }
}
