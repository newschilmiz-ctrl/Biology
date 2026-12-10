# ProGuard / R8 rules for You Nex Student

# Keep Firebase Realtime Database & domain models
-keepclassmembers class com.example.data.model.** { *; }
-keepattributes Signature
-keepattributes *Annotation*

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**

# ZXing QR Code
-keep class com.google.zxing.** { *; }
