package edu.utcj.acceso.flow

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsNotEnabled
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.mlkit.common.MlKit
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import edu.utcj.acceso.MainActivity
import edu.utcj.acceso.data.local.AccessEventDao
import edu.utcj.acceso.data.local.AccessEventEntity
import edu.utcj.acceso.data.local.StudentDao
import edu.utcj.acceso.data.local.StudentEntity
import edu.utcj.acceso.data.qr.ExternalQrInput
import edu.utcj.acceso.data.photo.StudentPhotoRepository
import edu.utcj.acceso.data.repository.StudentRepository
import edu.utcj.acceso.domain.qr.QrCodec
import edu.utcj.acceso.domain.qr.QrParseResult
import edu.utcj.acceso.data.device.DeviceRole
import edu.utcj.acceso.data.device.DeviceStore
import edu.utcj.acceso.data.repository.AuthRepository
import edu.utcj.acceso.data.security.GuardAuthManager
import edu.utcj.acceso.data.security.KnownGuard
import edu.utcj.acceso.data.repository.SettingsRepository
import edu.utcj.acceso.data.security.KeyValueStore
import edu.utcj.acceso.domain.model.AccessMethod
import edu.utcj.acceso.domain.model.AccessResult
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.domain.qr.QrCrypto
import edu.utcj.acceso.domain.qr.SoftwareQrSigner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.inject.Inject

/**
 * Recorrido real (Hilt + NavGraph + MainActivity) del personal de seguridad:
 * selección de rol → configuración inicial / inicio de sesión → panel → cada sección → kiosco.
 * Reproduce el cierre reportado al pulsar «Entrar al panel».
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, sdk = [34], qualifiers = "w393dp-h852dp-port-xxhdpi")
class GuardFlowTest {

    private companion object {
        const val PIN = "202611"
    }

    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    @Inject lateinit var store: KeyValueStore
    @Inject lateinit var auth: AuthRepository
    @Inject lateinit var events: AccessEventDao
    @Inject lateinit var students: StudentDao
    @Inject lateinit var qrInput: ExternalQrInput
    @Inject lateinit var device: DeviceStore
    @Inject lateinit var guardAuth: GuardAuthManager
    @Inject lateinit var studentRepo: StudentRepository
    @Inject lateinit var photos: StudentPhotoRepository

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        hilt.inject()
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        // En el teléfono ML Kit se inicializa con su ContentProvider; Robolectric no lo ejecuta.
        runCatching { MlKit.initialize(context) }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun SemanticsNodeInteractionsProvider.waitForText(text: String, timeoutMs: Long = 15_000) {
        compose.waitUntil(timeoutMs) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun type(label: String, value: String) {
        compose.onNode(hasSetTextAction() and hasText(label)).performTextInput(value)
    }

    /** Teléfono de caseta con un guardia que ya inició sesión antes (PIN local). */
    private fun registerGuard() {
        device.lockRole(DeviceRole.GUARD)
        guardAuth.setPin(KnownGuard("uid-norte", "Guardia Norte", "norte@utcj.edu.mx"), PIN.toCharArray())
    }

    /** Abre el turno con el PIN (sin internet). */
    private fun openShift() {
        compose.waitForText("Abrir turno")
        type("PIN", PIN)
        compose.onNode(hasText("Abrir turno") and hasClickAction()).performClick()
    }


    /**
     * Fuerza pasadas de DIBUJO (Robolectric no dibuja por sí solo) recorriendo los fotogramas de las
     * animaciones del tablero, para que cualquier excepción de dibujo (NaN, tamaños negativos…) haga fallar la prueba.
     */
    private var drawn = 0

    /** Dibuja toda la ventana en un Bitmap (ejecuta los DrawScope de Compose). */
    private fun drawOnce() {
        compose.waitForIdle()
        scenario!!.onActivity { activity ->
            val root = activity.window.decorView
            val bmp = Bitmap.createBitmap(root.width.coerceAtLeast(1), root.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bmp))
            bmp.recycle()
            drawn++
        }
    }

    private fun drawFrames(frames: Int = 40, stepMs: Long = 40) {
        compose.mainClock.autoAdvance = false
        try {
            repeat(frames) {
                compose.mainClock.advanceTimeBy(stepMs)
                drawOnce()
            }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        check(drawn > 0) { "No se dibujó ningún fotograma" }
    }

    /** El panel abre en Escanear; recorre cada sección y termina en Resumen (el tablero). */
    private fun assertPanelWorks(expectEmpty: Boolean) {
        compose.waitForText("Escanear QR")
        compose.waitForIdle()
        drawFrames()

        for ((nav, marker) in listOf(
            "Aprobar" to "Aprobaciones",
            "Visitantes" to "Visitantes",
            "Bitácora" to "Bitácora",
            "Escanear" to "Escanear QR",
            "Más" to "Más opciones"
        )) {
            compose.onNode(hasText(nav) and hasClickAction(), useUnmergedTree = false).performClick()
            compose.waitForText(marker)
            compose.waitForIdle()
            drawFrames(frames = 10)
        }
        for (item in listOf("Alumnos", "Incidencias", "Configuración", "Resumen")) {
            compose.onNodeWithText("Más").performClick()
            compose.waitForText("Más opciones")
            compose.onNodeWithText(item).performClick()
            compose.waitForIdle()
        }
        compose.waitForText("Actividad reciente")
        drawFrames() // estado de carga (esqueletos) y animación de entrada de las gráficas
        if (expectEmpty) compose.waitForText("Todavía nadie ha cruzado")
        compose.waitForText("Accesos por hora")
        drawFrames()
    }

    @Test
    fun firstRun_showsLogin() {
        launch()
        compose.waitForText("Credencial Digital")
        compose.onNodeWithText("Iniciar sesión con tu cuenta UTCJ").assertExists()
    }

    @Test
    fun login_withExistingPassword_opensEmptyPanel() {
        registerGuard()
        launch()
        openShift()
        assertPanelWorks(expectEmpty = true)
    }

    @Test
    fun login_withData_opensPanel_andKiosk() {
        registerGuard()
        val now = System.currentTimeMillis()
        runBlocking {
            students.upsert(StudentEntity(matricula = "20231234", nombre = "Ana López", status = StudentStatus.PENDING))
            repeat(4) { i ->
                events.insert(
                    AccessEventEntity(
                        datetimeMs = now - i * 60_000L, matricula = "20230001", nombre = "Luis Pérez",
                        result = if (i == 0) AccessResult.ALLOWED else AccessResult.DENIED,
                        method = AccessMethod.QR, verifyDurationMs = 120, syncKey = "k$i"
                    )
                )
            }
        }
        launch()
        openShift()
        assertPanelWorks(expectEmpty = false)
        compose.onNodeWithText("Modo kiosco").performClick()
        compose.waitForIdle()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun tablet_login_opensEmptyPanel_withRail() {
        registerGuard()
        launch()
        openShift()
        compose.waitForText("Escanear QR")
        drawFrames()
        for (item in listOf("Aprobar", "Visitantes", "Bitácora", "Escanear", "Más")) {
            compose.onNode(hasText(item) and hasClickAction()).performClick()
            compose.waitForIdle()
            drawFrames(frames = 10)
        }
        compose.onNodeWithText("Resumen").performClick()
        compose.waitForText("Todavía nadie ha cruzado")
        compose.waitForText("Accesos por hora")
    }

    private fun login() {
        registerGuard()
        launch()
        openShift()
        compose.waitForText("Escanear QR")
    }

    /**
     * Flujo completo con dos «teléfonos»: el alumno genera su QR de registro (llave EC en
     * software), el guardia lo escanea desde Aprobaciones y ve que sin foto no puede aprobar;
     * luego escanea un QR de acceso firmado y ve la tarjeta del alumno con «Acceso permitido».
     * Robolectric no tiene cámara: la aprobación con foto se prueba en ScanViewModelTest.
     */
    @Test
    fun guard_approvesRegistrationQr_thenScansAccessQr_showsStudentCard() {
        val phone = SoftwareQrSigner.generate()
        val now = System.currentTimeMillis()
        // Horario que incluye la hora actual, para que la prueba pase a cualquier hora.
        // Misma zona que usa la app para decidir el horario (no la zona por defecto de la JVM).
        val hour = edu.utcj.acceso.util.TimeUtil.hourOfDay(now)
        SettingsRepository(store).setHours(hour, (hour + 2) % 24)
        val registration = QrCrypto.registrationQr(phone, "20249999", "Ana López Núñez", "TI · 5A", "ana@utcj.edu.mx", "2.0.0", now)
        login()

        compose.onNode(hasText("Aprobar") and hasClickAction()).performClick()
        compose.waitForText("Escanear QR")
        compose.onNodeWithText("Escanea el QR de registro del alumno para ver sus datos y aprobarlo.").performClick()
        compose.waitForText("Acceso y registro de alumnos")
        drawFrames(frames = 5)

        qrInput.submit(registration)
        compose.waitForText("QR de registro")
        compose.waitForText("Ana López Núñez")
        // La foto es obligatoria: sin ella «Aprobar acceso» está deshabilitado.
        compose.onNode(hasText("Aprobar acceso") and hasClickAction()).assertIsNotEnabled()
        compose.onNode(hasText("Tomar foto") and hasClickAction()).performScrollTo().performClick()
        compose.waitForText("Foto de la credencial")
        compose.onNodeWithContentDescription("Cancelar foto").performClick()
        // Queda al final de la tarjeta, bajo el borde de la pantalla.
        compose.onNode(hasText("Ahora no") and hasClickAction()).performScrollTo().performClick()
        compose.waitForText("Coloca el QR dentro del recuadro")
        // Lo que hace la caseta al tocar «Aprobar acceso» con la foto ya tomada.
        val payload = (QrCodec.parse(registration) as QrParseResult.Registration).payload
        runBlocking {
            studentRepo.approveFromRegistration(payload, "Guardia Norte", approve = true)
            photos.saveTaken("20249999", byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()))
        }
        val saved = runBlocking { students.getByMatricula("20249999") }
        assertNotNull(saved)
        assertEquals(StudentStatus.APPROVED, saved!!.status)
        assertNotNull(saved.publicKey)

        qrInput.submit(QrCrypto.accessQr(phone, "20249999", 60, System.currentTimeMillis()))
        compose.waitForText("Acceso permitido")
        compose.waitForText("Matrícula 20249999")
        drawFrames(frames = 5)
        // El permitido se registra al instante, sin esperar la cuenta de «No permitir».
        compose.waitUntil(5_000) {
            runBlocking { events.getSince(0) }.any { it.matricula == "20249999" && it.result == AccessResult.ALLOWED && it.method == AccessMethod.QR }
        }
        clickButton("Listo")
        compose.waitForText("Coloca el QR dentro del recuadro")

        // Un QR vencido del mismo alumno se rechaza con el motivo.
        qrInput.submit(QrCrypto.accessQr(phone, "20249999", 30, System.currentTimeMillis() - 5 * 60_000))
        compose.waitForText("QR vencido")
        compose.waitForText("Acceso denegado")
    }

    /** La tarjeta del escáner tiene scroll: se desplaza hasta el botón (si hace falta) antes de tocarlo. */
    private fun clickButton(text: String) {
        compose.waitForText(text)
        val node = compose.onNode(hasText(text) and hasClickAction())
        runCatching { node.performScrollTo() }
        node.performClick()
    }
}
