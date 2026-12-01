package edu.utcj.acceso.data.sync

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import edu.utcj.acceso.data.local.AccessEventDao
import edu.utcj.acceso.data.local.IncidentDao
import edu.utcj.acceso.data.local.StudentDao
import edu.utcj.acceso.data.local.SyncQueueEntity
import edu.utcj.acceso.data.local.VisitorDao
import edu.utcj.acceso.data.photo.StudentPhotoRepository
import edu.utcj.acceso.data.remote.CasetaLink
import edu.utcj.acceso.data.remote.CasetaLinkState
import edu.utcj.acceso.data.remote.CasetaStamp
import edu.utcj.acceso.data.remote.FirestoreDataSource
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Vacía la cola de sincronización hacia Firestore.
 *
 * - Sin Firebase: los eventos de acceso se marcan «sincronizados localmente» (como siempre).
 * - Con Firebase: antes de subir comprueba que la caseta esté dada de alta; si aún no lo está,
 *   la cola espera intacta (se sube sola en cuanto la den de alta).
 */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val syncQueue: SyncQueue,
    private val accessEventDao: AccessEventDao,
    private val studentDao: StudentDao,
    private val visitorDao: VisitorDao,
    private val incidentDao: IncidentDao,
    private val firestore: FirestoreDataSource,
    private val link: CasetaLink,
    private val photos: StudentPhotoRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val stamp: CasetaStamp? = if (firestore.isEnabled) {
            when (val state = link.refresh()) {
                is CasetaLinkState.Linked -> CasetaStamp(state.casetaId, state.uploaderUid, state.casetaName)
                is CasetaLinkState.Failed -> return Result.retry()
                // Pendiente de alta o teléfono de alumno: no hay nada que subir todavía.
                else -> return Result.success()
            }
        } else {
            null
        }

        var failures = 0
        for (item in syncQueue.pending()) {
            val done = try {
                process(item, stamp)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Fallo al procesar ${item.syncKey}", e)
                false
            }
            if (done) {
                syncQueue.remove(item.syncKey)
            } else {
                syncQueue.bumpAttempts(item.syncKey)
                failures++
            }
        }
        return if (failures == 0) Result.success() else Result.retry()
    }

    /** `true` = el elemento ya no necesita quedarse en la cola. */
    private suspend fun process(item: SyncQueueEntity, stamp: CasetaStamp?): Boolean {
        if (item.entityType != TYPE_ACCESS && stamp == null) return true // sin Firebase no hay a dónde subirlo
        return processItem(item, stamp)
    }

    private suspend fun processItem(item: SyncQueueEntity, stamp: CasetaStamp?): Boolean = when (item.entityType) {
        TYPE_ACCESS -> {
            val event = accessEventDao.findBySyncKey(item.syncKey)
            when {
                event == null || event.synced -> true // ya subido o borrado: nunca se sube dos veces
                firestore.uploadAccessEvent(event, stamp) -> { accessEventDao.markSynced(event.id); true }
                else -> false
            }
        }
        TYPE_STUDENT -> {
            val uid = requireNotNull(stamp)
            val payload = JSONObject(item.payloadJson)
            val matricula = payload.getString(CasetaOutbox.KEY_MATRICULA)
            if (payload.optBoolean(CasetaOutbox.KEY_DELETED)) {
                firestore.uploadStudentTombstone(matricula, payload.getLong(CasetaOutbox.KEY_UPDATED_AT), uid)
            } else {
                // Se sube la versión actual (no la de cuando se encoló): siempre lo más nuevo.
                studentDao.getByMatricula(matricula)?.let { firestore.uploadStudent(it, uid) } ?: true
            }
        }
        TYPE_PHOTO -> {
            val uid = requireNotNull(stamp)
            val payload = JSONObject(item.payloadJson)
            val matricula = payload.getString(CasetaOutbox.KEY_MATRICULA)
            val updatedAt = payload.getLong(CasetaOutbox.KEY_UPDATED_AT)
            if (payload.optBoolean(CasetaOutbox.KEY_DELETED)) {
                firestore.uploadPhotoTombstone(matricula, updatedAt, uid)
            } else {
                // Si ya no está en el teléfono (se borró después), no hay nada que subir.
                photos.localJpeg(matricula)?.let { firestore.uploadPhoto(matricula, it, updatedAt, uid) } ?: true
            }
        }
        TYPE_VISITOR -> {
            val uid = requireNotNull(stamp)
            visitorDao.getById(JSONObject(item.payloadJson).getLong(CasetaOutbox.KEY_ID))
                ?.let { firestore.uploadVisitor(it, uid) } ?: true
        }
        TYPE_INCIDENT -> {
            val uid = requireNotNull(stamp)
            incidentDao.getById(JSONObject(item.payloadJson).getLong(CasetaOutbox.KEY_ID))
                ?.let { firestore.uploadIncident(it, uid) } ?: true
        }
        else -> {
            Log.w(TAG, "Tipo de elemento desconocido en la cola: ${item.entityType}")
            true
        }
    }

    companion object {
        private const val TAG = "SyncWorker"
        const val UNIQUE_NAME = "utcj_acceso_sync"
        const val PERIODIC_NAME = "utcj_acceso_sync_periodic"
        const val TYPE_ACCESS = "access_event"
        const val TYPE_STUDENT = "student"
        const val TYPE_VISITOR = "visitor"
        const val TYPE_PHOTO = "photo"
        const val TYPE_INCIDENT = "incident"

        private val networkConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        /** Sincronización inmediata (única: KEEP evita trabajos duplicados en cola). */
        fun enqueue(context: Context) {
            val req = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(networkConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_NAME,
                ExistingWorkPolicy.KEEP,
                req
            )
        }

        /** Respaldo periódico cada 15 min (mínimo permitido por WorkManager). */
        fun schedulePeriodic(context: Context) {
            val req = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(networkConstraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
