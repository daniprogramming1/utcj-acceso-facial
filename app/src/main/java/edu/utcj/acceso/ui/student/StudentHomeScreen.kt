package edu.utcj.acceso.ui.student

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.utcj.acceso.brand.BrandConfig
import edu.utcj.acceso.data.remote.CloudPass
import edu.utcj.acceso.data.auth.AccountRepository
import edu.utcj.acceso.data.auth.SignInOutcome
import edu.utcj.acceso.data.remote.StudentCloudAccount
import edu.utcj.acceso.data.remote.StudentCloudState
import edu.utcj.acceso.data.repository.SettingsRepository
import edu.utcj.acceso.data.repository.StudentRepository
import edu.utcj.acceso.domain.model.ConsentRecord
import edu.utcj.acceso.domain.model.Student
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.domain.qr.QrCrypto
import edu.utcj.acceso.domain.qr.QrKeyStore
import edu.utcj.acceso.domain.qr.QrSigner
import edu.utcj.acceso.domain.time.DayPhase
import edu.utcj.acceso.domain.time.horizonProgress
import edu.utcj.acceso.ui.components.AccesoTopBar
import edu.utcj.acceso.ui.components.AlertBanner
import edu.utcj.acceso.ui.components.AppCard
import edu.utcj.acceso.ui.components.BrandLogo
import edu.utcj.acceso.ui.components.ConfirmDialog
import edu.utcj.acceso.ui.components.DetailRow
import edu.utcj.acceso.ui.components.HorizonBand
import edu.utcj.acceso.ui.components.LinkButton
import edu.utcj.acceso.ui.components.PassCard
import edu.utcj.acceso.ui.components.PrimaryButton
import edu.utcj.acceso.ui.components.SecondaryButton
import edu.utcj.acceso.ui.components.SectionHeader
import edu.utcj.acceso.ui.components.StatusPill
import edu.utcj.acceso.ui.components.TonalButton
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.components.labelEs
import edu.utcj.acceso.ui.components.screenHorizontalPadding
import edu.utcj.acceso.ui.components.tone
import edu.utcj.acceso.ui.theme.AppTheme
import edu.utcj.acceso.ui.theme.AppType
import edu.utcj.acceso.ui.theme.Motion
import edu.utcj.acceso.ui.theme.Spacing
import edu.utcj.acceso.util.MaxBrightnessEffect
import edu.utcj.acceso.util.TimeUtil
import edu.utcj.acceso.util.findActivity
import edu.utcj.acceso.util.isCompactWidth
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** QR de acceso vigente con su cuenta regresiva. */
data class QrUi(val image: ImageBitmap, val secondsLeft: Int, val totalSeconds: Int)

/** Modos del pase del alumno. */
enum class StudentQrTab(val label: String) { ACCESS("QR de acceso"), REGISTRATION("QR de registro") }

private const val QR_TICK_MS = 250L

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StudentHomeViewModel @Inject constructor(
    private val students: StudentRepository,
    private val settings: SettingsRepository,
    private val keys: QrKeyStore,
    private val cloudAccount: StudentCloudAccount,
    private val accounts: AccountRepository
) : ViewModel() {
    val matricula: String? = settings.getRememberedStudent()

    /** Llave pública de este teléfono en Base64; `null` hasta que se lee del Keystore. */
    private val localKey = MutableStateFlow<LocalKey?>(null)

    /** Cuenta Microsoft del alumno y lo que dice la nube de su pase. */
    val cloud: StateFlow<StudentCloudState> = localKey.filterNotNull()
        .flatMapLatest { key -> matricula?.let { cloudAccount.state(it, key.base64) } ?: flowOf(StudentCloudState.Disabled) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            if (cloudAccount.isEnabled) StudentCloudState.Working else StudentCloudState.Disabled
        )

    private val _cloudSigningIn = MutableStateFlow(false)
    val cloudSigningIn: StateFlow<Boolean> = _cloudSigningIn.asStateFlow()

    private val _cloudError = MutableStateFlow<String?>(null)
    val cloudError: StateFlow<String?> = _cloudError.asStateFlow()

    val student: StateFlow<Student?> = (matricula?.let { students.observe(it) } ?: flowOf(null))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _hasKey = MutableStateFlow(true)
    val hasKey: StateFlow<Boolean> = _hasKey.asStateFlow()

    private val _tab = MutableStateFlow(if (settings.isStudentMarkedApproved()) StudentQrTab.ACCESS else StudentQrTab.REGISTRATION)
    val tab: StateFlow<StudentQrTab> = _tab.asStateFlow()

    /** El alumno tocó «Ya me aprobaron» (su teléfono no se entera de la aprobación del guardia). */
    private val _markedApproved = MutableStateFlow(settings.isStudentMarkedApproved())
    val markedApproved: StateFlow<Boolean> = _markedApproved.asStateFlow()

    private val _registrationQr = MutableStateFlow<ImageBitmap?>(null)
    val registrationQr: StateFlow<ImageBitmap?> = _registrationQr.asStateFlow()

    private val _accessQr = MutableStateFlow<QrUi?>(null)
    val accessQr: StateFlow<QrUi?> = _accessQr.asStateFlow()

    private var signer: QrSigner? = null
    private var accessJob: Job? = null

    init {
        viewModelScope.launch {
            val mat = matricula ?: return@launch
            signer = withContext(Dispatchers.Default) { runCatching { keys.get(mat) }.getOrNull() }
            _hasKey.value = signer != null
            localKey.value = LocalKey(signer?.publicKey?.let { Base64.getEncoder().encodeToString(it) })
            val s = students.get(mat)
            // Mismo equipo que el guardia (demo) o aprobado: abrir directo en el QR de acceso.
            if (s?.status?.allowsAccess() == true) _tab.value = StudentQrTab.ACCESS
            buildRegistrationQr(s)
        }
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

    init {
        // La caseta aprobó ESTE teléfono: el pase se activa solo, sin «Ya me aprobaron».
        viewModelScope.launch {
            cloud.collect { state ->
                val pass = ((state as? StudentCloudState.Linked)?.pass as? CloudPass.Decided) ?: return@collect
                if (pass.status.allowsAccess() && pass.keyMatches && !_markedApproved.value) markApproved()
            }
        }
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
        }
    }

    fun signOutCloud() {
        _cloudError.value = null
        accounts.signOut()
    }

    fun selectTab(t: StudentQrTab) { _tab.value = t }

    fun markApproved() {
        settings.setStudentMarkedApproved(true)
        _markedApproved.value = true
        _tab.value = StudentQrTab.ACCESS
    }

    /** Genera el QR de acceso y lo renueva solo al vencer. */
    fun startAccessQr() {
        val mat = matricula ?: return
        val sg = signer ?: return
        accessJob?.cancel()
        accessJob = viewModelScope.launch {
            val total = SettingsRepository.STUDENT_QR_VALIDITY_SEC
            while (isActive) {
                val now = System.currentTimeMillis()
                val image = withContext(Dispatchers.Default) {
                    QrRenderer.render(QrCrypto.accessQr(sg, mat, total, now)).asImageBitmap()
                }
                val expires = now / 1000 * 1000 + total * 1000L
                while (isActive) {
                    val left = ((expires - System.currentTimeMillis() + 999) / 1000).toInt()
                    if (left <= 0) break
                    _accessQr.value = QrUi(image, left, total)
                    delay(QR_TICK_MS)
                }
            }
        }
    }

    fun stopAccessQr() {
        accessJob?.cancel()
        _accessQr.value = null
    }

    fun signOut() {
        stopAccessQr()
        accounts.signOut()
        settings.setRememberedStudent(null)
    }
}

/** Envoltorio para distinguir «llave aún no leída» (`null` afuera) de «no hay llave» (`base64 == null`). */
private data class LocalKey(val base64: String?)

@Composable
fun StudentHomeScreen(
    onBack: () -> Unit,
    onReRegister: () -> Unit,
    onDeleteData: (String) -> Unit,
    onSignedOut: () -> Unit,
    onNeedAccess: () -> Unit,
    vm: StudentHomeViewModel = hiltViewModel()
) {
    if (vm.matricula == null) {
        LaunchedEffect(Unit) { onNeedAccess() }
        return
    }
    val student by vm.student.collectAsStateWithLifecycle()
    val hasKey by vm.hasKey.collectAsStateWithLifecycle()
    val tab by vm.tab.collectAsStateWithLifecycle()
    val regQr by vm.registrationQr.collectAsStateWithLifecycle()
    val accessQr by vm.accessQr.collectAsStateWithLifecycle()
    val markedApproved by vm.markedApproved.collectAsStateWithLifecycle()
    val cloud by vm.cloud.collectAsStateWithLifecycle()
    val cloudSigningIn by vm.cloudSigningIn.collectAsStateWithLifecycle()
    val cloudError by vm.cloudError.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()
    // El QR de acceso solo se genera mientras ese modo está visible.
    DisposableEffect(tab, hasKey) {
        if (tab == StudentQrTab.ACCESS && hasKey) vm.startAccessQr() else vm.stopAccessQr()
        onDispose { vm.stopAccessQr() }
    }
    MaxBrightnessEffect(enabled = hasKey && (accessQr != null || regQr != null))
    StudentHomeContent(
        matricula = vm.matricula,
        student = student,
        hasKey = hasKey,
        tab = tab,
        registrationQr = regQr,
        accessQr = accessQr,
        registrationDone = markedApproved || student?.status?.allowsAccess() == true,
        // Se recompone con cada tick del QR, así el cielo del pase sigue la hora real.
        nowMs = System.currentTimeMillis(),
        onTab = vm::selectTab,
        onMarkApproved = vm::markApproved,
        onBack = onBack,
        onReRegister = onReRegister,
        onDeleteData = { onDeleteData(vm.matricula) },
        onSignOut = { vm.signOut(); onSignedOut() },
        cloud = cloud,
        cloudSigningIn = cloudSigningIn,
        cloudError = cloudError,
        onCloudSignIn = { activity?.let(vm::signInCloud) },
        onCloudSignOut = vm::signOutCloud
    )
}

@Composable
fun StudentHomeContent(
    matricula: String,
    student: Student?,
    hasKey: Boolean,
    tab: StudentQrTab,
    registrationQr: ImageBitmap?,
    accessQr: QrUi?,
    /** Ya se activó el pase: el QR de registro deja de estar a la vista (queda un enlace). */
    registrationDone: Boolean,
    nowMs: Long,
    onTab: (StudentQrTab) -> Unit,
    onMarkApproved: () -> Unit,
    onBack: () -> Unit,
    onReRegister: () -> Unit,
    onDeleteData: () -> Unit,
    onSignOut: () -> Unit,
    cloud: StudentCloudState = StudentCloudState.Disabled,
    cloudSigningIn: Boolean = false,
    cloudError: String? = null,
    onCloudSignIn: () -> Unit = {},
    onCloudSignOut: () -> Unit = {}
) {
    var confirmSignOut by remember { mutableStateOf(false) }
    val cloudCard: @Composable () -> Unit = {
        CloudAccountCard(
            state = cloud,
            matricula = matricula,
            signingIn = cloudSigningIn,
            signInError = cloudError,
            onSignIn = onCloudSignIn,
            onSignOut = onCloudSignOut,
            onReRegister = onReRegister
        )
    }
    val compact = isCompactWidth()
    Scaffold(
        topBar = {
            AccesoTopBar(title = "Mi acceso", subtitle = "Alumno", onBack = onBack, actions = {
                IconButton(onClick = { confirmSignOut = true }) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Salir de este dispositivo")
                }
            })
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = screenHorizontalPadding(), vertical = Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Greeting(student?.nombre ?: matricula)
            Spacer(Modifier.height(Spacing.lg))
            val pass: @Composable (Modifier) -> Unit = { m ->
                if (!hasKey) MissingKeyCard(onReRegister, m)
                else Column(m, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    // Con el pase activo el QR de registro ya no estorba; solo vuelve si se pide.
                    if (!registrationDone || tab == StudentQrTab.REGISTRATION) QrModeSwitch(tab, onTab)
                    LivePass(student, matricula, tab, registrationQr, accessQr, nowMs, onMarkApproved)
                    if (registrationDone && tab == StudentQrTab.ACCESS) {
                        LinkButton(
                            "¿Te pidieron tu QR de registro?",
                            onClick = { onTab(StudentQrTab.REGISTRATION) },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
            if (compact) {
                Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                    pass(Modifier)
                    cloudCard()
                    DetailsCard(student, onReRegister, onDeleteData)
                }
            } else {
                Row(Modifier.widthIn(max = 1100.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                    pass(Modifier.weight(1f))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                        cloudCard()
                        DetailsCard(student, onReRegister, onDeleteData)
                    }
                }
            }
            Spacer(Modifier.height(Spacing.xxl))
        }
    }
    if (confirmSignOut) {
        ConfirmDialog(
            title = "¿Salir de este dispositivo?",
            message = "Dejarás de ver tu pase en esta pantalla. Tu registro y tu llave se conservan; vuelve con «Ya tengo registro».",
            confirmText = "Salir",
            onConfirm = { confirmSignOut = false; onSignOut() },
            onDismiss = { confirmSignOut = false },
            icon = Icons.AutoMirrored.Rounded.Logout
        )
    }
}

/** Saludo alineado a la izquierda: el pase es el foco, no el avatar. */
@Composable
private fun Greeting(name: String) {
    Column(Modifier.fillMaxWidth().widthIn(max = 1100.dp)) {
        Text("Hola, ${name.substringBefore(' ')}", style = MaterialTheme.typography.headlineLarge)
        Text(
            "Tu pase se renueva solo.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QrModeSwitch(tab: StudentQrTab, onTab: (StudentQrTab) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        StudentQrTab.entries.forEachIndexed { index, t ->
            SegmentedButton(
                selected = tab == t,
                onClick = { onTab(t) },
                shape = SegmentedButtonDefaults.itemShape(index, StudentQrTab.entries.size),
                // La selección usa el color protagonista (terracota), no el acento.
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) { Text(t.label, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun MissingKeyCard(onReRegister: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth()) {
        AlertBanner(
            title = "Este teléfono no tiene tu llave segura",
            message = "Pasa si borraste los datos de la app o cambiaste de teléfono. Regístrate de nuevo y muestra tu nuevo QR de registro al guardia.",
            tone = Tone.Warning,
            icon = Icons.Rounded.Key
        )
        Spacer(Modifier.height(Spacing.lg))
        PrimaryButton("Registrarme de nuevo", onClick = onReRegister, icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth())
    }
}

/**
 * «Pase vivo» (DISEÑO.md §2): tarjeta tipo pase de abordar con el QR y la banda de horizonte
 * que avanza con la cuenta regresiva y sigue la hora real de Juárez.
 */
@Composable
fun LivePass(
    student: Student?,
    matricula: String,
    tab: StudentQrTab,
    registrationQr: ImageBitmap?,
    accessQr: QrUi?,
    nowMs: Long,
    onMarkApproved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val blocked = student?.status == StudentStatus.BAJA || student?.status == StudentStatus.SUSPENDIDO
    PassCard(
        modifier.fillMaxWidth(),
        header = { PassHeader(student, matricula) },
        body = {
            if (blocked) {
                AlertBanner(
                    title = "Acceso bloqueado (${student?.status?.labelEs()})",
                    message = "Tu estatus institucional no permite el acceso. Acude a Servicios Escolares.",
                    tone = Tone.Danger,
                    icon = Icons.Rounded.Warning,
                    modifier = Modifier.padding(bottom = Spacing.lg)
                )
            }
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(tween(Motion.STATE)) togetherWith fadeOut(tween(Motion.TAP)) },
                label = "passMode"
            ) { t ->
                when (t) {
                    StudentQrTab.ACCESS -> AccessPassBody(accessQr, nowMs)
                    StudentQrTab.REGISTRATION -> RegistrationQrPane(student, registrationQr, onMarkApproved)
                }
            }
        }
    )
}

@Composable
private fun PassHeader(student: Student?, matricula: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BrandLogo(size = 22.dp)
        Spacer(Modifier.width(Spacing.sm))
        Text(
            "${BrandConfig.INSTITUTION_SHORT} · PASE DE ENTRADA",
            style = AppType.eyebrow,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        student?.status?.let { StatusPill(it.labelEs(), it.tone()) }
    }
    Spacer(Modifier.height(Spacing.md))
    Text(
        student?.nombre ?: matricula,
        style = MaterialTheme.typography.headlineSmall,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
    Spacer(Modifier.height(Spacing.md))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        PassField("MATRÍCULA", matricula)
        PassField("CARRERA", student?.carrera?.ifBlank { null } ?: "—", Modifier.weight(1f))
    }
}

@Composable
private fun PassField(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = AppType.eyebrow, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.xxs))
        Text(value, style = AppType.passValue, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AccessPassBody(qr: QrUi?, nowMs: Long) {
    val total = qr?.totalSeconds ?: SettingsRepository.STUDENT_QR_VALIDITY_SEC
    val left = qr?.secondsLeft ?: total
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        QrImage(qr?.image, if (qr == null) "Generando tu código QR de acceso" else "Código QR de acceso, vence en $left segundos")
        Spacer(Modifier.height(Spacing.md))
        HorizonBand(
            progress = horizonProgress(left, total),
            phase = DayPhase.ofHour(TimeUtil.hourOfDay(nowMs)),
            label = if (qr == null) "…" else formatLeft(left),
            contentDescription = if (qr == null) "Generando tu pase" else "Pase vivo: se renueva en $left segundos"
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            if (qr == null) "Generando tu pase…" else "Muéstralo al guardia o a la cámara del kiosco. Cada QR sirve una sola vez.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun QrImage(image: ImageBitmap?, description: String) {
    Box(
        Modifier.fillMaxWidth(0.9f).widthIn(max = 320.dp).aspectRatio(1f)
            // El QR siempre va sobre blanco puro para que cualquier cámara lo lea.
            .background(Color.White, MaterialTheme.shapes.medium)
            .padding(Spacing.sm)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (image != null) Image(image, contentDescription = null, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.size(96.dp))
    }
}

@Composable
private fun RegistrationQrPane(student: Student?, image: ImageBitmap?, onMarkApproved: () -> Unit) {
    val approvedHere = student?.status?.allowsAccess() == true
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        StatusPill(
            if (approvedHere) "Acceso activo" else "Pendiente de activación",
            if (approvedHere) Tone.Success else Tone.Warning,
            icon = if (approvedHere) Icons.Rounded.CheckCircle else Icons.Rounded.HowToReg
        )
        Spacer(Modifier.height(Spacing.md))
        QrImage(image, "Código QR de registro")
        Spacer(Modifier.height(Spacing.lg))
        Text(
            if (approvedHere) "Tu acceso ya está activo." else "Muéstrale este QR al guardia para activar tu pase",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            "Solo se muestra una vez, en caseta. Lleva tus datos y tu llave pública; por sí solo no deja entrar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Spacing.lg))
        PrimaryButton("Ya me aprobaron", onClick = onMarkApproved, icon = Icons.Rounded.QrCode2, modifier = Modifier.fillMaxWidth())
    }
}

private fun formatLeft(sec: Int): String = if (sec < 60) "$sec s" else "%d:%02d min".format(sec / 60, sec % 60)

@Composable
private fun DetailsCard(student: Student?, onReRegister: () -> Unit, onDeleteData: () -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        SectionHeader("Mis datos", subtitle = "Solo datos personales · sin fotos ni biometría")
        Spacer(Modifier.height(Spacing.sm))
        DetailRow("Matrícula", student?.matricula ?: "—", icon = Icons.Rounded.Badge)
        HorizontalDivider(color = AppTheme.extended.cardBorder)
        DetailRow("Carrera", student?.carrera?.ifBlank { "—" } ?: "—", icon = Icons.Rounded.School)
        student?.correo?.let {
            HorizontalDivider(color = AppTheme.extended.cardBorder)
            DetailRow("Correo", it, icon = Icons.Rounded.Email)
        }
        HorizontalDivider(color = AppTheme.extended.cardBorder)
        DetailRow(
            "Consentimiento",
            student?.takeIf { it.consentTimestampMs > 0 }?.let { "v${it.consentVersion} · ${TimeUtil.formatShortDate(it.consentTimestampMs)}" } ?: "—",
            icon = Icons.Rounded.Policy
        )
        HorizontalDivider(color = AppTheme.extended.cardBorder)
        DetailRow("Llave segura", "Guardada en este teléfono", icon = Icons.Rounded.Key)
        student?.approvedAtMs?.let {
            HorizontalDivider(color = AppTheme.extended.cardBorder)
            DetailRow("Revisado", TimeUtil.formatShortDate(it), icon = Icons.Rounded.CalendarMonth)
        }
        Spacer(Modifier.height(Spacing.lg))
        TonalButton("Actualizar mis datos", onClick = onReRegister, icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(Spacing.sm))
        SecondaryButton("Eliminar mis datos", onClick = onDeleteData, icon = Icons.Rounded.DeleteOutline, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(Spacing.md))
        AlertBanner(
            title = "Actualizar tus datos crea una llave nueva",
            message = "Tendrás que mostrar otra vez tu QR de registro al guardia.",
            tone = Tone.Info,
            icon = Icons.Rounded.Refresh
        )
    }
}
