package com.sergiocv.misgastos.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.WriteBatch
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.GastoInput
import com.sergiocv.misgastos.model.Period
import com.sergiocv.misgastos.model.parseIsoDate
import com.sergiocv.misgastos.model.toInput
import com.sergiocv.misgastos.model.toIso
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.Date

/** [GastosRepository] sobre Firestore: `users/{uid}/gastos/{id}` (mismo modelo que la web). */
class FirestoreGastosRepository(private val firestore: FirebaseFirestore) : GastosRepository {

    private fun gastosOf(uid: String): CollectionReference =
        firestore.collection("users").document(uid).collection("gastos")

    /**
     * Gastos del [period] en tiempo real: emite la lista cada vez que cambia algo,
     * también los cambios hechos desde la web o sin conexión (caché local).
     * Deja de escuchar Firestore en cuanto nadie recoge el Flow.
     */
    override fun watch(uid: String, period: Period): Flow<List<Gasto>> = callbackFlow {
        val registration = gastosOf(uid)
            .whereGreaterThanOrEqualTo("date", period.start.toIso())
            .whereLessThan("date", period.endExclusive.toIso())
            // INCLUDE: avisa también cuando un gasto pendiente llega al servidor ("sin sincronizar" → nada).
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error) // Termina el Flow con el error; el ViewModel decide qué mostrar.
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    trySend(snapshot.documents.mapNotNull { it.toGasto() })
                }
            }
        awaitClose { registration.remove() }
    }

    /**
     * El gasto con la fecha más pequeña: ordenado por `date` (ascendente) y solo el primero.
     * Usa el índice automático de un solo campo: no hace falta crear índices ni tocar las reglas.
     */
    override fun watchOldestDate(uid: String): Flow<LocalDate?> = callbackFlow {
        val registration = gastosOf(uid)
            .orderBy("date")
            .limit(1)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    trySend(parseIsoDate(snapshot.documents.firstOrNull()?.getString("date")))
                }
            }
        awaitClose { registration.remove() }
    }

    /*
     * Escrituras: igual que web/js/db.js. Firestore aplica el
     * cambio en la caché al momento (la lista se actualiza sola) y lo envía al servidor cuando
     * puede. await() suspende hasta que el servidor lo acepta, o lanza si lo rechaza.
     */

    /** Gasto nuevo con id generado por Firestore. */
    override suspend fun create(uid: String, input: GastoInput) {
        gastosOf(uid).document().set(
            input.toFields() + mapOf(
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    /** Cambia los campos del gasto; `createdAt` no se toca. */
    override suspend fun update(uid: String, id: String, input: GastoInput) {
        gastosOf(uid).document(id)
            .update(input.toFields() + ("updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    override suspend fun delete(uid: String, id: String) {
        gastosOf(uid).document(id).delete().await()
    }

    /**
     * Vuelve a crear un gasto borrado con su id y su fecha de creación (deshacer): así vuelve
     * exactamente a su sitio en la lista. Si no se conocía la fecha de creación (0), usa la del
     * servidor. Para las reglas es un "create" normal.
     */
    override suspend fun restore(uid: String, gasto: Gasto) {
        gastosOf(uid).document(gasto.id).set(restoredFields(gasto)).await()
    }

    /** Campos para volver a crear [gasto] tal cual estaba (si no se conocía su creación, la del servidor). */
    private fun restoredFields(gasto: Gasto): Map<String, Any> {
        val createdAt: Any = if (gasto.createdMs > 0) {
            Timestamp(Date(gasto.createdMs))
        } else {
            FieldValue.serverTimestamp()
        }
        return gasto.toInput().toFields() + mapOf(
            "createdAt" to createdAt,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }

    /*
     * Escrituras en bloque (WriteBatch): todas las de un bloque se aplican a la vez o ninguna.
     * Firestore admite hasta 500 operaciones por bloque: con más, se mandan varios bloques.
     */

    override suspend fun setCategories(uid: String, categories: Map<String, String>) {
        inBatches(categories.entries.toList()) { batch, (id, categoryId) ->
            batch.update(
                gastosOf(uid).document(id),
                mapOf("category" to categoryId, "updatedAt" to FieldValue.serverTimestamp()),
            )
        }
    }

    override suspend fun deleteAll(uid: String, ids: List<String>) {
        inBatches(ids) { batch, id -> batch.delete(gastosOf(uid).document(id)) }
    }

    override suspend fun restoreAll(uid: String, gastos: List<Gasto>) {
        inBatches(gastos) { batch, gasto -> batch.set(gastosOf(uid).document(gasto.id), restoredFields(gasto)) }
    }

    /**
     * Escribe [items] en bloques de [BATCH_LIMIT]; [write] añade la operación de cada uno al bloque.
     * Se mandan TODOS los bloques primero y solo después se espera al servidor: commit() aplica
     * cada bloque en la caché local al momento, así que sin conexión se ven todos los cambios a la
     * vez (si se esperase entre bloques, los siguientes no saldrían hasta volver la red).
     */
    private suspend fun <T> inBatches(items: List<T>, write: (WriteBatch, T) -> Unit) {
        val commits = items.chunked(BATCH_LIMIT).map { chunk ->
            firestore.batch().apply { chunk.forEach { write(this, it) } }.commit()
        }
        commits.forEach { it.await() }
    }

    private companion object {
        /** Máximo de operaciones por bloque en Firestore. */
        const val BATCH_LIMIT = 500
    }

    private fun DocumentSnapshot.toGasto(): Gasto? {
        val fields = data ?: return null
        // Un gasto recién creado aún no tiene la hora del servidor: ESTIMATE usa la del móvil.
        val createdAt = get("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) as? Timestamp
        return gastoFromFields(
            id = id,
            fields = fields,
            createdMs = createdAt?.toDate()?.time ?: 0L,
            pending = metadata.hasPendingWrites(),
        )
    }
}
