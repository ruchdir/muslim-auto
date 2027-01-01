# Keep Car App Library entry points intact
-keep class com.ruchdir.muslimauto.car.** { *; }

# The source is public, so there is nothing to hide, and crash reports stay readable.
-dontobfuscate

# Called from the page's script in the web view.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
