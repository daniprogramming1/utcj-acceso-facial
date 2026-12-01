package edu.utcj.acceso.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import androidx.compose.ui.graphics.ImageBitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import edu.utcj.acceso.data.auth.AccountRepository
import edu.utcj.acceso.data.device.DeviceStore
import edu.utcj.acceso.data.local.AppDatabase
import edu.utcj.acceso.data.photo.PhotoCodec
import edu.utcj.acceso.data.photo.StudentPhotoRepository
import edu.utcj.acceso.data.qr.ExternalQrInput
import edu.utcj.acceso.data.qr.QrAccessService
import edu.utcj.acceso.data.remote.CasetaLink
import edu.utcj.acceso.data.remote.FirestoreDataSource
import edu.utcj.acceso.data.remote.StudentStatusCsvDataSource
import edu.utcj.acceso.data.repository.AccessLogRepository
import edu.utcj.acceso.data.repository.AuthRepository
import edu.utcj.acceso.data.repository.SettingsRepository
import edu.utcj.acceso.data.repository.StudentRepository
import edu.utcj.acceso.data.security.GuardAuthManager
import edu.utcj.acceso.data.sync.CasetaOutbox
import edu.utcj.acceso.data.sync.SyncQueue
import edu.utcj.acceso.domain.model.ConsentRecord
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.domain.qr.QrCrypto
import edu.utcj.acceso.domain.qr.SoftwareQrSigner
import edu.utcj.acceso.testutil.MemoryKeyValueStore
import edu.utcj.acceso.ui.photo.CapturedPhoto
import edu.utcj.acceso.ui.scan.PanelScanResult
import edu.utcj.acceso.ui.scan.ScanViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Aprobar un QR de registro exige la foto que toma el guardia, y la foto queda en la caseta. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class RegistrationPhotoTest {
    private lateinit var db: AppDatabase
    private lateinit var photos: StudentPhotoRepository
    private lateinit var vm: ScanViewModel
    private val phone = SoftwareQrSigner.generate()

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        val settings = SettingsRepository(MemoryKeyValueStore())
        val prefs = MemoryKeyValueStore()
        val device = DeviceStore(prefs)
        val auth = AuthRepository(GuardAuthManager(prefs), CasetaLink(device, AccountRepository(ctx)))
        val outbox = CasetaOutbox(ctx, SyncQueue(db.syncQueueDao()), device)
        photos = StudentPhotoRepository(ctx, outbox, FirestoreDataSource())
        runBlocking { photos.clearAll() }
        val students = StudentRepository(db.studentDao(), StudentStatusCsvDataSource(ctx), outbox, photos)
        val service = QrAccessService(students, db.usedNonceDao(), settings, AccessLogRepository(db.accessEventDao(), SyncQueue(db.syncQueueDao()), ctx, auth))
        vm = ScanViewModel(service, ExternalQrInput(), students, auth, photos, settings)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun approve_withoutPhoto_doesNothing_thenWithPhoto_approvesAndKeepsPhoto() {
        val qr = QrCrypto.registrationQr(phone, MAT, "Ana López", "TI · 5A", null, ConsentRecord.CURRENT_VERSION, System.currentTimeMillis())
        vm.onCode(qr)
        waitUntil { vm.ui.value.result is PanelScanResult.Registration }

        vm.approveRegistration()
        settle()
        assertNull("sin foto no se aprueba", runBlocking { db.studentDao().getByMatricula(MAT) })
        assertTrue(vm.ui.value.result is PanelScanResult.Registration)

        val jpeg = PhotoCodec.encode(portrait())
        assertTrue("~50 KB como máximo: ${jpeg.size}", jpeg.size <= PhotoCodec.TARGET_BYTES)
        vm.setRegistrationPhoto(CapturedPhoto(ImageBitmap(1, 1), jpeg))
        vm.approveRegistration()
        waitUntil { runBlocking { db.studentDao().getByMatricula(MAT) }?.status == StudentStatus.APPROVED }
        waitUntil { runBlocking { photos.localJpeg(MAT) } != null }
        assertEquals(jpeg.size, runBlocking { photos.localJpeg(MAT) }!!.size)
        assertNull("vuelve a escanear", vm.ui.value.result)
    }

    @Test
    fun deletingStudentData_removesPhoto() {
        runBlocking {
            photos.saveTaken(MAT, PhotoCodec.encode(portrait()))
            assertNotNull(photos.localJpeg(MAT))
            photos.delete(MAT)
            assertNull(photos.localJpeg(MAT))
        }
    }

    /** Retrato sintético (nunca una foto real): fondo y dos bloques de color. */
    private fun portrait(): Bitmap = Bitmap.createBitmap(PhotoCodec.WIDTH, PhotoCodec.HEIGHT, Bitmap.Config.ARGB_8888).apply {
        for (y in 0 until height) for (x in 0 until width) {
            setPixel(x, y, if (y > height * 0.7f) Color.rgb(20, 40, 70) else if ((x - width / 2) * (x - width / 2) + (y - height / 3) * (y - height / 3) < 90 * 90) Color.rgb(200, 160, 130) else Color.rgb(230, 236, 242))
        }
    }

    private fun settle() = repeat(20) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(5) }

    private fun waitUntil(timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(10)
        }
        throw AssertionError("No se cumplió la condición a tiempo")
    }

    private companion object {
        const val MAT = "20249998"
    }
}
