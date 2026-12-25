# Keep Launcher activity entrypoint
-keep public class com.nuwa.carlauncher.MainActivity { *; }

# Remove verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
