package edu.utcj.acceso.data.news

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Limpieza del texto que entrega WordPress (títulos con entidades, extractos con HTML). */
object NewsText {
    private val NAMED = mapOf(
        "amp" to "&", "quot" to "\"", "apos" to "'", "lt" to "<", "gt" to ">", "nbsp" to " ",
        "hellip" to "…", "ndash" to "–", "mdash" to "—", "lsquo" to "‘", "rsquo" to "’",
        "ldquo" to "“", "rdquo" to "”", "laquo" to "«", "raquo" to "»", "iexcl" to "¡", "iquest" to "¿",
        "aacute" to "á", "eacute" to "é", "iacute" to "í", "oacute" to "ó", "uacute" to "ú", "ntilde" to "ñ",
        "Aacute" to "Á", "Eacute" to "É", "Iacute" to "Í", "Oacute" to "Ó", "Uacute" to "Ú", "Ntilde" to "Ñ",
        "uuml" to "ü"
    )
    private val ENTITY = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")
    private val TAG = Regex("<[^>]*>")
    private val SPACES = Regex("\\s+")
    /** WordPress cierra los extractos con «[…]»; lo dejamos en un «…» normal. */
    private val READ_MORE = Regex("\\s*\\[(…|\\.\\.\\.)]\\s*$")

    fun decodeEntities(raw: String): String = ENTITY.replace(raw) { m ->
        val code = m.groupValues[1]
        when {
            code.startsWith("#x") -> code.substring(2).toIntOrNull(16)?.let(::codePoint)
            code.startsWith("#") -> code.substring(1).toIntOrNull()?.let(::codePoint)
            else -> NAMED[code]
        } ?: m.value
    }

    private fun codePoint(cp: Int): String? = if (Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else null

    /** Título listo para mostrar. */
    fun title(rendered: String): String = decodeEntities(TAG.replace(rendered, "")).replace(SPACES, " ").trim()

    /** Extracto sin etiquetas ni «[…]». */
    fun excerpt(rendered: String): String {
        val plain = decodeEntities(TAG.replace(rendered, " ")).replace(SPACES, " ").trim()
        return if (READ_MORE.containsMatchIn(plain)) READ_MORE.replace(plain, "") + "…" else plain
    }

    /** `date_gmt` de WordPress ("2026-11-26T21:12:21", sin zona) a milisegundos. */
    fun parseGmt(raw: String?): Long? = raw?.let {
        runCatching { LocalDateTime.parse(it).toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull()
    }

    private val SHORT_DATE = DateTimeFormatter.ofPattern("d 'de' MMM", Locale("es", "MX"))

    /** «Hoy», «Ayer», «Hace 3 días» y, pasada una semana, «12 de nov.». */
    fun relativeDate(publishedMs: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val published = Instant.ofEpochMilli(publishedMs).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return when (val days = ChronoUnit.DAYS.between(published, today)) {
            in Long.MIN_VALUE..0L -> "Hoy"
            1L -> "Ayer"
            in 2L..6L -> "Hace $days días"
            else -> formatShort(published, today)
        }
    }

    private fun formatShort(date: LocalDate, today: LocalDate): String {
        val base = date.format(SHORT_DATE)
        return if (date.year == today.year) base else "$base ${date.year}"
    }
}
