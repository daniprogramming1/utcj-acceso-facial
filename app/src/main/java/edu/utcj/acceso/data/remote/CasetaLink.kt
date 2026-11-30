package edu.utcj.acceso.data.remote

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import edu.utcj.acceso.BuildConfig
import edu.utcj.acceso.data.auth.AccountRepository
import edu.utcj.acceso.data.auth.GuardEligibility
import edu.utcj.acceso.data.device.DeviceRole
import edu.utcj.acceso.data.device.DeviceStore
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

/** Quién firma lo que la caseta sube: la caseta (`casetas/{casetaId}`) y la cuenta con sesión. */
data class CasetaStamp(
    val casetaId: String,
    val uploaderUid: String,
    /** Nombre visible de la caseta; va en cada evento para el historial del alumno. */
    val casetaName: String? = null
)

/** En qué punto está este dispositivo dentro de la red de casetas. */
sealed interface CasetaLinkState {
    /** Sin `google-services.json`: la caseta trabaja sola. */
    data object Disabled : CasetaLinkState
    /** Teléfono de alumno: nunca se conecta como caseta. */
    data object NotCaseta : CasetaLinkState
    data object Connecting : CasetaLinkState
    /** Nadie ha iniciado sesión con su cuenta en este teléfono (turnos solo con PIN). */
    data object NeedsAccount : CasetaLinkState
    /** La cuenta con sesión no está dada de alta como guardia, o está desactivada. */
    data object GuardInactive : CasetaLinkState
    /** Falta que el administrador active `casetas/{casetaId}`. */
    data class Pending(val casetaId: String, val casetaName: String) : CasetaLinkState
    data class Linked(val casetaId: String, val casetaName: String, val uploaderUid: String) : CasetaLinkState
    data class Failed(val casetaId: String?, val userMessage: String) : CasetaLinkState
}

/**
 * Alta de la caseta en Firebase. Para leer y escribir hacen falta tres cosas, que también exigen
 * las reglas de Firestore: el teléfono es de guardia, la cuenta con sesión está en `guardias/{correo}`
 * con `activa: true`, y `casetas/{casetaId}` tiene `activa: true`. Si el documento de la caseta no
 * existe, se crea desactivado con su nombre para que el administrador solo tenga que activarlo.
 */
@Singleton
class CasetaLink @Inject constructor(
    private val device: DeviceStore,
    private val accounts: AccountRepository
) {
    companion object {
        private const val TAG = "CasetaLink"
        const val COLLECTION_CASETAS = "casetas"
        const val FIELD_NOMBRE = "nombre"
        const val FIELD_ACTIVA = "activa"
        const val DEFAULT_CASETA_NAME = "Caseta sin nombre"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val _state = MutableStateFlow(baseState() ?: CasetaLinkState.Connecting)
    val state: StateFlow<CasetaLinkState> = _state.asStateFlow()

    /** Firma para subir datos, solo si la caseta está activa. */
    val linkedStamp: CasetaStamp?
        get() = (_state.value as? CasetaLinkState.Linked)?.let { CasetaStamp(it.casetaId, it.uploaderUid, it.casetaName) }

    private fun baseState(): CasetaLinkState? = when {
        !BuildConfig.FIREBASE_ENABLED -> CasetaLinkState.Disabled
        device.role.value != DeviceRole.GUARD -> CasetaLinkState.NotCaseta
        else -> null
    }

    fun refreshInBackground() {
        scope.launch { refresh() }
    }

    suspend fun refresh(): CasetaLinkState = mutex.withLock {
        baseState()?.let { _state.value = it; return it }
        val account = accounts.current()
        if (account == null) {
            _state.value = CasetaLinkState.NeedsAccount
            return CasetaLinkState.NeedsAccount
        }
        if (_state.value !is CasetaLinkState.Linked && _state.value !is CasetaLinkState.Pending) {
            _state.value = CasetaLinkState.Connecting
        }
        val casetaId = device.casetaId()
        val next = try {
            when (val guard = accounts.guardEligibility(account)) {
                is GuardEligibility.Active -> readCaseta(casetaId, account.uid, account.email)
                GuardEligibility.NotGuard, GuardEligibility.Inactive -> CasetaLinkState.GuardInactive
                is GuardEligibility.Unknown -> CasetaLinkState.Failed(casetaId, guard.userMessage)
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo revisar la caseta $casetaId", e)
            CasetaLinkState.Failed(casetaId, userMessageFor(e))
        }
        _state.value = next
        next
    }

    /** Lee el alta de la caseta; si no existe, la crea desactivada. Sin red usa la copia local. */
    private suspend fun readCaseta(casetaId: String, uid: String, email: String): CasetaLinkState {
        val ref = FirebaseFirestore.getInstance().collection(COLLECTION_CASETAS).document(casetaId)
        val doc = try {
            ref.get(Source.SERVER).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.UNAVAILABLE) throw e
            ref.get(Source.CACHE).await()
        }
        val name = doc.getString(FIELD_NOMBRE)?.takeIf { it.isNotBlank() }
            ?: device.casetaName()
            ?: DEFAULT_CASETA_NAME
        if (!doc.exists()) {
            ref.set(
                mapOf(
                    FIELD_NOMBRE to name,
                    FIELD_ACTIVA to false,
                    "creadaPor" to email,
                    "creadaEn" to FieldValue.serverTimestamp()
                )
            ).await()
            return CasetaLinkState.Pending(casetaId, name)
        }
        return if (doc.getBoolean(FIELD_ACTIVA) == true) {
            CasetaLinkState.Linked(casetaId, name, uid)
        } else {
            CasetaLinkState.Pending(casetaId, name)
        }
    }

    /** Al restablecer el teléfono: desactiva su caseta hasta que el administrador la reactive. */
    suspend fun deactivate(): Boolean {
        if (!BuildConfig.FIREBASE_ENABLED || accounts.current() == null) return false
        return try {
            FirebaseFirestore.getInstance().collection(COLLECTION_CASETAS).document(device.casetaId())
                .update(FIELD_ACTIVA, false).await()
            true
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo desactivar la caseta", e)
            false
        }
    }

    private fun userMessageFor(e: Exception): String = when {
        e is FirebaseNetworkException ||
            (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE) ->
            "Sin conexión con la red de casetas. Seguimos trabajando sin internet y lo reintentamos solos."
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Firebase rechazó la consulta. Revisa que las reglas de firestore.rules estén publicadas."
        else -> "No pudimos conectar la caseta. Intenta de nuevo en un momento."
    }
}
