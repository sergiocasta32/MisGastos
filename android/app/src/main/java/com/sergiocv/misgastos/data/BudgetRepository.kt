package com.sergiocv.misgastos.data

import kotlinx.coroutines.flow.Flow

/**
 * Presupuesto mensual de un usuario (uno solo, el mismo para todos los meses).
 * En la app lo implementa [FirestoreBudgetRepository]; en los tests, un doble falso.
 */
interface BudgetRepository {

    /** Presupuesto en céntimos, en tiempo real; null = sin presupuesto. */
    fun watch(uid: String): Flow<Long?>

    /*
     * Escrituras: igual que en GastosRepository, terminan cuando el servidor acepta y lanzan
     * si rechaza. Sin conexión pueden tardar mucho: quien llama no debe esperar para cerrar la hoja.
     */

    suspend fun save(uid: String, monthlyCents: Long)

    /** Quita el presupuesto (borra el documento). */
    suspend fun clear(uid: String)
}
