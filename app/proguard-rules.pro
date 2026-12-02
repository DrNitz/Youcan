# Youcan Production ProGuard / R8 Optimization Rules

# Preserve annotations needed at runtime while keeping generics & inner class metadata
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,RuntimeVisibleTypeAnnotations,AnnotationDefault,Signature,InnerClasses,EnclosingMethod,Exceptions

# Safeguard all JNI native methods and descriptors against R8 renaming/stripping
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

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

# Whisper.cpp JNI & Offline Voice Pipeline
-keep class com.drnitz.youcan.core.ai.WhisperLib { *; }
-keep class com.drnitz.youcan.core.ai.WhisperContext { *; }
-keep class com.drnitz.youcan.core.ai.WhisperContext$Companion { *; }
-keep class com.drnitz.youcan.core.ai.NeuralVoiceEngine { *; }
-keep class com.drnitz.youcan.core.ai.VoiceModelManager { *; }
-keep class com.drnitz.youcan.core.ai.VoiceModelManager$Companion { *; }
-keep class com.drnitz.youcan.core.ai.VoiceModelPaths { *; }
-keep class com.drnitz.youcan.core.ai.VoiceModelDownloadState** { *; }
-keep class com.drnitz.youcan.core.ai.VoiceSpeechState { *; }

# ONNX Runtime & Mascot Creator Pipeline
-keep class ai.onnxruntime.** { *; }
-keepclassmembers enum ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
-keep class com.microsoft.onnxruntime.** { *; }
-dontwarn com.microsoft.onnxruntime.**
-keep class com.drnitz.youcan.core.ai.MascotModelManager { *; }
-keep class com.drnitz.youcan.core.ai.MascotModelManager$Companion { *; }
-keep class com.drnitz.youcan.core.ai.MascotModelsDownloadState** { *; }
-keep class com.drnitz.youcan.core.ai.OnnxMascotProcessor { *; }
-keep class com.drnitz.youcan.core.ai.MascotProcessedResult { *; }
-keep class com.drnitz.youcan.data.repository.MascotRepository { *; }
-keep class com.drnitz.youcan.domain.model.Mascot** { *; }
-keepclassmembers enum com.drnitz.youcan.domain.model.** { *; }

# WorkManager & Glance Widget Entrypoints
-keep class * extends androidx.work.CoroutineWorker { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { *; }
