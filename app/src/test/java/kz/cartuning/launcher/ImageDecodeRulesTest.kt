package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImageDecodeRulesTest {
    @Test
    fun keepsSmallImagesAtFullResolution() {
        assertEquals(1, ImageDecodeRules.sampleSize(1280, 720, 1920, 1200))
    }

    @Test
    fun scalesLargeLandscapeImagesToBothBounds() {
        assertEquals(2, ImageDecodeRules.sampleSize(3840, 2160, 1920, 1200))
    }

    @Test
    fun scalesLargePortraitImagesUsingHeightBound() {
        assertEquals(4, ImageDecodeRules.sampleSize(2400, 4800, 1800, 1200))
    }

    @Test
    fun invalidDimensionsAreRejected() {
        assertNull(ImageDecodeRules.sampleSize(0, 100, 1920, 1200))
        assertNull(ImageDecodeRules.sampleSize(100, -1, 1920, 1200))
        assertNull(ImageDecodeRules.sampleSize(100, 100, 0, 1200))
    }
}