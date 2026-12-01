package edu.utcj.acceso.data.photo

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import edu.utcj.acceso.data.remote.FirestoreDataSource
import edu.utcj.acceso.data.remote.RemotePhoto
import edu.utcj.acceso.data.sync.CasetaOutbox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fotos de credencial. La toma el guardia al aprobar; vive en el almacenamiento interno de la app
 * (`files/fotos/{matrícula}.jpg`, nunca en la galería) y en Firestore `fotos/{matrícula}`.
 *
 * - Caseta: guarda la que toma y la comparte; las de otras casetas las baja al escanear.
 * - Alumno: solo baja la suya (con su cuenta UTCJ) y la guarda para verla sin internet.
 *
 * La fecha de modificación del archivo es la `updatedAtMs` de la foto: así se sabe si la de la nube
 * es más nueva sin guardar nada aparte.
 */
@Singleton
class StudentPhotoRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val outbox: CasetaOutbox,
    private val firestore: FirestoreDataSource
) {
    private val dir = File(context.filesDir, DIR)

    private val _changes = MutableStateFlow(0)
    /** Sube cada vez que cambia alguna foto en este teléfono (para recargar la vista). */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    private fun file(matricula: String) = File(dir, matricula.filter { it.isLetterOrDigit() } + ".jpg")

    suspend fun localJpeg(matricula: String): ByteArray? = withContext(Dispatchers.IO) {
        file(matricula).takeIf { it.isFile }?.readBytes()?.takeIf(PhotoCodec::isAcceptable)
    }

    suspend fun bitmap(matricula: String): ImageBitmap? = localJpeg(matricula)?.let { decode(it) }

    /** Foto tomada por el guardia en esta caseta: se guarda y se encola para las demás. */
    suspend fun saveTaken(matricula: String, jpeg: ByteArray) {
        require(PhotoCodec.isAcceptable(jpeg)) { "Foto inválida" }
        val now = System.currentTimeMillis()
        write(matricula, jpeg, now)
        outbox.photoChanged(matricula, now)
    }

    /** Borra la foto aquí y en la nube (lápida), p. ej. al eliminar los datos del alumno. */
    suspend fun delete(matricula: String) {
        deleteLocal(matricula)
        outbox.photoChanged(matricula, System.currentTimeMillis(), deleted = true)
    }

    suspend fun deleteLocal(matricula: String) {
        val removed = withContext(Dispatchers.IO) { file(matricula).delete() }
        if (removed) _changes.update { it + 1 }
    }

    /**
     * Trae la foto de la nube si es más nueva que la de aquí. Sin red o sin permiso conserva la local.
     * @return la foto vigente en este teléfono.
     */
    suspend fun refresh(matricula: String): ImageBitmap? {
        val localAt = withContext(Dispatchers.IO) { file(matricula).takeIf { it.isFile }?.lastModified() }
        when (val remote = firestore.downloadPhoto(matricula)) {
            is RemotePhoto.Found -> if (localAt == null || remote.updatedAtMs > localAt + CLOCK_GRAIN_MS) {
                if (PhotoCodec.isAcceptable(remote.jpeg)) write(matricula, remote.jpeg, remote.updatedAtMs)
                else Log.w(TAG, "Foto de $matricula inválida en la nube; se ignora")
            }
            is RemotePhoto.Deleted -> if (localAt != null && remote.updatedAtMs > localAt) deleteLocal(matricula)
            // Aún no se sube (o no hay red): se queda la que haya aquí.
            RemotePhoto.Missing, null -> Unit
        }
        return bitmap(matricula)
    }

    /** «Restablecer este dispositivo». */
    suspend fun clearAll() {
        withContext(Dispatchers.IO) { dir.deleteRecursively() }
        _changes.update { it + 1 }
    }

    private suspend fun write(matricula: String, jpeg: ByteArray, updatedAtMs: Long) {
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            val target = file(matricula)
            val tmp = File(dir, target.name + ".tmp")
            tmp.writeBytes(jpeg)
            if (!tmp.renameTo(target)) {
                target.delete()
                check(tmp.renameTo(target)) { "No se pudo guardar la foto" }
            }
            target.setLastModified(updatedAtMs)
        }
        _changes.update { it + 1 }
    }

    private suspend fun decode(jpeg: ByteArray): ImageBitmap? = withContext(Dispatchers.Default) {
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)?.asImageBitmap()
    }

    private companion object {
        const val TAG = "StudentPhotos"
        const val DIR = "fotos"
        /** Algunos sistemas de archivos guardan la fecha al segundo. */
        const val CLOCK_GRAIN_MS = 1_000L
    }
}
