package edu.utcj.acceso.data.repository

import edu.utcj.acceso.data.remote.CasetaLink
import edu.utcj.acceso.data.security.AuthOutcome
import edu.utcj.acceso.data.security.GuardAuthManager
import edu.utcj.acceso.data.security.KnownGuard
import edu.utcj.acceso.domain.model.GuardSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Guardia en turno en esta caseta. Se abre con el PIN local del guardia (funciona sin internet);
 * la primera vez, después de iniciar sesión con su cuenta, el guardia crea su PIN.
 */
@Singleton
class AuthRepository @Inject constructor(
    private val guardAuth: GuardAuthManager,
    private val casetaLink: CasetaLink
) {
    private val _session = MutableStateFlow<GuardSession?>(null)
    val session: StateFlow<GuardSession?> = _session.asStateFlow()

    fun knownGuards(): List<KnownGuard> = guardAuth.knownGuards()

    fun hasPin(uid: String): Boolean = guardAuth.hasPin(uid)

    fun isLockedOut(uid: String): Boolean = guardAuth.isLockedOut(uid)

    fun lockRemainingMs(uid: String): Long = guardAuth.lockRemainingMs(uid)

    /** Primer turno de un guardia en este teléfono: crea su PIN y abre la sesión. */
    fun createPinAndStart(guard: KnownGuard, pin: CharArray): AuthOutcome {
        val result = guardAuth.setPin(guard, pin)
        if (result is AuthOutcome.Success) start(guard)
        return result
    }

    /** Abre el turno de un guardia conocido con su PIN (sin internet). */
    fun unlock(uid: String, pin: CharArray): AuthOutcome {
        val result = guardAuth.verifyPin(uid, pin)
        if (result is AuthOutcome.Success) guardAuth.guard(uid)?.let(::start)
        return result
    }

    private fun start(guard: KnownGuard) {
        _session.value = GuardSession(guard.uid, guard.name)
        // Cada turno revisa el alta de la caseta (p. ej. si el administrador la acaba de activar).
        casetaLink.refreshInBackground()
    }

    fun changePin(current: CharArray, newPin: CharArray): AuthOutcome {
        val uid = _session.value?.guardId ?: return AuthOutcome.Error("No hay un guardia en turno")
        return guardAuth.changePin(uid, current, newPin)
    }

    /** Confirmación con el PIN del guardia en turno (salir del kiosco, restablecer). */
    fun requireReauth(pin: CharArray): AuthOutcome {
        val uid = _session.value?.guardId ?: return AuthOutcome.Error("No hay un guardia en turno")
        return guardAuth.verifyPin(uid, pin)
    }

    fun logout() {
        _session.value = null
    }

    fun currentGuardName(): String = _session.value?.displayName ?: "Guardia UTCJ"

    fun currentGuardUid(): String? = _session.value?.guardId
}
