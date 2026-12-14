<div align="center">
<h1>Crux Auto</h1>
<b>Free, ad-free, open-source Android Auto companion with offline maps, live OBD-II cockpit gauges, pure-Java 3D ADAS vision, along-route weather, and a multi-faith driving &amp; audio companion.</b>
<br><br>
<a href="https://github.com/nothanks91/Crux-Auto/releases"><img src="https://img.shields.io/github/v/release/nothanks91/Crux-Auto?color=FE3211&label=release" alt="Release"></a>
<img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white" alt="Android 8.0+">
<a href="LICENSE"><img src="https://img.shields.io/github/license/nothanks91/Crux-Auto?label=license" alt="GPL-3.0"></a>
<a href="https://nothanks91.github.io/Crux-Auto/"><img src="https://img.shields.io/badge/Website_%26_Simulator-FE3211?style=flat-square" alt="Website & Simulator"></a>
</div>

---

**Crux Auto** (`com.crux.auto`) brings the battle-tested pure-Java engines of [**Crux**](https://github.com/nothanks91/Crux) into a modern hybrid **Java `:core` + Kotlin `:app`** Android Auto experience built with `androidx.car.app` (`1.7.0`), AndroidX Media3 (`1.6.1`), and Material 3 Jetpack Compose.

## Features

- **Offline Maps & Turn-by-Turn Navigation**
  - Download country `.map` files in-app from Mapsforge for offline tile rendering and offline corridor A\* routing, or use online OSRM + cached OpenStreetMap tiles.
  - Live turn-by-turn `NavigationTemplate`, instrument cluster turn updates via `NavigationManager`, speed limits, speed camera / rail crossing / bump / toll alerts (`RoadInfo`), and TTS guidance.
- **OBD-II Telemetry & Diagnostics**
  - Connect to ELM327 adapters over **Bluetooth SPP**, **Wi-Fi TCP**, **USB Serial**, or **Demo Car** mode.
  - **Power Build:** Renders a live Canvas cockpit cluster (RPM tachometer, digital speed, coolant temp, battery voltage, engine load) directly on the Android Auto `Surface`.
  - Fuses OEM car data via `CarHardwareManager` (when supported), runs pre-drive battery/health checks, and decodes stored/pending DTC fault codes offline (with optional BYOK AI explanation).
- **Pure-Java ADAS Vision (`power` flavor)**
  - Drives a 30 FPS 3D perspective road view on Android Auto’s `Surface` from **Demo Simulation** or the phone’s **Camera2** feed.
  - Forward Collision Warning (FCW), speed-gated Lane Departure (LDW `>= 45 km/h`), Pedestrian corridor alerts, and Lead-Vehicle Departure (LVDA) chimes.
- **Multi-Faith Companion & Coolwalk Split-Screen Radio**
  - Supports **Islam**, **Christianity**, **Judaism**, **Hinduism**, and **Sikhism** (off by default): offline astronomical schedules, Qibla/Mizrach bearing, route-aware prayer window alerts, TTS travel prayers, nearest place-of-worship routing, and a standalone **Media3 `MediaLibraryService`** radio player that works in Coolwalk split-screen alongside any navigation app.
- **Along-Route Weather, Trip Eco Logger & Parked Car**
  - Open-Meteo current & 3-point along-route weather advisories, automatic trip logging (distance, duration, harsh events, 0–100 eco score) with 1-tap CSV export, and automatic parked-car GPS pin + meter timer when Android Auto disconnects.

## Flavors: Power vs Play

| Flavor | Package ID | Purpose |
|---|---|---|
| **`power`** | `com.crux.auto` | GitHub / sideload power-user edition. Unlocks live Canvas OBD-II gauges & 3D ADAS road view on Android Auto `Surface` and accepts all AA hosts/DHU. |
| **`play`** | `com.crux.auto.play` | Store-ready template-compliant edition using standard `PaneTemplate` / `ListTemplate` and Play host allowlist validation. |

## Installing on Android Auto

> **Important (Android Auto `CarAppService` restriction):** Google blocks manually sideloaded Navigation/Template (`CarAppService`) APKs on real cars even when *Unknown sources* is enabled in AA Developer Settings.
> - **For a real car (recommended):** Upload `CruxAuto-power-<version>.aab` (or `CruxAuto-play-<version>.aab`) from [GitHub Releases](https://github.com/nothanks91/Crux-Auto/releases) to **Google Play Console → Internal Testing** (no Google review required, live in minutes) and install onto your phone via Play Store.
> - **For PC testing without a car:** Run Google's **Desktop Head Unit (DHU)** over USB (`adb forward tcp:5277 tcp:5277`) with **Unknown sources** enabled in AA Developer settings.

## Building Locally

```bash
./gradlew :core:testDebugUnitTest :app:testPowerDebugUnitTest
./gradlew assemblePowerDebug assemblePlayDebug
```

## License

Licensed under [**GNU GPL v3.0**](LICENSE).
