package com.sergiocv.misgastos.data

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** [BudgetRepository] sobre Firestore: `users/{uid}/settings/budget` (mismo documento que la web). */
class FirestoreBudgetRepository(private val firestore: FirebaseFirestore) : BudgetRepository {

    private fun budgetOf(uid: String): DocumentReference =
        firestore.collection("users").document(uid).collection("settings").document("budget")

    /** Emite cada vez que cambia el documento, también desde la web. Si no existe, null. */
    override fun watch(uid: String): Flow<Long?> = callbackFlow {
        val registration = budgetOf(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                // data es null si el documento no existe: "sin presupuesto".
                trySend(budgetFromFields(snapshot.data))
            }
        }
        awaitClose { registration.remove() }
    }

    /** Crea o sustituye el documento entero (set sin merge: solo quedan estos dos campos). */
    override suspend fun save(uid: String, monthlyCents: Long) {
        budgetOf(uid).set(
            mapOf(
                "monthlyCents" to monthlyCents,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override suspend fun clear(uid: String) {
        budgetOf(uid).delete().await()
    }
}
