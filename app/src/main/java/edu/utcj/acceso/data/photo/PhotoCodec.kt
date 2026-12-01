package edu.utcj.acceso.data.photo

import android.graphics.Bitmap
import android.graphics.Matrix
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Rectángulo de recorte en píxeles de la imagen. */
data class CropBox(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * Foto de credencial: 3:4, 360×480 px, JPEG de ~50 KB. Cabe holgada en un documento de Firestore
 * (límite 1 MiB) y se ve nítida a 128 dp en pantallas de 3×.
 */
object PhotoCodec {
    const val WIDTH = 360
    const val HEIGHT = 480
    /** Ancho de la guía de encuadre respecto al visor (la misma constante dibuja la guía). */
    const val GUIDE_WIDTH_FRACTION = 0.64f
    const val TARGET_BYTES = 50_000
    /** Tope que aceptan las reglas de Firestore (con margen sobre el objetivo). */
    const val MAX_BYTES = 150_000
    private const val START_QUALITY = 88
    private const val MIN_QUALITY = 40
    private const val QUALITY_STEP = 6

    /**
     * Zona de la imagen que corresponde a la guía 3:4 centrada en el visor.
     * El visor recorta la imagen para llenarse (FILL_CENTER), así que primero se calcula la parte
     * visible y luego la guía dentro de ella.
     */
    fun guideCrop(imageW: Int, imageH: Int, viewW: Int, viewH: Int, guideFraction: Float = GUIDE_WIDTH_FRACTION): CropBox {
        require(imageW > 0 && imageH > 0 && viewW > 0 && viewH > 0) { "Dimensiones inválidas" }
        val scale = max(viewW.toFloat() / imageW, viewH.toFloat() / imageH)
        val guideW = viewW * guideFraction / scale
        val guideH = guideW * HEIGHT / WIDTH
        val w = guideW.coerceAtMost(imageW.toFloat())
        val h = guideH.coerceAtMost(imageH.toFloat())
        val left = ((imageW - w) / 2f).roundToInt().coerceIn(0, imageW - 1)
        val top = ((imageH - h) / 2f).roundToInt().coerceIn(0, imageH - 1)
        return CropBox(left, top, w.roundToInt().coerceAtMost(imageW - left), h.roundToInt().coerceAtMost(imageH - top))
    }

    /** Endereza la captura, recorta la guía y la deja en 360×480. */
    fun prepare(source: Bitmap, rotationDegrees: Int, viewW: Int, viewH: Int): Bitmap {
        val upright = if (rotationDegrees % 360 != 0) {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, Matrix().apply { postRotate(rotationDegrees.toFloat()) }, true)
        } else source
        val c = guideCrop(upright.width, upright.height, viewW, viewH)
        val cropped = Bitmap.createBitmap(upright, c.left, c.top, c.width, c.height)
        return Bitmap.createScaledBitmap(cropped, WIDTH, HEIGHT, true)
    }

    /** JPEG con la mejor calidad que quede en ~[TARGET_BYTES]. */
    fun encode(photo: Bitmap): ByteArray {
        var quality = START_QUALITY
        while (true) {
            val bytes = ByteArrayOutputStream().use { out ->
                photo.compress(Bitmap.CompressFormat.JPEG, quality, out)
                out.toByteArray()
            }
            if (bytes.size <= TARGET_BYTES || quality <= MIN_QUALITY) return bytes
            quality -= QUALITY_STEP
        }
    }

    /** Lo que se acepta guardar o subir (protege contra archivos dañados o enormes). */
    fun isAcceptable(jpeg: ByteArray): Boolean =
        jpeg.size in 3..MAX_BYTES && jpeg[0] == 0xFF.toByte() && jpeg[1] == 0xD8.toByte()
}
