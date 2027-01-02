<div align="center">

<img src="desktopApp/src/main/resources/magivant-dac.svg" width="128" alt="Magivant-DAC Logo" />

<h1>Magivant-DAC</h1>

Hardware control app for the Leteciel Magivant CS43198 USB DAC on Android, Linux, and Windows Desktop, built with Material Design 3 Expressive (MD3E).

[![Latest Release](https://img.shields.io/github/v/release/RapliVx/Magivant-Dac-App?label=release&color=6750A4)](https://github.com/RapliVx/Magivant-Dac-App/releases/latest)
[![CI](https://github.com/RapliVx/Magivant-Dac-App/actions/workflows/build.yml/badge.svg)](https://github.com/RapliVx/Magivant-Dac-App/actions/workflows/build.yml)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPLv3-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF.svg?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-10%20to%2017%20(API%2029%20to%2037)-3DDC84.svg?logo=android&logoColor=white)](#android)
[![Linux](https://img.shields.io/badge/Linux-x86__64%20%7C%20aarch64-FCC624.svg?logo=linux&logoColor=black)](#linux-desktop)
[![Windows](https://img.shields.io/badge/Windows-10%20%7C%2011%20x86__64-0078D4.svg?logo=windows&logoColor=white)](#windows-desktop)

[Features](#features) · [Screenshots](#screenshots) · [Installation](#installation) · [How It Works](#how-it-works) · [Preset Spec](#json-preset-specification) · [Build from Source](#build-from-source) · [Contributing](CONTRIBUTING.md) · [License](#license)

</div>

---

Magivant-DAC replaces the stock Leteciel controller. It sends vendor-specific USB control transfers directly to the DAC microcontroller to adjust volume attenuation, channel balance, gain, digital filters, and LED state without routing or resampling audio.

### Supported Hardware

| Component | Details |
| :--- | :--- |
| DAC chip | Cirrus Logic CS43198 |
| USB audio bridge | Comtrue USB Audio Bridge |
| Supported USB IDs | `2FC6:F13A`, `2FC6:F13B` |
| Platforms | Android 10 to 17 (API 29 to 37), Linux (`x86_64` and `aarch64`), Windows 10/11 (`x86_64`) |

---

## Features

### Hardware controls
- Adjust volume from 0 to 60 in hardware sync, with 0.5 dB step trimming.
- Shift left and right channel balance from `-10` to `+10`, with a quick center reset.
- Switch between Low Gain (1.0 Vrms / -6 dB) and High Gain (2.0 Vrms / 0 dB).
- Pick any of the 5 CS43198 digital filters: Fast LL, Fast PC, Slow LL, Slow PC, or NOS.
- Set the status LED to On, Off (No Save) for volatile off, or Off (Save) to persist in hardware memory.
- Read live sample rate, USB mode (UAC 2.0), firmware version, and estimated Vrms output.

### Presets and safeguards
- Save, apply, import, and export JSON presets (schema v2) that work identically on Android and Linux.
- Assign a startup preset to apply automatically when the DAC connects.
- Set a software maximum volume cap enforced on connection and on each refresh.
- Apply presets mute-first: mute, update registers sequentially, restore capped volume, then read back hardware state to confirm.

### Interface and localization
- Uses Material Design 3 Expressive with Monet dynamic color on Android and DE/WM accent detection on Linux, supporting System, Light, Dark, and AMOLED modes.
- Supports custom header images, animated GIFs, and WebP files (up to 20 MiB) with a built-in cropper for free or preset ratios, rotation, and zoom.
- Offers optional Auto Do Not Disturb on Android using a dedicated rule active only while the DAC is connected.
- Ships in 10 languages, following the OS display language automatically or selectable in Settings: English, Bahasa Indonesia, 日本語, 简体中文, 한국어, Español, Français, Deutsch, Português, and Русский.
- Installs Linux udev permissions from inside the app via PolicyKit (`pkexec`), so no separate helper download is needed.

---

## Screenshots

### Android

<div align="center">
  <img src="screenshots/android/android-1.jpg" width="168" alt="Magivant-DAC Android home controls"/>
  <img src="screenshots/android/android-2.jpg" width="168" alt="Magivant-DAC Android filter and LED controls"/>
  <img src="screenshots/android/android-3.jpg" width="168" alt="Magivant-DAC Android presets"/>
  <img src="screenshots/android/android-4.jpg" width="168" alt="Magivant-DAC Android settings"/>
  <img src="screenshots/android/android-5.jpg" width="168" alt="Magivant-DAC Android customization"/>
</div>

### Linux Desktop

| DAC controls | Presets |
| :---: | :---: |
| <img src="screenshots/linux/dac-controls.jpg" alt="Magivant-DAC Linux DAC controls"/> | <img src="screenshots/linux/presets.png" alt="Magivant-DAC Linux presets"/> |

| Settings and theme | Shortcuts and Linux USB access |
| :---: | :---: |
| <img src="screenshots/linux/settings-theme.jpg" alt="Magivant-DAC Linux settings and theme"/> | <img src="screenshots/linux/settings-usb.jpg" alt="Magivant-DAC Linux shortcuts and USB access"/> |

| Banner cropper | Disconnected and USB setup |
| :---: | :---: |
| <img src="screenshots/linux/banner-cropper.jpg" alt="Magivant-DAC Linux banner cropper"/> | <img src="screenshots/linux/disconnected-usb-setup.png" alt="Magivant-DAC Linux disconnected and USB setup"/> |

<div align="center">

| About |
| :---: |
| <img src="screenshots/linux/about.jpg" width="440" alt="Magivant-DAC Linux about"/> |

</div>

---

## Installation

Download release assets from [GitHub Releases](https://github.com/RapliVx/Magivant-Dac-App/releases/latest). To verify downloads against `SHA256SUMS.txt`:

```bash
sha256sum -c --ignore-missing SHA256SUMS.txt
```

### Android

Requires Android 10 (API 29) through Android 17 (API 37).

1. Download `Magivant-DAC-<version>.apk` from the [latest release](https://github.com/RapliVx/Magivant-Dac-App/releases/latest).
2. Install the APK on your device. Enable *Install unknown apps* if Android prompts you.
3. Open Magivant-DAC, plug in your Leteciel Magivant USB DAC, and tap **Scan USB**.
4. Approve the Android USB Host permission dialog to load hardware controls.

If you enable Auto Do Not Disturb, grant Notification Policy access when prompted in Settings.

### Linux Desktop

Native builds target `x86_64` and `aarch64` (ARM64) and bundle their own JVM runtime and `libusb` (`usb4java`). You do not need to install Java separately.

#### AppImage
```bash
chmod +x Magivant-DAC-*.AppImage
./Magivant-DAC-*.AppImage
```

#### Portable archive (`.tar.gz`)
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

#### Linux USB permission setup

The Arch Linux `.pkg.tar.zst` package already includes the udev rule. For `.AppImage`, `.tar.gz`, `.deb`, and `.rpm`:

1. Open Magivant-DAC.
2. Click **Enable USB access** on the home screen's Linux USB access card, inside **Settings > Linux USB access**, or on the permission error banner.
3. Approve the PolicyKit (`pkexec`) prompt. The app installs `/etc/udev/rules.d/70-magivant-dac.rules` with `MODE="0666"`, `TAG+="uaccess"`, and `TAG+="udev-acl"`, then applies permissions immediately without unplugging the DAC or interrupting audio.

On headless systems without a PolicyKit agent, install the rule manually from a cloned repository:

```bash
bash linux/install-udev-rule.sh
```

For bit-perfect sample rate configuration on PipeWire/WirePlumber, PulseAudio, or direct ALSA, read [linux/README.md](linux/README.md).

### Windows Desktop

Requires Windows 10 or Windows 11 (`x86_64`). Both release packages bundle the JVM runtime.

- **Setup installer (`.exe`)**: Download `Magivant-DAC-Setup-<version>-x86_64.exe` from the [latest release](https://github.com/RapliVx/Magivant-Dac-App/releases/latest) and run it. If the official Leteciel WHQL USB Audio driver (`CTUAC2`) is not yet installed, the installer offers to download it from `leteciel.com`, verify its SHA-256 digest, and install it silently.
- **Portable archive (`.zip`)**: Extract `Magivant-DAC-Windows-x86_64-<version>.zip` and run `magivant-dac.exe`. You can install the official WHQL driver later from the home screen or **Settings > Windows USB driver**.

See [windows/README.md](windows/README.md) for driver verification details and native Windows build steps.

---

## How It Works

1. Android uses `UsbManager` and Linux uses `libusb` (through `usb4java`) to match VID/PID `2FC6:F13A` and `2FC6:F13B`.
2. The app sends vendor-specific USB control transfers on endpoint 0 (`0x43` / `0xC3`). It does not claim the audio streaming interface or touch PCM audio.
3. After writing register changes or applying a preset, the app reads registers back over USB before updating Kotlin `StateFlow` UI state.
4. Disconnecting cancels pending USB operations cleanly.

### Safeguards
- JSON preset imports are capped at 64 KiB and validated before atomic disk writes.
- Schema v1 presets remain readable; new presets save as schema v2 with the exact `rawVolumeReg` byte.
- Custom header images are copied into app storage (up to 20 MiB), keeping animated GIF and WebP frames intact.
- Displayed Vrms numbers are estimates derived from the active register and assumed gain rail, not live electrical measurements.

---

## JSON Preset Specification

| Field | Type | Range / constraints | Description |
| :--- | :--- | :--- | :--- |
| `name` | `String` | 1 to 80 chars, no path separators or control chars | Preset display name. |
| `schemaVersion` | `Integer` | `1` or `2` | Optional in v1; always `2` for newly saved presets. |
| `rawVolumeReg` | `Integer` | `0` to `255` (required in v2) | Exact CS43198 attenuation register (preserves 0.5 dB steps). |
| `volumeIndex` | `Integer` | `0` to `60` | Discrete volume step (`0` = Mute, `60` = 0 dBFS). |
| `balanceBaseValue` | `Integer` | `-10` to `10` | Stereo balance offset (negative leans Left, positive leans Right). |
| `isHighGain` | `Boolean` | `true` / `false` | `false` = Low Gain (1.0 Vrms), `true` = High Gain (2.0 Vrms). |
| `digitalFilterPos` | `Integer` | `0` to `4` | Digital interpolation filter mode. |
| `ledPos` | `Integer` | `0` to `2` | Physical status LED mode. |

<details>
<summary>Filter and LED enumerations + sample JSON</summary>

#### Digital filters (`digitalFilterPos`)
- `0`: Fast Roll-off, Low Latency
- `1`: Fast Roll-off, Phase-compensated
- `2`: Slow Roll-off, Low Latency
- `3`: Slow Roll-off, Phase-compensated
- `4`: Non-Oversampling (NOS)

#### LED modes (`ledPos`)
- `0`: On (illuminated during operation)
- `1`: Off (No Save, volatile, resets after power cycle)
- `2`: Off (Save, persistent in hardware memory)

#### Sample preset (`schemaVersion: 2`)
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
- Full JDK 21 (including `javac`, `jlink`, and `jpackage`)
- Android SDK Platform 37 (needed for `:app` only; `:desktopApp` builds without it)
- A physical Leteciel Magivant USB DAC for testing USB control transfers

### Clone
```bash
git clone https://github.com/RapliVx/Magivant-Dac-App.git
cd Magivant-Dac-App
```

### Android
```bash
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Release APKs require `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` as Gradle properties (or `ORG_GRADLE_PROJECT_*` environment variables). Release builds fail if signing credentials are missing.

### Linux Desktop
```bash
# Run from source
./gradlew :desktopApp:run

# Run tests and build the portable app image
./gradlew :shared:test :desktopApp:test :desktopApp:createDistributable

# Build native packages on matching CPU architecture
./gradlew :desktopApp:packageDeb :desktopApp:packageRpm
bash linux/package-arch-from-appimage.sh
```

See [linux/README.md](linux/README.md) for packaging dependencies and distribution details.

---

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md) for project structure, localization rules, hardware invariants, testing commands, and pull request guidelines.

- Report bugs or request features in [Issues](https://github.com/RapliVx/Magivant-Dac-App/issues).
- View project contributors on the [Contributors](https://github.com/RapliVx/Magivant-Dac-App/graphs/contributors) page.

---

## License

Copyright (C) 2026 Rafi Aditya (RapliVx)

This project is licensed under the GNU Affero General Public License v3.0 (`AGPL-3.0-only`). See [LICENSE](LICENSE) for the full license text.
