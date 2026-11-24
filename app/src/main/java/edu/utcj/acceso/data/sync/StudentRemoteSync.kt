package edu.utcj.acceso.data.sync

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import edu.utcj.acceso.data.local.StudentDao
import edu.utcj.acceso.data.remote.CasetaLink
import edu.utcj.acceso.data.remote.CasetaLinkState
import edu.utcj.acceso.data.remote.FirestoreDataSource
import edu.utcj.acceso.data.remote.RemoteStudentChange
import edu.utcj.acceso.data.remote.StudentMergeAction
import edu.utcj.acceso.data.remote.StudentRemoteMapper
import edu.utcj.acceso.data.security.KeyValueStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Trae a Room, en tiempo real, los alumnos que aprueban, rechazan o dan de baja otras casetas.
 *
 * Escucha solo mientras la caseta está dada de alta ([CasetaLinkState.Linked]). Guarda un cursor
 * con la hora del servidor del último cambio aplicado, así al reabrir la app solo descarga lo nuevo.
 * Lo que llega de la nube se escribe directo en el DAO (no pasa por [CasetaOutbox]): nunca rebota.
 */
@Singleton
class StudentRemoteSync @Inject constructor(
    private val link: CasetaLink,
    private val remote: FirestoreDataSource,
    private val studentDao: StudentDao,
    private val prefs: KeyValueStore
) {
    private var job: Job? = null

    /** Idempotente: se puede llamar en cada arranque. */
    fun start(scope: CoroutineScope) {
        if (!remote.isEnabled || job?.isActive == true) return
        job = scope.launch {
            link.state
                .map { (it as? CasetaLinkState.Linked)?.deviceUid }
                .distinctUntilChanged()
                .collectLatest { uid -> if (uid != null) listenWhileLinked() }
        }
    }

    private suspend fun listenWhileLinked() {
        while (currentCoroutineContext().isActive) {
            try {
                remote.observeStudentsSince(cursor()).collect { apply(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                Log.w(TAG, "Se cortó la escucha de alumnos (${e.code})", e)
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    // Probablemente la dieron de baja: refresh() cambia el estado y detiene la escucha.
                    link.refresh()
                    return
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error inesperado al escuchar alumnos", e)
            }
            delay(RETRY_DELAY_MS)
        }
    }

    internal suspend fun apply(changes: List<RemoteStudentChange>) {
        for (change in changes) {
            val local = studentDao.getByMatricula(change.student.matricula)
            when (val action = StudentRemoteMapper.decide(local, change.student)) {
                is StudentMergeAction.Upsert -> studentDao.upsert(action.entity)
                StudentMergeAction.Delete -> studentDao.delete(change.student.matricula)
                StudentMergeAction.Ignore -> Unit
            }
        }
        val newest = changes.maxOfOrNull { it.serverUpdatedAtMs } ?: return
        if (newest > cursor()) prefs.putLong(KEY_CURSOR, newest)
    }

    private fun cursor(): Long = prefs.getLong(KEY_CURSOR, 0L)

    private companion object {
        const val TAG = "StudentRemoteSync"
        const val KEY_CURSOR = "students_remote_cursor_ms"
        const val RETRY_DELAY_MS = 30_000L
    }
}
