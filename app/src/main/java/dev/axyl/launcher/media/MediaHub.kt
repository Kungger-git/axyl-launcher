package dev.axyl.launcher.media

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaUiState(
    val title: String,
    val artist: String,
    val albumArt: Bitmap?,
    val isPlaying: Boolean,
    val canPrevious: Boolean,
    val canNext: Boolean,
)

/**
 * Shared media-session state. Access is granted through AxylNotificationListener; the active
 * session listener runs while the notification listener service is connected (and is also
 * primed from the Activity after returning from notification-access settings).
 */
object MediaHub {
    private val _state = MutableStateFlow<MediaUiState?>(null)
    val state: StateFlow<MediaUiState?> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var manager: MediaSessionManager? = null
    private var component: ComponentName? = null
    private var controllers: List<MediaController> = emptyList()
    private var activeController: MediaController? = null
    @Volatile
    private var desired: Boolean = false

    fun listenerComponent(context: Context): ComponentName =
        ComponentName(context.packageName, AxylNotificationListener::class.java.name)

    fun hasNotificationAccess(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.isNotificationListenerAccessGranted(listenerComponent(context))
    }

    /** Activity-facing attach: marks the listener as wanted and attaches when access is granted. */
    fun attach(context: Context) {
        desired = true
        attachInternal(context.applicationContext)
    }

    /** Activity-facing detach: clears the wanted flag so a later service reconnect stays idle. */
    fun detach() {
        desired = false
        detachInternal()
    }

    /** Called from AxylNotificationListener when the system connects the listener service. */
    fun onListenerConnected(context: Context) {
        if (desired) attachInternal(context.applicationContext)
    }

    /** Called when the service disconnects: drop session state but keep the wanted flag. */
    fun onListenerDisconnected() {
        detachInternal()
    }

    private fun attachInternal(app: Context) {
        val comp = listenerComponent(app)
        if (!hasNotificationAccess(app)) {
            detachInternal()
            return
        }
        if (appContext === app && component == comp && manager != null) {
            refreshSessions()
            return
        }
        detachInternal()
        val msm = app.getSystemService(MediaSessionManager::class.java) ?: return
        appContext = app
        component = comp
        manager = msm
        try {
            msm.addOnActiveSessionsChangedListener(sessionListener, comp, mainHandler)
            refreshSessions()
        } catch (_: Exception) {
            detachInternal()
        }
    }

    private fun detachInternal() {
        val msm = manager
        if (msm != null) {
            try {
                msm.removeOnActiveSessionsChangedListener(sessionListener)
            } catch (_: Exception) {
                // Already detached.
            }
        }
        for (controller in controllers) {
            try {
                controller.unregisterCallback(controllerCallback)
            } catch (_: Exception) {
                // Stale controller.
            }
        }
        controllers = emptyList()
        activeController = null
        manager = null
        appContext = null
        component = null
        _state.value = null
    }

    fun refreshSessions() {
        val msm = manager ?: return
        val comp = component ?: return
        try {
            updateControllers(msm.getActiveSessions(comp))
        } catch (_: SecurityException) {
            detachInternal()
        } catch (_: Exception) {
            // Keep the previous state if the system briefly refuses the query.
        }
    }

    fun togglePlayPause() {
        val controller = activeController ?: return
        if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    fun next() {
        activeController?.transportControls?.skipToNext()
    }

    fun previous() {
        activeController?.transportControls?.skipToPrevious()
    }

    private val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        updateControllers(list.orEmpty())
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publish()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publish()
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    private fun updateControllers(list: List<MediaController>) {
        for (controller in controllers) {
            try {
                controller.unregisterCallback(controllerCallback)
            } catch (_: Exception) {
                // Controller went away.
            }
        }
        controllers = list
        for (controller in list) {
            try {
                controller.registerCallback(controllerCallback, mainHandler)
            } catch (_: Exception) {
                // Ignore controllers that disappeared mid-registration.
            }
        }
        activeController = selectActiveController(list) { hasMetadata(it) }
        publish()
    }

    private fun publish() {
        val controller = activeController ?: run {
            _state.value = null
            return
        }
        if (!hasMetadata(controller)) {
            _state.value = null
            return
        }
        val metadata = controller.metadata
        val description = metadata?.description
        val title = (
            description?.title
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            )?.toString()?.trim().orEmpty().ifEmpty { "Media" }
        val artist = (
            description?.subtitle
                ?: description?.description
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            )?.toString()?.trim().orEmpty()
        val art = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val playback = controller.playbackState
        val actions = playback?.actions ?: 0L
        _state.value = MediaUiState(
            title = title,
            artist = artist,
            albumArt = art,
            isPlaying = playback?.state == PlaybackState.STATE_PLAYING,
            canPrevious = actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L,
            canNext = actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
        )
    }

    private fun hasMetadata(controller: MediaController): Boolean {
        val metadata = controller.metadata ?: return false
        return !metadata.description?.title.isNullOrBlank() ||
            !metadata.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() ||
            !metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).isNullOrBlank()
    }
}

/** Chooses the session a launcher card should surface: playing first, then any with metadata. */
internal fun selectActiveController(
    controllers: List<MediaController>,
    hasMetadata: (MediaController) -> Boolean,
): MediaController? =
    controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        ?: controllers.firstOrNull { hasMetadata(it) }
