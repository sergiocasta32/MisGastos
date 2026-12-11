package com.sergiocv.misgastos.ui.categories

import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.CATEGORY_COLORS
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.CategoryInput
import com.sergiocv.misgastos.model.CategoryNameError
import com.sergiocv.misgastos.model.allCategories
import com.sergiocv.misgastos.model.defaultCategoryColor
import com.sergiocv.misgastos.testutil.MainDispatcherRule
import com.sergiocv.misgastos.ui.gastos.FakeCategoriesRepository
import com.sergiocv.misgastos.ui.gastos.FakeUserSession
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

@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val mascotas = Category("m1", "Mascotas", CATEGORY_COLORS[0], "🐶", createdMs = 1)

    private val color = CATEGORY_COLORS[2]

    /** Crea el ViewModel y se suscribe a uiState (con WhileSubscribed, sin nadie no escucha). */
    private fun TestScope.viewModel(
        repository: FakeCategoriesRepository,
        session: FakeUserSession = FakeUserSession(),
    ): CategoriesViewModel {
        val viewModel = CategoriesViewModel(repository, session)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        return viewModel
    }

    private fun TestScope.messagesOf(viewModel: CategoriesViewModel): List<CategoriesMessage> {
        val messages = mutableListOf<CategoriesMessage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.messages.toList(messages) }
        return messages
    }

    @Test
    fun state_listsCategories_loadingUntilFirst() = runTest {
        val repository = FakeCategoriesRepository(initial = null)
        val viewModel = viewModel(repository)
        assertTrue(viewModel.uiState.value.loading)
        assertFalse(viewModel.uiState.value.canAdd)

        repository.results.emit(listOf(mascotas))

        val state = viewModel.uiState.value
        assertFalse(state.loading)
        assertEquals(allCategories(listOf(mascotas)), state.categories)
        assertEquals(listOf(mascotas), state.custom)
    }

    @Test
    fun openNew_atLimit_doesNothing() = runTest {
        val twenty = (1..20).map { Category("c$it", "C$it", color, "🐶", createdMs = it.toLong()) }
        val viewModel = viewModel(FakeCategoriesRepository(twenty))

        viewModel.openNew()

        assertNull(viewModel.uiState.value.editor)
    }

    @Test
    fun openNew_atLimit_explainsLimit() = runTest {
        val twenty = (1..20).map { Category("c$it", "C$it", color, "🐶", createdMs = it.toLong()) }
        val viewModel = viewModel(FakeCategoriesRepository(twenty))
        val messages = messagesOf(viewModel)

        viewModel.openNew()

        // El botón "Categoría" del "+" no puede quedarse callado: dice por qué no abre nada.
        assertEquals(listOf(CategoriesMessage.Error(R.string.categories_limit)), messages)
    }

    @Test
    fun openNew_whileLoading_saysNothing() = runTest {
        val viewModel = viewModel(FakeCategoriesRepository(initial = null))
        val messages = messagesOf(viewModel)

        viewModel.openNew()

        assertNull(viewModel.uiState.value.editor)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun openNew_defaultColor() = runTest {
        val viewModel = viewModel(FakeCategoriesRepository(listOf(mascotas)))

        viewModel.openNew(forGasto = true)

        val editor = viewModel.uiState.value.editor!!
        assertNull(editor.category)
        assertTrue(editor.forGasto)
        assertEquals(defaultCategoryColor(listOf(mascotas)), editor.defaultColor)
    }

    @Test
    fun save_new_createsWithNewId() = runTest {
        val repository = FakeCategoriesRepository()
        val viewModel = viewModel(repository)
        viewModel.openNew()

        val result = viewModel.save(" Mascotas ", "🐶", color)

        assertEquals(CategorySaveResult.Saved("custom-1"), result)
        assertEquals(listOf("custom-1" to CategoryInput("Mascotas", "🐶", color)), repository.created)
        assertNull(viewModel.uiState.value.editor)
    }

    @Test
    fun save_edit_updatesSameId() = runTest {
        val repository = FakeCategoriesRepository(listOf(mascotas))
        val viewModel = viewModel(repository)
        viewModel.openEdit(mascotas)

        val result = viewModel.save("Animales", "🐶", color)

        assertEquals(CategorySaveResult.Saved("m1"), result)
        assertEquals(listOf("m1" to CategoryInput("Animales", "🐶", color)), repository.updated)
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun save_invalid_keepsEditorOpen() = runTest {
        val repository = FakeCategoriesRepository()
        val viewModel = viewModel(repository)
        viewModel.openNew()

        assertEquals(CategorySaveResult.Invalid(CategoryNameError.EMPTY), viewModel.save("  ", "🐶", color))
        assertEquals(CategorySaveResult.Invalid(CategoryNameError.DUPLICATE), viewModel.save("Ocio", "🐶", color))

        assertNotNull(viewModel.uiState.value.editor)
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun save_serverRejects_sendsError() = runTest {
        val repository = FakeCategoriesRepository().apply { writeError = RuntimeException("rechazado") }
        val viewModel = viewModel(repository)
        val messages = messagesOf(viewModel)
        viewModel.openNew()

        viewModel.save("Mascotas", "🐶", color)

        assertEquals(listOf(CategoriesMessage.Error(R.string.error_category_save)), messages)
    }

    @Test
    fun delete_thenUndo_restoresOnce() = runTest {
        val repository = FakeCategoriesRepository(listOf(mascotas))
        val viewModel = viewModel(repository)
        val messages = messagesOf(viewModel)
        viewModel.openEdit(mascotas)

        viewModel.delete(mascotas)
        assertEquals(listOf("m1"), repository.deleted)
        assertEquals(listOf(CategoriesMessage.Deleted), messages)
        assertNull(viewModel.uiState.value.editor)

        viewModel.undoDelete()
        viewModel.undoDelete()
        assertEquals(listOf(mascotas), repository.restored)
    }

    @Test
    fun editor_closedAndListFollowsUser() = runTest {
        val repository = FakeCategoriesRepository(listOf(mascotas))
        val session = FakeUserSession()
        val viewModel = viewModel(repository, session)
        viewModel.openEdit(mascotas)

        session.uid.value = "uid-2"

        assertNull(viewModel.uiState.value.editor)
        assertEquals(listOf("uid-1", "uid-2"), repository.watchedUids)
    }
}
