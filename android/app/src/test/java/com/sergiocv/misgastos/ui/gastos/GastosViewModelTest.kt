package com.sergiocv.misgastos.ui.gastos

import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.Comparison
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.GastoInput
import com.sergiocv.misgastos.model.Period
import com.sergiocv.misgastos.model.Trend
import com.sergiocv.misgastos.model.ViewMode
import com.sergiocv.misgastos.model.allCategories
import com.sergiocv.misgastos.testutil.MainDispatcherRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Espacio de no separación de los textos de la comparación (antes de "%" y de "€"). */
private const val N = " "

@OptIn(ExperimentalCoroutinesApi::class)
class GastosViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /**
     * "Hoy" es el 15 de marzo de 2025: el mes inicial es marzo. Fecha lejana a propósito: si
     * el ViewModel ignorase el reloj y usara la fecha real, los tests de periodo fallarían.
     */
    private val clock = Clock.fixed(Instant.parse("2025-03-15T10:00:00Z"), ZoneOffset.UTC)

    private val repository = FakeGastosRepository()

    private val budgets = FakeBudgetRepository()

    /** Sin categorías propias, ya cargadas (como en la mayoría de los tests). */
    private val categories = FakeCategoriesRepository()

    private val widgets = FakeWidgetUpdater()

    private val pan = Gasto(
        id = "g1",
        concept = "Pan",
        amountCents = 250,
        categoryId = Category.COMIDA.id,
        date = LocalDate.of(2026, 12, 10),
        createdMs = 0,
        pending = false,
    )

    private fun month(year: Int, month: Int) = Period(ViewMode.MONTH, LocalDate.of(year, month, 1))

    private fun year(year: Int) = Period(ViewMode.YEAR, LocalDate.of(year, 1, 1))

    /**
     * Crea el ViewModel y se suscribe a uiState: con WhileSubscribed, sin nadie mirando
     * no se escucha el repositorio. backgroundScope se cancela solo al acabar el test.
     */
    private fun TestScope.viewModel(
        session: FakeUserSession = FakeUserSession(),
        categoryRepository: FakeCategoriesRepository = categories,
    ): GastosViewModel {
        val viewModel = GastosViewModel(repository, budgets, categoryRepository, session, widgets, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        return viewModel
    }

    /** Lista que va recogiendo los avisos del Snackbar. */
    private fun TestScope.messagesOf(viewModel: GastosViewModel): List<GastosMessage> {
        val messages = mutableListOf<GastosMessage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.messages.toList(messages) }
        return messages
    }

    @Test
    fun noSession_emptyAndNotLoading() = runTest {
        val viewModel = viewModel(FakeUserSession(initialUid = null))

        val state = viewModel.uiState.value
        assertFalse(state.loading)
        assertTrue(state.summary.items.isEmpty())
        assertTrue(repository.watchedPeriods.isEmpty())
    }

    @Test
    fun loading_untilFirstResult() = runTest {
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.loading)

        repository.resultsFor(month(2025, 3)).emit(listOf(pan, pan.copy(id = "g2", amountCents = 1000)))

        val state = viewModel.uiState.value
        assertFalse(state.loading)
        assertEquals(1250L, state.summary.totalCents)
    }

    @Test
    fun initialPeriod_isMonthOfClock() = runTest {
        val viewModel = viewModel()

        assertEquals(month(2025, 3), viewModel.uiState.value.period)
        // El visible y, para la comparación, el anterior.
        assertEquals(listOf(month(2025, 3), month(2025, 2)), repository.watchedPeriods.takeLast(2))
    }

    @Test
    fun shiftPeriod_month_watchesPreviousMonth() = runTest {
        val viewModel = viewModel()

        viewModel.shiftPeriod(-1)

        assertEquals(month(2025, 2), viewModel.uiState.value.period)
        assertEquals(listOf(month(2025, 2), month(2025, 1)), repository.watchedPeriods.takeLast(2))
    }

    @Test
    fun yearThenMonth_returnsToSameMonth() = runTest {
        val viewModel = viewModel()

        viewModel.shiftPeriod(-1)
        viewModel.setMode(ViewMode.YEAR)
        assertEquals(Period(ViewMode.YEAR, LocalDate.of(2025, 1, 1)), viewModel.uiState.value.period)
        viewModel.setMode(ViewMode.MONTH)

        assertEquals(month(2025, 2), viewModel.uiState.value.period)
    }

    @Test
    fun save_invalidAmount_returnsFalseAndWritesNothing() = runTest {
        val viewModel = viewModel()
        viewModel.openNew()

        val saved = viewModel.save("Pan", "abc", Category.COMIDA.id, LocalDate.of(2026, 12, 10))

        assertFalse(saved)
        assertNotNull(viewModel.uiState.value.editing)
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun save_new_createsClosesAndJumpsToItsMonth() = runTest {
        val viewModel = viewModel()
        viewModel.openNew()

        val saved = viewModel.save("Pan", "2,50", Category.COMIDA.id, LocalDate.of(2026, 10, 3))

        assertTrue(saved)
        val expected = GastoInput("Pan", 250, Category.COMIDA.id, LocalDate.of(2026, 10, 3))
        assertEquals(listOf(expected), repository.created)
        assertNull(viewModel.uiState.value.editing)
        assertEquals(month(2026, 10), viewModel.uiState.value.period)
    }

    @Test
    fun save_accepted_emitsNoMessage() = runTest {
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)
        viewModel.openNew()

        viewModel.save("Pan", "2,50", Category.COMIDA.id, LocalDate.of(2026, 12, 10))

        assertTrue(messages.isEmpty())
    }

    @Test
    fun save_withoutSession_returnsFalseAndKeepsSheetOpen() = runTest {
        val viewModel = viewModel(FakeUserSession(initialUid = null))
        viewModel.openNew()

        val saved = viewModel.save("Pan", "2,50", Category.COMIDA.id, LocalDate.of(2026, 12, 10))

        assertFalse(saved)
        assertTrue(repository.created.isEmpty())
        assertNotNull(viewModel.uiState.value.editing)
    }

    @Test
    fun save_cancelled_isNotReportedAsRejected() = runTest {
        // Una cancelación (p. ej. se cerró la pantalla) no es un rechazo del servidor: sin aviso.
        repository.writeError = CancellationException("pantalla cerrada")
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)
        viewModel.openNew()

        viewModel.save("Pan", "2,50", Category.COMIDA.id, LocalDate.of(2026, 12, 10))

        assertTrue(messages.isEmpty())
    }

    @Test
    fun save_edit_updatesById() = runTest {
        val viewModel = viewModel()
        viewModel.openEdit(pan)

        viewModel.save("Pan integral", "3", Category.COMIDA.id, LocalDate.of(2026, 12, 10))

        assertEquals("g1", repository.updated.single().first)
        assertEquals("Pan integral", repository.updated.single().second.concept)
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun save_closesSheetBeforeServerAnswers() = runTest {
        repository.hangWrites = true
        val viewModel = viewModel()
        viewModel.openNew()

        viewModel.save("Pan", "2,50", Category.COMIDA.id, LocalDate.of(2026, 12, 10))

        assertNull(viewModel.uiState.value.editing)
    }

    @Test
    fun save_rejected_emitsErrorSaveRejected() = runTest {
        repository.writeError = Exception("permission-denied")
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)
        viewModel.openNew()

        viewModel.save("Pan", "2,50", Category.COMIDA.id, LocalDate.of(2026, 12, 10))

        assertEquals(listOf(GastosMessage.Error(R.string.error_save_rejected)), messages)
    }

    @Test
    fun delete_fails_emitsErrorDelete() = runTest {
        repository.writeError = Exception("permission-denied")
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)
        viewModel.openEdit(pan)

        viewModel.delete(pan)

        assertEquals(listOf("g1"), repository.deleted)
        assertNull(viewModel.uiState.value.editing)
        // Primero el aviso de "borrado" (se borra al momento); luego el rechazo del servidor.
        // Primero el aviso de "borrado" (se borra al momento); luego, el rechazo del servidor.
        assertEquals(listOf(GastosMessage.Deleted(pan), GastosMessage.Error(R.string.error_delete)), messages)
    }

    @Test
    fun watchFails_emitsErrorLoad_andStopsLoading() = runTest {
        repository.watchError = Exception("unavailable")
        val viewModel = viewModel()
        // El canal guarda el aviso hasta que alguien lo recoge: no se pierde aunque llegue antes.
        val messages = messagesOf(viewModel)

        assertFalse(viewModel.uiState.value.loading)
        assertEquals(listOf(GastosMessage.Error(R.string.error_load)), messages)
    }

    // ---------- Comparación con el periodo anterior ----------

    @Test
    fun yearView_watchesPreviousYear() = runTest {
        val viewModel = viewModel()

        viewModel.setMode(ViewMode.YEAR)

        assertEquals(listOf(year(2025), year(2024)), repository.watchedPeriods.takeLast(2))
    }

    @Test
    fun previousNotLoaded_noComparison_totalVisible() = runTest {
        val viewModel = viewModel()

        repository.resultsFor(month(2025, 3)).emit(listOf(pan.copy(amountCents = 11200)))

        // El total no espera al periodo anterior.
        val state = viewModel.uiState.value
        assertFalse(state.loading)
        assertEquals(11200L, state.summary.totalCents)
        assertNull(state.comparison)
    }

    @Test
    fun bothLoaded_comparisonWithPreviousMonth() = runTest {
        val viewModel = viewModel()

        repository.resultsFor(month(2025, 2)).emit(listOf(pan.copy(amountCents = 10000)))
        repository.resultsFor(month(2025, 3)).emit(listOf(pan.copy(amountCents = 11200)))

        assertEquals(
            Comparison("▲ 12$N% · febrero: 100,00$N€", Trend.UP),
            viewModel.uiState.value.comparison,
        )
    }

    @Test
    fun previousFails_noComparison_noMessage_totalVisible() = runTest {
        repository.watchErrorFor[month(2025, 2)] = Exception("unavailable")
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)

        repository.resultsFor(month(2025, 3)).emit(listOf(pan.copy(amountCents = 11200)))

        assertEquals(11200L, viewModel.uiState.value.summary.totalCents)
        assertNull(viewModel.uiState.value.comparison)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun currentLoading_previousLoaded_noComparison() = runTest {
        val viewModel = viewModel()

        repository.resultsFor(month(2025, 2)).emit(listOf(pan.copy(amountCents = 10000)))

        assertTrue(viewModel.uiState.value.loading)
        assertNull(viewModel.uiState.value.comparison)
    }

    @Test
    fun currentFails_previousLoaded_noComparison() = runTest {
        // Si no, saldría "▼ 100 %" junto a un total de 0 que no es real.
        repository.watchErrorFor[month(2025, 3)] = Exception("unavailable")
        val viewModel = viewModel()

        repository.resultsFor(month(2025, 2)).emit(listOf(pan.copy(amountCents = 10000)))

        val state = viewModel.uiState.value
        assertTrue(state.loadFailed)
        assertFalse(state.loading)
        assertNull(state.comparison)
    }

    @Test
    fun shiftPeriod_dropsComparisonUntilNewPreviousArrives() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 2)).emit(listOf(pan.copy(amountCents = 10000)))
        repository.resultsFor(month(2025, 3)).emit(listOf(pan.copy(amountCents = 11200)))
        assertNotNull(viewModel.uiState.value.comparison)

        // Febrero ya está "en caché" (replay); enero aún no ha llegado.
        viewModel.shiftPeriod(-1)

        val state = viewModel.uiState.value
        assertEquals(month(2025, 2), state.period)
        assertEquals(10000L, state.summary.totalCents)
        assertNull(state.comparison)
    }

    // ---------- Gráfico anual ----------

    @Test
    fun yearView_visibleLine_monthViewNull() = runTest {
        val viewModel = viewModel()
        assertNull(viewModel.uiState.value.yearChart)

        viewModel.setMode(ViewMode.YEAR)
        // Cargando: línea plana en la base hasta marzo (hoy es 15 de marzo de 2025); después, sin dato.
        val loading = listOf<Long?>(0L, 0L, 0L) + List<Long?>(9) { null }
        assertEquals(loading, viewModel.uiState.value.yearChart!!.visible.totals)

        repository.resultsFor(year(2025)).emit(
            listOf(
                pan.copy(amountCents = 300, date = LocalDate.of(2025, 1, 10)),
                pan.copy(id = "g2", amountCents = 500, date = LocalDate.of(2025, 3, 2)),
            ),
        )

        val totals = viewModel.uiState.value.yearChart!!.visible.totals
        assertEquals(300L, totals[0])
        assertEquals(500L, totals[2])
        assertEquals(800L, totals.filterNotNull().sum())
    }

    @Test
    fun openMonth_fromYear_showsThatMonthOfThatYear() = runTest {
        val viewModel = viewModel()
        viewModel.setMode(ViewMode.YEAR)
        viewModel.shiftPeriod(-1) // vista Anual de 2024

        viewModel.openMonth(7)

        assertEquals(month(2024, 7), viewModel.uiState.value.period)
        assertNull(viewModel.uiState.value.yearChart)
    }

    // ---------- Comparación de años (chips) ----------

    @Test
    fun yearView_defaultComparesPreviousYear() = runTest {
        val viewModel = viewModel()
        repository.oldest.emit(LocalDate.of(2023, 5, 1))

        viewModel.setMode(ViewMode.YEAR)

        val chart = viewModel.uiState.value.yearChart!!
        assertEquals(listOf(2025, 2024, 2023), chart.availableYears)
        assertEquals(listOf(2024), chart.comparedYears)
        assertTrue(year(2024) in repository.watchedPeriods)
    }

    @Test
    fun yearView_noOldest_onlyVisibleYear() = runTest {
        val viewModel = viewModel()
        repository.oldest.emit(null)

        viewModel.setMode(ViewMode.YEAR)

        val chart = viewModel.uiState.value.yearChart!!
        assertEquals(listOf(2025), chart.availableYears)
        assertEquals(emptyList<Int>(), chart.comparedYears)
    }

    @Test
    fun oldestArrivesLate_appliesDefault() = runTest {
        val viewModel = viewModel()
        viewModel.setMode(ViewMode.YEAR)
        assertEquals(emptyList<Int>(), viewModel.uiState.value.yearChart!!.comparedYears)

        repository.oldest.emit(LocalDate.of(2023, 5, 1))

        assertEquals(listOf(2024), viewModel.uiState.value.yearChart!!.comparedYears)
    }

    @Test
    fun toggleYear_addsRemovesAndLimits() = runTest {
        repository.oldest.emit(LocalDate.of(2020, 1, 1))
        val viewModel = viewModel()
        viewModel.setMode(ViewMode.YEAR) // por defecto [2024]

        viewModel.toggleYear(2023)
        assertEquals(listOf(2024, 2023), viewModel.uiState.value.yearChart!!.comparedYears)
        viewModel.toggleYear(2022) // límite: se apaga 2024, el que lleva más tiempo
        assertEquals(listOf(2023, 2022), viewModel.uiState.value.yearChart!!.comparedYears)
        viewModel.toggleYear(2023)
        assertEquals(listOf(2022), viewModel.uiState.value.yearChart!!.comparedYears)
        viewModel.toggleYear(2025) // el visible: sin efecto
        assertEquals(listOf(2022), viewModel.uiState.value.yearChart!!.comparedYears)
    }

    @Test
    fun shiftYear_resetsComparedToDefault() = runTest {
        repository.oldest.emit(LocalDate.of(2020, 1, 1))
        val viewModel = viewModel()
        viewModel.setMode(ViewMode.YEAR)
        viewModel.toggleYear(2021) // [2024, 2021]

        viewModel.shiftPeriod(-1) // visible 2024 → por defecto [2023]

        val chart = viewModel.uiState.value.yearChart!!
        assertEquals(listOf(2023), chart.comparedYears)
        assertTrue(chart.compared.none { it.year == 2021 })
    }

    @Test
    fun comparedLine_appearsWhenLoaded() = runTest {
        repository.oldest.emit(LocalDate.of(2023, 5, 1))
        val viewModel = viewModel()
        viewModel.setMode(ViewMode.YEAR)
        assertTrue(viewModel.uiState.value.yearChart!!.compared.isEmpty())

        repository.resultsFor(year(2024)).emit(
            listOf(pan.copy(amountCents = 900, date = LocalDate.of(2024, 3, 1))),
        )

        val line = viewModel.uiState.value.yearChart!!.compared.single { it.year == 2024 }
        assertEquals(900L, line.totals[2])
        assertEquals(0L, line.totals[11]) // un año pasado tiene dato en todos los meses
    }

    @Test
    fun comparedYearFails_noLineNoMessage() = runTest {
        repository.watchErrorFor[year(2024)] = Exception("unavailable")
        repository.oldest.emit(LocalDate.of(2023, 5, 1))
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)

        viewModel.setMode(ViewMode.YEAR)

        val chart = viewModel.uiState.value.yearChart!!
        assertTrue(chart.compared.isEmpty())
        assertEquals(emptyList<Int>(), chart.comparedYears)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun oldestFails_onlyVisibleYear_noMessage() = runTest {
        repository.oldestError = Exception("unavailable")
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)

        viewModel.setMode(ViewMode.YEAR)

        assertEquals(listOf(2025), viewModel.uiState.value.yearChart!!.availableYears)
        assertTrue(messages.isEmpty())
    }

    // ---------- Deshacer al borrar ----------

    private val luz = pan.copy(id = "g2", concept = "Luz", amountCents = 6000, categoryId = Category.CASA.id)

    /** Posterior a pan: en la lista (más reciente primero) va delante. */
    private val leche = pan.copy(id = "g3", concept = "Leche", amountCents = 120, date = pan.date.plusDays(1))

    @Test
    fun delete_announcesDeleted() = runTest {
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)

        viewModel.delete(pan)

        assertEquals(listOf("g1"), repository.deleted)
        assertEquals(listOf(GastosMessage.Deleted(pan)), messages)
    }

    @Test
    fun undoDelete_restoresSameGasto() = runTest {
        val viewModel = viewModel()

        viewModel.delete(pan)
        viewModel.undoDelete()

        assertEquals(listOf(pan), repository.restored)
    }

    @Test
    fun undoDelete_onlyLastDeleted() = runTest {
        val viewModel = viewModel()

        viewModel.delete(pan)
        viewModel.delete(luz)
        viewModel.undoDelete()

        assertEquals(listOf(luz), repository.restored)
    }

    @Test
    fun undoDelete_twice_restoresOnce() = runTest {
        val viewModel = viewModel()

        viewModel.delete(pan)
        viewModel.undoDelete()
        viewModel.undoDelete()

        assertEquals(listOf(pan), repository.restored)
    }

    @Test
    fun undoDelete_withoutDelete_doesNothing() = runTest {
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)

        viewModel.undoDelete()

        assertTrue(repository.restored.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun undoDelete_afterChangingPeriod_restores() = runTest {
        val viewModel = viewModel()

        viewModel.delete(pan)
        viewModel.shiftPeriod(1)
        viewModel.undoDelete()

        assertEquals(listOf(pan), repository.restored)
    }

    @Test
    fun undoDelete_rejected_showsError() = runTest {
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)

        viewModel.delete(pan)
        repository.writeError = Exception("permission-denied")
        viewModel.undoDelete()

        assertEquals(
            listOf(GastosMessage.Deleted(pan), GastosMessage.Error(R.string.error_restore)),
            messages,
        )
    }

    @Test
    fun undoDelete_offline_doesNotWait() = runTest {
        repository.hangWrites = true
        val viewModel = viewModel()

        viewModel.delete(pan)
        viewModel.undoDelete()

        assertEquals(listOf(pan), repository.restored)
    }

    // ---------- Filtro por categoría ----------

    @Test
    fun toggleCategory_filtersOnlyList() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz, leche))

        viewModel.toggleCategory(Category.COMIDA.id)

        val state = viewModel.uiState.value
        assertEquals(Category.COMIDA.id, state.categoryFilter)
        assertEquals(listOf(leche, pan), state.listItems)
        assertEquals(250L + 6000L + 120L, state.summary.totalCents)
        assertEquals(2, state.summary.byCategory.size)
    }

    @Test
    fun toggleSameCategory_clearsFilter() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz, leche))

        viewModel.toggleCategory(Category.COMIDA.id)
        viewModel.toggleCategory(Category.COMIDA.id)

        val state = viewModel.uiState.value
        assertNull(state.categoryFilter)
        assertEquals(3, state.listItems.size)
    }

    @Test
    fun toggleOtherCategory_changesFilter() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz, leche))

        viewModel.toggleCategory(Category.COMIDA.id)
        viewModel.toggleCategory(Category.CASA.id)

        assertEquals(listOf(luz), viewModel.uiState.value.listItems)
    }

    @Test
    fun clearCategoryFilter_showsAll() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz, leche))

        viewModel.toggleCategory(Category.CASA.id)
        viewModel.clearCategoryFilter()

        val state = viewModel.uiState.value
        assertNull(state.categoryFilter)
        assertEquals(3, state.listItems.size)
    }

    @Test
    fun filter_keptWhenChangingPeriodAndMode() = runTest {
        val viewModel = viewModel()
        viewModel.toggleCategory(Category.COMIDA.id)

        viewModel.shiftPeriod(1)
        assertEquals(Category.COMIDA.id, viewModel.uiState.value.categoryFilter)
        repository.resultsFor(month(2025, 4)).emit(listOf(pan, luz))
        assertEquals(listOf(pan), viewModel.uiState.value.listItems)

        viewModel.setMode(ViewMode.YEAR)
        assertEquals(Category.COMIDA.id, viewModel.uiState.value.categoryFilter)
        repository.resultsFor(year(2025)).emit(listOf(luz, leche))
        assertEquals(listOf(leche), viewModel.uiState.value.listItems)
    }

    // ---------- Seleccionar varios ----------

    @Test
    fun startSelection_marksThatGasto() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz))

        viewModel.startSelection(pan)

        val state = viewModel.uiState.value
        assertEquals(setOf(pan.id), state.selection)
        assertTrue(state.selecting)
    }

    @Test
    fun startSelection_whileLoading_ignored() = runTest {
        val viewModel = viewModel()

        viewModel.startSelection(pan)

        assertFalse(viewModel.uiState.value.selecting)
    }

    @Test
    fun toggle_lastOne_exitsMode() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz))

        viewModel.startSelection(pan)
        viewModel.toggleSelected(luz)
        assertEquals(setOf(pan.id, luz.id), viewModel.uiState.value.selection)
        viewModel.toggleSelected(pan)
        viewModel.toggleSelected(luz)

        assertFalse(viewModel.uiState.value.selecting)
    }

    @Test
    fun selectAll_respectsFilter() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz, leche))
        viewModel.toggleCategory(Category.COMIDA.id)

        viewModel.startSelection(pan)
        viewModel.selectAll()

        assertEquals(setOf(pan.id, leche.id), viewModel.uiState.value.selection)
    }

    @Test
    fun prune_byFilter() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz, leche))
        viewModel.startSelection(pan)
        viewModel.toggleSelected(luz)

        viewModel.toggleCategory(Category.COMIDA.id)
        assertEquals(setOf(pan.id), viewModel.uiState.value.selection)

        // Al quitar el filtro, "Luz" vuelve a verse pero no vuelve a estar marcada.
        viewModel.clearCategoryFilter()
        assertEquals(setOf(pan.id), viewModel.uiState.value.selection)
    }

    @Test
    fun prune_whenGastoDisappears_exitsIfEmpty() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz))
        viewModel.startSelection(pan)

        // Otro dispositivo borra "Pan".
        repository.resultsFor(month(2025, 3)).emit(listOf(luz))

        assertFalse(viewModel.uiState.value.selecting)
    }

    @Test
    fun periodChange_clearsSelection() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan))
        viewModel.startSelection(pan)

        viewModel.shiftPeriod(1)
        assertFalse(viewModel.uiState.value.selecting)

        repository.resultsFor(month(2025, 4)).emit(listOf(pan))
        viewModel.startSelection(pan)
        viewModel.setMode(ViewMode.YEAR)
        assertFalse(viewModel.uiState.value.selecting)
    }

    @Test
    fun userChange_clearsSelection() = runTest {
        val session = FakeUserSession()
        val viewModel = viewModel(session)
        repository.resultsFor(month(2025, 3)).emit(listOf(pan))
        viewModel.startSelection(pan)

        session.uid.value = "uid-2"

        assertFalse(viewModel.uiState.value.selecting)
    }

    @Test
    fun shortcut_clearsSelection() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan))
        viewModel.startSelection(pan)

        viewModel.openNewFromShortcut()

        val state = viewModel.uiState.value
        assertFalse(state.selecting)
        assertNotNull(state.editing)
    }

    @Test
    fun moveSheet_onlyWhileSelecting() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan))

        viewModel.openMove()
        assertFalse(viewModel.uiState.value.moveSheetOpen)

        viewModel.startSelection(pan)
        viewModel.openMove()
        assertTrue(viewModel.uiState.value.moveSheetOpen)

        viewModel.clearSelection()
        assertFalse(viewModel.uiState.value.moveSheetOpen)
    }

    @Test
    fun moveSheet_closedWhenPruneEmptiesSelection() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz))
        viewModel.startSelection(pan)
        viewModel.openMove()

        // Otro dispositivo borra "Pan" con la hoja abierta: se sale del modo.
        repository.resultsFor(month(2025, 3)).emit(listOf(luz))
        // Más tarde, una pulsación larga nueva no debe traer la hoja "Mover a…" de vuelta.
        viewModel.startSelection(luz)

        assertTrue(viewModel.uiState.value.selecting)
        assertFalse(viewModel.uiState.value.moveSheetOpen)
    }

    /** Con pan (Comida) y luz (Hogar) cargados y los dos marcados. */
    private suspend fun TestScope.viewModelWithTwoSelected(): GastosViewModel {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz))
        viewModel.startSelection(pan)
        viewModel.toggleSelected(luz)
        return viewModel
    }

    @Test
    fun moveSelected_movesAllAndExits() = runTest {
        val viewModel = viewModelWithTwoSelected()
        val messages = messagesOf(viewModel)
        viewModel.openMove()

        viewModel.moveSelected(Category.OCIO.id)

        assertEquals(listOf(mapOf(pan.id to "ocio", luz.id to "ocio")), repository.categoriesSet)
        val state = viewModel.uiState.value
        assertFalse(state.selecting)
        assertFalse(state.moveSheetOpen)
        assertEquals(listOf(GastosMessage.Moved(2, "Ocio")), messages)
    }

    @Test
    fun undoMove_restoresEachPreviousCategory() = runTest {
        val viewModel = viewModelWithTwoSelected()
        viewModel.moveSelected(Category.OCIO.id)

        viewModel.undoMove()
        viewModel.undoMove()

        assertEquals(2, repository.categoriesSet.size)
        assertEquals(mapOf(pan.id to "comida", luz.id to "casa"), repository.categoriesSet[1])
    }

    @Test
    fun deleteSelected_deletesAllAndExits() = runTest {
        val viewModel = viewModelWithTwoSelected()
        val messages = messagesOf(viewModel)

        viewModel.deleteSelected()

        assertEquals(listOf(listOf(pan.id, luz.id)), repository.deletedAll.map { it.sorted() })
        assertFalse(viewModel.uiState.value.selecting)
        assertEquals(listOf(GastosMessage.DeletedMany(2)), messages)
        assertEquals(1, widgets.requests)
    }

    @Test
    fun undoDeleteMany_restoresAll() = runTest {
        val viewModel = viewModelWithTwoSelected()
        viewModel.deleteSelected()

        viewModel.undoDeleteMany()
        viewModel.undoDeleteMany()

        assertEquals(1, repository.restoredAll.size)
        assertEquals(setOf(pan, luz), repository.restoredAll[0].toSet())
        assertEquals(2, widgets.requests)
    }

    @Test
    fun undo_onlyLastAction() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pan, luz, leche))
        viewModel.delete(leche)
        viewModel.startSelection(pan)

        viewModel.moveSelected(Category.OCIO.id)
        viewModel.undoDelete()
        viewModel.undoMove()

        assertTrue(repository.restored.isEmpty())
        assertEquals(2, repository.categoriesSet.size)
    }

    @Test
    fun moveSelected_serverRejects_sendsError() = runTest {
        repository.writeError = RuntimeException("sin permiso")
        val viewModel = viewModelWithTwoSelected()
        val messages = messagesOf(viewModel)

        viewModel.moveSelected(Category.OCIO.id)

        assertEquals(GastosMessage.Error(R.string.error_move_many), messages.last())
    }

    // ---------- Categorías propias ----------

    private val mascotas = Category("custom-1", "Mascotas", 0xFF1F8A8A, "🐶", createdMs = 1)

    private val pienso = pan.copy(id = "g4", concept = "Pienso", amountCents = 3000, categoryId = mascotas.id)

    @Test
    fun categories_customAppearInState() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(emptyList())

        categories.results.emit(listOf(mascotas))

        assertEquals(allCategories(listOf(mascotas)), viewModel.uiState.value.categories)
    }

    @Test
    fun loading_untilCategoriesArrive() = runTest {
        val notYet = FakeCategoriesRepository(initial = null)
        val viewModel = viewModel(categoryRepository = notYet)

        repository.resultsFor(month(2025, 3)).emit(listOf(pienso))
        // Sin las categorías, el gasto saldría en "Otros": no se pinta nada todavía.
        assertTrue(viewModel.uiState.value.loading)

        notYet.results.emit(listOf(mascotas))

        val state = viewModel.uiState.value
        assertFalse(state.loading)
        assertEquals(listOf(mascotas), state.summary.byCategory.map { it.category })
    }

    @Test
    fun summary_deletedCategory_countsAsOtros() = runTest {
        val viewModel = viewModel()

        // "custom-1" no está en la lista de categorías (sin propias): se borró.
        repository.resultsFor(month(2025, 3)).emit(listOf(pienso))

        assertEquals(listOf(Category.OTROS), viewModel.uiState.value.summary.byCategory.map { it.category })
    }

    @Test
    fun filter_customKeptAcrossPeriodChange() = runTest {
        categories.results.emit(listOf(mascotas))
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pienso, pan))
        viewModel.toggleCategory(mascotas.id)

        viewModel.shiftPeriod(1)
        repository.resultsFor(month(2025, 4)).emit(listOf(pienso.copy(id = "g5"), pan))

        val state = viewModel.uiState.value
        assertEquals(mascotas.id, state.categoryFilter)
        assertEquals(listOf("g5"), state.listItems.map { it.id })
    }

    @Test
    fun filter_clearedWhenCategoryDeleted() = runTest {
        categories.results.emit(listOf(mascotas))
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(listOf(pienso, pan))
        viewModel.toggleCategory(mascotas.id)

        categories.results.emit(emptyList())
        assertNull(viewModel.uiState.value.categoryFilter)

        // Deshacer el borrado la devuelve, pero el filtro no vuelve solo.
        categories.results.emit(listOf(mascotas))
        assertNull(viewModel.uiState.value.categoryFilter)
    }

    @Test
    fun categoriesFail_fixedOnly_noMessage() = runTest {
        val failing = FakeCategoriesRepository().apply { watchError = RuntimeException("sin permiso") }
        val viewModel = viewModel(categoryRepository = failing)
        val messages = messagesOf(viewModel)

        repository.resultsFor(month(2025, 3)).emit(listOf(pan))

        val state = viewModel.uiState.value
        assertEquals(Category.FIXED, state.categories)
        assertFalse(state.loading)
        assertTrue(messages.isEmpty())
    }

    // ---- Presupuesto mensual (hoy: 15 de marzo de 2025, quedan 17 días contando hoy) ----

    /** Gastos de marzo de 2025 que suman 570,00 €. */
    private val march570 = listOf(
        pan.copy(id = "b1", amountCents = 50000, date = LocalDate.of(2025, 3, 2)),
        luz.copy(id = "b2", amountCents = 7000, date = LocalDate.of(2025, 3, 9)),
    )

    private fun BudgetUiState.statusOrNull() = (this as? BudgetUiState.Set)?.status

    @Test
    fun budget_notSet_showsLink() = runTest {
        val viewModel = viewModel()
        budgets.budget.emit(null)
        repository.resultsFor(month(2025, 3)).emit(march570)

        assertEquals(BudgetUiState.NotSet, viewModel.uiState.value.budget)
    }

    @Test
    fun budget_set_showsStatus() = runTest {
        val viewModel = viewModel()
        budgets.budget.emit(80000)
        repository.resultsFor(month(2025, 3)).emit(march570)

        val status = viewModel.uiState.value.budget.statusOrNull()
        assertEquals(23000L, status?.remainingCents)
        assertEquals(1352L, status?.perDayCents) // 23000 / 17, hacia abajo.
    }

    @Test
    fun budget_hiddenUntilBothLoaded() = runTest {
        val viewModel = viewModel()
        repository.resultsFor(month(2025, 3)).emit(march570)
        assertEquals(BudgetUiState.Hidden, viewModel.uiState.value.budget) // Falta el presupuesto.

        budgets.budget.emit(80000)
        assertNotNull(viewModel.uiState.value.budget.statusOrNull())
    }

    @Test
    fun budget_hiddenUntilMonthArrives() = runTest {
        val viewModel = viewModel()
        budgets.budget.emit(80000)

        // Sin los gastos, el total de 0 no es real: no puede decir "Te quedan 800,00 €".
        assertEquals(BudgetUiState.Hidden, viewModel.uiState.value.budget)
    }

    @Test
    fun budget_hiddenWhileNewMonthLoads() = runTest {
        val viewModel = viewModel()
        budgets.budget.emit(80000)
        repository.resultsFor(month(2025, 3)).emit(march570)
        assertNotNull(viewModel.uiState.value.budget.statusOrNull())

        viewModel.shiftPeriod(1)
        assertEquals(BudgetUiState.Hidden, viewModel.uiState.value.budget)

        repository.resultsFor(month(2025, 4)).emit(emptyList())
        assertEquals(0L, viewModel.uiState.value.budget.statusOrNull()?.spentCents)
    }

    @Test
    fun budget_hiddenInYearView() = runTest {
        val viewModel = viewModel()
        budgets.budget.emit(80000)
        viewModel.setMode(ViewMode.YEAR)
        repository.resultsFor(year(2025)).emit(march570)

        assertEquals(BudgetUiState.Hidden, viewModel.uiState.value.budget)
    }

    @Test
    fun budget_hiddenWhenMonthFails() = runTest {
        repository.watchError = Exception("unavailable")
        val viewModel = viewModel()
        budgets.budget.emit(80000)

        assertEquals(BudgetUiState.Hidden, viewModel.uiState.value.budget)
    }

    @Test
    fun budget_hiddenWhenBudgetFails() = runTest {
        budgets.watchError = Exception("permission-denied")
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)
        repository.resultsFor(month(2025, 3)).emit(march570)

        assertEquals(BudgetUiState.Hidden, viewModel.uiState.value.budget)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun budget_updatesWhenRepositoryEmits() = runTest {
        val viewModel = viewModel()
        budgets.budget.emit(80000)
        repository.resultsFor(month(2025, 3)).emit(march570)

        budgets.budget.emit(90000)

        assertEquals(90000L, viewModel.uiState.value.budget.statusOrNull()?.budgetCents)
    }

    @Test
    fun budget_followsUser() = runTest {
        val session = FakeUserSession()
        viewModel(session)

        session.uid.value = "uid-2"

        assertEquals(listOf("uid-1", "uid-2"), budgets.watchedUids)
    }

    @Test
    fun budget_ignoresCategoryFilter() = runTest {
        val viewModel = viewModel()
        budgets.budget.emit(80000)
        repository.resultsFor(month(2025, 3)).emit(march570)

        viewModel.toggleCategory(Category.CASA.id)

        assertEquals(57000L, viewModel.uiState.value.budget.statusOrNull()?.spentCents)
    }

    @Test
    fun saveBudget_valid_savesAndCloses() = runTest {
        val viewModel = viewModel()
        viewModel.openBudget()

        val saved = viewModel.saveBudget("800")

        assertTrue(saved)
        assertEquals(listOf(80000L), budgets.saved)
        assertNull(viewModel.uiState.value.budgetEditor)
    }

    @Test
    fun saveBudget_invalid_keepsOpen() = runTest {
        val viewModel = viewModel()
        viewModel.openBudget()

        val saved = viewModel.saveBudget("abc")

        assertFalse(saved)
        assertTrue(budgets.saved.isEmpty())
        assertNotNull(viewModel.uiState.value.budgetEditor)
    }

    @Test
    fun saveBudget_rejected_showsError() = runTest {
        budgets.writeError = Exception("permission-denied")
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)
        viewModel.openBudget()

        viewModel.saveBudget("800")

        assertEquals(listOf(GastosMessage.Error(R.string.error_budget_save)), messages)
    }

    @Test
    fun clearBudget_rejected_showsError() = runTest {
        budgets.writeError = Exception("permission-denied")
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)
        viewModel.openBudget()

        viewModel.clearBudget()

        assertEquals(listOf(GastosMessage.Error(R.string.error_budget_clear)), messages)
    }

    @Test
    fun saveBudget_offline_closesAnyway() = runTest {
        budgets.hangWrites = true
        val viewModel = viewModel()
        viewModel.openBudget()

        viewModel.saveBudget("800")

        assertNull(viewModel.uiState.value.budgetEditor)
    }

    @Test
    fun clearBudget_clearsAndCloses() = runTest {
        val viewModel = viewModel()
        viewModel.openBudget()

        viewModel.clearBudget()

        assertEquals(1, budgets.cleared)
        assertNull(viewModel.uiState.value.budgetEditor)
    }

    @Test
    fun openBudget_carriesCurrentAmount() = runTest {
        val viewModel = viewModel()
        budgets.budget.emit(80000)
        repository.resultsFor(month(2025, 3)).emit(march570)

        viewModel.openBudget()

        assertEquals(BudgetEditorState(currentCents = 80000), viewModel.uiState.value.budgetEditor)
    }

    // ---- Widget: cada escritura de un gasto pide actualizarlo ----

    @Test
    fun save_new_requestsWidgetUpdate() = runTest {
        val viewModel = viewModel()
        viewModel.openNew()

        viewModel.save("Pan", "2,50", Category.COMIDA.id, LocalDate.of(2025, 3, 10))

        assertEquals(1, widgets.requests)
    }

    @Test
    fun save_edit_requestsWidgetUpdate() = runTest {
        val viewModel = viewModel()
        viewModel.openEdit(pan)

        viewModel.save("Pan integral", "3", Category.COMIDA.id, pan.date)

        assertEquals(1, widgets.requests)
    }

    @Test
    fun save_invalid_noWidgetUpdate() = runTest {
        val viewModel = viewModel()
        viewModel.openNew()

        viewModel.save("Pan", "abc", Category.COMIDA.id, LocalDate.of(2025, 3, 10))

        assertEquals(0, widgets.requests)
    }

    @Test
    fun delete_requestsWidgetUpdate() = runTest {
        val viewModel = viewModel()

        viewModel.delete(pan)

        assertEquals(1, widgets.requests)
    }

    @Test
    fun undoDelete_requestsWidgetUpdate() = runTest {
        val viewModel = viewModel()
        viewModel.delete(pan)

        viewModel.undoDelete()

        assertEquals(2, widgets.requests) // Borrar + deshacer.
    }

    @Test
    fun save_offline_stillRequestsWidgetUpdate() = runTest {
        // Sin conexión el servidor no contesta, pero la caché ya tiene el gasto: el widget lo ve.
        repository.hangWrites = true
        val viewModel = viewModel()
        viewModel.openNew()

        viewModel.save("Pan", "2,50", Category.COMIDA.id, LocalDate.of(2025, 3, 10))

        assertEquals(1, widgets.requests)
    }

    // ---- "Nuevo gasto" desde el atajo del icono o el "+" del widget ----

    @Test
    fun openNewFromShortcut_opensNewSheet() = runTest {
        val viewModel = viewModel()

        viewModel.openNewFromShortcut()

        assertEquals(EditorState(gasto = null), viewModel.uiState.value.editing)
    }

    @Test
    fun openNewFromShortcut_keepsOpenExpenseSheet() = runTest {
        // Nunca se pierde lo que se está escribiendo.
        val viewModel = viewModel()
        viewModel.openEdit(pan)

        viewModel.openNewFromShortcut()

        assertEquals(EditorState(pan), viewModel.uiState.value.editing)
    }

    @Test
    fun openNewFromShortcut_replacesBudgetSheet() = runTest {
        val viewModel = viewModel()
        viewModel.openBudget()

        viewModel.openNewFromShortcut()

        assertNull(viewModel.uiState.value.budgetEditor)
        assertEquals(EditorState(gasto = null), viewModel.uiState.value.editing)
    }

    @Test
    fun openNewFromShortcut_keepsPeriod() = runTest {
        val viewModel = viewModel()
        viewModel.shiftPeriod(-1)

        viewModel.openNewFromShortcut()

        assertEquals(month(2025, 2), viewModel.uiState.value.period)
    }

    @Test
    fun closeBudget_closesSheet() = runTest {
        val viewModel = viewModel()
        viewModel.openBudget()

        viewModel.closeBudget()

        assertNull(viewModel.uiState.value.budgetEditor)
    }
}
