#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export MACOSX_DEPLOYMENT_TARGET=13.0
out=build/macos
app=$out/Okkhor.app
resources=$app/Contents/Resources
bin=$app/Contents/MacOS/Okkhor
version=$(plutil -extract version raw package.json)
archs=("$(uname -m)")
if [[ ${1:-} == --universal ]]; then
  archs=(arm64 x86_64)
  for target in aarch64-apple-darwin x86_64-apple-darwin; do
    if ! rustup target list --installed | grep -qx "$target"; then
      echo "Missing Rust target $target for --universal" >&2
      exit 1
    fi
  done
elif [[ $# != 0 ]]; then
  echo "Usage: bash scripts/macos.sh [--universal]" >&2
  exit 1
fi

mkdir -p "$out"
slices=()
voices=()
for arch in "${archs[@]}"; do
  lib=${CARGO_TARGET_DIR:-target}
  args=(--locked --release -p okkhor-engine --no-default-features)
  if [[ $# != 0 ]]; then
    target=${arch/arm64/aarch64}-apple-darwin
    args+=(--target "$target")
    lib=$lib/$target
  fi
  cargo build "${args[@]}"
  clang++ -arch "$arch" -std=c++17 -Wall -Wextra -Werror -O2 -fobjc-arc -Wl,-dead_strip \
    native/macos/{main,Controller,Candidates,Voice}.mm "$lib/release/libokkhor_engine.a" \
    -framework AppKit -framework InputMethodKit -framework Carbon -o "$out/Okkhor-$arch"
  swiftc -O -target "$arch-apple-macosx13.0" native/macos/voice.swift -o "$out/voice-$arch"
  voices+=("$out/voice-$arch")
  slices+=("$out/Okkhor-$arch")
done

rm -rf "$app"
mkdir -p "$resources" "$(dirname "$bin")"
lipo -create "${slices[@]}" -output "$bin"
voice=$(dirname "$bin")/okkhor-voice
lipo -create "${voices[@]}" -output "$voice"
sed "s/@VERSION@/$version/g" native/macos/Info.plist.in > "$app/Contents/Info.plist"
cp -R native/macos/*.lproj "$resources/"
plutil -lint "$app/Contents/Info.plist" "$resources"/*.lproj/InfoPlist.strings
icons=$out/Okkhor.iconset
mkdir -p "$icons"
for size in 16 32 128 256 512; do
  for scale in 1 2; do
    name=icon_${size}x$size
    if [[ $scale == 2 ]]; then name=$name@2x; fi
    sips -Z "$((size * scale))" desktop/icons/icon.png --out "$icons/$name.png" >/dev/null
  done
done
iconutil -c icns "$icons" -o "$resources/Okkhor.icns"
# macOS tints menu icons by their alpha channel, so the letters are cut out of the tile.
cp native/macos/{Phonetic,National}.pdf "$resources/"
for item in "$voice" "$app"; do
  codesign --force --options runtime --entitlements native/macos/voice.entitlements --sign "${OKKHOR_SIGN_ID:--}" "$item"
done
stage=$(mktemp -d)
trap 'rm -rf "$stage"' EXIT
ditto "$app" "$stage/Okkhor.app"
cp native/macos/*.command "$stage/"
cd "$out"
ditto -c -k --norsrc "$stage" Okkhor-macOS.zip
shasum -a 256 Okkhor-macOS.zip > SHA256SUMS-macOS.txt
