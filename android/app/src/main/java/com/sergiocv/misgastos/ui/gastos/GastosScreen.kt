package com.sergiocv.misgastos.ui.gastos

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.ui.categories.CategoriesMessage
import com.sergiocv.misgastos.ui.categories.CategoriesScreen
import com.sergiocv.misgastos.ui.categories.CategoriesViewModel
import com.sergiocv.misgastos.ui.categories.CategorySaveResult
import com.sergiocv.misgastos.ui.categories.CategorySheet
import com.sergiocv.misgastos.model.ViewMode
import com.sergiocv.misgastos.ui.theme.headerBrush
import com.sergiocv.misgastos.ui.theme.misGastosColors
import kotlinx.coroutines.launch

/** Conecta la pantalla principal con su ViewModel (estado + avisos del Snackbar). */
@Composable
fun GastosRoute(
    email: String,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit,
    addGastoPending: Boolean,
    onAddGastoHandled: () -> Unit,
    viewModel: GastosViewModel = viewModel(factory = GastosViewModel.Factory),
    categoriesViewModel: CategoriesViewModel = viewModel(factory = CategoriesViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val categoriesState by categoriesViewModel.uiState.collectAsStateWithLifecycle()

    // Pantalla "Categorías" encima de la principal, sin librería de navegación: un booleano que
    // sobrevive al giro. Se sale con ← o con el botón Atrás del sistema (BackHandler, más abajo).
    var showCategories by rememberSaveable { mutableStateOf(false) }

    // Id de la categoría recién creada con "➕ Nueva" desde la hoja del gasto, hasta que la hoja
    // la deja elegida.
    var pickedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }

    // "Nuevo gasto" pedido desde el atajo o el widget: se abre y se marca como atendido, una vez.
    LaunchedEffect(addGastoPending) {
        if (addGastoPending) {
            viewModel.openNewFromShortcut()
            onAddGastoHandled()
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    // Los avisos llegan como id de texto; se traducen aquí (dentro de la corrutina no hay stringResource).
    val resources = LocalResources.current

    // Recoge los avisos mientras la pantalla está visible; cada uno se muestra una sola vez.
    // showSnackbar() suspende hasta que el aviso se va: cada uno va en su propio launch para que
    // uno nuevo no espere en cola al anterior, sino que lo sustituya (dismiss).
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                when (message) {
                    is GastosMessage.Error ->
                        snackbarHostState.showSnackbar(resources.getString(message.textRes))
                    is GastosMessage.Deleted -> {
                        val result = snackbarHostState.showSnackbar(
                            message = resources.getString(R.string.gastos_deleted),
                            actionLabel = resources.getString(R.string.undo),
                            duration = SnackbarDuration.Short,
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete()
                    }
                    is GastosMessage.Moved -> {
                        val result = snackbarHostState.showSnackbar(
                            message = resources.getQuantityString(
                                R.plurals.gastos_moved,
                                message.count,
                                message.count,
                                message.categoryLabel,
                            ),
                            actionLabel = resources.getString(R.string.undo),
                            duration = SnackbarDuration.Short,
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.undoMove()
                    }
                    is GastosMessage.DeletedMany -> {
                        val result = snackbarHostState.showSnackbar(
                            message = resources.getQuantityString(
                                R.plurals.gastos_deleted_many,
                                message.count,
                                message.count,
                            ),
                            actionLabel = resources.getString(R.string.undo),
                            duration = SnackbarDuration.Short,
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.undoDeleteMany()
                    }
                }
            }
        }
    }

    // Avisos de categorías: salen en la pantalla que se esté viendo (cada una tiene su Snackbar).
    val categoriesSnackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    /** Muestra un aviso de categorías en [host]; si es "borrada", con Deshacer. */
    fun showCategoryMessage(host: SnackbarHostState, message: CategoriesMessage) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            when (message) {
                is CategoriesMessage.Error -> host.showSnackbar(resources.getString(message.textRes))
                CategoriesMessage.Deleted -> {
                    val result = host.showSnackbar(
                        message = resources.getString(R.string.category_deleted),
                        actionLabel = resources.getString(R.string.undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) categoriesViewModel.undoDelete()
                }
            }
        }
    }

    // Último aviso mostrado en Categorías, para poder pasarlo a la pantalla principal al salir.
    var lastCategoriesMessage by remember { mutableStateOf<CategoriesMessage?>(null) }

    // Al salir de Categorías, su aviso pendiente se pasa a la pantalla principal (con Deshacer
    // y su tiempo desde cero). El tiempo de un aviso lo cuenta su SnackbarHost, que deja de
    // existir al salir: si se dejara ahí, se quedaría congelado y reaparecería la próxima vez que
    // se entrase en Categorías.
    val leaveCategories = {
        val pending = categoriesSnackbar.currentSnackbarData
        val message = lastCategoriesMessage
        pending?.dismiss()
        showCategories = false
        if (pending != null && message != null) showCategoryMessage(snackbarHostState, message)
    }
    BackHandler(enabled = showCategories, onBack = leaveCategories)
    val currentShowCategories by rememberUpdatedState(showCategories)
    LaunchedEffect(categoriesViewModel) {
        categoriesViewModel.messages.collect { message ->
            val onCategories = currentShowCategories
            if (onCategories) lastCategoriesMessage = message
            showCategoryMessage(if (onCategories) categoriesSnackbar else snackbarHostState, message)
        }
    }

    if (showCategories) {
        CategoriesScreen(
            state = categoriesState,
            snackbarHostState = categoriesSnackbar,
            onBack = leaveCategories,
            onNew = { categoriesViewModel.openNew() },
            onEdit = categoriesViewModel::openEdit,
        )
    } else {
        GastosScreen(
            state = state,
            email = email,
            snackbarHostState = snackbarHostState,
            onModeChange = viewModel::setMode,
            onShift = viewModel::shiftPeriod,
            onMonthClick = viewModel::openMonth,
            onToggleYear = viewModel::toggleYear,
            onToggleCategory = viewModel::toggleCategory,
            onClearFilter = viewModel::clearCategoryFilter,
            onAdd = viewModel::openNew,
            onAddCategory = { categoriesViewModel.openNew() },
            onEdit = viewModel::openEdit,
            onBudgetClick = viewModel::openBudget,
            onOpenCategories = { showCategories = true },
            onToggleTheme = onToggleTheme,
            onSignOut = onSignOut,
            selectionActions = SelectionActions(
                start = viewModel::startSelection,
                toggle = viewModel::toggleSelected,
                selectAll = viewModel::selectAll,
                exit = viewModel::clearSelection,
                openMove = viewModel::openMove,
                delete = viewModel::deleteSelected,
            ),
        )
    }

    if (state.moveSheetOpen) {
        MoveSheet(
            count = state.selection.size,
            categories = state.categories,
            onPick = viewModel::moveSelected,
            onDismiss = viewModel::closeMove,
        )
    }

    state.editing?.let { editor ->
        GastoSheet(
            editor = editor,
            categories = state.categories,
            canAddCategory = categoriesState.canAdd,
            pickedCategoryId = pickedCategoryId,
            onNewCategory = { categoriesViewModel.openNew(forGasto = true) },
            onPickedCategoryConsumed = { pickedCategoryId = null },
            onSave = viewModel::save,
            onDelete = viewModel::delete,
            onDismiss = viewModel::closeEditor,
        )
    }

    // Después de la hoja del gasto: así, abierta desde "➕ Nueva", queda encima de ella.
    categoriesState.editor?.let { editor ->
        CategorySheet(
            editor = editor,
            onSave = { name, icon, color ->
                when (val result = categoriesViewModel.save(name, icon, color)) {
                    is CategorySaveResult.Invalid -> result.error
                    is CategorySaveResult.Saved -> {
                        if (editor.forGasto) pickedCategoryId = result.id
                        null
                    }
                    null -> null
                }
            },
            onDelete = categoriesViewModel::delete,
            onDismiss = categoriesViewModel::closeEditor,
        )
    }

    state.budgetEditor?.let { editor ->
        BudgetSheet(
            editor = editor,
            onSave = viewModel::saveBudget,
            onClear = viewModel::clearBudget,
            onDismiss = viewModel::closeBudget,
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
    onToggleYear: (Int) -> Unit,
    onToggleCategory: (String) -> Unit,
    onClearFilter: () -> Unit,
    onAdd: () -> Unit,
    onAddCategory: () -> Unit,
    onEdit: (Gasto) -> Unit,
    onBudgetClick: () -> Unit,
    onOpenCategories: () -> Unit,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit,
    selectionActions: SelectionActions,
) {
    // semantics { } no es @Composable: el texto se lee antes, aquí.
    val changeThemeLabel = stringResource(R.string.gastos_change_theme)
    val brand = misGastosColors()
    // "+ Añadir" desplegado (Gasto / Categoría). rememberSaveable: sobrevive al giro.
    var addExpanded by rememberSaveable { mutableStateOf(false) }
    // En el modo selección, Atrás sale del modo (antes que cerrar la app).
    BackHandler(enabled = state.selecting, onBack = selectionActions.exit)
    // Box: AddMenu se pinta encima del Scaffold entero (su fondo oscuro tapa también la cabecera).
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = brand.screenBackground,
            topBar = {
                // Parte FIJA de la cabecera, sobre la mitad de arriba del degradado. El degradado se
                // pinta también detrás de la barra de estado (la app es edge-to-edge); la TopAppBar ya
                // deja ese hueco por sí sola. Todo lo de dentro, en blanco.
                CompositionLocalProvider(LocalContentColor provides Color.White) {
                    Column(Modifier.background(brand.headerBrush())) {
                        // Con gastos marcados, la barra de selección ocupa el sitio de la de arriba.
                        if (state.selecting) {
                            SelectionBar(
                                count = state.selection.size,
                                onExit = selectionActions.exit,
                                onSelectAll = selectionActions.selectAll,
                                onMove = selectionActions.openMove,
                                onDelete = selectionActions.delete,
                            )
                        } else TopAppBar(
                            title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Medium) },
                            actions = {
                                IconButton(
                                    onClick = onToggleTheme,
                                    modifier = Modifier.semantics { contentDescription = changeThemeLabel },
                                ) {
                                    Text("◐", fontSize = 20.sp)
                                }
                                AccountMenu(email = email, onOpenCategories = onOpenCategories, onSignOut = onSignOut)
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                titleContentColor = Color.White,
                                actionIconContentColor = Color.White,
                            ),
                        )
                        // Fijos: no se mueven al cambiar de periodo (tanda 6).
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            ModeSelector(
                                selected = state.period.mode,
                                onModeChange = onModeChange,
                                activeTextColor = brand.gradientTop,
                            )
                            PeriodNavigator(label = state.period.label, onShift = onShift)
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            // El botón de verdad es AddMenu, encima de todo (ver abajo). Aquí solo queda un hueco de su
            // alto: así el Scaffold sigue sacando los avisos (Snackbar) por encima del botón.
            floatingActionButton = { Spacer(Modifier.size(width = 1.dp, height = AddButtonSize)) },
        ) { innerPadding ->
            // transitionSpec no es @Composable: los 32 dp se pasan a píxeles aquí, fuera.
            val slidePx = with(LocalDensity.current) { PERIOD_SLIDE.roundToPx() }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                AnimatedContent(
                    targetState = state,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    // Solo un periodo distinto es "otro contenido": si cambian los datos del mismo
                    // periodo (llega la caché, se añade un gasto), no hay transición.
                    contentKey = { it.period },
                    transitionSpec = {
                        val enterSpec = tween<IntOffset>(PERIOD_ENTER_MS)
                        val fade = fadeIn(tween(PERIOD_ENTER_MS))
                        val enter = when (periodTransition(initialState.period, targetState.period)) {
                            PeriodTransition.FORWARD -> slideInHorizontally(enterSpec) { slidePx } + fade
                            PeriodTransition.BACKWARD -> slideInHorizontally(enterSpec) { -slidePx } + fade
                            PeriodTransition.FADE -> fade
                        }
                        // Solo entrada: el periodo viejo desaparece en el acto. Si se desvaneciera,
                        // durante un instante se leería "‹ Enero ›" encima de los datos de diciembre.
                        enter togetherWith ExitTransition.None
                    },
                    label = "period",
                ) { periodState ->
                    // Ojo: periodState, NUNCA state. Cada contenido pinta SU periodo; con state, el
                    // contenido que entra y el que sale pintarían los mismos datos.
                    PeriodContent(
                        state = periodState,
                        onMonthClick = onMonthClick,
                        onToggleYear = onToggleYear,
                        onToggleCategory = onToggleCategory,
                        onClearFilter = onClearFilter,
                        onEdit = onEdit,
                        onBudgetClick = onBudgetClick,
                        onStartSelection = selectionActions.start,
                        onToggleSelected = selectionActions.toggle,
                    )
                }
            }
        }
        // Mientras se seleccionan gastos, el "+" no se ve (no tapa la lista ni la barra).
        if (!state.selecting) {
            AddMenu(
                expanded = addExpanded,
                onExpandedChange = { addExpanded = it },
                onAddGasto = onAdd,
                onAddCategory = onAddCategory,
            )
        }
    }
}

/** Duración de la entrada del contenido de un periodo nuevo. */
private const val PERIOD_ENTER_MS = 250

/** Cuánto se desplaza el contenido al entrar: corto, no la pantalla entera. */
private val PERIOD_SLIDE = 32.dp

/** Botón ⋯ de la barra superior: menú con el correo, "Categorías" y "Cerrar sesión". */
@Composable
private fun AccountMenu(email: String, onOpenCategories: () -> Unit, onSignOut: () -> Unit) {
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
                text = { Text(stringResource(R.string.categories_title)) },
                onClick = {
                    expanded = false
                    onOpenCategories()
                },
            )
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

/**
 * Selector segmentado Mensual / Anual sobre el degradado: fondo blanco translúcido y la opción
 * activa en una píldora blanca con el texto en [activeTextColor] (el verde oscuro del degradado).
 */
@Composable
private fun ModeSelector(
    selected: ViewMode,
    onModeChange: (ViewMode) -> Unit,
    activeTextColor: Color,
) {
    val modes = ViewMode.entries
    val buttonColors = SegmentedButtonDefaults.colors(
        activeContainerColor = Color.White,
        activeContentColor = activeTextColor,
        activeBorderColor = Color.Transparent,
        inactiveContainerColor = Color.Transparent,
        inactiveContentColor = Color.White.copy(alpha = 0.85f),
        inactiveBorderColor = Color.Transparent,
    )
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 8.dp)
            .background(Color.White.copy(alpha = 0.14f), CircleShape),
    ) {
        modes.forEach { mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onModeChange(mode) },
                // Las dos opciones con forma de píldora entera: la activa es una píldora blanca.
                shape = CircleShape,
                colors = buttonColors,
                // Sin la marca ✓: aquí el fondo blanco ya dice cuál está elegida.
                icon = {},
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
