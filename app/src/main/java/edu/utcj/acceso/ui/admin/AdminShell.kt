package edu.utcj.acceso.ui.admin

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.utcj.acceso.brand.BrandConfig
import edu.utcj.acceso.data.repository.AuthRepository
import edu.utcj.acceso.data.repository.StudentRepository
import edu.utcj.acceso.data.repository.SyncRepository
import edu.utcj.acceso.data.repository.SyncUiState
import edu.utcj.acceso.data.device.DeviceStore
import edu.utcj.acceso.data.remote.CasetaLink
import edu.utcj.acceso.data.remote.CasetaLinkState
import edu.utcj.acceso.ui.components.GuardTopBar
import edu.utcj.acceso.ui.components.AccesoTopBar
import edu.utcj.acceso.ui.components.AppListItem
import edu.utcj.acceso.ui.components.AppSnackbarHost
import edu.utcj.acceso.ui.components.ConfirmDialog
import edu.utcj.acceso.ui.components.IconBadge
import edu.utcj.acceso.ui.components.InitialsAvatar
import edu.utcj.acceso.ui.components.SyncStatusPill
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.scan.ScanSection
import edu.utcj.acceso.ui.theme.Spacing
import edu.utcj.acceso.util.AppWindowSize
import edu.utcj.acceso.util.rememberAppWindowSize
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Secciones del panel administrativo. */
enum class AdminSection(
    val label: String,
    val icon: ImageVector,
    val iconOutlined: ImageVector,
    /** Etiqueta corta para la barra inferior del teléfono. */
    val shortLabel: String = label
) {
    DASHBOARD("Resumen", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    SCAN("Escanear QR", Icons.Rounded.QrCodeScanner, Icons.Rounded.QrCodeScanner, shortLabel = "Escanear"),
    STUDENTS("Alumnos", Icons.Rounded.People, Icons.Outlined.People),
    APPROVALS("Aprobaciones", Icons.Rounded.TaskAlt, Icons.Outlined.TaskAlt, shortLabel = "Aprobar"),
    LOG("Bitácora", Icons.AutoMirrored.Rounded.EventNote, Icons.AutoMirrored.Rounded.EventNote),
    VISITORS("Visitantes", Icons.Rounded.Groups, Icons.Rounded.Groups),
    INCIDENTS("Incidencias", Icons.Rounded.ReportProblem, Icons.Rounded.ReportProblem),
    SETTINGS("Configuración", Icons.Rounded.Settings, Icons.Outlined.Settings),
    /** Solo en teléfono: menú con las secciones secundarias. */
    MORE("Más", Icons.Rounded.MoreHoriz, Icons.Rounded.MoreHoriz);

    companion object {
        /** Barra inferior (teléfono) y riel (tableta): lo que se usa en cada turno. */
        val primary = listOf(SCAN, APPROVALS, VISITORS, LOG, MORE)
        /** Detrás de «Más». */
        val secondary = listOf(DASHBOARD, STUDENTS, INCIDENTS, SETTINGS)
        /** Pantalla de inicio del panel: la fila de la caseta empieza con el escáner. */
        val home = SCAN
    }
}

/** Insets que cada sección debe aplicar a su contenido (dependen de la navegación usada). */
val LocalSectionInsets = compositionLocalOf { WindowInsets(0, 0, 0, 0) }

/** Caseta y guardia en turno, para la barra superior de cada sección. */
data class ShiftInfo(val casetaName: String, val guardName: String, val sync: SyncUiState?) {
    val line: String get() = "$casetaName · $guardName"
}

val LocalShiftInfo = compositionLocalOf<ShiftInfo?> { null }

/** Acciones globales del panel que las secciones pueden invocar. */
data class AdminActions(
    val onKiosk: () -> Unit = {},
    val onManualEntry: (String?) -> Unit = {},
    val onChangePassword: () -> Unit = {},
    val onEvalMode: () -> Unit = {},
    val onLogout: () -> Unit = {},
    /** Vuelve a la pantalla de inicio sin preguntar (tras restablecer el dispositivo). */
    val onRestart: () -> Unit = {},
    val onNavigate: (AdminSection) -> Unit = {}
)

val LocalAdminActions = compositionLocalOf { AdminActions() }

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val auth: AuthRepository,
    students: StudentRepository,
    sync: SyncRepository,
    private val casetaLink: CasetaLink,
    private val device: DeviceStore
) : ViewModel() {
    val guardName: String get() = auth.currentGuardName()

    /** Nombre dado de alta en Firebase o, sin red, el que se escribió al configurar la caseta. */
    val casetaName: String
        get() = when (val s = casetaLink.state.value) {
            is CasetaLinkState.Linked -> s.casetaName
            is CasetaLinkState.Pending -> s.casetaName
            else -> null
        } ?: device.casetaName() ?: BrandConfig.SECURITY_DESK_LABEL
    // Insignia y estado de sincronización son secundarios: si fallan se ocultan, no cierran la app.
    val pendingCount: StateFlow<Int> = flow { emitAll(students.observePending().map { it.size }) }
        .catch { Log.e("AdminViewModel", "Pendientes no disponibles", it); emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val sync: StateFlow<SyncUiState?> = flow<SyncUiState?> { emitAll(sync.observeStatus()) }
        .catch { Log.e("AdminViewModel", "Estado de sincronización no disponible", it); emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun logout() = auth.logout()
}

@Composable
fun AdminShell(
    onKiosk: () -> Unit,
    onManualEntry: (String?) -> Unit,
    onChangePassword: () -> Unit,
    onEvalMode: () -> Unit,
    onLogout: () -> Unit,
    vm: AdminViewModel = hiltViewModel()
) {
    var section by rememberSaveable { mutableStateOf(AdminSection.home) }
    val pending by vm.pendingCount.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    val windowSize = rememberAppWindowSize()

    BackHandler(enabled = section != AdminSection.home) {
        section = if (section in AdminSection.secondary) AdminSection.MORE else AdminSection.home
    }

    val actions = AdminActions(
        onKiosk = onKiosk,
        onManualEntry = onManualEntry,
        onChangePassword = onChangePassword,
        onEvalMode = onEvalMode,
        onLogout = { confirmLogout = true },
        onRestart = onLogout,
        onNavigate = { section = it }
    )
    AdminShellContent(
        section = section,
        windowSize = windowSize,
        pendingCount = pending,
        guardName = vm.guardName,
        sync = sync,
        actions = actions,
        casetaName = vm.casetaName
    ) { s ->
        when (s) {
            AdminSection.DASHBOARD -> DashboardSection()
            AdminSection.SCAN -> ScanSection()
            AdminSection.STUDENTS -> StudentsSection()
            AdminSection.APPROVALS -> ApprovalsSection()
            AdminSection.LOG -> AccessLogSection()
            AdminSection.VISITORS -> VisitorsSection()
            AdminSection.INCIDENTS -> IncidentsSection()
            AdminSection.SETTINGS -> SettingsSection()
            AdminSection.MORE -> MoreSection(vm.guardName, sync)
        }
    }

    if (confirmLogout) {
        ConfirmDialog(
            title = "¿Cerrar sesión?",
            message = "Tendrás que ingresar la contraseña de guardia para volver al panel.",
            confirmText = "Cerrar sesión",
            icon = Icons.AutoMirrored.Rounded.Logout,
            onDismiss = { confirmLogout = false },
            onConfirm = {
                confirmLogout = false
                vm.logout()
                onLogout()
            }
        )
    }
}

/**
 * Estructura adaptable: barra inferior (teléfono), riel (tableta vertical / plegable) o
 * cajón permanente (tableta horizontal / escritorio).
 */
@Composable
fun AdminShellContent(
    section: AdminSection,
    windowSize: AppWindowSize,
    pendingCount: Int,
    guardName: String,
    sync: SyncUiState?,
    actions: AdminActions,
    casetaName: String = BrandConfig.SECURITY_DESK_LABEL,
    sectionContent: @Composable (AdminSection) -> Unit
) {
    val body: @Composable () -> Unit = {
        AnimatedContent(
            targetState = section,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "adminSection"
        ) { s -> sectionContent(s) }
    }
    CompositionLocalProvider(LocalAdminActions provides actions, LocalShiftInfo provides ShiftInfo(casetaName, guardName, sync)) {
        when (windowSize) {
            AppWindowSize.Compact -> {
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        NavigationBar {
                            AdminSection.primary.forEach { s ->
                                val selected = section == s || (s == AdminSection.MORE && section in AdminSection.secondary)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { actions.onNavigate(s) },
                                    icon = { NavIcon(s, selected, pendingCount) },
                                    label = { Text(s.shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                ) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding)) { body() }
                }
            }
            AppWindowSize.Medium, AppWindowSize.Expanded -> {
                Row(Modifier.fillMaxSize()) {
                    NavigationRail(
                        header = {
                            FloatingActionButton(onClick = actions.onKiosk, modifier = Modifier.padding(top = Spacing.sm)) {
                                Icon(Icons.Rounded.Tv, contentDescription = "Iniciar modo kiosco")
                            }
                        },
                        windowInsets = WindowInsets.safeDrawing
                    ) {
                        Column(
                            Modifier.fillMaxHeight().verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(Modifier.height(Spacing.md))
                            AdminSection.primary.forEach { s ->
                                val selected = section == s || (s == AdminSection.MORE && section in AdminSection.secondary)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { actions.onNavigate(s) },
                                    icon = { NavIcon(s, selected, pendingCount) },
                                    label = { Text(s.shortLabel, maxLines = 1) }
                                )
                            }
                        }
                    }
                    CompositionLocalProvider(LocalSectionInsets provides WindowInsets.navigationBars) {
                        Box(Modifier.weight(1f).fillMaxHeight()) { body() }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavIcon(s: AdminSection, selected: Boolean, pendingCount: Int) {
    val icon = if (selected) s.icon else s.iconOutlined
    if (s == AdminSection.APPROVALS && pendingCount > 0) {
        BadgedBox(badge = { Badge { Text(if (pendingCount > 99) "99+" else pendingCount.toString()) } }) {
            Icon(icon, contentDescription = "${s.label}: $pendingCount pendientes")
        }
    } else {
        Icon(icon, contentDescription = null)
    }
}

/** Menú «Más» del teléfono. */
@Composable
fun MoreSection(guardName: String, sync: SyncUiState?) {
    val actions = LocalAdminActions.current
    SectionScaffold(title = "Más opciones") { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenCompact)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(guardName, size = 52.dp)
                Spacer(Modifier.width(Spacing.lg))
                Column(Modifier.weight(1f)) {
                    Text(guardName, style = MaterialTheme.typography.titleMedium)
                    Text(BrandConfig.SECURITY_DESK_LABEL, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SyncStatusPill(sync)
            }
            Spacer(Modifier.height(Spacing.xl))
            MoreItem(AdminSection.DASHBOARD.icon, Tone.Brand, "Resumen", "Entradas del día, horas pico y rechazos") { actions.onNavigate(AdminSection.DASHBOARD) }
            MoreItem(AdminSection.STUDENTS.icon, Tone.Brand, "Alumnos", "Directorio, estatus y fotos") { actions.onNavigate(AdminSection.STUDENTS) }
            MoreItem(AdminSection.INCIDENTS.icon, Tone.Warning, "Incidencias", "Reportes de seguridad") { actions.onNavigate(AdminSection.INCIDENTS) }
            HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
            MoreItem(Icons.Rounded.PersonAddAlt1, Tone.Info, "Entrada manual", "Dejar pasar con motivo obligatorio") { actions.onManualEntry(null) }
            MoreItem(Icons.Rounded.Tv, Tone.Brand, "Modo kiosco", "Los alumnos se escanean solos; salir pide el PIN", actions.onKiosk)
            HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
            MoreItem(AdminSection.SETTINGS.icon, Tone.Neutral, "Configuración", "QR, horarios, seguridad y datos") { actions.onNavigate(AdminSection.SETTINGS) }
            HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
            MoreItem(Icons.Rounded.Badge, Tone.Neutral, "Cambiar contraseña", null, actions.onChangePassword)
            MoreItem(Icons.AutoMirrored.Rounded.Logout, Tone.Danger, "Cambiar de guardia", "Cierra tu turno; otro guardia entra con su PIN", actions.onLogout)
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
private fun MoreItem(icon: ImageVector, tone: Tone, title: String, subtitle: String?, onClick: () -> Unit) {
    AppListItem(
        title = title,
        subtitle = subtitle,
        leading = { IconBadge(icon, tone) },
        onClick = onClick
    )
}

/**
 * Scaffold común de las secciones: barra superior con logo, acciones, FAB y snackbar, aplicando
 * los insets que corresponden a la navegación activa.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectionScaffold(
    title: String,
    subtitle: String? = null,
    snackbarHostState: SnackbarHostState? = null,
    floatingActionButton: @Composable () -> Unit = {},
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val shift = LocalShiftInfo.current
    Scaffold(
        topBar = {
            if (shift == null) {
                AccesoTopBar(title = title, subtitle = subtitle, actions = actions)
            } else {
                Column {
                    GuardTopBar(title = title, shiftLine = shift.line, sync = shift.sync, actions = actions)
                    subtitle?.let {
                        Text(
                            it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Spacing.screenCompact, vertical = Spacing.sm)
                        )
                    }
                }
            }
        },
        floatingActionButton = floatingActionButton,
        snackbarHost = { snackbarHostState?.let { AppSnackbarHost(it) } },
        contentWindowInsets = LocalSectionInsets.current
    ) { padding -> content(padding) }
}

