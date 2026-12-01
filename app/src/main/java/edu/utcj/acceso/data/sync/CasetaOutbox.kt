package edu.utcj.acceso.data.sync

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import edu.utcj.acceso.BuildConfig
import edu.utcj.acceso.data.device.DeviceRole
import edu.utcj.acceso.data.device.DeviceStore
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Anota en la cola lo que esta caseta debe compartir con las demás por Firestore.
 *
 * No hace nada si Firebase está desactivado o si el teléfono no tiene el perfil de guardia: el registro del alumno nunca se sube desde su propio teléfono; lo sube la caseta
 * que lo aprueba.
 */
@Singleton
class CasetaOutbox @Inject constructor(
    @ApplicationContext private val context: Context,
    private val syncQueue: SyncQueue,
    private val device: DeviceStore
) {
    private val active: Boolean get() = BuildConfig.FIREBASE_ENABLED && device.role.value == DeviceRole.GUARD

    suspend fun studentChanged(matricula: String, updatedAtMs: Long) = enqueue(
        // Una clave por versión: un cambio nuevo nunca se pierde por estar otro en cola.
        syncKey = "student:$matricula:$updatedAtMs",
        type = SyncWorker.TYPE_STUDENT,
        payload = JSONObject().put(KEY_MATRICULA, matricula).put(KEY_DELETED, false).put(KEY_UPDATED_AT, updatedAtMs)
    )

    suspend fun studentDeleted(matricula: String, deletedAtMs: Long) = enqueue(
        syncKey = "student:$matricula:$deletedAtMs:deleted",
        type = SyncWorker.TYPE_STUDENT,
        payload = JSONObject().put(KEY_MATRICULA, matricula).put(KEY_DELETED, true).put(KEY_UPDATED_AT, deletedAtMs)
    )

    /** Foto de credencial tomada (o borrada, con [deleted]) en esta caseta. */
    suspend fun photoChanged(matricula: String, updatedAtMs: Long, deleted: Boolean = false) = enqueue(
        syncKey = "photo:$matricula:$updatedAtMs${if (deleted) ":deleted" else ""}",
        type = SyncWorker.TYPE_PHOTO,
        payload = JSONObject().put(KEY_MATRICULA, matricula).put(KEY_DELETED, deleted).put(KEY_UPDATED_AT, updatedAtMs)
    )

    suspend fun visitorChanged(id: Long, atMs: Long) = enqueue(
        syncKey = "visitor:$id:$atMs",
        type = SyncWorker.TYPE_VISITOR,
        payload = JSONObject().put(KEY_ID, id)
    )

    suspend fun incidentReported(id: Long) = enqueue(
        syncKey = "incident:$id",
        type = SyncWorker.TYPE_INCIDENT,
        payload = JSONObject().put(KEY_ID, id)
    )

    private suspend fun enqueue(syncKey: String, type: String, payload: JSONObject) {
        if (!active) return
        syncQueue.enqueue(syncKey, type, payload.toString())
        SyncWorker.enqueue(context)
    }

    companion object {
        const val KEY_MATRICULA = "matricula"
        const val KEY_DELETED = "deleted"
        const val KEY_UPDATED_AT = "updatedAtMs"
        const val KEY_ID = "id"
    }
}
