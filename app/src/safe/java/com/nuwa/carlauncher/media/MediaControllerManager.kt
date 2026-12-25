package com.nuwa.carlauncher.media

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent

/**
 * Safe edition media controls.
 * Uses real AudioManager music activity and system media key events only.
 * Does not read notifications and does not request notification access.
 */
class MediaControllerManager(
    context: Context,
    private val onStateChanged: (MediaUiState) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private val delayedRefresh = Runnable { refresh() }

    fun start() {
        refresh()
    }

    fun stop() {
        handler.removeCallbacks(delayedRefresh)
    }

    fun refresh() {
        refreshSessions()
    }

    fun refreshSessions() {
        val playing = try {
            audioManager.isMusicActive
        } catch (_: Exception) {
            false
        }
        onStateChanged(
            MediaUiState(
                hasPermission = true,
                hasActiveSession = playing,
                title = if (playing) "กำลังเล่นเพลง" else "พร้อมคุมเพลง",
                artist = "แตะเพื่อเปิดแอปเพลง",
                sourceAppName = "",
                isPlaying = playing,
                albumArt = null,
                packageName = null
            )
        )
    }

    fun playPause() {
        togglePlayPause()
    }

    fun togglePlayPause() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        scheduleSingleRefresh()
    }

    fun skipNext() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        scheduleSingleRefresh()
    }

    fun skipPrevious() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        scheduleSingleRefresh()
    }

    fun triggerAutoPlayIfIdle() {
        val playing = try {
            audioManager.isMusicActive
        } catch (_: Exception) {
            false
        }
        if (!playing) {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
        }
        scheduleSingleRefresh()
    }

    fun openMediaSetup() {
        // Safe edition does not open notification-access settings.
        openPreferredMusicApp()
    }

    fun openPreferredMusicApp(): Boolean {
        return MusicAppLauncher.openPreferredMusicApp(appContext)
    }

    private fun scheduleSingleRefresh() {
        handler.removeCallbacks(delayedRefresh)
        handler.postDelayed(delayedRefresh, 350L)
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        try {
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        } catch (_: Exception) {
        }
    }
}
