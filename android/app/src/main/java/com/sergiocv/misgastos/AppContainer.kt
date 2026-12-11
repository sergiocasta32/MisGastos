package com.sergiocv.misgastos

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.sergiocv.misgastos.data.AuthRepository
import com.sergiocv.misgastos.data.BudgetRepository
import com.sergiocv.misgastos.data.CategoriesRepository
import com.sergiocv.misgastos.data.FirestoreBudgetRepository
import com.sergiocv.misgastos.data.FirestoreCategoriesRepository
import com.sergiocv.misgastos.data.FirestoreGastosRepository
import com.sergiocv.misgastos.data.GastosRepository
import com.sergiocv.misgastos.data.ThemeRepository
import com.sergiocv.misgastos.data.settingsDataStore
import com.sergiocv.misgastos.widget.GlanceWidgetUpdater
import com.sergiocv.misgastos.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Inyección de dependencias manual: el único sitio que crea los objetos "caros"
 * (Firebase, repositorios) y se los pasa a quien los necesite.
 * Cada tarea siguiente añade aquí su repositorio.
 *
 * @param context el de la Application (vive tanto como la app; nunca el de una Activity).
 */
class AppContainer(context: Context) {
    val auth: FirebaseAuth = Firebase.auth
    val firestore: FirebaseFirestore = Firebase.firestore

    val authRepository = AuthRepository(
        auth = auth,
        // Lo genera el plugin google-services a partir de google-services.json.
        webClientId = context.getString(R.string.default_web_client_id),
    )

    // Tipo de la interfaz: quien lo use no sabe (ni le importa) que detrás está Firestore.
    val gastosRepository: GastosRepository = FirestoreGastosRepository(firestore)

    val budgetRepository: BudgetRepository = FirestoreBudgetRepository(firestore)

    val categoriesRepository: CategoriesRepository = FirestoreCategoriesRepository(firestore)

    val themeRepository = ThemeRepository(context.settingsDataStore)

    /**
     * Corrutinas que viven tanto como la app (no como una pantalla): actualizar el widget y vigilar
     * la sesión. SupervisorJob: si una falla, las demás siguen.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val widgetUpdater: WidgetUpdater = GlanceWidgetUpdater(
        context = context,
        scope = appScope,
        firestore = firestore,
        session = authRepository,
    )
}
