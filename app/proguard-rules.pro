# ─────────────────────────────────────────────────────────────────────────────
# Attributes
# ─────────────────────────────────────────────────────────────────────────────
-keepattributes Signature
-keepattributes Exceptions
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses

# ─────────────────────────────────────────────────────────────────────────────
# Kotlin metadata (required for coroutines & reflection in release AAB)
# ─────────────────────────────────────────────────────────────────────────────
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.**
-keepclassmembers class **$WhenMappings { <fields>; }
-keepclassmembers class kotlin.Lazy { *; }

# ─────────────────────────────────────────────────────────────────────────────
# Coroutines (suspend functions use generated state machines)
# ─────────────────────────────────────────────────────────────────────────────
-keep class kotlinx.coroutines.** { *; }
-keepclassmembers class kotlinx.coroutines.** { *; }
-keep class kotlin.coroutines.Continuation
-keep class kotlin.coroutines.jvm.internal.** { *; }
-dontwarn kotlinx.coroutines.**

# ─────────────────────────────────────────────────────────────────────────────
# App – Remote data models (Gson serialisation / Retrofit response mapping)
# ─────────────────────────────────────────────────────────────────────────────
-keep class com.madirwx.underbyte.data.model.** { *; }
-keepclassmembers class com.madirwx.underbyte.data.model.** { *; }

# ─────────────────────────────────────────────────────────────────────────────
# App – Local database (Room entities, DAOs, database class)
# THIS WAS THE MISSING PIECE – R8 was stripping these in the release AAB
# causing roomDao.insertRoom() to crash silently inside try-catch
# ─────────────────────────────────────────────────────────────────────────────
-keep class com.madirwx.underbyte.data.local.** { *; }
-keepclassmembers class com.madirwx.underbyte.data.local.** { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Database class * { *; }
-keep class androidx.room.** { *; }
-dontwarn androidx.room.**

# ─────────────────────────────────────────────────────────────────────────────
# Retrofit
# ─────────────────────────────────────────────────────────────────────────────
-keep class com.madirwx.underbyte.data.remote.ApiService { *; }
-keep class retrofit2.** { *; }
-keep interface retrofit2.** { *; }
-keepclassmembers interface * {
    @retrofit2.http.* <methods>;
}

# ─────────────────────────────────────────────────────────────────────────────
# Gson
# ─────────────────────────────────────────────────────────────────────────────
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keep class com.google.gson.stream.** { *; }
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# ─────────────────────────────────────────────────────────────────────────────
# OkHttp
# ─────────────────────────────────────────────────────────────────────────────
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-keep class okio.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# ─────────────────────────────────────────────────────────────────────────────
# ViewModel & Lifecycle
# ─────────────────────────────────────────────────────────────────────────────
-keep class androidx.lifecycle.** { *; }

# ─────────────────────────────────────────────────────────────────────────────
# Misc warnings
# ─────────────────────────────────────────────────────────────────────────────
-dontwarn sun.misc.**
-dontwarn java.lang.invoke.**
