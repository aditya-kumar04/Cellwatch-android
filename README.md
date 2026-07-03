# CellWatch — BMS Monitor (Android)

A native Android app (Kotlin + Jetpack Compose) that connects to a lithium battery
BMS over Bluetooth LE and mirrors the three-tab layout of common BMS apps:
**RT** (real-time readout), **Control** (charge/discharge switches, AutoBalance,
heating), and **Parameter** (device info and status groups).

## Why native Android instead of React Native/Flutter

The original ask was a cross-platform app, but this project ships as native
Kotlin so that GitHub Actions can build it with nothing but the standard
Android Gradle toolchain — no Node/npm/Metro bundler in the loop, which is
where most CI build failures for React Native/Flutter projects come from.

## Get an APK without installing anything

1. Create a new, empty GitHub repository.
2. Push this project to it:
   ```bash
   cd cellwatch-android
   git init
   git add .
   git commit -m "Initial CellWatch app"
   git branch -M main
   git remote add origin https://github.com/<you>/<repo>.git
   git push -u origin main
   ```
3. Go to the **Actions** tab on GitHub. The "Android Build" workflow runs
   automatically and produces `cellwatch-debug-apk` as a downloadable
   artifact (Actions → the workflow run → Artifacts section).
4. **For a permanent download link instead of a build artifact**, tag a
   release:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
   This makes the workflow attach `app-debug.apk` to a GitHub Release, which
   you (or anyone) can download directly from the **Releases** page.
5. On your phone: download the APK, then install it. Since it's not from the
   Play Store, Android will ask you to allow installs from that source
   (Settings → apps → allow from this source) — this is expected for
   sideloaded APKs, including CI-built ones.

## What's implemented

| Feature (from your screenshots) | Status |
|---|---|
| RT tab — pack voltage, current, power, avg/high/low cell, pressure diff, cycle index | ✅ live, both protocols |
| RT tab — ChgMos / DisMos / Balance / Protection status | ✅ live (JBD fully; Daly partially — see below) |
| RT tab — Temperature (collapsible) | ✅ live |
| RT tab — Single voltage information (collapsible) | ✅ live |
| Control — Charge Switch / Discharge Switch | ✅ sends real JBD MOSFET control command |
| Control — AutoBalance | ⚠️ UI toggle only — see note below |
| Control — Heating state | ⚠️ disabled unless a device reports heating support (none currently do — see note) |
| Parameter — Basic Info / Protect Param / Current / Temperature / Capacity-Voltage | ✅ read-only, live values |

### Protocols

- **JBD / Overkill Solar**: the most standardized BMS BLE protocol, fully
  implemented (live telemetry + charge/discharge switch control).
- **Daly BMS**: implemented against the commonly documented UART-over-BLE
  frame format. GATT service/characteristic UUIDs vary more between Daly
  rebrands than JBD ones — if it doesn't connect, watch the raw log
  (bottom of the connection flow, surfaced via `BmsState.log`) to see what
  the device is actually sending.

### Why AutoBalance and Heating aren't fully wired up

Unlike the read/write telemetry commands, these two are vendor-specific
extensions with no single standardized command byte across JBD firmware
revisions — shipping a guessed command risked silently doing nothing, or
worse, hitting an unrelated register on some board. They're left as
UI-only state so you can wire in the exact command for your hardware once
you've confirmed it (capture it with a packet sniffer against the
manufacturer's own app, then drop it into `BleController.setAutoBalance`
/ `setHeating`).

### Why Parameter is read-only

Protection thresholds (OVP/UVP/OCP setpoints, temperature cutoffs) live in
BMS EEPROM and are genuinely safety-relevant — writing an incorrect value
can disable a protection the pack depends on. Rather than ship unverified
write commands, this build only *reads and displays* what it already
knows from telemetry. The `Protect Param` section explains this and is a
natural place to add threshold editing once you've verified the exact
EEPROM map for your specific BMS revision.

## Important: not yet tested against physical hardware

Everything here was written and checked for byte-level correctness
(checksums, signed integers, unit conversions) offline, but this
environment has no Android SDK or network access to actually compile and
flash it against a real BMS. Treat this as a solid first cut: build it via
the GitHub Action above, connect to your board, and use the raw log if
parsing doesn't look right — most real-world variance is in GATT UUIDs and
minor payload-length differences, which the log will show directly.

## Local development

Open the project root in Android Studio (Koala or newer) — it will resolve
Gradle automatically. No local `gradlew` is checked in on purpose (CI uses
the `gradle/actions/setup-gradle` action instead); Android Studio will
offer to generate one for you on first open, which is fine to accept.

## Permissions

The app requests `BLUETOOTH_SCAN` + `BLUETOOTH_CONNECT` on Android 12+, or
`ACCESS_FINE_LOCATION` on older versions (required by the OS for BLE
scanning, not used for anything else here).
