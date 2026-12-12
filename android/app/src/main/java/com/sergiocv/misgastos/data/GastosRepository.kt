package com.sergiocv.misgastos.data

import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.GastoInput
import com.sergiocv.misgastos.model.Period
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Gastos de un usuario. El ViewModel depende de esta interfaz y no de Firestore:
 * en la app la implementa [FirestoreGastosRepository]; en los tests, un doble falso.
 */
interface GastosRepository {

    /** Gastos del [period] en tiempo real: emite la lista cada vez que cambia algo. */
    fun watch(uid: String, period: Period): Flow<List<Gasto>>

    /**
     * Fecha del gasto más antiguo del usuario, en tiempo real (null si no tiene ninguno).
     * Sirve para saber desde qué año ofrecer la comparación en el gráfico anual: una sola
     * lectura, no todos los gastos.
     */
    fun watchOldestDate(uid: String): Flow<LocalDate?>

    /*
     * Escrituras: el cambio se ve en la lista al momento (caché local), pero la función
     * solo termina cuando el servidor lo acepta, y lanza una excepción si lo rechaza.
     * Sin conexión pueden tardar mucho: quien llama no debe esperar para cerrar la hoja.
     */

    suspend fun create(uid: String, input: GastoInput)

    suspend fun update(uid: String, id: String, input: GastoInput)

    suspend fun delete(uid: String, id: String)

    /** Vuelve a crear un gasto borrado con su id y su fecha de creación (deshacer). */
    suspend fun restore(uid: String, gasto: Gasto)

    /*
     * Escrituras de varios gastos a la vez (modo selección), en bloque: cada bloque de hasta 500
     * se aplica entero o nada. Mismas reglas de espera que las de arriba.
     */

    /** Cambia la categoría de varios gastos: id del gasto → id de su categoría nueva. */
    suspend fun setCategories(uid: String, categories: Map<String, String>)

    suspend fun deleteAll(uid: String, ids: List<String>)

    /** Vuelve a crear varios gastos borrados, cada uno con su id y su fecha de creación. */
    suspend fun restoreAll(uid: String, gastos: List<Gasto>)
}
