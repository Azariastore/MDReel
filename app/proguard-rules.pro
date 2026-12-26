# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Keep generic/annotation metadata required by Kotlin coroutines, Room, and Compose
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Room database implementations instantiated via reflection
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class com.example.data.local.*_Impl { *; }

# Keep Media3 / ExoPlayer classes referenced dynamically
-dontwarn androidx.media3.**
-dontwarn com.google.common.**

# Preserve basic line numbers for readable crash reports without full file paths
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
