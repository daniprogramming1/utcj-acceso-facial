package edu.utcj.acceso.ui.guard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.utcj.acceso.data.auth.AccountRepository
import edu.utcj.acceso.data.auth.GuardEligibility
import edu.utcj.acceso.data.device.DeviceStore
import edu.utcj.acceso.data.repository.AuthRepository
import edu.utcj.acceso.data.security.AuthOutcome
import edu.utcj.acceso.data.security.GuardAuthManager
import edu.utcj.acceso.data.security.KnownGuard
import edu.utcj.acceso.ui.components.AlertBanner
import edu.utcj.acceso.ui.components.AppTextField
import edu.utcj.acceso.ui.components.InstitutionalTopBar
import edu.utcj.acceso.ui.components.LinkButton
import edu.utcj.acceso.ui.components.PasswordField
import edu.utcj.acceso.ui.components.PrimaryButton
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.theme.Spacing
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Texto del bloqueo por intentos («Espera 4 min 12 s»). */
private fun lockMessage(ms: Long): String {
    val s = (ms + 999) / 1000
    return if (s >= 60) "Demasiados intentos. Espera ${s / 60} min ${s % 60} s." else "Demasiados intentos. Espera $s s."
}

private fun outcomeMessage(o: AuthOutcome): String? = when (o) {
    is AuthOutcome.Success -> null
    is AuthOutcome.Error -> o.message
    is AuthOutcome.Locked -> lockMessage(o.remainingMs)
}

/* ====================================================================================
 * Abrir turno (sin internet, con el PIN del guardia)
 * ==================================================================================== */

@HiltViewModel
class GuardUnlockViewModel @Inject constructor(
    private val auth: AuthRepository,
    accounts: AccountRepository,
    device: DeviceStore
) : ViewModel() {
    val guards: List<KnownGuard> = auth.knownGuards()
    val casetaName: String = device.casetaName() ?: "Caseta"
    /** Por defecto, el guardia con sesión en Firebase (el último que entró con su cuenta). */
    val defaultUid: String? = accounts.current()?.uid?.takeIf { uid -> guards.any { it.uid == uid } } ?: guards.firstOrNull()?.uid

    fun unlock(uid: String, pin: String): AuthOutcome = auth.unlock(uid, pin.toCharArray())
}

@Composable
fun GuardUnlockScreen(onUnlocked: () -> Unit, onOtherAccount: () -> Unit, vm: GuardUnlockViewModel = hiltViewModel()) {
    GuardUnlockContent(
        casetaName = vm.casetaName,
        guards = vm.guards,
        defaultUid = vm.defaultUid,
        onUnlock = { uid, pin -> vm.unlock(uid, pin).also { if (it is AuthOutcome.Success) onUnlocked() } },
        onOtherAccount = onOtherAccount
    )
}

@Composable
fun GuardUnlockContent(
    casetaName: String,
    guards: List<KnownGuard>,
    defaultUid: String?,
    onUnlock: (String, String) -> AuthOutcome,
    onOtherAccount: () -> Unit
) {
    var selected by remember { mutableStateOf(defaultUid) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val submit = {
        selected?.let { uid ->
            error = outcomeMessage(onUnlock(uid, pin))
            pin = ""
        }
        Unit
    }
    GuardScaffold(title = casetaName) {
        Text("¿Quién está en turno?", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text(
            "Abre el turno con tu PIN. Funciona aunque no haya internet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            guards.forEach { g ->
                FilterChip(
                    selected = selected == g.uid,
                    onClick = { selected = g.uid; error = null },
                    label = { Text(g.name, style = MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.height(48.dp)
                )
            }
        }
        error?.let { AlertBanner(title = "No se abrió el turno", message = it, tone = Tone.Danger, icon = Icons.Rounded.LockClock) }
        PasswordField(
            value = pin,
            onValueChange = { v -> pin = v.filter(Char::isDigit).take(12); error = null },
            label = "PIN",
            imeAction = ImeAction.Done,
            onImeAction = submit
        )
        PrimaryButton(
            "Abrir turno",
            onClick = submit,
            enabled = selected != null && pin.length >= GuardAuthManager.MIN_PIN_LENGTH,
            icon = Icons.Rounded.Lock,
            modifier = Modifier.fillMaxWidth()
        )
        LinkButton("Entrar con otra cuenta (requiere internet)", onClick = onOtherAccount)
    }
}

/* ====================================================================================
 * Primer turno: crear el PIN (y nombrar la caseta si es la primera vez)
 * ==================================================================================== */

@HiltViewModel
class PinSetupViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val accounts: AccountRepository,
    private val device: DeviceStore
) : ViewModel() {
    var guard by mutableStateOf<KnownGuard?>(null)
        private set
    var problem by mutableStateOf<String?>(null)
        private set
    val needsCasetaName: Boolean = device.casetaName() == null

    init {
        viewModelScope.launch {
            val account = accounts.current()
            if (account == null) {
                problem = "Inicia sesión con tu cuenta de guardia para crear tu PIN."
                return@launch
            }
            guard = when (val e = accounts.guardEligibility(account)) {
                is GuardEligibility.Active -> KnownGuard(account.uid, e.name, account.email)
                is GuardEligibility.Unknown -> { problem = e.userMessage; null }
                else -> { problem = "Tu cuenta no está dada de alta como guardia."; null }
            }
        }
    }

    fun create(pin: String, confirm: String, casetaName: String): String? {
        val g = guard ?: return problem ?: "Espera a que confirmemos tu cuenta."
        if (pin != confirm) return "Los dos PIN no coinciden."
        if (needsCasetaName) {
            if (casetaName.isBlank()) return "Escribe el nombre de esta caseta (por ejemplo, Caseta Norte)."
            device.setCasetaName(casetaName.take(60))
        }
        return outcomeMessage(auth.createPinAndStart(g, pin.toCharArray()))
    }
}

@Composable
fun PinSetupScreen(onDone: () -> Unit, onBack: () -> Unit, vm: PinSetupViewModel = hiltViewModel()) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var caseta by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    GuardScaffold(title = "Tu PIN de guardia", onBack = onBack) {
        Text(
            vm.guard?.let { "Hola, ${it.name.substringBefore(' ')}" } ?: "Crea tu PIN",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            "Con este PIN abrirás tu turno en este teléfono, aunque no haya internet. Usa al menos ${GuardAuthManager.MIN_PIN_LENGTH} números y no lo compartas.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        (vm.problem ?: error)?.let { AlertBanner(title = "Revisa esto", message = it, tone = Tone.Warning, icon = Icons.Rounded.WarningAmber) }
        if (vm.needsCasetaName) {
            AppTextField(
                value = caseta, onValueChange = { caseta = it.take(60); error = null },
                label = "Nombre de esta caseta", leadingIcon = Icons.Rounded.Storefront,
                supportingText = "Así la verá el administrador al activarla. Ej.: Caseta Norte"
            )
        }
        PasswordField(value = pin, onValueChange = { pin = it.filter(Char::isDigit).take(12); error = null }, label = "PIN nuevo", imeAction = ImeAction.Next)
        PasswordField(value = confirm, onValueChange = { confirm = it.filter(Char::isDigit).take(12); error = null }, label = "Repite el PIN")
        PrimaryButton(
            "Guardar PIN y abrir turno",
            onClick = { error = vm.create(pin, confirm, caseta); if (error == null) onDone() },
            enabled = vm.guard != null && pin.length >= GuardAuthManager.MIN_PIN_LENGTH,
            icon = Icons.AutoMirrored.Rounded.Login,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/* ====================================================================================
 * Cambiar PIN y confirmar con PIN (salir del kiosco)
 * ==================================================================================== */

@HiltViewModel
class GuardPinViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {
    val guardName: String get() = auth.currentGuardName()
    fun change(current: String, new: String) = auth.changePin(current.toCharArray(), new.toCharArray())
    fun reauth(pin: String) = auth.requireReauth(pin.toCharArray())
}

@Composable
fun ChangePinScreen(onDone: () -> Unit, onBack: () -> Unit, vm: GuardPinViewModel = hiltViewModel()) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    GuardScaffold(title = "Cambiar PIN", onBack = onBack) {
        Text("PIN de ${vm.guardName}", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        error?.let { AlertBanner(title = "No se cambió el PIN", message = it, tone = Tone.Danger, icon = Icons.Rounded.WarningAmber) }
        PasswordField(value = current, onValueChange = { current = it.filter(Char::isDigit).take(12) }, label = "PIN actual", imeAction = ImeAction.Next)
        PasswordField(value = new, onValueChange = { new = it.filter(Char::isDigit).take(12) }, label = "PIN nuevo", imeAction = ImeAction.Next)
        PasswordField(value = confirm, onValueChange = { confirm = it.filter(Char::isDigit).take(12) }, label = "Repite el PIN nuevo")
        PrimaryButton(
            "Guardar",
            onClick = {
                error = if (new != confirm) "Los dos PIN nuevos no coinciden." else outcomeMessage(vm.change(current, new))
                if (error == null) onDone()
            },
            enabled = current.isNotEmpty() && new.length >= GuardAuthManager.MIN_PIN_LENGTH,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun ReauthScreen(onSuccess: () -> Unit, onBack: () -> Unit, vm: GuardPinViewModel = hiltViewModel()) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val submit = {
        error = outcomeMessage(vm.reauth(pin))
        pin = ""
        if (error == null) onSuccess()
    }
    GuardScaffold(title = "Confirma con tu PIN", onBack = onBack) {
        Text("Solo el guardia en turno puede salir del kiosco.", style = MaterialTheme.typography.bodyLarge)
        error?.let { AlertBanner(title = "PIN no válido", message = it, tone = Tone.Danger, icon = Icons.Rounded.LockClock) }
        PasswordField(value = pin, onValueChange = { pin = it.filter(Char::isDigit).take(12); error = null }, label = "PIN de ${vm.guardName}", onImeAction = submit)
        PrimaryButton("Confirmar", onClick = submit, enabled = pin.isNotEmpty(), modifier = Modifier.fillMaxWidth())
    }
}

/** Estructura común: barra institucional y columna centrada de ancho legible. */
@Composable
private fun GuardScaffold(title: String, onBack: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Scaffold(
        topBar = { InstitutionalTopBar(title = title, onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.xl, vertical = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                content()
                Spacer(Modifier.height(Spacing.lg))
            }
        }
    }
}
