package edu.utcj.acceso.brand

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import edu.utcj.acceso.R

/**
 * Configuración de marca (white-label).
 *
 * TODO el branding visible de la app sale de aquí: nombre, institución, contacto,
 * logotipo y paleta. Para revender la app a otra escuela:
 *  1. Cambia los textos y colores de este archivo.
 *  2. Reemplaza `res/drawable/ic_brand_logo.xml` (logo a color) y
 *     `res/drawable/ic_launcher_foreground.xml` / `ic_launcher_monochrome.xml` (ícono).
 *  3. Ajusta `app_name` en `res/values/strings.xml` y `brand_*` en `res/values/colors.xml`
 *     (los usa el splash nativo, que se pinta antes de Compose).
 *  4. Cambia `applicationId` en `app/build.gradle.kts` si se publica como app independiente.
 *
 * Ver «Guía de rebranding» en README.md.
 */
object BrandConfig {
    /** Nombre comercial mostrado en encabezados (debe coincidir con `app_name`). */
    const val APP_NAME = "Acceso UTCJ"

    /** Nombre del producto (plataforma) que se licencia a instituciones. */
    const val PRODUCT_NAME = "Acceso QR"

    const val INSTITUTION_NAME = "Universidad Tecnológica de Ciudad Juárez"
    const val INSTITUTION_SHORT = "UTCJ"
    const val TAGLINE = "Tu pase de entrada, sin filas ni papeles."

    /** Contacto de soporte mostrado en «Acerca de» y en el kiosco. Confirmar con la institución. */
    const val SUPPORT_EMAIL = "soporte.acceso@utcj.edu.mx"
    const val SUPPORT_WEBSITE = "www.utcj.edu.mx"

    /** API REST de WordPress del sitio oficial: fuente de «Noticias UTCJ» (solo lectura, pública). */
    const val NEWS_API_BASE = "https://www.utcj.edu.mx/wp-json/wp/v2"
    const val SECURITY_DESK_LABEL = "Caseta de vigilancia"

    /** Matrículas solo numéricas (UTCJ: 8 dígitos): el registro abre el teclado numérico. */
    const val MATRICULA_NUMERIC = true

    /**
     * Cuenta institucional del alumno en Microsoft 365: `al` + matrícula + `@utcj.edu.mx`.
     * Si cambia, actualizar también `ownsMatricula()` en `firestore.rules`.
     */
    const val STUDENT_EMAIL_PREFIX = "al"
    const val STUDENT_EMAIL_DOMAIN = "utcj.edu.mx"

    /**
     * Tenant de Microsoft Entra para «Entrar con Microsoft». `common` acepta cuentas personales
     * (pruebas). En producción: el ID de tenant de la UTCJ, para que solo entren sus cuentas.
     */
    const val MICROSOFT_TENANT = "common"

    /**
     * Carreras que el alumno elige al registrarse (con «Otra carrera…» como respaldo).
     * Tomadas de los datos del proyecto (CSV de estatus y capturas): CONFIRMAR con Servicios
     * Escolares y mantener igual que la columna `carrera` del CSV institucional.
     */
    val CARRERAS = listOf(
        "Administración",
        "Contaduría",
        "Diseño Digital",
        "Energías Renovables",
        "Ingeniería en Sistemas",
        "Ingeniería en Software",
        "Ingeniería Industrial",
        "Manufactura",
        "Mecatrónica",
        "Negocios Internacionales",
        "Redes y Telecomunicaciones"
    )

    /** Zona horaria institucional para reloj del kiosco, bitácora y reportes. */
    const val TIME_ZONE_ID = "America/Ciudad_Juarez"

    @DrawableRes
    val logoRes: Int = R.drawable.ic_brand_logo

    /**
     * Paleta institucional UTCJ (DISEÑO.md §3). Origen de cada color oficial:
     * - Verde `#009778`: logotipo de siglas (`branding/original/siglas.zip` → `Recurso 2.svg`, exacto).
     * - Azul marino `#042642`, azul medio `#003F86`, azul cielo `#00ACEA`, gris `#C1C1C1`: plecas de la
     *   plantilla oficial (`presentacion-9-enero.pptx` → `image2.jpg`), muestreados en zonas planas.
     * Los demás son tonos derivados para cumplir contraste AA (verificado en `ContrastTest`).
     */
    val palette = BrandPalette(
        primary = Color(0xFF007960),       // verde UTCJ oscurecido: botones y enlaces (blanco encima 5.4:1)
        primaryBright = Color(0xFF009778), // verde UTCJ oficial: logotipo, formas, íconos grandes
        primaryLight = Color(0xFF73C6B5),  // verde para tema oscuro (9.2:1 sobre el fondo oscuro)
        secondary = Color(0xFF003F86),     // azul medio oficial: información y enlaces secundarios
        secondaryLight = Color(0xFF59C9F1),// azul cielo aclarado para tema oscuro
        accentGreen = Color(0xFF009778),   // verde oficial (alias usado por gráficas e ilustraciones)
        navy = Color(0xFF042642),          // azul marino oficial: barras superiores, kiosco, splash
        navyLight = Color(0xFF0A3358),     // marino un paso más claro para superficies sobre marino
        ink = Color(0xFF042642),           // texto principal (14.2:1 sobre el fondo)
        sky = Color(0xFF00ACEA),           // azul cielo oficial: formas y plecas, nunca texto sobre blanco
        silver = Color(0xFFC1C1C1)         // gris oficial de las plecas: solo decorativo
    )
}

data class BrandPalette(
    val primary: Color,
    val primaryBright: Color,
    val primaryLight: Color,
    val secondary: Color,
    val secondaryLight: Color,
    val accentGreen: Color,
    val navy: Color,
    val navyLight: Color,
    val ink: Color,
    val sky: Color,
    val silver: Color
)
