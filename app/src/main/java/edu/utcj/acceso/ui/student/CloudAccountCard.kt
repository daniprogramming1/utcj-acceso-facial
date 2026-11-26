package edu.utcj.acceso.ui.student

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import edu.utcj.acceso.data.remote.CloudPass
import edu.utcj.acceso.data.remote.StudentCloudState
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.domain.validation.InstitutionalEmail
import edu.utcj.acceso.ui.components.AlertBanner
import edu.utcj.acceso.ui.components.AppCard
import edu.utcj.acceso.ui.components.IconBadge
import edu.utcj.acceso.ui.components.LinkButton
import edu.utcj.acceso.ui.components.PrimaryButton
import edu.utcj.acceso.ui.components.SecondaryButton
import edu.utcj.acceso.ui.components.SkeletonBlock
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.components.labelEs
import edu.utcj.acceso.ui.theme.Spacing
import edu.utcj.acceso.util.TimeUtil

/**
 * «Tu cuenta UTCJ»: el alumno entra con Microsoft y su teléfono se entera solo de lo que decide
 * la caseta (aprobado, rechazado, suspendido). El pase sigue funcionando sin esto y sin internet.
 */
@Composable
fun CloudAccountCard(
    state: StudentCloudState,
    matricula: String,
    signingIn: Boolean,
    signInError: String?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onReRegister: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state == StudentCloudState.Disabled) return
    AppCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.NotificationsActive, Tone.Info, size = 36.dp)
            Spacer(Modifier.width(Spacing.md))
            Text("Tu cuenta UTCJ", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(Spacing.md))
        when (state) {
            StudentCloudState.Disabled -> Unit
            StudentCloudState.SignedOut -> SignedOutContent(matricula, signingIn, signInError, onSignIn)
            StudentCloudState.Working -> WorkingSkeleton()
            is StudentCloudState.NotStudentAccount -> WrongAccount(
                title = "Esta cuenta no es de alumno UTCJ",
                message = "Entraste como ${state.email}. Usa ${InstitutionalEmail.forMatricula(matricula)}.",
                onSwitch = { onSignOut(); onSignIn() }
            )
            is StudentCloudState.OtherMatricula -> WrongAccount(
                title = "Esa cuenta es de la matrícula ${state.accountMatricula}",
                message = "El pase de este teléfono es de la $matricula. Entra con ${InstitutionalEmail.forMatricula(matricula)}.",
                onSwitch = { onSignOut(); onSignIn() }
            )
            is StudentCloudState.Linked -> {
                PassStatus(state.pass, onReRegister)
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    "Conectado como ${state.email}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinkButton("Desconectar cuenta", onClick = onSignOut)
            }
            is StudentCloudState.Failed -> {
                AlertBanner(
                    title = "No pudimos revisar tu estatus",
                    message = state.userMessage,
                    tone = Tone.Warning,
                    icon = Icons.Rounded.CloudOff
                )
                Spacer(Modifier.height(Spacing.md))
                SecondaryButton("Intentar de nuevo", onClick = { onSignOut(); onSignIn() }, icon = Icons.Rounded.Refresh)
            }
        }
    }
}

@Composable
private fun SignedOutContent(matricula: String, signingIn: Boolean, error: String?, onSignIn: () -> Unit) {
    if (error != null) {
        AlertBanner(title = "No se pudo entrar", message = error, tone = Tone.Warning, icon = Icons.Rounded.CloudOff)
        Spacer(Modifier.height(Spacing.md))
    }
    Text(
        "Entra con tu correo institucional y tu pase se activa solo en cuanto la caseta te apruebe. " +
            "Si te suspenden, también te avisamos aquí antes de llegar a la fila.",
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(Spacing.xs))
    Text(
        InstitutionalEmail.forMatricula(matricula),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(Spacing.md))
    PrimaryButton(
        "Entrar con Microsoft",
        onClick = onSignIn,
        loading = signingIn,
        enabled = !signingIn,
        icon = Icons.AutoMirrored.Rounded.Login,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun WorkingSkeleton() {
    Column(
        Modifier.semantics { contentDescription = "Revisando tu estatus" },
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        SkeletonBlock(Modifier.fillMaxWidth(0.55f), height = 18.dp)
        SkeletonBlock(Modifier.fillMaxWidth(), height = 14.dp)
    }
}

@Composable
private fun WrongAccount(title: String, message: String, onSwitch: () -> Unit) {
    AlertBanner(title = title, message = message, tone = Tone.Warning, icon = Icons.Rounded.PersonOff)
    Spacer(Modifier.height(Spacing.md))
    SecondaryButton("Usar otra cuenta", onClick = onSwitch, icon = Icons.AutoMirrored.Rounded.Login)
}

@Composable
private fun PassStatus(pass: CloudPass, onReRegister: () -> Unit) {
    when (pass) {
        CloudPass.NotYet -> AlertBanner(
            title = "Aún no te aprueban",
            message = "Muestra tu QR de registro en la caseta. Aquí te avisamos al momento.",
            tone = Tone.Info,
            icon = Icons.Rounded.HourglassTop
        )
        CloudPass.Deleted -> AlertBanner(
            title = "Tus datos se borraron",
            message = "Si quieres volver a usar tu pase, regístrate de nuevo y pasa a la caseta.",
            tone = Tone.Neutral,
            icon = Icons.Rounded.DeleteOutline
        )
        is CloudPass.Decided -> DecidedStatus(pass, onReRegister)
    }
}

@Composable
private fun DecidedStatus(pass: CloudPass.Decided, onReRegister: () -> Unit) {
    val who = listOfNotNull(
        pass.approvedByGuard?.let { "por $it" },
        pass.approvedAtMs?.let { "el ${TimeUtil.formatDateTime(it)}" }
    ).joinToString(" ")
    when {
        pass.status.allowsAccess() && pass.keyMatches -> AlertBanner(
            title = "Aprobado: tu pase está activo",
            message = if (who.isNotEmpty()) "Te aprobaron $who. Ya entras por cualquier caseta." else "Ya entras por cualquier caseta.",
            tone = Tone.Success,
            icon = Icons.Rounded.CheckCircle
        )
        pass.status.allowsAccess() -> {
            AlertBanner(
                title = "Te aprobaron con otro teléfono",
                message = "Tu aprobación es para la llave de otro equipo. Regístrate aquí de nuevo y muestra el QR de registro nuevo en la caseta.",
                tone = Tone.Warning,
                icon = Icons.Rounded.Key
            )
            Spacer(Modifier.height(Spacing.md))
            PrimaryButton("Registrarme de nuevo", onClick = onReRegister, icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth())
        }
        pass.status == StudentStatus.REJECTED -> AlertBanner(
            title = "La caseta rechazó tu registro",
            message = "Pasa a la caseta con tu credencial para revisarlo.",
            tone = Tone.Danger,
            icon = Icons.Rounded.Block
        )
        else -> AlertBanner(
            title = "Acceso bloqueado (${pass.status.labelEs()})",
            message = "Tu estatus institucional no permite el acceso. Acude a Servicios Escolares.",
            tone = Tone.Danger,
            icon = Icons.Rounded.Warning
        )
    }
}
