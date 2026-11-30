package edu.utcj.acceso

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import edu.utcj.acceso.data.repository.SettingsRepository
import edu.utcj.acceso.domain.model.ThemeMode
import edu.utcj.acceso.ui.navigation.AccesoNavGraph
import edu.utcj.acceso.ui.theme.AccesoUtcjTheme
import edu.utcj.acceso.ui.theme.Motion
import edu.utcj.acceso.util.LocalWindowSizeClass
import android.content.Intent
import edu.utcj.acceso.system.QuickAccess
import edu.utcj.acceso.ui.student.ShowCodeRequest
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var settings: SettingsRepository

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash nativo (AndroidX): se muestra mientras arranca el proceso, sin Activity extra.
        // Al salir, el logo se encoge y se desvanece sobre la pantalla Compose de bienvenida,
        // que tiene el mismo fondo y logotipo.
        installSplashScreen().setOnExitAnimationListener { provider ->
            provider.view.animate()
                .alpha(0f)
                .scaleX(0.9f)
                .scaleY(0.9f)
                .setDuration(Motion.SHORT.toLong())
                .withEndAction { provider.remove() }
                .start()
        }
        super.onCreate(savedInstanceState)
        handleQuickAccess(intent)
        enableEdgeToEdge()
        setContent {
            val themeMode by settings.themeModeFlow.collectAsStateWithLifecycle()
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                    else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                    else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                )
                onDispose { }
            }
            CompositionLocalProvider(LocalWindowSizeClass provides calculateWindowSizeClass(this)) {
                AccesoUtcjTheme(themeMode = themeMode) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        AccesoNavGraph()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleQuickAccess(intent)
    }

    /** Tile de Ajustes rápidos o atajo del launcher: el panel del alumno abre el reverso. */
    private fun handleQuickAccess(intent: Intent?) {
        if (intent?.action == QuickAccess.ACTION_SHOW_CODE) ShowCodeRequest.request()
    }
}
