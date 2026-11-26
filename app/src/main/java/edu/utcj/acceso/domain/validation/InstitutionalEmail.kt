package edu.utcj.acceso.domain.validation

import edu.utcj.acceso.brand.BrandConfig
import java.util.Locale

/**
 * Cuenta institucional del alumno: `al` + matrícula + `@utcj.edu.mx` (p. ej. `al20231045@utcj.edu.mx`).
 *
 * La matrícula sale del correo que Microsoft ya verificó, así nadie la escribe ni la puede inventar.
 * Debe coincidir con `ownsMatricula()` de `firestore.rules`, que hace la misma cuenta en el servidor.
 */
object InstitutionalEmail {

    /** Matrícula de una cuenta de alumno, o `null` si el correo no tiene ese formato. */
    fun matriculaFrom(
        email: String?,
        prefix: String = BrandConfig.STUDENT_EMAIL_PREFIX,
        domain: String = BrandConfig.STUDENT_EMAIL_DOMAIN
    ): String? {
        val normalized = normalize(email) ?: return null
        val local = normalized.substringBefore('@')
        if (normalized.substringAfter('@') != domain.lowercase(Locale.ROOT)) return null
        if (!local.startsWith(prefix.lowercase(Locale.ROOT))) return null
        val matricula = local.removePrefix(prefix.lowercase(Locale.ROOT))
        return matricula.takeIf { it.isNotEmpty() && it.all(Char::isLetterOrDigit) }
    }

    /** Correo en minúsculas y sin espacios; `null` si no parece un correo. */
    fun normalize(email: String?): String? {
        val e = email?.trim()?.lowercase(Locale.ROOT) ?: return null
        return e.takeIf { it.count { c -> c == '@' } == 1 && !it.startsWith('@') && !it.endsWith('@') }
    }

    /** Correo que le corresponde a una matrícula, para mostrarlo como ayuda. */
    fun forMatricula(matricula: String): String =
        "${BrandConfig.STUDENT_EMAIL_PREFIX}${matricula.lowercase(Locale.ROOT)}@${BrandConfig.STUDENT_EMAIL_DOMAIN}"
}
