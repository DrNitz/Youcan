# Youcan Production ProGuard / R8 Optimization Rules

# Room SQLite Database
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Room Entities
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Kotlinx Serialization
-keepattributes *Annotation*,InnerClasses,Signature
-dontnote kotlinx.serialization.SerializationKt
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keepclassmembers class * {
    companion object;
}
-keepnames class kotlinx.serialization.json.** { *; }

# AndroidX Core SplashScreen
-keep class androidx.core.splashscreen.** { *; }

# Jetpack Glance Widgets
-keep class androidx.glance.** { *; }
-keep class androidx.glance.appwidget.** { *; }
-keep interface androidx.glance.appwidget.** { *; }

# DataStore Preferences
-keep class androidx.datastore.preferences.** { *; }

# Coil Image Loader
-keep class coil.** { *; }
-dontwarn coil.**

# Konfetti Particle System
-keep class nl.dionsegijn.konfetti.** { *; }

# Compose Runtime
-keep class androidx.compose.runtime.** { *; }
-keepattributes EnclosingMethod

# Whisper.cpp JNI
-keep class com.drnitz.youcan.core.ai.WhisperLib { *; }

# ONNX Runtime Android
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# WorkManager & Glance Widget Entrypoints
-keep class * extends androidx.work.CoroutineWorker { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { *; }
