package edu.utcj.acceso.ui.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NotificationImportant
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import edu.utcj.acceso.data.notices.Notice
import edu.utcj.acceso.data.notices.NoticeKind
import edu.utcj.acceso.ui.components.EmptyState
import edu.utcj.acceso.ui.components.InstitutionalTopBar
import edu.utcj.acceso.ui.components.LinkButton
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.components.screenHorizontalPadding
import edu.utcj.acceso.ui.components.toneColors
import edu.utcj.acceso.ui.theme.AppTheme
import edu.utcj.acceso.ui.theme.AppType
import edu.utcj.acceso.ui.theme.Spacing
import edu.utcj.acceso.util.TimeUtil

private fun NoticeKind.tone(): Tone = when (this) {
    NoticeKind.ACTIVATED -> Tone.Success
    NoticeKind.REJECTED, NoticeKind.DENIED_AT_GATE, NoticeKind.URGENT -> Tone.Danger
    NoticeKind.STATUS_CHANGED -> Tone.Warning
    NoticeKind.GENERAL, NoticeKind.EVENT -> Tone.Info
}

private fun NoticeKind.icon(): ImageVector = when (this) {
    NoticeKind.ACTIVATED -> Icons.Rounded.Verified
    NoticeKind.REJECTED -> Icons.Rounded.Block
    NoticeKind.DENIED_AT_GATE -> Icons.Rounded.DoNotDisturbOn
    NoticeKind.STATUS_CHANGED -> Icons.Rounded.SwapHoriz
    NoticeKind.URGENT -> Icons.Rounded.NotificationImportant
    NoticeKind.EVENT -> Icons.Rounded.Event
    NoticeKind.GENERAL -> Icons.Rounded.Campaign
}

private fun NoticeKind.eyebrow(): String = when (this) {
    NoticeKind.ACTIVATED, NoticeKind.REJECTED, NoticeKind.STATUS_CHANGED -> "TU CUENTA"
    NoticeKind.DENIED_AT_GATE -> "SOLO PARA TI"
    NoticeKind.URGENT -> "URGENTE"
    NoticeKind.EVENT -> "EVENTO"
    NoticeKind.GENERAL -> "UTCJ"
}

@Composable
fun NoticesContent(
    notices: List<Notice>,
    contentPadding: PaddingValues,
    onOpenLink: (String) -> Unit
) {
    Scaffold(
        topBar = { InstitutionalTopBar(title = "Avisos") },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.padding(contentPadding)
    ) { padding ->
        if (notices.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    title = "Todo en orden",
                    message = "Aquí te avisamos cuando se active tu credencial, si cambia tu estatus o si la UTCJ publica algo importante."
                )
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = screenHorizontalPadding(), vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            items(notices, key = { it.id }) { NoticeCard(it, onOpenLink) }
        }
    }
}

@Composable
private fun NoticeCard(n: Notice, onOpenLink: (String) -> Unit) {
    val c = toneColors(n.kind.tone())
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (n.read) 1.dp else 2.dp, if (n.read) AppTheme.extended.cardBorder else c.content.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(Spacing.lg), verticalAlignment = Alignment.Top) {
            Surface(shape = CircleShape, color = c.container, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(n.kind.icon(), contentDescription = null, tint = c.content, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(n.kind.eyebrow(), style = AppType.eyebrow, color = c.content, modifier = Modifier.weight(1f))
                    if (!n.read) {
                        Box(Modifier.size(8.dp).background(c.content, CircleShape).semantics { contentDescription = "Nuevo" })
                    }
                }
                Spacer(Modifier.height(Spacing.xxs))
                Text(n.title, style = MaterialTheme.typography.titleSmall)
                if (n.body.isNotBlank()) {
                    Spacer(Modifier.height(Spacing.xxs))
                    Text(n.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (n.createdAtMs > 0) {
                    Spacer(Modifier.height(Spacing.xs))
                    Text(TimeUtil.formatShortDate(n.createdAtMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                n.link?.let { link ->
                    LinkButton("Ver más", onClick = { onOpenLink(link) }, icon = Icons.AutoMirrored.Rounded.OpenInNew)
                }
            }
        }
    }
}
