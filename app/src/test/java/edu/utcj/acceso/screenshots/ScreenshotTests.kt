package edu.utcj.acceso.screenshots

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import edu.utcj.acceso.ui.photo.CapturedPhoto
import edu.utcj.acceso.ui.photo.PhotoCaptureContent
import edu.utcj.acceso.ui.student.ConsentUpdateScreen
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import edu.utcj.acceso.analytics.TestTime
import edu.utcj.acceso.data.repository.SyncStatusLabel
import edu.utcj.acceso.data.repository.SyncUiState
import edu.utcj.acceso.domain.analytics.AlertsEngine
import edu.utcj.acceso.domain.analytics.DashboardCalculator
import edu.utcj.acceso.domain.model.AccessEvent
import edu.utcj.acceso.domain.model.AccessMethod
import edu.utcj.acceso.domain.model.AccessResult
import edu.utcj.acceso.domain.model.Student
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.ui.admin.AccessLogContent
import edu.utcj.acceso.ui.admin.AccessLogUi
import edu.utcj.acceso.ui.admin.AdminActions
import edu.utcj.acceso.ui.admin.AdminSection
import edu.utcj.acceso.ui.admin.AdminShellContent
import edu.utcj.acceso.ui.admin.DashboardContent
import edu.utcj.acceso.ui.admin.DashboardUi
import edu.utcj.acceso.ui.admin.LogRange
import edu.utcj.acceso.ui.admin.SettingsContent
import edu.utcj.acceso.ui.admin.SettingsUi
import edu.utcj.acceso.ui.admin.StudentFilter
import edu.utcj.acceso.ui.admin.StudentsContent
import edu.utcj.acceso.ui.admin.StudentsUi
import edu.utcj.acceso.ui.admin.filterStudents
import edu.utcj.acceso.ui.components.CameraPlaceholder
import edu.utcj.acceso.ui.guard.GuardUnlockContent
import edu.utcj.acceso.ui.auth.LoginContent
import edu.utcj.acceso.ui.auth.ProfileOption
import edu.utcj.acceso.ui.auth.ProfileSelectContent
import edu.utcj.acceso.ui.auth.ProfileSelectUi
import edu.utcj.acceso.data.auth.Account
import edu.utcj.acceso.data.security.AuthOutcome
import edu.utcj.acceso.data.security.KnownGuard
import edu.utcj.acceso.ui.auth.LoginUi
import edu.utcj.acceso.ui.kiosk.KioskContent
import edu.utcj.acceso.ui.kiosk.KioskViewModel
import edu.utcj.acceso.ui.splash.SplashContent
import edu.utcj.acceso.ui.student.QrRenderer
import edu.utcj.acceso.ui.student.QrUi
import edu.utcj.acceso.ui.student.RegStep
import edu.utcj.acceso.ui.student.RegistrationContent
import edu.utcj.acceso.ui.student.RegistrationUi
import edu.utcj.acceso.ui.student.CredentialContent
import edu.utcj.acceso.ui.student.CredentialFace
import edu.utcj.acceso.ui.student.HistoryUi
import edu.utcj.acceso.ui.student.NewsContent
import edu.utcj.acceso.ui.student.NewsUi
import edu.utcj.acceso.ui.student.NoticesContent
import edu.utcj.acceso.ui.student.ProfileContent
import edu.utcj.acceso.ui.student.StudentPanelScaffold
import edu.utcj.acceso.ui.student.StudentSection
import edu.utcj.acceso.data.news.NewsCategory
import edu.utcj.acceso.data.news.NewsPost
import edu.utcj.acceso.data.notices.Notice
import edu.utcj.acceso.data.notices.NoticeKind
import edu.utcj.acceso.data.remote.CloudPass
import edu.utcj.acceso.data.remote.HistoryEntry
import edu.utcj.acceso.data.remote.HistoryResult
import edu.utcj.acceso.data.remote.StudentCloudState
import edu.utcj.acceso.ui.scan.PanelScanResult
import edu.utcj.acceso.ui.scan.ScanCardModel
import edu.utcj.acceso.ui.scan.ScanContent
import edu.utcj.acceso.ui.scan.ScanUi
import edu.utcj.acceso.domain.qr.DenialReason
import edu.utcj.acceso.domain.qr.RegistrationPayload
import edu.utcj.acceso.ui.theme.AccesoUtcjTheme
import edu.utcj.acceso.util.AppWindowSize
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Capturas de pantalla con datos ficticios (Roborazzi + Robolectric, sin emulador).
 *
 * - `./gradlew testDebugUnitTest` solo renderiza (prueba de humo, no escribe PNG).
 * - `./gradlew recordRoborazziDebug` escribe los PNG en `docs/screenshots/`.
 *
 * Se usa movimiento reducido para que las animaciones infinitas (línea de escaneo, shimmer)
 * no impidan que la UI quede en reposo.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class ScreenshotTests {

    @get:Rule
    val compose = createComposeRule()

    /** @param fontScale 1.5 = «texto grande» del sistema (CLAUDE.md §3.8, accesibilidad). */
    private fun shot(name: String, dark: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                AccesoUtcjTheme(darkTheme = dark, reducedMotion = true) { content() }
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onRoot().captureRoboImage("$OUT/$name.png")
    }

    @Test
    fun s00_splash() = shot("00-splash") { SplashContent() }

    @Test
    fun s00b_splashDark() = shot("00b-splash-oscuro", dark = true) { SplashContent() }

    @Test
    @Config(qualifiers = TABLET)
    fun s00c_splashTablet() = shot("00c-splash-tableta") { SplashContent() }

    @Test
    fun s01_login() = shot("01-inicio-de-sesion") { LoginBody(LoginUi()) }

    @Test
    fun s01b_loginDark() = shot("01b-inicio-de-sesion-oscuro", dark = true) { LoginBody(LoginUi()) }

    @Test
    fun s01c_loginExternalGuard() = shot("01c-inicio-de-sesion-personal-externo") {
        LoginBody(LoginUi(showGuardForm = true, email = "vigilancia@seguridad-norte.mx", error = "Correo o contraseña incorrectos."))
    }

    @Composable
    private fun LoginBody(ui: LoginUi) = LoginContent(
        ui = ui, onMicrosoft = {}, onToggleGuard = {}, onEmail = {}, onPassword = {},
        onEmailSignIn = {}, onForgot = {}, onPrivacy = {}
    )

    private val profileUi = ProfileSelectUi(
        account = Account("uid-ana", "al20231045@utcj.edu.mx", "Ana Sofía López"),
        student = ProfileOption.Allowed,
        guard = ProfileOption.Locked("Tu cuenta no está dada de alta como guardia.")
    )

    @Test
    fun s02_profileSelect() = shot("02-elegir-perfil") {
        ProfileSelectContent(profileUi, onChoose = {}, onConfirm = {}, onDismiss = {}, onSignOut = {})
    }

    @Test
    fun s02b_profileSelectDark() = shot("02b-elegir-perfil-oscuro", dark = true) {
        ProfileSelectContent(profileUi, onChoose = {}, onConfirm = {}, onDismiss = {}, onSignOut = {})
    }

    @Test
    fun s03_registrationConsent() = shot("03-registro-consentimiento") {
        RegistrationContent(
            state = RegistrationUi(
                step = RegStep.CONSENT,
                matricula = "20231045",
                nombre = "Ana Sofía López",
                carrera = "Ingeniería en Software · 5A",
                consentAccepted = true
            ),
            onMatricula = {}, onNombre = {}, onCarrera = {}, onGrupo = {}, onCorreo = {}, onConsent = {}, onNext = {}, onBack = {},
            onGoHome = {}, onFinish = {}, onDeleteData = {}
        )
    }

    @Test
    fun s03b_registrationData() = shot("03b-registro-datos") { RegistrationDataBody() }

    @Composable
    private fun RegistrationDataBody() {
        RegistrationContent(
            state = RegistrationUi(
                step = RegStep.DATA, matricula = "20231045", nombre = "Ana Sofía López",
                carrera = "Ingeniería en Software", grupo = "5A", correo = "ana.lopez@utcj.edu.mx"
            ),
            onMatricula = {}, onNombre = {}, onCarrera = {}, onGrupo = {}, onCorreo = {}, onConsent = {}, onNext = {}, onBack = {},
            onGoHome = {}, onFinish = {}, onDeleteData = {}
        )
    }

    private val ana = Student(
        "20231045", "Ana Sofía López", "Ingeniería en Software · 5A", StudentStatus.PENDING,
        consentVersion = "2.0.0", consentTimestampMs = TestTime.at(2026, 9, 1, 9),
        createdAtMs = TestTime.at(2026, 9, 1, 9), correo = "ana.lopez@utcj.edu.mx", hasQrKey = true
    )

    private val approved get() = ana.copy(status = StudentStatus.APPROVED)

    /**
     * Retrato ILUSTRADO para las capturas (nunca una foto real): fondo claro, hombros con el
     * azul institucional, cara y cabello como formas planas.
     */
    private val demoPortrait: ImageBitmap by lazy {
        val bmp = android.graphics.Bitmap.createBitmap(360, 480, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        c.drawColor(0xFFDCE6EE.toInt())
        p.color = 0xFF0B2A4A.toInt(); c.drawOval(android.graphics.RectF(20f, 340f, 340f, 640f), p)
        p.color = 0xFFC08C6A.toInt(); c.drawRect(152f, 260f, 208f, 360f, p)
        c.drawOval(android.graphics.RectF(104f, 112f, 256f, 304f), p)
        p.color = 0xFF2A1C15.toInt(); c.drawArc(android.graphics.RectF(96f, 90f, 264f, 262f), 180f, 180f, true, p)
        bmp.asImageBitmap()
    }

    /** Panel del alumno: credencial con la barra inferior (cara inicial = [face]). */
    @Composable
    private fun CredentialBody(
        status: StudentStatus,
        face: CredentialFace,
        secondsToRenew: Int = 28,
        nowMs: Long = TestTime.at(2026, 10, 8, 7, 42),
        photo: ImageBitmap? = null
    ) {
        StudentPanelScaffold(StudentSection.CREDENTIAL, unreadNotices = 2, onSection = {}) { _, padding ->
            CredentialContent(
                matricula = "20231045",
                student = if (status.allowsAccess()) approved else ana.copy(status = status),
                status = status,
                hasKey = true,
                accessQr = QrUi(QrRenderer.render(DEMO_ACCESS_QR).asImageBitmap(), secondsToRenew, 40),
                registrationQr = QrRenderer.render(DEMO_REGISTRATION_QR).asImageBitmap(),
                nowMs = nowMs,
                contentPadding = padding,
                onFaceChange = {}, onReRegister = {},
                pagerState = rememberPagerState(initialPage = face.ordinal) { CredentialFace.entries.size },
                photo = photo
            )
        }
    }

    @Test
    fun s04_studentCredentialFront() = shot("04-alumno-credencial") { CredentialBody(StudentStatus.APPROVED, CredentialFace.FRONT, photo = demoPortrait) }

    /** Aprobado pero aún sin foto (alumnos aprobados antes de la fase 4): iniciales. */
    @Test
    fun s04f_studentCredentialNoPhoto() = shot("04f-alumno-credencial-sin-foto") { CredentialBody(StudentStatus.APPROVED, CredentialFace.FRONT) }

    /** Reverso a las 7:42 (amanecer en Juárez): código vigente, faltan 28 s para renovarse. */
    @Test
    fun s04b_studentAccessCode() = shot("04b-alumno-codigo-acceso") { CredentialBody(StudentStatus.APPROVED, CredentialFace.BACK) }

    @Test
    fun s04c_studentPendingCode() = shot("04c-alumno-codigo-registro") { CredentialBody(StudentStatus.PENDING, CredentialFace.BACK) }

    /** De noche (21:15) en tema oscuro: la banda del pase sigue la hora real. */
    @Test
    fun s04d_studentCodeNight() = shot("04d-alumno-codigo-noche", dark = true) {
        CredentialBody(StudentStatus.APPROVED, CredentialFace.BACK, secondsToRenew = 9, nowMs = TestTime.at(2026, 10, 8, 21, 15))
    }

    @Test
    fun s04e_studentFrontPendingDark() = shot("04e-alumno-credencial-pendiente-oscuro", dark = true) {
        CredentialBody(StudentStatus.PENDING, CredentialFace.FRONT)
    }

    private val demoNews = listOf(
        NewsPost(1, "Villa Navideña UTCJ 2026", "Consulta el programa de actividades: ¡la magia de la Navidad llega a la UTCJ! La universidad invita a toda su comunidad…", "https://www.utcj.edu.mx/villa-navidena-utcj-2026/", null, TestTime.at(2026, 10, 8, 9)),
        NewsPost(2, "Bazar para Emprendedores", "La comunidad UTCJ se reúne para impulsar el espíritu emprendedor. Si eres alumno o docente y tienes un proyecto…", "https://www.utcj.edu.mx/bazar/", null, TestTime.at(2026, 10, 8, 8)),
        NewsPost(3, "Proceso de pago de titulación – diciembre 2026", "Paso 1: ingresa a SISE y descarga tu referencia de pago en el apartado de Finanzas…", "https://www.utcj.edu.mx/titulacion/", null, TestTime.at(2026, 10, 6, 12)),
        NewsPost(4, "Convocatoria de movilidad internacional", "Estudia un cuatrimestre en el extranjero. Revisa los requisitos y fechas de entrega de documentos…", "https://www.utcj.edu.mx/movilidad/", null, TestTime.at(2026, 9, 20, 12))
    )
    private val demoCategories = listOf(NewsCategory(11, "Noticias UTCJ"), NewsCategory(13, "Convocatorias"), NewsCategory(12, "Eventos"), NewsCategory(83, "Avisos permanentes"))

    @Composable
    private fun NewsBody(ui: NewsUi) {
        StudentPanelScaffold(StudentSection.NEWS, unreadNotices = 2, onSection = {}) { _, padding ->
            NewsContent(ui, TestTime.at(2026, 10, 8, 18), padding, onRefresh = {}, onLoadMore = {}, onCategory = {}, onOpen = {})
        }
    }

    @Test
    fun s17_news() = shot("17-alumno-noticias") {
        NewsBody(NewsUi(posts = demoNews, categories = demoCategories, loading = false))
    }

    @Test
    fun s17b_newsCached() = shot("17b-alumno-noticias-guardadas") {
        NewsBody(NewsUi(posts = demoNews.drop(1), loading = false, fromCache = true, endReached = true))
    }

    @Test
    fun s17c_newsLoading() = shot("17c-alumno-noticias-cargando") { NewsBody(NewsUi()) }

    private val demoNotices = listOf(
        Notice("deny:1", NoticeKind.DENIED_AT_GATE, "No pudiste entrar en Caseta Entrada A", "Motivo: Código vencido. Si crees que es un error, muestra tu credencial física en la caseta.", null, TestTime.at(2026, 10, 8, 7, 12), read = false),
        Notice("inst:1", NoticeKind.URGENT, "Suspensión de clases por viento", "Por alerta de Protección Civil no habrá clases presenciales el viernes. Revisa tu correo institucional.", "https://www.utcj.edu.mx/avisos/", TestTime.at(2026, 10, 7, 20), read = false),
        Notice("acct:APPROVED:1", NoticeKind.ACTIVATED, "Tu credencial fue activada", "Ya puedes entrar con tu código de acceso. Se renueva solo y cada código sirve una vez.", null, TestTime.at(2026, 9, 1, 9), read = true),
        Notice("inst:2", NoticeKind.EVENT, "Feria de empleabilidad", "Más de 40 empresas de la región en el gimnasio, de 9:00 a 14:00.", null, TestTime.at(2026, 8, 28, 10), read = true)
    )

    @Test
    fun s18_notices() = shot("18-alumno-avisos") {
        StudentPanelScaffold(StudentSection.NOTICES, unreadNotices = 2, onSection = {}) { _, padding ->
            NoticesContent(demoNotices, padding, onOpenLink = {})
        }
    }

    @Test
    fun s18b_noticesEmpty() = shot("18b-alumno-avisos-vacio") {
        StudentPanelScaffold(StudentSection.NOTICES, unreadNotices = 0, onSection = {}) { _, padding ->
            NoticesContent(emptyList(), padding, onOpenLink = {})
        }
    }

    private val demoHistory = listOf(
        HistoryEntry("e1", TestTime.at(2026, 10, 8, 7, 14), "Caseta Entrada A", AccessResult.ALLOWED, null),
        HistoryEntry("e2", TestTime.at(2026, 10, 8, 7, 12), "Caseta Entrada A", AccessResult.DENIED, "Código vencido"),
        HistoryEntry("e3", TestTime.at(2026, 10, 7, 6, 58), "Caseta Norte", AccessResult.ALLOWED, null)
    )

    @Test
    fun s19_profile() = shot("19-alumno-perfil") {
        StudentPanelScaffold(StudentSection.PROFILE, unreadNotices = 0, onSection = {}) { _, padding ->
            ProfileContent(
                matricula = "20231045", student = approved, status = StudentStatus.APPROVED,
                history = HistoryUi.Ready(HistoryResult.Loaded(demoHistory)),
                clockOffsetMs = -34_000L,
                cloud = StudentCloudState.Linked("al20231045@utcj.edu.mx", CloudPass.Decided(StudentStatus.APPROVED, "Ian", TestTime.at(2026, 9, 1, 9), keyMatches = true)),
                cloudSigningIn = false, cloudError = null, versionName = "1.3.0", contentPadding = padding, photo = demoPortrait,
                onCloudSignIn = {}, onRefreshHistory = {}, onPrivacy = {}, onReRegister = {},
                onDeleteData = {}, onSignOut = {}, onResetDevice = {}
            )
        }
    }

    @Test
    @Config(qualifiers = KIOSK)
    fun s05_kioskIdle() = shot("05-kiosco-espera") {
        KioskContent(
            state = KioskViewModel.Ui(),
            nowMs = TestTime.at(2026, 10, 8, 7, 42),
            sync = SyncUiState(SyncStatusLabel.ONLINE, 0, "En línea"),
            secondsLeft = 10, totalSeconds = 10,
            onCallGuard = {}, onDismissResult = {}, onExit = {},
            cameraContent = { CameraPlaceholder() }
        )
    }

    @Test
    @Config(qualifiers = KIOSK)
    fun s06_kioskGranted() = shot("06-kiosco-acceso-permitido") {
        KioskContent(
            state = KioskViewModel.Ui(result = allowedCard),
            nowMs = TestTime.at(2026, 10, 8, 7, 42),
            sync = SyncUiState(SyncStatusLabel.ONLINE, 0, "En línea"),
            secondsLeft = 7, totalSeconds = 10,
            onCallGuard = {}, onDismissResult = {}, onExit = {},
            cameraContent = { CameraPlaceholder() }
        )
    }

    @Test
    @Config(qualifiers = KIOSK)
    fun s07_kioskDenied() = shot("07-kiosco-acceso-denegado") {
        KioskContent(
            state = KioskViewModel.Ui(result = deniedCard),
            nowMs = TestTime.at(2026, 10, 8, 7, 44),
            sync = SyncUiState(SyncStatusLabel.PENDING, 3, "Pendientes: 3"),
            secondsLeft = 9, totalSeconds = 10,
            onCallGuard = {}, onDismissResult = {}, onExit = {},
            cameraContent = { CameraPlaceholder() }
        )
    }

    private val shiftGuards = listOf(
        KnownGuard("uid-carlos", "Carlos Méndez", "carlos.mendez@utcj.edu.mx"),
        KnownGuard("uid-lucia", "Lucía Ortiz", "vigilancia@seguridad-norte.mx")
    )

    @Test
    fun s08_guardUnlock() = shot("08-guardia-abrir-turno") {
        GuardUnlockContent("Caseta Norte", shiftGuards, "uid-carlos", onUnlock = { _, _ -> AuthOutcome.Success("") }, onOtherAccount = {})
    }

    @Test
    fun s08b_guardUnlockDark() = shot("08b-guardia-abrir-turno-oscuro", dark = true) {
        GuardUnlockContent("Caseta Norte", shiftGuards, "uid-lucia", onUnlock = { _, _ -> AuthOutcome.Success("") }, onOtherAccount = {})
    }

    @Test
    fun s09_adminDashboardPhone() = shot("09-panel-inicio-telefono") {
        AdminFrame(AdminSection.DASHBOARD, AppWindowSize.Compact) { DashboardBody() }
    }

    @Test
    fun s09c_adminDashboardDark() = shot("09c-panel-inicio-oscuro", dark = true) {
        AdminFrame(AdminSection.DASHBOARD, AppWindowSize.Compact) { DashboardBody() }
    }

    @Test
    @Config(qualifiers = TABLET)
    fun s09b_adminDashboardTablet() = shot("09b-panel-inicio-tableta") {
        AdminFrame(AdminSection.DASHBOARD, AppWindowSize.Expanded) { DashboardBody() }
    }

    @Test
    fun s10_students() = shot("10-panel-alumnos") {
        AdminFrame(AdminSection.STUDENTS, AppWindowSize.Compact) {
            StudentsContent(
                ui = StudentsUi(
                    loading = false,
                    students = filterStudents(FakeData.students, "", StudentFilter.ALL),
                    counts = StudentFilter.entries.associateWith { f -> FakeData.students.count { f.matches(it.status) } }
                ),
                onQuery = {}, onFilter = {}, onApprove = {}, onReject = {}, onDelete = {}, onManualEntry = {}
            )
        }
    }

    @Test
    fun s11_accessLog() = shot("11-panel-bitacora") { AccessLogBody() }

    // ---- Texto grande (fontScale 1.5): nada debe cortarse ni encimarse ----

    @Test
    fun a11y_pass() = shot("a11y-04-codigo-texto-grande", fontScale = 1.5f) { CredentialBody(StudentStatus.APPROVED, CredentialFace.BACK) }

    @Test
    fun a11y_registration() = shot("a11y-03b-registro-texto-grande", fontScale = 1.5f) { RegistrationDataBody() }

    @Test
    fun a11y_dashboard() = shot("a11y-09-panel-texto-grande", fontScale = 1.5f) {
        AdminFrame(AdminSection.DASHBOARD, AppWindowSize.Compact) { DashboardBody() }
    }

    @Test
    fun a11y_accessLog() = shot("a11y-11-bitacora-texto-grande", fontScale = 1.5f) { AccessLogBody() }

    @Test
    fun a11y_scanAllowed() = shot(
        "a11y-14-escaner-texto-grande", fontScale = 1.5f,
        content = scan(ScanUi(result = PanelScanResult.Access(allowedCard, undoSecondsLeft = 4)))
    )

    @Composable
    private fun AccessLogBody() {
        AdminFrame(AdminSection.LOG, AppWindowSize.Compact) {
            AccessLogContent(
                ui = AccessLogUi(
                    loading = false,
                    range = LogRange.Week,
                    events = FakeData.events.sortedByDescending { it.datetimeMs }.take(30),
                    nowMs = FakeData.NOW
                ),
                onQuery = {}, onRange = {}, onResult = {}, onExportCsv = {}, onExportPdf = {}
            )
        }
    }

    @Test
    fun s12_settings() = shot("12-panel-configuracion") {
        AdminFrame(AdminSection.SETTINGS, AppWindowSize.Compact) {
            SettingsContent(
                ui = SettingsUi(maxQrValiditySec = 120),
                sync = SyncUiState(SyncStatusLabel.ONLINE, 0, "En línea"),
                onChange = {}, onImportCsv = {}, onLoadSample = {}, onSyncNow = {},
                onChangePassword = {}, onLogout = {}, onEvalMode = {}, onKiosk = {}
            )
        }
    }

    private val allowedCard = ScanCardModel(
        allowed = true, nombre = "Ana Sofía López", matricula = "20231045",
        carrera = "Ingeniería en Software · 5A", status = StudentStatus.APPROVED,
        timeMs = TestTime.at(2026, 10, 8, 7, 42)
    )
    private val deniedCard = ScanCardModel(
        allowed = false, nombre = "Luis Ramírez Torres", matricula = "20220311",
        carrera = "Redes y Telecomunicaciones", status = StudentStatus.BAJA,
        reasonTitle = DenialReason.BAJA.labelEs, reasonDetail = DenialReason.BAJA.detailEs, reason = DenialReason.BAJA,
        timeMs = TestTime.at(2026, 10, 8, 7, 44)
    )

    private fun scan(ui: ScanUi): @Composable () -> Unit = {
        AdminFrame(AdminSection.SCAN, AppWindowSize.Compact) {
            ScanContent(
                ui = ui, onRegisterEntry = {}, onDeny = {}, onApprove = {}, onReject = {}, onDismiss = {},
                onManualEntry = {}, cameraContent = { CameraPlaceholder() }
            )
        }
    }

    @Test
    fun s13_guardScanner() = shot("13-guardia-escaner", content = scan(ScanUi()))

    @Test
    fun s20_guardTakePhoto() = shot("20-guardia-tomar-foto") {
        PhotoCaptureContent(
            studentName = "Jorge Alberto Núñez", review = null, busy = false, error = null,
            onShutter = {}, onRetake = {}, onUse = {}, onCancel = {}, camera = { CameraPlaceholder() }
        )
    }

    @Test
    fun s20b_guardReviewPhoto() = shot("20b-guardia-revisar-foto") {
        PhotoCaptureContent(
            studentName = "Jorge Alberto Núñez", review = demoPortrait, busy = false, error = null,
            onShutter = {}, onRetake = {}, onUse = {}, onCancel = {}, camera = { CameraPlaceholder() }
        )
    }

    @Test
    fun s21_studentConsentUpdate() = shot("21-alumno-aviso-actualizado") { ConsentUpdateScreen(onAccept = {}, onDeleteData = {}) }

    @Test
    fun s14_guardScanAllowed() = shot("14-guardia-acceso-permitido", content = scan(
        ScanUi(result = PanelScanResult.Access(allowedCard, undoSecondsLeft = 4, photo = demoPortrait))
    ))

    @Test
    fun s15_guardScanDenied() = shot("15-guardia-acceso-denegado", content = scan(
        ScanUi(
            result = PanelScanResult.Access(
                ScanCardModel(
                    allowed = false, nombre = "María Fernanda Ruiz", matricula = "20240077",
                    carrera = "Negocios Internacionales", status = StudentStatus.APPROVED,
                    reasonTitle = DenialReason.EXPIRED.labelEs, reasonDetail = DenialReason.EXPIRED.detailEs, reason = DenialReason.EXPIRED,
                    timeMs = TestTime.at(2026, 10, 8, 7, 51)
                ),
                undoSecondsLeft = null
            )
        )
    ))

    @Test
    fun s16_guardApproveRegistration() = shot("16-guardia-aprobar-registro", content = scan(ScanUi(result = jorgeRegistration)))

    /** Con la foto ya tomada se habilita «Aprobar acceso». */
    @Test
    fun s16b_guardApproveWithPhoto() = shot("16b-guardia-aprobar-con-foto", content = scan(
        ScanUi(result = jorgeRegistration, registrationPhoto = CapturedPhoto(demoPortrait, ByteArray(0)))
    ))

    private val jorgeRegistration = PanelScanResult.Registration(
        payload = RegistrationPayload(
            "20241203", "Jorge Alberto Núñez", "Manufactura · 2B", "jorge.nunez@utcj.edu.mx",
            "3.0.0", ByteArray(91), TestTime.at(2026, 10, 8, 7, 30)
        ),
        kind = PanelScanResult.Registration.Kind.READY,
        previousStatus = StudentStatus.ACTIVO
    )

    @Composable
    private fun AdminFrame(section: AdminSection, size: AppWindowSize, body: @Composable () -> Unit) {
        AdminShellContent(
            section = section,
            windowSize = size,
            pendingCount = 2,
            guardName = "Carlos Méndez",
            sync = SyncUiState(SyncStatusLabel.ONLINE, 0, "En línea"),
            actions = AdminActions()
        ) { body() }
    }

    @Composable
    private fun DashboardBody() {
        val events = FakeData.events
        val todayStart = edu.utcj.acceso.util.TimeUtil.startOfDayMs(FakeData.NOW)
        DashboardContent(
            ui = DashboardUi(
                loading = false,
                stats = DashboardCalculator.compute(events, FakeData.NOW),
                alerts = AlertsEngine.build(events.filter { it.datetimeMs >= todayStart }, 6, 22),
                pendingCount = 2,
                nowMs = FakeData.NOW
            ),
            guardName = "Carlos Méndez",
            onKiosk = {}, onManualEntry = {}, onOpen = {}
        )
    }
}

const val OUT = "../docs/screenshots"

/** Textos fijos para que los QR de las capturas no cambien entre ejecuciones. */
const val DEMO_ACCESS_QR = "UTCJA1.MjAyMzEwNDU.1791476520.1791476580.q0N2aW1wbGVub25jZQ.MEUCIQDdemoSignatureForScreenshotsOnly0000000000000000AiB"
const val DEMO_REGISTRATION_QR = "UTCJR1.MjAyMzEwNDU.QW5hIFNvZsOtYSBMw7NwZXo.SW5nZW5pZXLDrWEgZW4gU29mdHdhcmU.YW5hLmxvcGV6QHV0Y2ouZWR1Lm14.Mi4wLjA." +
    "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEdemoPublicKeyForScreenshotsOnly000000000000000000000000000000000000000000000000.1788274800.MEUCIQDdemo"
const val PHONE = "w393dp-h852dp-port-xxhdpi"
const val TABLET = "w1280dp-h800dp-land-xhdpi"
const val KIOSK = "w1280dp-h800dp-land-xhdpi"

/** Datos ficticios deterministas para las capturas. */
object FakeData {
    val NOW = TestTime.at(2026, 10, 8, 13, 20)

    val students = listOf(
        Student("20231045", "Ana Sofía López", "Ingeniería en Software", StudentStatus.APPROVED, hasQrKey = true),
        Student("20230112", "Diego Hernández", "Mecatrónica", StudentStatus.APPROVED, hasQrKey = true),
        Student("20240077", "María Fernanda Ruiz", "Negocios Internacionales", StudentStatus.PENDING),
        Student("20220311", "Luis Ramírez Torres", "Redes y Telecomunicaciones", StudentStatus.BAJA),
        Student("20230988", "Valeria Castillo", "Ingeniería en Software", StudentStatus.ACTIVO, hasQrKey = true),
        Student("20241203", "Jorge Alberto Núñez", "Manufactura", StudentStatus.PENDING),
        Student("20210544", "Paola Gutiérrez", "Energías Renovables", StudentStatus.SUSPENDIDO),
        Student("20230671", "Ricardo Salinas", "Mantenimiento Industrial", StudentStatus.APPROVED, hasQrKey = true),
        Student("20231999", "Fernanda Ortiz", "Diseño Digital", StudentStatus.REJECTED)
    )

    val events: List<AccessEvent> = buildList {
        var id = 1L
        val names = students.filter { it.status.allowsAccess() }
        // Últimos 6 días: tendencia variable.
        val perDay = listOf(64, 71, 58, 22, 18, 76, 0)
        for (d in 6 downTo 1) {
            val dayStart = edu.utcj.acceso.util.TimeUtil.daysAgoStartMs(d, NOW)
            repeat(perDay[6 - d]) { i ->
                val s = names[i % names.size]
                val t = dayStart + (7 * 60 + (i * 9) % 600) * 60_000L
                add(AccessEvent(id++, t, s.matricula, s.nombre, AccessResult.ALLOWED, AccessMethod.QR, verifyDurationMs = 120))
                if (i % 9 == 0) add(AccessEvent(id++, t + 30_000, s.matricula, s.nombre, AccessResult.DENIED, AccessMethod.QR, reason = "QR vencido"))
            }
        }
        // Hoy: pico a las 7 y 13 h.
        val today = edu.utcj.acceso.util.TimeUtil.startOfDayMs(NOW)
        val hours = listOf(6 to 4, 7 to 21, 8 to 12, 9 to 6, 10 to 5, 11 to 4, 12 to 7, 13 to 9)
        hours.forEach { (h, n) ->
            repeat(n) { i ->
                val s = names[(h + i) % names.size]
                val t = today + h * 3_600_000L + i * 150_000L
                val method = if (i % 11 == 7) AccessMethod.MANUAL else AccessMethod.QR
                val result = if (method == AccessMethod.MANUAL) AccessResult.MANUAL else AccessResult.ALLOWED
                add(
                    AccessEvent(
                        id++, t, s.matricula, s.nombre, result, method,
                        authorizingGuard = if (method == AccessMethod.MANUAL) "Carlos Méndez" else "Caseta Norte",
                        reason = if (method == AccessMethod.MANUAL) "Credencial física verificada" else null,
                        verifyDurationMs = if (method == AccessMethod.QR) 90L + (i * 37) % 120 else null
                    )
                )
            }
        }
        add(AccessEvent(id++, today + 7 * 3_600_000L + 600_000, "20220311", "Luis Ramírez Torres", AccessResult.DENIED, AccessMethod.QR, reason = "Alumno dado de baja"))
        repeat(3) { add(AccessEvent(id++, today + 13 * 3_600_000L + 900_000 + it * 40_000L, "20210544", "Paola Gutiérrez", AccessResult.DENIED, AccessMethod.QR, reason = "Alumno suspendido")) }
        add(AccessEvent(id++, today + 12 * 3_600_000L + 300_000, "20240077", "María Fernanda Ruiz", AccessResult.DENIED, AccessMethod.QR, reason = "Pendiente de aprobación"))
    }
}
