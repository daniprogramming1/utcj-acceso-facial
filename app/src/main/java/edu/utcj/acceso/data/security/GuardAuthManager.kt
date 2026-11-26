package edu.utcj.acceso.data.security

import javax.inject.Inject
import javax.inject.Singleton

/** Guardia que ya inició sesión en este teléfono al menos una vez (con internet). */
data class KnownGuard(val uid: String, val name: String, val email: String)

/**
 * PIN local por guardia: después del primer inicio de sesión con su cuenta (que necesita internet),
 * cada guardia abre la caseta con su PIN aunque no haya señal, y varios guardias pueden turnarse.
 *
 * El PIN se guarda como hash PBKDF2 con sal propia, nunca en texto. Tras [MAX_ATTEMPTS] fallos el
 * PIN de ese guardia se bloquea [LOCKOUT_MS].
 */
@Singleton
class GuardAuthManager @Inject constructor(
    private val securePrefs: KeyValueStore
) {
    /** Reloj inyectable para pruebas de bloqueo. */
    internal var clock: () -> Long = { System.currentTimeMillis() }

    companion object {
        private const val KEY_GUARDS = "guard_known_list"
        private const val PREFIX_HASH = "guard_pin_hash_"
        private const val PREFIX_SALT = "guard_pin_salt_"
        private const val PREFIX_FAILS = "guard_pin_fails_"
        private const val PREFIX_LOCK = "guard_pin_lock_"
        const val MIN_PIN_LENGTH = 6
        const val MAX_ATTEMPTS = 5
        const val LOCKOUT_MS = 5 * 60 * 1000L

        /** Claves de la contraseña única anterior (v1.x–v2), que se borran al actualizar. */
        val LEGACY_KEYS = listOf(
            "guard_password_hash", "guard_password_salt", "guard_fail_count",
            "guard_lock_until_ms", "guard_password_setup_done", "guard_display_name"
        )
        private const val FIELD_SEP = '\u001F'
        private const val RECORD_SEP = '\u001E'
    }

    // ---------- Guardias conocidos ----------

    fun knownGuards(): List<KnownGuard> = securePrefs.getString(KEY_GUARDS).orEmpty()
        .split(RECORD_SEP)
        .mapNotNull { record ->
            val f = record.split(FIELD_SEP)
            if (f.size == 3 && f[0].isNotBlank()) KnownGuard(f[0], f[1], f[2]) else null
        }

    fun guard(uid: String): KnownGuard? = knownGuards().firstOrNull { it.uid == uid }

    fun hasPin(uid: String): Boolean = securePrefs.getString(PREFIX_HASH + uid) != null

    private fun saveGuards(list: List<KnownGuard>) = securePrefs.putString(
        KEY_GUARDS,
        list.joinToString(RECORD_SEP.toString()) { g ->
            listOf(g.uid, clean(g.name), clean(g.email)).joinToString(FIELD_SEP.toString())
        }
    )

    private fun clean(s: String) = s.filterNot { it == FIELD_SEP || it == RECORD_SEP }.trim()

    // ---------- PIN ----------

    /** Crea o reemplaza el PIN de [guard] y lo agrega a los guardias conocidos. */
    fun setPin(guard: KnownGuard, pin: CharArray): AuthOutcome {
        if (pin.size < MIN_PIN_LENGTH || !pin.all(Char::isDigit)) {
            pin.fill('\u0000')
            return AuthOutcome.Error("El PIN debe tener al menos $MIN_PIN_LENGTH números")
        }
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hash(pin, salt)
        pin.fill('\u0000')
        securePrefs.putString(PREFIX_SALT + guard.uid, PasswordHasher.toHex(salt))
        securePrefs.putString(PREFIX_HASH + guard.uid, PasswordHasher.toHex(hash))
        resetFails(guard.uid)
        saveGuards(knownGuards().filterNot { it.uid == guard.uid } + guard)
        return AuthOutcome.Success(guard.name)
    }

    fun verifyPin(uid: String, pin: CharArray): AuthOutcome {
        if (isLockedOut(uid)) {
            pin.fill('\u0000')
            return AuthOutcome.Locked(lockRemainingMs(uid))
        }
        val guard = guard(uid)
        val saltHex = securePrefs.getString(PREFIX_SALT + uid)
        val hashHex = securePrefs.getString(PREFIX_HASH + uid)
        if (guard == null || saltHex == null || hashHex == null) {
            pin.fill('\u0000')
            return AuthOutcome.Error("Este guardia aún no tiene PIN en este teléfono. Inicia sesión con su cuenta.")
        }
        val ok = PasswordHasher.verify(pin, PasswordHasher.fromHex(saltHex), PasswordHasher.fromHex(hashHex))
        pin.fill('\u0000')
        if (ok) {
            resetFails(uid)
            return AuthOutcome.Success(guard.name)
        }
        val fails = securePrefs.getInt(PREFIX_FAILS + uid, 0) + 1
        return if (fails >= MAX_ATTEMPTS) {
            securePrefs.putLong(PREFIX_LOCK + uid, clock() + LOCKOUT_MS)
            securePrefs.putInt(PREFIX_FAILS + uid, 0)
            AuthOutcome.Locked(LOCKOUT_MS)
        } else {
            securePrefs.putInt(PREFIX_FAILS + uid, fails)
            AuthOutcome.Error("PIN incorrecto. Te quedan ${MAX_ATTEMPTS - fails} intentos.")
        }
    }

    fun changePin(uid: String, current: CharArray, newPin: CharArray): AuthOutcome {
        val verify = verifyPin(uid, current)
        if (verify !is AuthOutcome.Success) {
            newPin.fill('\u0000')
            return verify
        }
        val guard = guard(uid) ?: return AuthOutcome.Error("Guardia desconocido")
        return setPin(guard, newPin)
    }

    fun isLockedOut(uid: String): Boolean = clock() < securePrefs.getLong(PREFIX_LOCK + uid, 0L)

    fun lockRemainingMs(uid: String): Long =
        (securePrefs.getLong(PREFIX_LOCK + uid, 0L) - clock()).coerceAtLeast(0L)

    private fun resetFails(uid: String) {
        securePrefs.putInt(PREFIX_FAILS + uid, 0)
        securePrefs.putLong(PREFIX_LOCK + uid, 0L)
    }

    /** Borra todos los guardias y PIN (restablecer el dispositivo) y las claves antiguas. */
    fun clearAll() {
        knownGuards().forEach { g ->
            listOf(PREFIX_HASH, PREFIX_SALT, PREFIX_FAILS, PREFIX_LOCK).forEach { securePrefs.remove(it + g.uid) }
        }
        securePrefs.remove(KEY_GUARDS)
        purgeLegacy()
    }

    /** Quita la contraseña única de versiones anteriores (ya no se usa). */
    fun purgeLegacy() = LEGACY_KEYS.forEach(securePrefs::remove)
}

sealed class AuthOutcome {
    data class Success(val displayName: String) : AuthOutcome()
    data class Error(val message: String) : AuthOutcome()
    data class Locked(val remainingMs: Long) : AuthOutcome()
}
