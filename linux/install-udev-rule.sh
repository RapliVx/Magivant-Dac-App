#!/usr/bin/env sh
set -eu

script_dir="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
rule="$script_dir/70-magivant-dac.rules"
destination="/etc/udev/rules.d/70-magivant-dac.rules"

if [ ! -r "$rule" ]; then
    printf 'Cannot read the Magivant DAC udev rule: %s\n' "$rule" >&2
    exit 1
fi

run_privileged() {
    if [ "$(id -u)" -eq 0 ]; then
        "$@"
    elif command -v sudo >/dev/null 2>&1; then
        sudo "$@"
    elif command -v doas >/dev/null 2>&1; then
        doas "$@"
    elif command -v pkexec >/dev/null 2>&1; then
        pkexec "$@"
    else
        printf 'Root privileges are required (sudo, doas, or pkexec not found).\n' >&2
        exit 1
    fi
}

find_udevadm() {
    if command -v udevadm >/dev/null 2>&1; then
        command -v udevadm
    elif [ -x /sbin/udevadm ]; then
        printf '/sbin/udevadm\n'
    elif [ -x /usr/sbin/udevadm ]; then
        printf '/usr/sbin/udevadm\n'
    else
        return 1
    fi
}

run_privileged mkdir -p /etc/udev/rules.d
run_privileged cp "$rule" "$destination"
run_privileged chmod 0644 "$destination"

if udevadm_bin="$(find_udevadm)"; then
    run_privileged "$udevadm_bin" control --reload-rules
    run_privileged "$udevadm_bin" trigger --subsystem-match=usb
    printf 'Installed the udev rule. Unplug and reconnect the DAC before launching Magivant DAC.\n'
else
    printf 'Installed %s, but udevadm was not found. Reload udev rules manually or reboot before connecting the DAC.\n' "$destination"
fi
