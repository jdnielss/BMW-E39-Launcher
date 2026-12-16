# E39 Motorsport Launcher

A custom Android home launcher for a BMW E39 head unit (ZQ9109S-4G, 1024×600, landscape), styled after the BMW M instrument cluster. Offline, no backend, no root, no ADB, no firmware changes. Your OEM apps (radio, Bluetooth, reverse camera, phone) stay untouched.

> **Status: v0.10.1, not yet fully confirmed on the car.** The unit was inspected over SSH (see [docs/DEVICE_COMPATIBILITY.md](docs/DEVICE_COMPATIBILITY.md): it reports Android 15 but is really Android 10), but the app itself was tested on an Android emulator only. Whether the head unit accepts a replacement HOME app is the first thing to verify (see [Install](#install-on-the-head-unit)). Full plan in [docs/SPEC.md](docs/SPEC.md).

| Cluster | Car info |
|---|---|
| ![Cluster](docs/screenshots/cluster.png) | ![Car info](docs/screenshots/car-info.png) |

| Apps | Menu | Boot animation |
|---|---|---|
| ![Apps](docs/screenshots/apps.png) | ![Menu](docs/screenshots/menu.png) | ![Boot](docs/screenshots/boot.png) |

Screenshots are from an Android emulator at 1024×600; the car info page shows `--` because there is no OBD data there.

## Features
Swipe horizontally between pages: **Menu** (swipe right from the cluster) · **Cluster** (home) · **Car info** · **Apps**. The Home button returns to the cluster.

- **Cluster:** speedometer (0–300 km/h), tachometer (0–8, red from 7; the tach arc flashes in the red zone), clock, M-style glow. Self-test needle sweep on launch. Missing data is shown as `--`, never invented.
- **Speed and trip:** GPS speed (OBD speed when there is no fix). A foreground service keeps counting distance while another app (maps, video) is in front. If GPS has no fix for 3 s (tunnel, garage) and OBD is connected, OBD speed is integrated instead. Hold the TRIP line to reset.
- **Car info page:** odometer (estimate: the value you enter in Settings plus GPS distance), trip, fuel, coolant, oil temperature, battery, **oil service** (5000 km interval; mark the change in Settings), average and maximum speed.
- **Alerts:** coolant above 105 °C or battery below 11.8 V turns the value red and blinks.
- **Apps page:** CarPlay-style grid, 5×2 per page, favorites first.
- **Menu:** 4 shortcuts (MAPS, PHONE, RADIO, CARPLAY; long-press to assign any app), app drawer with search and favorites, OBD, Diagnostics, Settings.
- **OBD-II (optional, read-only):** RPM, speed, coolant, battery voltage, and fuel level / oil temperature when the car answers, from an ELM327 **Bluetooth classic** dongle. Only Mode 01 read queries are sent. WiFi dongles are not supported.
- **Themes:** Motorsport, OEM Amber, Monochrome. Brightness modes: **Auto** (sunrise/sunset at the last GPS position, 06:00–18:00 until the first fix), **System** (follows Android's day/night flag, which some head units drive from the headlights), Day, Night.
- **Full screen:** system bars hidden (switchable).
- **Diagnostics:** device info, home handlers and installed packages; saves a text file you can share without ADB.
- **Settings:** theme, brightness, 24h clock, wallpaper, startup animation and sound, full screen, odometer and oil service, launcher recovery tools, About.
- **Boot animation:** M stripes + logo with a short original chime, once per app start, tap to skip. Animation and sound can be turned off separately (the sound plays on the system sound stream and does not pause the radio). (In-app animation, not the system boot logo.)

## Download
Get the latest APK from the [Releases page](../../releases). It is a debug build intended for sideloading, signed with a **stable key** since v0.10.0 (certificate SHA-256 `EDF0CA90…B004`). Each release has a `.sha256` file to verify the download.

From v0.10.0 on, a new release installs over the previous one and keeps your settings. Releases before v0.10.0 used a different key: **uninstall those first** (this resets shortcuts, odometer and trip).

## Install on the head unit
Do this parked, ignition on, handbrake set.

1. Copy the APK to a USB stick, open it from the unit's file manager, allow installs from that app.
2. Open **E39 Launcher** from the app list. **Do not set it as default yet.**
3. Swipe right from the cluster → **Settings**. Check that the **Open <your OEM launcher>** button exists and works. If not, stop here.
4. Tap **Choose default launcher** and pick E39 Launcher.
5. Run the checklist in [docs/DEVICE_COMPATIBILITY.md](docs/DEVICE_COMPATIBILITY.md): Home button, reboot, ignition sleep/wake, reverse camera, incoming call, OEM radio/Bluetooth.

### Rollback
Settings → **Choose default launcher** → pick the OEM launcher, or Settings → **App info / uninstall**. If the Home button is stuck on a launcher you can't use, uninstall it from the unit's own Android settings.

### OBD-II
1. Plug the ELM327 Bluetooth dongle into the car's OBD port, ignition on.
2. Pair it in Android Bluetooth settings.
3. Swipe right to the Menu → **OBD** → tap **Adapter** until your dongle's name shows. Status should reach "Connected".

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

Pushing a tag like `v0.10.1` makes GitHub Actions build the APK and attach it to a release (`.github/workflows/build.yml`).

**Signing:** builds use the key in `~/.e39-launcher/keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) or the `E39_KEYSTORE_FILE`, `E39_KEYSTORE_PASSWORD`, `E39_KEY_ALIAS`, `E39_KEY_PASSWORD` environment variables; CI reads the repo secrets `E39_KEYSTORE_B64` and `E39_KEYSTORE_PASSWORD`. Without a key the default debug key is used. Keep a backup of the keystore: if it is lost, every user has to uninstall before updating. Never commit it.

## Stack
Kotlin, Jetpack Compose (Material 3), DataStore, Android `LocationManager` (foreground service), Bluetooth RFCOMM (ELM327). Single module, `minSdk 26`, `targetSdk 35`. Hilt, Navigation Compose and Room from the spec are intentionally not used yet.

## Not done / known limits
- Not verified on the real head unit: default HOME replacement, physical Home button, sleep/wake, GPS and Bluetooth access, OBD with a real dongle.
- System boot logo, radio, DSP, steering-wheel and CAN integration need vendor APIs and are out of scope (SPEC §4, R&D items).
- Fuel level and oil temperature depend on the car answering those OBD queries; the E39 (K-line) often does not, so they show `--`.
- The odometer is an estimate from a value you type plus GPS distance; OBD has no standard odometer.
- Service reminder covers oil only.
- No now-playing panel: it was removed because the head unit did not expose media sessions to the launcher.

## License
The source code is released under the [MIT License](LICENSE). Use it at your own risk: this software replaces your car's home screen and talks to the OBD port.

## Trademarks
BMW and the BMW M logo are trademarks of BMW AG. This is an unofficial hobby project, not affiliated with or endorsed by BMW. The MIT license covers the code only, not the BMW name or the M-style artwork; those stay with their owners and are used here for personal use on the author's own car.
