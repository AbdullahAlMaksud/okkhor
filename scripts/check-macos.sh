#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export MACOSX_DEPLOYMENT_TARGET=13.0
cargo build --locked --release -p okkhor-engine --no-default-features
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
export HOME="$tmp"
clang++ -std=c++17 -Wall -Wextra -Werror -O2 -fobjc-arc -Wl,-dead_strip \
  native/macos/{test,Controller,Candidates}.mm "${CARGO_TARGET_DIR:-target}/release/libokkhor_engine.a" \
  -framework AppKit -framework InputMethodKit -framework Carbon -o "$tmp/test"
"$tmp/test"
