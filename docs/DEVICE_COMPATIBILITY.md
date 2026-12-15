# Device compatibility: ZQ9109S-4G (Phase 0)

## Verified device facts
Read from the unit over SSH (Termux, no root, read-only commands), Dec 2026.

| Item | Value |
|---|---|
| Model / SoC | ZQ9109S-4G (`alps`, `k62v1_64_bsp`), MediaTek MT6765 (`ro.hardware` mt6762), ARM64 |
| Android | **Real Android 10 (SDK 29)**. `ro.build.version.release` is spoofed to "15"; build id `QQ2A.200501.001.B3` and kernel 4.9 confirm Android 10 |
| Build | `user`, `release-keys`, not debuggable, not rooted |
| ABIs | arm64-v8a, armeabi-v7a, armeabi |
| Display | 1024×600 at 160 dpi (matches the launcher design) |
| Vendor | ZIQI. CAN `BMW-RZ-01-0002-N12`, MCU `NG031A48-mtk_C01`, DSP `ArmDsp`; vendor apps are `android.car.app.*` |
| Home handlers | OEM launcher `com.example.launcherPlugin/.Launcher`, this app, Android's `FallbackHome` |

Consequences for this app: Android 10 uses the install-time `BLUETOOTH` permission (the Android 12+ `BLUETOOTH_CONNECT` prompt never appears), `QUERY_ALL_PACKAGES` is not needed to list apps, and the diagnostics file goes to Downloads through MediaStore.

### Vendor apps the launcher uses by default
| Slot | Package (launchable) |
|---|---|
| PHONE | `android.car.app.bt` (`BtMain`) |
| RADIO | `android.car.app.radio` (`RadioMain`) |
| CARPLAY | `com.zjinnova.zlink` (`CarPlayActivity`; also Android Auto and mirror activities) |

Other vendor apps present: `android.car.app.canbus`, `dspsetting.akm`, `factorysetting`, `avm360`, `video` (reverse/AUX views), `floatball`, `driving_zq`, `gps`, `media`, `mp4`, `carfilemanager`. Slots can be reassigned by long-press.

### Boot animation
There is no `bootanimation.zip` under `/system`, `/vendor`, `/product` or `/oem`. The vendor keeps empty, `system`-owned folders at `/data/ziqi/boot_anim` and `/data/ziqi/boot_logo` and the factory-settings app is the one that fills them, so loading the animation through the unit's own setting (USB) is the supported route. A normal app cannot write there.

Run parked, ignition on, handbrake set.

## Install
1. Before installing, note the current launcher and check that Android settings opens.
2. Copy `app-debug.apk` to a USB stick, open it in the unit's file manager, allow installs from that app.
3. Open "E39 Launcher" from the app list. Do **not** set it as default yet.
4. Check that an "Open <OEM launcher>" button is listed and works. If not, stop here.

## Checklist
| Test | Result |
|---|---|
| APK installs | |
| SDK / ABI / fingerprint (photograph the screen) | |
| Display size and dpi | |
| "Choose default launcher" opens a picker | |
| "Default HOME: YES" after selecting | |
| Physical Home button returns to E39 Launcher | |
| Survives reboot | |
| Survives ignition sleep/wake | |
| Reverse gear still shows OEM camera | |
| Incoming call still handled by OEM phone | |
| OEM radio and Bluetooth still work | |
| Rollback to OEM launcher confirmed | |

## Rollback
- "Choose default launcher" → pick the OEM launcher, or
- "App info / uninstall" → Uninstall.

## Diagnostics (v0.7.0, helps with radio / Bluetooth / CarPlay)
1. Gear icon → **Diagnostics**, wait until the list appears, tap **Save to file**.
2. The file is `e39-diagnostics.txt` in the Downloads folder (Android 10+) or `Android/data/com.ordelan.e39launcher/files/`. Copy it to a USB stick.
3. Share the file (or photos of the first screens). It contains installed package names, nothing personal.

## Gate
If default HOME cannot be set, decide whether manual-launch mode is acceptable before building the full UI (SPEC §12).

Debug APKs are signed with the build machine's debug key. Uninstall before installing a release-signed build.

## OBD-II (v0.4.0, optional, read-only)
Needs an ELM327 **Bluetooth classic** dongle (WiFi dongles are not supported). The launcher only sends Mode 01 read queries.
1. Plug the dongle into the OBD port, ignition on.
2. Pair it in Android Bluetooth settings (PIN usually `1234` or `0000`).
3. In E39 Launcher: gear icon → OBD → "Adapter", tap until your dongle's name shows (Android 12+ asks for Bluetooth permission first).
4. "OBD status" should reach "Connected"; RPM, coolant and battery then appear on the dashboard.

| Test | Result |
|---|---|
| Dongle lists under "OBD adapter" | |
| Status reaches Connected | |
| RPM gauge follows engine | |
| Coolant / battery show values (or `--`) | |
| Car and OEM units behave normally with dongle connected | |
