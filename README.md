# 🎧 Magivant-DAC - Leteciel USB DAC Controller

![Kotlin](https://img.shields.io/badge/Kotlin-1.9+-purple.svg?logo=kotlin)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-MD3E-4285F4.svg?logo=android)
![Minified](https://img.shields.io/badge/APK-Minified%20%26%20Optimized-success.svg)
![CI/CD](https://img.shields.io/badge/Build-GitHub%20Actions-2088FF.svg?logo=github-actions)

**Magivant-DAC** is a modern, open-source alternative to the stock Leteciel controller for **Leteciel Magivant USB DAC** devices. Designed as a lightweight, high-performance replacement for the official app, it brings advanced hardware settings to a clean *Material Design 3 Expressive (MD3E)* interface with full **Monet** (Material You) support.

---

## How It Works

Unlike standard audio players that simply send PCM audio data to the Android OS, **Magivant-DAC** communicates directly with the DAC's microcontroller to manipulate hardware-level settings.

Here is the breakdown of the application flow:

1. **Device Detection & Permission:** The app uses Android's `UsbManager` to listen for specific **Vendor IDs (VID)** and **Product IDs (PID)** associated with Leteciel Magivant devices (e.g., `VID 0x2FC6`). Once attached, it requests explicit USB Host permission from the user.
2. **USB Vendor Communication:** Once permission is granted, the app opens a `UsbDeviceConnection`. Hardware settings use vendor-specific control transfers on endpoint zero; the app does not claim the audio interface or send audio through AudioTrack.
3. **Control Transfers:** When you change a setting in the UI (e.g., switching to High Gain), the `ViewModel` translates this action into a specific array of Hexadecimal bytes. The `UsbDacManager` then sends this payload directly to the DAC using `connection.controlTransfer()`. These specific byte payloads were discovered through protocol analysis (reverse-engineering the stock application).
4. **Reactive UI State:** Hardware settings are read back over USB before updating Kotlin `StateFlow`. A preset is confirmed only after its settings have been read back successfully. Disconnect cancels the current USB session.

---

## Features

- **Precise Volume Control**: Adjust the *Volume Index* (0-60) synchronized directly with the DAC hardware.
- **Channel Balance**: Fine-tune the Left and Right audio output balance with high precision.
- **Gain Control**: Toggle between *High Gain* (for power-hungry headphones) and *Low Gain* (for sensitive IEMs).
- **Digital Filter Selection**: Alter your sound signature with the device's built-in hardware filters:
  - *Fast roll-off Low latency (Fast LL)*
  - *Fast roll-off Phase-compensated (Fast PC)*
  - *Slow roll-off Low latency (Slow LL)*
  - *Slow roll-off Phase-compensated (Slow PC)*
  - *Non over-sampling (NOS)*
- **LED Configuration**: Customize the DAC's indicator light behavior (*On, Off, Off & Save*).
- **Dynamic Theming (Monet)**: The app interface and *Adaptive Icon* automatically adapt their colors to match your Android system wallpaper.
- **Linux Desktop**: A separate desktop dashboard is available for Arch Linux and other Linux distributions, with a resizable layout, USB controls, presets, and udev-based device permissions.

### Linux desktop

The Linux application is built as a separate desktop app, while sharing the DAC settings and preset format with Android. Its desktop layout uses a navigation sidebar and wider control cards; audio playback remains with the Linux system audio stack.

See [linux/README.md](linux/README.md) for JDK 21 build instructions, Debian/RPM packaging, the Arch Linux PKGBUILD, supported CPU architectures (`x86_64` and `AArch64`), and USB permission setup. To launch from the repository, run `./gradlew :desktopApp:run`.

If PCM stays at 44.1 or 48 kHz while playing a 96 kHz file, see the [Linux sample rate troubleshooting guide](linux/README.md#pcm-sample-rate-troubleshooting-on-linux) to check the actual DAC rate and configure PipeWire/WirePlumber, standalone PulseAudio, or direct ALSA playback.


# Magivant JSON Preset Specification

The Magivant preset system utilizes a structured JSON schema to synchronize software-defined parameters with the **Leteciel Magivant DAC** hardware registers. This document defines the data types, constraints, and functional implications of each field.

---

## 1. Schema Overview

| Field Name | Data Type | Range / Constraints | Functional Description |
| :--- | :--- | :--- | :--- |
| `name` | `String` | 1–80 characters; no path separators or control characters | **Preset Identifier**: A descriptive label used to identify the configuration profile within the application environment. |
| `schemaVersion` | `Integer` | `1` or `2` | Legacy files without this field use version 1. New files use version 2. |
| `rawVolumeReg` | `Integer` | `0` to `255`; required in version 2 | Exact attenuation register, retaining 0.5 dB adjustments. Must correspond to `volumeIndex`. |
| `volumeIndex` | `Integer` | `0` to `60` | **Gain Magnitude**: Represents the discrete step of the hardware volume attenuator. `0` denotes full attenuation (Mute), while `60` represents 0dBFS (Maximum). |
| `balanceBaseValue` | `Integer` | `-10` to `10` | **Channel Offset**: Adjusts the relative amplitude between the Left and Right channels. Negative values shift the stereo image to the Left; positive values shift to the Right. |
| `isHighGain` | `Boolean` | `true`, `false` | **Amplification Topology**: Toggles the hardware voltage swing. When `true`, the DAC engages a high-voltage rail to drive high-impedance loads. |
| `digitalFilterPos` | `Integer` | `0` to `4` | **Interpolation Filter**: Selects the digital reconstruction filter algorithm used during the Digital-to-Analog conversion process. |
| `ledPos` | `Integer` | `0` to `2` | **Visual Indicator Logic**: Manages the operational state and persistence of the physical LED status indicator on the hardware. |

---

## 2. Technical Constants & Enumerations

### A. Digital Filter Topology (`digitalFilterPos`)
This parameter dictates the impulse response and frequency roll-off characteristics:
* **`0`**: **Fast Roll-off, Low Latency** – Minimal group delay with sharp attenuation.
* **`1`**: **Fast Roll-off, Phase-compensated** – Linear phase response at the cost of slight pre-ringing.
* **`2`**: **Slow Roll-off, Low Latency** – Minimal pre-echo with a gentler frequency roll-off.
* **`3`**: **Slow Roll-off, Phase-compensated** – Natural transient response with linear phase.
* **`4`**: **Non-Oversampling (NOS)** – Disables the internal digital interpolation filter for a raw, "analog" output profile.

### B. LED Operational State (`ledPos`)
Defines the behavior of the device's status light:
* **`0`**: **Active** – LED remains illuminated during operation.
* **`1`**: **Disabled (Volatile)** – LED is turned off; state is not retained after a power cycle.
* **`2`**: **Disabled (Persistent)** – LED is turned off and the configuration is written to non-volatile memory (Saved to Hardware).

---

## 3. Sample Preset JSON

```json
{
  "schemaVersion": 2,
  "rawVolumeReg": 0,
  "balanceBaseValue": 0,
  "digitalFilterPos": 4,
  "isHighGain": false,
  "ledPos": 0,
  "name": "TEST",
  "volumeIndex": 60
}

```

---

## Screenshots

> **Note for Contributors:** *(Replace the image links below with actual screenshots of the app later)*

<div align="center">
  <img src="https://raw.githubusercontent.com/RapliVx/Magivant-Dac-App/master/screenshoot/screenshoot1.jpg" width="200" alt="SS1"/>
  &nbsp;&nbsp;
  <img src="https://raw.githubusercontent.com/RapliVx/Magivant-Dac-App/master/screenshoot/screenshoot2.jpg" width="200" alt="SS2"/>
  &nbsp;&nbsp;
  <img src="https://raw.githubusercontent.com/RapliVx/Magivant-Dac-App/master/screenshoot/screenshoot3.jpg" width="200" alt="SS3"/>
  &nbsp;&nbsp;
  <img src="https://raw.githubusercontent.com/RapliVx/Magivant-Dac-App/master/screenshoot/screenshoot4.jpg" width="200" alt="SS4"/>
  <img src="https://raw.githubusercontent.com/RapliVx/Magivant-Dac-App/master/screenshoot/screenshoot5.jpg" width="200" alt="SS5"/>
</div>

---

## Local Build Instructions

Follow these steps to set up the development environment and build **Magivant-DAC** on your local machine.

#### **1. Prerequisites**
Before you begin, ensure you have the following installed:
* **Android Studio with support for the project’s Android Gradle Plugin version**.
* **Android SDK Platform 37**.
* **JDK 21** (comes bundled with modern Android Studio).
* A physical **Leteciel Magivant USB DAC** device (Emulators do not support USB Host hardware communication effectively).

#### **2. Clone the Repository**
Open your terminal and run:
```bash
git clone https://github.com/RapliVx/Magivant-Dac-App.git Magivant
cd Magivant
```


## Preset and device safeguards

- Existing version 1 presets remain readable. New presets store the exact volume register.
- JSON imports are limited to 64 KiB and validated before saving. Names inside JSON are preserved.
- Presets are stored using generated file names and atomic writes. Saving the same display name replaces that preset.
- Preset changes mute the DAC first, apply settings sequentially, then restore the limited volume and read back the result.
- The app enforces the configured register limit on connection and each volume refresh. This is a software safeguard, not a limiter inside the DAC; external changes can precede the next refresh.
- Auto DND uses a dedicated Magivant DAC rule. Grant notification policy access and leave that rule enabled. Other system DND rules are preserved.
- Header images are copied into app storage; GIFs are preserved. The maximum copied image size is 20 MiB.
- Vrms values are estimates based on the configured register and assumed gain rail, not live electrical measurements. Device protocol mappings require validation on physical hardware.

## Verification and release signing

Run `./gradlew testDebugUnitTest lintDebug assembleDebug --max-workers=1` with `ANDROID_HOME` pointing to the installed Android SDK.
For release builds, provide `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` as Gradle properties (or `ORG_GRADLE_PROJECT_…` environment variables). Release builds fail if signing credentials are missing; they do not intentionally fall back to the debug certificate.
