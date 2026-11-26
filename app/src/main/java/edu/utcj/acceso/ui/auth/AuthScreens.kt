package edu.utcj.acceso.ui.auth

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockPerson
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.utcj.acceso.brand.BrandConfig
import edu.utcj.acceso.data.auth.Account
import edu.utcj.acceso.data.auth.AccountRepository
import edu.utcj.acceso.data.auth.GuardEligibility
import edu.utcj.acceso.data.auth.SignInOutcome
import edu.utcj.acceso.data.device.DeviceRole
import edu.utcj.acceso.data.device.DeviceStore
import edu.utcj.acceso.data.repository.AuthRepository
import edu.utcj.acceso.data.repository.SettingsRepository
import edu.utcj.acceso.data.repository.StudentRepository
import edu.utcj.acceso.ui.components.AlertBanner
import edu.utcj.acceso.ui.components.AppCard
import edu.utcj.acceso.ui.components.AppTextField
import edu.utcj.acceso.ui.components.BrandLogo
import edu.utcj.acceso.ui.components.ConfirmDialog
import edu.utcj.acceso.ui.components.CornerPlecas
import edu.utcj.acceso.ui.components.GuardIllustration
import edu.utcj.acceso.ui.components.InstitutionalHeaderArt
import edu.utcj.acceso.ui.components.InstitutionalTopBar
import edu.utcj.acceso.ui.components.LinkButton
import edu.utcj.acceso.ui.components.PasswordField
import edu.utcj.acceso.ui.components.PrimaryButton
import edu.utcj.acceso.ui.components.SecondaryButton
import edu.utcj.acceso.ui.components.SkeletonBlock
import edu.utcj.acceso.ui.components.StudentIllustration
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.navigation.Routes
import edu.utcj.acceso.ui.student.PrivacyNoticeText
import edu.utcj.acceso.ui.theme.AppTheme
import edu.utcj.acceso.ui.theme.Spacing
import edu.utcj.acceso.util.findActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/* ====================================================================================
 * Arranque: a qué pantalla va el teléfono según su perfil fijo y la sesión.
 * ==================================================================================== */

/** Resultado de revisar una cuenta contra el perfil del teléfono. */
sealed interface RouteDecision {
    data class Go(val route: String) : RouteDecision
    data class Blocked(val message: String) : RouteDecision
}

class StartRouter @Inject constructor(
    private val device: DeviceStore,
    private val accounts: AccountRepository,
    private val auth: AuthRepository,
    private val settings: SettingsRepository,
    private val students: StudentRepository
) {
    /** Pantalla al abrir la app. Sin sesión → login; el perfil fijo decide lo demás. */
    suspend fun startRoute(): String {
        val account = accounts.current()
        return when (device.role.value) {
            null -> if (account != null) Routes.PROFILE_SELECT else Routes.LOGIN
            DeviceRole.GUARD -> if (auth.knownGuards().isNotEmpty()) Routes.GUARD_UNLOCK else Routes.LOGIN
            DeviceRole.STUDENT -> if (account != null) studentHome(account) ?: Routes.LOGIN else Routes.LOGIN
        }
    }

    /** Después de iniciar sesión: si el teléfono ya tiene perfil, la cuenta debe tener permiso para él. */
    suspend fun afterSignIn(account: Account): RouteDecision = when (device.role.value) {
        null -> RouteDecision.Go(Routes.PROFILE_SELECT)
        DeviceRole.STUDENT -> studentHome(account)?.let { RouteDecision.Go(it) } ?: blocked(DeviceRole.STUDENT)
        DeviceRole.GUARD -> guardRoute(account) ?: blocked(DeviceRole.GUARD)
    }

    /** Ruta del alumno: credencial si ya registró este pase en el teléfono, si no, registro. */
    suspend fun studentHome(account: Account): String? {
        val mat = accounts.studentMatricula(account) ?: return null
        val registered = settings.getRememberedStudent() == mat && students.get(mat) != null
        if (!registered) settings.setRememberedStudent(null)
        return if (registered) Routes.STUDENT_HOME else Routes.STUDENT_REGISTER
    }

    /** Guardia activo: crea su PIN si es su primer turno en este teléfono; si no, lo pide. */
    suspend fun guardRoute(account: Account): RouteDecision.Go? =
        when (accounts.guardEligibility(account)) {
            is GuardEligibility.Active ->
                RouteDecision.Go(if (auth.hasPin(account.uid)) Routes.GUARD_UNLOCK else Routes.GUARD_PIN_SETUP)
            else -> null
        }

    private fun blocked(role: DeviceRole): RouteDecision.Blocked {
        accounts.signOut()
        return RouteDecision.Blocked(
            "Este teléfono está configurado para ${role.labelEs}. Esa cuenta no tiene permiso para usarlo así."
        )
    }
}

@HiltViewModel
class StartViewModel @Inject constructor(private val router: StartRouter) : ViewModel() {
    suspend fun startRoute(): String = router.startRoute()
}

/* ====================================================================================
 * Iniciar sesión
 * ==================================================================================== */

data class LoginUi(
    val busy: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val showGuardForm: Boolean = false,
    val email: String = "",
    val password: String = ""
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val accounts: AccountRepository,
    private val router: StartRouter
) : ViewModel() {
    private val _ui = MutableStateFlow(LoginUi())
    val ui: StateFlow<LoginUi> = _ui.asStateFlow()

    private val _go = MutableStateFlow<String?>(null)
    val go: StateFlow<String?> = _go.asStateFlow()

    fun onEmail(v: String) = _ui.update { it.copy(email = v.take(120), error = null) }
    fun onPassword(v: String) = _ui.update { it.copy(password = v.take(128), error = null) }
    fun toggleGuardForm() = _ui.update { it.copy(showGuardForm = !it.showGuardForm, error = null, info = null) }
    fun consumeNavigation() { _go.value = null }

    fun microsoft(activity: Activity) = run { accounts.signInWithMicrosoft(activity) }

    fun emailSignIn() = run { accounts.signInWithEmail(_ui.value.email, _ui.value.password) }

    fun forgotPassword() {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, error = null) }
            val msg = accounts.sendPasswordReset(_ui.value.email)
            _ui.update { it.copy(busy = false, info = msg) }
        }
    }

    private fun run(signIn: suspend () -> SignInOutcome) {
        if (_ui.value.busy) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, error = null, info = null) }
            when (val outcome = signIn()) {
                SignInOutcome.Success -> {
                    val account = accounts.current()
                    when (val d = account?.let { router.afterSignIn(it) }) {
                        is RouteDecision.Go -> _go.value = d.route
                        is RouteDecision.Blocked -> _ui.update { it.copy(error = d.message) }
                        null -> _ui.update { it.copy(error = "No pudimos leer tu cuenta. Intenta de nuevo.") }
                    }
                }
                SignInOutcome.Cancelled -> Unit
                is SignInOutcome.Failed -> _ui.update { it.copy(error = outcome.userMessage) }
            }
            _ui.update { it.copy(busy = false, password = "") }
        }
    }
}

@Composable
fun LoginScreen(onNavigate: (String) -> Unit, onPrivacy: () -> Unit, vm: LoginViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val go by vm.go.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()
    LaunchedEffect(go) { go?.let { vm.consumeNavigation(); onNavigate(it) } }
    LoginContent(
        ui = ui,
        onMicrosoft = { activity?.let(vm::microsoft) },
        onToggleGuard = vm::toggleGuardForm,
        onEmail = vm::onEmail,
        onPassword = vm::onPassword,
        onEmailSignIn = vm::emailSignIn,
        onForgot = vm::forgotPassword,
        onPrivacy = onPrivacy
    )
}

/** Inicio de sesión: franja marina con el logotipo, bloque gráfico y «Credencial Digital». */
@Composable
fun LoginContent(
    ui: LoginUi,
    onMicrosoft: () -> Unit,
    onToggleGuard: () -> Unit,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onEmailSignIn: () -> Unit,
    onForgot: () -> Unit,
    onPrivacy: () -> Unit
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            InstitutionalBand()
            InstitutionalHeaderArt(height = 120.dp)
            Column(
                Modifier.widthIn(max = 480.dp).padding(horizontal = Spacing.xl, vertical = Spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Credencial Digital",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    "Tu pase de entrada a la UTCJ, en tu teléfono.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(Spacing.xl))
                ui.error?.let {
                    AlertBanner(title = "No se pudo entrar", message = it, tone = Tone.Danger, icon = Icons.Rounded.WarningAmber)
                    Spacer(Modifier.height(Spacing.lg))
                }
                ui.info?.let {
                    AlertBanner(title = "Revisa tu correo", message = it, tone = Tone.Info, icon = Icons.Rounded.Email)
                    Spacer(Modifier.height(Spacing.lg))
                }
                PrimaryButton(
                    "Iniciar sesión con tu cuenta UTCJ",
                    onClick = onMicrosoft,
                    loading = ui.busy && !ui.showGuardForm,
                    enabled = !ui.busy,
                    icon = Icons.AutoMirrored.Rounded.Login,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    "Alumnos: ${BrandConfig.STUDENT_EMAIL_PREFIX} + tu matrícula @${BrandConfig.STUDENT_EMAIL_DOMAIN}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(Spacing.lg))
                LinkButton(
                    if (ui.showGuardForm) "Ocultar acceso de personal externo" else "Personal de seguridad externo",
                    onClick = onToggleGuard
                )
                if (ui.showGuardForm) {
                    GuardEmailForm(ui, onEmail, onPassword, onEmailSignIn, onForgot)
                }
                Spacer(Modifier.height(Spacing.xl))
                Text(
                    "Al iniciar sesión aceptas el",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinkButton("Aviso de privacidad", onClick = onPrivacy)
            }
        }
    }
}

/** Franja superior oscura con el logotipo de siglas y el nombre de la institución. */
@Composable
private fun InstitutionalBand() {
    Surface(color = AppTheme.extended.topBar, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandLogo(size = 56.dp)
            Spacer(Modifier.width(Spacing.md))
            Text(
                BrandConfig.INSTITUTION_NAME,
                style = MaterialTheme.typography.titleMedium,
                color = AppTheme.extended.onTopBar,
                modifier = Modifier.weight(1f)
            )
            CornerPlecas(width = 36.dp, height = 56.dp, mirrored = true)
        }
    }
}

@Composable
private fun GuardEmailForm(
    ui: LoginUi,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onEmailSignIn: () -> Unit,
    onForgot: () -> Unit
) {
    AppCard(Modifier.fillMaxWidth().padding(top = Spacing.sm)) {
        Text("Cuentas de personal externo", style = MaterialTheme.typography.titleMedium)
        Text(
            "Las crea el administrador. Si no tienes una, pídesela; aquí no hay registro.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(Spacing.md))
        AppTextField(
            value = ui.email, onValueChange = onEmail, label = "Correo",
            leadingIcon = Icons.Rounded.Email, keyboardType = KeyboardType.Email
        )
        Spacer(Modifier.height(Spacing.sm))
        PasswordField(
            value = ui.password, onValueChange = onPassword, label = "Contraseña",
            imeAction = ImeAction.Done, onImeAction = onEmailSignIn
        )
        Spacer(Modifier.height(Spacing.md))
        SecondaryButton(
            "Entrar como personal externo",
            onClick = onEmailSignIn,
            enabled = !ui.busy,
            icon = Icons.Rounded.Lock,
            modifier = Modifier.fillMaxWidth()
        )
        LinkButton("¿Olvidaste tu contraseña?", onClick = onForgot)
    }
}

/* ====================================================================================
 * Elegir perfil (solo la primera vez)
 * ==================================================================================== */

/** Estado de una tarjeta de perfil. */
sealed interface ProfileOption {
    data object Checking : ProfileOption
    data object Allowed : ProfileOption
    data class Locked(val reason: String) : ProfileOption
}

data class ProfileSelectUi(
    val account: Account? = null,
    val student: ProfileOption = ProfileOption.Checking,
    val guard: ProfileOption = ProfileOption.Checking,
    val confirming: DeviceRole? = null,
    val error: String? = null
)

@HiltViewModel
class ProfileSelectViewModel @Inject constructor(
    private val accounts: AccountRepository,
    private val device: DeviceStore,
    private val router: StartRouter
) : ViewModel() {
    private val _ui = MutableStateFlow(ProfileSelectUi(account = accounts.current()))
    val ui: StateFlow<ProfileSelectUi> = _ui.asStateFlow()

    private val _go = MutableStateFlow<String?>(null)
    val go: StateFlow<String?> = _go.asStateFlow()

    init {
        viewModelScope.launch {
            val account = accounts.current()
            if (account == null) {
                _go.value = Routes.LOGIN
                return@launch
            }
            val isStudent = accounts.studentMatricula(account) != null
            _ui.update {
                it.copy(student = if (isStudent) ProfileOption.Allowed else ProfileOption.Locked(
                    "Tu cuenta no es de alumno UTCJ (${BrandConfig.STUDENT_EMAIL_PREFIX} + matrícula)."
                ))
            }
            val guard = when (val g = accounts.guardEligibility(account)) {
                is GuardEligibility.Active -> ProfileOption.Allowed
                GuardEligibility.NotGuard, GuardEligibility.Inactive ->
                    ProfileOption.Locked("Tu cuenta no está dada de alta como guardia.")
                is GuardEligibility.Unknown -> ProfileOption.Locked(g.userMessage)
            }
            _ui.update { it.copy(guard = guard) }
        }
    }

    fun ask(role: DeviceRole) = _ui.update { it.copy(confirming = role) }
    fun dismiss() = _ui.update { it.copy(confirming = null) }
    fun consumeNavigation() { _go.value = null }

    fun confirm() {
        val role = _ui.value.confirming ?: return
        _ui.update { it.copy(confirming = null) }
        viewModelScope.launch {
            val account = accounts.current() ?: run { _go.value = Routes.LOGIN; return@launch }
            device.lockRole(role)
            when (val d = router.afterSignIn(account)) {
                is RouteDecision.Go -> _go.value = d.route
                is RouteDecision.Blocked -> _ui.update { it.copy(error = d.message) }
            }
        }
    }

    fun signOut() {
        accounts.signOut()
        _go.value = Routes.LOGIN
    }
}

@Composable
fun ProfileSelectScreen(onNavigate: (String) -> Unit, vm: ProfileSelectViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val go by vm.go.collectAsStateWithLifecycle()
    LaunchedEffect(go) { go?.let { vm.consumeNavigation(); onNavigate(it) } }
    ProfileSelectContent(ui, onChoose = vm::ask, onConfirm = vm::confirm, onDismiss = vm::dismiss, onSignOut = vm::signOut)
}

@Composable
fun ProfileSelectContent(
    ui: ProfileSelectUi,
    onChoose: (DeviceRole) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit
) {
    Scaffold(
        topBar = { InstitutionalTopBar(title = "Elige tu perfil") },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.xl, vertical = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                Text(
                    "¿Cómo vas a usar Acceso UTCJ?",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() }
                )
                ui.account?.let {
                    Text("Entraste como ${it.email}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ui.error?.let { AlertBanner(title = "No se pudo continuar", message = it, tone = Tone.Danger, icon = Icons.Rounded.WarningAmber) }
                ProfileCard(
                    title = "Soy alumno",
                    body = "Tu credencial y tu código de acceso en el teléfono.",
                    option = ui.student,
                    illustration = { StudentIllustration(Modifier.size(88.dp)) },
                    onClick = { onChoose(DeviceRole.STUDENT) }
                )
                ProfileCard(
                    title = "Soy guardia",
                    body = "Escanear códigos, aprobar registros y llevar la bitácora de la caseta.",
                    option = ui.guard,
                    illustration = { GuardIllustration(Modifier.size(88.dp)) },
                    onClick = { onChoose(DeviceRole.GUARD) }
                )
                LinkButton("Usar otra cuenta", onClick = onSignOut, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
    ui.confirming?.let { role ->
        ConfirmDialog(
            title = "¿Usar este teléfono como ${role.labelEs}?",
            message = "Este teléfono quedará como ${role.labelEs}. No podrás cambiarlo después, salvo restableciendo el dispositivo (se borra todo lo guardado en él).",
            confirmText = "Sí, como ${role.labelEs}",
            onConfirm = onConfirm,
            onDismiss = onDismiss,
            icon = Icons.Rounded.PhoneAndroid
        )
    }
}

@Composable
private fun ProfileCard(
    title: String,
    body: String,
    option: ProfileOption,
    illustration: @Composable () -> Unit,
    onClick: () -> Unit
) {
    val enabled = option is ProfileOption.Allowed
    AppCard(Modifier.fillMaxWidth(), onClick = if (enabled) onClick else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(88.dp), contentAlignment = Alignment.Center) { illustration() }
            Spacer(Modifier.width(Spacing.lg))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(Spacing.xs))
                when (option) {
                    ProfileOption.Checking -> SkeletonBlock(Modifier.fillMaxWidth(0.8f))
                    ProfileOption.Allowed -> Text(body, style = MaterialTheme.typography.bodyMedium)
                    is ProfileOption.Locked -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.LockPerson, contentDescription = "Bloqueado",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(Spacing.xs))
                        Text(option.reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/* ====================================================================================
 * Aviso de privacidad (enlace del inicio de sesión)
 * ==================================================================================== */

@Composable
fun PrivacyNoticeScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = { InstitutionalTopBar(title = "Aviso de privacidad", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.xl, vertical = Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PrivacyNoticeText(Modifier.widthIn(max = 640.dp))
        }
    }
}
