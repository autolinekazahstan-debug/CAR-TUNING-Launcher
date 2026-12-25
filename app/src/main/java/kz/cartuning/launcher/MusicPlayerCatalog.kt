package kz.cartuning.launcher

import java.util.Locale

internal data class MusicPlayerCandidate(
    val packageName: String,
    val label: String
)

internal object MusicPlayerCatalog {
    private val knownPackages = setOf(
        "ru.yandex.music",
        "com.spotify.music",
        "com.google.android.apps.youtube.music",
        "com.maxmpz.audioplayer",
        "org.videolan.vlc",
        "com.aimp.player",
        "in.krosbits.musicolet",
        "com.foobar2000.foobar2000",
        "com.amazon.mp3",
        "com.apple.android.music",
        "com.piyush.music",
        "com.doubleTwist.androidPlayer",
        "com.jetappfactory.jetaudio",
        "com.neutroncode.mp"
    )

    private val musicTerms = listOf(
        "music", "музык", "плеер", "player", "audio", "аудио",
        "spotify", "poweramp", "youtube music", "vlc", "aimp"
    )

    fun filter(installed: List<MusicPlayerCandidate>): List<MusicPlayerCandidate> =
        installed
            .filter { candidate ->
                candidate.packageName in knownPackages ||
                    musicTerms.any { term ->
                        candidate.label.lowercase(Locale.ROOT).contains(term) ||
                            candidate.packageName.lowercase(Locale.ROOT).contains(term)
                    }
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.ROOT) }
}
