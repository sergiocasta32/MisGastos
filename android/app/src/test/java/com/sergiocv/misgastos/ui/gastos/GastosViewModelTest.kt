package com.sergiocv.misgastos.ui.gastos

import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.GastoInput
import com.sergiocv.misgastos.model.Period
import com.sergiocv.misgastos.model.ViewMode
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

    private val pan = Gasto(
        id = "g1",
        concept = "Pan",
        amountCents = 250,
        category = Category.COMIDA,
        date = LocalDate.of(2026, 12, 10),
        createdMs = 0,
        pending = false,
    )

    private fun month(year: Int, month: Int) = Period(ViewMode.MONTH, LocalDate.of(year, month, 1))

    /**
     * Crea el ViewModel y se suscribe a uiState: con WhileSubscribed, sin nadie mirando
     * no se escucha el repositorio. backgroundScope se cancela solo al acabar el test.
     */
    private fun TestScope.viewModel(session: FakeUserSession = FakeUserSession()): GastosViewModel {
        val viewModel = GastosViewModel(repository, session, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        return viewModel
    }

    /** Lista que va recogiendo los avisos del Snackbar. */
    private fun TestScope.messagesOf(viewModel: GastosViewModel): List<Int> {
        val messages = mutableListOf<Int>()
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

        repository.results.emit(listOf(pan, pan.copy(id = "g2", amountCents = 1000)))

        val state = viewModel.uiState.value
        assertFalse(state.loading)
        assertEquals(1250L, state.summary.totalCents)
    }

    @Test
    fun initialPeriod_isMonthOfClock() = runTest {
        val viewModel = viewModel()

        assertEquals(month(2025, 3), viewModel.uiState.value.period)
        assertEquals(month(2025, 3), repository.watchedPeriods.last())
    }

    @Test
    fun shiftPeriod_month_watchesPreviousMonth() = runTest {
        val viewModel = viewModel()

        viewModel.shiftPeriod(-1)

        assertEquals(month(2025, 2), viewModel.uiState.value.period)
        assertEquals(month(2025, 2), repository.watchedPeriods.last())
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

        val saved = viewModel.save("Pan", "abc", Category.COMIDA, LocalDate.of(2026, 12, 10))

        assertFalse(saved)
        assertNotNull(viewModel.uiState.value.editing)
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun save_new_createsClosesAndJumpsToItsMonth() = runTest {
        val viewModel = viewModel()
        viewModel.openNew()

        val saved = viewModel.save("Pan", "2,50", Category.COMIDA, LocalDate.of(2026, 10, 3))

        assertTrue(saved)
        val expected = GastoInput("Pan", 250, Category.COMIDA, LocalDate.of(2026, 10, 3))
        assertEquals(listOf(expected), repository.created)
        assertNull(viewModel.uiState.value.editing)
        assertEquals(month(2026, 10), viewModel.uiState.value.period)
    }

    @Test
    fun save_accepted_emitsNoMessage() = runTest {
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)
        viewModel.openNew()

        viewModel.save("Pan", "2,50", Category.COMIDA, LocalDate.of(2026, 12, 10))

        assertTrue(messages.isEmpty())
    }

    @Test
    fun save_withoutSession_returnsFalseAndKeepsSheetOpen() = runTest {
        val viewModel = viewModel(FakeUserSession(initialUid = null))
        viewModel.openNew()

        val saved = viewModel.save("Pan", "2,50", Category.COMIDA, LocalDate.of(2026, 12, 10))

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

        viewModel.save("Pan", "2,50", Category.COMIDA, LocalDate.of(2026, 12, 10))

        assertTrue(messages.isEmpty())
    }

    @Test
    fun save_edit_updatesById() = runTest {
        val viewModel = viewModel()
        viewModel.openEdit(pan)

        viewModel.save("Pan integral", "3", Category.COMIDA, LocalDate.of(2026, 12, 10))

        assertEquals("g1", repository.updated.single().first)
        assertEquals("Pan integral", repository.updated.single().second.concept)
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun save_closesSheetBeforeServerAnswers() = runTest {
        repository.hangWrites = true
        val viewModel = viewModel()
        viewModel.openNew()

        viewModel.save("Pan", "2,50", Category.COMIDA, LocalDate.of(2026, 12, 10))

        assertNull(viewModel.uiState.value.editing)
    }

    @Test
    fun save_rejected_emitsErrorSaveRejected() = runTest {
        repository.writeError = Exception("permission-denied")
        val viewModel = viewModel()
        val messages = messagesOf(viewModel)
        viewModel.openNew()

        viewModel.save("Pan", "2,50", Category.COMIDA, LocalDate.of(2026, 12, 10))

        assertEquals(listOf(R.string.error_save_rejected), messages)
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
        assertEquals(listOf(R.string.error_delete), messages)
    }

    @Test
    fun watchFails_emitsErrorLoad_andStopsLoading() = runTest {
        repository.watchError = Exception("unavailable")
        val viewModel = viewModel()
        // El canal guarda el aviso hasta que alguien lo recoge: no se pierde aunque llegue antes.
        val messages = messagesOf(viewModel)

        assertFalse(viewModel.uiState.value.loading)
        assertEquals(listOf(R.string.error_load), messages)
    }
}
