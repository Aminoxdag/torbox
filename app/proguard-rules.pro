# Torbox Manager — R8 keeps for reflection-based libraries.
# Gson models (TorBox API + Supabase vault JSON field names must survive)
-keep class com.torbox.manager.data.api.** { *; }
-keep class com.torbox.manager.data.SupabaseVault { *; }
-keepattributes Signature
-keepattributes *Annotation*
# Retrofit
-keep,allowobfuscation interface com.torbox.manager.data.api.TorboxApi
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.**
# Media3
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
