package edu.utcj.acceso.sync

import edu.utcj.acceso.data.local.StudentEntity
import edu.utcj.acceso.data.remote.CasetaStamp
import edu.utcj.acceso.data.remote.RemoteStudent
import edu.utcj.acceso.data.remote.StudentMergeAction
import edu.utcj.acceso.data.remote.StudentRemoteMapper
import edu.utcj.acceso.domain.model.StudentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentRemoteMapperTest {

    private val ana = StudentEntity(
        matricula = "20231045",
        nombre = "Ana Sofía López",
        carrera = "Ingeniería en Software",
        status = StudentStatus.APPROVED,
        consentVersion = "2.0.0",
        consentTimestampMs = 1_000,
        createdAtMs = 1_000,
        approvedAtMs = 2_000,
        approvedByGuard = "Guardia Norte",
        correo = "ana@example.com",
        publicKey = "MFkwEwYHKoZIzj0CAQ==",
        updatedAtMs = 2_000
    )

    /** Firestore devuelve los enteros como Long: simula lo que llega del servidor. */
    private fun asFromServer(map: Map<String, Any?>) = map.mapValues { (_, v) -> if (v is Int) v.toLong() else v }

    @Test
    fun roundTrip_keepsEveryField() {
        val remote = StudentRemoteMapper.fromMap(ana.matricula, asFromServer(StudentRemoteMapper.toMap(ana, CasetaStamp("caseta-norte", "uid-norte"))))!!
        assertFalse(remote.deleted)
        assertEquals(ana, with(StudentRemoteMapper) { remote.toEntity() })
    }

    @Test
    fun tombstone_carriesNoPersonalData() {
        val map = StudentRemoteMapper.tombstone("20231045", 5_000, CasetaStamp("caseta-sur", "uid-sur"))
        assertEquals(setOf("matricula", "deleted", "updatedAtMs", "casetaId", "uploadedBy"), map.keys)
        val remote = StudentRemoteMapper.fromMap("20231045", map)!!
        assertTrue(remote.deleted)
        assertEquals(5_000, remote.updatedAtMs)
    }

    @Test
    fun fromMap_rejectsMalformedDocuments() {
        val good = StudentRemoteMapper.toMap(ana, CasetaStamp("caseta", "uid"))
        assertNull(StudentRemoteMapper.fromMap("otra-matricula", good)) // ID ≠ matrícula
        assertNull(StudentRemoteMapper.fromMap(ana.matricula, good + ("status" to "VIP")))
        assertNull(StudentRemoteMapper.fromMap(ana.matricula, good - "updatedAtMs"))
        assertNull(StudentRemoteMapper.fromMap(ana.matricula, good - "nombre"))
    }

    @Test
    fun decide_newerRemoteWins() {
        val remote = remote(updatedAt = 3_000, status = StudentStatus.BAJA)
        val action = StudentRemoteMapper.decide(ana, remote)
        assertEquals(StudentStatus.BAJA, (action as StudentMergeAction.Upsert).entity.status)
    }

    @Test
    fun decide_olderOrEqualRemoteIsIgnored() {
        assertEquals(StudentMergeAction.Ignore, StudentRemoteMapper.decide(ana, remote(updatedAt = 1_500)))
        // Empate = eco de nuestra propia escritura
        assertEquals(StudentMergeAction.Ignore, StudentRemoteMapper.decide(ana, remote(updatedAt = 2_000)))
    }

    @Test
    fun decide_seededLocalRowNeverBeatsTheCloud() {
        val seeded = ana.copy(status = StudentStatus.ACTIVO, publicKey = null, updatedAtMs = 0)
        val action = StudentRemoteMapper.decide(seeded, remote(updatedAt = 1))
        assertTrue(action is StudentMergeAction.Upsert)
    }

    @Test
    fun decide_tombstone() {
        val tomb = RemoteStudent("20231045", deleted = true, updatedAtMs = 9_000)
        assertEquals(StudentMergeAction.Delete, StudentRemoteMapper.decide(ana, tomb))
        assertEquals(StudentMergeAction.Ignore, StudentRemoteMapper.decide(null, tomb))
        assertEquals(StudentMergeAction.Ignore, StudentRemoteMapper.decide(ana.copy(updatedAtMs = 10_000), tomb))
    }

    private fun remote(updatedAt: Long, status: StudentStatus = StudentStatus.APPROVED) = RemoteStudent(
        matricula = ana.matricula, deleted = false, updatedAtMs = updatedAt,
        nombre = ana.nombre, status = status
    )
}
