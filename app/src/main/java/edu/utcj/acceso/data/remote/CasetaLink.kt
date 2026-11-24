package edu.utcj.acceso.data.remote

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import edu.utcj.acceso.BuildConfig
import edu.utcj.acceso.data.security.GuardAuthManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** En qué punto está este dispositivo dentro de la red de casetas. */
sealed interface CasetaLinkState {
    /** Sin `google-services.json`: la caseta trabaja sola. */
    data object Disabled : CasetaLinkState
    /** Teléfono de alumno (no tiene contraseña de guardia): nunca se conecta. */
    data object NotCaseta : CasetaLinkState
    data object Connecting : CasetaLinkState
    /** Ya tiene identidad, pero falta darla de alta en `casetas/{uid}` desde Firebase Console. */
    data class Pending(val deviceUid: String) : CasetaLinkState
    data class Linked(val deviceUid: String, val casetaName: String) : CasetaLinkState
    data class Failed(val deviceUid: String?, val userMessage: String) : CasetaLinkState
}

/**
 * Identidad de la caseta en Firebase.
 *
 * Cada teléfono/tableta de caseta inicia sesión de forma **anónima** (sin contraseñas en la app)
 * y obtiene un UID estable. Las reglas de Firestore solo dejan leer y escribir a los UID que un
 * administrador dio de alta a mano en `casetas/{uid}` con `activa: true`. Así, aunque alguien
 * extraiga la configuración de la app, no puede aprobarse a sí mismo.
 */
@Singleton
class CasetaLink @Inject constructor(
    private val guardAuth: GuardAuthManager
) {
    companion object {
        private const val TAG = "CasetaLink"
        const val COLLECTION_CASETAS = "casetas"
        const val FIELD_NOMBRE = "nombre"
        const val FIELD_ACTIVA = "activa"
        private const val DEFAULT_CASETA_NAME = "Caseta sin nombre"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val _state = MutableStateFlow(baseState() ?: CasetaLinkState.Connecting)
    val state: StateFlow<CasetaLinkState> = _state.asStateFlow()

    /** UID si la caseta está dada de alta; `null` en cualquier otro caso. */
    val linkedUid: String? get() = (_state.value as? CasetaLinkState.Linked)?.deviceUid

    /** Estados que no necesitan red. `null` = hay que preguntarle a Firebase. */
    private fun baseState(): CasetaLinkState? = when {
        !BuildConfig.FIREBASE_ENABLED -> CasetaLinkState.Disabled
        !guardAuth.isPasswordSet() -> CasetaLinkState.NotCaseta
        else -> null
    }

    fun refreshInBackground() {
        scope.launch { refresh() }
    }

    suspend fun refresh(): CasetaLinkState = mutex.withLock {
        baseState()?.let { _state.value = it; return it }
        if (_state.value !is CasetaLinkState.Linked && _state.value !is CasetaLinkState.Pending) {
            _state.value = CasetaLinkState.Connecting
        }
        var uid: String? = null
        val next = try {
            val auth = FirebaseAuth.getInstance()
            uid = auth.currentUser?.uid ?: auth.signInAnonymously().await().user?.uid
            if (uid == null) {
                CasetaLinkState.Failed(null, "Firebase no devolvió una identidad para esta caseta. Intenta de nuevo.")
            } else {
                readEnrollment(uid)
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo conectar la caseta uid=$uid", e)
            CasetaLinkState.Failed(uid, userMessageFor(e))
        }
        _state.value = next
        next
    }

    /** Lee el alta en el servidor; sin red usa la copia local de Firestore. */
    private suspend fun readEnrollment(uid: String): CasetaLinkState {
        val ref = FirebaseFirestore.getInstance().collection(COLLECTION_CASETAS).document(uid)
        val doc = try {
            ref.get(Source.SERVER).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.UNAVAILABLE) throw e
            ref.get(Source.CACHE).await()
        }
        return if (doc.exists() && doc.getBoolean(FIELD_ACTIVA) == true) {
            CasetaLinkState.Linked(uid, doc.getString(FIELD_NOMBRE)?.takeIf { it.isNotBlank() } ?: DEFAULT_CASETA_NAME)
        } else {
            CasetaLinkState.Pending(uid)
        }
    }

    private fun userMessageFor(e: Exception): String = when {
        e is FirebaseNetworkException ||
            (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE) ->
            "Sin conexión con la red de casetas. Seguimos trabajando sin internet y lo reintentamos solos."
        e is FirebaseAuthException && e.errorCode == "ERROR_OPERATION_NOT_ALLOWED" ->
            "Falta activar el acceso anónimo en Firebase Console (Authentication → Método de acceso)."
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Firebase rechazó la consulta. Revisa que las reglas de firestore.rules estén publicadas."
        else -> "No pudimos conectar la caseta. Revisa la configuración de Firebase e intenta de nuevo."
    }
}
