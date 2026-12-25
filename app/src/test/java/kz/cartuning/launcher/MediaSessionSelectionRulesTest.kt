package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaSessionSelectionRulesTest {
    private fun session(
        packageName: String,
        playing: Boolean = false,
        metadata: Boolean = true,
        playbackState: Boolean = true
    ) = MediaSessionCandidate(packageName, playbackState, metadata, playing)

    @Test
    fun preferredActivePlayerWinsEvenWhenAnotherPlayerIsPlaying() {
        val candidates = listOf(session("com.spotify.music", playing = true), session("ru.yandex.music"))
        assertEquals(1, MediaSessionSelectionRules.selectIndex(candidates, "ru.yandex.music"))
    }

    @Test
    fun inactivePreferredPlayerFallsBackToCurrentlyPlayingSession() {
        val candidates = listOf(
            session("ru.yandex.music", metadata = false, playbackState = false),
            session("com.spotify.music", playing = true)
        )
        assertEquals(1, MediaSessionSelectionRules.selectIndex(candidates, "ru.yandex.music"))
    }

    @Test
    fun noPreferenceSelectsCurrentlyPlayingSession() {
        val candidates = listOf(session("com.spotify.music"), session("com.aimp.player", playing = true))
        assertEquals(1, MediaSessionSelectionRules.selectIndex(candidates, null))
    }

    @Test
    fun pausedSessionIsFallbackWhenNothingIsPlaying() {
        val candidates = listOf(
            session("com.spotify.music", metadata = false, playbackState = false),
            session("com.aimp.player", playing = false)
        )
        assertEquals(1, MediaSessionSelectionRules.selectIndex(candidates, null))
    }

    @Test
    fun emptyOrUnusableSessionsReturnNull() {
        assertNull(MediaSessionSelectionRules.selectIndex(emptyList(), null))
        assertNull(
            MediaSessionSelectionRules.selectIndex(
                listOf(session("com.spotify.music", metadata = false, playbackState = false)), null
            )
        )
    }
}