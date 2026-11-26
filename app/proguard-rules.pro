# Add project specific ProGuard rules here.
-keep class com.planner.** { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
