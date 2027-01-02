# Contributing to Magivant-DAC

Read this guide before opening an issue or pull request for Magivant-DAC on Android or Linux.

---

## Ways to contribute

- Report bugs in [Issues](https://github.com/RapliVx/Magivant-Dac-App/issues) with your OS/distro or Android version, app version, DAC USB ID (`2FC6:F13A` or `2FC6:F13B`), and steps to reproduce.
- Propose features with the problem you are solving before starting a large refactor.
- Improve or add translations in `app/src/main/res/values*/strings.xml` (shared across Android and Linux Desktop).
- Fix bugs, refine the Material 3 Expressive UI, or improve Linux packaging (`.AppImage`, `.deb`, `.rpm`, `.pkg.tar.zst`).

---

## Project structure

| Path | Description |
| :--- | :--- |
| `shared/` | Shared Kotlin module with DAC protocol constants, CS43198 math, preset codec/storage, and localization loader. |
| `app/` | Android app using Jetpack Compose MD3E, `UsbManager`, Auto DND, and XML string resources. |
| `desktopApp/` | Compose Desktop app for Linux (`libusb`/`usb4java`, `pkexec` udev setup) and Windows (JNA `IOCTL_KS_PROPERTY`, official WHQL driver installer). |
| `linux/` | Universal udev rule (`70-magivant-dac.rules`), Arch `PKGBUILD`, packaging scripts, and the audio stack guide in [linux/README.md](linux/README.md). |
| `windows/` | Inno Setup 6 installer script (`installer/magivant-dac.iss`), wizard assets, and driver notes in [windows/README.md](windows/README.md). |
| `.github/workflows/` | CI, multi-arch Linux packaging, and release workflows. |

---

## Development environment

You need:
- Full JDK 21 (including `javac`, `jlink`, and `jpackage`)
- Android SDK Platform 37 (needed for `:app` only; `:desktopApp` builds without it)
- Linux runtime libraries for desktop tests and Skiko rendering: `libgl1`, `libegl1`, `libx11-6`, `libxext6`, `libxrender1`, `libxtst6`, `libxi6`, and `libfontconfig1`
- A physical Leteciel Magivant USB DAC when verifying real USB control transfers

Fork the repository and work on a topic branch:

```bash
git clone https://github.com/<your-username>/Magivant-Dac-App.git
cd Magivant-Dac-App
git checkout -b feat/your-feature-name
```

---

## Localization rules

All UI strings live once in standard Android XML files. Gradle's `processResources` task copies them into `:desktopApp`:

- Source of truth: `app/src/main/res/values/strings.xml`
- Translations: `values-in`, `values-ja`, `values-zh-rCN`, `values-ko`, `values-es`, `values-fr`, `values-de`, `values-pt`, and `values-ru`
- Do not copy keys marked `translatable="false"` into non-English XML files.
- Keep format placeholders (such as `%1$d` and `%1$s`) identical across every locale.
- Escape apostrophes (`\'`) in Android XML strings, for example in French.
- `DesktopStringResourcesTest` checks key parity across all 10 files.

---

## Hardware and packaging invariants

- Keep `linux/70-magivant-dac.rules` and `LinuxUdevRuleManager.RULE_CONTENT` identical (`LinuxUdevRuleManagerTest` checks this). Keep universal permissions (`MODE="0666"`, `TAG+="uaccess"`, `TAG+="udev-acl"`) and validate edits with `udevadm verify`.
- Never commit proprietary Comtrue or Leteciel binaries (`ctuac2.sys`, `ctasio64.dll`, `LETECIEL_USB_Audio_Driver_WHQL_Setup.exe`). Keep the verified SHA-256 hash in `WindowsDriverManager.EXPECTED_SHA256` and `windows/installer/magivant-dac.iss` identical.
- Preserve JSON preset schema v1 readability, the 64 KiB import cap, and atomic file writes.
- Keep `LocalContext` pointing to the real Android `Activity` context so `LocalActivityResultRegistryOwner` stays intact when switching languages.
- Never commit keystores, signing passwords, or tokens.

---

## Testing and verification

Run the checks that cover the modules you modified before opening a pull request:

```bash
# Shared and Linux Desktop
./gradlew :shared:test :desktopApp:test :desktopApp:createDistributable --no-daemon --max-workers=2

# Android (requires ANDROID_HOME)
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --max-workers=2

# Linux scripts and udev rule
sh -n linux/install-udev-rule.sh linux/package-appimage.sh linux/package-arch-from-appimage.sh
udevadm verify linux/70-magivant-dac.rules
```

---

## Commits and pull requests

Use Conventional Commits prefixes (`feat(linux):`, `fix(android):`, `refactor(shared):`, `docs:`, `chore(release):`). Keep each pull request focused on one change, attach before/after screenshots for UI edits, and list the commands and hardware you tested.

---

## License

Contributions to Magivant-DAC are licensed under the GNU Affero General Public License v3.0 (`AGPL-3.0-only`). See [LICENSE](LICENSE) for the full text.
