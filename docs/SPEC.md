# E39 Motorsport Launcher
## Technical Specification & Development Plan

Version: 0.1.0 (Draft) | Repository proposal: `ordelan/e39-launcher`

## 1. Product overview
Custom native Android automotive launcher for BMW E39, combining OEM+ classic BMW styling with modern infotainment. Offline-first, lightweight, no backend, root, ADB or firmware modification required for core features. Preserve OEM applications and services.

## 2. Target hardware
| Parameter | Specification |
|---|---|
| Device | ZQ9109S-4G |
| SoC | MediaTek MT6765 |
| CPU | Octa-core Cortex-A53 |
| Architecture | ARM64 (verify runtime ABI) |
| RAM / storage | 4 GB / 64 GB reported |
| Display | 1024 × 600 |
| MCU | NG031A48-mtk_C01 |
| CAN Bus | BMW-RZ-01-0002-N12 |
| DSP | ArmDsp |
| Android | Reported 15; SDK unverified |
| Root | Unavailable via Termux |
| ADB | Apparently inactive |
| APK sideload | Confirmed |
| Default HOME replacement | Unverified; release gate |

## 3. Design system
- Landscape, 128:75 design canvas; responsive dp-based layout.
- Background `#101010`, surface `#202020`, amber `#E39A51`, primary text `#EEEEEE`.
- Roboto / DIN-inspired typography; minimum 48 dp touch targets, 4–8 dp corners.
- Default OEM Amber; optional Motorsport and Monochrome themes.
- Minimal 150–250 ms animations; large controls, minimal driving distraction.

```text
┌─────────────────────────────────────────────────────────┐
│ M  E39 MOTORSPORT                              12:30 PM │
├───────────────────────────┬─────────────────────────────┤
│ GPS SPEED                 │ NOW PLAYING                 │
│           --              │ Artwork / Title / Artist    │
│          km/h             │ Previous / Play / Next      │
├───────────────────────────┴─────────────────────────────┤
│ MAPS   PHONE   RADIO   CARPLAY   APPS   SETTINGS         │
└─────────────────────────────────────────────────────────┘
```

## 4. Functional requirements
P0 = MVP; P1 = stable release; P2 = enhancement; R&D = vendor-dependent.

| ID | Feature | Priority |
|---|---|---|
| FR-001 | Register Android HOME launcher | P0 |
| FR-002 | Landscape dashboard | P0 |
| FR-003 | Installed application drawer | P0 |
| FR-004 | Application shortcuts | P0 |
| FR-005 | Clock and date | P0 |
| FR-006 | Launcher settings | P0 |
| FR-007 | Persistent preferences | P0 |
| FR-008 | GPS speedometer | P1 |
| FR-009 | Media playback controls | P1 |
| FR-010 | Album artwork and metadata | P1 |
| FR-011 | Navigation app selector | P1 |
| FR-012 | Custom shortcut assignment | P1 |
| FR-013 | Day/night mode | P1 |
| FR-014 | Theme management | P2 |
| FR-015 | Wallpaper | P2 |
| FR-016 | In-app startup animation | P2 |
| FR-017 | Trip distance and duration | P2 |
| FR-018 | Read-only OBD-II telemetry | P2 |
| FR-019 | Native radio | R&D |
| FR-020 | Native Bluetooth | R&D |
| FR-021 | CarPlay / Android Auto | R&D |
| FR-022 | Steering wheel controls | R&D |
| FR-023 | CAN Bus telemetry | R&D |
| FR-024 | DSP control | R&D |
| FR-025 | System boot logo / animation | R&D |

## 5. Screens
| Screen | Requirements |
|---|---|
| Dashboard | Clock, status, shortcuts, GPS speed and media when available |
| App drawer | Installed launchable apps, search, favorites |
| Multimedia | Artwork, track metadata, playback and source selection |
| Settings | Appearance, shortcuts, permissions, diagnostics, OEM launcher recovery |

## 6. Technology stack
Kotlin, Jetpack Compose, custom Material 3 design system, MVVM, Repository Pattern, StateFlow, Coroutines, Hilt, DataStore, Navigation Compose, Android LocationManager, MediaSession, PackageManager. Room only if needed. Gradle Kotlin DSL and Version Catalog. JUnit, MockK, Compose UI Test, Detekt, Ktlint, GitHub Actions, signed APK.

```kotlin
android {
    namespace = "com.ordelan.e39launcher"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.ordelan.e39launcher"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
}
```
SDK choices are provisional pending actual device API level and dependency compatibility.

## 7. Architecture
Single Gradle application module initially, organized as a modular monolith. Separate vendor adapters from core features.

```mermaid
flowchart TD
    UI[Compose UI] --> VM[ViewModel / StateFlow]
    VM --> D[Domain / Use Cases]
    D --> R[Repositories / Platform Managers]
    R --> A[Android APIs]
    R --> L[Local Storage]
    R --> E[External Apps]
    R --> V[Optional Vendor Adapter]
```

```text
e39-launcher/
├── .github/workflows/{ci,release}.yml
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── java/com/ordelan/e39launcher/
│   │   ├── MainActivity.kt
│   │   ├── LauncherApplication.kt
│   │   ├── core/{common,designsystem,permissions,platform}/
│   │   ├── data/{repository,local}/
│   │   ├── domain/{model,usecase}/
│   │   ├── feature/{dashboard,appdrawer,multimedia,navigation,speedometer,settings}/
│   │   ├── integration/{media,location,obd,vendor}/
│   │   └── di/
│   └── res/
├── app/src/{test,androidTest}/
├── docs/{SPEC,ARCHITECTURE,ROADMAP,DEVICE_COMPATIBILITY}.md
├── docs/adr/
├── gradle/libs.versions.toml
├── README.md
├── CHANGELOG.md
├── CONTRIBUTING.md
└── settings.gradle.kts
```

### HOME registration
```xml
<activity android:name=".MainActivity" android:exported="true"
    android:screenOrientation="landscape">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.HOME" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
</activity>
```

## 8. Core models
```kotlin
data class DashboardState(
    val speedKmh: Float? = null,
    val currentTime: String = "",
    val media: MediaState? = null,
    val shortcuts: List<AppShortcut> = emptyList(),
    val theme: LauncherTheme = LauncherTheme.OEM_AMBER,
    val isGpsAvailable: Boolean = false
)
data class MediaState(val title: String, val artist: String,
    val artworkUri: String?, val isPlaying: Boolean,
    val durationMs: Long, val positionMs: Long)
data class AppShortcut(val id: String, val label: String,
    val packageName: String, val activityName: String? = null, val position: Int)
enum class LauncherTheme { OEM_AMBER, MOTORSPORT, MONOCHROME }
```

## 9. Vehicle integration
```kotlin
interface VehicleAdapter {
    val capabilities: Set<VehicleCapability>
    fun observeTelemetry(): Flow<VehicleTelemetry>
    suspend fun connect()
    suspend fun disconnect()
}
enum class VehicleCapability {
    SPEED, RPM, COOLANT_TEMPERATURE, FUEL_LEVEL, BATTERY_VOLTAGE, STEERING_CONTROLS
}
data class VehicleTelemetry(val speedKmh: Float? = null,
    val rpm: Int? = null, val coolantTemperature: Float? = null,
    val batteryVoltage: Float? = null)
```
Adapters: NoOp (default), Mock (testing), OBD (optional), Zq9109 (only after API discovery). Display unavailable telemetry as `--`, never fabricated values. Preserve OEM services; no vehicle control commands in MVP.

## 10. Permissions
| Permission/access | Purpose |
|---|---|
| ACCESS_FINE_LOCATION / ACCESS_COARSE_LOCATION | GPS speed |
| BLUETOOTH_CONNECT / BLUETOOTH_SCAN | Optional OBD-II on Android 12+ |
| Notification listener access | Active media sessions with user consent |
| Package visibility queries | Discover launchable apps |

Request permissions only when needed. Core MVP requires no internet, accessibility service or privileged system access.

## 11. Non-functional requirements
| Metric | Target |
|---|---|
| Cold start | ≤ 2 s |
| Warm start | ≤ 500 ms |
| Idle memory | ≤ 150 MB |
| APK size | ≤ 25 MB |
| UI frame rate | 60 FPS |
| Offline core functionality | 100% |

Targets are not measured benchmarks. Use lifecycle-aware processing, stop GPS when unnecessary, recover after ignition sleep/wake, and preserve OEM reverse camera behavior.

## 12. Development plan
Estimated 8 weeks part-time, 6–10 hours/week. Vendor research is not a dependency for MVP.

### Phase 0 — Compatibility PoC (Week 1)
- [ ] Verify Android SDK and build fingerprint.
- [ ] Build minimal HOME launcher APK and sideload.
- [ ] Test default HOME selection and physical Home button.
- [ ] Test ignition sleep/wake and reboot.
- [ ] Verify OEM reverse camera while parked.
- [ ] Confirm rollback to OEM launcher.

**Gate:** If default HOME replacement fails, decide whether manual-launch mode is acceptable before investing in full UI.

### Phase 1 — Foundation (Weeks 1–2)
- [ ] Initialize Kotlin/Compose project and Gradle.
- [ ] Implement BMW design system.
- [ ] Configure CI and permission handling.

### Phase 2 — MVP (Weeks 2–3)
- [ ] Dashboard, app drawer and application shortcuts.
- [ ] Clock/date and launcher settings.
- [ ] DataStore preferences.

### Phase 3 — Smart dashboard (Weeks 4–5)
- [ ] GPS speedometer.
- [ ] MediaSession metadata and playback controls.
- [ ] Navigation selector.
- [ ] Handle missing GPS and media data.

### Phase 4 — Customization (Weeks 5–6)
- [ ] Theme selector and day/night mode.
- [ ] Shortcut editor and wallpaper preferences.
- [ ] In-app startup animation.

### Phase 5 — Integration R&D (Weeks 6–8)
- [ ] Identify vendor packages and exported activities.
- [ ] Investigate radio, Bluetooth and CarPlay.
- [ ] Evaluate read-only OBD-II integration.
- [ ] Document vendor compatibility.

### Phase 6 — Release (Weeks 7–8)
- [ ] Unit and UI tests.
- [ ] Benchmark startup and memory.
- [ ] Physical device testing.
- [ ] Signed APK release.
- [ ] Installation and rollback documentation.

## 13. CI/CD and releases
Push → GitHub Actions lint/static analysis/unit tests → debug APK → physical USB sideload testing → release tag → signed APK and SHA-256 checksum in GitHub Releases.

```bash
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```
Keep signing key outside repository and use consistent signing for upgrades.

| Version | Scope |
|---|---|
| v0.0.1 | HOME compatibility PoC |
| v0.1.0 | Dashboard MVP |
| v0.2.0 | GPS and multimedia |
| v0.3.0 | Themes and customization |
| v0.4.0 | Optional vehicle integration |
| v1.0.0 | Stable daily-use release |

## 14. Acceptance tests
| Test | Expected result |
|---|---|
| APK installation | Successful |
| Home button | Custom launcher if selected and supported |
| Launch app / return | App opens; dashboard state restored |
| Reboot | Default launcher and preferences retained |
| Ignition sleep/wake | No crash |
| GPS unavailable | Speed displays `--` |
| Media unavailable | Empty state |
| Permission denied | Core functionality remains usable |
| Reverse gear | OEM camera remains functional |
| Incoming call | OEM phone remains functional |
| Offline | Dashboard and shortcuts work |
| Uninstall / rollback | OEM launcher accessible |

## 15. Risks
| Risk | Severity | Mitigation |
|---|---|---|
| Default HOME blocked | High | Compatibility PoC first |
| Physical Home hardcoded | High | Physical test before full development |
| Radio private APIs | High | Launch OEM app |
| CAN protocol unavailable | High | Optional OBD adapter |
| Reverse camera interference | Critical | Preserve OEM services; parked testing |
| Android version spoofing | Medium | Verify SDK/runtime |
| No ADB | Medium | Sideload and in-app diagnostic export |
| Background process killed | Medium | Lifecycle-aware recovery |
| Firmware brick | Critical | No firmware modification in MVP |

## 16. Definition of done
- [ ] APK installs and dashboard fits actual display.
- [ ] HOME selection works if supported; otherwise manual mode explicitly accepted.
- [ ] App drawer and shortcuts work.
- [ ] Preferences persist after reboot.
- [ ] No root or ADB dependency.
- [ ] OEM radio, Bluetooth, camera and applications remain functional.
- [ ] Installation, uninstall and rollback documented.

## 17. Out of scope
Backend, authentication, cloud database, Kubernetes, custom ROM, root automation, embedded navigation engine and custom CarPlay protocol. Use existing Maps/Waze and OEM applications.

## 18. Open decisions and blockers
- Actual Android SDK, ABI and build fingerprint remain to be verified.
- Default HOME replacement and physical button behavior are unverified.
- Vendor radio, DSP, CAN Bus and CarPlay APIs are unknown.
- Repository name, package namespace, SDK targets, design and schedule are proposed decisions, not confirmed requirements.
- No APK has been built or tested yet. Prioritize v0.0.1 compatibility PoC before full development.
