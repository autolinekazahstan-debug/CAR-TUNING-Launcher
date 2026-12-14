package kz.cartuning.launcher

import java.util.Locale

internal object VehicleImageFormat {
    private val pngSignature = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    fun isSupported(mimeType: String?, header: ByteArray): Boolean {
        val mime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        val png = header.size >= pngSignature.size &&
            pngSignature.indices.all { header[it] == pngSignature[it] }
        val webp = header.size >= 12 &&
            header[0] == 'R'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() &&
            header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() &&
            header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() &&
            header[11] == 'P'.code.toByte()

        return when (mime) {
            "image/png" -> png
            "image/webp" -> webp
            "image/jpeg", "image/gif", "image/bmp", "image/svg+xml" -> false
            else -> png || webp
        }
    }
}
