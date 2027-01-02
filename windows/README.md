# Magivant-DAC for Windows

Windows 10 and Windows 11 (`x86_64`) support uses the same Compose Desktop codebase as Linux, communicating through the official Microsoft WHQL-signed Leteciel USB Audio 2.0 driver (`ctuac2.sys`, service `CTUAC2`).

## How hardware control works

- Audio playback and vendor control transfers go through `ctuac2.sys` on `MI_00` using Win32 `IOCTL_KS_PROPERTY` (`0x002F0003`) over `KSCATEGORY_DEVICECONTROL`.
- No custom kernel driver or WinUSB/libusbK replacement is needed.
- `MI_02` stays bound to Windows `hidusb.sys`, so hardware media keys continue working even when Magivant-DAC is closed.

## Driver download and verification

No proprietary Comtrue or Leteciel binaries are bundled in this repository.

- Official download page: `https://www.leteciel.com/en/downloads/`
- Direct installer URL: `https://www.leteciel.com/downloads/LETECIEL_USB_Audio_Driver_WHQL_Setup.exe`
- Expected SHA-256: `33160884279e05a03503b5d291679ae41925b02df408618ea675019e50592a08`

Both the Inno Setup installer and the in-app **Install USB driver** button download this installer over HTTPS, verify its SHA-256 digest, and run it silently (`/S`) with UAC elevation. If the `CTUAC2` service is already installed, setup skips the driver step.

## Packaging

- Setup installer (`.exe`): built with Inno Setup 6 using `windows/installer/magivant-dac.iss`.
- Portable archive (`.zip`): built from `desktopApp/build/compose/binaries/main/app/magivant-dac`.

Build locally on Windows (`x86_64`) with JDK 21:

```powershell
.\gradlew.bat :shared:test :desktopApp:test :desktopApp:createDistributable
iscc /DAppVersion=4.5.0 windows\installer\magivant-dac.iss
```
