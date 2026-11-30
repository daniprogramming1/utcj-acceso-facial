package edu.utcj.acceso.data.remote

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import edu.utcj.acceso.data.auth.AccountRepository
import edu.utcj.acceso.domain.model.AccessResult
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** Una entrada (o intento) del alumno, tal como la registró la caseta. */
data class HistoryEntry(
    val id: String,
    val datetimeMs: Long,
    val casetaName: String,
    val result: AccessResult,
    /** Motivo del rechazo; solo lo ve el propio alumno. */
    val reason: String?
)

sealed interface HistoryResult {
    data class Loaded(val entries: List<HistoryEntry>) : HistoryResult
    /** Sin cuenta UTCJ o sin Firebase en esta versión. */
    data object Unavailable : HistoryResult
    data class Failed(val userMessage: String) : HistoryResult
}

/**
 * Historial de entradas del alumno, leído de la bitácora compartida (`access_events`).
 * Las reglas solo dejan leer los eventos cuya matrícula es la de la cuenta con sesión.
 */
@Singleton
class StudentHistory @Inject constructor(private val accounts: AccountRepository) {

    companion object {
        private const val TAG = "StudentHistory"
        const val LIMIT = 30L
        /** Eventos subidos antes de que llevaran el nombre de la caseta. */
        private const val DEFAULT_CASETA = "Caseta"
    }

    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    suspend fun recent(matricula: String): HistoryResult {
        if (!accounts.isEnabled || accounts.current() == null) return HistoryResult.Unavailable
        return try {
            val docs = db.collection(FirestoreDataSource.COLLECTION_ACCESS_EVENTS)
                .whereEqualTo("matricula", matricula)
                .orderBy("datetimeMs", Query.Direction.DESCENDING)
                .limit(LIMIT)
                .get().await().documents
            val entries = docs.mapNotNull { d ->
                val ms = d.getLong("datetimeMs") ?: return@mapNotNull null
                val result = runCatching { AccessResult.valueOf(d.getString("result").orEmpty()) }.getOrNull()
                    ?: return@mapNotNull null
                HistoryEntry(
                    id = d.id,
                    datetimeMs = ms,
                    casetaName = d.getString("casetaNombre")?.takeIf { it.isNotBlank() } ?: DEFAULT_CASETA,
                    result = result,
                    reason = d.getString("reason")?.takeIf { it.isNotBlank() }
                )
            }
            HistoryResult.Loaded(entries)
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "No se pudo leer el historial (${e.code})", e)
            HistoryResult.Failed(
                if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) "Sin conexión. Tu historial aparece cuando vuelvas a tener señal."
                else "No pudimos cargar tu historial. Intenta más tarde."
            )
        }
    }

}
