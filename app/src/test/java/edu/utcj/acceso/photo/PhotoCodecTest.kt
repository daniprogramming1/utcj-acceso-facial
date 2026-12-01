package edu.utcj.acceso.photo

import edu.utcj.acceso.data.photo.CropBox
import edu.utcj.acceso.data.photo.PhotoCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Recorte de la guía de encuadre: lo que el guardia ve dentro del marco es lo que se guarda. */
class PhotoCodecTest {

    @Test
    fun guideCrop_sameAspect_isCenteredFractionOfWidth() {
        // Visor 3:4 de 300×400 sobre una foto 3:4 de 1200×1600: escala 0.25.
        val c = PhotoCodec.guideCrop(1200, 1600, 300, 400, guideFraction = 0.5f)
        assertEquals(CropBox(left = 300, top = 400, width = 600, height = 800), c)
    }

    @Test
    fun guideCrop_tallerViewport_cropsSidesOfImage() {
        // Visor 9:16 sobre foto 3:4: la imagen se recorta a los lados (FILL_CENTER).
        val c = PhotoCodec.guideCrop(1200, 1600, 900, 1600, guideFraction = 0.64f)
        // Escala = max(900/1200, 1600/1600) = 1 → guía de 576 px de ancho y 768 de alto.
        assertEquals(576, c.width)
        assertEquals(768, c.height)
        assertEquals((1200 - 576) / 2, c.left)
        assertEquals((1600 - 768) / 2, c.top)
    }

    @Test
    fun guideCrop_keepsThreeByFourAndStaysInsideImage() {
        for ((iw, ih, vw, vh) in listOf(listOf(640, 480, 1080, 1440), listOf(480, 640, 1440, 1080), listOf(1000, 1000, 300, 900))) {
            val c = PhotoCodec.guideCrop(iw, ih, vw, vh)
            assertTrue("dentro: $c", c.left >= 0 && c.top >= 0 && c.left + c.width <= iw && c.top + c.height <= ih)
            if (c.height < ih) assertEquals(4f / 3f, c.height.toFloat() / c.width, 0.02f)
        }
    }

    @Test
    fun isAcceptable_requiresJpegHeaderAndSizeLimit() {
        assertTrue(PhotoCodec.isAcceptable(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x00)))
        assertFalse(PhotoCodec.isAcceptable(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)))
        assertFalse(PhotoCodec.isAcceptable(ByteArray(PhotoCodec.MAX_BYTES + 1).also { it[0] = 0xFF.toByte(); it[1] = 0xD8.toByte() }))
    }
}
