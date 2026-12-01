package edu.utcj.acceso.data.remote

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import edu.utcj.acceso.BuildConfig
import edu.utcj.acceso.data.local.AccessEventEntity
import edu.utcj.acceso.data.local.IncidentEntity
import edu.utcj.acceso.data.local.StudentEntity
import edu.utcj.acceso.data.local.VisitorEntity
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

/** Foto de credencial en la nube: la foto, una lápida (se borró) o nada todavía. */
sealed interface RemotePhoto {
    data class Found(val jpeg: ByteArray, val updatedAtMs: Long) : RemotePhoto
    data class Deleted(val updatedAtMs: Long) : RemotePhoto
    data object Missing : RemotePhoto
}

/** Un alumno que llegó de la nube y la hora del servidor en que se escribió (cursor de lectura). */
data class RemoteStudentChange(val student: RemoteStudent, val serverUpdatedAtMs: Long)

/**
 * Acceso a Cloud Firestore. Solo existe si hay `app/google-services.json`
 * (`BuildConfig.FIREBASE_ENABLED`); sin él la app es 100 % offline.
 *
 * Colecciones (ver `firestore.rules` en la raíz):
 * - `access_events/{syncKey}` — bitácora; `syncKey` como ID ⇒ reintentos idempotentes.
 * - `students/{matricula}` — alumnos compartidos entre casetas; gana el `updatedAtMs` mayor.
 * - `fotos/{matricula}` — foto de credencial (JPEG ~50 KB en un Blob); la toma el guardia.
 * - `visitors/{casetaId}_{idLocal}`, `incidents/{casetaId}_{idLocal}` — copia central por caseta.
 *
 * Toda escritura lleva `casetaId` (la caseta), `uploadedBy` (la cuenta que sube) y `serverUpdatedAt` (hora del servidor),
 * que las reglas verifican.
 */
@Singleton
class FirestoreDataSource @Inject constructor() {

    companion object {
        private const val TAG = "FirestoreDataSource"
        const val COLLECTION_ACCESS_EVENTS = "access_events"
        const val COLLECTION_STUDENTS = "students"
        const val COLLECTION_VISITORS = "visitors"
        const val COLLECTION_INCIDENTS = "incidents"
        const val COLLECTION_PHOTOS = "fotos"
        private const val F_JPEG = "jpeg"
        const val F_SERVER_UPDATED_AT = "serverUpdatedAt"
    }

    val isEnabled: Boolean get() = BuildConfig.FIREBASE_ENABLED

    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    /** `stamp` es `null` solo cuando Firebase está desactivado: el evento queda «sincronizado localmente». */
    suspend fun uploadAccessEvent(event: AccessEventEntity, stamp: CasetaStamp?): Boolean {
        if (!isEnabled || stamp == null) return !isEnabled
        if (event.syncKey.isBlank()) {
            Log.w(TAG, "Evento ${event.id} sin syncKey; no se sube")
            return false
        }
        return write("evento ${event.syncKey}") {
            db.collection(COLLECTION_ACCESS_EVENTS).document(event.syncKey)
                .set(event.toFirestoreMap(stamp), SetOptions.merge()).await()
        }
    }

    /**
     * Sube el alumno solo si es más nuevo que lo que hay en la nube (transacción).
     * Si la nube ya tiene algo más reciente no escribe: el listener lo traerá a Room.
     */
    suspend fun uploadStudent(entity: StudentEntity, stamp: CasetaStamp): Boolean =
        writeIfNewer(COLLECTION_STUDENTS, entity.matricula, entity.updatedAtMs, StudentRemoteMapper.toMap(entity, stamp))

    /** Borra los datos personales de la nube dejando solo una lápida con matrícula y hora. */
    suspend fun uploadStudentTombstone(matricula: String, deletedAtMs: Long, stamp: CasetaStamp): Boolean =
        writeIfNewer(COLLECTION_STUDENTS, matricula, deletedAtMs, StudentRemoteMapper.tombstone(matricula, deletedAtMs, stamp))

    /** Sube la foto de credencial si es más nueva que la de la nube. */
    suspend fun uploadPhoto(matricula: String, jpeg: ByteArray, updatedAtMs: Long, stamp: CasetaStamp): Boolean =
        writeIfNewer(COLLECTION_PHOTOS, matricula, updatedAtMs, photoMap(matricula, updatedAtMs, stamp, deleted = false) + (F_JPEG to Blob.fromBytes(jpeg)))

    /** Borra la foto de la nube dejando una lápida (sin imagen). */
    suspend fun uploadPhotoTombstone(matricula: String, deletedAtMs: Long, stamp: CasetaStamp): Boolean =
        writeIfNewer(COLLECTION_PHOTOS, matricula, deletedAtMs, photoMap(matricula, deletedAtMs, stamp, deleted = true))

    private fun photoMap(matricula: String, updatedAtMs: Long, stamp: CasetaStamp, deleted: Boolean): Map<String, Any?> = mapOf(
        StudentRemoteMapper.F_MATRICULA to matricula,
        StudentRemoteMapper.F_DELETED to deleted,
        StudentRemoteMapper.F_UPDATED_AT to updatedAtMs,
        StudentRemoteMapper.F_CASETA_ID to stamp.casetaId,
        StudentRemoteMapper.F_UPLOADED_BY to stamp.uploaderUid
    )

    /**
     * Foto de [matricula] (guardia activo o el propio alumno). `null` si no se pudo leer
     * (sin red, sin permiso): quien llama conserva lo que ya tenía.
     */
    suspend fun downloadPhoto(matricula: String): RemotePhoto? {
        if (!isEnabled) return null
        return try {
            val doc = db.collection(COLLECTION_PHOTOS).document(matricula).get().await()
            val updatedAt = doc.getLong(StudentRemoteMapper.F_UPDATED_AT)
            when {
                !doc.exists() || updatedAt == null -> RemotePhoto.Missing
                doc.getBoolean(StudentRemoteMapper.F_DELETED) == true -> RemotePhoto.Deleted(updatedAt)
                else -> doc.getBlob(F_JPEG)?.toBytes()?.let { RemotePhoto.Found(it, updatedAt) } ?: RemotePhoto.Missing
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo leer la foto de $matricula", e)
            null
        }
    }

    suspend fun uploadVisitor(v: VisitorEntity, stamp: CasetaStamp): Boolean = write("visitante ${v.id}") {
        db.collection(COLLECTION_VISITORS).document("${stamp.casetaId}_${v.id}").set(
            mapOf(
                "casetaId" to stamp.casetaId,
                "uploadedBy" to stamp.uploaderUid,
                "localId" to v.id,
                "nombre" to v.nombre,
                "motivo" to v.motivo,
                "visitaA" to v.visitaA,
                "entradaMs" to v.entradaMs,
                "salidaMs" to v.salidaMs,
                "registeredByGuard" to v.registeredByGuard,
                F_SERVER_UPDATED_AT to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun uploadIncident(i: IncidentEntity, stamp: CasetaStamp): Boolean = write("incidente ${i.id}") {
        db.collection(COLLECTION_INCIDENTS).document("${stamp.casetaId}_${i.id}").set(
            mapOf(
                "casetaId" to stamp.casetaId,
                "uploadedBy" to stamp.uploaderUid,
                "localId" to i.id,
                "datetimeMs" to i.datetimeMs,
                "category" to i.category.name,
                "description" to i.description,
                // La foto es una URI local del teléfono: no se sube (no tiene sentido en otra caseta).
                "hasPhoto" to (i.photoUri != null),
                "reportedByGuard" to i.reportedByGuard,
                "relatedMatricula" to i.relatedMatricula,
                F_SERVER_UPDATED_AT to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /**
     * Cambios de alumnos escritos en el servidor a partir de [cursorMs] (inclusive), en tiempo real.
     * Usa la hora del servidor, no la del teléfono, para que un reloj atrasado no esconda cambios.
     * Termina con error si las reglas lo rechazan (p. ej. la caseta fue dada de baja).
     */
    fun observeStudentsSince(cursorMs: Long): Flow<List<RemoteStudentChange>> = callbackFlow {
        val registration = db.collection(COLLECTION_STUDENTS)
            .whereGreaterThanOrEqualTo(F_SERVER_UPDATED_AT, Timestamp(Date(cursorMs)))
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val changes = snapshot?.documentChanges.orEmpty()
                    .filter { it.type != DocumentChange.Type.REMOVED }
                    .mapNotNull { it.document.toChange() }
                if (changes.isNotEmpty()) trySend(changes)
            }
        awaitClose { registration.remove() }
    }

    private fun DocumentSnapshot.toChange(): RemoteStudentChange? {
        // Escritura propia aún sin confirmar: no trae hora del servidor; llegará confirmada después.
        val serverTs = getTimestamp(F_SERVER_UPDATED_AT) ?: return null
        val student = StudentRemoteMapper.fromMap(id, data.orEmpty())
        if (student == null) {
            Log.w(TAG, "Alumno $id con formato inválido en Firestore; se ignora")
            return null
        }
        return RemoteStudentChange(student, serverTs.toDate().time)
    }

    private suspend fun writeIfNewer(collection: String, matricula: String, updatedAtMs: Long, data: Map<String, Any?>): Boolean =
        write("$collection/$matricula") {
            val ref = db.collection(collection).document(matricula)
            db.runTransaction { tx ->
                val remoteUpdatedAt = tx.get(ref).getLong(StudentRemoteMapper.F_UPDATED_AT) ?: Long.MIN_VALUE
                val isNewer = updatedAtMs > remoteUpdatedAt
                if (isNewer) tx.set(ref, data + (F_SERVER_UPDATED_AT to FieldValue.serverTimestamp()))
                isNewer
            }.await()
        }

    /** Ejecuta la escritura; un fallo se registra y se devuelve `false` para que el worker reintente. */
    private suspend fun write(what: String, block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: Exception) {
        Log.w(TAG, "Fallo al subir $what", e)
        false
    }

    private fun AccessEventEntity.toFirestoreMap(stamp: CasetaStamp): Map<String, Any?> = mapOf(
        "syncKey" to syncKey,
        "casetaId" to stamp.casetaId,
        "uploadedBy" to stamp.uploaderUid,
        "casetaNombre" to stamp.casetaName,
        "guardUid" to guardUid,
        "datetimeMs" to datetimeMs,
        "matricula" to matricula,
        "nombre" to nombre,
        "result" to result.name,
        "method" to method.name,
        "authorizingGuard" to authorizingGuard,
        "reason" to reason,
        "similarity" to similarity,
        "verifyDurationMs" to verifyDurationMs,
        F_SERVER_UPDATED_AT to FieldValue.serverTimestamp()
    )
}
