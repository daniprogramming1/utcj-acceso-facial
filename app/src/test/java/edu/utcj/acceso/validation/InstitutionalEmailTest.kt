package edu.utcj.acceso.validation

import edu.utcj.acceso.domain.validation.InstitutionalEmail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InstitutionalEmailTest {

    @Test
    fun studentAccount_givesItsMatricula() {
        assertEquals("20231045", InstitutionalEmail.matriculaFrom("al20231045@utcj.edu.mx"))
        // Microsoft puede devolver mayúsculas o espacios
        assertEquals("20231045", InstitutionalEmail.matriculaFrom("  AL20231045@UTCJ.EDU.MX "))
    }

    @Test
    fun otherAccounts_giveNothing() {
        assertNull(InstitutionalEmail.matriculaFrom("soporte.acceso@utcj.edu.mx")) // personal, sin «al»
        assertNull(InstitutionalEmail.matriculaFrom("al20231045@gmail.com")) // otro dominio
        assertNull(InstitutionalEmail.matriculaFrom("al20231045@alumnos.utcj.edu.mx")) // subdominio
        assertNull(InstitutionalEmail.matriculaFrom("al@utcj.edu.mx")) // sin matrícula
        assertNull(InstitutionalEmail.matriculaFrom("al2023.1045@utcj.edu.mx")) // caracteres raros
        assertNull(InstitutionalEmail.matriculaFrom("al20231045@utcj.edu.mx@evil.com"))
        assertNull(InstitutionalEmail.matriculaFrom(null))
        assertNull(InstitutionalEmail.matriculaFrom(""))
    }

    @Test
    fun forMatricula_buildsTheHint() {
        assertEquals("al20231045@utcj.edu.mx", InstitutionalEmail.forMatricula("20231045"))
    }
}
