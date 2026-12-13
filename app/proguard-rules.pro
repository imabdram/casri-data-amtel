# Application classes
-keep class com.amtel.autorecharge.** { *; }

# Hilt
-keepclassmembers class * {
    @dagger.hilt.android.HiltAndroidApp <init>();
    @javax.inject.Inject <init>(...);
}
-keep @dagger.hilt.android.HiltAndroidApp class * { *; }

# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-dontwarn androidx.room.paging.**

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keepclassmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> { static <1>$Companion Companion; }
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1>$Companion { kotlinx.serialization.KSerializer serializer(...); }
-if @kotlinx.serialization.Serializable class **
-keep class <1>$Companion { *; }
-if @kotlinx.serialization.Serializable class **
-keep class <1>$serializer { *; }
-keepclassmembers class <1> { <1>$serializer serializer; }

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.flow.**

# AndroidX
-keep class androidx.lifecycle.** { *; }
-dontwarn androidx.compose.material.icons.**
