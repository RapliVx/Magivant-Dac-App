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
    run_privileged "$udevadm_bin" control --reload-rules 2>/dev/null || run_privileged "$udevadm_bin" control --reload 2>/dev/null || true
    run_privileged "$udevadm_bin" trigger --action=change --subsystem-match=usb --attr-match=idVendor=2fc6 2>/dev/null || run_privileged "$udevadm_bin" trigger --subsystem-match=usb 2>/dev/null || true
    run_privileged "$udevadm_bin" settle --timeout=3 2>/dev/null || true
fi

for dev in /sys/bus/usb/devices/*; do
    [ -r "$dev/idVendor" ] && [ -r "$dev/idProduct" ] || continue
    vid=$(cat "$dev/idVendor" 2>/dev/null || true)
    pid=$(cat "$dev/idProduct" 2>/dev/null || true)
    if [ "$vid" = "2fc6" ] && { [ "$pid" = "f13a" ] || [ "$pid" = "f13b" ]; }; then
        bus=$(cat "$dev/busnum" 2>/dev/null || true)
        num=$(cat "$dev/devnum" 2>/dev/null || true)
        if [ -n "$bus" ] && [ -n "$num" ]; then
            node=$(printf '/dev/bus/usb/%03d/%03d' "$bus" "$num")
            [ -e "$node" ] && run_privileged chmod 0666 "$node" 2>/dev/null || true
        fi
    fi
done

if find_udevadm >/dev/null 2>&1; then
    printf 'Installed the universal udev rule and applied permissions for connected Magivant DAC devices.\n'
else
    printf 'Installed %s and applied permissions for connected devices. Reload udev rules manually or reboot if udev is not installed.\n' "$destination"
fi
