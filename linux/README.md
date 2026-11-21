# Linux desktop build

The Linux desktop app is a separate Compose Desktop application. Its controls and preset format use the shared Kotlin module, while USB communication uses libusb through usb4java. Android remains in the `app` module.

The first native builds support Linux `x86_64` and `AArch64` (ARM64). Build on the same CPU architecture as the package you intend to distribute; the Gradle packaging tasks do not cross-compile. The app image includes its JVM runtime and the usb4java native library, including libusb. Linux still needs its normal graphical desktop libraries at runtime.

## Build and run

Use JDK 21. The Linux desktop tasks do not require the Android SDK:

```bash
./gradlew :desktopApp:run
```

To create a self-contained Linux application image without an installer:

```bash
./gradlew :desktopApp:createDistributable
```

The app image is written under `desktopApp/build/compose/binaries/main/app/`. It can be copied to `/opt` or another location and launched from its `bin/` directory. The app image bundles a JVM, so an end-user Java installation is not required.

## Install the DAC USB permission rule

The app recognizes Magivant DAC IDs `2FC6:F13A` and `2FC6:F13B`. Linux requires a udev permission rule before a regular desktop user can access the USB control interface. On a system with `sudo` and `udevadm`, run:

```bash
bash linux/install-udev-rule.sh
```

For a GitHub release, download and extract the matching `Magivant-DAC-Linux-<architecture>-USB-access.tar.gz`, then run `bash install-udev-rule.sh` from the extracted folder.

Then unplug and reconnect the DAC. The rule grants access to the active logged-in user through the `uaccess` tag. Systems without a logind-compatible session manager may need an administrator to adapt the rule to their local USB access group. Audio playback itself remains managed by the system audio stack (ALSA, PipeWire, or PulseAudio); this app only changes DAC hardware settings.

## PCM sample rate stays at 44.1 kHz on Arch Linux

The app displays the DAC's stream status. A 96 kHz music file can still reach the DAC at 44.1 kHz if PipeWire resamples it. Check the actual ALSA playback rate while music is playing:

```bash
grep -H . /proc/asound/card*/usbid
```

Find the card whose USB ID is `2fc6:f13a` or `2fc6:f13b`, then substitute its number for `N`:

```bash
cat /proc/asound/cardN/pcm0p/sub0/hw_params
cat /proc/asound/cardN/stream0
```

For 96 kHz playback, `hw_params` should contain `rate: 96000 (96000/1)`. The USB stream's `Momentary freq` may differ slightly, for example `96001 Hz`, because of clock feedback. The `Rates:` list describes supported rates, not the currently playing rate. `closed` means the PCM device is not open.

### Allow the DAC to use different rates

On PipeWire with WirePlumber 0.5, create these directories:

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

Restart the audio services to load the configuration. This briefly interrupts playback; reopen the music player afterward:

```bash
systemctl --user restart pipewire.service pipewire-pulse.service wireplumber.service
```

### Make cliamp request its stream's rate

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

Restart `cliamp` to load the client rule. PipeWire's ALSA plugin and some native clients use `client-rt.conf`; if the rule is absent from `wpctl inspect <stream-id>`, place the same fragment in `~/.config/pipewire/client-rt.conf.d/` as well.

Here, `node.force-rate = 0` follows the denominator of the stream's `node.rate` (for example `1/96000`). This differs from the global metadata setting `clock.force-rate = 0`, which releases a forced rate. The rule follows the rate requested by the player; it cannot recover the original file rate if the player has already resampled it. Forcing a stream's rate can also cause other linked streams to resample and briefly interrupt audio when rates change.

The local Arch setup was verified with 96 kHz and 44.1 kHz streams: both ALSA `hw_params` and USB clock feedback changed accordingly. Recheck these values during playback. Matching rates alone does not guarantee bit-perfect audio; software volume, mixing, and player processing can still alter samples. These settings are optional user configuration and are not installed by the Arch package.

References: [PipeWire sample rate properties](https://docs.pipewire.org/page_man_pipewire-props_7.html), [PipeWire client stream rules](https://docs.pipewire.org/page_man_pipewire-client_conf_5.html), and [WirePlumber ALSA rules](https://pipewire.pages.freedesktop.org/wireplumber/daemon/configuration/alsa.html).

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
