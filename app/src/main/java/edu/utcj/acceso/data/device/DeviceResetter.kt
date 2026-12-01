package edu.utcj.acceso.data.device

import android.content.Context
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import edu.utcj.acceso.data.auth.AccountRepository
import edu.utcj.acceso.data.local.AppDatabase
import edu.utcj.acceso.data.photo.StudentPhotoRepository
import edu.utcj.acceso.data.remote.CasetaLink
import edu.utcj.acceso.data.repository.AuthRepository
import edu.utcj.acceso.data.repository.SettingsRepository
import edu.utcj.acceso.data.security.GuardAuthManager
import edu.utcj.acceso.domain.qr.QrKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import edu.utcj.acceso.system.QuickAccess
import javax.inject.Inject
import javax.inject.Singleton

/**
 * «Restablecer este dispositivo»: la única forma de cambiar el perfil del teléfono.
 * Borra todo lo local (base, perfil, PIN, llave del alumno, sesión). En un teléfono de guardia,
 * antes desactiva su caseta en Firestore para que nadie la use hasta que el administrador la reactive.
 */
@Singleton
class DeviceResetter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val device: DeviceStore,
    private val guardAuth: GuardAuthManager,
    private val auth: AuthRepository,
    private val accounts: AccountRepository,
    private val casetaLink: CasetaLink,
    private val settings: SettingsRepository,
    private val keys: QrKeyStore,
    private val photos: StudentPhotoRepository
) {
    /** @return `true` si la caseta quedó desactivada en Firebase (o no aplicaba). */
    suspend fun reset(): Boolean = withContext(Dispatchers.IO) {
        val casetaDeactivated = if (device.role.value == DeviceRole.GUARD) casetaLink.deactivate() else true
        WorkManager.getInstance(context).cancelAllWork()
        settings.getRememberedStudent()?.let { runCatching { keys.delete(it) } }
        settings.setRememberedStudent(null)
        settings.setStudentMarkedApproved(false)
        db.clearAllTables()
        photos.clearAll()
        guardAuth.clearAll()
        auth.logout()
        accounts.signOut()
        device.clear()
        QuickAccess.removeShortcut(context)
        casetaLink.refreshInBackground()
        casetaDeactivated
    }
}
