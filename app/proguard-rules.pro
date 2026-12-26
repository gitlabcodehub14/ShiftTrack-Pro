# ShiftTrack Pro - ProGuard / R8 Optimization & Obfuscation Rules

# Enable aggressive R8 access modification & horizontal class repackaging
-allowaccessmodification
-repackageclasses ''

# Preserve line numbers and source file attributes for Google Play deobfuscation and crash analysis
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Annotations & Signatures for reflection and serialization
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Room Database Rules
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# Moshi & JSON Parsing
-keepclassmembers class * {
    @com.squareup.moshi.* <fields>;
}
-keep class com.squareup.moshi.** { *; }

# Retrofit & OkHttp
-dontwarn okhttp3.**
-dontwarn retrofit2.**
-dontwarn okio.**
-keepclassmembers,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# Jetpack Compose
-dontwarn androidx.compose.**
