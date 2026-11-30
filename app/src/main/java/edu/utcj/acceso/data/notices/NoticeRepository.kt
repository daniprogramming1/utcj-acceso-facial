package edu.utcj.acceso.data.notices

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import edu.utcj.acceso.data.auth.AccountRepository
import edu.utcj.acceso.data.local.NoticeDao
import edu.utcj.acceso.data.local.NoticeEntity
import edu.utcj.acceso.data.remote.HistoryEntry
import edu.utcj.acceso.domain.model.AccessResult
import edu.utcj.acceso.domain.model.StudentStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Qué tipo de aviso es (define ícono y tono en la UI). */
enum class NoticeKind { ACTIVATED, REJECTED, STATUS_CHANGED, DENIED_AT_GATE, GENERAL, URGENT, EVENT }

data class Notice(
    val id: String,
    val kind: NoticeKind,
    val title: String,
    val body: String,
    val link: String?,
    val createdAtMs: Long,
    val read: Boolean
) {
    val isAccount: Boolean get() = kind in ACCOUNT_KINDS

    companion object {
        val ACCOUNT_KINDS = setOf(NoticeKind.ACTIVATED, NoticeKind.REJECTED, NoticeKind.STATUS_CHANGED, NoticeKind.DENIED_AT_GATE)
    }
}

/**
 * Avisos del alumno.
 * - De su cuenta: los genera la app a partir de su estatus en la nube y de su historial de caseta.
 *   Cada uno tiene un ID estable, así que no se repiten.
 * - Institucionales: copia local de `avisos` en Firestore (solo lectura; se escriben en la consola).
 * Sin Cloud Functions no hay push: los avisos llegan al abrir la app (ver DECISIONES.md).
 */
@Singleton
class NoticeRepository @Inject constructor(
    private val dao: NoticeDao,
    private val accounts: AccountRepository
) {
    companion object {
        private const val TAG = "NoticeRepository"
        const val COLLECTION_NOTICES = "avisos"
        private const val SOURCE_ACCOUNT = "ACCOUNT"
        private const val SOURCE_INSTITUTIONAL = "INSTITUTIONAL"
        /** Rechazos en caseta más viejos que esto ya no generan aviso. */
        const val DENIAL_WINDOW_MS = 14L * 24 * 60 * 60 * 1000

        /** `tipo` de Firestore → tipo de aviso. Desconocido = general. */
        fun kindOf(tipo: String?): NoticeKind = when (tipo?.trim()?.lowercase()) {
            "urgente" -> NoticeKind.URGENT
            "evento" -> NoticeKind.EVENT
            else -> NoticeKind.GENERAL
        }

        /** Aviso de cuenta para un estatus decidido; `null` si el estatus no amerita aviso. */
        fun forStatus(status: StudentStatus, decidedAtMs: Long): Notice? {
            val (kind, title, body) = when (status) {
                StudentStatus.APPROVED, StudentStatus.ACTIVO -> Triple(
                    NoticeKind.ACTIVATED, "Tu credencial fue activada",
                    "Ya puedes entrar con tu código de acceso. Se renueva solo y cada código sirve una vez."
                )
                StudentStatus.REJECTED -> Triple(
                    NoticeKind.REJECTED, "Tu registro fue rechazado",
                    "Acude a Servicios Escolares con tu credencial física para revisar tus datos y vuelve a registrarte."
                )
                StudentStatus.SUSPENDIDO -> Triple(
                    NoticeKind.STATUS_CHANGED, "Tu estatus cambió a Suspendido",
                    "Por ahora tu código no te deja entrar. Acude a Servicios Escolares para aclararlo."
                )
                StudentStatus.BAJA -> Triple(
                    NoticeKind.STATUS_CHANGED, "Tu estatus cambió a Baja",
                    "Tu credencial ya no da acceso. Si es un error, acude a Servicios Escolares."
                )
                StudentStatus.PENDING -> return null
            }
            return Notice("acct:${status.name}:$decidedAtMs", kind, title, body, null, decidedAtMs, read = false)
        }

        /** Aviso privado por un rechazo en caseta (con su motivo). */
        fun forDenial(e: HistoryEntry): Notice = Notice(
            id = "deny:${e.id}",
            kind = NoticeKind.DENIED_AT_GATE,
            title = "No pudiste entrar en ${e.casetaName}",
            body = "Motivo: ${e.reason ?: "sin detalle"}. Si crees que es un error, muestra tu credencial física en la caseta.",
            link = null,
            createdAtMs = e.datetimeMs,
            read = false
        )
    }

    fun observe(): Flow<List<Notice>> = dao.observeAll().map { list -> list.map { it.toNotice() } }

    fun unreadCount(): Flow<Int> = dao.observeUnread()

    suspend fun markAllRead() = dao.markAllRead()

    /** Registra el estatus que decidió la caseta (solo crea el aviso la primera vez). */
    suspend fun onStatusDecided(status: StudentStatus, decidedAtMs: Long) {
        val notice = forStatus(status, decidedAtMs) ?: return
        addIfNew(notice)
    }

    /** Crea un aviso por cada rechazo reciente en caseta que aún no tenga uno. */
    suspend fun onHistory(entries: List<HistoryEntry>, nowMs: Long = System.currentTimeMillis()) {
        entries.filter { it.result == AccessResult.DENIED && nowMs - it.datetimeMs <= DENIAL_WINDOW_MS }
            .forEach { addIfNew(forDenial(it)) }
    }

    private suspend fun addIfNew(n: Notice) {
        if (!dao.exists(n.id)) dao.upsert(listOf(n.toEntity(SOURCE_ACCOUNT)))
    }

    /** Avisos institucionales de Firestore mientras se recolecta (con sesión iniciada). */
    fun institutionalUpdates(): Flow<List<Notice>> {
        if (!accounts.isEnabled || accounts.current() == null) return emptyFlow()
        return callbackFlow {
            val registration = FirebaseFirestore.getInstance().collection(COLLECTION_NOTICES)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "No se pudieron leer los avisos (${error.code})", error)
                        return@addSnapshotListener
                    }
                    val docs = snapshot?.documents ?: return@addSnapshotListener
                    trySend(docs.mapNotNull { d ->
                        val title = d.getString("titulo")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                        Notice(
                            id = "inst:${d.id}",
                            kind = kindOf(d.getString("tipo")),
                            title = title.take(120),
                            body = d.getString("texto")?.trim().orEmpty().take(1_000),
                            link = d.getString("enlace")?.trim()?.takeIf { it.startsWith("https://") },
                            createdAtMs = (d.get("publicadoEn") as? Timestamp)?.toDate()?.time ?: 0L,
                            read = false
                        )
                    })
                }
            awaitClose { registration.remove() }
        }
    }

    /** Guarda la lista institucional: conserva lo ya leído y quita lo que se borró en la consola. */
    suspend fun saveInstitutional(remote: List<Notice>) {
        val local = dao.bySource(SOURCE_INSTITUTIONAL).associateBy { it.id }
        dao.upsert(remote.map { n -> n.copy(read = local[n.id]?.read ?: false).toEntity(SOURCE_INSTITUTIONAL) })
        val gone = local.keys - remote.map { it.id }.toSet()
        if (gone.isNotEmpty()) dao.delete(gone.toList())
    }

    private fun Notice.toEntity(source: String) = NoticeEntity(id, source, kind.name, title, body, link, createdAtMs, read)

    private fun NoticeEntity.toNotice() = Notice(
        id = id,
        kind = runCatching { NoticeKind.valueOf(kind) }.getOrDefault(NoticeKind.GENERAL),
        title = title, body = body, link = link, createdAtMs = createdAtMs, read = read
    )
}
