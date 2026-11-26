package edu.utcj.acceso.data.device

import edu.utcj.acceso.data.security.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Perfil del teléfono. Se elige una vez y no se cambia (solo «Restablecer este dispositivo»). */
enum class DeviceRole(val labelEs: String) {
    STUDENT("alumno"),
    GUARD("guardia")
}

/**
 * Identidad del dispositivo, guardada en las preferencias cifradas:
 * - [role]: perfil fijo (alumno o guardia).
 * - [casetaId]: ID propio de la caseta (solo teléfonos de guardia). Es el ID del documento
 *   `casetas/{casetaId}` que el administrador activa en Firebase.
 */
@Singleton
class DeviceStore @Inject constructor(
    private val prefs: KeyValueStore
) {
    private val _role = MutableStateFlow(readRole())
    val role: StateFlow<DeviceRole?> = _role.asStateFlow()

    private fun readRole(): DeviceRole? =
        prefs.getString(KEY_ROLE)?.let { saved -> DeviceRole.entries.firstOrNull { it.name == saved } }

    /** Fija el perfil. Si ya hay uno, no lo cambia: devuelve el que ya estaba. */
    fun lockRole(role: DeviceRole): DeviceRole {
        _role.value?.let { return it }
        prefs.putString(KEY_ROLE, role.name)
        _role.value = role
        return role
    }

    /** ID estable de la caseta; se crea la primera vez que se pide. */
    fun casetaId(): String = prefs.getString(KEY_CASETA_ID) ?: UUID.randomUUID().toString().also {
        prefs.putString(KEY_CASETA_ID, it)
    }

    fun casetaName(): String? = prefs.getString(KEY_CASETA_NAME)

    fun setCasetaName(name: String) = prefs.putString(KEY_CASETA_NAME, name.trim())

    /** Borra el perfil y la identidad de la caseta (parte de «Restablecer este dispositivo»). */
    fun clear() {
        listOf(KEY_ROLE, KEY_CASETA_ID, KEY_CASETA_NAME).forEach(prefs::remove)
        _role.value = null
    }

    private companion object {
        const val KEY_ROLE = "device_role"
        const val KEY_CASETA_ID = "caseta_id"
        const val KEY_CASETA_NAME = "caseta_name"
    }
}
