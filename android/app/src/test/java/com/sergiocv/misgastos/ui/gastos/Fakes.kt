package com.sergiocv.misgastos.ui.gastos

import com.sergiocv.misgastos.data.BudgetRepository
import com.sergiocv.misgastos.data.CategoriesRepository
import com.sergiocv.misgastos.data.GastosRepository
import com.sergiocv.misgastos.data.UserSession
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.CategoryInput
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.GastoInput
import com.sergiocv.misgastos.model.Period
import com.sergiocv.misgastos.widget.WidgetUpdater
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import java.time.LocalDate

/**
 * Doble falso de [GastosRepository]: guarda en listas lo que le piden y deja
 * simular errores o escrituras que no terminan nunca (sin conexión).
 */
class FakeGastosRepository : GastosRepository {

    private val resultsByPeriod = mutableMapOf<Period, MutableSharedFlow<List<Gasto>>>()

    /**
     * Lo que emite watch() para [period]; el test decide cuándo llegan los gastos con emit().
     * Uno por periodo: así el visible y el anterior pueden llegar por separado. Con replay = 1,
     * quien empiece a escuchar más tarde recibe el último valor (como la caché de Firestore).
     */
    fun resultsFor(period: Period): MutableSharedFlow<List<Gasto>> =
        resultsByPeriod.getOrPut(period) { MutableSharedFlow(replay = 1) }

    val watchedPeriods = mutableListOf<Period>()
    val created = mutableListOf<GastoInput>()
    val updated = mutableListOf<Pair<String, GastoInput>>()
    val deleted = mutableListOf<String>()
    val restored = mutableListOf<Gasto>()

    /** Si no es null, watch() falla con este error en todos los periodos. */
    var watchError: Exception? = null

    /** Errores de watch() solo para un periodo concreto. */
    val watchErrorFor = mutableMapOf<Period, Exception>()

    /** Si no es null, las escrituras lo lanzan (el servidor las rechaza). */
    var writeError: Exception? = null

    /** true = las escrituras se quedan esperando para siempre (servidor sin responder). */
    var hangWrites = false

    /** Lo que emite watchOldestDate(); el test decide cuándo (y si) llega con emit(). */
    val oldest = MutableSharedFlow<LocalDate?>(replay = 1)

    /** Si no es null, watchOldestDate() falla con este error. */
    var oldestError: Exception? = null

    override fun watchOldestDate(uid: String): Flow<LocalDate?> {
        val error = oldestError
        return if (error != null) flow { throw error } else oldest
    }

    override fun watch(uid: String, period: Period): Flow<List<Gasto>> {
        watchedPeriods += period
        val error = watchError ?: watchErrorFor[period]
        return if (error != null) flow { throw error } else resultsFor(period)
    }

    override suspend fun create(uid: String, input: GastoInput) {
        write { created += input }
    }

    override suspend fun update(uid: String, id: String, input: GastoInput) {
        write { updated += id to input }
    }

    override suspend fun delete(uid: String, id: String) {
        write { deleted += id }
    }

    override suspend fun restore(uid: String, gasto: Gasto) {
        write { restored += gasto }
    }

    /** Cada llamada a setCategories, deleteAll y restoreAll, en orden (una entrada por bloque). */
    val categoriesSet = mutableListOf<Map<String, String>>()
    val deletedAll = mutableListOf<List<String>>()
    val restoredAll = mutableListOf<List<Gasto>>()

    override suspend fun setCategories(uid: String, categories: Map<String, String>) {
        write { categoriesSet += categories }
    }

    override suspend fun deleteAll(uid: String, ids: List<String>) {
        write { deletedAll += ids }
    }

    override suspend fun restoreAll(uid: String, gastos: List<Gasto>) {
        write { restoredAll += gastos }
    }

    /** Apunta la escritura y después simula la respuesta del servidor. */
    private suspend fun write(record: () -> Unit) {
        record()
        if (hangWrites) awaitCancellation()
        writeError?.let { throw it }
    }
}

/** Doble falso de [BudgetRepository], con las mismas ideas que [FakeGastosRepository]. */
class FakeBudgetRepository : BudgetRepository {

    /** Lo que emite watch(); el test decide cuándo (y si) llega con emit(). null = sin presupuesto. */
    val budget = MutableSharedFlow<Long?>(replay = 1)

    val watchedUids = mutableListOf<String>()
    val saved = mutableListOf<Long>()
    var cleared = 0

    /** Si no es null, watch() falla con este error. */
    var watchError: Exception? = null

    /** Si no es null, las escrituras lo lanzan (el servidor las rechaza). */
    var writeError: Exception? = null

    /** true = las escrituras se quedan esperando para siempre (servidor sin responder). */
    var hangWrites = false

    override fun watch(uid: String): Flow<Long?> {
        watchedUids += uid
        val error = watchError
        return if (error != null) flow { throw error } else budget
    }

    override suspend fun save(uid: String, monthlyCents: Long) {
        saved += monthlyCents
        respond()
    }

    override suspend fun clear(uid: String) {
        cleared++
        respond()
    }

    private suspend fun respond() {
        if (hangWrites) awaitCancellation()
        writeError?.let { throw it }
    }
}

/**
 * Doble falso de [CategoriesRepository], con las mismas ideas que [FakeGastosRepository].
 * @param initial lo que emite watch() desde el principio (por defecto, sin categorías propias);
 *   con null no emite nada hasta que el test haga results.emit().
 */
class FakeCategoriesRepository(initial: List<Category>? = emptyList()) : CategoriesRepository {

    /** Lo que emite watch(): las categorías propias. Con replay = 1, como la caché de Firestore. */
    val results = MutableSharedFlow<List<Category>>(replay = 1)

    init {
        if (initial != null) results.tryEmit(initial)
    }

    val watchedUids = mutableListOf<String>()
    val created = mutableListOf<Pair<String, CategoryInput>>()
    val updated = mutableListOf<Pair<String, CategoryInput>>()
    val deleted = mutableListOf<String>()
    val restored = mutableListOf<Category>()

    /** Si no es null, watch() falla con este error. */
    var watchError: Exception? = null

    /** Si no es null, las escrituras lo lanzan (el servidor las rechaza). */
    var writeError: Exception? = null

    private var nextId = 0

    override fun watch(uid: String): Flow<List<Category>> {
        watchedUids += uid
        val error = watchError
        return if (error != null) flow { throw error } else results
    }

    /** "custom-1", "custom-2"… */
    override fun newId(uid: String): String = "custom-${++nextId}"

    override suspend fun create(uid: String, id: String, input: CategoryInput) {
        created += id to input
        respond()
    }

    override suspend fun update(uid: String, id: String, input: CategoryInput) {
        updated += id to input
        respond()
    }

    override suspend fun delete(uid: String, id: String) {
        deleted += id
        respond()
    }

    override suspend fun restore(uid: String, category: Category) {
        restored += category
        respond()
    }

    private fun respond() {
        writeError?.let { throw it }
    }
}

/** Doble falso de [WidgetUpdater]: cuenta cuántas veces se pide actualizar el widget. */
class FakeWidgetUpdater : WidgetUpdater {
    var requests = 0

    override fun requestUpdate() {
        requests++
    }
}

/** Doble falso de [UserSession]: el test cambia el uid cuando quiera. */
class FakeUserSession(initialUid: String? = "uid-1") : UserSession {
    override val uid = MutableStateFlow(initialUid)
    override val currentUid: String? get() = uid.value
}
