package edu.utcj.acceso

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import edu.utcj.acceso.data.remote.CasetaLink
import edu.utcj.acceso.data.repository.SettingsRepository
import edu.utcj.acceso.data.repository.StudentStatusRepository
import edu.utcj.acceso.data.security.GuardAuthManager
import edu.utcj.acceso.data.security.KeyValueStore
import edu.utcj.acceso.data.sync.StudentRemoteSync
import edu.utcj.acceso.data.sync.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class AccesoApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var statusRepository: StudentStatusRepository
    @Inject lateinit var securePrefs: KeyValueStore
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var guardAuth: GuardAuthManager
    @Inject lateinit var casetaLink: CasetaLink
    @Inject lateinit var studentRemoteSync: StudentRemoteSync

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        // 1.2.0: el acceso facial se retiró; se borran sus ajustes (umbral, motor, secreto HMAC).
        settings.purgeObsoleteKeys()
        // v3: la contraseña única del guardia se reemplazó por un PIN por guardia.
        guardAuth.purgeLegacy()
        // Primera ejecución: cargar estatus institucional de muestra (assets/students_status.csv)
        appScope.launch {
            if (!securePrefs.getBoolean(KEY_CSV_SEEDED, false)) {
                try {
                    statusRepository.refreshFromInstitutionalSource()
                    securePrefs.putBoolean(KEY_CSV_SEEDED, true)
                } catch (e: Exception) {
                    Log.w("AccesoApp", "No se pudo cargar CSV de estatus", e)
                }
            }
        }
        // Red de casetas (Firestore): no hace nada sin google-services.json ni en teléfonos de alumno.
        studentRemoteSync.start(appScope)
        casetaLink.refreshInBackground()
        SyncWorker.schedulePeriodic(this)
        SyncWorker.enqueue(this)
    }

    private companion object {
        const val KEY_CSV_SEEDED = "students_csv_seeded"
    }
}
