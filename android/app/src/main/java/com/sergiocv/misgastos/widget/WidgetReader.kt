package com.sergiocv.misgastos.widget

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.sergiocv.misgastos.model.Period
import com.sergiocv.misgastos.model.ViewMode
import com.sergiocv.misgastos.model.toIso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

private const val TAG = "WidgetReader"

/** Cuánto se espera a Firestore antes de rendirse y enseñar "—". */
private const val READ_TIMEOUT_MS = 10_000L

/**
 * Lectura PUNTUAL (no una escucha) de los gastos del mes de [today] del usuario [uid], con el
 * mismo rango por `date` que la app. Sin conexión, Firestore contesta con su caché.
 * Devuelve null si falla o tarda más de 10 s: el widget enseña "—", nunca un 0 inventado.
 */
suspend fun readMonth(firestore: FirebaseFirestore, uid: String, today: LocalDate): MonthRead? {
    val period = Period.of(ViewMode.MONTH, today)
    return try {
        withTimeoutOrNull(READ_TIMEOUT_MS) {
            val snapshot = firestore.collection("users").document(uid).collection("gastos")
                .whereGreaterThanOrEqualTo("date", period.start.toIso())
                .whereLessThan("date", period.endExclusive.toIso())
                .get()
                .await()
            MonthRead(
                documents = snapshot.documents.mapNotNull { it.data },
                fromCache = snapshot.metadata.isFromCache,
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Reading the month for the widget failed", e)
        null
    }
}
