package dev.msui.mobile.system

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaPlaybackSnapshot(
    val packageName: String,
    val title: String,
    val artist: String = "",
    val isPlaying: Boolean = false,
)

/**
 * Purely event-driven local media session tracker piggybacking on [MsuiNotificationListener].
 *
 * Zero polling, zero album-art fetches, zero network traffic: completely hidden
 * unless an active media session exists.
 */
object MediaSessionTracker {

    private val _media = MutableStateFlow<MediaPlaybackSnapshot?>(null)
    val media: StateFlow<MediaPlaybackSnapshot?> = _media.asStateFlow()

    private var sessionManager: MediaSessionManager? = null
    private var componentName: ComponentName? = null
    private var activeController: MediaController? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindController(controllers)
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publish(activeController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publish(activeController)
        }

        override fun onSessionDestroyed() {
            activeController = null
            _media.value = null
        }
    }

    fun start(context: Context, listenerComponent: ComponentName) {
        stop()
        val mgr = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        sessionManager = mgr
        componentName = listenerComponent
        runCatching {
            mgr.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
            bindController(mgr.getActiveSessions(listenerComponent))
        }
    }

    fun stop() {
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        activeController = null
        sessionManager = null
        componentName = null
        _media.value = null
    }

    private fun bindController(controllers: List<MediaController>?) {
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        val chosen = controllers
            ?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
            ?: controllers?.firstOrNull()
        activeController = chosen
        if (chosen != null) {
            runCatching { chosen.registerCallback(controllerCallback) }
        }
        publish(chosen)
    }

    private fun publish(controller: MediaController?) {
        if (controller == null) {
            _media.value = null
            return
        }
        val state = controller.playbackState?.state
        val active = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_PAUSED
        if (!active) {
            _media.value = null
            return
        }
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim().orEmpty()
        if (title.isEmpty()) {
            _media.value = null
            return
        }
        _media.value = MediaPlaybackSnapshot(
            packageName = controller.packageName.orEmpty(),
            title = title.take(60),
            artist = artist.take(40),
            isPlaying = state == PlaybackState.STATE_PLAYING,
        )
    }

    fun togglePlayPause() {
        val controller = activeController ?: return
        val state = controller.playbackState?.state
        if (state == PlaybackState.STATE_PLAYING) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }
}
