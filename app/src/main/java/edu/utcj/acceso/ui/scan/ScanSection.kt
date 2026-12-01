package edu.utcj.acceso.ui.scan

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.utcj.acceso.ui.admin.LocalAdminActions
import edu.utcj.acceso.ui.admin.SectionScaffold
import edu.utcj.acceso.ui.components.CameraPermissionGate
import edu.utcj.acceso.ui.components.GuidanceChip
import edu.utcj.acceso.ui.components.QrScannerCamera
import edu.utcj.acceso.ui.components.ScanFrameOverlay
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.components.rememberScanFeedback
import edu.utcj.acceso.ui.photo.PhotoCaptureDialog
import edu.utcj.acceso.ui.theme.AppTheme
import edu.utcj.acceso.ui.theme.Spacing

/** Sección «Escanear» del panel del guardia. */
@Composable
fun ScanSection(vm: ScanViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val actions = LocalAdminActions.current
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    // Vibración + tono una vez por resultado (no en cada tick de la cuenta regresiva).
    val feedback = rememberScanFeedback(vm.soundEnabled)
    LaunchedEffect(ui.result.verdictKey()) {
        when (val r = ui.result) {
            is PanelScanResult.Access -> feedback(r.card.allowed)
            is PanelScanResult.Registration -> feedback(r.kind == PanelScanResult.Registration.Kind.READY)
            null -> Unit
        }
    }
    DisposableEffect(vm) {
        vm.setActive(true)
        onDispose { vm.setActive(false) }
    }
    var takingPhoto by remember { mutableStateOf(false) }
    ScanContent(
        ui = ui,
        snackbar = snackbar,
        onRegisterEntry = vm::registerEntry,
        onDeny = vm::denyEntry,
        onTakePhoto = { takingPhoto = true },
        onApprove = vm::approveRegistration,
        onReject = vm::rejectRegistration,
        onDismiss = vm::dismiss,
        onManualEntry = { actions.onManualEntry(it) },
        cameraContent = {
            CameraPermissionGate(onDark = true) {
                // Mientras se toma la foto la cámara es de la captura; al volver se reabre el escáner.
                // Sigue leyendo durante la ventana de «No permitir»: el siguiente alumno no espera.
                if (!takingPhoto) QrScannerCamera(paused = !ui.acceptsScans, onCode = vm::onCode)
            }
        }
    )
    val registrationName = (ui.result as? PanelScanResult.Registration)?.payload?.nombre
    if (takingPhoto && registrationName != null) {
        PhotoCaptureDialog(
            studentName = registrationName,
            onUse = { vm.setRegistrationPhoto(it); takingPhoto = false },
            onDismiss = { takingPhoto = false }
        )
    }
}

@Composable
fun ScanContent(
    ui: ScanUi,
    snackbar: SnackbarHostState? = null,
    onRegisterEntry: () -> Unit,
    onDeny: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDismiss: () -> Unit,
    onManualEntry: ((String) -> Unit)?,
    onTakePhoto: () -> Unit = {},
    cameraContent: @Composable () -> Unit
) {
    SectionScaffold(title = "Escanear QR", subtitle = "Acceso y registro de alumnos", snackbarHostState = snackbar) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val wide = maxWidth >= 720.dp
            val camera: @Composable (Modifier) -> Unit = { m -> ScannerViewport(ui, cameraContent, m) }
            val panel: @Composable (Modifier) -> Unit = { m ->
                ResultPanel(ui, onRegisterEntry, onDeny, onTakePhoto, onApprove, onReject, onDismiss, onManualEntry, m)
            }
            if (wide) {
                Row(Modifier.fillMaxSize().padding(Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    camera(Modifier.weight(1f).fillMaxHeight())
                    panel(Modifier.width(420.dp).fillMaxHeight().verticalScroll(rememberScrollState()))
                }
            } else {
                val hasResult = ui.result != null
                Column(Modifier.fillMaxSize().padding(horizontal = Spacing.screenCompact, vertical = Spacing.sm)) {
                    camera(
                        if (hasResult) Modifier.fillMaxWidth().heightIn(max = 180.dp).weight(0.35f, fill = false)
                        else Modifier.fillMaxWidth().weight(1f)
                    )
                    panel(
                        Modifier.fillMaxWidth().padding(top = Spacing.md)
                            .then(if (hasResult) Modifier.weight(1f) else Modifier)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannerViewport(ui: ScanUi, cameraContent: @Composable () -> Unit, modifier: Modifier) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
    val ext = AppTheme.extended
    val accent = when (val r = ui.result) {
        is PanelScanResult.Access -> if (r.card.allowed) ext.success else ext.danger
        is PanelScanResult.Registration -> if (r.kind == PanelScanResult.Registration.Kind.READY) ext.success else ext.danger
        null -> edu.utcj.acceso.brand.BrandConfig.palette.primaryBright
    }
    Box(modifier.clip(shape).background(Color.Black)) {
        cameraContent()
        ScanFrameOverlay(accent = accent, animate = ui.acceptsScans)
        // Con un resultado el visor es bajo y la guía taparía el recuadro; el aviso va en la tarjeta.
        if (ui.result == null) {
            GuidanceChip(
                if (ui.busy) "Verificando…" else "Coloca el QR dentro del recuadro",
                icon = Icons.Rounded.QrCodeScanner,
                tone = Tone.Info,
                modifier = Modifier.align(Alignment.BottomCenter).padding(Spacing.lg)
            )
        }
    }
}

/** La cámara sigue leyendo sin resultado o durante la ventana para deshacer una entrada. */
private val ScanUi.acceptsScans: Boolean
    get() = result == null || (result as? PanelScanResult.Access)?.undoSecondsLeft != null

/** Identidad del resultado: cambia con cada escaneo, no con cada segundo de la cuenta regresiva. */
private fun PanelScanResult?.verdictKey(): Any? = when (this) {
    is PanelScanResult.Access -> card
    else -> this
}

@Composable
private fun ResultPanel(
    ui: ScanUi,
    onRegisterEntry: () -> Unit,
    onDeny: () -> Unit,
    onTakePhoto: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDismiss: () -> Unit,
    onManualEntry: ((String) -> Unit)?,
    modifier: Modifier
) {
    Column(modifier) {
        AnimatedContent(
            targetState = ui.result,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentKey = { it.verdictKey() },
            label = "scanResult"
        ) { r ->
            when (r) {
                null -> ScanIdleCard()
                is PanelScanResult.Access -> StudentScanCard(
                    card = r.card,
                    undoSecondsLeft = r.undoSecondsLeft,
                    onRegisterEntry = onRegisterEntry,
                    onDeny = onDeny,
                    onScanAnother = onDismiss,
                    onManualEntry = onManualEntry,
                    photo = r.photo
                )
                is PanelScanResult.Registration -> RegistrationReviewCard(
                    result = r,
                    working = ui.working,
                    photo = ui.registrationPhoto?.preview,
                    onTakePhoto = onTakePhoto,
                    onApprove = onApprove,
                    onReject = onReject,
                    onClose = onDismiss
                )
            }
        }
    }
}
