package com.nuwa.carlauncher.media

import android.service.notification.NotificationListenerService

/**
 * Lightweight NotificationListenerService solely required by Android's
 * MediaSessionManager.getActiveSessions() API to read and control active media playback.
 * Performs no background work, holds no wake locks, and does not read notification text.
 */
class MediaNotificationListenerService : NotificationListenerService()
