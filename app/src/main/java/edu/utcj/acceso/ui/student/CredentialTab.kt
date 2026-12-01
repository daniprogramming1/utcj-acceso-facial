package edu.utcj.acceso.ui.student

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import edu.utcj.acceso.ui.photo.CredentialPhoto
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.utcj.acceso.brand.BrandConfig
import edu.utcj.acceso.data.repository.SettingsRepository
import edu.utcj.acceso.domain.model.Student
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.domain.time.DayPhase
import edu.utcj.acceso.domain.time.horizonProgress
import edu.utcj.acceso.ui.components.AlertBanner
import edu.utcj.acceso.ui.components.BrandLogo
import edu.utcj.acceso.ui.components.CornerPlecas
import edu.utcj.acceso.ui.components.HorizonBand
import edu.utcj.acceso.ui.components.InstitutionalTopBar
import edu.utcj.acceso.ui.components.PlecaStripe
import edu.utcj.acceso.ui.components.PrimaryButton
import edu.utcj.acceso.ui.components.StatusPill
import edu.utcj.acceso.ui.components.TonalButton
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.components.screenHorizontalPadding
import edu.utcj.acceso.ui.theme.AppTheme
import edu.utcj.acceso.ui.theme.AppType
import edu.utcj.acceso.ui.theme.Motion
import edu.utcj.acceso.ui.theme.Spacing
import edu.utcj.acceso.util.TimeUtil
import kotlinx.coroutines.launch

/** Caras de la credencial. */
enum class CredentialFace { FRONT, BACK }

/** Proporción de la tarjeta en pantalla (vertical, como la credencial en el teléfono). */
private const val CARD_ASPECT = 0.76f
private val CARD_MAX_WIDTH = 380.dp
private val PHOTO_WIDTH = 116.dp

/** Etiqueta que muestra la credencial (más cercana a una credencial que «Aprobado»). */
fun StudentStatus.credentialLabel(): String = when (this) {
    StudentStatus.APPROVED, StudentStatus.ACTIVO -> "Vigente"
    StudentStatus.PENDING -> "Pendiente"
    StudentStatus.REJECTED -> "Rechazado"
    StudentStatus.SUSPENDIDO -> "Suspendido"
    StudentStatus.BAJA -> "Baja"
}

fun StudentStatus.credentialTone(): Tone = when (this) {
    StudentStatus.APPROVED, StudentStatus.ACTIVO -> Tone.Success
    StudentStatus.PENDING -> Tone.Warning
    StudentStatus.REJECTED, StudentStatus.SUSPENDIDO, StudentStatus.BAJA -> Tone.Danger
}

private fun StudentStatus.isBlocked() =
    this == StudentStatus.REJECTED || this == StudentStatus.SUSPENDIDO || this == StudentStatus.BAJA

/** «Ingeniería en Software · 5A» → carrera y grupo (el grupo es opcional). */
fun splitCareerGroup(raw: String?): Pair<String, String?> {
    val text = raw?.trim().orEmpty()
    val parts = text.split(" · ", limit = 2)
    return if (parts.size == 2) parts[0].trim() to parts[1].trim().ifBlank { null } else text to null
}

@Composable
fun CredentialContent(
    matricula: String,
    student: Student?,
    status: StudentStatus,
    hasKey: Boolean,
    accessQr: QrUi?,
    registrationQr: ImageBitmap?,
    nowMs: Long,
    contentPadding: PaddingValues,
    onFaceChange: (CredentialFace) -> Unit,
    onReRegister: () -> Unit,
    pagerState: PagerState = rememberPagerState { CredentialFace.entries.size },
    photo: ImageBitmap? = null
) {
    val scope = rememberCoroutineScope()
    val face = CredentialFace.entries[pagerState.currentPage]
    LaunchedEffect(pagerState.settledPage) { onFaceChange(CredentialFace.entries[pagerState.settledPage]) }
    Scaffold(
        topBar = { InstitutionalTopBar(title = "Mi Credencial") },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.padding(contentPadding)
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = screenHorizontalPadding(), vertical = Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!hasKey) {
                MissingKeyBanner(onReRegister)
                Spacer(Modifier.height(Spacing.lg))
            }
            Box(Modifier.fillMaxWidth().widthIn(max = CARD_MAX_WIDTH).aspectRatio(CARD_ASPECT)) {
                HorizontalPager(
                    state = pagerState,
                    pageSpacing = Spacing.lg,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (CredentialFace.entries[page]) {
                        CredentialFace.FRONT -> CredentialFront(matricula, student, status, photo)
                        CredentialFace.BACK -> CredentialBack(status, hasKey, accessQr, registrationQr, nowMs)
                    }
                }
            }
            Spacer(Modifier.height(Spacing.md))
            PageDots(current = pagerState.currentPage, count = CredentialFace.entries.size)
            Spacer(Modifier.height(Spacing.lg))
            val toBack = face == CredentialFace.FRONT
            val action = { scope.launch { pagerState.animateScrollToPage(if (toBack) 1 else 0) }; Unit }
            Box(Modifier.fillMaxWidth().widthIn(max = CARD_MAX_WIDTH)) {
                if (toBack) {
                    PrimaryButton("Mostrar código de acceso", onClick = action, icon = Icons.Rounded.QrCode2, modifier = Modifier.fillMaxWidth())
                } else {
                    TonalButton("Ver mi credencial", onClick = action, icon = Icons.Rounded.Badge, modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

/** Indicador de página: el punto activo se alarga (se distingue sin depender del color). */
@Composable
private fun PageDots(current: Int, count: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        modifier = Modifier.semantics { contentDescription = "Cara ${current + 1} de $count" }
    ) {
        repeat(count) { i ->
            val active = i == current
            val color by animateColorAsState(
                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                tween(Motion.STATE), label = "dot"
            )
            Box(Modifier.size(width = if (active) 22.dp else 8.dp, height = 8.dp).background(color, CircleShape))
        }
    }
}

@Composable
private fun CardSurface(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, AppTheme.extended.cardBorder),
        shadowElevation = 6.dp
    ) { content() }
}

/** Franja oscura superior de ambas caras, con la pleca institucional debajo. */
@Composable
private fun CardStrip(eyebrow: String, trailing: @Composable () -> Unit = {}) {
    val ext = AppTheme.extended
    Column {
        Row(
            Modifier.fillMaxWidth().background(ext.topBar).padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandLogo(size = 30.dp)
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(eyebrow, style = AppType.eyebrow, color = ext.onTopBar, modifier = Modifier.semantics { heading() })
                Text(
                    BrandConfig.INSTITUTION_SHORT + " · Ciudad Juárez",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.onTopBar.copy(alpha = 0.78f)
                )
            }
            trailing()
        }
        PlecaStripe()
    }
}

@Composable
private fun CredentialFront(matricula: String, student: Student?, status: StudentStatus, photo: ImageBitmap?) {
    val (career, group) = splitCareerGroup(student?.carrera)
    val name = student?.nombre ?: matricula
    CardSurface {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CardStrip("CREDENCIAL DIGITAL")
            Spacer(Modifier.height(Spacing.lg))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CornerPlecas(Modifier.weight(1f), height = 132.dp)
                CredentialPhoto(photo, name, Modifier.width(PHOTO_WIDTH).padding(horizontal = Spacing.sm)) { PhotoPlaceholder(name, it) }
                CornerPlecas(Modifier.weight(1f), height = 132.dp, mirrored = true)
            }
            Spacer(Modifier.height(Spacing.lg))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("MATRÍCULA $matricula", style = AppType.eyebrow, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    name.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(Spacing.xs))
                if (career.isNotBlank()) {
                    Text(career, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    listOfNotNull(group?.let { "Grupo $it" }, "Estudiante").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(Spacing.md))
                StatusPill(status.credentialLabel(), status.credentialTone())
                Spacer(Modifier.height(Spacing.lg))
            }
        }
    }
}

/**
 * Lugar de la foto (proporción 3:4) mientras no hay: la toma el guardia al aprobar.
 * Iniciales sobre el verde institucional.
 */
@Composable
fun PhotoPlaceholder(name: String, modifier: Modifier = Modifier) {
    val initials = name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    Box(
        modifier.aspectRatio(3f / 4f)
            .background(BrandConfig.palette.primary.copy(alpha = 0.12f), MaterialTheme.shapes.medium)
            .semantics { contentDescription = "Sin foto todavía: la toma el guardia al aprobarte" },
        contentAlignment = Alignment.Center
    ) {
        Text(initials, style = MaterialTheme.typography.displaySmall, color = BrandConfig.palette.primary, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CredentialBack(status: StudentStatus, hasKey: Boolean, accessQr: QrUi?, registrationQr: ImageBitmap?, nowMs: Long) {
    CardSurface {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CardStrip(if (status.allowsAccess()) "CÓDIGO DE ACCESO" else "CÓDIGO DE REGISTRO") {
                StatusPill(status.credentialLabel(), status.credentialTone())
            }
            Column(
                Modifier.fillMaxWidth().padding(Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    !hasKey -> BackMessage("Sin llave segura", "Regístrate de nuevo para generar tu código en este teléfono.", Icons.Rounded.Key)
                    status.isBlocked() -> BackMessage(
                        "Tu credencial no da acceso",
                        if (status == StudentStatus.REJECTED) "Tu registro fue rechazado. Acude a Servicios Escolares con tu credencial física."
                        else "Tu estatus es «${status.credentialLabel()}». Acude a Servicios Escolares.",
                        Icons.Rounded.Block
                    )
                    status.allowsAccess() -> AccessCode(accessQr, nowMs)
                    else -> RegistrationCode(registrationQr)
                }
            }
        }
    }
}

@Composable
private fun AccessCode(qr: QrUi?, nowMs: Long) {
    val view = LocalView.current
    // TalkBack: solo «Código renovado», nunca la cuenta de cada segundo.
    LaunchedEffect(qr?.generation) {
        if ((qr?.generation ?: 0) > 0) view.announceForAccessibility("Código renovado")
    }
    val total = qr?.renewEverySeconds ?: SettingsRepository.STUDENT_QR_RENEW_SEC
    val left = qr?.secondsToRenew ?: total
    QrImage(qr?.image, if (qr == null) "Generando tu código de acceso" else "Código de acceso. Muéstralo al guardia o al kiosco.")
    Spacer(Modifier.height(Spacing.md))
    Box(Modifier.semantics(mergeDescendants = true) { contentDescription = "Se renueva solo" }) {
        HorizonBand(
            progress = horizonProgress(left, total),
            phase = DayPhase.ofHour(TimeUtil.hourOfDay(nowMs)),
            label = if (qr == null) "…" else "$left s",
            contentDescription = "Se renueva solo"
        )
    }
    Spacer(Modifier.height(Spacing.sm))
    Text(
        "Muéstralo al guardia o al kiosco. Cada código sirve una sola vez.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun RegistrationCode(image: ImageBitmap?) {
    QrImage(image, "Código de registro")
    Spacer(Modifier.height(Spacing.md))
    Text(
        "Muéstrale este código al guardia una sola vez para activar tu credencial",
        style = MaterialTheme.typography.titleSmall,
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(Spacing.xs))
    Text(
        "En cuanto te apruebe, tu credencial se activa sola en este teléfono.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun BackMessage(title: String, message: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Spacer(Modifier.height(Spacing.xl))
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(56.dp))
    Spacer(Modifier.height(Spacing.md))
    Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Spacer(Modifier.height(Spacing.xs))
    Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun QrImage(image: ImageBitmap?, description: String) {
    Box(
        Modifier.fillMaxWidth(0.78f).widthIn(max = 240.dp).aspectRatio(1f)
            // El QR siempre va sobre blanco puro para que cualquier cámara lo lea.
            .background(Color.White, MaterialTheme.shapes.medium)
            .padding(Spacing.sm)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (image != null) Image(image, contentDescription = null, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.size(96.dp))
    }
}

@Composable
private fun MissingKeyBanner(onReRegister: () -> Unit) {
    AlertBanner(
        title = "Este teléfono no tiene tu llave segura",
        message = "Pasa si borraste los datos de la app o cambiaste de teléfono. Regístrate de nuevo y muestra tu nuevo código de registro al guardia.",
        tone = Tone.Warning,
        icon = Icons.Rounded.Key,
        action = { TonalButton("Registrarme de nuevo", onClick = onReRegister, icon = Icons.Rounded.Refresh) }
    )
}
