package edu.utcj.acceso.data.time

import android.util.Log
import edu.utcj.acceso.brand.BrandConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * ¿La hora del teléfono coincide con la del servidor? El QR de acceso lleva la hora en que se firmó,
 * así que un reloj desfasado hace que la caseta lo rechace por «vencido» o «del futuro».
 * Se mide con el encabezado `Date` del sitio UTCJ (resolución de 1 s, de sobra para 20 s).
 */
@Singleton
class ServerClock @Inject constructor() {

    companion object {
        private const val TAG = "ServerClock"
        /** Más de esto y avisamos al alumno («desfasada más de 20 s»). */
        const val MAX_SKEW_MS = 20_000L
        private const val TIMEOUT_MS = 8_000

        fun isSkewed(offsetMs: Long?): Boolean = offsetMs != null && abs(offsetMs) > MAX_SKEW_MS
    }

    /** Hora del servidor − hora del teléfono. `null` = aún no se ha medido. */
    private val _offsetMs = MutableStateFlow<Long?>(null)
    val offsetMs: StateFlow<Long?> = _offsetMs.asStateFlow()

    /** Registra una respuesta HTTP: `serverDateMs` del encabezado `Date` (0 si no vino). */
    fun record(serverDateMs: Long, sentAtMs: Long, receivedAtMs: Long) {
        if (serverDateMs <= 0L) return
        _offsetMs.value = serverDateMs - (sentAtMs + receivedAtMs) / 2
    }

    /** Mide de nuevo con una petición ligera. Sin red, conserva la última medición. */
    suspend fun refresh() = withContext(Dispatchers.IO) {
        val conn = URL("${BrandConfig.NEWS_API_BASE}/posts?per_page=1&_fields=id").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.requestMethod = "HEAD"
            conn.setRequestProperty("User-Agent", "AccesoUTCJ-Android")
            val sent = System.currentTimeMillis()
            conn.responseCode
            record(conn.getHeaderFieldDate("Date", 0L), sent, System.currentTimeMillis())
        } catch (e: IOException) {
            Log.i(TAG, "Sin red para medir la hora del servidor")
        } finally {
            conn.disconnect()
        }
    }
}
