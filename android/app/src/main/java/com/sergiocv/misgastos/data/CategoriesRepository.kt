package com.sergiocv.misgastos.data

import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.CategoryInput
import kotlinx.coroutines.flow.Flow

/**
 * Categorías propias de un usuario (las fijas viven en el código, en [Category.FIXED]).
 * En la app la implementa [FirestoreCategoriesRepository]; en los tests, un doble falso.
 */
interface CategoriesRepository {

    /** Solo las propias, en tiempo real: emite la lista cada vez que cambia algo. */
    fun watch(uid: String): Flow<List<Category>>

    /**
     * Id para una categoría nueva, sin escribir nada todavía. Así, quien la crea conoce su id
     * al momento (para dejarla elegida en un gasto) aunque no haya conexión.
     */
    fun newId(uid: String): String

    /*
     * Escrituras: igual que en GastosRepository, terminan cuando el servidor acepta y lanzan si
     * rechaza. Sin conexión pueden tardar mucho: quien llama no debe esperar para cerrar la hoja.
     */

    suspend fun create(uid: String, id: String, input: CategoryInput)

    /** Cambia nombre, icono y color; `createdAt` (su orden) no se toca. */
    suspend fun update(uid: String, id: String, input: CategoryInput)

    /** Borra la categoría; sus gastos no se tocan (se verán como "Otros"). */
    suspend fun delete(uid: String, id: String)

    /** Vuelve a crear una categoría borrada con su id y su fecha de creación (deshacer). */
    suspend fun restore(uid: String, category: Category)
}
