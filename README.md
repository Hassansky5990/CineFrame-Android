# CineFrame for Android

![CineFrame design sheet: a featured-film ticket and four illustrated catalog sections](docs/house-style.svg)

CineFrame is a movie and TV discovery app: browse what's trending, search anything in
TMDB's catalog, keep a watchlist, pick up episodes where you left off, and play them in a
built-in multi-server player.

This repo is the native Android build, written in Kotlin with Jetpack Compose. It grew out
of the CineFrame web app, but nothing here is a browser wrapper: the UI, the library and
the player shell are all native.

## What it does

- **Discover** - a single Featured ticket rotates to the next title every 10 seconds with a quiet
  crossfade. Resume a title, scan the weekly chart, or open a shelf. Shelves appear as they
  arrive, including a For you shelf built from your first-launch taste picks; pull down for a fresh copy.
- **Search** - search all titles or switch to the film or series catalog. Recent searches
  include queries you submit or use to open a result. Browse collections as a poster wall or a reading list.
- **Title pages** - play, save or open the trailer. Switch between the story, cast credits and
  episodes instead of scrolling through one to reach the next. Cast names open their filmographies.
- **Screening room** - in portrait, the title and server controls sit below the picture.
  Pick the audio track (Original or English dub) and an optional subtitle language hint.
  The server sheet opens with **Sub servers** and **Dub servers** columns, each showing up to
  eight ranked routes and how many more are below, followed by the full ranked list. Dub mode
  only uses servers that accept an audio parameter, so a single-track page is not asked to
  play the wrong language; Original keeps the full ladder. **More servers** holds the remaining
  routes. Connection failures advance to the next server. If a page opens but can't report
  video progress, you decide when to switch. Use **Check pages** to see which pages respond,
  or **Test real playback for this title** to measure decoded playback in Server lab on the
  current track. Selecting the current server closes the picker; **Reload** restarts playback.
  Some players support resume and picture-in-picture.
- **Library** - sort saved titles by date added, title or year, or return to an episode from
  your viewing history. Tap **Edit list** to remove saved titles.
- **Episode alerts** - when enabled in Android, notifications link to recently aired,
  unwatched episodes of series in your history.
- **Server lab** - Settings → Server lab measures real decoded playback for films, series,
  anime series and anime films on this device. A quick run checks the current top-ranked servers
  for that track (up to six); a full run checks every applicable server (up to 35). Dub runs test
  only the track-capable servers. **Test real playback for this title** in the player runs the
  same check for the exact film or episode and current audio track you are watching.
- **Local storage** - watchlist, ratings, history, server health, lab results and preferences
  stay on the device. Settings can back up and restore the library, tastes, audio/subtitle
  preferences and lab results as one JSON file; the TMDB key is never included. Catalog requests
  reach TMDB and playback requests reach the selected provider.

Tap **Discover** or **Library** again to return to the top of the current list. Tap **Search**
again to type a query. Switching tabs keeps your place, including when you use **Find a title** from Library.

## The TMDB key

Posters, ratings and episode data come from [TMDB](https://www.themoviedb.org). On first launch
CineFrame asks for a TMDB API key (unless the build already ships one) and a few taste picks for
the For you shelf. The key is stored on the device and can be changed later in Settings.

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

Playback is handled by 35 third-party embed services: the 25 exercised in the December browser
benchmark, 1337Embed and AniKino, plus eight embeds verified live in December 2026 (Braflix,
VidSrc.party, MoviePire, BingeAPI, VidCore, MultiEmbed, VidSrc.ru and VidSrc.me). Braflix,
VidSrc.party and MoviePire document an audio parameter, so they join the dub ladder. CineFrame
does not host, store or distribute any media. The player learns startup times from advancing
video frames on this device, separately for films, series, animated films, animated series and
each audio track. Recently failed servers move down the list for that track; a dub failure never
demotes a server for the original audio. Untested servers remain available in case a title has
no fast option. A connection check only measures the page response, not playback speed.

The default order starts with the routes that reached confirmed playback in the latest
benchmark, then the two longest-running defaults: CineSrc, ShuttleTV, Vidora, VidZee, VixSrc
and VidLink. The other 29 routes stay one tap away under **More servers**. Confirmed fast
playback moves a server up for that kind of title and track; recent failures move it down, so
the sheet can differ from the published benchmark.

The sheet's Sub and Dub columns each show the five leading ranked routes for their track,
followed by the full list. Dub mode strictly lists only servers that accept an audio parameter:
AniFlow, 1337Embed, AniKino (series only), Braflix, VidSrc.party and MoviePire. Subtitle language
hints are sent only to the two embeds that accept `ds_lang`: VidSrc.to and VidSrc.sh. Other
players expose their own subtitle menu.

**Check pages** only measures whether a server responds. **Server lab**, also reachable from the
player, measures decoded playback speed; its results are what the picker shows as startup times.

See [the December playback benchmark](docs/playback-benchmarks.md) for tested titles and timings.

Metadata and artwork are provided by TMDB. This product uses the TMDB API but is not
endorsed or certified by TMDB.

## License

MIT. See [LICENSE](LICENSE).
