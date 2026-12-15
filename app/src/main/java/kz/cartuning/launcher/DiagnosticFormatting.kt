package kz.cartuning.launcher

import java.util.Locale

internal object DiagnosticFormatting {
    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "${bytes.coerceAtLeast(0L)} B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = -1
        do {
            value /= 1024.0
            unitIndex++
        } while (value >= 1024.0 && unitIndex < units.lastIndex)
        return String.format(Locale.US, "%.1f %s", value, units[unitIndex.coerceAtMost(units.lastIndex)])
    }

    fun percent(value: Long, total: Long): Int {
        if (total <= 0L) return 0
        return ((value.coerceAtLeast(0L).toDouble() / total.toDouble()) * 100.0)
            .toInt()
            .coerceIn(0, 100)
    }
}
