package edu.utcj.acceso.data.remote

import edu.utcj.acceso.data.local.StudentEntity
import edu.utcj.acceso.domain.model.StudentStatus

/**
 * Alumno tal como vive en Firestore (`students/{matricula}`).
 *
 * Una baja de datos (derecho de cancelación) se guarda como «lápida»: solo matrícula,
 * [deleted] = true y la hora; los datos personales se borran de la nube.
 */
data class RemoteStudent(
    val matricula: String,
    val deleted: Boolean,
    val updatedAtMs: Long,
    val nombre: String = "",
    val carrera: String = "",
    val status: StudentStatus = StudentStatus.PENDING,
    val consentVersion: String = "",
    val consentTimestampMs: Long = 0L,
    val createdAtMs: Long = 0L,
    val approvedAtMs: Long? = null,
    val approvedByGuard: String? = null,
    val correo: String? = null,
    val publicKey: String? = null
)

/** Qué hacer en Room cuando llega un alumno de otra caseta. */
sealed interface StudentMergeAction {
    data class Upsert(val entity: StudentEntity) : StudentMergeAction
    data object Delete : StudentMergeAction
    data object Ignore : StudentMergeAction
}

/** Conversión Room ⇄ Firestore y regla «gana el cambio más reciente». Sin dependencias de Firebase. */
object StudentRemoteMapper {
    const val F_MATRICULA = "matricula"
    const val F_DELETED = "deleted"
    const val F_UPDATED_AT = "updatedAtMs"
    const val F_CASETA_ID = "casetaId"
    const val F_UPLOADED_BY = "uploadedBy"

    fun toMap(e: StudentEntity, stamp: CasetaStamp): Map<String, Any?> = mapOf(
        F_MATRICULA to e.matricula,
        F_DELETED to false,
        F_UPDATED_AT to e.updatedAtMs,
        F_CASETA_ID to stamp.casetaId,
        F_UPLOADED_BY to stamp.uploaderUid,
        "nombre" to e.nombre,
        "carrera" to e.carrera,
        "status" to e.status.name,
        "consentVersion" to e.consentVersion,
        "consentTimestampMs" to e.consentTimestampMs,
        "createdAtMs" to e.createdAtMs,
        "approvedAtMs" to e.approvedAtMs,
        "approvedByGuard" to e.approvedByGuard,
        "correo" to e.correo,
        "publicKey" to e.publicKey
    )

    fun tombstone(matricula: String, deletedAtMs: Long, stamp: CasetaStamp): Map<String, Any?> = mapOf(
        F_MATRICULA to matricula,
        F_DELETED to true,
        F_UPDATED_AT to deletedAtMs,
        F_CASETA_ID to stamp.casetaId,
        F_UPLOADED_BY to stamp.uploaderUid
    )

    /** `null` si el documento está incompleto o trae un estatus desconocido: no se aplica. */
    fun fromMap(docId: String, data: Map<String, Any?>): RemoteStudent? {
        val matricula = data[F_MATRICULA] as? String ?: return null
        if (matricula != docId) return null
        val updatedAt = (data[F_UPDATED_AT] as? Number)?.toLong() ?: return null
        if (data[F_DELETED] == true) return RemoteStudent(matricula, deleted = true, updatedAtMs = updatedAt)
        val status = (data["status"] as? String)
            ?.let { s -> StudentStatus.entries.firstOrNull { it.name == s } }
            ?: return null
        return RemoteStudent(
            matricula = matricula,
            deleted = false,
            updatedAtMs = updatedAt,
            nombre = data["nombre"] as? String ?: return null,
            carrera = data["carrera"] as? String ?: "",
            status = status,
            consentVersion = data["consentVersion"] as? String ?: "",
            consentTimestampMs = (data["consentTimestampMs"] as? Number)?.toLong() ?: 0L,
            createdAtMs = (data["createdAtMs"] as? Number)?.toLong() ?: 0L,
            approvedAtMs = (data["approvedAtMs"] as? Number)?.toLong(),
            approvedByGuard = data["approvedByGuard"] as? String,
            correo = data["correo"] as? String,
            publicKey = data["publicKey"] as? String
        )
    }

    fun RemoteStudent.toEntity() = StudentEntity(
        matricula = matricula,
        nombre = nombre,
        carrera = carrera,
        status = status,
        consentVersion = consentVersion,
        consentTimestampMs = consentTimestampMs,
        createdAtMs = createdAtMs,
        approvedAtMs = approvedAtMs,
        approvedByGuard = approvedByGuard,
        correo = correo,
        publicKey = publicKey,
        updatedAtMs = updatedAtMs
    )

    /** Gana el cambio más reciente; con empate se queda lo local (evita el eco de lo propio). */
    fun decide(local: StudentEntity?, remote: RemoteStudent): StudentMergeAction = when {
        local != null && local.updatedAtMs >= remote.updatedAtMs -> StudentMergeAction.Ignore
        remote.deleted -> if (local == null) StudentMergeAction.Ignore else StudentMergeAction.Delete
        else -> StudentMergeAction.Upsert(remote.toEntity())
    }
}
