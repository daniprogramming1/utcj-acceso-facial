package edu.utcj.acceso.ui.student

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.utcj.acceso.BuildConfig
import edu.utcj.acceso.system.QuickAccess
import edu.utcj.acceso.ui.theme.Motion
import edu.utcj.acceso.util.MaxBrightnessEffect
import edu.utcj.acceso.util.findActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * «Abrir directo el código»: lo piden el tile de Ajustes rápidos y el atajo del launcher.
 * Lo consume el panel del alumno; en un teléfono de caseta nadie lo lee y no pasa nada.
 */
object ShowCodeRequest {
    private val _pending = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = _pending.asStateFlow()
    fun request() { _pending.value = true }
    fun consume() { _pending.value = false }
}

private fun StudentSection.icon(): ImageVector = when (this) {
    StudentSection.CREDENTIAL -> Icons.Rounded.Badge
    StudentSection.NEWS -> Icons.Rounded.Newspaper
    StudentSection.NOTICES -> Icons.Rounded.Notifications
    StudentSection.PROFILE -> Icons.Rounded.Person
}

@Composable
fun StudentPanelScreen(
    onReRegister: () -> Unit,
    onDeleteData: (String) -> Unit,
    onPrivacy: () -> Unit,
    onSignedOut: () -> Unit,
    onNeedAccess: () -> Unit,
    vm: StudentPanelViewModel = hiltViewModel()
) {
    val matricula = vm.matricula
    if (matricula == null) {
        LaunchedEffect(Unit) { onNeedAccess() }
        return
    }
    var section by rememberSaveable { mutableStateOf(StudentSection.CREDENTIAL) }
    var face by remember { mutableStateOf(CredentialFace.FRONT) }
    val pager = rememberPagerState { CredentialFace.entries.size }
    val student by vm.student.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val hasKey by vm.hasKey.collectAsStateWithLifecycle()
    val accessQr by vm.accessQr.collectAsStateWithLifecycle()
    val regQr by vm.registrationQr.collectAsStateWithLifecycle()
    val unread by vm.unreadNotices.collectAsStateWithLifecycle()
    val showCode by ShowCodeRequest.pending.collectAsStateWithLifecycle()
    val photo by vm.photo.collectAsStateWithLifecycle()
    val needsConsent by vm.needsConsent.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val tabColor = customTabToolbarColor()
    // Atajo «Mi código» en el launcher: solo en teléfonos de alumno.
    LaunchedEffect(Unit) { QuickAccess.publishShortcut(context) }

    LaunchedEffect(showCode) {
        if (showCode) {
            ShowCodeRequest.consume()
            section = StudentSection.CREDENTIAL
            pager.scrollToPage(CredentialFace.BACK.ordinal)
        }
    }
    // El código de acceso solo se genera mientras el reverso está a la vista.
    val codeVisible = section == StudentSection.CREDENTIAL && face == CredentialFace.BACK
    DisposableEffect(codeVisible, hasKey, status) {
        if (codeVisible && hasKey && status.allowsAccess()) vm.startAccessQr() else vm.stopAccessQr()
        onDispose { vm.stopAccessQr() }
    }
    // Brillo al máximo solo en el reverso (el lector de la caseta lo lee mejor).
    MaxBrightnessEffect(enabled = codeVisible && hasKey && (accessQr != null || regQr != null))
    // Los avisos se marcan leídos al salir de la pestaña: así el punto «Nuevo» se alcanza a ver.
    DisposableEffect(section) {
        onDispose { if (section == StudentSection.NOTICES) vm.markNoticesRead() }
    }

    // Aviso de privacidad nuevo: se acepta antes de volver a usar la credencial.
    if (needsConsent) {
        ConsentUpdateScreen(onAccept = vm::acceptConsent, onDeleteData = { onDeleteData(matricula) })
        return
    }

    StudentPanelScaffold(section = section, unreadNotices = unread, onSection = { section = it }) { shown, padding ->
        when (shown) {
            StudentSection.CREDENTIAL -> CredentialContent(
                matricula = matricula, student = student, status = status, hasKey = hasKey,
                accessQr = accessQr, registrationQr = regQr, nowMs = System.currentTimeMillis(),
                contentPadding = padding, onFaceChange = { face = it }, onReRegister = onReRegister,
                pagerState = pager, photo = photo
            )
            StudentSection.NEWS -> {
                val newsVm: NewsViewModel = hiltViewModel()
                val news by newsVm.ui.collectAsStateWithLifecycle()
                NewsContent(
                    ui = news, nowMs = System.currentTimeMillis(), contentPadding = padding,
                    onRefresh = newsVm::refresh, onLoadMore = newsVm::loadMore, onCategory = newsVm::selectCategory,
                    onOpen = { openInCustomTab(context, it.link, tabColor) }
                )
            }
            StudentSection.NOTICES -> {
                val list by vm.noticeList.collectAsStateWithLifecycle()
                NoticesContent(list, padding, onOpenLink = { openInCustomTab(context, it, tabColor) })
            }
            StudentSection.PROFILE -> {
                val history by vm.historyUi.collectAsStateWithLifecycle()
                val offset by vm.clockOffsetMs.collectAsStateWithLifecycle()
                val cloud by vm.cloud.collectAsStateWithLifecycle()
                val signingIn by vm.cloudSigningIn.collectAsStateWithLifecycle()
                val cloudError by vm.cloudError.collectAsStateWithLifecycle()
                ProfileContent(
                    matricula = matricula, student = student, status = status, history = history,
                    clockOffsetMs = offset, cloud = cloud, cloudSigningIn = signingIn, cloudError = cloudError,
                    versionName = BuildConfig.VERSION_NAME, contentPadding = padding, photo = photo,
                    onCloudSignIn = { context.findActivity()?.let(vm::signInCloud) },
                    onRefreshHistory = vm::refreshHistory,
                    onPrivacy = onPrivacy,
                    onReRegister = onReRegister,
                    onDeleteData = { onDeleteData(matricula) },
                    onSignOut = { vm.signOut(); onSignedOut() },
                    onResetDevice = { vm.resetDevice(onSignedOut) }
                )
            }
        }
    }
}

/** Barra inferior de 4 secciones (ícono + texto). No hay «Salir» aquí: está en Perfil. */
@Composable
fun StudentPanelScaffold(
    section: StudentSection,
    unreadNotices: Int,
    onSection: (StudentSection) -> Unit,
    content: @Composable (StudentSection, PaddingValues) -> Unit
) {
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                StudentSection.entries.forEach { s ->
                    val badge = s == StudentSection.NOTICES && unreadNotices > 0
                    NavigationBarItem(
                        selected = s == section,
                        onClick = { onSection(s) },
                        icon = {
                            if (badge) {
                                BadgedBox(badge = { Badge { Text(if (unreadNotices > 9) "9+" else "$unreadNotices") } }) {
                                    Icon(s.icon(), contentDescription = null)
                                }
                            } else Icon(s.icon(), contentDescription = null)
                        },
                        label = { Text(s.label) },
                        modifier = if (badge) Modifier.semantics { contentDescription = "${s.label}, $unreadNotices sin leer" } else Modifier,
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        },
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        AnimatedContent(
            targetState = section,
            transitionSpec = { fadeIn(tween(Motion.STATE)) togetherWith fadeOut(tween(Motion.TAP)) },
            label = "studentSection"
        ) { s -> content(s, padding) }
    }
}
