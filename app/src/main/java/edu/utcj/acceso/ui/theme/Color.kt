package edu.utcj.acceso.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import edu.utcj.acceso.brand.BrandConfig

/*
 * Tokens de color institucionales UTCJ (DISEÑO.md §3).
 * Los colores de marca vienen de [BrandConfig.palette]; aquí se definen neutros y semánticos.
 * Los estados (permitido, denegado, pendiente, información) están SEPARADOS de la marca: la marca es
 * verde, así que «permitido» usa otro verde y siempre va con ícono + texto.
 */

private val brand = BrandConfig.palette

// Marca (atajos)
val BrandPrimary = brand.primary
val BrandSecondary = brand.secondary
val BrandNavy = brand.navy

// Neutros fríos derivados del azul marino (blanco, gris muy claro de fondo, tinta marina).
val Neutral0 = Color(0xFFFFFFFF)
val Neutral10 = Color(0xFFF4F6F8) // fondo de la app
val Neutral20 = Color(0xFFE9EDF1)
val Neutral30 = Color(0xFFD9DFE6) // bordes de tarjetas
val Neutral40 = Color(0xFFB9C3CE)
val Neutral50 = Color(0xFF7A8797) // ≥ 3:1 sobre fondo: bordes de campos
val Neutral60 = Color(0xFF5F6D7D)
val Neutral70 = Color(0xFF4A5868) // texto secundario (6.7:1 sobre fondo)
val Neutral80 = Color(0xFF1C3146)
val Neutral90 = brand.ink // azul marino oficial

// Tema oscuro: marino profundo derivado del azul marino oficial.
val NeutralDark0 = Color(0xFF021524)
val NeutralDark10 = Color(0xFF031D32)
val NeutralDark20 = Color(0xFF042642) // azul marino oficial
val NeutralDark30 = Color(0xFF0E3556)
val NeutralDark40 = Color(0xFF6F8296) // ≥ 3:1 sobre fondo oscuro: bordes de campos
val SandText = Color(0xFFEEF2F6)      // texto principal en oscuro (nombre heredado)
val SandTextMuted = Color(0xFFB7C3D0) // texto secundario en oscuro

// Semánticos, distintos del verde UTCJ (#009778): verde amarillento, rojo, ámbar y azul medio oficial.
val SuccessGreen = Color(0xFF15803D)
val SuccessGreenBright = Color(0xFF4ADE80)
val DangerRed = Color(0xFF991B1B)        // rojo oscuro: se separa del ámbar con deuteranopía
val DangerRedBright = Color(0xFFF43F5E)  // tema oscuro
val WarningAmber = Color(0xFFA16207)     // ámbar amarillento: se separa del rojo
val WarningAmberBright = Color(0xFFFBBF24)
val InfoBlue = brand.secondary

/**
 * Colores extendidos (fuera de Material ColorScheme): estados semánticos, gráficas,
 * encabezado y sombra tintada (las sombras nunca son grises).
 */
@Immutable
data class ExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val neutralContainer: Color,
    val onNeutralContainer: Color,
    val chart1: Color,
    val chart2: Color,
    val chart3: Color,
    val chartGrid: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val cardBorder: Color,
    /** Color de sombra (ambient/spot) tintado con la marca. */
    val shadow: Color,
    /** Barra superior oscura institucional y su texto. */
    val topBar: Color = brand.navy,
    val onTopBar: Color = Color.White,
    val isDark: Boolean = false
)

val LightExtendedColors = ExtendedColors(
    success = SuccessGreen,
    onSuccess = Color.White,
    successContainer = Color(0xFFDCFCE7),
    onSuccessContainer = Color(0xFF14532D),
    warning = WarningAmber,
    onWarning = Color.White,
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF78350F),
    danger = DangerRed,
    onDanger = Color.White,
    dangerContainer = Color(0xFFFEE2E2),
    onDangerContainer = Color(0xFF7F1D1D),
    info = InfoBlue,
    infoContainer = Color(0xFFDBE4EE),
    onInfoContainer = Color(0xFF00285A),
    neutralContainer = Neutral20,
    onNeutralContainer = Neutral70,
    chart1 = brand.primaryBright,
    chart2 = brand.secondary,
    chart3 = DangerRed,
    chartGrid = Neutral30,
    heroGradientStart = brand.navy,
    heroGradientEnd = brand.secondary,
    cardBorder = Neutral30,
    shadow = brand.navy
)

val DarkExtendedColors = ExtendedColors(
    success = SuccessGreenBright,
    onSuccess = Color(0xFF052E16),
    successContainer = Color(0xFF14532D),
    onSuccessContainer = Color(0xFFBBF7D0),
    warning = WarningAmberBright,
    onWarning = Color(0xFF451A03),
    warningContainer = Color(0xFF713F12),
    onWarningContainer = Color(0xFFFDE68A),
    danger = DangerRedBright,
    onDanger = Color(0xFF450A0A),
    dangerContainer = Color(0xFF7F1D1D),
    onDangerContainer = Color(0xFFFECACA),
    info = brand.secondaryLight,
    infoContainer = Color(0xFF0A3358),
    onInfoContainer = Color(0xFFDBE4EE),
    neutralContainer = NeutralDark30,
    onNeutralContainer = SandTextMuted,
    chart1 = brand.primaryLight,
    chart2 = brand.secondaryLight,
    chart3 = DangerRedBright,
    chartGrid = NeutralDark30,
    heroGradientStart = Color(0xFF010E19),
    heroGradientEnd = brand.navy,
    cardBorder = NeutralDark30,
    shadow = Color.Black,
    topBar = Color(0xFF010E19),
    isDark = true
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }
