# SQLCipher, Room, and biometric ProGuard keep rules
-keep class net.zetetic.** { *; }
-keep class androidx.sqlite.** { *; }
-keep class androidx.biometric.** { *; }
-keep class * extends androidx.room.RoomDatabase

# CameraX keep rules for release R8 builds
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# Firebase AI Logic & App Check keep rules
-keepattributes Signature,InnerClasses,EnclosingMethod
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
