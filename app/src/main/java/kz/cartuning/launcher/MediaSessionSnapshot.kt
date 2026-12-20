package kz.cartuning.launcher

enum class MediaPlaybackStatus {
    PLAYING, PAUSED, BUFFERING, STOPPED, UNKNOWN
}

data class MediaSessionSnapshot(
    val packageName: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    val status: MediaPlaybackStatus,
    val positionMs: Long,
    val durationMs: Long,
    val canPlay: Boolean,
    val canPause: Boolean,
    val canToggle: Boolean,
    val canSkipPrevious: Boolean,
    val canSkipNext: Boolean
) {
    val canPlayPause: Boolean
        get() = when (status) {
            MediaPlaybackStatus.PLAYING, MediaPlaybackStatus.BUFFERING -> canPause || canToggle
            else -> canPlay || canToggle
        }
}

object MediaSessionPresentation {
    fun title(snapshot: MediaSessionSnapshot?): String =
        snapshot?.title?.takeIf { it.isNotBlank() } ?: "Нет активного воспроизведения"

    fun subtitle(snapshot: MediaSessionSnapshot?): String {
        if (snapshot == null) return "Запустите музыкальное приложение"
        return listOfNotNull(
            snapshot.artist?.takeIf { it.isNotBlank() },
            snapshot.album?.takeIf { it.isNotBlank() }
        ).joinToString(" · ").ifBlank { "Информация о треке недоступна" }
    }

    fun progressPercent(snapshot: MediaSessionSnapshot?): Int {
        if (snapshot == null || snapshot.durationMs <= 0L) return 0
        return ((snapshot.positionMs.coerceAtLeast(0L).toDouble() /
            snapshot.durationMs.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }
}
