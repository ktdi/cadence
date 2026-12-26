# Cadence is fully offline. Keep tag editor classes used via reflection-free APIs.
-keep class org.jaudiotagger.** { *; }
-dontwarn org.jaudiotagger.**
-dontwarn java.awt.**
-dontwarn javax.swing.**
-dontwarn javax.imageio.**

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Media3 session / player callbacks
-keep class androidx.media3.session.** { *; }
-dontwarn androidx.media3.**
-keep class app.cadence.player.playback.PlaybackService { *; }
-keep class app.cadence.player.widget.PlaybackWidgetProvider { *; }
-keep class app.cadence.player.CadenceApp { *; }
-keep class app.cadence.player.MainActivity { *; }

# Keep Cadence model names used by Room and widget restore
-keep class app.cadence.player.data.db.** { *; }
