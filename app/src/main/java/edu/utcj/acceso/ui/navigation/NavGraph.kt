package edu.utcj.acceso.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import edu.utcj.acceso.ui.admin.AdminShell
import edu.utcj.acceso.ui.admin.EvalModeScreen
import edu.utcj.acceso.ui.admin.ManualEntryScreen
import edu.utcj.acceso.ui.auth.LoginScreen
import edu.utcj.acceso.ui.auth.PrivacyNoticeScreen
import edu.utcj.acceso.ui.auth.ProfileSelectScreen
import edu.utcj.acceso.ui.auth.StartViewModel
import edu.utcj.acceso.ui.guard.ChangePinScreen
import edu.utcj.acceso.ui.guard.GuardUnlockScreen
import edu.utcj.acceso.ui.guard.PinSetupScreen
import edu.utcj.acceso.ui.guard.ReauthScreen
import edu.utcj.acceso.ui.kiosk.KioskScreen
import edu.utcj.acceso.ui.splash.SplashScreen
import edu.utcj.acceso.ui.student.DeleteDataScreen
import edu.utcj.acceso.ui.student.RegistrationScreen
import edu.utcj.acceso.ui.student.StudentPanelScreen
import edu.utcj.acceso.ui.theme.AppTheme
import edu.utcj.acceso.ui.theme.Motion
import kotlinx.coroutines.launch
import java.net.URLDecoder

private typealias Enter = AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition
private typealias Exit = AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition

/**
 * Grafo principal. Arranca en [Routes.SPLASH] y [StartViewModel] decide a dónde ir según el perfil
 * fijo del teléfono y la sesión: login, elegir perfil, credencial del alumno o turno del guardia.
 */
@Composable
fun AccesoNavGraph(
    nav: NavHostController = rememberNavController(),
    start: StartViewModel = hiltViewModel()
) {
    val reduced = AppTheme.reducedMotion
    val scope = rememberCoroutineScope()
    val enter: Enter = {
        if (reduced) fadeIn(tween(Motion.SHORT))
        else fadeIn(tween(Motion.MEDIUM)) + slideInHorizontally(tween(Motion.MEDIUM, easing = Motion.emphasized)) { it / 8 }
    }
    val exit: Exit = { fadeOut(tween(Motion.SHORT)) }
    val popEnter: Enter = {
        if (reduced) fadeIn(tween(Motion.SHORT))
        else fadeIn(tween(Motion.MEDIUM)) + slideInHorizontally(tween(Motion.MEDIUM, easing = Motion.emphasized)) { -it / 8 }
    }
    val popExit: Exit = {
        if (reduced) fadeOut(tween(Motion.SHORT))
        else fadeOut(tween(Motion.SHORT)) + slideOutHorizontally(tween(Motion.MEDIUM)) { it / 8 }
    }

    /** Reemplaza toda la pila por [route] (sin «Atrás» a pantallas de acceso). */
    fun goRoot(route: String) = nav.navigate(route) { popUpTo(0) { inclusive = true } }

    /** Recalcula la pantalla de inicio (tras cerrar turno, cerrar sesión o restablecer). */
    fun goStart() = scope.launch { goRoot(start.startRoute()) }

    NavHost(
        navController = nav,
        startDestination = Routes.SPLASH,
        enterTransition = enter,
        exitTransition = exit,
        popEnterTransition = popEnter,
        popExitTransition = popExit
    ) {
        composable(Routes.SPLASH, exitTransition = { fadeOut(tween(Motion.MEDIUM)) }) {
            SplashScreen(onFinished = { goStart() })
        }

        // ---------- Acceso ----------
        composable(Routes.LOGIN) {
            LoginScreen(onNavigate = ::goRoot, onPrivacy = { nav.navigate(Routes.PRIVACY) })
        }
        composable(Routes.PROFILE_SELECT) { ProfileSelectScreen(onNavigate = ::goRoot) }
        composable(Routes.PRIVACY) { PrivacyNoticeScreen(onBack = { nav.popBackStack() }) }

        // ---------- Alumno ----------
        composable(Routes.STUDENT_REGISTER) {
            RegistrationScreen(
                onGoHome = { goRoot(Routes.STUDENT_HOME) },
                onFinish = { goStart() },
                onBack = { if (!nav.popBackStack()) goStart() },
                onDeleteData = { nav.navigate(Routes.deleteData()) }
            )
        }
        composable(Routes.STUDENT_HOME) {
            StudentPanelScreen(
                onReRegister = { nav.navigate(Routes.STUDENT_REGISTER) },
                onDeleteData = { mat -> nav.navigate(Routes.deleteData(mat)) },
                onPrivacy = { nav.navigate(Routes.PRIVACY) },
                onSignedOut = { goStart() },
                onNeedAccess = { goRoot(Routes.STUDENT_REGISTER) }
            )
        }
        composable(
            Routes.DELETE_DATA,
            arguments = listOf(navArgument("matricula") { type = NavType.StringType; defaultValue = "" })
        ) { entry ->
            DeleteDataScreen(
                initialMatricula = URLDecoder.decode(entry.arguments?.getString("matricula").orEmpty(), "UTF-8"),
                onDone = { goStart() },
                onBack = { nav.popBackStack() }
            )
        }

        // ---------- Personal de seguridad ----------
        composable(Routes.GUARD_UNLOCK) {
            GuardUnlockScreen(
                onUnlocked = { goRoot(Routes.ADMIN) },
                onOtherAccount = { nav.navigate(Routes.LOGIN) }
            )
        }
        composable(Routes.GUARD_PIN_SETUP) {
            PinSetupScreen(onDone = { goRoot(Routes.ADMIN) }, onBack = { goRoot(Routes.LOGIN) })
        }
        composable(Routes.CHANGE_PIN) {
            ChangePinScreen(onDone = { nav.popBackStack() }, onBack = { nav.popBackStack() })
        }
        composable(Routes.ADMIN) {
            AdminShell(
                onKiosk = { nav.navigate(Routes.KIOSK) },
                onManualEntry = { mat -> nav.navigate(Routes.manualEntry(mat)) },
                onChangePassword = { nav.navigate(Routes.CHANGE_PIN) },
                onEvalMode = { nav.navigate(Routes.EVAL_MODE) },
                onLogout = { goStart() }
            )
        }
        composable(
            Routes.KIOSK,
            enterTransition = { fadeIn(tween(Motion.MEDIUM)) },
            exitTransition = { fadeOut(tween(Motion.SHORT)) }
        ) {
            KioskScreen(onExitRequest = { nav.navigate(Routes.reauth(Routes.ADMIN)) })
        }
        composable(
            Routes.REAUTH,
            arguments = listOf(navArgument("target") { type = NavType.StringType })
        ) { entry ->
            val target = entry.arguments?.getString("target") ?: Routes.ADMIN
            ReauthScreen(
                onSuccess = { nav.navigate(target) { popUpTo(Routes.KIOSK) { inclusive = true } } },
                onBack = { nav.popBackStack() }
            )
        }
        composable(
            Routes.MANUAL_ENTRY,
            arguments = listOf(navArgument("matricula") { type = NavType.StringType; defaultValue = "" })
        ) { entry ->
            ManualEntryScreen(
                initialMatricula = URLDecoder.decode(entry.arguments?.getString("matricula").orEmpty(), "UTF-8"),
                onBack = { nav.popBackStack() }
            )
        }
        composable(Routes.EVAL_MODE) { EvalModeScreen(onBack = { nav.popBackStack() }) }
    }
}
