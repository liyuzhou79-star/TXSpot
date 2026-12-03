# TXSpot

Free and open-source fake location app for Android — pick a point on the map and your phone reports it.

- Pick a point on the map, tap Start, and the phone reports that point through the system location channel.
- Bilingual (Simplified Chinese / English), Material 3, OpenStreetMap — no key, no account.
- No ads, no tracking, no account.

## What you can do

- **Mock a point**: long-press the map or type coordinates, tap Start. The feed keeps running in the background, on the lock screen, and after the app is swiped away.
- **Favorites, history and common cities**: save a place, tap it again to switch in one tap; ten common-city chips on the map.
- **Timers**: start or stop mocking at a set time, daily or once; stop automatically after a set number of minutes.
- **Routes**: tap up to 10 stops on the map and walk them at walking, cycling or driving speed, stopping or looping at the end.
- **Multi-mark disguise**: mark up to 100 points and feed them in order, with smooth walking or direct jumps, random GPS drift, per-stop dwell time and speed wobble — so the feed looks less mechanical.
- **Templates**: save a whole set of marks plus its disguise settings under a name, and switch to it in one tap.
- **Stays alive**: the feed survives the app being killed and resumes automatically after a reboot (you can switch that off in Settings).

## What it cannot do

Be honest about the limits, because they are system limits, not bugs:

- Android marks a mocked location as mocked. Apps that check the flag — WeChat, Gaode, banks, games — can tell it is simulated. No app can hide that without root.
- Mock location is one point for the whole phone. It cannot give one app one point and another app a different one without root.
- It only changes GPS, not IP. If the GPS point and the IP exit city disagree, that mismatch can give it away.

## Setup

1. Turn on Developer options, then open Settings → System → Developer options → Select mock location app → TXSpot.
2. Open TXSpot, long-press the map to pick a point, tap Start.

## Download

Get the APK from the [Releases page](https://github.com/liyuzhou79-star/TXSpot/releases). The app is about 2.7 MB.

## License

GPLv3 — see [LICENSE](LICENSE).
