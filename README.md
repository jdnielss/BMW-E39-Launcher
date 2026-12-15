# E39 Motorsport Launcher

A custom Android home launcher for a BMW E39 head unit (ZQ9109S-4G, 1024×600, landscape), styled after the BMW M instrument cluster. Offline, no backend, no root, no ADB, no firmware changes. Your OEM apps (radio, Bluetooth, reverse camera, phone) stay untouched.

> **Status: v0.8.1, not yet confirmed on the car.** The unit was inspected over SSH (see [docs/DEVICE_COMPATIBILITY.md](docs/DEVICE_COMPATIBILITY.md): it reports Android 15 but is really Android 10), but the app itself was tested on an Android emulator only. Whether the head unit accepts a replacement HOME app is the first thing to verify (see [Install](#install-on-the-head-unit)). Full plan in [docs/SPEC.md](docs/SPEC.md).

| Cluster | Menu | Boot animation |
|---|---|---|
| ![Cluster](docs/screenshots/cluster.png) | ![Menu](docs/screenshots/menu.png) | ![Boot](docs/screenshots/boot.png) |

## Features
- **Cluster home screen:** speedometer (0–300 km/h), tachometer (0–8, red from 7), clock, M-style glow. Missing data is shown as `--`, never invented.
- **GPS speed** from the device GPS (falls back to OBD speed when there is no fix).
- **Trip computer:** distance and driving time from GPS (stationary time and GPS drift are ignored), saved across restarts. Hold the TRIP line on the cluster to reset, or use Settings → Reset trip.
- **Media:** now playing, artwork and prev/play/next for the active media session (needs notification-listener access, granted by you in Android settings).
- **OBD-II (optional, read-only):** RPM, speed, coolant temperature and battery voltage from an ELM327 **Bluetooth classic** dongle. Only Mode 01 read queries are sent. WiFi dongles are not supported.
- **Menu (gear icon, top right):** 4 quick shortcuts (MAPS, PHONE, RADIO, CARPLAY; long-press to assign any app), app drawer with search and favorites, OBD, settings.
- **Diagnostics:** lists device info, home handlers and every installed package (vendor system apps and radio/Bluetooth/car keyword matches are grouped, with their exported activities). Saves to a text file so you can share it without ADB. Used to find the head unit's radio, Bluetooth and CarPlay apps.
- **Settings:** theme (Motorsport, OEM Amber, Monochrome), day/night/auto brightness, 24h clock, system wallpaper, startup animation, launcher recovery tools.
- **Boot animation:** M stripes + logo, once per app start, tap to skip, can be turned off. (This is an in-app animation, not the system boot logo.)

## Download
Get the latest APK from the [Releases page](../../releases). It is a **debug-signed** build intended for sideloading. Each release has a `.sha256` file to verify the download.

Debug APKs from different releases are signed with different keys, so Android will not update one over another: **uninstall the old version before installing a new one** (this resets your shortcuts and settings).

## Install on the head unit
Do this parked, ignition on, handbrake set.

1. Copy the APK to a USB stick, open it from the unit's file manager, allow installs from that app.
2. Open **E39 Launcher** from the app list. **Do not set it as default yet.**
3. Gear icon → **Settings**. Check that the **Open <your OEM launcher>** button exists and works. If not, stop here.
4. Tap **Choose default launcher** and pick E39 Launcher.
5. Run the checklist in [docs/DEVICE_COMPATIBILITY.md](docs/DEVICE_COMPATIBILITY.md): Home button, reboot, ignition sleep/wake, reverse camera, incoming call, OEM radio/Bluetooth.

### Rollback
Settings → **Choose default launcher** → pick the OEM launcher, or Settings → **App info / uninstall**. If the Home button is stuck on a launcher you can't use, uninstall it from the unit's own Android settings.

### OBD-II
1. Plug the ELM327 Bluetooth dongle into the car's OBD port, ignition on.
2. Pair it in Android Bluetooth settings.
3. Menu → **OBD** → tap **Adapter** until your dongle's name shows. Status should reach "Connected".

Some dongles and ECUs don't answer every query (battery voltage is a common miss); unsupported values simply stay `--`.

## Boot animation for the head unit
The launcher can't change the system boot animation (that needs firmware access). If your unit has a boot animation setting, you can load the M animation there:

- **MP4 (1024×600, 30 fps, 2.5 s, H.264, no audio):** [bootanimation/e39-boot.mp4](https://github.com/jdnielss/BMW-E39-Launcher/raw/main/bootanimation/e39-boot.mp4)
- **Android `bootanimation.zip` (1024×600, 30 fps):** [bootanimation/bootanimation.zip](https://github.com/jdnielss/BMW-E39-Launcher/raw/main/bootanimation/bootanimation.zip). Keep the file name; copy it to the root of a USB stick if the setting loads from USB.
- Need PNG frames or another resolution? Run [`tools/make_bootanimation.py`](tools/make_bootanimation.py) (`pip install pillow`, then `python3 tools/make_bootanimation.py --size 1024x600 --out bootanimation.zip`).

Not yet tested on a real unit; which format the setting accepts depends on the head unit.

## Build from source
Requires JDK 17+ and the Android SDK (platform 36).

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

Pushing a tag like `v0.6.1` makes GitHub Actions build the APK and attach it to a release (`.github/workflows/build.yml`).

## Stack
Kotlin, Jetpack Compose (Material 3), DataStore, Android `LocationManager`, `MediaSession`, Bluetooth RFCOMM (ELM327). Single module, `minSdk 26`, `targetSdk 35`. Hilt, Navigation Compose and Room from the spec are intentionally not used yet.

## Not done / known limits
- Not verified on the real head unit: default HOME replacement, physical Home button, sleep/wake, GPS and Bluetooth access, OBD with a real dongle.
- System boot logo, radio, DSP, steering-wheel and CAN integration need vendor APIs and are out of scope (SPEC §4, R&D items).
- Play position/duration in the media panel and fuel level: not implemented.

## License
The source code is released under the [MIT License](LICENSE). Use it at your own risk: this software replaces your car's home screen and talks to the OBD port.

## Trademarks
BMW and the BMW M logo are trademarks of BMW AG. This is an unofficial hobby project, not affiliated with or endorsed by BMW. The MIT license covers the code only, not the BMW name or the M-style artwork; those stay with their owners and are used here for personal use on the author's own car.
