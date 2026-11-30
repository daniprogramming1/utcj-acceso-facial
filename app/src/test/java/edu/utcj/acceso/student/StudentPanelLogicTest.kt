package edu.utcj.acceso.student

import edu.utcj.acceso.data.news.NewsText
import edu.utcj.acceso.data.notices.NoticeKind
import edu.utcj.acceso.data.notices.NoticeRepository
import edu.utcj.acceso.data.remote.HistoryEntry
import edu.utcj.acceso.data.time.ServerClock
import edu.utcj.acceso.domain.model.AccessResult
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.ui.student.credentialLabel
import edu.utcj.acceso.ui.student.splitCareerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** Lógica pura del panel del alumno: texto de noticias, avisos, reloj y credencial. */
class StudentPanelLogicTest {

    private val juarez = ZoneId.of("America/Ciudad_Juarez")
    private fun at(y: Int, m: Int, d: Int, h: Int) = LocalDateTime.of(y, m, d, h, 0).atZone(juarez).toInstant().toEpochMilli()

    // ---------- Noticias ----------

    @Test
    fun title_decodesNumericAndNamedEntities() {
        assertEquals("Proceso de pago – «Diciembre» & más", NewsText.title("Proceso de pago &#8211; &laquo;Diciembre&raquo; &amp; m&aacute;s"))
        assertEquals("Café", NewsText.title("Caf&#xE9;"))
    }

    @Test
    fun title_keepsUnknownEntitiesAndStripsTags() {
        assertEquals("Hola &foo; mundo", NewsText.title("<strong>Hola</strong> &foo; mundo"))
    }

    @Test
    fun excerpt_stripsHtmlAndReadMore() {
        val raw = "<p>La UTCJ invita a toda su comunidad a disfrutar de [&hellip;]</p>\n"
        assertEquals("La UTCJ invita a toda su comunidad a disfrutar de…", NewsText.excerpt(raw))
    }

    @Test
    fun parseGmt_readsWordPressDate() {
        assertEquals(1_795_727_541_000L, NewsText.parseGmt("2026-11-26T21:12:21"))
        assertNull(NewsText.parseGmt("ayer"))
        assertNull(NewsText.parseGmt(null))
    }

    @Test
    fun relativeDate_usesLocalCalendarDays() {
        val now = at(2026, 11, 26, 18)
        assertEquals("Hoy", NewsText.relativeDate(at(2026, 11, 26, 7), now, juarez))
        assertEquals("Ayer", NewsText.relativeDate(at(2026, 11, 25, 23), now, juarez))
        assertEquals("Hace 2 días", NewsText.relativeDate(at(2026, 11, 24, 9), now, juarez))
        assertTrue(NewsText.relativeDate(at(2026, 11, 1, 9), now, juarez).startsWith("1 de nov"))
        assertTrue(NewsText.relativeDate(at(2025, 3, 1, 9), now, juarez).endsWith("2025"))
    }

    // ---------- Avisos ----------

    @Test
    fun statusNotices_haveStableIdsAndRightKind() {
        val a = NoticeRepository.forStatus(StudentStatus.APPROVED, 100)!!
        assertEquals("acct:APPROVED:100", a.id)
        assertEquals(NoticeKind.ACTIVATED, a.kind)
        assertEquals(a.id, NoticeRepository.forStatus(StudentStatus.APPROVED, 100)!!.id)
        assertEquals(NoticeKind.REJECTED, NoticeRepository.forStatus(StudentStatus.REJECTED, 1)!!.kind)
        assertEquals(NoticeKind.STATUS_CHANGED, NoticeRepository.forStatus(StudentStatus.SUSPENDIDO, 1)!!.kind)
        assertNull(NoticeRepository.forStatus(StudentStatus.PENDING, 1))
    }

    @Test
    fun denialNotice_includesReasonPrivately() {
        val n = NoticeRepository.forDenial(HistoryEntry("ev1", 5, "Caseta Entrada A", AccessResult.DENIED, "Código vencido"))
        assertEquals("deny:ev1", n.id)
        assertTrue(n.title.contains("Caseta Entrada A"))
        assertTrue(n.body.contains("Código vencido"))
        assertTrue(n.isAccount)
    }

    @Test
    fun institutionalKind_fromTipo() {
        assertEquals(NoticeKind.URGENT, NoticeRepository.kindOf(" Urgente "))
        assertEquals(NoticeKind.EVENT, NoticeRepository.kindOf("evento"))
        assertEquals(NoticeKind.GENERAL, NoticeRepository.kindOf("general"))
        assertEquals(NoticeKind.GENERAL, NoticeRepository.kindOf(null))
    }

    // ---------- Reloj ----------

    @Test
    fun clockSkew_warnsOnlyAbove20Seconds() {
        assertFalse(ServerClock.isSkewed(null))
        assertFalse(ServerClock.isSkewed(20_000))
        assertFalse(ServerClock.isSkewed(-19_000))
        assertTrue(ServerClock.isSkewed(-21_000))
        assertTrue(ServerClock.isSkewed(45_000))
    }

    @Test
    fun serverClock_usesRequestMidpoint() {
        val clock = ServerClock()
        clock.record(serverDateMs = 10_000, sentAtMs = 1_000, receivedAtMs = 3_000)
        assertEquals(8_000L, clock.offsetMs.value)
        clock.record(serverDateMs = 0, sentAtMs = 0, receivedAtMs = 0) // sin encabezado Date: se ignora
        assertEquals(8_000L, clock.offsetMs.value)
    }

    // ---------- Credencial ----------

    @Test
    fun careerAndGroup_split() {
        assertEquals("Ingeniería en Software" to "5A", splitCareerGroup("Ingeniería en Software · 5A"))
        assertEquals("Energías Renovables" to null, splitCareerGroup("Energías Renovables"))
        assertEquals("" to null, splitCareerGroup(null))
    }

    @Test
    fun credentialLabels() {
        assertEquals("Vigente", StudentStatus.APPROVED.credentialLabel())
        assertEquals("Vigente", StudentStatus.ACTIVO.credentialLabel())
        assertEquals("Pendiente", StudentStatus.PENDING.credentialLabel())
        assertEquals("Suspendido", StudentStatus.SUSPENDIDO.credentialLabel())
    }
}
