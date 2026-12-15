# Keep every WebView bridge method reachable from JavaScript. Both the player
# and the server lab expose CFBridge on anonymous objects, so the rule cannot
# name a single class.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# WorkManager instantiates the worker from its stored class name.
-keep class com.cineframe.app.worker.NewEpisodeWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
