package edu.utcj.acceso.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import edu.utcj.acceso.brand.BrandConfig

/*
 * Lenguaje gráfico institucional UTCJ (DISEÑO.md §3): formas geométricas propias basadas en las
 * plecas de la plantilla oficial (franjas diagonales azul cielo · marino · azul medio con borde gris)
 * y en el verde del logotipo. Son decorativas: siempre ocultas a TalkBack.
 */

private val brand = BrandConfig.palette

/** Pendiente de las plecas oficiales: la franja avanza 0.58 en horizontal por cada 1 en vertical. */
private const val SLANT = 0.58f

/** Paralelogramo inclinado como las plecas: [x] es el borde izquierdo en la base. */
private fun DrawScope.slantedBand(x: Float, width: Float, top: Float, bottom: Float, color: Color) {
    val rise = (bottom - top) * SLANT
    val path = Path().apply {
        moveTo(x, bottom)
        lineTo(x + rise, top)
        lineTo(x + rise + width, top)
        lineTo(x + width, bottom)
        close()
    }
    drawPath(path, color)
}

/** Cuarto de círculo con el centro en [center] (una esquina), barriendo 90° desde [startAngle]. */
private fun DrawScope.quarterCircle(center: Offset, radius: Float, startAngle: Float, color: Color) {
    drawArc(
        color = color,
        startAngle = startAngle,
        sweepAngle = 90f,
        useCenter = true,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2, radius * 2)
    )
}

/**
 * Pleca horizontal: tramos inclinados azul cielo, marino y azul medio, como la franja superior de
 * la plantilla oficial. Va bajo la barra superior oscura.
 */
@Composable
fun PlecaStripe(modifier: Modifier = Modifier, height: Dp = 6.dp) {
    Canvas(modifier.fillMaxWidth().height(height).clipToBounds().clearAndSetSemantics { }) {
        val w = size.width
        val h = size.height
        val segment = w / 3f
        val overlap = h * SLANT
        slantedBand(-overlap, segment + overlap * 2, 0f, h, brand.sky)
        slantedBand(segment, segment + overlap, 0f, h, brand.navy)
        slantedBand(segment * 2, segment + overlap, 0f, h, brand.secondary)
    }
}

/**
 * Esquina con plecas apiladas (gris, marino, azul medio y cielo), para fondos de login, kiosco y
 * encabezados. [mirrored] la voltea para la esquina opuesta.
 */
@Composable
fun CornerPlecas(modifier: Modifier = Modifier, width: Dp = 72.dp, height: Dp = 132.dp, mirrored: Boolean = false) {
    // Recortada a su caja: nunca invade el área de protección del logotipo ni a sus vecinos.
    Canvas(modifier.size(width, height).clipToBounds().clearAndSetSemantics { }) {
        val w = size.width
        val h = size.height
        val start = -h * SLANT // la franja nace fuera de la esquina inferior izquierda
        scale(scaleX = if (mirrored) -1f else 1f, scaleY = 1f) {
            // Como la esquina de la plantilla: gris afuera, luego marino, azul medio y cielo.
            slantedBand(start, w * 1.25f, 0f, h, brand.silver)
            slantedBand(start, w * 1.0f, 0f, h, brand.navy)
            slantedBand(start, w * 0.72f, 0f, h, brand.secondary)
            slantedBand(start, w * 0.45f, 0f, h, brand.sky)
        }
    }
}

/**
 * Bloque gráfico para encabezados (login, noticias, avisos): un cuarto de círculo verde UTCJ,
 * plecas diagonales al centro y un bloque azul medio con remate cielo. Composición propia.
 * [onDark] = se dibuja sobre la barra marina (sin bloque marino propio).
 */
@Composable
fun InstitutionalHeaderArt(modifier: Modifier = Modifier, height: Dp = 112.dp, onDark: Boolean = false) {
    Canvas(modifier.fillMaxWidth().height(height).clipToBounds().clearAndSetSemantics { }) {
        val w = size.width
        val h = size.height
        // Todas las formas descansan sobre el marino: nada queda flotando sobre blanco.
        if (!onDark) drawRect(brand.navy, size = size)
        // Cuarto de círculo verde anclado abajo a la izquierda.
        quarterCircle(Offset(0f, h), h * 0.92f, 270f, brand.primaryBright)
        // Plecas diagonales al centro.
        slantedBand(w * 0.40f, w * 0.07f, 0f, h, brand.sky)
        slantedBand(w * 0.49f, w * 0.05f, 0f, h, brand.silver)
        // Bloque azul medio a la derecha con remate cielo arriba.
        drawRect(brand.secondary, topLeft = Offset(w * 0.66f, 0f), size = Size(w * 0.34f, h))
        val notch = Path().apply {
            moveTo(w, 0f)
            lineTo(w, h * 0.45f)
            lineTo(w - h * 0.45f * SLANT * 1.6f, 0f)
            close()
        }
        drawPath(notch, brand.sky)
        // Cuarto de círculo pequeño en el bloque: eco del verde.
        quarterCircle(Offset(w * 0.66f, h), h * 0.36f, 270f, brand.primaryBright)
    }
}

/** Franja delgada verde UTCJ con remate cielo para separar secciones sin sombras grises. */
@Composable
fun BrandRule(modifier: Modifier = Modifier, height: Dp = 4.dp) {
    Canvas(modifier.fillMaxWidth().height(height).clearAndSetSemantics { }) {
        drawRect(brand.primaryBright, size = Size(size.width * 0.22f, size.height))
        drawRect(brand.sky, topLeft = Offset(size.width * 0.22f, 0f), size = Size(size.width * 0.08f, size.height))
    }
}
