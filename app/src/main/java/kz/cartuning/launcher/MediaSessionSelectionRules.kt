package kz.cartuning.launcher

internal data class MediaSessionCandidate(
    val packageName: String,
    val hasPlaybackState: Boolean,
    val hasMetadata: Boolean,
    val isPlaying: Boolean
)

internal object MediaSessionSelectionRules {
    /** Returns the selected candidate index, or null when no usable session exists. */
    fun selectIndex(candidates: List<MediaSessionCandidate>, preferredPackageName: String?): Int? {
        if (!preferredPackageName.isNullOrBlank()) {
            val preferredIndex = candidates.indexOfFirst { candidate ->
                candidate.packageName == preferredPackageName &&
                    (candidate.hasPlaybackState || candidate.hasMetadata)
            }
            if (preferredIndex >= 0) return preferredIndex
        }

        val playingIndex = candidates.indexOfFirst { it.isPlaying }
        if (playingIndex >= 0) return playingIndex

        return candidates.indexOfFirst { it.hasMetadata || it.hasPlaybackState }
            .takeIf { it >= 0 }
    }
}