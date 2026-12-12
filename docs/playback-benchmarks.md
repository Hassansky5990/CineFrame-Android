# Playback benchmark, 12 December 2026

We timed the public player from navigation to its first decoded video frames. A title had
to start in at most five seconds and then advance at normal playback speed for another
three seconds. The expected full-title duration had to match; a trailer, popup, or HTTP
200 response did not count. The browser passed a known H.264 playback check before each run.

The [first pass](https://github.com/Hassansky5990/CineFrame-Android/actions/runs/48920919365)
covered 15 routes and four titles. The [retest](https://github.com/Hassansky5990/CineFrame-Android/actions/runs/48923041634)
covered nine routes and two titles per category. A route needed a clean pass on both titles
before getting a second cold run. None reached that confirmation stage.

| Retest category | Titles | Best observed results |
| --- | --- | --- |
| Films | *Interstellar*, *Inception* | VidZee played *Inception* at 2.36 s; *Interstellar* began at 3.66 s but did not sustain playback. |
| TV | *Breaking Bad* S1E1, *Better Call Saul* S1E1 | Viduki engine 1 played both, starting at 5.80 s and 7.84 s. |
| Anime series | *Attack on Titan* S1E1, *Jujutsu Kaisen* S1E1 | VidZee played *Attack on Titan* at 4.51 s; *Jujutsu Kaisen* began at 2.41 s but did not sustain playback. |
| Anime films | *Spirited Away*, *Princess Mononoke* | Viduki engine 1 played both, starting at 5.43 s and 5.68 s. |

VidSrc.sh, VidCore, VidRock and the other tested Viduki engines did not qualify. The old
`2Embed.skin` mirror failed all four local connection checks,
and its apex and `www` host returned `NXDOMAIN` from both Cloudflare and Google, so it
was removed. `2Embed.cc` is a separate existing fallback.

## Expanded search

We checked 21 more embed routes. Twelve returned a player page for a movie, TV episode,
anime episode and anime film, and went into the [100-trial browser run](https://github.com/Hassansky5990/CineFrame-Android/actions/runs/48924194025).
That shortlist included AutoEmbed, NontonGo, AniFlow, VidLux, Vidora, EmbedWave, CineSrc,
Stellar, Vidy, PrimeSrc, VSEmbed and Videasy.ws.

| Category | Passed the expanded run | Startup times (two cold attempts on each title) |
| --- | --- | --- |
| TV | CineSrc | *Breaking Bad*: 3.44 s / 2.64 s; *Better Call Saul*: 2.73 s / 2.65 s |
| Anime films | CineSrc | *Spirited Away*: 3.79 s / 3.33 s; *Princess Mononoke*: 2.94 s / 3.06 s |
| Regular films and anime series | None | No new candidates stayed under five seconds and sustained playback on both titles. |

The [exact-URL recheck](https://github.com/Hassansky5990/CineFrame-Android/actions/runs/48924904091)
confirmed four fast anime-film starts: *Spirited Away* at 3.84 s and 4.00 s, and
*Princess Mononoke* at 4.70 s and 4.79 s. The TV URL with the provider's own auto-next
disabled missed the cutoff on *Breaking Bad* at 5.18 s. CineSrc is therefore available
only for Japanese animated films. Other categories retain their existing choices.

These browser runs are a snapshot from a hosted network, not a guarantee on Android
or a particular ISP. The app can reorder choices based on actual playback on the device.
