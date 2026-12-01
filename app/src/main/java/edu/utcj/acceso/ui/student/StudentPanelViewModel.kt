package edu.utcj.acceso.ui.student

import android.app.Activity
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.utcj.acceso.data.auth.AccountRepository
import edu.utcj.acceso.data.auth.SignInOutcome
import edu.utcj.acceso.data.device.DeviceResetter
import edu.utcj.acceso.data.notices.Notice
import edu.utcj.acceso.data.photo.StudentPhotoRepository
import edu.utcj.acceso.data.notices.NoticeRepository
import edu.utcj.acceso.data.remote.CloudPass
import edu.utcj.acceso.data.remote.HistoryResult
import edu.utcj.acceso.data.remote.StudentCloudAccount
import edu.utcj.acceso.data.remote.StudentCloudState
import edu.utcj.acceso.data.remote.StudentHistory
import edu.utcj.acceso.data.repository.SettingsRepository
import edu.utcj.acceso.data.repository.StudentRepository
import edu.utcj.acceso.data.time.ServerClock
import edu.utcj.acceso.domain.model.ConsentRecord
import edu.utcj.acceso.domain.model.Student
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.domain.qr.QrCrypto
import edu.utcj.acceso.domain.qr.QrKeyStore
import edu.utcj.acceso.domain.qr.QrSigner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Base64
import javax.inject.Inject

/**
 * Código de acceso vigente.
 * @param secondsToRenew cuenta regresiva hasta el siguiente código (no hasta que venza).
 * @param generation sube con cada código nuevo: TalkBack anuncia «Código renovado» solo entonces.
 */
data class QrUi(val image: ImageBitmap, val secondsToRenew: Int, val renewEverySeconds: Int, val generation: Int = 0)

/** Secciones de la barra inferior del alumno. */
enum class StudentSection(val label: String) {
    CREDENTIAL("Credencial"), NEWS("Noticias"), NOTICES("Avisos"), PROFILE("Perfil")
}

/** Estado del historial de entradas en Perfil. */
sealed interface HistoryUi {
    data object Loading : HistoryUi
    data class Ready(val result: HistoryResult) : HistoryUi
}

private const val QR_TICK_MS = 250L

/**
 * Todo el panel del alumno salvo Noticias: credencial (QR firmado), avisos y perfil.
 * La activación llega sola por la cuenta UTCJ: la caseta aprueba y la nube avisa a este teléfono.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StudentPanelViewModel @Inject constructor(
    private val students: StudentRepository,
    private val settings: SettingsRepository,
    private val keys: QrKeyStore,
    private val cloudAccount: StudentCloudAccount,
    private val accounts: AccountRepository,
    private val notices: NoticeRepository,
    private val history: StudentHistory,
    private val clock: ServerClock,
    private val resetter: DeviceResetter,
    private val photos: StudentPhotoRepository
) : ViewModel() {
    val matricula: String? = settings.getRememberedStudent()

    /** Llave pública de este teléfono en Base64; `null` hasta que se lee del Keystore. */
    private val localKey = MutableStateFlow<LocalKey?>(null)

    val cloud: StateFlow<StudentCloudState> = localKey.filterNotNull()
        .flatMapLatest { key -> matricula?.let { cloudAccount.state(it, key.base64) } ?: flowOf(StudentCloudState.Disabled) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            if (cloudAccount.isEnabled) StudentCloudState.Working else StudentCloudState.Disabled
        )

    val student: StateFlow<Student?> = (matricula?.let { students.observe(it) } ?: flowOf(null))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Cambió el aviso de privacidad desde que lo aceptó (p. ej. 3.0.0: foto de credencial). */
    val needsConsent: StateFlow<Boolean> = student
        .map { it != null && it.consentVersion != ConsentRecord.CURRENT_VERSION }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _photo = MutableStateFlow<ImageBitmap?>(null)
    /** Foto de credencial (la toma el guardia); se guarda aquí para verla sin internet. */
    val photo: StateFlow<ImageBitmap?> = _photo.asStateFlow()

    private val _hasKey = MutableStateFlow(true)
    val hasKey: StateFlow<Boolean> = _hasKey.asStateFlow()

    /** Ya lo aprobó una caseta con la llave de ESTE teléfono (se recuerda sin internet). */
    private val _activated = MutableStateFlow(settings.isStudentMarkedApproved())

    /** Estatus que muestra la credencial: el de la nube si es de este teléfono; si no, el local. */
    val status: StateFlow<StudentStatus> = combine(student, cloud, _activated) { s, c, activated ->
        val decided = ((c as? StudentCloudState.Linked)?.pass as? CloudPass.Decided)?.takeIf { it.keyMatches }
        when {
            decided != null -> decided.status
            s?.status?.allowsAccess() == true || activated -> StudentStatus.APPROVED
            else -> s?.status ?: StudentStatus.PENDING
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, if (_activated.value) StudentStatus.APPROVED else StudentStatus.PENDING)

    private val _registrationQr = MutableStateFlow<ImageBitmap?>(null)
    val registrationQr: StateFlow<ImageBitmap?> = _registrationQr.asStateFlow()

    private val _accessQr = MutableStateFlow<QrUi?>(null)
    val accessQr: StateFlow<QrUi?> = _accessQr.asStateFlow()

    val noticeList: StateFlow<List<Notice>> = notices.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val unreadNotices: StateFlow<Int> = notices.unreadCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _history = MutableStateFlow<HistoryUi>(HistoryUi.Loading)
    val historyUi: StateFlow<HistoryUi> = _history.asStateFlow()

    val clockOffsetMs: StateFlow<Long?> = clock.offsetMs

    private val _cloudSigningIn = MutableStateFlow(false)
    val cloudSigningIn: StateFlow<Boolean> = _cloudSigningIn.asStateFlow()
    private val _cloudError = MutableStateFlow<String?>(null)
    val cloudError: StateFlow<String?> = _cloudError.asStateFlow()

    private var signer: QrSigner? = null
    private var accessJob: Job? = null

    init {
        viewModelScope.launch {
            val mat = matricula ?: return@launch
            signer = withContext(Dispatchers.Default) { runCatching { keys.get(mat) }.getOrNull() }
            _hasKey.value = signer != null
            localKey.value = LocalKey(signer?.publicKey?.let { Base64.getEncoder().encodeToString(it) })
            buildRegistrationQr(students.get(mat))
        }
        // La caseta decidió sobre ESTE teléfono: se activa (o se bloquea) solo y queda un aviso.
        viewModelScope.launch {
            cloud.collect { state ->
                val pass = ((state as? StudentCloudState.Linked)?.pass as? CloudPass.Decided) ?: return@collect
                if (!pass.keyMatches) return@collect
                if (pass.status.allowsAccess() && !_activated.value) {
                    settings.setStudentMarkedApproved(true)
                    _activated.value = true
                }
                notices.onStatusDecided(pass.status, pass.approvedAtMs ?: System.currentTimeMillis())
            }
        }
        viewModelScope.launch { notices.institutionalUpdates().collect { notices.saveInstitutional(it) } }
        matricula?.let { mat ->
            viewModelScope.launch { _photo.value = photos.bitmap(mat) }
            // Con la cuenta UTCJ se baja la foto; cada decisión de la caseta puede traer una nueva.
            viewModelScope.launch {
                cloud.filterIsInstance<StudentCloudState.Linked>().map { it.pass }.distinctUntilChanged().collect {
                    _photo.value = photos.refresh(mat)
                }
            }
        }
        refreshHistory()
        viewModelScope.launch { clock.refresh() }
    }

    private suspend fun buildRegistrationQr(s: Student?) {
        val sg = signer ?: return
        val st = s ?: return
        _registrationQr.value = withContext(Dispatchers.Default) {
            val ts = st.consentTimestampMs.takeIf { it > 0 } ?: System.currentTimeMillis()
            val raw = QrCrypto.registrationQr(
                sg, st.matricula, st.nombre, st.carrera, st.correo,
                st.consentVersion.ifBlank { ConsentRecord.CURRENT_VERSION }, ts
            )
            QrRenderer.render(raw).asImageBitmap()
        }
    }

    /**
     * Genera el código de acceso y lo renueva cada [SettingsRepository.STUDENT_QR_RENEW_SEC] s.
     * Cada código vale [SettingsRepository.STUDENT_QR_VALIDITY_SEC] s: el que se mostró al final
     * del ciclo aún sirve mientras el guardia lo escanea.
     */
    fun startAccessQr() {
        val mat = matricula ?: return
        val sg = signer ?: return
        if (accessJob?.isActive == true) return
        accessJob = viewModelScope.launch {
            val validity = SettingsRepository.STUDENT_QR_VALIDITY_SEC
            val renewEvery = SettingsRepository.STUDENT_QR_RENEW_SEC
            var generation = 0
            while (isActive) {
                val now = System.currentTimeMillis()
                val image = withContext(Dispatchers.Default) {
                    QrRenderer.render(QrCrypto.accessQr(sg, mat, validity, now)).asImageBitmap()
                }
                val renewAt = now / 1000 * 1000 + renewEvery * 1000L
                while (isActive) {
                    val left = ((renewAt - System.currentTimeMillis() + 999) / 1000).toInt()
                    if (left <= 0) break
                    _accessQr.value = QrUi(image, left, renewEvery, generation)
                    delay(QR_TICK_MS)
                }
                generation++
            }
        }
    }

    fun stopAccessQr() {
        accessJob?.cancel()
        accessJob = null
        _accessQr.value = null
    }

    fun refreshHistory() {
        val mat = matricula ?: return
        viewModelScope.launch {
            _history.value = HistoryUi.Loading
            val result = history.recent(mat)
            if (result is HistoryResult.Loaded) notices.onHistory(result.entries)
            _history.value = HistoryUi.Ready(result)
        }
    }

    /** Acepta el aviso vigente; el QR de registro se rehace con la versión nueva. */
    fun acceptConsent() {
        val mat = matricula ?: return
        viewModelScope.launch {
            students.acceptConsent(mat)
            buildRegistrationQr(students.get(mat))
        }
    }

    fun markNoticesRead() {
        viewModelScope.launch { notices.markAllRead() }
    }

    fun signInCloud(activity: Activity) {
        if (_cloudSigningIn.value) return
        viewModelScope.launch {
            _cloudSigningIn.value = true
            _cloudError.value = null
            when (val outcome = accounts.signInWithMicrosoft(activity)) {
                is SignInOutcome.Failed -> _cloudError.value = outcome.userMessage
                SignInOutcome.Cancelled, SignInOutcome.Success -> Unit
            }
            _cloudSigningIn.value = false
            refreshHistory()
        }
    }

    /** Cierra la sesión: la llave y el registro se conservan para volver a entrar. */
    fun signOut() {
        stopAccessQr()
        accounts.signOut()
        settings.setRememberedStudent(null)
    }

    /** Borra todo lo de este teléfono (llave, datos, perfil fijo) y vuelve al inicio. */
    fun resetDevice(onDone: () -> Unit) {
        stopAccessQr()
        viewModelScope.launch {
            resetter.reset()
            onDone()
        }
    }
}

/** Envoltorio para distinguir «llave aún no leída» (`null` afuera) de «no hay llave» (`base64 == null`). */
private data class LocalKey(val base64: String?)
