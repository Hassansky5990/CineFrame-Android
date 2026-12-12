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

VidSrc.sh, VidCore, VidRock and the other tested Viduki engines did not qualify. No new
servers were added. The old `2Embed.skin` mirror failed all four local connection checks,
and its apex and `www` host returned `NXDOMAIN` from both Cloudflare and Google, so it
was removed. `2Embed.cc` is a separate existing fallback.

These browser runs are a snapshot from a hosted network, not a guarantee on Android or
on a particular ISP. CineFrame uses playback observed on the device when choosing among
its existing sources.
