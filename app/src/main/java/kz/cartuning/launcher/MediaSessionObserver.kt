package kz.cartuning.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent

class MediaSessionObserver(
    context: Context,
    private val onChanged: (MediaSessionSnapshot?, android.graphics.Bitmap?) -> Unit
) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val handler = Handler(Looper.getMainLooper())
    private var controller: MediaController? = null
    private var snapshot: MediaSessionSnapshot? = null
    private var cachedMetadata: MediaMetadata? = null
    private var cachedArtwork: Bitmap? = null
    private var preferredPackageName: String? = null
    private var activeSessionsListenerRegistered = false

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { sessions ->
        selectAndBind(sessions.orEmpty())
    }

    private val progressTicker = object : Runnable {
        override fun run() {
            if (controller?.playbackState?.state == PlaybackState.STATE_PLAYING) {
                publish()
            } else {
                handler.removeCallbacks(this)
            }
        }
    }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onSessionDestroyed() {
            handler.post {
                bind(null)
                refresh()
            }
        }
    }

    fun refresh(preferredPackageName: String? = null) {
        this.preferredPackageName = preferredPackageName
        val listenerComponent = ComponentName(appContext, NavigationNotificationListener::class.java)
        try {
            if (!activeSessionsListenerRegistered) {
                manager.addOnActiveSessionsChangedListener(activeSessionsListener, listenerComponent, handler)
                activeSessionsListenerRegistered = true
            }
            selectAndBind(manager.getActiveSessions(listenerComponent))
        } catch (_: SecurityException) {
            bind(null)
        } catch (_: RuntimeException) {
            bind(null)
        }
    }

    private fun selectAndBind(sessions: List<MediaController>) {
        // Re-select whenever Android reports a newly active or removed player session.
        // Keep player choice deterministic: preferred active player, then playing,
        // then the most recent usable session.
        val candidates = sessions.map { session ->
            MediaSessionCandidate(
                packageName = session.packageName,
                hasPlaybackState = session.playbackState != null,
                hasMetadata = session.metadata != null,
                isPlaying = session.playbackState?.state == PlaybackState.STATE_PLAYING
            )
        }
        val selectedIndex = MediaSessionSelectionRules.selectIndex(candidates, preferredPackageName)
        bind(selectedIndex?.let(sessions::get))
    }

    private fun bind(next: MediaController?) {
        if (controller?.sessionToken == next?.sessionToken) {
            publish()
            return
        }
        handler.removeCallbacks(progressTicker)
        controller?.unregisterCallback(callback)
        controller = next
        snapshot = null
        cachedMetadata = null
        cachedArtwork = null
        controller?.registerCallback(callback, handler)
        publish()
    }

    private fun publish() {
        val active = controller
        val metadata = active?.metadata
        val playback = active?.playbackState
        if (active == null) {
            handler.removeCallbacks(progressTicker)
            snapshot = null
            cachedMetadata = null
            cachedArtwork = null
            onChanged(null, null)
            return
        }
        if (metadata !== cachedMetadata) {
            cachedMetadata = metadata
            cachedArtwork = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
        }

        val actions = playback?.actions ?: 0L
        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val isPlaying = playback?.state == PlaybackState.STATE_PLAYING
        val elapsedSinceUpdate = if (isPlaying && (playback?.lastPositionUpdateTime ?: 0L) > 0L) {
            (SystemClock.elapsedRealtime() - (playback?.lastPositionUpdateTime ?: 0L)).coerceAtLeast(0L)
        } else {
            0L
        }
        val estimatedPosition = MediaProgressRules.estimatePosition(
            positionMs = playback?.position ?: 0L,
            durationMs = duration,
            playbackSpeed = playback?.playbackSpeed ?: 0f,
            elapsedSinceUpdateMs = elapsedSinceUpdate,
            isPlaying = isPlaying
        )
        val nextSnapshot = MediaSessionSnapshot(
            packageName = active.packageName,
            title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE),
            artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
            album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM),
            status = when (playback?.state) {
                PlaybackState.STATE_PLAYING -> MediaPlaybackStatus.PLAYING
                PlaybackState.STATE_PAUSED -> MediaPlaybackStatus.PAUSED
                PlaybackState.STATE_BUFFERING,
                PlaybackState.STATE_CONNECTING -> MediaPlaybackStatus.BUFFERING
                PlaybackState.STATE_STOPPED,
                PlaybackState.STATE_NONE,
                PlaybackState.STATE_ERROR -> MediaPlaybackStatus.STOPPED
                else -> MediaPlaybackStatus.UNKNOWN
            },
            positionMs = estimatedPosition,
            durationMs = duration,
            canPlay = (actions and PlaybackState.ACTION_PLAY) != 0L,
            canPause = (actions and PlaybackState.ACTION_PAUSE) != 0L,
            canToggle = (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L,
            canSkipPrevious = (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L,
            canSkipNext = (actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L
        )
        snapshot = nextSnapshot
        onChanged(nextSnapshot, cachedArtwork)
        handler.removeCallbacks(progressTicker)
        if (isPlaying && duration > 0L &&
            (playback?.playbackSpeed ?: 0f) > 0f && estimatedPosition < duration
        ) {
            handler.postDelayed(progressTicker, 1_000L)
        }
    }

    fun hasActiveSession(): Boolean = snapshot != null

    fun canSkipPrevious(): Boolean = snapshot?.canSkipPrevious == true

    fun canSkipNext(): Boolean = snapshot?.canSkipNext == true

    fun canTogglePlayback(): Boolean = snapshot?.canPlayPause == true

    fun skipPrevious() {
        if (snapshot?.canSkipPrevious == true) controller?.transportControls?.skipToPrevious()
    }

    fun togglePlayback() {
        val active = controller ?: return
        val current = snapshot ?: return
        if (!current.canPlayPause) return
        when (current.status) {
            MediaPlaybackStatus.PLAYING, MediaPlaybackStatus.BUFFERING -> {
                when {
                    current.canPause -> active.transportControls.pause()
                    current.canToggle -> active.dispatchMediaButtonEvent(
                        android.view.KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                    )
                }
            }
            else -> {
                when {
                    current.canPlay -> active.transportControls.play()
                    current.canToggle -> active.dispatchMediaButtonEvent(
                        android.view.KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                    )
                }
            }
        }
    }

    fun skipNext() {
        if (snapshot?.canSkipNext == true) controller?.transportControls?.skipToNext()
    }

    fun openPlayer(preferredPackageName: String? = null) {
        val packageName = snapshot?.packageName ?: preferredPackageName ?: return
        val launchIntent: Intent = appContext.packageManager.getLaunchIntentForPackage(packageName) ?: return
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(launchIntent)
    }

    fun release() {
        handler.removeCallbacks(progressTicker)
        if (activeSessionsListenerRegistered) {
            try { manager.removeOnActiveSessionsChangedListener(activeSessionsListener) }
            catch (_: RuntimeException) { }
            activeSessionsListenerRegistered = false
        }
        controller?.unregisterCallback(callback)
        controller = null
        snapshot = null
        cachedMetadata = null
        cachedArtwork = null
    }
}
