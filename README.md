# CineFrame for Android

CineFrame is a movie and TV discovery app: browse what's trending, search anything in
TMDB's catalog, keep a watchlist, pick up episodes where you left off, and play them in a
built-in multi-server player.

This repo is the native Android build, written in Kotlin with Jetpack Compose. It grew out
of the CineFrame web app, but nothing here is a browser wrapper: the UI, the library and
the player shell are all native.

## What it does

- **Discover** - a rotating hero, trending shelves, popular movies and series, top rated
  films, and a "because you watched" row seeded from your history.
- **Search** - instant multi-search across movies, series and anime, with recent searches
  and endless scrolling.
- **Details** - backdrop, tagline, genres, runtime, cast, trailer link, recommendations,
  and a full season/episode browser for series.
- **Player** - twelve embed providers behind one ladder. If a server times out or refuses
  to load, the player moves to the next one by itself. Resume-aware providers get your
  timestamp, and progress is saved as you watch.
- **Library** - watchlist, continue watching with progress bars, and per-provider health
  learned on your own network.
- **Offline-friendly storage** - everything (watchlist, history, settings) is local. No
  account, no sync server, no tracking.

## Screenshots

_Coming with the first tagged release._

## Build it

You need JDK 17 and Android SDK 34 (platform + build-tools). Android Studio works, or from
the command line:

```sh
git clone https://github.com/Hassansky5990/CineFrame-Android.git
cd CineFrame-Android
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
gradle :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

Run the unit tests with `gradle :app:testDebugUnitTest`.

## The TMDB key

Posters, ratings and episode data come from [TMDB](https://www.themoviedb.org). The app
asks for an API key the first time you open it and stores it on the device.

You can also bake a key into a build (handy for your own debug builds):

```sh
gradle :app:assembleDebug -PTMDB_API_KEY=your_key
```

or put `TMDB_API_KEY=your_key` in `local.properties`. Never commit a real key.

## How it's put together

| Layer | Where | Notes |
| --- | --- | --- |
| UI | `ui/` | Compose screens, one package per feature, no fragments |
| State | `ui/*/...ViewModel.kt` | Plain `ViewModel` + `StateFlow`, no DI framework |
| Data | `data/` | TMDB client, catalog repository, local library store |
| Player | `ui/player/` | WebView shell + provider ladder + failover logic |

The app deliberately has very few dependencies: Compose, Coil for images, and the AndroidX
basics. JSON comes from `org.json`, persistence from `SharedPreferences`, networking from
`HttpURLConnection`. Fewer moving parts means fewer ways to break.

## Playback and providers

Playback is handled by third-party embed services. CineFrame does not host, store or
distribute any media. Domains rotate constantly, which is why the player ranks servers by
health and fails over automatically instead of trusting one.

Metadata and artwork are provided by TMDB. This product uses the TMDB API but is not
endorsed or certified by TMDB.

## License

MIT. See [LICENSE](LICENSE).
