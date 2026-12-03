# TXSpot

Free and open-source fake location app for Android — pick a point on the map and your phone reports it.

- Pick a point on the map, tap Start, and the phone reports that point through the system location channel.
- Bilingual (Simplified Chinese / English), Material 3, OpenStreetMap — no key, no account.
- No ads, no tracking, no account. Favorites, history, one-tap switching and common-city chips are in. Timers, route simulation and auto-resume on boot are on the way.

## What it cannot do

Be honest about the limits, because they are system limits, not bugs:

- Android marks a mocked location as mocked. Apps that check the flag — WeChat, Gaode, banks, games — can tell it is simulated. No app can hide that without root.
- Mock location is one point for the whole phone. It cannot give one app one point and another app a different one without root.
- It only changes GPS, not IP. If the GPS point and the IP exit city disagree, that mismatch can give it away.

## Setup

1. Turn on Developer options, then open Settings → System → Developer options → Select mock location app → TXSpot.
2. Open TXSpot, long-press the map to pick a point, tap Start.

## License

GPLv3 — see [LICENSE](LICENSE).
