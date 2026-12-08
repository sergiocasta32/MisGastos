package com.sergiocv.misgastos.data

import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.GastoInput
import com.sergiocv.misgastos.model.Period
import kotlinx.coroutines.flow.Flow

/**
 * Gastos de un usuario. El ViewModel depende de esta interfaz y no de Firestore:
 * en la app la implementa [FirestoreGastosRepository]; en los tests, un doble falso.
 */
interface GastosRepository {

    /** Gastos del [period] en tiempo real: emite la lista cada vez que cambia algo. */
    fun watch(uid: String, period: Period): Flow<List<Gasto>>

    /*
     * Escrituras: el cambio se ve en la lista al momento (caché local), pero la función
     * solo termina cuando el servidor lo acepta, y lanza una excepción si lo rechaza.
     * Sin conexión pueden tardar mucho: quien llama no debe esperar para cerrar la hoja.
     */

    suspend fun create(uid: String, input: GastoInput)

    suspend fun update(uid: String, id: String, input: GastoInput)

    suspend fun delete(uid: String, id: String)
}
