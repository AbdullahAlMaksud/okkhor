#!/usr/bin/env bash
# Runs the real install and uninstall scripts on a stand-in app in a temporary home.
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(cd "$(mktemp -d)" && pwd -P)
trap 'rm -rf "$tmp"' EXIT
export HOME="$tmp/home"
app="$HOME/Library/Input Methods/Okkhor.app"
data="$HOME/Library/Application Support/Okkhor/keyboard.sqlite3"
mkdir -p "$HOME/.Trash" "$(dirname "$data")" "$tmp/bin" "$tmp/zip/Okkhor.app/Contents/MacOS"
echo words > "$data"
printf '#!/bin/sh\n' > "$tmp/bin/open"
chmod +x "$tmp/bin/open"
export PATH="$tmp/bin:$PATH"
cp native/macos/{install,uninstall}.command "$tmp/zip/"
echo 'int sleep(int); int main(int n, char **a) { return n > 1 ? 0 : sleep(60); }' |
  clang -x c - -o "$tmp/zip/Okkhor.app/Contents/MacOS/Okkhor"
plist="$tmp/zip/Okkhor.app/Contents/Info.plist"
release() {
  plutil -create xml1 "$plist"
  plutil -insert CFBundleIdentifier -string "${2:-org.okkhor.inputmethod.Okkhor}" "$plist"
  plutil -insert CFBundleVersion -string "$1" "$plist"
}
install() { "$tmp/zip/install.command" >/dev/null 2>&1; }
installed() { plutil -extract CFBundleVersion raw "$app/Contents/Info.plist"; }
expect() { [ "$(installed)" = "$1" ]; }
clean() { [[ -z $(ls -A "$HOME/.Trash") && $(ls -A "$(dirname "$app")") == Okkhor.app && $(<"$data") == words ]]; }

release 1; install; expect 1; clean
"$app/Contents/MacOS/Okkhor" & old=$!
release 2; install; expect 2; clean
if wait "$old" 2>/dev/null; then echo "The old keyboard was still running"; exit 1; fi

mv "$tmp/zip/Okkhor.app" "$tmp/kept"
if install; then echo "Installed without an app"; exit 1; fi
expect 2; clean
mv "$tmp/kept" "$tmp/zip/Okkhor.app"

plutil -replace CFBundleIdentifier -string com.example.other "$app/Contents/Info.plist"
if install; then echo "Replaced a different app"; exit 1; fi
expect 2; clean
if "$tmp/zip/uninstall.command" >/dev/null; then echo "Removed a different app"; exit 1; fi
expect 2; clean
plutil -replace CFBundleIdentifier -string org.okkhor.inputmethod.Okkhor "$app/Contents/Info.plist"

"$tmp/zip/uninstall.command" >/dev/null
[ ! -e "$app" ]
[ "$(ls "$HOME/.Trash" | wc -l)" -eq 1 ]
[ "$(<"$data")" = words ]

mkdir "$tmp/elsewhere"
ln -s "$tmp/elsewhere" "$app"
if install; then echo "Followed a link"; exit 1; fi
[ -L "$app" ]
echo "install, update and uninstall keep the dictionary"
