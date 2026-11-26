package edu.utcj.acceso.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import edu.utcj.acceso.domain.model.AccessMethod
import edu.utcj.acceso.domain.model.AccessResult
import edu.utcj.acceso.domain.model.IncidentCategory
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.ui.theme.AppShapes
import edu.utcj.acceso.ui.theme.Spacing

/* Etiquetas en español y tonos para enums del dominio. */

fun StudentStatus.labelEs(): String = when (this) {
    StudentStatus.PENDING -> "Pendiente"
    StudentStatus.APPROVED -> "Aprobado"
    StudentStatus.REJECTED -> "Rechazado"
    StudentStatus.BAJA -> "Baja"
    StudentStatus.SUSPENDIDO -> "Suspendido"
    StudentStatus.ACTIVO -> "Activo"
}

fun StudentStatus.tone(): Tone = when (this) {
    StudentStatus.APPROVED, StudentStatus.ACTIVO -> Tone.Success
    StudentStatus.PENDING -> Tone.Warning
    StudentStatus.REJECTED -> Tone.Danger
    StudentStatus.BAJA, StudentStatus.SUSPENDIDO -> Tone.Neutral
}

fun AccessResult.labelEs(): String = when (this) {
    AccessResult.ALLOWED -> "Permitido"
    AccessResult.DENIED -> "Denegado"
    AccessResult.MANUAL -> "Manual"
    AccessResult.QR -> "QR"
}

fun AccessResult.tone(): Tone = when (this) {
    AccessResult.ALLOWED -> Tone.Success
    AccessResult.DENIED -> Tone.Danger
    AccessResult.MANUAL -> Tone.Info
    AccessResult.QR -> Tone.Brand
}

fun AccessMethod.labelEs(): String = when (this) {
    // FACE / FINGERPRINT solo aparecen en registros históricos (versiones 1.1.x).
    AccessMethod.FACE -> "Rostro"
    AccessMethod.FINGERPRINT -> "Huella"
    AccessMethod.QR -> "QR"
    AccessMethod.MANUAL -> "Manual"
    AccessMethod.FALLBACK -> "Respaldo"
}

fun AccessMethod.icon(): ImageVector = when (this) {
    AccessMethod.FACE -> Icons.Rounded.Face
    AccessMethod.FINGERPRINT -> Icons.Rounded.Fingerprint
    AccessMethod.QR -> Icons.Rounded.QrCode2
    AccessMethod.MANUAL -> Icons.Rounded.EditNote
    AccessMethod.FALLBACK -> Icons.Rounded.Badge
}

fun IncidentCategory.labelEs(): String = when (this) {
    IncidentCategory.SEGURIDAD -> "Seguridad"
    IncidentCategory.ACCESO_NO_AUTORIZADO -> "Acceso no autorizado"
    IncidentCategory.COMPORTAMIENTO -> "Comportamiento"
    IncidentCategory.TECNICO -> "Técnico"
    IncidentCategory.OTRO -> "Otro"
}

fun IncidentCategory.tone(): Tone = when (this) {
    IncidentCategory.SEGURIDAD -> Tone.Danger
    IncidentCategory.ACCESO_NO_AUTORIZADO -> Tone.Warning
    IncidentCategory.COMPORTAMIENTO -> Tone.Info
    IncidentCategory.TECNICO -> Tone.Neutral
    IncidentCategory.OTRO -> Tone.Brand
}

/** Ícono por defecto de cada tono: ningún estado se comunica solo con color. */
fun Tone.defaultIcon(): ImageVector = when (this) {
    Tone.Brand -> Icons.Rounded.Verified
    Tone.Success -> Icons.Rounded.CheckCircle
    Tone.Warning -> Icons.Rounded.Schedule
    Tone.Danger -> Icons.Rounded.Cancel
    Tone.Info -> Icons.Rounded.Info
    Tone.Neutral -> Icons.Rounded.RemoveCircleOutline
}

/** Chip de estado: ícono + texto (el ícono del tono si no se indica otro). */
@Composable
fun StatusPill(
    text: String,
    tone: Tone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val c = toneColors(tone)
    Row(
        modifier
            .background(c.container, AppShapes.pill)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon ?: tone.defaultIcon(), contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = c.content, maxLines = 1)
    }
}

@Composable
fun StudentStatusChip(status: StudentStatus, modifier: Modifier = Modifier) =
    StatusPill(status.labelEs(), status.tone(), modifier)

@Composable
fun AccessResultChip(result: AccessResult, modifier: Modifier = Modifier) =
    StatusPill(result.labelEs(), result.tone(), modifier)

@Composable
fun MethodLabel(method: AccessMethod, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Icon(method.icon(), contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(method.labelEs(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
