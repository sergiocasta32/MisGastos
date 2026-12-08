package com.sergiocv.misgastos.ui.gastos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.ViewMode

/** Conecta la pantalla principal con su ViewModel (estado + avisos del Snackbar). */
@Composable
fun GastosRoute(
    email: String,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: GastosViewModel = viewModel(factory = GastosViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    // Los avisos llegan como id de texto; se traducen aquí (dentro de la corrutina no hay stringResource).
    val resources = LocalResources.current

    // Recoge los avisos mientras la pantalla está visible; cada uno se muestra una sola vez.
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(resources.getString(it)) }
    }

    GastosScreen(
        state = state,
        email = email,
        snackbarHostState = snackbarHostState,
        onModeChange = viewModel::setMode,
        onShift = viewModel::shiftPeriod,
        onMonthClick = viewModel::openMonth,
        onAdd = viewModel::openNew,
        onEdit = viewModel::openEdit,
        onToggleTheme = onToggleTheme,
        onSignOut = onSignOut,
    )

    state.editing?.let { editor ->
        GastoSheet(
            editor = editor,
            onSave = viewModel::save,
            onDelete = viewModel::delete,
            onDismiss = viewModel::closeEditor,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GastosScreen(
    state: GastosUiState,
    email: String,
    snackbarHostState: SnackbarHostState,
    onModeChange: (ViewMode) -> Unit,
    onShift: (Int) -> Unit,
    onMonthClick: (Int) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Gasto) -> Unit,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit,
) {
    // semantics { } no es @Composable: el texto se lee antes, aquí.
    val changeThemeLabel = stringResource(R.string.gastos_change_theme)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Medium) },
                actions = {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.semantics { contentDescription = changeThemeLabel },
                    ) {
                        Text("◐", fontSize = 20.sp)
                    }
                    AccountMenu(email = email, onSignOut = onSignOut)
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Text("+", fontSize = 22.sp) },
                text = { Text(stringResource(R.string.gastos_add)) },
            )
        },
    ) { innerPadding ->
        val summary = state.summary
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            // Hueco al final para que el botón Añadir no tape el último movimiento.
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            item(key = "mode") {
                ModeSelector(selected = state.period.mode, onModeChange = onModeChange)
            }
            item(key = "period") {
                PeriodNavigator(label = state.period.label, onShift = onShift)
            }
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
}

/** Botón ⋯ de la barra superior: menú con el correo y "Cerrar sesión". */
@Composable
private fun AccountMenu(email: String, onSignOut: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val menuLabel = stringResource(R.string.gastos_menu)
    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.semantics { contentDescription = menuLabel },
        ) {
            Text("⋯", fontSize = 22.sp)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(email) }, onClick = {}, enabled = false)
            DropdownMenuItem(
                text = { Text(stringResource(R.string.gastos_sign_out)) },
                onClick = {
                    expanded = false
                    onSignOut()
                },
            )
        }
    }
}

/** Selector segmentado Mensual / Anual. */
@Composable
private fun ModeSelector(selected: ViewMode, onModeChange: (ViewMode) -> Unit) {
    val modes = ViewMode.entries
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 8.dp),
    ) {
        modes.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onModeChange(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
            ) {
                Text(
                    when (mode) {
                        ViewMode.MONTH -> stringResource(R.string.gastos_mode_month)
                        ViewMode.YEAR -> stringResource(R.string.gastos_mode_year)
                    },
                )
            }
        }
    }
}

/** ‹ Diciembre 2026 › */
@Composable
private fun PeriodNavigator(label: String, onShift: (Int) -> Unit) {
    val previousLabel = stringResource(R.string.gastos_previous_period)
    val nextLabel = stringResource(R.string.gastos_next_period)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(
            onClick = { onShift(-1) },
            modifier = Modifier.semantics { contentDescription = previousLabel },
        ) {
            Text("‹", fontSize = 26.sp)
        }
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
        IconButton(
            onClick = { onShift(1) },
            modifier = Modifier.semantics { contentDescription = nextLabel },
        ) {
            Text("›", fontSize = 26.sp)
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
