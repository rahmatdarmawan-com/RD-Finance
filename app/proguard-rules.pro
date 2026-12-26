# SQLCipher, Room, and biometric ProGuard keep rules
-keep class net.zetetic.** { *; }
-keep class androidx.sqlite.** { *; }
-keep class androidx.biometric.** { *; }
-keep class * extends androidx.room.RoomDatabase

# CameraX keep rules for release R8 builds
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# Firebase AI Logic, App Check, & reCAPTCHA Enterprise keep rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-dontwarn com.google.android.recaptcha.**
-keep class com.google.android.play.core.integrity.** { *; }
-keep class com.google.android.gms.tasks.** { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
