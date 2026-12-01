package edu.utcj.acceso.ui.student

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.ImageBitmap
import edu.utcj.acceso.ui.photo.CredentialPhoto
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.utcj.acceso.data.remote.HistoryEntry
import edu.utcj.acceso.data.remote.HistoryResult
import edu.utcj.acceso.data.remote.StudentCloudState
import edu.utcj.acceso.data.time.ServerClock
import edu.utcj.acceso.domain.model.Student
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.ui.components.AccessResultChip
import edu.utcj.acceso.ui.components.AlertBanner
import edu.utcj.acceso.ui.components.AppCard
import edu.utcj.acceso.ui.components.ConfirmDialog
import edu.utcj.acceso.ui.components.InstitutionalTopBar
import edu.utcj.acceso.ui.components.LinkButton
import edu.utcj.acceso.ui.components.SecondaryButton
import edu.utcj.acceso.ui.components.SectionHeader
import edu.utcj.acceso.ui.components.SkeletonBlock
import edu.utcj.acceso.ui.components.StatusPill
import edu.utcj.acceso.ui.components.TonalButton
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.components.screenHorizontalPadding
import edu.utcj.acceso.ui.theme.AppTheme
import edu.utcj.acceso.ui.theme.AppType
import edu.utcj.acceso.ui.theme.Spacing
import edu.utcj.acceso.util.TimeUtil
import kotlin.math.abs

/** Cuántas entradas se muestran antes de «Ver todo». */
private const val HISTORY_PREVIEW = 5

@Composable
fun ProfileContent(
    matricula: String,
    student: Student?,
    status: StudentStatus,
    history: HistoryUi,
    clockOffsetMs: Long?,
    cloud: StudentCloudState,
    cloudSigningIn: Boolean,
    cloudError: String?,
    versionName: String,
    contentPadding: PaddingValues,
    photo: ImageBitmap? = null,
    onCloudSignIn: () -> Unit,
    onRefreshHistory: () -> Unit,
    onPrivacy: () -> Unit,
    onReRegister: () -> Unit,
    onDeleteData: () -> Unit,
    onSignOut: () -> Unit,
    onResetDevice: () -> Unit
) {
    var confirm by remember { mutableStateOf<ProfileConfirm?>(null) }
    Scaffold(
        topBar = { InstitutionalTopBar(title = "Mi perfil") },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.padding(contentPadding)
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = screenHorizontalPadding(), vertical = Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            val column = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ProfileHeader(matricula, student, status, photo, column)
            if (ServerClock.isSkewed(clockOffsetMs)) ClockWarning(clockOffsetMs ?: 0L, column)
            Column(column) {
                CloudAccountCard(
                    state = cloud, matricula = matricula, signingIn = cloudSigningIn, signInError = cloudError,
                    onSignIn = onCloudSignIn, onSignOut = { confirm = ProfileConfirm.SIGN_OUT }, onReRegister = onReRegister
                )
            }
            HistoryCard(history, onRefreshHistory, column)
            AppCard(column) {
                SectionHeader("Tus datos", subtitle = "Sin CURP, NSS ni firmas: solo lo que la caseta necesita")
                Spacer(Modifier.height(Spacing.md))
                TonalButton("Aviso de privacidad", onClick = onPrivacy, icon = Icons.Rounded.Policy, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(Spacing.sm))
                TonalButton("Actualizar mis datos", onClick = onReRegister, icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(Spacing.sm))
                SecondaryButton("Eliminar mis datos", onClick = onDeleteData, icon = Icons.Rounded.DeleteOutline, modifier = Modifier.fillMaxWidth())
            }
            AppCard(column) {
                SectionHeader("Este teléfono")
                Spacer(Modifier.height(Spacing.md))
                SecondaryButton("Cerrar sesión", onClick = { confirm = ProfileConfirm.SIGN_OUT }, icon = Icons.AutoMirrored.Rounded.Logout, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(Spacing.sm))
                SecondaryButton("Restablecer este dispositivo", onClick = { confirm = ProfileConfirm.RESET }, icon = Icons.Rounded.RestartAlt, modifier = Modifier.fillMaxWidth())
            }
            Text(
                "Acceso UTCJ · versión $versionName",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    when (confirm) {
        ProfileConfirm.SIGN_OUT -> ConfirmDialog(
            title = "¿Cerrar sesión?",
            message = "Tu credencial deja de verse en este teléfono. Tu registro y tu llave se conservan: vuelve a entrar con tu cuenta UTCJ.",
            confirmText = "Cerrar sesión",
            onConfirm = { confirm = null; onSignOut() },
            onDismiss = { confirm = null },
            icon = Icons.AutoMirrored.Rounded.Logout
        )
        ProfileConfirm.RESET -> ConfirmDialog(
            title = "¿Restablecer este dispositivo?",
            message = "Se borran tu llave segura, tus datos guardados y el perfil fijo del teléfono. Para volver a entrar tendrás que registrarte y mostrar tu código de registro en caseta.",
            confirmText = "Restablecer",
            destructive = true,
            onConfirm = { confirm = null; onResetDevice() },
            onDismiss = { confirm = null },
            icon = Icons.Rounded.RestartAlt
        )
        null -> Unit
    }
}

private enum class ProfileConfirm { SIGN_OUT, RESET }

@Composable
private fun ProfileHeader(matricula: String, student: Student?, status: StudentStatus, photo: ImageBitmap?, modifier: Modifier) {
    val (career, group) = splitCareerGroup(student?.carrera)
    AppCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CredentialPhoto(photo, student?.nombre ?: matricula, Modifier.width(84.dp)) { PhotoPlaceholder(student?.nombre ?: matricula, it) }
            Spacer(Modifier.width(Spacing.lg))
            Column(Modifier.weight(1f)) {
                Text(student?.nombre ?: matricula, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(Spacing.xxs))
                Text("Matrícula $matricula", style = AppType.passValue)
                if (career.isNotBlank()) Text(career, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                group?.let { Text("Grupo $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Spacer(Modifier.height(Spacing.sm))
                StatusPill(status.credentialLabel(), status.credentialTone())
            }
        }
    }
}

@Composable
private fun ClockWarning(offsetMs: Long, modifier: Modifier) {
    val seconds = abs(offsetMs) / 1000
    val direction = if (offsetMs > 0) "atrasado" else "adelantado"
    AlertBanner(
        title = "Tu reloj va $seconds s $direction",
        message = "Tu código podría marcarse como vencido en la caseta. Activa «Fecha y hora automáticas» en los ajustes del teléfono.",
        tone = Tone.Warning,
        icon = Icons.Rounded.Schedule,
        modifier = modifier
    )
}

@Composable
private fun HistoryCard(history: HistoryUi, onRetry: () -> Unit, modifier: Modifier) {
    var showAll by remember { mutableStateOf(false) }
    AppCard(modifier) {
        SectionHeader("Historial de entradas", subtitle = "Lo que registró cada caseta")
        Spacer(Modifier.height(Spacing.sm))
        when (history) {
            HistoryUi.Loading -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                repeat(3) { SkeletonBlock(Modifier.fillMaxWidth(), height = 40.dp) }
            }
            is HistoryUi.Ready -> when (val r = history.result) {
                HistoryResult.Unavailable -> HistoryNote("Entra con tu cuenta UTCJ para ver tu historial.")
                is HistoryResult.Failed -> {
                    HistoryNote(r.userMessage)
                    LinkButton("Intentar de nuevo", onClick = onRetry, icon = Icons.Rounded.Refresh)
                }
                is HistoryResult.Loaded -> if (r.entries.isEmpty()) {
                    HistoryNote("Aún no hay entradas. Aparecerán aquí después de tu primer paso por la caseta.")
                } else {
                    val shown = if (showAll) r.entries else r.entries.take(HISTORY_PREVIEW)
                    shown.forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider(color = AppTheme.extended.cardBorder)
                        HistoryRow(e)
                    }
                    if (r.entries.size > HISTORY_PREVIEW) {
                        LinkButton(if (showAll) "Ver menos" else "Ver todo (${r.entries.size})", onClick = { showAll = !showAll })
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun HistoryRow(e: HistoryEntry) {
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("${TimeUtil.formatShortDate(e.datetimeMs)} · ${TimeUtil.formatTime(e.datetimeMs)}", style = MaterialTheme.typography.titleSmall)
            Text(e.casetaName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            e.reason?.let {
                Text("Motivo: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        AccessResultChip(e.result)
    }
}
