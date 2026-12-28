#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export MACOSX_DEPLOYMENT_TARGET=13.0
cargo build --locked --release -p okkhor-engine --no-default-features
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
bash scripts/check-macos-install.sh
export HOME="$tmp"
clang++ -DOKKHOR_TEST -std=c++17 -Wall -Wextra -Werror -O2 -fobjc-arc -Wl,-dead_strip \
  native/macos/{test,Controller,Candidates,Voice}.mm "${CARGO_TARGET_DIR:-target}/release/libokkhor_engine.a" \
  -framework AppKit -framework InputMethodKit -framework Carbon -o "$tmp/test"
"$tmp/test"
voice=build/macos/Okkhor.app/Contents/MacOS/okkhor-voice
if [[ ! -x $voice || native/macos/voice.swift -nt $voice ]]; then
  voice=$tmp/okkhor-voice
  swiftc -O -target "$(uname -m)-apple-macosx13.0" native/macos/voice.swift -o "$voice"
fi
status=$("$voice" --status </dev/null)
case $status in
  ready)
    say -v Piya -o "$tmp/test.aiff" "আমি বাংলা ভাষায় কথা বলি। আজ আকাশ খুব পরিষ্কার।"
    "$voice" --file "$tmp/test.aiff" </dev/null | grep -E '^final .*[অ-ৱ]'
    ;;
  download|unsupported) echo "skipped: model not installed" ;;
  *) exit 1 ;;
esac
