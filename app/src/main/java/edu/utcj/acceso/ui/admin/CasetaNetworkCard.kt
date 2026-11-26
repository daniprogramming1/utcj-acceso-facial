package edu.utcj.acceso.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import edu.utcj.acceso.data.remote.CasetaLinkState
import edu.utcj.acceso.ui.components.AlertBanner
import edu.utcj.acceso.ui.components.AppCard
import edu.utcj.acceso.ui.components.IconBadge
import edu.utcj.acceso.ui.components.SecondaryButton
import edu.utcj.acceso.ui.components.SkeletonBlock
import edu.utcj.acceso.ui.components.TonalButton
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.theme.Spacing

/**
 * «Red de casetas»: dice si esta caseta comparte aprobaciones con las demás por Firestore
 * y, si aún no está dada de alta, muestra el ID que el administrador debe registrar.
 */
@Composable
fun CasetaNetworkCard(
    state: CasetaLinkState,
    onRefresh: () -> Unit,
    onIdCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Hub, Tone.Info, size = 36.dp)
            Spacer(Modifier.width(Spacing.md))
            Text("Red de casetas", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(Spacing.md))
        when (state) {
            CasetaLinkState.Disabled -> AlertBanner(
                title = "Esta caseta trabaja sola",
                tone = Tone.Neutral,
                icon = Icons.Rounded.CloudOff,
                message = "Las aprobaciones se quedan en este dispositivo. Para compartirlas con las demás " +
                    "casetas hay que conectar Firebase (pasos en el README)."
            )
            CasetaLinkState.Connecting, CasetaLinkState.NotCaseta -> ConnectingSkeleton()
            CasetaLinkState.NeedsAccount -> AlertBanner(
                title = "Turno sin cuenta conectada",
                tone = Tone.Warning,
                icon = Icons.Rounded.CloudOff,
                message = "Validas sin problema, pero para compartir con las demás casetas un guardia debe entrar con su cuenta (con internet)."
            )
            CasetaLinkState.GuardInactive -> AlertBanner(
                title = "Tu cuenta no está activa como guardia",
                tone = Tone.Danger,
                icon = Icons.Rounded.ErrorOutline,
                message = "Pide al administrador que active tu alta en guardias. Mientras tanto esta caseta no comparte nada."
            )
            is CasetaLinkState.Pending -> PendingContent(state.casetaId, state.casetaName, onRefresh, onIdCopied)
            is CasetaLinkState.Linked -> AlertBanner(
                title = "Conectada como «${state.casetaName}»",
                tone = Tone.Success,
                icon = Icons.Rounded.CheckCircle,
                message = "Lo que apruebas aquí entra por cualquier caseta, y lo de las demás llega solo. " +
                    "Sin internet sigues validando; se pone al día al volver la señal."
            )
            is CasetaLinkState.Failed -> {
                AlertBanner(
                    title = "No pudimos conectar la caseta",
                    tone = Tone.Danger,
                    icon = Icons.Rounded.ErrorOutline,
                    message = state.userMessage
                )
                Spacer(Modifier.height(Spacing.md))
                SecondaryButton("Reintentar", onRefresh, icon = Icons.Rounded.Refresh)
            }
        }
    }
}

@Composable
private fun ConnectingSkeleton() {
    Column(
        Modifier.semantics { contentDescription = "Buscando la red de casetas" },
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        SkeletonBlock(Modifier.fillMaxWidth(0.6f), height = 18.dp)
        SkeletonBlock(Modifier.fillMaxWidth(), height = 14.dp)
    }
}

@Composable
private fun PendingContent(casetaId: String, casetaName: String, onRefresh: () -> Unit, onIdCopied: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    AlertBanner(
        title = "Falta activar «$casetaName»",
        tone = Tone.Warning,
        icon = Icons.Rounded.HourglassTop,
        message = "Ya está registrada en Firebase, desactivada. Mientras tanto valida sin problema, pero no comparte aprobaciones. " +
            "Pide al administrador que la active (casetas → este ID → activa: true)."
    )
    Spacer(Modifier.height(Spacing.md))
    Text("ID de esta caseta", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(Spacing.xs))
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        SelectionContainer {
            Text(
                casetaId,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm)
            )
        }
    }
    Spacer(Modifier.height(Spacing.md))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        TonalButton("Copiar ID", onClick = {
            clipboard.setText(AnnotatedString(casetaId))
            onIdCopied()
        }, icon = Icons.Rounded.ContentCopy)
        SecondaryButton("Ya la dieron de alta", onRefresh, icon = Icons.Rounded.Refresh)
    }
}
