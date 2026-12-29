# Stroboscope

**English** · [Deutsch](README.de.md)

<img src="docs/screenshot-en.png" width="240" alt="Screenshot of the app">

Android app (Android 5+, flashlight from Android 6) for measuring rotational speed, e.g. a PC fan with a white dot on one blade.
It flashes either the camera light or the screen. No permissions, no internet access, no ads, no third-party libraries.
English and German: the app follows the system language (German, otherwise English); you can also pick one at the bottom of the app.

**Install:** download the APK from [Releases](https://github.com/Kmaritime/stroboskop/releases) and open it on the phone.

> **Warning:** Flashing light can trigger seizures in people with photosensitive epilepsy. The fan looks as if it has stopped, but it is still spinning. Keep your fingers out.

## Measuring
1. Darken the room and hold the phone close to the fan.
2. Start high and lower the flash rate (slider, buttons, volume keys or "Sweep") until **exactly one** dot stands still. Tap "Save".
3. Keep lowering until the next image with exactly one dot. Tap "Save". The app shows the speed.

**Why two images?** A single dot stands still at speed, speed/2, speed/3 and so on, so one image is ambiguous. Two neighbouring
images determine the divisor (1200 and 800 → 2400 RPM). This also lets you measure speeds the light is too slow for.
The two images must directly follow each other. Divisors up to 7 are considered.

## Limits
- **Flashlight:** how fast it switches depends on the phone. The status line shows the actual rate and the jitter of the switching
  commands. The app cannot see delays in the LED driver itself.
- **Screen:** one flash lasts one frame (60 Hz: 16.7 ms, 120 Hz: 8.3 ms). At 1200 RPM the fan turns 60° in 8.3 ms, so the dot
  becomes an arc. Jitter-free only at frame rate / whole number. The app measures the real frame rate and suggests the nearest steady rate.
- **Tested on real hardware:** Fairphone 3+ only (flashlight up to 3000 flashes/min without dropouts, switching commands ±0.3–1.0 ms).
  Emulators: Android 5, 6, 10, 15 and 16. Reports from other phones are welcome.
- If the light stays dark with short flashes, increase the flash duration.

## Building
You need JDK 17 or 21 (`JAVA_HOME`) and Android SDK 35 (`ANDROID_HOME` or `local.properties`).

    ./gradlew testReleaseUnitTest assembleRelease

APK: `app/build/outputs/apk/release/app-release.apk`. Without your own key it is signed with your machine's debug key. For your own key,
point `STROBOSKOP_SIGNING` to a file containing `storeFile`, `storePassword` and `keyAlias`.

Code and comments are in German. Texts live in `res/values` (English) and `res/values-de` (German).

## License
Free software: GNU General Public License, version 3 or (at your option) any later version, see [LICENSE](LICENSE).
`SPDX-License-Identifier: GPL-3.0-or-later`. No warranty of any kind.
