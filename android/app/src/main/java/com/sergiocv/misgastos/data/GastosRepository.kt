package com.sergiocv.misgastos.data

import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.GastoInput
import com.sergiocv.misgastos.model.Period
import com.sergiocv.misgastos.model.toIso
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Gastos del usuario en Firestore: `users/{uid}/gastos/{id}` (mismo modelo que la web). */
class GastosRepository(private val firestore: FirebaseFirestore) {

    private fun gastosOf(uid: String): CollectionReference =
        firestore.collection("users").document(uid).collection("gastos")

    /**
     * Gastos del [period] en tiempo real: emite la lista cada vez que cambia algo,
     * también los cambios hechos desde la web o sin conexión (caché local).
     * Deja de escuchar Firestore en cuanto nadie recoge el Flow.
     */
    fun watch(uid: String, period: Period): Flow<List<Gasto>> = callbackFlow {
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

    /*
     * Escrituras: igual que web/js/db.js. Devuelven la Task sin esperarla: Firestore aplica el
     * cambio en la caché al momento (la lista se actualiza sola) y lo envía al servidor cuando
     * puede. La Task solo termina cuando el servidor lo acepta o lo rechaza.
     */

    /** Gasto nuevo con id generado por Firestore. */
    fun create(uid: String, input: GastoInput): Task<Void> =
        gastosOf(uid).document().set(
            input.toFields() + mapOf(
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )

    /** Cambia los campos del gasto; `createdAt` no se toca. */
    fun update(uid: String, id: String, input: GastoInput): Task<Void> =
        gastosOf(uid).document(id).update(input.toFields() + ("updatedAt" to FieldValue.serverTimestamp()))

    fun delete(uid: String, id: String): Task<Void> =
        gastosOf(uid).document(id).delete()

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
