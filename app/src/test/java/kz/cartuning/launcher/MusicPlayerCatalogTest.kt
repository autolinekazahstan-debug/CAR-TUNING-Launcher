package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicPlayerCatalogTest {
    @Test
    fun keepsKnownPlayersAndRecognizableMusicAppsOnly() {
        val installed = listOf(
            MusicPlayerCandidate("ru.yandex.music", "Яндекс Музыка"),
            MusicPlayerCandidate("com.spotify.music", "Spotify"),
            MusicPlayerCandidate("com.example.audio", "Audio Player"),
            MusicPlayerCandidate("com.example.camera", "Camera")
        )
        assertEquals(
            listOf("com.example.audio", "com.spotify.music", "ru.yandex.music"),
            MusicPlayerCatalog.filter(installed).map { it.packageName }
        )
    }

    @Test
    fun removesDuplicatePackagesAndSortsByDisplayName() {
        val installed = listOf(
            MusicPlayerCandidate("com.spotify.music", "Spotify Z"),
            MusicPlayerCandidate("com.spotify.music", "Spotify A"),
            MusicPlayerCandidate("org.videolan.vlc", "VLC")
        )
        assertEquals(
            listOf("com.spotify.music", "org.videolan.vlc"),
            MusicPlayerCatalog.filter(installed).map { it.packageName }
        )
    }

    @Test
    fun unrelatedAppsAreExcluded() {
        assertEquals(
            emptyList<MusicPlayerCandidate>(),
            MusicPlayerCatalog.filter(listOf(MusicPlayerCandidate("com.example.maps", "Maps")))
        )
    }
}
