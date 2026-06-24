# Samsung S Pen broadcast actions — keep class names intact
-keep class com.vamsi.spenguard.service.** { *; }
-keep class com.vamsi.spenguard.data.db.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.**

# Hilt
-dontwarn dagger.hilt.**

# OpenStreetMap (osmdroid)
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# Geofencing / FusedLocation
-keep class com.google.android.gms.location.** { *; }

# Keep Kotlin coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
