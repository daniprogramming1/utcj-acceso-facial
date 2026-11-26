package edu.utcj.acceso.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import edu.utcj.acceso.ui.components.BrandLogo
import edu.utcj.acceso.ui.components.BrandRule
import edu.utcj.acceso.ui.components.CornerPlecas
import edu.utcj.acceso.ui.components.DangerButton
import edu.utcj.acceso.ui.components.ErrorState
import edu.utcj.acceso.ui.components.InstitutionalHeaderArt
import edu.utcj.acceso.ui.components.InstitutionalTopBar
import edu.utcj.acceso.ui.components.OfflineBanner
import edu.utcj.acceso.ui.components.PrimaryButton
import edu.utcj.acceso.ui.components.SecondaryButton
import edu.utcj.acceso.ui.components.StatusPill
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.theme.AccesoUtcjTheme
import edu.utcj.acceso.ui.theme.Spacing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Hoja del sistema de diseño institucional (Fase 1): tokens y componentes base, claro y oscuro. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class DesignSystemScreenshotTests {

    @get:Rule
    val compose = createComposeRule()

    private fun shot(dark: Boolean) {
        compose.mainClock.autoAdvance = false
        compose.setContent { AccesoUtcjTheme(darkTheme = dark, reducedMotion = true) { DesignSheet() } }
        compose.mainClock.advanceTimeBy(500)
        compose.onRoot().captureRoboImage("$OUT/ds-01-sistema-de-diseno${if (dark) "-oscuro" else ""}.png")
    }

    @Test
    fun designSystemLight() = shot(dark = false)

    @Test
    fun designSystemDark() = shot(dark = true)
}

@Composable
private fun DesignSheet() {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        InstitutionalTopBar(title = "Mi Credencial")
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            InstitutionalHeaderArt(height = 96.dp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                BrandLogo(size = 72.dp)
                CornerPlecas(width = 48.dp, height = 72.dp)
                CornerPlecas(width = 48.dp, height = 72.dp, mirrored = true)
            }
            BrandRule()
            Text("Credencial Digital", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(
                "Texto de lectura en Atkinson Hyperlegible: tu código sirve una sola vez.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PrimaryButton("Iniciar sesión con tu cuenta UTCJ", onClick = {}, modifier = Modifier.fillMaxWidth())
            SecondaryButton("Personal de seguridad externo", onClick = {}, icon = Icons.Rounded.Badge, modifier = Modifier.fillMaxWidth())
            DangerButton("Rechazar", onClick = {}, icon = Icons.Rounded.DeleteOutline, modifier = Modifier.fillMaxWidth())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatusPill("Vigente", Tone.Success)
                StatusPill("Suspendido", Tone.Danger)
                StatusPill("Pendiente", Tone.Warning)
                StatusPill("Información", Tone.Info)
                StatusPill("Sin QR", Tone.Neutral)
            }
            OfflineBanner(pending = 3)
            ErrorState(
                title = "No pudimos cargar las noticias",
                message = "Revisa tu conexión. Tu credencial sigue funcionando sin internet.",
                onRetry = {}
            )
        }
    }
}
