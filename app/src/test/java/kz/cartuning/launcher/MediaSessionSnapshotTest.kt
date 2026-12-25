package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaSessionSnapshotTest {
    @Test
    fun missingSessionUsesSafeFallbackText() {
        assertEquals("Нет активного воспроизведения", MediaSessionPresentation.title(null))
        assertEquals("Запустите музыкальное приложение", MediaSessionPresentation.subtitle(null))
        assertEquals(0, MediaSessionPresentation.progressPercent(null))
    }

    @Test
    fun missingMetadataUsesFallbackWithoutInventingTrackDetails() {
        val snapshot = MediaSessionSnapshot(
            packageName = "player.example",
            title = null,
            artist = " ",
            album = null,
            status = MediaPlaybackStatus.UNKNOWN,
            positionMs = 0,
            durationMs = 0,
            canPlay = false,
            canPause = false,
            canToggle = false,
            canSkipPrevious = false,
            canSkipNext = false
        )
        assertEquals("Нет активного воспроизведения", MediaSessionPresentation.title(snapshot))
        assertEquals("Информация о треке недоступна", MediaSessionPresentation.subtitle(snapshot))
    }

    @Test
    fun transportCapabilityDependsOnCurrentPlaybackState() {
        val base = MediaSessionSnapshot(
            packageName = "player.example", title = "Track", artist = null, album = null,
            status = MediaPlaybackStatus.PAUSED, positionMs = 0, durationMs = 0,
            canPlay = true, canPause = false, canToggle = false,
            canSkipPrevious = false, canSkipNext = false
        )
        assertEquals(true, base.canPlayPause)
        assertEquals(false, base.copy(canPlay = false, canPause = true).canPlayPause)
        assertEquals(true, base.copy(status = MediaPlaybackStatus.PLAYING, canPause = true).canPlayPause)
        assertEquals(false, base.copy(status = MediaPlaybackStatus.PLAYING, canPlay = true, canPause = false).canPlayPause)
        assertEquals(true, base.copy(canToggle = true).canPlayPause)
    }

    @Test
    fun progressIsBoundedAndRequiresKnownDuration() {
        val base = MediaSessionSnapshot(
            packageName = "player.example",
            title = "Track",
            artist = "Artist",
            album = null,
            status = MediaPlaybackStatus.PLAYING,
            positionMs = 25_000,
            durationMs = 100_000,
            canPlay = true,
            canPause = true,
            canToggle = false,
            canSkipPrevious = true,
            canSkipNext = true
        )
        assertEquals(25, MediaSessionPresentation.progressPercent(base))
        assertEquals(100, MediaSessionPresentation.progressPercent(base.copy(positionMs = 200_000)))
        assertEquals(0, MediaSessionPresentation.progressPercent(base.copy(positionMs = -5)))
        assertEquals(0, MediaSessionPresentation.progressPercent(base.copy(durationMs = 0)))
    }
}
