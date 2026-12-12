package com.sergiocv.misgastos.ui.gastos

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import com.sergiocv.misgastos.ui.theme.misGastosColors
import java.time.LocalDate

private val CardShape = RoundedCornerShape(16.dp)
private val IconShape = RoundedCornerShape(12.dp)

/**
 * Un movimiento, como tarjeta: icono de la categoría, concepto, "Hogar · 5 dic" e importe.
 * El clic se recibe aquí (y no en [modifier]) para aplicarlo DESPUÉS de recortar la forma:
 * así el efecto de pulsación respeta las esquinas redondeadas.
 *
 * Modo selección: [onLongClick] (mantener pulsado) lo empieza; con [selecting], la fila dice a
 * TalkBack si está marcada, y marcada ([selected]) lleva el fondo teñido y una ✓ en lugar del
 * icono (no se distingue solo por el color).
 */
@Composable
fun GastoRow(
    gasto: Gasto,
    category: Category,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selecting: Boolean = false,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val notSynced = stringResource(R.string.row_not_synced)
    val selectLabel = stringResource(R.string.row_select)
    val mark = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(2.dp, CardShape)
            .clip(CardShape)
            .background(misGastosColors().card)
            .then(if (selected) Modifier.background(mark.copy(alpha = 0.14f)) else Modifier)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                // TalkBack: "toca dos veces y mantén pulsado para Seleccionar".
                onLongClickLabel = if (onLongClick != null) selectLabel else null,
            )
            .then(if (selecting) Modifier.semantics { this.selected = selected } else Modifier)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(if (selected) mark else Color(category.colorArgb), IconShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (selected) "✓" else category.icon, color = Color.White, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text(
                gasto.concept,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    append(category.label)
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

@Preview(showBackground = true, backgroundColor = 0xFFF2F5F3)
@Composable
private fun GastoRowPreview() {
    MisGastosTheme {
        GastoRow(
            Gasto("1", "Alquiler", 78000, Category.CASA.id, LocalDate.of(2026, 12, 5), 0, pending = true),
            category = Category.CASA,
            onClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
