# Linux desktop: build, installation, and audio setup

The Linux desktop app is a separate Compose Desktop application. Its controls and preset format use the shared Kotlin module, while USB communication uses libusb through usb4java. Android remains in the `app` module.

The first native builds support Linux `x86_64` and `AArch64` (ARM64). Build on the same CPU architecture as the package you intend to distribute; the Gradle packaging tasks do not cross-compile. The app image includes its JVM runtime and the usb4java native library, including libusb. Linux still needs its normal graphical desktop libraries at runtime.

## Build and run

Install a full JDK 21 using your distribution's package manager or a JDK vendor's installer. It must include `javac`, `jlink`, and `jpackage`; a JRE alone is insufficient for packaging. Set `JAVA_HOME` to that JDK and add its `bin` directory to `PATH` if another Java version is selected by default. Internet access is required for the first build; the repository includes the Gradle wrapper, so a separate Gradle installation is unnecessary.

Run these commands from the repository root as your regular user. The Linux desktop tasks do not require the Android SDK:

```bash
./gradlew :desktopApp:run
```

To create a self-contained Linux application image without an installer:

```bash
./gradlew :desktopApp:createDistributable
```

The app image is written under `desktopApp/build/compose/binaries/main/app/`. It can be copied to `/opt` or another location and launched from its `bin/` directory. The app image bundles a JVM, so an end-user Java installation is not required.

To launch the built image directly:

```bash
./desktopApp/build/compose/binaries/main/app/magivant-dac/bin/magivant-dac
```

This portable image is the common distribution option for Linux systems that do not use the DEB, RPM, or Arch packages below. Its native runtime must still be compatible with the target system's architecture, C library, and graphical desktop libraries; it is not guaranteed to run on every Linux distribution, including systems using musl instead of glibc.

## Universal Linux install script

For any glibc-based Linux distribution, use the portable installer after extracting the release tarball or building `:desktopApp:createDistributable`:

```bash
sh install-linux.sh --user --udev
```

Use `--system` to install under `/opt/magivant-dac` and `/usr/local/bin` (supports root, `sudo`, `doas`, or `pkexec`). To remove the installation:

```bash
sh uninstall-linux.sh --user
# or
sh uninstall-linux.sh --system
```

The installer sets up the launcher, `.desktop` entry (`StartupWMClass=magivant-dac`), and hicolor SVG/PNG icons, and refreshes desktop/icon caches when available.

## Install the DAC USB permission rule

The app recognizes Magivant DAC IDs `2FC6:F13A` and `2FC6:F13B`. Linux requires a udev permission rule before a regular desktop user can access the USB control interface. On a system with `sudo` and `udevadm`, run:

```bash
bash linux/install-udev-rule.sh
```

For a GitHub release, download and extract the matching `Magivant-DAC-Linux-<architecture>-USB-access.tar.gz`, then run `bash install-udev-rule.sh` from the extracted folder.

Then unplug and reconnect the DAC. The rule grants access to the active logged-in user through the `uaccess` tag. Systems without a logind-compatible session manager may need an administrator to adapt the rule to their local USB access group. Audio playback itself remains managed by the system audio stack (ALSA, PipeWire, or PulseAudio); this app only changes DAC hardware settings.

## PCM sample rate troubleshooting on Linux

The app displays the DAC's stream status. A 96 kHz music file can still reach the DAC at 44.1 or 48 kHz if the player or audio server resamples it. The steps below depend on the audio stack and version in use, rather than the distribution name. PipeWire settings work on distributions using PipeWire; PulseAudio and direct ALSA playback have separate instructions.

### Identify the audio stack and actual DAC rate

If installed, these commands help identify the active server and session manager:

```bash
pactl info
wpctl status
wireplumber --version
```

`PulseAudio (on PipeWire ...)` in `pactl info` means PipeWire's PulseAudio compatibility server, so use the PipeWire instructions. A standalone PulseAudio server uses the PulseAudio instructions. Direct ALSA players can bypass either server. These command-line tools may be separate packages on your distribution.

Check the actual ALSA playback rate while music is playing:

```bash
grep -H . /proc/asound/card*/usbid
```

Find the card whose USB ID is `2fc6:f13a` or `2fc6:f13b`, then substitute its number for `N`:

```bash
cat /proc/asound/cardN/pcm0p/sub0/hw_params
cat /proc/asound/cardN/stream0
```

For 96 kHz playback, `hw_params` should contain `rate: 96000 (96000/1)`. The USB stream's `Momentary freq` may differ slightly, for example `96001 Hz`, because of clock feedback. The `Rates:` list describes supported rates, not the currently playing rate. `closed` means the PCM device is not open.

### PipeWire with WirePlumber 0.5 or newer

The examples use `~/.config`, the default user configuration directory. If you set `XDG_CONFIG_HOME`, use that directory instead. Merge these fragments with any existing configuration rather than overwriting unrelated settings. Older WirePlumber 0.4 installations use Lua configuration; use the documentation for that version instead of the `monitor.alsa.rules` fragment below. PipeWire with a different session manager can use the PipeWire allowed-rates fragment, but needs that manager's device configuration syntax.

Create these directories:

```bash
mkdir -p ~/.config/pipewire/pipewire.conf.d
mkdir -p ~/.config/wireplumber/wireplumber.conf.d
```

Put this in `~/.config/pipewire/pipewire.conf.d/10-rates.conf`:

```conf
context.properties = {
    default.clock.allowed-rates = [ 44100 48000 88200 96000 176400 192000 352800 384000 ]
}
```

Put this in `~/.config/wireplumber/wireplumber.conf.d/51-usb-dac-bitperfect.conf`, or update your existing Magivant rule:

```conf
monitor.alsa.rules = [
  {
    matches = [
      { node.name = "~alsa_output.usb-.*MAGIVANT.*" }
    ]
    actions = {
      update-props = {
        audio.allowed-rates = [ 44100 48000 88200 96000 176400 192000 352800 384000 ]
        node.pause-on-idle = true
      }
    }
  }
]
```

Use `update-props`, not `update-properties`. Avoid a fixed `audio.rate = 44100` in the DAC rule. Confirm the device name matches with `wpctl status` and `wpctl inspect <sink-id>`.

Reload the audio services to load the configuration. This briefly interrupts playback; reopen the music player afterward. On distributions using systemd user services:

```bash
systemctl --user restart pipewire.service pipewire-pulse.service wireplumber.service
```

Only restart `pipewire-pulse.service` if it is installed and in use. On systems using another service manager, restart PipeWire and its session manager using that manager, or log out and back in if they are started by your desktop session.

### PipeWire: make a player request its stream's rate (cliamp example)

Allowed rates alone may not switch the graph while other streams, including audio monitors, keep it busy. For `cliamp`, create the client configuration directory:

```bash
mkdir -p ~/.config/pipewire/client.conf.d
```

Put this in `~/.config/pipewire/client.conf.d/10-cliamp-follow-sample-rate.conf`:

```conf
stream.rules = [
  {
    matches = [
      { node.name = "alsa_playback.cliamp" }
    ]
    actions = {
      update-props = {
        node.force-rate = 0
      }
    }
  }
]
```

Restart `cliamp` to load the client rule. PipeWire's ALSA plugin and some native clients use `client-rt.conf`; if the rule is absent from `wpctl inspect <stream-id>`, create `~/.config/pipewire/client-rt.conf.d/` and place the same fragment there as well. Other players may use different node names or their own output settings: inspect their stream with `wpctl` before adapting the match. A client rule does not automatically apply to players connected through the PulseAudio compatibility server.

Here, `node.force-rate = 0` follows the denominator of the stream's `node.rate` (for example `1/96000`). This differs from the global metadata setting `clock.force-rate = 0`, which releases a forced rate. The rule follows the rate requested by the player; it cannot recover the original file rate if the player has already resampled it. Forcing a stream's rate can also cause other linked streams to resample and briefly interrupt audio when rates change.

This procedure was verified locally on Arch Linux with PipeWire and WirePlumber using 96 kHz and 44.1 kHz streams: both ALSA `hw_params` and USB clock feedback changed accordingly. Other distributions using the same audio stack can use the same configuration, but have not all been tested. Recheck the actual hardware rate during playback. Matching rates alone does not guarantee bit-perfect audio; software volume, mixing, and player processing can still alter samples. These settings are optional user configuration and are not installed by any of the application packages.

### Standalone PulseAudio

For PulseAudio 11 or newer, merge this setting into `~/.config/pulse/daemon.conf` (or the corresponding directory under `XDG_CONFIG_HOME`):

```conf
avoid-resampling = yes
```

Restart PulseAudio using your distribution's user service manager, or log out and back in. Stop other playback and recording streams, then start the player again and recheck ALSA `hw_params`. PulseAudio attempts to use a supported application rate when possible; concurrent streams and other daemon settings can still require resampling. This option does not configure PipeWire's PulseAudio compatibility server.

### Direct ALSA playback

In a player that supports ALSA output, select the Magivant hardware device, such as `hw:CARD=MAGIVANT,DEV=0`, and enable the player's native sample rate or exclusive output mode. Use `aplay -l` to find the actual card ID; `MAGIVANT` is an example. A hardware device may be busy if PipeWire, PulseAudio, or another player is holding it open. Release that device through the active audio server before trying exclusive playback.

Direct hardware output bypasses the audio server's mixer, but the player can still resample internally. Check `hw_params` during playback to confirm the requested rate reaches the DAC.

References: [PipeWire sample rate properties](https://docs.pipewire.org/page_man_pipewire-props_7.html), [PipeWire client stream rules](https://docs.pipewire.org/page_man_pipewire-client_conf_5.html), [WirePlumber ALSA rules](https://pipewire.pages.freedesktop.org/wireplumber/daemon/configuration/alsa.html), and [PulseAudio's avoid-resampling option](https://wiki.freedesktop.org/www/Software/PulseAudio/Notes/11.0/).

## Distribution packages

Build a Debian package on Debian or Ubuntu with `dpkg-deb` installed:

```bash
./gradlew :desktopApp:packageDeb
```

Build an RPM package on Fedora, openSUSE, or another RPM-based distribution with `rpmbuild` installed:

```bash
./gradlew :desktopApp:packageRpm
```

The Compose Desktop packaging tasks are host-native, so create each package on the matching Linux environment. Debian and RPM packages do not install the udev rule; run the supplied script on the target system and reconnect the DAC. The Arch package installs the rule in the system udev rules directory.

For Arch Linux, build the included package recipe:

```bash
cd linux
makepkg -si
```

The PKGBUILD supports `x86_64` and `aarch64`, builds the same app image, installs a launcher and application icon, and places the udev rule in `/usr/lib/udev/rules.d/`. It requires `jdk21-openjdk` to build.
