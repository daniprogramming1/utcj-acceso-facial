package edu.utcj.acceso.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Badge
import edu.utcj.acceso.ui.components.TonalButton
import edu.utcj.acceso.ui.components.DangerButton
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import edu.utcj.acceso.ui.photo.CredentialPhoto
import edu.utcj.acceso.ui.components.AlertBanner
import edu.utcj.acceso.ui.components.AnimatedPerforation
import edu.utcj.acceso.ui.components.laneSweep
import edu.utcj.acceso.ui.components.AppCard
import edu.utcj.acceso.ui.components.DetailRow
import edu.utcj.acceso.ui.components.IconBadge
import edu.utcj.acceso.ui.components.InitialsAvatar
import edu.utcj.acceso.ui.components.LinkButton
import edu.utcj.acceso.ui.components.PrimaryButton
import edu.utcj.acceso.ui.components.SecondaryButton
import edu.utcj.acceso.ui.components.StatusPill
import edu.utcj.acceso.ui.components.StudentStatusChip
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.components.labelEs
import edu.utcj.acceso.ui.components.toneColors
import edu.utcj.acceso.ui.theme.AppTheme
import edu.utcj.acceso.ui.theme.Spacing
import edu.utcj.acceso.util.TimeUtil

/** Franja verde «Acceso permitido» / roja «Acceso denegado» con el motivo. */
@Composable
fun AccessVerdictBanner(allowed: Boolean, reason: String?, modifier: Modifier = Modifier) {
    val c = toneColors(if (allowed) Tone.Success else Tone.Danger)
    // Texto sobre el acento: blanco en claro, oscuro en el tema oscuro (verde/rojo brillantes).
    val ext = AppTheme.extended
    val onAccent = if (allowed) ext.onSuccess else ext.onDanger
    Row(
        modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(c.accent)
            // «Carril verde»: la luz sube una vez al permitir.
            .laneSweep(key = allowed, color = onAccent, enabled = allowed)
            .padding(Spacing.lg)
            .semantics { liveRegion = LiveRegionMode.Assertive },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (allowed) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
            contentDescription = null,
            tint = onAccent,
            modifier = Modifier.size(40.dp)
        )
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(
                if (allowed) "Acceso permitido" else "Acceso denegado",
                style = MaterialTheme.typography.headlineSmall,
                color = onAccent
            )
            reason?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, color = onAccent.copy(alpha = 0.92f))
            }
        }
    }
}

/**
 * Tarjeta del alumno tras escanear su QR de acceso.
 *
 * @param undoSecondsLeft si no es nulo, la entrada ya quedó registrada y aún se puede revertir.
 */
@Composable
fun StudentScanCard(
    card: ScanCardModel,
    undoSecondsLeft: Int?,
    onCloseEntry: () -> Unit,
    onDeny: () -> Unit,
    onScanAnother: () -> Unit,
    modifier: Modifier = Modifier,
    photo: ImageBitmap? = null
) {
    AppCard(modifier.fillMaxWidth()) {
        AccessVerdictBanner(card.allowed, card.reasonTitle)
        if (card.allowed) {
            // El pase quedó «perforado»: ya se usó.
            AnimatedPerforation(
                key = card,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.fillMaxWidth().height(Spacing.xl)
            )
        } else {
            Spacer(Modifier.height(Spacing.lg))
        }
        if (card.known) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Foto grande para comparar la cara con quien tiene enfrente.
                CredentialPhoto(photo, card.nombre, Modifier.width(SCAN_PHOTO_WIDTH)) { InitialsAvatar(card.nombre, size = 80.dp) }
                Spacer(Modifier.width(Spacing.lg))
                Column(Modifier.weight(1f)) {
                    Text(card.nombre, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("Matrícula ${card.matricula}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Spacing.xs))
                    card.status?.let { StudentStatusChip(it) }
                }
            }
            Spacer(Modifier.height(Spacing.sm))
            if (card.carrera.isNotBlank()) DetailRow("Carrera", card.carrera, icon = Icons.Rounded.School)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.GppBad, Tone.Danger, size = 56.dp)
                Spacer(Modifier.width(Spacing.lg))
                Text("No se identificó a ningún alumno", style = MaterialTheme.typography.titleMedium)
            }
        }
        DetailRow("Hora", TimeUtil.formatTime(card.timeMs), icon = Icons.Rounded.Schedule)
        card.reasonDetail?.let {
            Spacer(Modifier.height(Spacing.xs))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(Spacing.lg))
        if (undoSecondsLeft != null) {
            Text(
                "Entrada registrada. Si no es la persona de la foto, tócale «No permitir» antes de que termine la cuenta.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // Sin liveRegion: TalkBack lo leería cada segundo; la franja ya anunció el resultado.
            )
            Spacer(Modifier.height(Spacing.md))
            SecondaryButton("No permitir · $undoSecondsLeft s", onClick = onDeny, icon = Icons.Rounded.Block, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(Spacing.sm))
            PrimaryButton("Listo", onClick = onCloseEntry, icon = Icons.Rounded.Check, modifier = Modifier.fillMaxWidth())
        } else {
            PrimaryButton("Escanear otro", onClick = onScanAnother, icon = Icons.Rounded.QrCodeScanner, modifier = Modifier.fillMaxWidth())
            Text(
                "Registrado en la bitácora como denegado.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

private val SCAN_PHOTO_WIDTH = 112.dp
private val REVIEW_PHOTO_WIDTH = 96.dp

/**
 * Revisión de un QR de registro: datos del alumno, foto (obligatoria) y Aprobar / Rechazar.
 * @param photo la foto que tomó el guardia; sin ella «Aprobar acceso» queda deshabilitado.
 */
@Composable
fun RegistrationReviewCard(
    result: PanelScanResult.Registration,
    working: Boolean,
    photo: ImageBitmap?,
    onTakePhoto: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = result.payload
    AppCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.HowToReg, Tone.Brand)
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text("QR de registro", style = MaterialTheme.typography.titleMedium)
                Text("Revisa los datos y la identificación del alumno", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        if (p != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CredentialPhoto(photo, p.nombre, Modifier.width(REVIEW_PHOTO_WIDTH)) { InitialsAvatar(p.nombre, size = 72.dp) }
                Spacer(Modifier.width(Spacing.lg))
                Column(Modifier.weight(1f)) {
                    Text(p.nombre, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("Matrícula ${p.matricula}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(Spacing.sm))
            DetailRow("Carrera", p.carrera.ifBlank { "—" }, icon = Icons.Rounded.School)
            HorizontalDivider(color = AppTheme.extended.cardBorder)
            DetailRow("Correo", p.correo ?: "—", icon = Icons.Rounded.Email)
            HorizontalDivider(color = AppTheme.extended.cardBorder)
            DetailRow("Consentimiento", "v${p.consentVersion} · ${TimeUtil.formatShortDate(p.issuedAtMs)}", icon = Icons.Rounded.Policy)
            HorizontalDivider(color = AppTheme.extended.cardBorder)
            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text("Estatus institucional", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                result.previousStatus?.let { StudentStatusChip(it) } ?: StatusPill("Nuevo", Tone.Info)
            }
            Spacer(Modifier.height(Spacing.md))
        }
        when (result.kind) {
            PanelScanResult.Registration.Kind.READY -> {
                if (result.replacesKey) {
                    AlertBanner(
                        title = "Cambio de teléfono",
                        message = "Este alumno ya tenía otro teléfono registrado. Al aprobar, los QR del teléfono anterior dejan de funcionar.",
                        tone = Tone.Warning,
                        icon = Icons.Rounded.PhonelinkSetup
                    )
                    Spacer(Modifier.height(Spacing.md))
                }
                ApprovalChecklist(
                    key = p?.matricula,
                    photo = photo,
                    working = working,
                    onTakePhoto = onTakePhoto,
                    onApprove = onApprove,
                    onReject = onReject
                )
                // Sin credencial física no se aprueba ni se rechaza: se cierra y el alumno vuelve después.
                LinkButton("Ahora no", onClick = onClose, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            PanelScanResult.Registration.Kind.BLOCKED -> {
                AlertBanner(
                    title = "No se puede aprobar: ${result.previousStatus?.labelEs() ?: "bloqueado"}",
                    message = "El estatus institucional (CSV) no permite el acceso. Envía al alumno a Servicios Escolares.",
                    tone = Tone.Danger,
                    icon = Icons.Rounded.Block
                )
                Spacer(Modifier.height(Spacing.md))
                PrimaryButton("Escanear otro", onClick = onClose, icon = Icons.Rounded.QrCodeScanner, modifier = Modifier.fillMaxWidth())
            }
            PanelScanResult.Registration.Kind.INVALID -> {
                AlertBanner(
                    title = "QR de registro no válido",
                    message = "La firma no coincide con los datos: el código fue alterado o está dañado. Pide al alumno que se registre de nuevo.",
                    tone = Tone.Danger,
                    icon = Icons.Rounded.GppBad
                )
                Spacer(Modifier.height(Spacing.md))
                PrimaryButton("Escanear otro", onClick = onClose, icon = Icons.Rounded.QrCodeScanner, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * Pasos para aprobar a un alumno (Escanear y Aprobar usan lo mismo):
 * 1) aviso «Verifica su credencial física», 2) foto obligatoria, 3) casilla «Revisé su credencial».
 * «Aprobar acceso» solo se habilita con foto y casilla; «Rechazar» va en estilo destructivo.
 * @param key identifica al alumno: la casilla se desmarca al cambiar de alumno.
 */
@Composable
fun ApprovalChecklist(
    key: Any?,
    photo: ImageBitmap?,
    working: Boolean,
    onTakePhoto: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier
) {
    var checked by rememberSaveable(key) { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        AlertBanner(
            title = "Verifica su credencial física",
            message = "Compara su cara y su matrícula con la credencial impresa antes de tomar la foto.",
            tone = Tone.Info,
            icon = Icons.Rounded.Badge
        )
        Spacer(Modifier.height(Spacing.md))
        if (photo == null) {
            TonalButton("Tomar foto", onClick = onTakePhoto, icon = Icons.Rounded.AddAPhoto, enabled = !working, modifier = Modifier.fillMaxWidth())
            Text(
                "La foto es obligatoria: aparece en su credencial y en cada escaneo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.xs)
            )
        } else {
            LinkButton("Repetir foto", onClick = onTakePhoto, icon = Icons.Rounded.AddAPhoto)
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(
            Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .toggleable(value = checked, role = Role.Checkbox, enabled = !working, onValueChange = { checked = it })
                .padding(vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = checked, onCheckedChange = null)
            Spacer(Modifier.width(Spacing.sm))
            Text("Revisé su credencial", style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(Spacing.sm))
        PrimaryButton(
            "Aprobar acceso", onClick = onApprove, icon = Icons.Rounded.Check, loading = working,
            enabled = photo != null && checked, modifier = Modifier.fillMaxWidth()
        )
        if (photo == null || !checked) {
            Text(
                if (photo == null) "Falta la foto." else "Marca «Revisé su credencial» para aprobar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.xs).align(Alignment.CenterHorizontally)
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        DangerButton("Rechazar", onClick = onReject, icon = Icons.Rounded.Block, enabled = !working, modifier = Modifier.fillMaxWidth())
    }
}

/** Sugerencia mientras no hay resultado. */
@Composable
fun ScanIdleCard(modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth()) {
        Text("Apunta la cámara al QR del alumno", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Spacing.md))
        listOf(
            Icons.AutoMirrored.Rounded.Login to "QR de acceso: verás su tarjeta y si puede entrar.",
            Icons.Rounded.HowToReg to "QR de registro: revisa sus datos y aprueba su acceso."
        ).forEach { (icon, text) ->
            Row(Modifier.padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(Spacing.md))
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
