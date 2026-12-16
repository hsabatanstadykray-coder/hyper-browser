# Hyper Browser ProGuard rules
-keepattributes *Annotation*
-keep class com.hyperbrowser.app.data.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep class androidx.datastore.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
