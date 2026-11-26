package edu.utcj.acceso.data.remote

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.qualifiers.ApplicationContext
import edu.utcj.acceso.BuildConfig
import edu.utcj.acceso.brand.BrandConfig
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.domain.validation.InstitutionalEmail
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** Lo que dice la nube del pase del alumno. */
sealed interface CloudPass {
    /** La caseta todavía no lo aprueba (no hay documento, o está pendiente). */
    data object NotYet : CloudPass
    data class Decided(
        val status: StudentStatus,
        val approvedByGuard: String?,
        val approvedAtMs: Long?,
        /** La llave aprobada es la de este teléfono. `false` = lo aprobaron con otro teléfono. */
        val keyMatches: Boolean
    ) : CloudPass
    /** Sus datos se borraron (lápida). */
    data object Deleted : CloudPass
}

sealed interface StudentCloudState {
    /** Sin `google-services.json`: la tarjeta no se muestra. */
    data object Disabled : StudentCloudState
    data object SignedOut : StudentCloudState
    data object Working : StudentCloudState
    /** Entró con una cuenta que no es `al…@utcj.edu.mx` ni está en `cuentas_prueba`. */
    data class NotStudentAccount(val email: String) : StudentCloudState
    /** La cuenta es de otra matrícula que la del pase de este teléfono. */
    data class OtherMatricula(val email: String, val accountMatricula: String) : StudentCloudState
    data class Linked(val email: String, val pass: CloudPass) : StudentCloudState
    data class Failed(val userMessage: String) : StudentCloudState
}

/** Resultado de tocar «Entrar con Microsoft». */
sealed interface SignInOutcome {
    data object Success : SignInOutcome
    data object Cancelled : SignInOutcome
    data class Failed(val userMessage: String) : SignInOutcome
}

/**
 * Cuenta institucional del alumno (Microsoft) y su estatus en Firestore, solo lectura.
 *
 * Usa una instancia de Firebase aparte («alumno»): así, en un teléfono que también es caseta,
 * entrar como alumno no reemplaza la sesión anónima de la caseta.
 * Las reglas dejan leer `students/{matrícula}` solo si el correo de la cuenta es `al{matrícula}@…`
 * o si `cuentas_prueba/{correo}` lo liga a esa matrícula.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class StudentCloudAccount @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "StudentCloudAccount"
        private const val FIREBASE_APP_NAME = "alumno"
        private const val PROVIDER_ID = "microsoft.com"
        const val COLLECTION_TEST_ACCOUNTS = "cuentas_prueba"
    }

    val isEnabled: Boolean get() = BuildConfig.FIREBASE_ENABLED

    private val app: FirebaseApp by lazy {
        FirebaseApp.getApps(context).firstOrNull { it.name == FIREBASE_APP_NAME }
            ?: FirebaseApp.initializeApp(context, FirebaseApp.getInstance().options, FIREBASE_APP_NAME)
    }
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance(app) }
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance(app) }

    /**
     * Estado de la cuenta para el pase de [localMatricula] en este teléfono.
     * [localPublicKey] = llave pública de este teléfono (Base64) para saber si lo aprobado es este pase.
     */
    fun state(localMatricula: String, localPublicKey: String?): Flow<StudentCloudState> {
        if (!isEnabled) return flowOf(StudentCloudState.Disabled)
        return currentUser().flatMapLatest { user ->
            if (user == null) flowOf(StudentCloudState.SignedOut) else linkedState(user, localMatricula, localPublicKey)
        }
    }

    suspend fun signIn(activity: Activity): SignInOutcome {
        if (!isEnabled) return SignInOutcome.Failed("Firebase no está configurado en esta versión de la app.")
        val provider = OAuthProvider.newBuilder(PROVIDER_ID)
            .addCustomParameters(mapOf("tenant" to BrandConfig.MICROSOFT_TENANT, "prompt" to "select_account"))
            .setScopes(listOf("openid", "email", "profile"))
            .build()
        return try {
            val pending = auth.pendingAuthResult
            if (pending != null) pending.await() else auth.startActivityForSignInWithProvider(activity, provider).await()
            SignInOutcome.Success
        } catch (e: FirebaseAuthException) {
            if (e.errorCode == "ERROR_WEB_CONTEXT_CANCELED") {
                SignInOutcome.Cancelled
            } else {
                Log.w(TAG, "Fallo al entrar con Microsoft (${e.errorCode})", e)
                SignInOutcome.Failed(signInMessage(e))
            }
        } catch (e: FirebaseNetworkException) {
            SignInOutcome.Failed("Sin conexión. Tu pase sigue funcionando; conecta tu cuenta cuando tengas señal.")
        } catch (e: Exception) {
            Log.w(TAG, "Fallo inesperado al entrar con Microsoft", e)
            SignInOutcome.Failed("No pudimos abrir el inicio de sesión de Microsoft. Intenta de nuevo.")
        }
    }

    fun signOut() {
        if (isEnabled) auth.signOut()
    }

    private fun currentUser(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    private fun linkedState(user: FirebaseUser, localMatricula: String, localPublicKey: String?): Flow<StudentCloudState> = flow {
        val email = InstitutionalEmail.normalize(user.email)
        if (email == null) {
            emit(StudentCloudState.Failed("Tu cuenta de Microsoft no compartió su correo. Entra con tu cuenta UTCJ."))
            return@flow
        }
        val accountMatricula = InstitutionalEmail.matriculaFrom(email) ?: testAccountMatricula(email)
        when {
            accountMatricula == null -> emit(StudentCloudState.NotStudentAccount(email))
            !accountMatricula.equals(localMatricula, ignoreCase = true) ->
                emit(StudentCloudState.OtherMatricula(email, accountMatricula))
            else -> observePass(accountMatricula, localPublicKey).collect { emit(StudentCloudState.Linked(email, it)) }
        }
    }.onStart { emit(StudentCloudState.Working) }
        .catch { e ->
            Log.w(TAG, "No se pudo leer el estatus en la nube", e)
            emit(StudentCloudState.Failed(readMessage(e)))
        }

    /** Cuentas de prueba (o excepciones) ligadas a mano desde la consola: `cuentas_prueba/{correo}`. */
    private suspend fun testAccountMatricula(email: String): String? =
        db.collection(COLLECTION_TEST_ACCOUNTS).document(email).get().await().getString("matricula")?.trim()?.ifBlank { null }

    private fun observePass(matricula: String, localPublicKey: String?): Flow<CloudPass> = callbackFlow {
        val registration = db.collection(FirestoreDataSource.COLLECTION_STUDENTS).document(matricula)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                trySend(toPass(snapshot.id, snapshot.data, localPublicKey))
            }
        awaitClose { registration.remove() }
    }

    private fun toPass(docId: String, data: Map<String, Any?>?, localPublicKey: String?): CloudPass {
        val remote = data?.let { StudentRemoteMapper.fromMap(docId, it) } ?: return CloudPass.NotYet
        if (remote.deleted) return CloudPass.Deleted
        if (remote.status == StudentStatus.PENDING) return CloudPass.NotYet
        return CloudPass.Decided(
            status = remote.status,
            approvedByGuard = remote.approvedByGuard,
            approvedAtMs = remote.approvedAtMs,
            keyMatches = remote.publicKey != null && remote.publicKey == localPublicKey
        )
    }

    private fun signInMessage(e: FirebaseAuthException): String = when (e.errorCode) {
        "ERROR_OPERATION_NOT_ALLOWED" -> "El inicio con Microsoft aún no está activo. Avísale a la caseta o a soporte."
        "ERROR_USER_DISABLED" -> "Esta cuenta está desactivada. Acude a Servicios Escolares."
        "ERROR_INVALID_CREDENTIAL" -> "Microsoft no aceptó el inicio de sesión. Revisa que sea tu cuenta UTCJ e intenta de nuevo."
        else -> "No pudimos entrar con Microsoft. Intenta de nuevo en un momento."
    }

    private fun readMessage(e: Throwable): String = when {
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Esta cuenta no puede ver tu pase. Entra con tu cuenta ${BrandConfig.STUDENT_EMAIL_PREFIX}+matrícula@${BrandConfig.STUDENT_EMAIL_DOMAIN}."
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Sin conexión. Tu pase sigue funcionando; aquí verás tu estatus al volver la señal."
        else -> "No pudimos revisar tu estatus. Intenta de nuevo en un momento."
    }
}
