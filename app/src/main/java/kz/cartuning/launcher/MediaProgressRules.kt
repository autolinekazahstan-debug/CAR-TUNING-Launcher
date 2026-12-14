package kz.cartuning.launcher

internal object MediaProgressRules {
    fun estimatePosition(
        positionMs: Long,
        durationMs: Long,
        playbackSpeed: Float,
        elapsedSinceUpdateMs: Long,
        isPlaying: Boolean
    ): Long {
        val base = positionMs.coerceAtLeast(0L)
        if (durationMs <= 0L) return base
        val boundedBase = base.coerceAtMost(durationMs)
        if (!isPlaying || !playbackSpeed.isFinite() || playbackSpeed <= 0f) return boundedBase

        val maxDelta = durationMs - boundedBase
        val elapsed = elapsedSinceUpdateMs.coerceAtLeast(0L)
        val estimatedDelta = elapsed.toDouble() * playbackSpeed.toDouble()
        val boundedDelta = estimatedDelta.coerceIn(0.0, maxDelta.toDouble()).toLong()
        return boundedBase + boundedDelta
    }
}
