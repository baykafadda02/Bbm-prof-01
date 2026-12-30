# Keep Kotlin metadata and Moshi generated adapters safe if R8/minify is enabled
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keep class com.example.data.model.** { *; }
-keep class com.example.core.database.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { *; }
-keepclassmembers class * implements androidx.room.RoomDatabase { *; }
-keepclassmembers @com.squareup.moshi.JsonClass class * { *; }
-keepclassmembers class **JsonAdapter { *; }

# Keep AndroidX FileProvider safely
-keep class androidx.core.content.FileProvider { *; }

# Keep Kotlin Coroutines & Firebase AI/App Check metadata safe if R8/minify is enabled
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn com.google.firebase.**
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault

# Strip debug and verbose log calls in minified release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
    public static int i(...);
}
