# Add project specific ProGuard rules here.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn javax.annotation.**

# Keep Room entities, DAOs, and database classes
-keep class com.focusforge.app.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }

# Keep model enums/classes used with Room converters or reflection
-keep class com.focusforge.app.data.model.** { *; }
-keep class com.focusforge.app.scheduling.BlockType { *; }

# Keep Hilt / Dagger entry points
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# Keep Android components
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
