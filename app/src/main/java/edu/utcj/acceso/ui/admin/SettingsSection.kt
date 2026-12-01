package edu.utcj.acceso.ui.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.utcj.acceso.BuildConfigProxy
import edu.utcj.acceso.brand.BrandConfig
import edu.utcj.acceso.data.device.DeviceResetter
import edu.utcj.acceso.data.remote.CasetaLink
import edu.utcj.acceso.data.repository.AuthRepository
import edu.utcj.acceso.data.security.AuthOutcome
import edu.utcj.acceso.ui.components.PasswordField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import edu.utcj.acceso.data.remote.CasetaLinkState
import edu.utcj.acceso.data.repository.SettingsRepository
import edu.utcj.acceso.data.repository.StudentRepository
import edu.utcj.acceso.data.repository.StudentStatusRepository
import edu.utcj.acceso.data.repository.SyncRepository
import edu.utcj.acceso.data.repository.SyncUiState
import edu.utcj.acceso.domain.model.ThemeMode
import edu.utcj.acceso.ui.components.AlertBanner
import edu.utcj.acceso.ui.components.AppCard
import edu.utcj.acceso.ui.components.BrandLogoTile
import edu.utcj.acceso.ui.components.IconBadge
import edu.utcj.acceso.ui.components.SecondaryButton
import edu.utcj.acceso.ui.components.SyncStatusPill
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.theme.Spacing
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import edu.utcj.acceso.domain.qr.GuardPolicy
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Valores de configuración mostrados en pantalla. */
data class SettingsUi(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Vigencia máxima aceptada para un QR de acceso (segundos). */
    val maxQrValiditySec: Int = SettingsRepository.DEFAULT_GUARD_MAX_QR_VALIDITY_SEC,
    val hoursStart: Int = SettingsRepository.DEFAULT_HOURS_START,
    val hoursEnd: Int = SettingsRepository.DEFAULT_HOURS_END,
    val kioskOrientation: SettingsRepository.KioskOrientation = SettingsRepository.KioskOrientation.LANDSCAPE,
    val kioskIdleMs: Long = SettingsRepository.DEFAULT_KIOSK_IDLE_MS,
    val kioskSound: Boolean = true
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val students: StudentRepository,
    private val statusRepo: StudentStatusRepository,
    private val syncRepo: SyncRepository,
    private val casetaLink: CasetaLink,
    private val auth: AuthRepository,
    private val resetter: DeviceResetter
) : ViewModel() {
    /**
     * Restablece el dispositivo tras confirmar el PIN del guardia en turno.
     * @return mensaje de error, o `null` si se restableció.
     */
    suspend fun resetDevice(pin: String): String? = when (val r = auth.requireReauth(pin.toCharArray())) {
        is AuthOutcome.Success -> { resetter.reset(); null }
        is AuthOutcome.Error -> r.message
        is AuthOutcome.Locked -> "Demasiados intentos. Espera unos minutos."
    }

    val sync: StateFlow<SyncUiState?> = syncRepo.observeStatus()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val caseta: StateFlow<CasetaLinkState> = casetaLink.state

    fun refreshCaseta() {
        viewModelScope.launch {
            casetaLink.refresh()
            // Si quedó dada de alta, sube de una vez lo que esperaba en la cola.
            if (casetaLink.linkedStamp != null) syncRepo.triggerSync()
        }
    }

    fun load() = SettingsUi(
        themeMode = settings.themeModeFlow.value,
        maxQrValiditySec = settings.getGuardMaxQrValiditySec(),
        hoursStart = settings.getHoursStart(),
        hoursEnd = settings.getHoursEnd(),
        kioskOrientation = settings.getKioskOrientation(),
        kioskIdleMs = settings.getKioskIdleMs(),
        kioskSound = settings.isScanSoundEnabled()
    )

    fun apply(ui: SettingsUi) {
        settings.setThemeMode(ui.themeMode)
        settings.setGuardMaxQrValiditySec(ui.maxQrValiditySec)
        settings.setHours(ui.hoursStart, ui.hoursEnd)
        settings.setKioskOrientation(ui.kioskOrientation)
        settings.setKioskIdleMs(ui.kioskIdleMs)
        settings.setScanSoundEnabled(ui.kioskSound)
    }

    suspend fun importCsv(input: java.io.InputStream) = students.importStatusFromStream(input)
    suspend fun loadAssets() = statusRepo.refreshFromInstitutionalSource()
    fun syncNow() = syncRepo.triggerSync()
}

@Composable
fun SettingsSection(vm: SettingsViewModel = hiltViewModel()) {
    var ui by remember { mutableStateOf(vm.load()) }
    val sync by vm.sync.collectAsStateWithLifecycle()
    val caseta by vm.caseta.collectAsStateWithLifecycle()
    val actions = LocalAdminActions.current
    val snackbar = remember { SnackbarHostState() }
    var showReset by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val r = runCatching { context.contentResolver.openInputStream(uri)?.use { vm.importCsv(it) } }
                snackbar.showSnackbar(if (r.isSuccess) "Estatus importados desde CSV" else "No se pudo leer el archivo")
            }
        }
    }
    SettingsContent(
        ui = ui,
        sync = sync,
        snackbar = snackbar,
        onChange = { new ->
            ui = new
            vm.apply(new)
        },
        onImportCsv = { picker.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values")) },
        onLoadSample = { scope.launch { vm.loadAssets(); snackbar.showSnackbar("CSV de ejemplo cargado") } },
        onSyncNow = { vm.syncNow(); scope.launch { snackbar.showSnackbar("Sincronización programada") } },
        caseta = caseta,
        onRefreshCaseta = vm::refreshCaseta,
        onCasetaIdCopied = { scope.launch { snackbar.showSnackbar("ID copiado. Pégalo en casetas/ de Firestore") } },
        onChangePassword = actions.onChangePassword,
        onLogout = actions.onLogout,
        onEvalMode = actions.onEvalMode,
        onKiosk = actions.onKiosk,
        onResetDevice = { showReset = true }
    )
    if (showReset) {
        ResetDeviceDialog(
            onConfirm = { pin ->
                scope.launch {
                    val error = vm.resetDevice(pin)
                    if (error == null) {
                        showReset = false
                        actions.onRestart()
                    } else {
                        snackbar.showSnackbar(error)
                    }
                }
            },
            onDismiss = { showReset = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    ui: SettingsUi,
    sync: SyncUiState?,
    snackbar: SnackbarHostState? = null,
    onChange: (SettingsUi) -> Unit,
    onImportCsv: () -> Unit,
    onLoadSample: () -> Unit,
    onSyncNow: () -> Unit,
    onChangePassword: () -> Unit,
    onLogout: () -> Unit,
    onEvalMode: () -> Unit,
    onKiosk: () -> Unit,
    onResetDevice: () -> Unit = {},
    caseta: CasetaLinkState = CasetaLinkState.Disabled,
    onRefreshCaseta: () -> Unit = {},
    onCasetaIdCopied: () -> Unit = {}
) {
    var versionTaps by remember { mutableIntStateOf(0) }
    SectionScaffold(title = "Configuración", snackbarHostState = snackbar) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val twoCol = maxWidth >= 840.dp
            val hPad = if (maxWidth >= 600.dp) Spacing.screenExpanded else Spacing.screenCompact
            val left: @Composable ColumnScope.() -> Unit = {
                AppearanceCard(ui, onChange)
                QrAccessCard(ui, onChange)
                KioskCard(ui, onChange, onKiosk)
                HoursCard(ui, onChange)
            }
            val right: @Composable ColumnScope.() -> Unit = {
                SecurityCard(onChangePassword, onLogout, onResetDevice)
                CasetaNetworkCard(caseta, onRefresh = onRefreshCaseta, onIdCopied = onCasetaIdCopied)
                DataCard(sync, onImportCsv, onLoadSample, onSyncNow)
                AboutCard(onVersionTap = {
                    versionTaps++
                    if (versionTaps >= 7) { versionTaps = 0; onEvalMode() }
                })
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = hPad, vertical = Spacing.sm)
            ) {
                if (twoCol) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.lg), content = left)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.lg), content = right)
                    }
                } else {
                    Column(
                        Modifier.widthIn(max = Spacing.contentMaxWidth).align(Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                    ) { left(); right() }
                }
                Spacer(Modifier.height(Spacing.xxl))
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, icon: ImageVector, tone: Tone, content: @Composable ColumnScope.() -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tone, size = 36.dp)
            Spacer(Modifier.width(Spacing.md))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(Spacing.md))
        content()
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, icon: ImageVector? = null, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChecked(!checked) }.padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(Spacing.md))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(Spacing.md))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String?, icon: ImageVector, onClick: () -> Unit, danger: Boolean = false) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (danger) color else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = color)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceCard(ui: SettingsUi, onChange: (SettingsUi) -> Unit) {
    SettingsGroup("Apariencia", Icons.Rounded.Contrast, Tone.Brand) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = ui.themeMode == m,
                    onClick = { onChange(ui.copy(themeMode = m)) },
                    shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size)
                ) { Text(m.labelEs) }
            }
        }
    }
}

@Composable
private fun QrAccessCard(ui: SettingsUi, onChange: (SettingsUi) -> Unit) {
    SettingsGroup("Acceso con QR", Icons.Rounded.QrCode2, Tone.Info) {
        Text("Vigencia máxima aceptada", style = MaterialTheme.typography.bodyLarge)
        Text(
            "Rechaza los QR de acceso que duren más que esto, aunque el alumno elija una vigencia mayor.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(Spacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SettingsRepository.GUARD_MAX_QR_VALIDITY_OPTIONS.forEach { sec ->
                FilterChip(
                    selected = ui.maxQrValiditySec == sec,
                    onClick = { onChange(ui.copy(maxQrValiditySec = sec)) },
                    label = { Text(SettingsRepository.validityLabel(sec)) }
                )
            }
        }
        HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
        Text(
            "Cada QR está firmado por el teléfono del alumno, sirve una sola vez y se acepta con ±${GuardPolicy.DEFAULT_CLOCK_SKEW_SEC} s de diferencia de reloj.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KioskCard(ui: SettingsUi, onChange: (SettingsUi) -> Unit, onKiosk: () -> Unit) {
    SettingsGroup("Modo kiosco", Icons.Rounded.Tv, Tone.Brand) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.ScreenRotation, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(Spacing.md))
            Text("Orientación", style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(Spacing.sm))
        val orientations = SettingsRepository.KioskOrientation.entries
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            orientations.forEachIndexed { i, o ->
                SegmentedButton(
                    selected = ui.kioskOrientation == o,
                    onClick = { onChange(ui.copy(kioskOrientation = o)) },
                    shape = SegmentedButtonDefaults.itemShape(i, orientations.size)
                ) { Text(o.labelEs, maxLines = 1) }
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(Spacing.md))
            Text("Regresar a la cámara tras un resultado", style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(Spacing.sm))
        val opts = SettingsRepository.KIOSK_IDLE_OPTIONS_MS
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            opts.forEachIndexed { i, ms ->
                SegmentedButton(
                    selected = ui.kioskIdleMs == ms,
                    onClick = { onChange(ui.copy(kioskIdleMs = ms)) },
                    shape = SegmentedButtonDefaults.itemShape(i, opts.size)
                ) { Text("${ms / 1000} s") }
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        SwitchRow("Sonido de confirmación", "Tono breve al permitir o denegar, en el escáner y en el kiosco", ui.kioskSound, Icons.AutoMirrored.Rounded.VolumeUp) {
            onChange(ui.copy(kioskSound = it))
        }
        Spacer(Modifier.height(Spacing.sm))
        SecondaryButton("Iniciar modo kiosco", onKiosk, Modifier.fillMaxWidth(), icon = Icons.Rounded.Tv)
    }
}

@Composable
private fun HoursCard(ui: SettingsUi, onChange: (SettingsUi) -> Unit) {
    var range by remember(ui.hoursStart, ui.hoursEnd) { mutableStateOf(ui.hoursStart.toFloat()..ui.hoursEnd.toFloat()) }
    SettingsGroup("Horario de acceso", Icons.Rounded.Schedule, Tone.Warning) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Permitir entradas de", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(
                "%02d:00 – %02d:00".format(range.start.toInt(), range.endInclusive.toInt()),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary
            )
        }
        RangeSlider(
            value = range,
            onValueChange = { range = it.start.toInt().toFloat()..it.endInclusive.toInt().toFloat() },
            onValueChangeFinished = { onChange(ui.copy(hoursStart = range.start.toInt(), hoursEnd = range.endInclusive.toInt())) },
            valueRange = 0f..23f,
            steps = 22
        )
        Text(
            "Fuera de este horario el kiosco deniega el acceso y el panel muestra una alerta.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SecurityCard(onChangePassword: () -> Unit, onLogout: () -> Unit, onResetDevice: () -> Unit) {
    SettingsGroup("Seguridad", Icons.Rounded.Key, Tone.Danger) {
        ActionRow("Cambiar mi PIN", "El PIN con el que abres tu turno en este teléfono", Icons.Rounded.Key, onChangePassword)
        HorizontalDivider()
        ActionRow("Cerrar sesión", null, Icons.AutoMirrored.Rounded.Logout, onLogout, danger = true)
    }
}

@Composable
private fun DataCard(sync: SyncUiState?, onImportCsv: () -> Unit, onLoadSample: () -> Unit, onSyncNow: () -> Unit) {
    SettingsGroup("Datos y sincronización", Icons.Rounded.CloudSync, Tone.Success) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Estado", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            SyncStatusPill(sync)
        }
        ActionRow("Sincronizar ahora", "Envía lo pendiente: bitácora, aprobaciones, visitantes e incidentes", Icons.Rounded.CloudSync, onSyncNow)
        HorizontalDivider()
        ActionRow("Importar estatus (CSV)", "Columnas: matricula, nombre, estatus", Icons.Rounded.UploadFile, onImportCsv)
        HorizontalDivider()
        ActionRow("Cargar CSV de ejemplo", "Datos de demostración incluidos en la app", Icons.Rounded.Inventory2, onLoadSample)
    }
}

@Composable
private fun AboutCard(onVersionTap: () -> Unit) {
    SettingsGroup("Acerca de", Icons.Rounded.Info, Tone.Neutral) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandLogoTile(size = 48.dp)
            Spacer(Modifier.width(Spacing.md))
            Column {
                Text(BrandConfig.APP_NAME, style = MaterialTheme.typography.titleMedium)
                Text(BrandConfig.INSTITUTION_NAME, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(Spacing.md))
        Text(
            "Versión ${BuildConfigProxy.VERSION_NAME} (${BuildConfigProxy.VERSION_CODE})",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.clickable(onClick = onVersionTap).padding(vertical = Spacing.xs)
        )
        Text("Acceso con QR firmado (ECDSA P-256, Android Keystore) · lectura con ML Kit en el dispositivo", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Soporte: ${BrandConfig.SUPPORT_EMAIL}", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Foto de credencial tomada por el guardia · Sin reconocimiento facial ni biometría", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Confirma con el PIN antes de borrar todo y desactivar la caseta. */
@Composable
private fun ResetDeviceDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null) },
        title = { Text("¿Restablecer este dispositivo?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(
                    "Se borra todo lo guardado en este teléfono: bitácora local, guardias, PIN y el perfil. " +
                        "La caseta quedará desactivada hasta que el administrador la reactive.",
                    style = MaterialTheme.typography.bodyMedium
                )
                PasswordField(value = pin, onValueChange = { pin = it.filter(Char::isDigit).take(12) }, label = "Tu PIN")
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(pin) }, enabled = pin.isNotEmpty()) {
                Text("Restablecer", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
