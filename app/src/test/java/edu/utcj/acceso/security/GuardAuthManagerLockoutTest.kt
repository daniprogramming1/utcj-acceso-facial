package edu.utcj.acceso.security

import edu.utcj.acceso.data.security.AuthOutcome
import edu.utcj.acceso.data.security.GuardAuthManager
import edu.utcj.acceso.data.security.KnownGuard
import edu.utcj.acceso.testutil.MemoryKeyValueStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** PIN local por guardia: alta, verificación, bloqueo independiente por guardia y restablecer. */
class GuardAuthManagerLockoutTest {
    private var now = 1_000_000L
    private lateinit var auth: GuardAuthManager
    private val carlos = KnownGuard("uid-carlos", "Carlos Méndez", "carlos@utcj.edu.mx")
    private val lucia = KnownGuard("uid-lucia", "Lucía Ortiz", "lucia@seguridad.mx")

    @Before
    fun setUp() {
        auth = GuardAuthManager(MemoryKeyValueStore()).also { it.clock = { now } }
        auth.setPin(carlos, "202611".toCharArray())
        auth.setPin(lucia, "135790".toCharArray())
    }

    @Test
    fun correctPin_opens_andGuardsAreKnown() {
        assertTrue(auth.verifyPin(carlos.uid, "202611".toCharArray()) is AuthOutcome.Success)
        assertEquals(listOf(carlos, lucia), auth.knownGuards())
    }

    @Test
    fun pin_mustBeSixDigits() {
        assertTrue(auth.setPin(carlos, "123".toCharArray()) is AuthOutcome.Error)
        assertTrue(auth.setPin(carlos, "abc123".toCharArray()) is AuthOutcome.Error)
        // El PIN anterior sigue valiendo
        assertTrue(auth.verifyPin(carlos.uid, "202611".toCharArray()) is AuthOutcome.Success)
    }

    @Test
    fun fiveFailures_lockOnlyThatGuard_untilTimeout() {
        repeat(GuardAuthManager.MAX_ATTEMPTS - 1) {
            assertTrue(auth.verifyPin(carlos.uid, "000000".toCharArray()) is AuthOutcome.Error)
        }
        assertTrue(auth.verifyPin(carlos.uid, "000000".toCharArray()) is AuthOutcome.Locked)
        assertTrue(auth.verifyPin(carlos.uid, "202611".toCharArray()) is AuthOutcome.Locked)
        // Otro guardia puede abrir su turno
        assertTrue(auth.verifyPin(lucia.uid, "135790".toCharArray()) is AuthOutcome.Success)
        now += GuardAuthManager.LOCKOUT_MS + 1
        assertTrue(auth.verifyPin(carlos.uid, "202611".toCharArray()) is AuthOutcome.Success)
    }

    @Test
    fun successResetsFailCount() {
        repeat(3) { auth.verifyPin(carlos.uid, "000000".toCharArray()) }
        auth.verifyPin(carlos.uid, "202611".toCharArray())
        repeat(3) { assertTrue(auth.verifyPin(carlos.uid, "000000".toCharArray()) is AuthOutcome.Error) }
    }

    @Test
    fun changePin_requiresCurrent() {
        assertTrue(auth.changePin(carlos.uid, "000000".toCharArray(), "246810".toCharArray()) is AuthOutcome.Error)
        assertTrue(auth.changePin(carlos.uid, "202611".toCharArray(), "246810".toCharArray()) is AuthOutcome.Success)
        assertTrue(auth.verifyPin(carlos.uid, "246810".toCharArray()) is AuthOutcome.Success)
    }

    @Test
    fun unknownGuard_cannotOpen() {
        assertTrue(auth.verifyPin("uid-nadie", "202611".toCharArray()) is AuthOutcome.Error)
    }

    @Test
    fun clearAll_forgetsEveryGuard() {
        auth.clearAll()
        assertTrue(auth.knownGuards().isEmpty())
        assertFalse(auth.hasPin(carlos.uid))
    }
}
