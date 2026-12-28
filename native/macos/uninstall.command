#!/bin/bash
set -euo pipefail
app="$HOME/Library/Input Methods/Okkhor.app"
if [[ -d "$app" ]]; then
  if [[ -L "$app" || $(plutil -extract CFBundleIdentifier raw "$app/Contents/Info.plist") != org.okkhor.inputmethod.Okkhor ]]; then
    echo "$app is not Okkhor. Nothing was changed."
    exit 1
  fi
  ps -axww -o pid=,comm= | while read -r pid path; do
    if [[ "$path" == "$app/Contents/MacOS/Okkhor" ]]; then kill "$pid"; fi
  done
  mv "$app" "$HOME/.Trash/Okkhor-$(date +%s)-$$.app"
fi
echo "Your dictionary remains in $HOME/Library/Application Support/Okkhor/keyboard.sqlite3"
