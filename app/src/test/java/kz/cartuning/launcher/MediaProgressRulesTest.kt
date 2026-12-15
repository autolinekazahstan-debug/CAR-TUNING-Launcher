package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaProgressRulesTest {
    @Test
    fun advancesPlayingPositionUsingPlaybackSpeed() {
        assertEquals(12_500L, MediaProgressRules.estimatePosition(10_000L, 60_000L, 1f, 2_500L, true))
        assertEquals(15_000L, MediaProgressRules.estimatePosition(10_000L, 60_000L, 2f, 2_500L, true))
    }

    @Test
    fun pausedPlaybackDoesNotAdvance() {
        assertEquals(10_000L, MediaProgressRules.estimatePosition(10_000L, 60_000L, 1f, 5_000L, false))
    }

    @Test
    fun positionNeverExceedsTrackDuration() {
        assertEquals(60_000L, MediaProgressRules.estimatePosition(59_000L, 60_000L, 1f, 5_000L, true))
    }

    @Test
    fun invalidSpeedAndNegativeElapsedDoNotAdvance() {
        assertEquals(10_000L, MediaProgressRules.estimatePosition(10_000L, 60_000L, Float.NaN, 5_000L, true))
        assertEquals(10_000L, MediaProgressRules.estimatePosition(10_000L, 60_000L, 1f, -5_000L, true))
    }
}
