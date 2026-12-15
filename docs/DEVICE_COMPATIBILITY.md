# Device compatibility: ZQ9109S-4G (Phase 0)

## Verified device facts
Read from the unit over SSH (Termux, no root, read-only commands), Dec 2026.

| Item | Value |
|---|---|
| Model / SoC | ZQ9109S-4G (`alps`, `k62v1_64_bsp`), MediaTek MT6765 (`ro.hardware` mt6762), ARM64 |
| Android | **Real Android 10 (SDK 29)**. `ro.build.version.release` is spoofed to "15"; build id `QQ2A.200501.001.B3` and kernel 4.9 point to Android 10; `/apex` holds only 6 API-29 modules (`runtime@1`, others `@290000000`) and every partition reports sdk 29 / vndk 29, so the "15" is a label only |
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
Decompiled from the unit's own `android.car.app.factorysetting` (menu "Boot Anim"):
- It lists `*.zip` files (non-empty, readable) from `/system/ziqi/bootanim` and `/data/ziqi/boot_anim`, plus the default `/data/local/bootanimation.zip` or `/system/media/bootanimation.zip`. On this unit `/system/ziqi/bootanim` does not exist and `/data/ziqi/boot_anim` is empty.
- A zip is accepted only if it has `desc.txt` stored uncompressed; `preview.png` (or `.jpg`) is the thumbnail. `bootanimation/bootanimation.zip` has both.
- Picking one copies it to `/data/system/bootanimation.zip`.
- **There is no import from USB in that menu.** Its only USB import is for the static boot logo (`ZQ_*_LOGO` files). Getting a zip into `/data/ziqi/boot_anim` needs the `system` user, which Termux and normal apps are not.

So the animation cannot be loaded from this repo alone on a stock, unrooted unit. Options: the vendor/seller supplies the zip through their update package, or a root/ADB route.
