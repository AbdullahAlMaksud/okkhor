#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
app="$HOME/Library/Input Methods/Okkhor.app"
mkdir -p "$(dirname "$app")"
[[ ! -L "$app" ]]
if [[ -e "$app" ]]; then
  ./uninstall.command
fi
ditto Okkhor.app "$app"
"$app/Contents/MacOS/Okkhor" --register
echo "In System Settings > Keyboard > Text Input > Edit, click +, choose Bangla and add Bangla (Okkhor) to type by sound."
echo "Bangla (BD) is the National layout. Add it only if you use that layout."
echo "If they are missing, reopen that list, then try logging out and back in."
open "x-apple.systempreferences:com.apple.Keyboard-Settings.extension"
