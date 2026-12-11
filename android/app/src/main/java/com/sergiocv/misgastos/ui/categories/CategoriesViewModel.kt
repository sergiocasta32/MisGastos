package com.sergiocv.misgastos.ui.categories

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sergiocv.misgastos.MisGastosApplication
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.data.CategoriesRepository
import com.sergiocv.misgastos.data.UserSession
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.CategoryInput
import com.sergiocv.misgastos.model.allCategories
import com.sergiocv.misgastos.model.defaultCategoryColor
import com.sergiocv.misgastos.model.validateCategoryName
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
import kotlinx.coroutines.launch

/**
 * Pantalla "Categorías" y hoja de categoría (también la que se abre con "➕ Nueva" desde un
 * gasto). Escucha las categorías del usuario y crea, cambia, borra y deshace sin esperar al
 * servidor, como los gastos.
 */
class CategoriesViewModel(
    private val categories: CategoriesRepository,
    private val session: UserSession,
) : ViewModel() {

    /** Hoja de categoría abierta (null = cerrada). */
    private val editor = MutableStateFlow<CategoryEditorState?>(null)

    /** Última borrada, para "Deshacer" (null = nada que deshacer). */
    private var lastDeleted: Category? = null

    /** Usuario de la escucha anterior: al cambiar de cuenta se olvida lo de la anterior. */
    private var lastUid: String? = null

    private val messageChannel = Channel<CategoriesMessage>(Channel.BUFFERED)

    /** Avisos de una sola vez para el Snackbar (ids de strings.xml, como en GastosViewModel). */
    val messages: Flow<CategoriesMessage> = messageChannel.receiveAsFlow()

    /** Propias del usuario en tiempo real; null = aún cargando. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val custom: Flow<List<Category>?> = session.uid.distinctUntilChanged().flatMapLatest { uid ->
        if (uid != lastUid) {
            // Otra cuenta: lo que estuviera abierto o pendiente de deshacer era de la anterior.
            editor.value = null
            lastDeleted = null
            lastUid = uid
        }
        if (uid == null) return@flatMapLatest flowOf(emptyList())
        categories.watch(uid)
            .map<List<Category>, List<Category>?> { it }
            .onStart { emit(null) }
            .catch { error ->
                // Sin aviso, como en GastosViewModel: se sigue solo con las fijas.
                Log.w(TAG, "Listening to categories failed", error)
                emit(emptyList())
            }
    }

    val uiState: StateFlow<CategoriesUiState> =
        combine(custom, editor) { list, editing ->
            CategoriesUiState(
                categories = allCategories(list.orEmpty()),
                loading = list == null,
                editor = editing,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CategoriesUiState(allCategories(emptyList()), loading = true),
        )

    /**
     * Abre la hoja para una nueva. Sin cargar aún, no hace nada; sin hueco (ya hay 20), avisa
     * "Máximo 20 categorías": el botón "Categoría" del "+" no puede quedarse callado.
     */
    fun openNew(forGasto: Boolean = false) {
        val state = uiState.value
        if (state.loading) return
        if (!state.canAdd) {
            messageChannel.trySend(CategoriesMessage.Error(R.string.categories_limit))
            return
        }
        editor.value = CategoryEditorState(null, forGasto, defaultCategoryColor(state.custom))
    }

    fun openEdit(category: Category) {
        editor.value = CategoryEditorState(category, forGasto = false, defaultColor = category.colorArgb)
    }

    fun closeEditor() {
        editor.value = null
    }

    /**
     * Guarda la hoja. Si el nombre no vale devuelve [CategorySaveResult.Invalid] y la hoja sigue
     * abierta; si vale, la cierra, lanza la escritura sin esperar y devuelve su id.
     * null si no hay sesión.
     */
    fun save(name: String, icon: String, colorArgb: Long): CategorySaveResult? {
        val uid = session.currentUid ?: return null
        val editingId = editor.value?.category?.id
        validateCategoryName(name, uiState.value.categories, editingId)?.let {
            return CategorySaveResult.Invalid(it)
        }
        val input = CategoryInput(name.trim(), icon, colorArgb)
        // El id se conoce ya, sin conexión: así una nueva puede quedar elegida en el gasto.
        val id = editingId ?: categories.newId(uid)

        editor.value = null
        write(R.string.error_category_save, "Saving category failed") {
            if (editingId == null) categories.create(uid, id, input) else categories.update(uid, id, input)
        }
        return CategorySaveResult.Saved(id)
    }

    /** Borra sin preguntar y avisa con "Categoría borrada · Deshacer". Sus gastos no se tocan. */
    fun delete(category: Category) {
        val uid = session.currentUid ?: return
        editor.value = null
        lastDeleted = category
        messageChannel.trySend(CategoriesMessage.Deleted)
        write(R.string.error_category_delete, "Deleting category failed") { categories.delete(uid, category.id) }
    }

    /** Vuelve a crear la última borrada con su id y su fecha (una sola vez). */
    fun undoDelete() {
        val uid = session.currentUid ?: return
        val category = lastDeleted ?: return
        lastDeleted = null
        write(R.string.error_category_restore, "Restoring category failed") { categories.restore(uid, category) }
    }

    /** Lanza una escritura sin esperar; si el servidor la rechaza, avisa con [errorRes]. */
    private fun write(@StringRes errorRes: Int, logText: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e // Se cerró la pantalla: no es un rechazo.
            } catch (e: Exception) {
                Log.w(TAG, logText, e)
                messageChannel.trySend(CategoriesMessage.Error(errorRes))
            }
        }
    }

    companion object {
        private const val TAG = "CategoriesViewModel"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MisGastosApplication).container
                CategoriesViewModel(
                    categories = container.categoriesRepository,
                    session = container.authRepository,
                )
            }
        }
    }
}
