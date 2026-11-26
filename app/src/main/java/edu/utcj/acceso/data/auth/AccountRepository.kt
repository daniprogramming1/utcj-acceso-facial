package edu.utcj.acceso.data.auth

import android.app.Activity
import android.content.Context
import com.google.firebase.FirebaseApp
import dagger.hilt.android.qualifiers.ApplicationContext
import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import edu.utcj.acceso.BuildConfig
import edu.utcj.acceso.brand.BrandConfig
import edu.utcj.acceso.domain.validation.InstitutionalEmail
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** Cuenta con sesión iniciada (alumno con Microsoft, guardia con Microsoft o correo y contraseña). */
data class Account(val uid: String, val email: String, val displayName: String)

/** Resultado de un intento de inicio de sesión. */
sealed interface SignInOutcome {
    data object Success : SignInOutcome
    data object Cancelled : SignInOutcome
    data class Failed(val userMessage: String) : SignInOutcome
}

/** ¿Puede esta cuenta usar el perfil de guardia? */
sealed interface GuardEligibility {
    data class Active(val name: String) : GuardEligibility
    data object NotGuard : GuardEligibility
    data object Inactive : GuardEligibility
    data class Unknown(val userMessage: String) : GuardEligibility
}

/**
 * Inicio de sesión con Firebase Auth para todos los perfiles:
 * - Alumnos y personal UTCJ: proveedor `microsoft.com` (tenant en [BrandConfig.MICROSOFT_TENANT]).
 * - Personal de seguridad externo: correo y contraseña. Las cuentas las crea un administrador en
 *   Firebase Console; la app no permite registrarse.
 * Quién puede ser alumno o guardia lo deciden los datos de Firestore (`cuentas_prueba`, `guardias`),
 * que solo se editan desde la consola.
 */
@Singleton
class AccountRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        private const val TAG = "AccountRepository"
        const val COLLECTION_GUARDS = "guardias"
        const val COLLECTION_TEST_ACCOUNTS = "cuentas_prueba"
    }

    /** Firebase configurado (google-services.json) e inicializado en este proceso. */
    val isEnabled: Boolean get() = BuildConfig.FIREBASE_ENABLED && FirebaseApp.getApps(context).isNotEmpty()

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    fun current(): Account? = if (isEnabled) auth.currentUser?.toAccount() else null

    fun observe(): Flow<Account?> {
        if (!isEnabled) return flowOf(null)
        return callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.toAccount()) }
            auth.addAuthStateListener(listener)
            awaitClose { auth.removeAuthStateListener(listener) }
        }
    }

    private fun FirebaseUser.toAccount(): Account? {
        val mail = InstitutionalEmail.normalize(email) ?: return null
        return Account(uid, mail, displayName?.takeIf { it.isNotBlank() } ?: mail.substringBefore('@'))
    }

    // ---------- Iniciar sesión ----------

    suspend fun signInWithMicrosoft(activity: Activity): SignInOutcome {
        if (!isEnabled) return SignInOutcome.Failed("Esta versión de la app no está conectada a la UTCJ.")
        val provider = OAuthProvider.newBuilder("microsoft.com")
            .addCustomParameters(mapOf("tenant" to BrandConfig.MICROSOFT_TENANT, "prompt" to "select_account"))
            .setScopes(listOf("openid", "email", "profile"))
            .build()
        return attempt {
            val pending = auth.pendingAuthResult
            if (pending != null) pending.await() else auth.startActivityForSignInWithProvider(activity, provider).await()
        }
    }

    suspend fun signInWithEmail(email: String, password: String): SignInOutcome {
        if (!isEnabled) return SignInOutcome.Failed("Esta versión de la app no está conectada a la UTCJ.")
        val mail = InstitutionalEmail.normalize(email)
            ?: return SignInOutcome.Failed("Escribe un correo válido.")
        if (password.isBlank()) return SignInOutcome.Failed("Escribe tu contraseña.")
        return attempt { auth.signInWithEmailAndPassword(mail, password).await() }
    }

    /** Envía el correo para restablecer la contraseña. No revela si la cuenta existe. */
    suspend fun sendPasswordReset(email: String): String {
        val mail = InstitutionalEmail.normalize(email) ?: return "Escribe el correo de tu cuenta."
        return try {
            auth.sendPasswordResetEmail(mail).await()
            "Si ese correo tiene cuenta, te llegará un enlace para crear otra contraseña."
        } catch (e: FirebaseNetworkException) {
            "Sin conexión. Intenta de nuevo cuando tengas señal."
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo enviar el correo de restablecimiento", e)
            "Si ese correo tiene cuenta, te llegará un enlace para crear otra contraseña."
        }
    }

    fun signOut() {
        if (isEnabled) auth.signOut()
    }

    private suspend fun attempt(block: suspend () -> Unit): SignInOutcome = try {
        block()
        if (current() != null) SignInOutcome.Success
        else SignInOutcome.Failed("La cuenta no compartió su correo. Usa tu cuenta institucional.")
    } catch (e: FirebaseAuthException) {
        when (e.errorCode) {
            "ERROR_WEB_CONTEXT_CANCELED" -> SignInOutcome.Cancelled
            else -> {
                Log.w(TAG, "Inicio de sesión rechazado (${e.errorCode})", e)
                SignInOutcome.Failed(messageFor(e.errorCode))
            }
        }
    } catch (e: FirebaseNetworkException) {
        SignInOutcome.Failed("Sin conexión. La primera vez necesitas internet para iniciar sesión.")
    } catch (e: Exception) {
        Log.w(TAG, "Fallo inesperado al iniciar sesión", e)
        SignInOutcome.Failed("No pudimos iniciar sesión. Intenta de nuevo en un momento.")
    }

    private fun messageFor(code: String): String = when (code) {
        "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_EMAIL" ->
            "Correo o contraseña incorrectos."
        "ERROR_USER_DISABLED" -> "Esta cuenta está desactivada. Habla con el administrador."
        "ERROR_TOO_MANY_REQUESTS" -> "Demasiados intentos. Espera unos minutos y vuelve a intentar."
        "ERROR_OPERATION_NOT_ALLOWED" -> "Este tipo de inicio de sesión aún no está activo. Avísale al administrador."
        else -> "No pudimos iniciar sesión. Intenta de nuevo en un momento."
    }

    // ---------- ¿Qué perfil puede usar? ----------

    /**
     * Matrícula del alumno dueño de la cuenta: sale del correo `al…@utcj.edu.mx` o, para pruebas y
     * excepciones, de `cuentas_prueba/{correo}`. `null` = no es cuenta de alumno.
     */
    suspend fun studentMatricula(account: Account): String? {
        InstitutionalEmail.matriculaFrom(account.email)?.let { return it }
        return try {
            db.collection(COLLECTION_TEST_ACCOUNTS).document(account.email).get().await()
                .getString("matricula")?.trim()?.ifBlank { null }
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "No se pudo leer cuentas_prueba (${e.code})", e)
            null
        }
    }

    /** Lee `guardias/{correo}`: solo los guardias dados de alta y activos pueden usar la caseta. */
    suspend fun guardEligibility(account: Account): GuardEligibility = try {
        val doc = db.collection(COLLECTION_GUARDS).document(account.email).get().await()
        when {
            !doc.exists() -> GuardEligibility.NotGuard
            doc.getBoolean("activa") != true -> GuardEligibility.Inactive
            else -> GuardEligibility.Active(doc.getString("nombre")?.takeIf { it.isNotBlank() } ?: account.displayName)
        }
    } catch (e: FirebaseFirestoreException) {
        Log.w(TAG, "No se pudo leer guardias (${e.code})", e)
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) GuardEligibility.NotGuard
        else GuardEligibility.Unknown("Sin conexión. Necesitas internet para confirmar tu alta como guardia.")
    }
}
