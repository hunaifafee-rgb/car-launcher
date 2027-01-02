package com.nuwa.carlauncher.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class MediaControllerManager(
    context: Context,
    private val onStateChanged: (MediaUiState) -> Unit
) {
    private val appContext = context.applicationContext
    private val mediaSessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val audioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val listenerComponent =
        ComponentName(appContext, MediaNotificationListenerService::class.java)

    private var activeController: MediaController? = null
    private var sessionsListenerRegistered = false

    private val artExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "carlauncher-art").apply { isDaemon = true }
    }
    private val artSeq = AtomicInteger(0)
    @Volatile private var cachedArtKey: String? = null
    @Volatile private var cachedArtBitmap: ImageBitmap? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            emitCurrentState()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            emitCurrentState()
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestController(controllers.orEmpty())
        }

    fun isNotificationAccessGranted(): Boolean {
        val enabled = Settings.Secure.getString(
            appContext.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabled.contains(listenerComponent.flattenToString()) ||
            enabled.contains(appContext.packageName)
    }

    fun start() {
        if (!isNotificationAccessGranted()) {
            detachController()
            onStateChanged(MediaUiState(hasPermission = false))
            return
        }
        try {
            if (!sessionsListenerRegistered) {
                mediaSessionManager.addOnActiveSessionsChangedListener(
                    activeSessionsListener,
                    listenerComponent
                )
                sessionsListenerRegistered = true
            }
            refreshSessions()
        } catch (_: SecurityException) {
            detachController()
            onStateChanged(MediaUiState(hasPermission = false))
        } catch (_: Exception) {
            emitCurrentState()
        }
    }

    fun stop() {
        artSeq.incrementAndGet()
        if (sessionsListenerRegistered) {
            try {
                mediaSessionManager.removeOnActiveSessionsChangedListener(activeSessionsListener)
            } catch (_: Exception) {
            } finally {
                sessionsListenerRegistered = false
            }
        }
        detachController()
    }

    fun refreshSessions() {
        if (!isNotificationAccessGranted()) {
            detachController()
            onStateChanged(MediaUiState(hasPermission = false))
            return
        }
        try {
            val controllers = mediaSessionManager.getActiveSessions(listenerComponent)
            bindBestController(controllers)
        } catch (_: SecurityException) {
            detachController()
            onStateChanged(MediaUiState(hasPermission = false))
        } catch (_: Exception) {
            emitCurrentState()
        }
    }

    private fun bindBestController(controllers: List<MediaController>) {
        val chosen = controllers.firstOrNull { isControllerPlaying(it) }
            ?: controllers.firstOrNull { it.metadata != null }
            ?: controllers.firstOrNull()

        if (activeController?.sessionToken != chosen?.sessionToken) {
            detachController()
            activeController = chosen
            runCatching { chosen?.registerCallback(controllerCallback) }
        }
        emitCurrentState()
    }

    private fun detachController() {
        try {
            activeController?.unregisterCallback(controllerCallback)
        } catch (_: Exception) {
        }
        activeController = null
    }

    private fun isControllerPlaying(controller: MediaController): Boolean {
        val state = runCatching { controller.playbackState?.state }.getOrNull() ?: return false
        return state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
    }

    private fun emitCurrentState() {
        val hasPerm = isNotificationAccessGranted()
        if (!hasPerm) {
            onStateChanged(MediaUiState(hasPermission = false))
            return
        }
        val ctrl = activeController
        if (ctrl == null) {
            onStateChanged(MediaUiState(hasPermission = true, hasActiveSession = false))
            return
        }
        val meta = runCatching { ctrl.metadata }.getOrNull()
        val appLabel = getAppName(ctrl.packageName)
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?.takeIf { it.isNotBlank() }
            ?: appLabel
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
                ?.takeIf { it.isNotBlank() }
            ?: ""
        val rawArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val playing = isControllerPlaying(ctrl)
        val pkg = ctrl.packageName

        val artKey = if (rawArt != null && !rawArt.isRecycled) {
            "$pkg|$title|$artist|${rawArt.width}x${rawArt.height}|${rawArt.generationId}"
        } else null

        val cached = if (artKey != null && artKey == cachedArtKey) cachedArtBitmap else null
        val baseState = MediaUiState(
            hasPermission = true,
            hasActiveSession = true,
            title = title,
            artist = artist,
            sourceAppName = appLabel,
            isPlaying = playing,
            albumArt = if (artKey == null) null else cached,
            packageName = pkg
        )
        onStateChanged(baseState)

        if (rawArt != null && !rawArt.isRecycled && artKey != null && cached == null) {
            val seq = artSeq.incrementAndGet()
            runCatching {
                artExecutor.execute {
                    if (artSeq.get() != seq) return@execute
                    val scaled = runCatching {
                        if (rawArt.isRecycled) null
                        else downscaleBitmap(rawArt, MAX_ART_PX).asImageBitmap()
                    }.getOrNull() ?: return@execute
                    if (artSeq.get() != seq) return@execute
                    cachedArtKey = artKey
                    cachedArtBitmap = scaled
                    onStateChanged(baseState.copy(albumArt = scaled))
                }
            }
        }
    }

    fun playPause() {
        val ctrl = activeController
        if (ctrl != null) {
            val ok = runCatching {
                if (isControllerPlaying(ctrl)) {
                    ctrl.transportControls.pause()
                } else {
                    ctrl.transportControls.play()
                }
            }.isSuccess
            if (!ok) dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
    }

    fun skipNext() {
        val ctrl = activeController
        if (ctrl != null) {
            val ok = runCatching { ctrl.transportControls.skipToNext() }.isSuccess
            if (!ok) dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }

    fun skipPrevious() {
        val ctrl = activeController
        if (ctrl != null) {
            val ok = runCatching { ctrl.transportControls.skipToPrevious() }.isSuccess
            if (!ok) dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
    }

    fun triggerAutoPlayIfIdle() {
        val ctrl = activeController
        if (ctrl != null) {
            if (!isControllerPlaying(ctrl)) {
                val ok = runCatching { ctrl.transportControls.play() }.isSuccess
                if (!ok) dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            }
        } else if (!runCatching { audioManager.isMusicActive }.getOrDefault(false)) {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        try {
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        } catch (_: Exception) {
        }
    }

    private fun getAppName(pkg: String): String {
        return try {
            val pm = appContext.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) {
            pkg
        }
    }

    private fun downscaleBitmap(src: Bitmap, maxSize: Int): Bitmap {
        if (src.width <= maxSize && src.height <= maxSize) return src
        val ratio = minOf(maxSize.toFloat() / src.width, maxSize.toFloat() / src.height)
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    companion object {
        private const val MAX_ART_PX = 128
    }

    fun refresh() {
        refreshSessions()
    }

    fun togglePlayPause() {
        playPause()
    }

    fun openMediaSetup() {
        try {
            val intent = android.content.Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallback = android.content.Intent(Settings.ACTION_SETTINGS)
                fallback.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(fallback)
            } catch (_: Exception) {
            }
        }
    }

    fun openPreferredMusicApp(): Boolean {
        val pkg = activeController?.packageName
        if (!pkg.isNullOrBlank()) {
            val launch = appContext.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                return try {
                    appContext.startActivity(launch)
                    true
                } catch (_: Exception) {
                    false
                }
            }
        }
        return MusicAppLauncher.openPreferredMusicApp(appContext)
    }
}
