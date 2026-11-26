package edu.utcj.acceso.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import edu.utcj.acceso.R

/*
 * Tipografía (DISEÑO.md §3), empaquetada en `res/font` (SIL OFL 1.1, funciona sin conexión):
 * - Títulos: Montserrat (sans geométrica, variable en peso). No hay manual de identidad UTCJ con
 *   una fuente libre para apps; Montserrat es la alternativa acordada. Licencia en branding/fonts/.
 * - Lectura: Atkinson Hyperlegible (diseñada para máxima legibilidad, útil al sol en la caseta).
 */

// Fuentes variables: API experimental en Compose 1.6, estable a partir de 1.7.
@OptIn(ExperimentalTextApi::class)
private fun montserrat(weight: FontWeight) = Font(
    R.font.montserrat,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

/** Títulos grandes y números destacados. */
val MontserratDisplay = FontFamily(
    montserrat(FontWeight.SemiBold),
    montserrat(FontWeight.Bold),
    montserrat(FontWeight.ExtraBold)
)

/** Títulos pequeños (tarjetas, barra superior). */
val MontserratTitle = FontFamily(
    montserrat(FontWeight.SemiBold),
    montserrat(FontWeight.Bold)
)

val AtkinsonHyperlegible = FontFamily(
    Font(R.font.atkinson_hyperlegible_regular, FontWeight.Normal),
    Font(R.font.atkinson_hyperlegible_bold, FontWeight.Bold)
)

private fun style(family: FontFamily, weight: FontWeight, size: Int, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp
)

val AccesoTypography = Typography(
    // Montserrat es ancha: tamaños de cartel algo menores y poco tracking negativo.
    displayLarge = style(MontserratDisplay, FontWeight.ExtraBold, 50, 56, -0.8),
    displayMedium = style(MontserratDisplay, FontWeight.ExtraBold, 40, 46, -0.5),
    displaySmall = style(MontserratDisplay, FontWeight.Bold, 32, 38, -0.3),
    headlineLarge = style(MontserratDisplay, FontWeight.Bold, 28, 34, -0.2),
    headlineMedium = style(MontserratDisplay, FontWeight.Bold, 24, 30, -0.1),
    headlineSmall = style(MontserratDisplay, FontWeight.Bold, 21, 28, 0.0),
    titleLarge = style(MontserratTitle, FontWeight.Bold, 19, 26, 0.0),
    titleMedium = style(AtkinsonHyperlegible, FontWeight.Bold, 16, 22, 0.0),
    titleSmall = style(AtkinsonHyperlegible, FontWeight.Bold, 14, 20, 0.1),
    bodyLarge = style(AtkinsonHyperlegible, FontWeight.Normal, 16, 24, 0.15),
    bodyMedium = style(AtkinsonHyperlegible, FontWeight.Normal, 14, 21, 0.15),
    bodySmall = style(AtkinsonHyperlegible, FontWeight.Normal, 12, 17, 0.25),
    labelLarge = style(AtkinsonHyperlegible, FontWeight.Bold, 14, 20, 0.1),
    labelMedium = style(AtkinsonHyperlegible, FontWeight.Bold, 12, 16, 0.3),
    labelSmall = style(AtkinsonHyperlegible, FontWeight.Bold, 11, 14, 0.6)
)

/** Estilos propios fuera de la escala M3. */
object AppType {
    /** Rótulo en mayúsculas espaciadas (encabezado del pase: «PASE DE ENTRADA», «MATRÍCULA»). */
    val eyebrow = style(AtkinsonHyperlegible, FontWeight.Bold, 11, 14, 1.4)

    /** Valores del pase (matrícula, carrera): números tabulares para que no «bailen». */
    val passValue = style(MontserratTitle, FontWeight.Bold, 16, 20, 0.0)
        .copy(fontFeatureSettings = "tnum")
}

/** Estilos para el kiosco: lectura a 1–2 m de distancia. */
object KioskType {
    val hero = style(MontserratDisplay, FontWeight.ExtraBold, 56, 62, -0.8)
    val title = style(MontserratDisplay, FontWeight.ExtraBold, 40, 46, -0.5)
    val subtitle = style(MontserratDisplay, FontWeight.SemiBold, 24, 30, 0.0)
    val clock = style(MontserratDisplay, FontWeight.Bold, 48, 54, -0.5).copy(fontFeatureSettings = "tnum")
    val body = style(AtkinsonHyperlegible, FontWeight.Normal, 20, 28, 0.1)
}
