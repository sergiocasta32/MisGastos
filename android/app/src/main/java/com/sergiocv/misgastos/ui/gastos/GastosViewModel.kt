package com.sergiocv.misgastos.ui.gastos

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sergiocv.misgastos.MisGastosApplication
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.data.BudgetRepository
import com.sergiocv.misgastos.data.CategoriesRepository
import com.sergiocv.misgastos.data.GastosRepository
import com.sergiocv.misgastos.data.UserSession
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.Period
import com.sergiocv.misgastos.model.ViewMode
import com.sergiocv.misgastos.model.buildGastoInput
import com.sergiocv.misgastos.model.YearLine
import com.sergiocv.misgastos.model.allCategories
import com.sergiocv.misgastos.model.availableYears
import com.sergiocv.misgastos.model.compareTotals
import com.sergiocv.misgastos.model.defaultComparedYears
import com.sergiocv.misgastos.model.parseEurosToCents
import com.sergiocv.misgastos.model.resolveCategory
import com.sergiocv.misgastos.model.toggleComparedYear
import com.sergiocv.misgastos.model.summarize
import com.sergiocv.misgastos.model.yearSeries
import com.sergiocv.misgastos.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/**
 * Pantalla principal: periodo visible y gastos de ese periodo en tiempo real.
 * Depende de interfaces ([GastosRepository], [UserSession]) y no de Firebase, para poder
 * testearlo en la JVM con dobles falsos. [clock] dice qué día es "hoy" (fijo en los tests).
 */
class GastosViewModel(
    private val gastos: GastosRepository,
    private val budgets: BudgetRepository,
    private val categories: CategoriesRepository,
    private val session: UserSession,
    private val widgets: WidgetUpdater,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    /** Qué día es hoy según [clock] (en los tests, un día fijo). */
    private fun today(): LocalDate = LocalDate.now(clock)

    /**
     * Qué periodo se ve. Se guarda la vista y un mes de referencia (día 1) por separado,
     * como `cur` en la web: así, al pasar de Anual a Mensual se vuelve al mes en el que estabas.
     */
    private data class Selection(val mode: ViewMode, val month: LocalDate) {
        val period: Period get() = Period.of(mode, month)
    }

    private val selection = MutableStateFlow(Selection(ViewMode.MONTH, today().withDayOfMonth(1)))

    /** Hoja de añadir/editar abierta (null = cerrada). */
    private val editor = MutableStateFlow<EditorState?>(null)

    /**
     * Años comparados que ha elegido el usuario con los chips, en orden de encendido.
     * null = "los de por defecto": así, si el gasto más antiguo llega tarde, el valor por defecto
     * se recalcula solo. Vuelve a null cada vez que cambia el periodo (ver uiState).
     */
    private val userCompared = MutableStateFlow<List<Int>?>(null)

    /*
     * Lo que se puede deshacer. Solo hay un Deshacer vivo, el de la última acción: cada acción
     * (borrar uno, mover varios, borrar varios) pone su copia con remember…() y olvida las otras.
     */

    /** Último gasto borrado (null = no hay nada que deshacer). */
    private var lastDeleted: Gasto? = null

    /** Último movimiento: id de cada gasto → la categoría que tenía antes (tal cual estaba guardada). */
    private var lastMoved: Map<String, String>? = null

    /** Últimos gastos borrados a la vez. */
    private var lastDeletedMany: List<Gasto>? = null

    private fun rememberUndo(deleted: Gasto? = null, moved: Map<String, String>? = null, deletedMany: List<Gasto>? = null) {
        lastDeleted = deleted
        lastMoved = moved
        lastDeletedMany = deletedMany
    }

    /**
     * Categoría elegida en "Por categoría" (null = sin filtro). Vive aquí, fuera de la escucha
     * del periodo: así sigue puesta al cambiar de mes o de vista.
     */
    private val categoryFilter = MutableStateFlow<String?>(null)

    /** Hoja del presupuesto abierta (null = cerrada). */
    private val budgetEditor = MutableStateFlow<BudgetEditorState?>(null)

    /**
     * Ids marcados en el modo selección (vacío = fuera del modo). Como el filtro, vive fuera de la
     * escucha del periodo; pero al cambiar de periodo, vista o usuario se vacía (ver uiState).
     */
    private val selectedIds = MutableStateFlow<Set<String>>(emptySet())

    /** Hoja "Mover a…" abierta. */
    private val moveSheet = MutableStateFlow(false)

    /**
     * Presupuesto del usuario en tiempo real. Depende solo del usuario, no del periodo: por eso
     * se combina fuera de la escucha del periodo y no se reabre al cambiar de mes.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val budgetLoad: Flow<BudgetLoad> = session.uid.distinctUntilChanged().flatMapLatest { uid ->
        if (uid == null) return@flatMapLatest flowOf(BudgetLoad.Loading)
        budgets.watch(uid)
            .map<Long?, BudgetLoad> { BudgetLoad.Loaded(it) }
            // Empieza en "cargando" para que combine() no haga esperar al resto de la pantalla.
            .onStart { emit(BudgetLoad.Loading) }
            .catch { error ->
                // Sin aviso: el presupuesto es un extra; si falla, simplemente no se ve.
                Log.w(TAG, "Listening to the budget failed", error)
                emit(BudgetLoad.Failed)
            }
    }

    private val messageChannel = Channel<GastosMessage>(Channel.BUFFERED)

    /**
     * Avisos de una sola vez para el Snackbar (no forman parte del estado).
     * Son ids de strings.xml: el ViewModel no tiene Context para leer textos; la pantalla los resuelve.
     */
    val messages: Flow<GastosMessage> = messageChannel.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<GastosUiState> =
        combine(
            session.uid.distinctUntilChanged(),
            selection.map { it.period }.distinctUntilChanged(),
        ) { uid, period -> uid to period }
            // Cada vez que cambia el usuario o el periodo, cancela la escucha anterior y empieza otra.
            // La selección de años comparados es de ESE año: con otro periodo, vuelve a la de por defecto.
            .flatMapLatest { (uid, period) ->
                userCompared.value = null
                // Otro periodo u otro usuario: nunca quedan marcados gastos que no se están viendo.
                selectedIds.value = emptySet()
                moveSheet.value = false
                watchPeriod(uid, period)
            }
            .combine(editor) { state, editing -> state.copy(editing = editing) }
            // Después de flatMapLatest: un cambio de periodo no reinicia el filtro.
            .combine(categoryFilter) { state, filter -> state.copy(categoryFilter = keepFilter(state, filter)) }
            // Después del filtro: la poda usa la lista ya filtrada (listItems).
            .combine(selectedIds) { state, selected -> state.copy(selection = keepSelection(state, selected)) }
            .combine(moveSheet) { state, open -> state.copy(moveSheetOpen = open && state.selecting) }
            // También después: cambiar de mes no reabre la escucha del presupuesto.
            .combine(budgetLoad) { state, load -> state.copy(budget = budgetUiState(state, load, today())) }
            .combine(budgetEditor) { state, editing -> state.copy(budgetEditor = editing) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyState(selection.value.period, loading = true),
            )

    fun setMode(mode: ViewMode) {
        selection.update { it.copy(mode = mode) }
    }

    /** -1 = periodo anterior (‹), 1 = siguiente (›). */
    fun shiftPeriod(step: Int) {
        selection.update {
            val month = when (it.mode) {
                ViewMode.MONTH -> it.month.plusMonths(step.toLong())
                ViewMode.YEAR -> it.month.plusYears(step.toLong())
            }
            it.copy(month = month)
        }
    }

    /** Desde el gráfico anual: abre la vista Mensual de [monthValue] (1–12) del año visible. */
    fun openMonth(monthValue: Int) {
        // En la vista Anual, it.month está en el año visible: se queda ese año.
        selection.update { Selection(ViewMode.MONTH, LocalDate.of(it.month.year, monthValue, 1)) }
    }

    /** Desde un chip del gráfico anual: enciende o apaga la línea de [year]. */
    fun toggleYear(year: Int) {
        val chart = uiState.value.yearChart ?: return
        if (year !in chart.availableYears) return
        val visibleYear = chart.visible.year
        // Se parte de lo que se ve ahora: lo elegido o, si aún no se ha tocado nada, lo de por defecto.
        val current = userCompared.value ?: defaultComparedYears(visibleYear, chart.availableYears)
        userCompared.value = toggleComparedYear(current, year, visibleYear)
    }

    fun openNew() {
        editor.value = EditorState(gasto = null)
    }

    /**
     * "Nuevo gasto" pedido desde fuera (atajo del icono o "+" del widget). Si ya hay una hoja de
     * gasto abierta no hace nada: nunca se pierde lo que se está escribiendo. La del presupuesto
     * sí se cambia por la de gasto. El periodo visible no cambia.
     */
    fun openNewFromShortcut() {
        if (editor.value != null) return
        budgetEditor.value = null
        clearSelection() // se apunta un gasto: el modo selección se abandona
        editor.value = EditorState(gasto = null)
    }

    fun openEdit(gasto: Gasto) {
        editor.value = EditorState(gasto)
    }

    fun closeEditor() {
        editor.value = null
    }

    /**
     * Guarda el gasto de la hoja. Devuelve false (y no cierra la hoja) si el importe no es válido.
     * No espera al servidor: cierra la hoja al momento y, si luego el servidor lo rechaza,
     * avisa con un Snackbar. Salta al periodo de la fecha del gasto, como la web.
     */
    fun save(conceptText: String, amountText: String, categoryId: String, date: LocalDate): Boolean {
        val input = buildGastoInput(conceptText, amountText, categoryId, date) ?: return false
        val uid = session.currentUid ?: return false
        val editing = editor.value?.gasto

        // Primero se cierra la hoja; la escritura sigue por su cuenta (sin conexión puede tardar).
        editor.value = null
        selection.update { it.copy(month = input.date.withDayOfMonth(1)) }

        viewModelScope.launch {
            try {
                if (editing == null) {
                    gastos.create(uid, input)
                } else {
                    gastos.update(uid, editing.id, input)
                }
            } catch (e: CancellationException) {
                throw e // La corrutina se canceló (se cerró la pantalla): no es un rechazo.
            } catch (e: Exception) {
                Log.w(TAG, "Saving expense failed", e)
                messageChannel.trySend(GastosMessage.Error(R.string.error_save_rejected))
            }
        }
        // Sin esperar al servidor: Firestore ya tiene el cambio en la caché del móvil, y la lectura
        // del widget va después en su cola, así que lo incluye (también sin conexión).
        widgets.requestUpdate()
        return true
    }

    /**
     * Borra el gasto sin esperar al servidor, cierra la hoja y avisa con "Gasto borrado · Deshacer".
     * Se guarda una copia para poder deshacerlo; un borrado nuevo sustituye a la anterior.
     */
    fun delete(gasto: Gasto) {
        val uid = session.currentUid ?: return
        editor.value = null
        rememberUndo(deleted = gasto)
        messageChannel.trySend(GastosMessage.Deleted(gasto))

        viewModelScope.launch {
            try {
                gastos.delete(uid, gasto.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Deleting expense failed", e)
                messageChannel.trySend(GastosMessage.Error(R.string.error_delete))
            }
        }
        widgets.requestUpdate()
    }

    /**
     * Deshacer: vuelve a crear el último gasto borrado (mismo id y fecha de creación) y lo olvida,
     * así que pulsar dos veces no lo restaura dos veces. Sin borrado pendiente, no hace nada.
     * Como el resto de escrituras, no espera al servidor; si lo rechaza, avisa.
     */
    fun undoDelete() {
        val uid = session.currentUid ?: return
        val gasto = lastDeleted ?: return
        lastDeleted = null

        viewModelScope.launch {
            try {
                gastos.restore(uid, gasto)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Restoring expense failed", e)
                messageChannel.trySend(GastosMessage.Error(R.string.error_restore))
            }
        }
        widgets.requestUpdate()
    }

    /** Desde un chip de "Por categoría": la misma categoría quita el filtro; otra lo cambia. */
    fun toggleCategory(categoryId: String) {
        categoryFilter.update { if (it == categoryId) null else categoryId }
    }

    fun clearCategoryFilter() {
        categoryFilter.value = null
    }

    /**
     * El filtro que se ve: [filter], salvo que su categoría ya no exista (se borró). Entonces se
     * quita también de [categoryFilter], para que deshacer el borrado no lo vuelva a poner.
     * Solo con el periodo ya cargado: mientras carga, la lista aún no es la buena.
     */
    private fun keepFilter(state: GastosUiState, filter: String?): String? {
        if (filter == null || state.loading || state.loadFailed) return filter
        if (state.categories.any { it.id == filter }) return filter
        categoryFilter.compareAndSet(filter, null)
        return null
    }

    /** Pulsación larga en un gasto: entra en el modo selección con él marcado (no mientras carga). */
    fun startSelection(gasto: Gasto) {
        if (uiState.value.loading) return
        selectedIds.value = setOf(gasto.id)
    }

    /** En el modo selección, tocar un gasto lo marca o desmarca. */
    fun toggleSelected(gasto: Gasto) {
        selectedIds.update { toggleSelection(it, gasto.id) }
    }

    /** "Todo": marca todos los gastos visibles (con el filtro aplicado) o, si ya lo están, ninguno. */
    fun selectAll() {
        val visible = uiState.value.listItems.map { it.id }
        selectedIds.update { selectAllOrNone(it, visible) }
    }

    /** Sale del modo selección (✕ o Atrás). */
    fun clearSelection() {
        selectedIds.value = emptySet()
        moveSheet.value = false
    }

    /** Abre la hoja "Mover a…" (solo con gastos marcados). */
    fun openMove() {
        if (selectedIds.value.isNotEmpty()) moveSheet.value = true
    }

    fun closeMove() {
        moveSheet.value = false
    }

    /** Los gastos marcados (de la lista del periodo, en su orden). */
    private fun selectedGastos(): List<Gasto> {
        val state = uiState.value
        return state.summary.items.filter { it.id in state.selection }
    }

    /**
     * Mueve todos los marcados a [categoryId] en un bloque, sale del modo y avisa con Deshacer.
     * No espera al servidor (como el resto de escrituras); si lo rechaza, avisa.
     */
    fun moveSelected(categoryId: String) {
        val uid = session.currentUid ?: return
        val chosen = selectedGastos()
        if (chosen.isEmpty()) return
        val label = resolveCategory(categoryId, uiState.value.categories).label

        clearSelection()
        // Para deshacer: la categoría que tenía CADA uno (pueden venir de varias).
        rememberUndo(moved = chosen.associate { it.id to it.categoryId })
        messageChannel.trySend(GastosMessage.Moved(chosen.size, label))
        launchWrite(R.string.error_move_many, "Moving expenses failed") {
            gastos.setCategories(uid, chosen.associate { it.id to categoryId })
        }
    }

    /** Borra todos los marcados en un bloque, sin preguntar; sale del modo y avisa con Deshacer. */
    fun deleteSelected() {
        val uid = session.currentUid ?: return
        val chosen = selectedGastos()
        if (chosen.isEmpty()) return

        clearSelection()
        rememberUndo(deletedMany = chosen)
        messageChannel.trySend(GastosMessage.DeletedMany(chosen.size))
        launchWrite(R.string.error_delete_many, "Deleting expenses failed") {
            gastos.deleteAll(uid, chosen.map { it.id })
        }
        widgets.requestUpdate() // cambia el total del mes
    }

    /** Deshacer mover: cada gasto vuelve a SU categoría anterior. Una sola vez. */
    fun undoMove() {
        val uid = session.currentUid ?: return
        val previous = lastMoved ?: return
        lastMoved = null
        launchWrite(R.string.error_move_many, "Undoing move failed") { gastos.setCategories(uid, previous) }
    }

    /** Deshacer borrar varios: los vuelve a crear con su id y su fecha. Una sola vez. */
    fun undoDeleteMany() {
        val uid = session.currentUid ?: return
        val deleted = lastDeletedMany ?: return
        lastDeletedMany = null
        launchWrite(R.string.error_restore_many, "Restoring expenses failed") { gastos.restoreAll(uid, deleted) }
        widgets.requestUpdate()
    }

    /**
     * La selección que se ve: [selected] sin los gastos que ya no están en la lista (filtro nuevo,
     * o borrados desde otro dispositivo). Se corrige también [selection], para que quitar luego el
     * filtro no los vuelva a marcar. Solo con el periodo ya cargado: mientras carga, la lista aún
     * no es la buena (y al cambiar de periodo la selección ya se vació).
     */
    private fun keepSelection(state: GastosUiState, selected: Set<String>): Set<String> {
        if (selected.isEmpty() || state.loading || state.loadFailed) return selected
        val pruned = pruneSelection(selected, state.listItems.map { it.id })
        if (pruned != selected) selectedIds.compareAndSet(selected, pruned)
        // Se ha salido del modo: la hoja "Mover a…" se cierra de verdad (no solo deja de verse),
        // o volvería a aparecer sola con la próxima pulsación larga.
        if (pruned.isEmpty()) moveSheet.value = false
        return pruned
    }

    /** Abre la hoja del presupuesto con el importe actual (si lo hay) para precargar el campo. */
    fun openBudget() {
        val current = (uiState.value.budget as? BudgetUiState.Set)?.status?.budgetCents
        budgetEditor.value = BudgetEditorState(currentCents = current)
    }

    fun closeBudget() {
        budgetEditor.value = null
    }

    /**
     * Guarda el presupuesto de la hoja. Devuelve false (y no cierra la hoja) si el importe no es
     * válido. Como save(), no espera al servidor: cierra al momento y avisa si luego lo rechaza.
     */
    fun saveBudget(amountText: String): Boolean {
        val cents = parseEurosToCents(amountText) ?: return false
        val uid = session.currentUid ?: return false
        budgetEditor.value = null
        launchWrite(R.string.error_budget_save, "Saving budget failed") { budgets.save(uid, cents) }
        return true
    }

    /** Quita el presupuesto (borra el documento) y cierra la hoja sin esperar al servidor. */
    fun clearBudget() {
        val uid = session.currentUid ?: return
        budgetEditor.value = null
        launchWrite(R.string.error_budget_clear, "Clearing budget failed") { budgets.clear(uid) }
    }

    /** Lanza una escritura sin esperarla; si el servidor la rechaza, avisa con [errorRes]. */
    private fun launchWrite(@StringRes errorRes: Int, logText: String, write: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                write()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, logText, e)
                messageChannel.trySend(GastosMessage.Error(errorRes))
            }
        }
    }

    /**
     * Estado de [period]: sus gastos más la comparación con el periodo anterior.
     * Son dos escuchas independientes; la comparación solo aparece cuando las dos han
     * llegado bien, y el total y la lista no esperan nunca a la del periodo anterior.
     */
    private fun watchPeriod(uid: String?, period: Period): Flow<GastosUiState> {
        if (uid == null) return flowOf(emptyState(period, loading = false))
        val base = combine(
            watchCurrent(uid, period),
            watchPreviousTotal(uid, period.shift(-1)),
        ) { state, previousTotal ->
            // Visible cargando o fallido → su total de 0 no es real: no se compara.
            val comparison = if (!state.loading && !state.loadFailed && previousTotal != null) {
                compareTotals(state.summary.totalCents, previousTotal, period.shift(-1))
            } else {
                null
            }
            state.copy(comparison = comparison)
        }
        if (period.mode != ViewMode.YEAR) return base
        // Vista Anual: se le añaden los chips y las líneas comparadas, que llegan por su cuenta.
        return combine(base, watchYearExtras(uid, period.start.year)) { state, extras ->
            state.copy(
                yearChart = state.yearChart?.copy(
                    compared = extras.compared,
                    availableYears = extras.availableYears,
                    comparedYears = extras.comparedYears,
                ),
            )
        }
    }

    /** Chips y líneas comparadas del gráfico anual (lo que se añade a la línea del año visible). */
    private data class YearExtras(
        val availableYears: List<Int>,
        val comparedYears: List<Int>,
        val compared: List<YearLine>,
    )

    /** Estado de la escucha de un año comparado. */
    private sealed interface ComparedLoad {
        data object Loading : ComparedLoad
        data class Loaded(val line: YearLine) : ComparedLoad
        data object Failed : ComparedLoad
    }

    /**
     * 1. Del gasto más antiguo y de lo elegido salen los años disponibles y los encendidos.
     * 2. Por cada año encendido, una escucha de ese año (flatMapLatest: si cambia la selección,
     *    se cancelan las de antes y se abren las nuevas).
     * Empieza con "solo el visible" para que combine() no haga esperar al estado principal.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun watchYearExtras(uid: String, visibleYear: Int): Flow<YearExtras> {
        val oldestYear: Flow<Int?> = gastos.watchOldestDate(uid)
            .map<LocalDate?, Int?> { it?.year }
            .onStart { emit(null) }
            .catch { error ->
                Log.w(TAG, "Listening to the oldest expense failed", error)
                emit(null)
            }
        return combine(oldestYear, userCompared) { oldest, chosen ->
            val available = availableYears(oldest, today().year, visibleYear)
            val selected = (chosen ?: defaultComparedYears(visibleYear, available)).filter { it in available }
            available to selected
        }
            .distinctUntilChanged()
            .flatMapLatest { (available, selected) ->
                if (selected.isEmpty()) {
                    flowOf(YearExtras(available, emptyList(), emptyList()))
                } else {
                    combine(selected.map { watchComparedYear(uid, it) }) { loads ->
                        YearExtras(
                            availableYears = available,
                            // Los que fallaron salen apagados; los que cargan, encendidos.
                            comparedYears = selected.filterIndexed { i, _ -> loads[i] != ComparedLoad.Failed },
                            compared = loads.mapNotNull { (it as? ComparedLoad.Loaded)?.line },
                        )
                    }
                }
            }
            .onStart { emit(YearExtras(listOf(visibleYear), emptyList(), emptyList())) }
    }

    /** Un año comparado: carga, línea o fallo. Si falla, solo log: sin aviso al usuario. */
    private fun watchComparedYear(uid: String, year: Int): Flow<ComparedLoad> =
        gastos.watch(uid, Period(ViewMode.YEAR, LocalDate.of(year, 1, 1)))
            .map<List<Gasto>, ComparedLoad> { list ->
                ComparedLoad.Loaded(YearLine(year, yearSeries(list, year, today())))
            }
            .onStart { emit(ComparedLoad.Loading) }
            .catch { error ->
                Log.w(TAG, "Listening to compared year $year failed", error)
                emit(ComparedLoad.Failed)
            }

    /**
     * Gastos de [period] junto con la lista de categorías: combine() no emite hasta tener las
     * dos, así que mientras tanto sigue a la vista el "cargando" de onStart y un gasto de una
     * categoría propia nunca se ve un instante como "Otros".
     */
    private fun watchCurrent(uid: String, period: Period): Flow<GastosUiState> =
        combine(gastos.watch(uid, period), watchCategories(uid)) { list, categories ->
            GastosUiState(
                period = period,
                summary = summarize(list, categories),
                loading = false,
                yearChart = visibleYearChart(period, list),
                categories = categories,
            )
        }
            // Al empezar, lista vacía y "Cargando…": nunca se queda a la vista el periodo anterior.
            .onStart { emit(emptyState(period, loading = true)) }
            .catch { error ->
                Log.w(TAG, "Listening to expenses failed", error)
                messageChannel.trySend(GastosMessage.Error(R.string.error_load))
                emit(emptyState(period, loading = false, loadFailed = true))
            }

    /**
     * Lista completa de categorías (fijas + propias) en tiempo real. Si la escucha falla, solo
     * log y se sigue con las fijas (los gastos de las propias se verán como "Otros"), sin aviso.
     */
    private fun watchCategories(uid: String): Flow<List<Category>> =
        categories.watch(uid)
            .map { allCategories(it) }
            .catch { error ->
                Log.w(TAG, "Listening to categories failed", error)
                emit(allCategories(emptyList()))
            }

    /**
     * Total del periodo anterior, o null mientras carga o si falla.
     * Empieza en null para que combine() no espere a esta escucha: combine solo emite
     * cuando TODOS sus flujos han emitido al menos una vez.
     * Si falla no se avisa: la escucha principal ya avisa de los problemas reales.
     */
    private fun watchPreviousTotal(uid: String, previous: Period): Flow<Long?> =
        gastos.watch(uid, previous)
            .map<List<Gasto>, Long?> { list -> list.sumOf { it.amountCents } }
            .onStart { emit(null) }
            .catch { error ->
                Log.w(TAG, "Listening to previous period failed", error)
                emit(null)
            }

    private fun emptyState(period: Period, loading: Boolean, loadFailed: Boolean = false) =
        GastosUiState(
            period = period,
            summary = summarize(emptyList(), allCategories(emptyList())),
            loading = loading,
            loadFailed = loadFailed,
            // En la vista Anual, mientras carga, la línea va plana en la base.
            yearChart = visibleYearChart(period, emptyList()),
        )

    /**
     * Gráfico anual con solo la línea del año visible (null en Mensual). Los chips y las líneas
     * comparadas se añaden aparte, sin que el estado principal tenga que esperarlas.
     */
    private fun visibleYearChart(period: Period, list: List<Gasto>): YearChartState? {
        if (period.mode != ViewMode.YEAR) return null
        val year = period.start.year
        return YearChartState(
            visible = YearLine(year, yearSeries(list, year, today())),
            compared = emptyList(),
            availableYears = listOf(year),
            comparedYears = emptyList(),
        )
    }

    companion object {
        private const val TAG = "GastosViewModel"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MisGastosApplication).container
                GastosViewModel(
                    gastos = container.gastosRepository,
                    budgets = container.budgetRepository,
                    categories = container.categoriesRepository,
                    session = container.authRepository,
                    widgets = container.widgetUpdater,
                )
            }
        }
    }
}
