package kz.cartuning.launcher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleImageFormatTest {
    private val pngHeader = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )
    private val webpHeader = byteArrayOf(
        0x52, 0x49, 0x46, 0x46, 0x00, 0x00, 0x00, 0x00,
        0x57, 0x45, 0x42, 0x50
    )

    @Test
    fun acceptsPngByMimeAndSignature() {
        assertTrue(VehicleImageFormat.isSupported("image/png", pngHeader))
    }

    @Test
    fun acceptsWebpByMimeAndSignature() {
        assertTrue(VehicleImageFormat.isSupported("image/webp", webpHeader))
    }

    @Test
    fun detectsSupportedImageWhenProviderOmitsMimeType() {
        assertTrue(VehicleImageFormat.isSupported(null, pngHeader))
        assertTrue(VehicleImageFormat.isSupported("application/octet-stream", webpHeader))
    }

    @Test
    fun rejectsUnsupportedOrMismatchedFormats() {
        assertFalse(VehicleImageFormat.isSupported("image/jpeg", pngHeader))
        assertFalse(VehicleImageFormat.isSupported("image/png", webpHeader))
        assertFalse(VehicleImageFormat.isSupported("image/webp", byteArrayOf(1, 2, 3)))
    }
}
