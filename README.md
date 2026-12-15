# CineFrame for Android

![CineFrame design sheet: a featured-film ticket and four illustrated catalog sections](docs/house-style.svg)

CineFrame is a movie and TV discovery app: browse what's trending, search anything in
TMDB's catalog, keep a watchlist, pick up episodes where you left off, and play them in a
built-in multi-server player.

This repo is the native Android build, written in Kotlin with Jetpack Compose. It grew out
of the CineFrame web app, but nothing here is a browser wrapper: the UI, the library and
the player shell are all native.

## What it does

- **Discover** - swipe through the featured-film tickets or use the arrows. Resume a title, scan the
  weekly chart, or open a shelf. Shelves appear as they arrive; pull down for a fresh copy.
- **Search** - search all titles or switch to the film or series catalog. Recent searches
  include queries you submit or use to open a result. Browse collections as a poster wall or a reading list.
- **Title pages** - play, save or open the trailer. Switch between the story, cast credits and
  episodes instead of scrolling through one to reach the next. Cast names open their filmographies.
- **Screening room** - in portrait, the title and server controls sit below the picture.
  The picker lists the routes currently ranked fastest for that kind of title on your device
  and keeps the rest under **More servers**. Connection failures advance to the next server. If a
  page opens but can't report video progress, you decide when to switch. Use **Change server →
  Check pages** to see which pages respond, or **Test real playback for this title** to measure
  decoded playback in Server lab. Selecting the current server closes the picker; **Reload**
  restarts playback. Some players support resume and picture-in-picture.
- **Library** - sort saved titles by date added, title or year, or return to an episode from
  your viewing history. Tap **Edit list** to remove saved titles.
- **Episode alerts** - when enabled in Android, notifications link to recently aired,
  unwatched episodes of series in your history.
- **Server lab** - Settings → Server lab measures real decoded playback for films, series,
  anime series and anime films on this device. A quick run checks the current top six; a full
  run checks all 25. **Test real playback for this title** in the player runs the same check
  for the exact film or episode you are watching.
- **Local storage** - watchlist, ratings, history, server health, lab results and preferences
  stay on the device. Catalog requests reach TMDB and playback requests reach the selected provider.

Tap **Discover** or **Library** again to return to the top of the current list. Tap **Search**
again to type a query. Switching tabs keeps your place, including when you use **Find a title** from Library.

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

For the optimized build, run `gradle :app:assembleRelease`. It enables R8 code and resource
shrinking and is signed with the debug key so it can update over a debug install. Replace the
signing config with a real keystore before publishing. The APK lands in
`app/build/outputs/apk/release/`.

Run the unit tests and Android lint with `gradle :app:testDebugUnitTest :app:lintDebug`.

To see the actual Compose layouts without installing an APK, open
[`CinemaPreviews.kt`](app/src/debug/java/com/cineframe/app/ui/CinemaPreviews.kt) in Android Studio's
Design view with the debug variant selected. It includes a narrow phone, a tablet and enlarged text.
For the bottom bar, [view the design](docs/navigation.svg) or tap between tabs in Android Studio’s interactive `NavigationTicket` preview.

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

Playback is handled by 25 third-party embed services. CineFrame does not host, store or
distribute any media. The player learns startup times from advancing video frames on this
device, separately for films, series, animated films and animated series. Recently failed
servers move down the list. Untested servers remain available in case a title has no fast
option. A connection check only measures the page response, not playback speed.

The default order starts with the routes that reached confirmed playback in the latest
benchmark, then the two longest-running defaults: CineSrc, ShuttleTV, Vidora, VidZee, VixSrc
and VidLink. The other 19 routes stay one tap away under **More servers**. Confirmed fast
playback moves a server up for that kind of title; recent failures move it down, so the
sheet can differ from the published benchmark.

**Check pages** only measures whether a server responds. **Server lab**, also reachable from the
player, measures decoded playback speed; its results are what the picker shows as startup times.

See [the December playback benchmark](docs/playback-benchmarks.md) for tested titles and timings.

Metadata and artwork are provided by TMDB. This product uses the TMDB API but is not
endorsed or certified by TMDB.

## License

MIT. See [LICENSE](LICENSE).
