package com.sergiocv.misgastos.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.ui.theme.misGastosColors

/**
 * Pantalla "Categorías": las fijas (solo para ver) y las tuyas (tocar una la edita), más el botón
 * para crear una nueva. La hoja de categoría y los avisos los pone quien la llama (GastosRoute).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    state: CategoriesUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onNew: () -> Unit,
    onEdit: (Category) -> Unit,
) {
    val backLabel = stringResource(R.string.categories_back)
    Scaffold(
        containerColor = misGastosColors().screenBackground,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.categories_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = backLabel }) {
                        Text("←", fontSize = 22.sp)
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "fixed-label") { SectionLabel(stringResource(R.string.categories_fixed)) }
            items(state.categories.filterNot { it.isCustom }, key = { it.id }) { category ->
                CategoryRow(category, onClick = null)
            }

            item(key = "custom-label") {
                SectionLabel(stringResource(R.string.categories_custom), Modifier.padding(top = 16.dp))
            }
            if (state.custom.isEmpty() && !state.loading) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.categories_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            items(state.custom, key = { it.id }) { category ->
                CategoryRow(category, onClick = { onEdit(category) })
            }

            item(key = "new") {
                Button(
                    onClick = onNew,
                    enabled = state.canAdd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                ) {
                    Text(stringResource(R.string.categories_new))
                }
                // Al llegar al máximo se dice por qué el botón no responde.
                if (!state.loading && !state.canAdd) {
                    Text(
                        stringResource(R.string.categories_limit),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

private val IconShape = RoundedCornerShape(10.dp)

/**
 * Una categoría: icono sobre su color y nombre. Con [onClick] (las tuyas) se puede tocar para
 * editarla y lleva un ✏️; sin él (las fijas) es solo informativa.
 */
@Composable
private fun CategoryRow(category: Category, onClick: (() -> Unit)?) {
    val editLabel = stringResource(R.string.categories_edit, category.label)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(
                if (onClick != null) {
                    Modifier
                        .clickable(onClick = onClick)
                        .semantics { contentDescription = editLabel }
                } else {
                    Modifier
                },
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(Color(category.colorArgb), IconShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(category.icon, color = Color.White)
        }
        Text(category.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (onClick != null) Text("✏️")
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(bottom = 4.dp),
    )
}
