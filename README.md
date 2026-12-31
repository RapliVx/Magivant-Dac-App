# Magivant-DAC

<div align="center">

Hardware control companion for the **Leteciel Magivant CS43198 USB DAC** on **Android** and **Linux Desktop**, built with **Material Design 3 Expressive (MD3E)**.

[![Latest Release](https://img.shields.io/github/v/release/RapliVx/Magivant-Dac-App?label=release&color=6750A4)](https://github.com/RapliVx/Magivant-Dac-App/releases/latest)
[![CI](https://github.com/RapliVx/Magivant-Dac-App/actions/workflows/build.yml/badge.svg)](https://github.com/RapliVx/Magivant-Dac-App/actions/workflows/build.yml)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPLv3-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF.svg?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-10%E2%80%9317%20(API%2029%E2%80%9337)-3DDC84.svg?logo=android&logoColor=white)](#android)
[![Linux](https://img.shields.io/badge/Linux-x86__64%20%7C%20aarch64-FCC624.svg?logo=linux&logoColor=black)](#linux-desktop)

[Features](#features) · [Screenshots](#screenshots) · [Installation](#installation) · [How It Works](#how-it-works) · [Preset Spec](#json-preset-specification) · [Build from Source](#build-from-source) · [License](#license)

</div>

---

**Magivant-DAC** is an open-source replacement for the stock Leteciel controller. It sends vendor-specific USB control transfers directly to the DAC microcontroller to adjust volume attenuation, channel balance, gain, digital filters, and LED state without routing or resampling audio.

### Supported Hardware

| Component | Details |
| :--- | :--- |
| **DAC Chip** | Cirrus Logic CS43198 |
| **USB Audio Bridge** | Comtrue USB Audio Bridge |
| **Supported USB IDs** | `2FC6:F13A`, `2FC6:F13B` |
| **Platforms** | Android 10–17 (API 29–37), Linux (`x86_64` and `aarch64` / ARM64) |

---

## Features

### Hardware Controls
- **Volume Control**: 0–60 hardware attenuation index synchronized with the DAC, with 0.5 dB step adjustments.
- **L / R Channel Balance**: Fine stereo trim from `-10` to `+10` with Left/Right bias and center reset.
- **Gain Stage**: Switch between **Low Gain** (1.0 Vrms / -6 dB) and **High Gain** (2.0 Vrms / 0 dB).
- **Digital Filters**: Select between all 5 CS43198 reconstruction filters (`Fast LL`, `Fast PC`, `Slow LL`, `Slow PC`, `NOS`).
- **Indicator LED**: Choose **On**, **Off (No Save)** (volatile), or **Off (Save)** (persistent in hardware memory).
- **Live Telemetry**: Displays active sample rate, USB mode (UAC 2.0), firmware version, and estimated Vrms output.

### Presets & Safeguards
- **JSON Presets (Schema v2)**: Save, apply, import, and export hardware configurations shared seamlessly between Android and Linux.
- **Startup Auto-Apply**: Automatically apply a chosen preset whenever the DAC connects.
- **Software Volume Cap**: Configurable maximum volume limit enforced on connection and each refresh.
- **Mute-First Switching**: Mutes before updating registers sequentially, restores capped volume, and reads back hardware state to confirm.

### Interface & Localization
- **Material Design 3 Expressive**: Dynamic **Monet** palette on Android and automatic DE/WM accent color detection on Linux, with **System**, **Light**, **Dark**, and **AMOLED** modes.
- **Custom Header Banner**: Use the default banner or pick a custom image, animated GIF, or WebP (up to 20 MiB) with a built-in cropper supporting free and preset ratios, rotation, and zoom.
- **Auto Do Not Disturb (Android)**: Optional dedicated DND rule that activates only while the DAC is connected.
- **10 Languages**: Follows your OS display language automatically or can be switched in Settings (`English`, `Bahasa Indonesia`, `日本語`, `简体中文`, `한국어`, `Español`, `Français`, `Deutsch`, `Português`, `Русский`).
- **Universal In-App USB Setup (Linux)**: One-click udev rule installation directly inside the app via PolicyKit (`pkexec`)—no separate helper archive required.

---

## Screenshots

<div align="center">
  <img src="screenshoot/screenshoot1.jpg" width="180" alt="Magivant-DAC Home Controls"/>
  <img src="screenshoot/screenshoot2.jpg" width="180" alt="Magivant-DAC Filter and LED Controls"/>
  <img src="screenshoot/screenshoot3.jpg" width="180" alt="Magivant-DAC Presets"/>
  <img src="screenshoot/screenshoot4.jpg" width="180" alt="Magivant-DAC Settings"/>
  <img src="screenshoot/screenshoot5.jpg" width="180" alt="Magivant-DAC Customization"/>
</div>

---

## Installation

Download the latest release assets from **[GitHub Releases](https://github.com/RapliVx/Magivant-Dac-App/releases/latest)**. You can verify downloaded files against `SHA256SUMS.txt`:

```bash
sha256sum -c --ignore-missing SHA256SUMS.txt
```

### Android

Requires **Android 10 (API 29)** or newer up to **Android 17 (API 37)**.

1. Download `Magivant-DAC-<version>.apk` from the [latest release](https://github.com/RapliVx/Magivant-Dac-App/releases/latest).
2. Install the APK on your device (enable *Install unknown apps* if prompted).
3. Open **Magivant-DAC**, connect your Leteciel Magivant USB DAC, and tap **Scan USB**.
4. Approve the Android USB Host permission prompt to load hardware controls.

> **Note:** For **Auto Do Not Disturb**, grant Notification Policy access when prompted in Settings.

### Linux Desktop

Native builds are provided for both **`x86_64`** and **`aarch64` (ARM64)** and bundle their own JVM runtime and `libusb` (`usb4java`). No separate Java installation is required for end users.

#### AppImage (Universal Direct Binary)
```bash
chmod +x Magivant-DAC-*.AppImage
./Magivant-DAC-*.AppImage
```

#### Portable Archive (`.tar.gz`)
```bash
tar -xzf Magivant-DAC-Linux-<arch>-<version>.tar.gz
./magivant-dac/bin/magivant-dac
```

#### Debian / Ubuntu / Linux Mint (`.deb`)
```bash
sudo apt install ./magivant-dac_<version>_<arch>.deb
magivant-dac
```

#### Fedora / RHEL / openSUSE (`.rpm`)
```bash
sudo dnf install ./magivant-dac-<version>-*.rpm
# or on openSUSE:
sudo zypper install ./magivant-dac-<version>-*.rpm
magivant-dac
```

#### Arch Linux / Manjaro / EndeavourOS (`.pkg.tar.zst`)
```bash
sudo pacman -U ./magivant-dac-<version>-*-<arch>.pkg.tar.zst
magivant-dac
```

#### Linux USB Permission Setup

The Arch Linux `.pkg.tar.zst` package already includes the udev rule. For `.AppImage`, `.tar.gz`, `.deb`, or `.rpm`:

1. Open **Magivant-DAC**.
2. Click **Enable USB access** on the **Linux USB access** card on the home screen, in **Settings → Linux USB access**, or directly on the permission error banner.
3. Confirm the PolicyKit (`pkexec`) prompt. The app installs `/etc/udev/rules.d/70-magivant-dac.rules` using universal permissions (`MODE="0666"`, `TAG+="uaccess"`, `TAG+="udev-acl"`) and applies access immediately—no unplugging or audio restart required.

For headless systems without a PolicyKit agent, you can install the rule manually from a cloned repository:

```bash
bash linux/install-udev-rule.sh
```

For bit-perfect sample rate configuration on **PipeWire / WirePlumber**, **PulseAudio**, or **direct ALSA**, see [linux/README.md](linux/README.md).

---

## How It Works

1. **Device Detection**: Android uses `UsbManager` and Linux uses `libusb` (via `usb4java`) to match VID/PID `2FC6:F13A` and `2FC6:F13B`.
2. **Endpoint 0 Control Transfers**: Hardware settings are sent as vendor-specific USB control transfers on endpoint 0 (`0x43` / `0xC3`). The app never claims the audio streaming interface or processes PCM audio.
3. **Read-Back Verification**: After writing changes or applying a preset, registers are read back over USB before updating reactive Kotlin `StateFlow` UI state.
4. **Disconnect Safety**: Disconnecting cancels pending USB operations cleanly.

### Safeguards
- JSON preset imports are capped at **64 KiB** and validated before atomic disk writes.
- Version 1 presets remain readable; newly saved presets use schema version 2 with exact `rawVolumeReg`.
- Custom header images are copied into app storage (up to **20 MiB**), preserving animated GIF and WebP frames.
- Displayed Vrms values are calculated estimates based on the active register and assumed gain rail, not live electrical measurements.

---

## JSON Preset Specification

| Field | Type | Range / Constraints | Description |
| :--- | :--- | :--- | :--- |
| `name` | `String` | 1–80 chars, no path separators or control chars | Preset display name. |
| `schemaVersion` | `Integer` | `1` or `2` | Optional in v1; always `2` for newly saved presets. |
| `rawVolumeReg` | `Integer` | `0`–`255` (required in v2) | Exact CS43198 attenuation register (preserves 0.5 dB steps). |
| `volumeIndex` | `Integer` | `0`–`60` | Discrete volume step (`0` = Mute, `60` = 0 dBFS). |
| `balanceBaseValue` | `Integer` | `-10`–`10` | Stereo balance offset (`< 0` Left bias, `> 0` Right bias). |
| `isHighGain` | `Boolean` | `true` / `false` | `false` = Low Gain (1.0 Vrms), `true` = High Gain (2.0 Vrms). |
| `digitalFilterPos` | `Integer` | `0`–`4` | Digital interpolation filter mode (see table below). |
| `ledPos` | `Integer` | `0`–`2` | Physical status LED mode (see table below). |

<details>
<summary><strong>Filter & LED Enumerations + Sample JSON</strong></summary>

#### Digital Filters (`digitalFilterPos`)
- `0` — Fast Roll-off, Low Latency
- `1` — Fast Roll-off, Phase-compensated
- `2` — Slow Roll-off, Low Latency
- `3` — Slow Roll-off, Phase-compensated
- `4` — Non-Oversampling (NOS)

#### LED Modes (`ledPos`)
- `0` — On (active during operation)
- `1` — Off (No Save / volatile, resets after power cycle)
- `2` — Off (Save / persistent, stored in hardware memory)

#### Sample Preset (`schemaVersion: 2`)
```json
{
  "schemaVersion": 2,
  "rawVolumeReg": 0,
  "balanceBaseValue": 0,
  "digitalFilterPos": 4,
  "isHighGain": false,
  "ledPos": 0,
  "name": "NOS Low Gain",
  "volumeIndex": 60
}
```

</details>

---

## Build from Source

### Prerequisites
- **JDK 21** (full JDK including `javac`, `jlink`, and `jpackage`)
- **Android SDK Platform 37** (required for `:app` tasks only; not needed for `:desktopApp`)
- A physical **Leteciel Magivant USB DAC** for hardware testing

### Clone the Repository
```bash
git clone https://github.com/RapliVx/Magivant-Dac-App.git
cd Magivant-Dac-App
```

### Android
```bash
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

For signed release APKs, provide `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` as Gradle properties (or `ORG_GRADLE_PROJECT_*` environment variables). Release builds intentionally fail if signing credentials are missing.

### Linux Desktop
```bash
# Run directly from source
./gradlew :desktopApp:run

# Run tests and build portable app image
./gradlew :shared:test :desktopApp:test :desktopApp:createDistributable

# Build native packages (build on matching CPU architecture)
./gradlew :desktopApp:packageDeb :desktopApp:packageRpm
bash linux/package-arch-from-appimage.sh
```

See [linux/README.md](linux/README.md) for packaging dependencies and distribution details.

---

## Contributing

Issues and pull requests are welcome on [GitHub](https://github.com/RapliVx/Magivant-Dac-App/issues). Before submitting a PR, please ensure the relevant tests pass (`:shared:test`, `:desktopApp:test`, `:app:testDebugUnitTest`, and `:app:lintDebug`).

---

## License

Copyright (C) 2026 **Rafi Aditya (RapliVx)**

This project is licensed under the **GNU Affero General Public License v3.0 (`AGPL-3.0-only`)**. See the [LICENSE](LICENSE) file for the full license text.
