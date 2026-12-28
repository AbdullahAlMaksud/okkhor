# Working on Okkhor

Start with stable Rust, Cargo, Git and a C++ compiler. Only Windows and frontend development require Node.js 22+ and npm. Run commands from the repository root.

## Platform projects

Run the command for your target from the repository root on a compatible build host. The npm shortcuts dispatch to the same projects. Android builds independently of Cargo and the desktop release.

| Project | Direct build | Shortcut |
| --- | --- | --- |
| [Android](android/README.md) | From `android` run `sh gradlew :app:assemblePreview :app:typingTest :app:lintPreview` or use `gradlew.bat` on Windows | `npm run build:android` |

Android uses the shared typing tables and word data at build time. Its microphone permissions and on-device speech service belong to the Android app.

## Project layout

| Directory | Responsibility |
| --- | --- |
| ui | React, TypeScript, themes, app logo, keyboard reference |
| android | Native input method, settings, voice keyboard and Android tests |
| engine | National Unicode table, phonetic parsing, suggestions, SQLite preferences, voice IPC client and native C interface |
| desktop | Tauri windows, tray, credentials, audio capture and transcription |
| native/windows | Portable helper, isolated input tests and experimental TSF service |
| native/linux | IBus engine, GNOME extension and legacy Fcitx 5 source |
| native/macos | InputMethodKit controller, suggestion panel and isolated input tests |
| docs | Static bilingual GitHub Pages site |

## Windows x64

Use NSIS 3, PowerShell 7, LLVM-MinGW and the x86_64-pc-windows-gnu Rust toolchain. Ensure g++, clang, windres and rustup are on PATH. The Windows build uses rust-lld. The script also recognizes LLVM-MinGW under %LOCALAPPDATA%\OkkhorBuild. Install WebView2 Runtime for the UI. Save any open scratchpad, exit Okkhor from the tray and run the following.

    rustup toolchain install stable-x86_64-pc-windows-gnu
    $env:RUSTUP_TOOLCHAIN = "stable-x86_64-pc-windows-gnu"
    npm ci
    ./scripts/windows.ps1 -TestUI

The Windows build produces Setup, Portable and Folder ZIP keyboard packages plus the independent Okkhor-Voice-x64.exe installer. Keep the core file list in native/windows/package.nsi and the voice file list in native/windows/voice.nsi. The smoke build uses a simulated voice worker. Verify a real installation with `Okkhor.exe --check-voice` (exit 0 with Voice, 12 if unavailable). A manual run with `test_windows` enabled verifies the portable runtime and a per-user install, reinstall and uninstall on a disposable runner. The optional `-Cuda` switch downloads an additional local runtime. Keep signing certificates and personal models out of the build tree. No Authenticode certificate is configured.

## Linux IBus x86-64

On Ubuntu 24.04 with stable Rust installed, run from the project root.

    sudo apt install build-essential cmake pkg-config libibus-1.0-dev ibus dpkg-dev zip unzip libglib2.0-bin
    cargo test --locked --release -p okkhor-engine --no-default-features
    bash scripts/linux.sh
    (cd build/linux && sha256sum -c SHA256SUMS.txt)
    bash scripts/check-ibus-zip.sh

For isolated typing tests install `ibus-gtk4 xvfb xauth xdotool x11-utils dbus-x11 xclip gnome-text-editor libglib2.0-bin` and run `python3 scripts/check-linux-input.py --ibus build/linux/okkhor-ibus_amd64.deb`. This extracts the component to a temporary profile and uses Xvfb. Also check GNOME Wayland manually. Use separate, clean systems to test installation and migration. The DEB and ZIP include the same IBus executable and no desktop or speech runtime.

Edit `engine/national.json` for both the Rust engine and Windows scratchpad. Verify key sequences against the [documented sources](THIRD-PARTY.md) and update `engine/src/national.rs` and the packaged typing tests together.

## macOS

Use stable Rust and Xcode Command Line Tools with the macOS 26 SDK or later. The app itself runs on macOS 13 or later.

    bash scripts/macos.sh
    bash scripts/check-macos.sh

The tests use a temporary home and do not register an input source. For a universal ZIP, run `bash scripts/macos.sh --universal` with both `aarch64-apple-darwin` and `x86_64-apple-darwin` Rust targets installed. Set `OKKHOR_SIGN_ID` to sign with a Developer ID. The default is ad hoc. Verify the ZIP in `build/macos` with `shasum -a 256 -c SHA256SUMS-macOS.txt`.

## Keyboard reference

When either layout changes, sync `engine/national.json` and `ui/keymap.json` to the corresponding files in `docs/assets/`. On Ubuntu install `fonts-noto-core fonts-noto-mono poppler-utils` and use a virtual environment with `reportlab==4.4.10` and `uharfbuzz==0.57.0`. Run `python3 scripts/typing-guide.py`, render the four pages with `pdftoppm -png output/pdf/Okkhor-Layout-BN.pdf /tmp/okkhor-page`, and review Bengali conjuncts and punctuation before copying the result to `docs/Okkhor-Layout-BN.pdf`. The package script copies this exact file into the release and hashes it alongside the two installers.

## Automatic releases

Pushing a release change to `main` queues both Linux and Windows. Manual runs can opt in to Windows packaging. Pull requests and manual runs build and test without publishing. Only the release job has permission to write repository contents. It publishes the tested commit after Windows, macOS, Ubuntu, Debian and Fedora checks succeed, then the site job uploads `docs` with the signed repository. A separate GitHub Pages job checks the uploaded artifact ID and name before deploying. If only deployment fails, re-run the failed job to reuse that upload while it is still available.

The workflow uses the higher of the version in `package.json` and the next patch after the latest stable `vX.Y.Z` tag. It stamps both runners with the same version without pushing another commit. To reproduce a tagged build locally, run `node scripts/release-version.mjs X.Y.Z` before building. A rerun of an already published commit keeps its downloads. To start a new minor or major series, run that command with the intended version and commit the updated metadata.

Pushes to `codex/ibus-national-packaging` test Linux only, with Windows and publication disabled. Run `bash scripts/check-ibus-distro.sh debian` or `bash scripts/check-ibus-distro.sh fedora` after packaging to test in disposable Debian 13 or Fedora 44 containers. The tests install, reinstall and remove the ZIP on both distributions and the DEB on Debian. Release builds publish the IBus DEB, ZIP, Bengali typing guide and `SHA256SUMS.txt` alongside the Windows setup, portable EXE, folder ZIP, optional voice installer and `SHA256SUMS-Windows.txt`, plus the macOS ZIP and `SHA256SUMS-macOS.txt`. GitHub CLI downloads and verifies all eleven assets after publication. The site job verifies the pinned v0.2.0 Flatpak bundle before rebuilding its signed repository at the existing address with the existing signing secret. No new Flatpak version is built. For the archived toolchain see [v0.2.0](https://github.com/AbdullahAlMaksud/okkhor/blob/v0.2.0/CONTRIBUTING.md).

## Checks and pull requests

- Run **npm ci**, **npm run build** and **cargo test --workspace --locked**. The frontend build generates the app and tray icons from ui/okkhor.svg and ui/english.svg. See [artwork exports](desktop/art/README.md) for the paper-cut scene, icons and toolbar. The smoke feature uses test storage and simulated dictation. Never distribute a smoke build.
- Test a short word one key at a time, then test fast typing, candidate switching, Backspace, Escape, clicking between fields, password exclusion and a language change. Report the target application and OS version. Never attach private text, API keys or personal recordings.
- Changes to ui/keymap.json must pass the parser test in engine/tests/keymap.rs. Sync docs/assets/keymap.json and check the site in English and Bengali. For new icons also copy ui/okkhor.svg to docs/assets.
- Preview the site using **npx vite docs --host 127.0.0.1**. The Pages job deploys **docs** after publication. Release links and checksum filenames must match the published assets.
- For offline voice evaluation use **node scripts/benchmark.mjs CLI MODEL DEV_TSV WAV_DIRECTORY 100** with a local Bengali FLEURS dev set. Keep per-utterance JSONL output private. The two hardware-dependent audio tests are ignored by default.
- In a pull request describe the change, test coverage and known limitations. Include synthetic UI screenshots when helpful. Use the issue tracker for reproducible problems without posting sensitive data.
