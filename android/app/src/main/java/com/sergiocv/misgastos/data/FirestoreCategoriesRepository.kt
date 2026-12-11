package com.sergiocv.misgastos.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.CategoryInput
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

/** [CategoriesRepository] sobre Firestore: `users/{uid}/categories/{id}` (mismo modelo que la web). */
class FirestoreCategoriesRepository(private val firestore: FirebaseFirestore) : CategoriesRepository {

    private fun categoriesOf(uid: String): CollectionReference =
        firestore.collection("users").document(uid).collection("categories")

    /** Emite cada vez que cambia alguna, también desde la web o sin conexión (caché local). */
    override fun watch(uid: String): Flow<List<Category>> = callbackFlow {
        val registration = categoriesOf(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                trySend(snapshot.documents.mapNotNull { it.toCategory() })
            }
        }
        awaitClose { registration.remove() }
    }

    /** document() sin id genera uno nuevo (20 caracteres, como exigen las reglas) sin escribir. */
    override fun newId(uid: String): String = categoriesOf(uid).document().id

    override suspend fun create(uid: String, id: String, input: CategoryInput) {
        categoriesOf(uid).document(id).set(
            input.toFields() + mapOf(
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override suspend fun update(uid: String, id: String, input: CategoryInput) {
        categoriesOf(uid).document(id)
            .update(input.toFields() + ("updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    override suspend fun delete(uid: String, id: String) {
        categoriesOf(uid).document(id).delete().await()
    }

    /** Mismo id y misma fecha de creación: vuelve a su sitio en la lista. */
    override suspend fun restore(uid: String, category: Category) {
        val createdMs = category.createdMs ?: 0L
        val createdAt: Any = if (createdMs > 0) Timestamp(Date(createdMs)) else FieldValue.serverTimestamp()
        val input = CategoryInput(category.label, category.icon, category.colorArgb)
        categoriesOf(uid).document(category.id).set(
            input.toFields() + mapOf(
                "createdAt" to createdAt,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    private fun DocumentSnapshot.toCategory(): Category? {
        val fields = data ?: return null
        // Una categoría recién creada aún no tiene la hora del servidor: ESTIMATE usa la del móvil.
        val createdAt = get("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) as? Timestamp
        return categoryFromFields(id, fields, createdAt?.toDate()?.time ?: 0L)
    }
}
