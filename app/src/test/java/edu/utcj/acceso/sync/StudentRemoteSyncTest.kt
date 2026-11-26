package edu.utcj.acceso.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import edu.utcj.acceso.data.local.AppDatabase
import edu.utcj.acceso.data.local.StudentEntity
import edu.utcj.acceso.data.remote.CasetaLink
import edu.utcj.acceso.data.remote.FirestoreDataSource
import edu.utcj.acceso.data.remote.RemoteStudent
import edu.utcj.acceso.data.remote.RemoteStudentChange
import edu.utcj.acceso.data.auth.AccountRepository
import edu.utcj.acceso.data.device.DeviceStore
import edu.utcj.acceso.data.sync.StudentRemoteSync
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.testutil.MemoryKeyValueStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Lo que llega de otras casetas se aplica a Room con «gana el más reciente», sin pasar por la red. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StudentRemoteSyncTest {
    private lateinit var db: AppDatabase
    private lateinit var sync: StudentRemoteSync

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        val prefs = MemoryKeyValueStore()
        sync = StudentRemoteSync(CasetaLink(DeviceStore(prefs), AccountRepository(ctx)), FirestoreDataSource(), db.studentDao(), prefs)
    }

    @After
    fun tearDown() = db.close()

    private fun approved(updatedAt: Long, key: String = "llave-norte") = RemoteStudent(
        matricula = "20231045", deleted = false, updatedAtMs = updatedAt,
        nombre = "Ana Sofía López", status = StudentStatus.APPROVED, publicKey = key
    )

    @Test
    fun approvalFromAnotherCaseta_arrivesWithItsKey() = runBlocking {
        sync.apply(listOf(RemoteStudentChange(approved(2_000), serverUpdatedAtMs = 50)))
        val s = db.studentDao().getByMatricula("20231045")!!
        assertEquals(StudentStatus.APPROVED, s.status)
        assertEquals("llave-norte", s.publicKey)
        assertEquals(2_000, s.updatedAtMs)
    }

    @Test
    fun newerLocalChange_isNotOverwritten() = runBlocking {
        db.studentDao().upsert(StudentEntity("20231045", "Ana Sofía López", status = StudentStatus.BAJA, updatedAtMs = 5_000))
        sync.apply(listOf(RemoteStudentChange(approved(2_000), serverUpdatedAtMs = 50)))
        assertEquals(StudentStatus.BAJA, db.studentDao().getByMatricula("20231045")!!.status)
    }

    @Test
    fun tombstone_removesLocalData() = runBlocking {
        sync.apply(listOf(RemoteStudentChange(approved(2_000), serverUpdatedAtMs = 50)))
        sync.apply(listOf(RemoteStudentChange(RemoteStudent("20231045", deleted = true, updatedAtMs = 3_000), 60)))
        assertNull(db.studentDao().getByMatricula("20231045"))
    }

    @Test
    fun sameBatchTwice_isIdempotent() = runBlocking {
        val batch = listOf(RemoteStudentChange(approved(2_000), serverUpdatedAtMs = 50))
        sync.apply(batch)
        sync.apply(batch)
        assertEquals(1, db.studentDao().getApproved().size)
    }
}
