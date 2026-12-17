# Playback benchmarks

We time the public player from navigation to its first decoded video frames. A title has
to start in at most five seconds and then advance at normal playback speed for another
three seconds. The expected full-title duration has to match; a trailer, popup, or HTTP
200 response does not count. The browser passes a known H.264 playback check before each
run. These browser runs are a snapshot from a hosted network, not a guarantee on Android
or a particular ISP.

The current app catalog has 35 routes: the 25 benchmarked below, 1337Embed and AniKino, and
eight embeds verified live in December 2026 (Braflix, VidSrc.party, MoviePire, BingeAPI,
VidCore, MultiEmbed, VidSrc.ru and VidSrc.me). The timings below are the historical
original-track browser measurements for the 25 routes; the newer routes have not been part
of a hosted benchmark run.

## 25-route benchmark, 14 December 2026

The [25-route run](https://github.com/Hassansky5990/CineFrame-Android/actions/runs/49335070329)
covered the 25 routes offered by the app at the time: VidZee, VixSrc, VidLink, VidNest, VidSrc.to,
VidSrc.su, EmbedHeaven, 2Embed.cc, VidRift, CineSrc, AutoEmbed, Nontongo, AniFlow, VidLux,
Vidora, EmbedWave, PrimeSrc, VSEmbed, Videasy.ws, VidSrc.sh, Stellar, Vidy, ShuttleTV,
StreamIMDb and Flixer. All 25 returned player HTML in the preflight. VidFast returned HTTP
403 and MultiEmbed redirected to another domain, so neither entered the 25-route matrix.
They ran against eight titles across four categories: *Interstellar* and *Inception*
(films); *Breaking Bad* S1E1 and *Better Call Saul* S1E1 (series); *Attack on Titan* S1E1
and *Jujutsu Kaisen* S1E1 (anime series); and *Spirited Away* and *Princess Mononoke*
(anime films). A route had to start fast and sustain playback on both titles before it
earned a second cold run on both. The four groups produced 218 trials.

### Confirmed playback

These routes passed both titles on the first pass and repeated the result on the cold run.
Startup times are medians across all four trials in each category.

| Category | Qualified routes (median start) |
| --- | --- |
| Films | CineSrc 2.65 s · ShuttleTV 3.94 s · Vidora 4.38 s |
| Series | CineSrc 2.84 s · ShuttleTV 3.88 s |
| Anime series | CineSrc 3.60 s |
| Anime films | VidZee 2.15 s · CineSrc 4.01 s · Vidora 4.08 s |

CineSrc passed all four categories with 16 fast trials out of 16, so it is now offered for
every film and series instead of only Japanese animated films. ShuttleTV confirmed films
and series. Vidora confirmed films and anime films. VidZee confirmed anime films with the
fastest median of the run, but it stalled on the second title in films, series and anime
series (7 fast trials out of 10).

### Default order in the app

The picker ranks the applicable catalog routes for the selected track—35 for series, 34 for
films because AniKino is TV-only—and keeps the current leaders inline, with the rest under
**More servers**. The published default order starts with CineSrc, ShuttleTV, Vidora, VidZee,
VixSrc and VidLink. The first four are the routes above that reached confirmed advancing
playback. VixSrc and VidLink are the two longest-running defaults; both loaded a video element
in this run but did not advance from the hosted network, so they are listed as backups rather
than confirmed results. On-device playback health reorders routes per audio track, so a phone
can show a different order from this hosted run.

The sheet also splits choices into Sub and Dub columns, five leading routes each. Sub ranks the
full ladder for the original audio. Dub is strict: it lists only the servers with an evidenced
audio parameter—AniFlow, 1337Embed, AniKino (TV series only), Braflix, VidSrc.party and
MoviePire—so a dub request is never sent to a page that cannot switch tracks.

### On-device server lab

Settings → Server lab measures the same signal on the phone. A server counts only after
decoded frames and the playhead both advance, not when its page loads. A quick run checks the
servers currently ranked first for the target track (up to six); a full run checks every
applicable server, up to 35 one at a time with a 12-second limit per server. Dub runs test only
the audio-capable servers and skip single-track routes. Fast, slow, no-playback and unreachable
results update provider health for the target's audio track; category reports measure the
original track and are saved per category, changing the player's order for films, series, anime
series and anime films. The player sheet can launch the same check for the exact title and
audio track that is playing; those ad-hoc results update provider health without replacing the
saved category report.

These lab runs are local evidence, not a rerun of the hosted benchmark. Network path, device
codecs and provider region can all change the numbers.

### Other routes in the 25-route run

ShuttleTV came close in anime series (3.79 s on the first title, 5.15 s on the second) but
was slow on anime films. Vidora had one fast series title before a 5.22 s second title and
no playback on the second anime-series title. The remaining 21 routes either showed no
advancing playback, hit a bot check (EmbedHeaven, VidRift, Nontongo, PrimeSrc, Stellar),
or failed to load in the browser (2Embed.cc, EmbedWave). None met the confirmation bar, so
they remain available only under **More servers**.

## Previous benchmarks, 12 December 2026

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
`2Embed.skin` mirror failed all four local connection checks, and its apex and `www` host
returned `NXDOMAIN` from both Cloudflare and Google, so it was removed. `2Embed.cc` is a
separate existing fallback.

### Expanded search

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
disabled missed the cutoff on *Breaking Bad* at 5.18 s. CineSrc was limited to Japanese
animated films after that run; the 14 December run above superseded that restriction after
confirming films, series and anime series as well.
