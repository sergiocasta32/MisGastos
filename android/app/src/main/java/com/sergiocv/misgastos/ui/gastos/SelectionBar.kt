package com.sergiocv.misgastos.ui.gastos

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.Gasto

/** Lo que se puede hacer en el modo selección (se pasa de GastosRoute a la pantalla en un solo objeto). */
data class SelectionActions(
    val start: (Gasto) -> Unit,
    val toggle: (Gasto) -> Unit,
    val selectAll: () -> Unit,
    val exit: () -> Unit,
    val openMove: () -> Unit,
    val delete: () -> Unit,
)

/**
 * Barra del modo selección: sustituye a la de arriba ("MisGastos ◐ ⋯") mientras hay gastos
 * marcados. ✕ sale del modo; "Todo", "Mover a…" y 🗑 actúan sobre los marcados.
 * Es una TopAppBar como la normal: así respeta igual la barra de estado (edge-to-edge).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionBar(
    count: Int,
    onExit: () -> Unit,
    onSelectAll: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
) {
    val exitLabel = stringResource(R.string.selection_exit)
    val deleteLabel = stringResource(R.string.selection_delete)
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onExit, modifier = Modifier.semantics { contentDescription = exitLabel }) {
                Text("✕", fontSize = 20.sp)
            }
        },
        title = {
            Text(
                LocalResources.current.getQuantityString(R.plurals.selection_count, count, count),
                fontWeight = FontWeight.Medium,
            )
        },
        actions = {
            TextButton(onClick = onSelectAll) { Text(stringResource(R.string.selection_all), color = Color.White) }
            TextButton(onClick = onMove) { Text(stringResource(R.string.selection_move), color = Color.White) }
            IconButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = deleteLabel }) {
                Text("🗑", fontSize = 20.sp)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
        ),
    )
}
