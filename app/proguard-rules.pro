# GeoStamp Cam R8/ProGuard rules

# Preserve line numbers for crash debugging without revealing source filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep app models & enums used with DataStore/state
-keep class com.example.model.** { *; }

# Keep font resources referenced dynamically or via R.font
-keepclassmembers class com.example.R$font {
    public static <fields>;
}

# OkHttp optional annotations/platform warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# CameraX / Guava ListenableFuture warnings
-dontwarn com.google.common.util.concurrent.**
-dontwarn androidx.camera.**

# Coil optional decoder warnings
-dontwarn coil.**

# Play Services Location
-keepattributes *Annotation*
-keepclassmembers class * implements android.os.Parcelable {
    static ** CREATOR;
}

