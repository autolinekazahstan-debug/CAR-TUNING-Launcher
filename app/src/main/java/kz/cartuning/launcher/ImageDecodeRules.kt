package kz.cartuning.launcher

/** Calculates a power-of-two sample size before decoding user-selected images. */
internal object ImageDecodeRules {
    fun sampleSize(width: Int, height: Int, maxWidth: Int, maxHeight: Int): Int? {
        if (width <= 0 || height <= 0 || maxWidth <= 0 || maxHeight <= 0) return null
        var sample = 1
        while (width / sample > maxWidth || height / sample > maxHeight) {
            if (sample > (1 shl 29)) return sample
            sample *= 2
        }
        return sample
    }
}