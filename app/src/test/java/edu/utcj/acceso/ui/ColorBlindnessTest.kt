package edu.utcj.acceso.ui

import androidx.compose.ui.graphics.Color
import edu.utcj.acceso.brand.BrandConfig
import edu.utcj.acceso.ui.theme.DarkExtendedColors
import edu.utcj.acceso.ui.theme.ExtendedColors
import edu.utcj.acceso.ui.theme.LightExtendedColors
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Los colores de estado deben distinguirse también con protanopía y deuteranopía (DISEÑO.md §3).
 * Simulación de Machado, Oliveira y Fernandes (2009), severidad 1.0, en RGB lineal; diferencia CIE76.
 * ΔE ≥ 15 = se distinguen a simple vista. Aun así, cada estado lleva ícono + texto (StatusPill).
 */
class ColorBlindnessTest {

    private val protan = arrayOf(
        floatArrayOf(0.152286f, 1.052583f, -0.204868f),
        floatArrayOf(0.114503f, 0.786281f, 0.099216f),
        floatArrayOf(-0.003882f, -0.048116f, 1.051998f)
    )
    private val deutan = arrayOf(
        floatArrayOf(0.367322f, 0.860646f, -0.227968f),
        floatArrayOf(0.280085f, 0.672501f, 0.047413f),
        floatArrayOf(-0.011820f, 0.042940f, 0.968881f)
    )

    private fun linear(v: Float) = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)

    private fun simulate(c: Color, m: Array<FloatArray>): FloatArray {
        val rgb = floatArrayOf(linear(c.red), linear(c.green), linear(c.blue))
        return FloatArray(3) { i -> (m[i][0] * rgb[0] + m[i][1] * rgb[1] + m[i][2] * rgb[2]).coerceIn(0f, 1f) }
    }

    private fun lab(rgb: FloatArray): FloatArray {
        fun f(t: Float) = if (t > 0.008856f) cbrt(t) else 7.787f * t + 16f / 116f
        val x = f((0.4124f * rgb[0] + 0.3576f * rgb[1] + 0.1805f * rgb[2]) / 0.95047f)
        val y = f(0.2126f * rgb[0] + 0.7152f * rgb[1] + 0.0722f * rgb[2])
        val z = f((0.0193f * rgb[0] + 0.1192f * rgb[1] + 0.9505f * rgb[2]) / 1.08883f)
        return floatArrayOf(116f * y - 16f, 500f * (x - y), 200f * (y - z))
    }

    private fun deltaE(a: Color, b: Color, m: Array<FloatArray>): Float {
        val la = lab(simulate(a, m))
        val lb = lab(simulate(b, m))
        return sqrt((la[0] - lb[0]).pow(2) + (la[1] - lb[1]).pow(2) + (la[2] - lb[2]).pow(2))
    }

    private fun assertDistinct(name: String, a: Color, b: Color) {
        listOf("protanopía" to protan, "deuteranopía" to deutan).forEach { (vision, m) ->
            val d = deltaE(a, b, m)
            assertTrue("$name con $vision: ΔE %.1f < 15".format(d), d >= MIN_DELTA_E)
        }
    }

    private fun checkScheme(e: ExtendedColors, mode: String) {
        assertDistinct("$mode permitido vs denegado", e.success, e.danger)
        assertDistinct("$mode permitido vs pendiente", e.success, e.warning)
        assertDistinct("$mode denegado vs pendiente", e.danger, e.warning)
        assertDistinct("$mode permitido vs información", e.success, e.info)
        assertDistinct("$mode denegado vs información", e.danger, e.info)
    }

    @Test
    fun statusColorsAreDistinctLight() = checkScheme(LightExtendedColors, "claro")

    @Test
    fun statusColorsAreDistinctDark() = checkScheme(DarkExtendedColors, "oscuro")

    @Test
    fun allowedIsNotTheBrandGreen() {
        // La marca es verde: «permitido» no debe confundirse con un botón o el logotipo.
        assertDistinct("permitido vs verde UTCJ (botones)", LightExtendedColors.success, BrandConfig.palette.primary)
        assertDistinct("permitido vs verde UTCJ (logotipo)", LightExtendedColors.success, BrandConfig.palette.primaryBright)
    }

    private companion object {
        const val MIN_DELTA_E = 15f
    }
}
