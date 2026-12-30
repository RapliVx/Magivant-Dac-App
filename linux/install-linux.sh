#!/usr/bin/env sh
set -eu

script_dir="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
mode="user"
install_udev=0

usage() {
    cat <<'EOF'
Usage: install-linux.sh [--user | --system] [--udev] [--help]

Installs the Magivant DAC Linux desktop application, launcher, icon, and
desktop entry on any glibc-based Linux distribution.

Options:
  --user    Install for the current user under ~/.local (default, no root)
  --system  Install system-wide under /opt and /usr/local
  --udev    Also install 70-magivant-dac.rules for USB DAC access
  --help    Show this help text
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
        --udev)
            install_udev=1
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

find_app_image() {
    if [ -x "$script_dir/magivant-dac/bin/magivant-dac" ]; then
        printf '%s\n' "$script_dir/magivant-dac"
    elif [ -x "$script_dir/../desktopApp/build/compose/binaries/main/app/magivant-dac/bin/magivant-dac" ]; then
        printf '%s\n' "$script_dir/../desktopApp/build/compose/binaries/main/app/magivant-dac"
    else
        return 1
    fi
}

find_svg_icon() {
    if [ -r "$script_dir/magivant-dac.svg" ]; then
        printf '%s\n' "$script_dir/magivant-dac.svg"
    elif [ -r "$script_dir/../desktopApp/src/main/resources/magivant-dac.svg" ]; then
        printf '%s\n' "$script_dir/../desktopApp/src/main/resources/magivant-dac.svg"
    else
        return 1
    fi
}

app_image="$(find_app_image)" || {
    printf 'Cannot find built magivant-dac app image. Run ./gradlew :desktopApp:createDistributable first or extract the release tarball.\n' >&2
    exit 1
}
png_icon="$app_image/lib/magivant-dac.png"

if [ "$mode" = "system" ]; then
    app_dir="/opt/magivant-dac"
    bin_dir="/usr/local/bin"
    data_root="/usr/share"
    run_cmd="run_privileged"
else
    data_home="${XDG_DATA_HOME:-$HOME/.local/share}"
    app_dir="$data_home/magivant-dac"
    bin_dir="$HOME/.local/bin"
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
svg_dir="$hicolor_dir/scalable/apps"
png_dir="$hicolor_dir/512x512/apps"

tmp_dir="$(mktemp -d)"
trap 'rm -rf "$tmp_dir"' EXIT

cat > "$tmp_dir/magivant-dac" <<EOF
#!/usr/bin/env sh
exec "$app_dir/bin/magivant-dac" "\$@"
EOF
chmod 0755 "$tmp_dir/magivant-dac"

cat > "$tmp_dir/magivant-dac.desktop" <<EOF
[Desktop Entry]
Type=Application
Name=Magivant DAC
Comment=Control your Magivant USB DAC
Icon=magivant-dac
Exec=$bin_dir/magivant-dac
Terminal=false
StartupWMClass=magivant-dac
StartupNotify=true
Categories=AudioVideo;Audio;
EOF
chmod 0644 "$tmp_dir/magivant-dac.desktop"

exec_cmd rm -rf "$app_dir"
exec_cmd mkdir -p "$app_dir" "$bin_dir" "$applications_dir" "$svg_dir" "$png_dir"
exec_cmd cp -a "$app_image/." "$app_dir/"
exec_cmd cp "$tmp_dir/magivant-dac" "$bin_dir/magivant-dac"
exec_cmd chmod 0755 "$bin_dir/magivant-dac"
exec_cmd cp "$tmp_dir/magivant-dac.desktop" "$applications_dir/magivant-dac.desktop"
exec_cmd chmod 0644 "$applications_dir/magivant-dac.desktop"

if svg_icon="$(find_svg_icon)"; then
    exec_cmd cp "$svg_icon" "$svg_dir/magivant-dac.svg"
    exec_cmd chmod 0644 "$svg_dir/magivant-dac.svg"
fi

if [ -r "$png_icon" ]; then
    exec_cmd cp "$png_icon" "$png_dir/magivant-dac.png"
    exec_cmd chmod 0644 "$png_dir/magivant-dac.png"
    if [ "$mode" = "system" ]; then
        exec_cmd mkdir -p /usr/share/pixmaps
        exec_cmd cp "$png_icon" /usr/share/pixmaps/magivant-dac.png
        exec_cmd chmod 0644 /usr/share/pixmaps/magivant-dac.png
    fi
fi

if command -v gtk-update-icon-cache >/dev/null 2>&1; then
    exec_cmd gtk-update-icon-cache -f -t "$hicolor_dir" >/dev/null 2>&1 || true
fi
if command -v update-desktop-database >/dev/null 2>&1; then
    exec_cmd update-desktop-database "$applications_dir" >/dev/null 2>&1 || true
fi

if [ "$install_udev" -eq 1 ]; then
    sh "$script_dir/install-udev-rule.sh"
fi

printf 'Installed Magivant DAC (%s mode).\n' "$mode"
printf 'Launcher: %s/magivant-dac\n' "$bin_dir"
printf 'Desktop entry: %s/magivant-dac.desktop\n' "$applications_dir"
