-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep class com.lumen.launcher.data.prefs.BackupPayload** { *; }
-keep class com.lumen.launcher.data.db.** { *; }
-dontwarn kotlinx.serialization.**
-keepclassmembers class android.app.StatusBarManager {
    public void expandNotificationsPanel();
    public void expandSettingsPanel();
}
