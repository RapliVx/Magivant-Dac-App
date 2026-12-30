#!/usr/bin/env bash
set -euo pipefail

script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
repo_root="$(cd -- "$script_dir/.." && pwd)"

app_image="${1:-$repo_root/desktopApp/build/compose/binaries/main/app/magivant-dac}"
version="${2:-3.7.0}"
arch="${3:-$(uname -m)}"
output_dir="${4:-$script_dir}"
appimagetool_bin="${5:-appimagetool}"

if [[ ! -x "$app_image/bin/magivant-dac" ]]; then
    printf 'App image not found or missing executable: %s/bin/magivant-dac\n' "$app_image" >&2
    exit 1
fi

if ! command -v "$appimagetool_bin" >/dev/null 2>&1 && [[ ! -x "$appimagetool_bin" ]]; then
    printf 'appimagetool not found or not executable: %s\n' "$appimagetool_bin" >&2
    exit 1
fi

mkdir -p "$output_dir"
work_dir="$(mktemp -d)"
trap 'rm -rf "$work_dir"' EXIT

appdir="$work_dir/Magivant-DAC.AppDir"
mkdir -p \
    "$appdir/usr/lib/magivant-dac" \
    "$appdir/usr/share/icons/hicolor/scalable/apps" \
    "$appdir/usr/share/icons/hicolor/512x512/apps"

cp -a "$app_image/." "$appdir/usr/lib/magivant-dac/"

cat > "$appdir/AppRun" <<'APPRUN'
#!/usr/bin/env sh
HERE="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
exec "$HERE/usr/lib/magivant-dac/bin/magivant-dac" "$@"
APPRUN
chmod 0755 "$appdir/AppRun"

cat > "$appdir/magivant-dac.desktop" <<'DESKTOP'
[Desktop Entry]
Type=Application
Name=Magivant DAC
Comment=Control your Magivant USB DAC
Icon=magivant-dac
Exec=magivant-dac
Terminal=false
StartupWMClass=magivant-dac
StartupNotify=true
Categories=AudioVideo;Audio;
DESKTOP

cp "$app_image/lib/magivant-dac.png" "$appdir/magivant-dac.png"
ln -sfn "magivant-dac.png" "$appdir/.DirIcon"
cp "$repo_root/desktopApp/src/main/resources/magivant-dac.svg" \
    "$appdir/usr/share/icons/hicolor/scalable/apps/magivant-dac.svg"
cp "$app_image/lib/magivant-dac.png" \
    "$appdir/usr/share/icons/hicolor/512x512/apps/magivant-dac.png"

out_file="$output_dir/Magivant-DAC-Linux-${arch}-${version}.AppImage"
ARCH="$arch" "$appimagetool_bin" --appimage-extract-and-run "$appdir" "$out_file"
chmod 0755 "$out_file"
printf 'Created AppImage: %s\n' "$out_file"
