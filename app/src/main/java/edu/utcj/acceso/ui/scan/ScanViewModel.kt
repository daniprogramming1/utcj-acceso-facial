package edu.utcj.acceso.ui.scan

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.utcj.acceso.data.photo.StudentPhotoRepository
import edu.utcj.acceso.data.qr.ExternalQrInput
import edu.utcj.acceso.data.qr.QrAccessService
import edu.utcj.acceso.data.qr.ScanDebouncer
import edu.utcj.acceso.data.qr.ScanOutcome
import edu.utcj.acceso.data.repository.AuthRepository
import edu.utcj.acceso.data.repository.SettingsRepository
import edu.utcj.acceso.data.repository.StudentRepository
import edu.utcj.acceso.domain.model.AccessResult
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.domain.qr.DenialReason
import edu.utcj.acceso.domain.qr.RegistrationCheck
import edu.utcj.acceso.domain.qr.RegistrationPayload
import edu.utcj.acceso.ui.photo.CapturedPhoto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Resultado que el panel muestra junto a la cámara. */
sealed class PanelScanResult {
    /**
     * QR de acceso. Si [undoSecondsLeft] no es nulo, la entrada ya quedó registrada y el guardia
     * aún puede revertirla con «No permitir» durante esos segundos.
     */
    data class Access(val card: ScanCardModel, val undoSecondsLeft: Int? = null, val photo: ImageBitmap? = null) : PanelScanResult()

    /** QR de registro de un alumno. */
    data class Registration(
        val payload: RegistrationPayload?,
        val kind: Kind,
        val previousStatus: StudentStatus? = null,
        val replacesKey: Boolean = false
    ) : PanelScanResult() {
        enum class Kind { READY, BLOCKED, INVALID }
    }
}

data class ScanUi(
    val result: PanelScanResult? = null,
    val busy: Boolean = false,
    val working: Boolean = false,
    /** Foto que tomó el guardia para el QR de registro en pantalla (obligatoria para aprobar). */
    val registrationPhoto: CapturedPhoto? = null
)

/**
 * Escáner del panel del guardia (cámara trasera). Lee tanto QR de acceso como QR de registro.
 *
 * Bitácora (solo se agregan eventos, nunca se editan):
 * - QR rechazado: se registra al momento.
 * - QR válido: se registra como permitido AL INSTANTE (la fila no espera).
 *   Durante [UNDO_WINDOW_SEC] s el guardia puede tocar «No permitir»: se agrega un evento de
 *   reversión (denegado, [REVERSAL_REASON]); el permitido original no se toca.
 * El nonce se consume al escanear, así que el QR ya no puede reutilizarse.
 */
@HiltViewModel
class ScanViewModel @Inject constructor(
    private val qr: QrAccessService,
    private val external: ExternalQrInput,
    private val students: StudentRepository,
    private val auth: AuthRepository,
    private val photos: StudentPhotoRepository,
    settings: SettingsRepository
) : ViewModel() {
    companion object {
        /** Segundos que tiene el guardia para revertir una entrada ya registrada. */
        const val UNDO_WINDOW_SEC = 5
        /** Motivo del evento de reversión en la bitácora. */
        const val REVERSAL_REASON = "Entrada revertida por el guardia"
        private const val TICK_MS = 1_000L
    }

    private val _ui = MutableStateFlow(ScanUi())
    val ui: StateFlow<ScanUi> = _ui.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** Tono al escanear (vibración siempre). */
    val soundEnabled: Boolean = settings.isScanSoundEnabled()

    private val debouncer = ScanDebouncer()
    private var externalJob: Job? = null
    private var undoJob: Job? = null

    /** La pantalla está visible: acepta también códigos de [ExternalQrInput]. */
    fun setActive(active: Boolean) {
        externalJob?.cancel()
        externalJob = if (active) viewModelScope.launch { external.codes.collect { onCode(it) } } else null
    }
    /** Entrada ya registrada que todavía se puede revertir. */
    private var revertible: ScanOutcome.Access? = null
    private var pendingRegistration: RegistrationPayload? = null

    private val guard: String get() = auth.currentGuardName()

    fun onCode(raw: String) {
        val now = System.currentTimeMillis()
        if (!debouncer.accept(raw, now) || _ui.value.busy) return
        // Con un resultado en pantalla solo se acepta otro código durante la ventana de una entrada
        // permitida: el siguiente alumno de la fila no espera (la anterior ya quedó registrada).
        if (_ui.value.result != null && revertible == null) return
        undoJob?.cancel()
        revertible = null
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            val result = try {
                when (val o = qr.scan(raw, now)) {
                    is ScanOutcome.Access -> {
                        if (o.allowed) {
                            qr.log(o, guard, AccessResult.ALLOWED)
                            revertible = o
                            PanelScanResult.Access(o.toCard(), undoSecondsLeft = UNDO_WINDOW_SEC)
                        } else {
                            qr.log(o, guard, AccessResult.DENIED)
                            PanelScanResult.Access(o.toCard())
                        }
                    }
                    is ScanOutcome.Registration -> registrationResult(o.check)
                    is ScanOutcome.Invalid -> {
                        qr.logRejectedCode(guard, DenialReason.INVALID_QR)
                        PanelScanResult.Access(ScanCardModel.denied(DenialReason.INVALID_QR, now))
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("ScanViewModel", "Fallo al procesar el código", e)
                PanelScanResult.Access(ScanCardModel.denied(DenialReason.INVALID_QR, now))
            }
            _ui.update { it.copy(busy = false, result = result, registrationPhoto = null) }
            if (revertible != null) startUndoWindow()
            (result as? PanelScanResult.Access)?.card?.takeIf { it.known }?.let(::loadPhoto)
        }
    }

    /** Foto para comparar la cara: primero la de esta caseta y luego, si hay red, la más nueva. */
    private fun loadPhoto(card: ScanCardModel) {
        viewModelScope.launch {
            photos.bitmap(card.matricula)?.let { showPhoto(card, it) }
            photos.refresh(card.matricula)?.let { showPhoto(card, it) }
        }
    }

    private fun showPhoto(card: ScanCardModel, photo: ImageBitmap) = _ui.update { s ->
        val r = s.result as? PanelScanResult.Access
        if (r?.card == card) s.copy(result = r.copy(photo = photo)) else s
    }

    /** El guardia tomó (o descartó, con `null`) la foto del alumno que se está registrando. */
    fun setRegistrationPhoto(photo: CapturedPhoto?) {
        if (pendingRegistration == null) return
        _ui.update { it.copy(registrationPhoto = photo) }
    }

    /** Cuenta regresiva para revertir; al terminar, la tarjeta se cierra (la entrada ya está). */
    private fun startUndoWindow() {
        undoJob?.cancel()
        undoJob = viewModelScope.launch {
            for (left in UNDO_WINDOW_SEC downTo 1) {
                _ui.update { s ->
                    val r = s.result as? PanelScanResult.Access ?: return@update s
                    s.copy(result = r.copy(undoSecondsLeft = left))
                }
                delay(TICK_MS)
            }
            revertible = null
            _ui.update { ScanUi() }
        }
    }

    private fun registrationResult(c: RegistrationCheck): PanelScanResult.Registration = when (c) {
        is RegistrationCheck.Ok -> {
            pendingRegistration = c.payload
            PanelScanResult.Registration(c.payload, PanelScanResult.Registration.Kind.READY, c.previousStatus, c.replacesKey)
        }
        is RegistrationCheck.Blocked -> PanelScanResult.Registration(c.payload, PanelScanResult.Registration.Kind.BLOCKED, c.status)
        is RegistrationCheck.Invalid -> PanelScanResult.Registration(c.payload, PanelScanResult.Registration.Kind.INVALID)
    }

    /** «Listo»: cierra la tarjeta antes de tiempo; la entrada ya está registrada. */
    fun closeEntry() {
        undoJob?.cancel()
        revertible = null
        _ui.update { ScanUi() }
    }

    /** «No permitir» dentro de la ventana: agrega a la bitácora la reversión de esa entrada. */
    fun denyEntry() {
        val o = revertible ?: return
        revertible = null
        undoJob?.cancel()
        // La tarjeta se cierra en el acto: la fila sigue mientras la reversión se guarda.
        _ui.update { ScanUi() }
        viewModelScope.launch {
            qr.log(o, guard, AccessResult.DENIED, REVERSAL_REASON)
            _messages.tryEmit("Entrada revertida · quedó en la bitácora")
        }
    }

    fun approveRegistration() = decideRegistration(approve = true)
    fun rejectRegistration() = decideRegistration(approve = false)

    private fun decideRegistration(approve: Boolean) {
        val p = pendingRegistration ?: return
        val photo = _ui.value.registrationPhoto
        // Sin foto no hay aprobación: el botón está deshabilitado, esto es la red de seguridad.
        if (approve && photo == null) return
        pendingRegistration = null
        _ui.update { it.copy(working = true) }
        viewModelScope.launch {
            // La foto se encola antes que la aprobación: cuando el alumno se entera, ya está en la nube.
            if (approve && photo != null) photos.saveTaken(p.matricula, photo.jpeg)
            students.approveFromRegistration(p, guard, approve)
            _messages.tryEmit(if (approve) "${p.nombre} ya puede entrar con su QR" else "Registro de ${p.nombre} rechazado")
            _ui.update { ScanUi() }
        }
    }

    /** Cierra el resultado y vuelve a escanear. */
    fun dismiss() {
        if (revertible != null) return closeEntry()
        pendingRegistration = null
        _ui.update { ScanUi() }
    }
}
