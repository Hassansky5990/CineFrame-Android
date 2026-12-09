# Keep the WebView bridge methods reachable from JavaScript.
-keepclassmembers class com.cineframe.app.ui.player.** {
    @android.webkit.JavascriptInterface <methods>;
}
