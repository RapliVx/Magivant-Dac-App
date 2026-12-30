#!/usr/bin/env sh
set -eu

mode="user"

usage() {
    cat <<'EOF'
Usage: uninstall-linux.sh [--user | --system] [--help]

Removes the Magivant DAC Linux desktop application, launcher, icons, and
desktop entry installed by install-linux.sh.
EOF
}

while [ "$#" -gt 0 ]; do
    case "$1" in
        --user)
            mode="user"
            ;;
        --system)
            mode="system"
            ;;
        --help|-h)
            usage
            exit 0
            ;;
        *)
            printf 'Unknown option: %s\n' "$1" >&2
            usage >&2
            exit 1
            ;;
    esac
    shift
done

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

if [ "$mode" = "system" ]; then
    app_dir="/opt/magivant-dac"
    bin_path="/usr/local/bin/magivant-dac"
    data_root="/usr/share"
    run_cmd="run_privileged"
else
    data_home="${XDG_DATA_HOME:-$HOME/.local/share}"
    app_dir="$data_home/magivant-dac"
    bin_path="$HOME/.local/bin/magivant-dac"
    data_root="$data_home"
    run_cmd=""
fi

exec_cmd() {
    if [ -n "$run_cmd" ]; then
        "$run_cmd" "$@"
    else
        "$@"
    fi
}

applications_dir="$data_root/applications"
hicolor_dir="$data_root/icons/hicolor"

exec_cmd rm -rf "$app_dir"
exec_cmd rm -f "$bin_path"
exec_cmd rm -f "$applications_dir/magivant-dac.desktop"
exec_cmd rm -f "$hicolor_dir/scalable/apps/magivant-dac.svg"
exec_cmd rm -f "$hicolor_dir/512x512/apps/magivant-dac.png"
if [ "$mode" = "system" ]; then
    exec_cmd rm -f /usr/share/pixmaps/magivant-dac.png
fi

if command -v gtk-update-icon-cache >/dev/null 2>&1; then
    exec_cmd gtk-update-icon-cache -f -t "$hicolor_dir" >/dev/null 2>&1 || true
fi
if command -v update-desktop-database >/dev/null 2>&1; then
    exec_cmd update-desktop-database "$applications_dir" >/dev/null 2>&1 || true
fi

printf 'Uninstalled Magivant DAC (%s mode).\n' "$mode"
