# Full edition only: keep the notification listener used by MediaSession
-keep public class com.nuwa.carlauncher.media.MediaNotificationListenerService { *; }

-keepclassmembers class * extends android.service.notification.NotificationListenerService {
    public *;
}
