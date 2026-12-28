#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
app="$HOME/Library/Input Methods/Okkhor.app"
mkdir -p "$(dirname "$app")"
if [[ -L "$app" ]] || { [[ -e "$app" ]] && [[ $(plutil -extract CFBundleIdentifier raw "$app/Contents/Info.plist") != org.okkhor.inputmethod.Okkhor ]]; }; then
  echo "$app is not Okkhor. Nothing was changed."
  exit 1
fi
stage=$(mktemp -d "$(dirname "$app")/.okkhor.XXXXXX")
trap 'rm -rf "$stage"' EXIT
ditto Okkhor.app "$stage/Okkhor.app"
if [[ -e "$app" ]]; then
  ps -axww -o pid=,comm= | while read -r pid path; do
    if [[ "$path" == "$app/Contents/MacOS/Okkhor" ]]; then kill "$pid"; fi
  done
  # Not the Trash: uninstaller apps watch it and offer to delete the dictionary too.
  rm -rf "$app"
fi
mv "$stage/Okkhor.app" "$app"
"$app/Contents/MacOS/Okkhor" --register
echo "In System Settings > Keyboard > Text Input > Edit, click +, choose Bangla and add Bangla (Okkhor) to type by sound."
echo "Bangla (BD) is the National layout. Add it only if you use that layout."
echo "If they are missing, reopen that list, then try logging out and back in."
open "x-apple.systempreferences:com.apple.Keyboard-Settings.extension"
