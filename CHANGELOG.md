# Okkhor release notes

## 0.5.2 · Language icons and toolbar options

- Identify Bangla by a white অ on teal and English by a white A on violet. The Windows opening shows the supplied farmland and mangrove lettering in its original colors across all themes.
- Pick Compact, Small or Normal for the floating toolbar. Choose a row or column for suggestions in the editor and Windows apps.
- Type `,,` for a hasanta in Phonetic. Keep the current word when Chromium reports focus again for the same address field.
- Use the new Windows title bar controls, themed menus, wider sidebar and About page.

## 0.5.1 · Smaller Windows keyboard and optional Okkhor Voice

- Browse the National and Phonetic key maps in the editor. Explore Shift, g combinations and AltGr without changing the active keyboard.
- Fix overlapping letters in the Windows toolbar's বাংলা label and enlarge it across all three themes.
- Reduce Windows package sizes with stripped helper symbols and a compressed transparent Sundarbans splash.
- Install **Okkhor Voice** separately for offline or cloud dictation. One add-on works across all Windows keyboard packages. Existing offline models and dictionary entries stay in the user profile.
- Add a Windows Folder ZIP for one-time extraction. The single-file Portable launcher still supports `/TRAY`.

## 0.5.0 · Windows tray and recovery

- Start the portable edition with `Okkhor-Portable-x64.exe /TRAY` to use the keyboard and native Windows toolbar without opening WebView2. The regular launch shows the Sundarbans opening illustration and editor.
- Keep the current scratchpad text in memory when closing the editor. Save it before exiting or updating. Closing the editor releases its WebView after the draft is received.
- Monitor the phonetic helper and restart it after failures with increasing delays. Recover from stalled focus checks. Start the Windows voice service on first use and bound offline transcription time.
- Use a smaller LZMA dictionary in the portable launcher. See the [Windows test results](benchmarks/WINDOWS-0.5.0.md) and [Bangla instructions](Okkhor-BN.md).
- Linux packages retain the IBus Phonetic and National layouts.

## 0.4.0 · ইঙ্গিত (Ingit)

- Introduce Okkhor's offline Rust suggestion library for both Windows and Linux. Ingit indexes the MIT-licensed OpenBangla word list at build time and ranks exact spellings and completions. Existing personal dictionary entries and direct phonetic typing keep their priority.
- Ship a single Windows portable EXE and a per-user Setup wizard with folder selection, optional shortcuts and safe removal. Both use WebView2. Offline voice models remain separate.
- Test both Windows packages alongside Linux IBus and provide Windows checksums separately so existing Linux verification commands keep working.

## 0.3.2 · Ubuntu installation

- Include the installed size in the DEB so Ubuntu’s graphical installer can validate the package. If v0.3.1 was rejected, download the updated DEB.
- Choose [Linux or Windows](https://abdullahalmaksud.github.io/okkhor/download.html) to see the matching files and installation steps. The Windows preview stays at v0.2.0.

## 0.3.1 · Linux IBus

- Add Bangla (Okkhor) for phonetic typing and Bangla (BD) for the National layout. Keep the old phonetic engine ID and the user's default keyboard.
- Ship the offline Linux IBus engine as a DEB or installer ZIP. Save any open notes before replacing the old desktop DEB.
- Enable Okkhor Suggestions for balanced spacing and your system accent colour. Its preferences offer the optional black panel.
- Download the [Bengali keyboard guide](docs/Okkhor-Layout-BN.pdf) or [install and update with GitHub CLI](README.md#github-cli).

## 0.2.0

- Install the desktop and IBus keyboard together on Ubuntu GNOME. Add Okkhor Phonetic from Settings and switch with Super + Space.
- Show white suggestions on a rounded black panel with the selected spelling in black on white. The scratchpad uses this style on Linux. GNOME users can enable Okkhor Suggestions and Fcitx users can select Okkhor Ink.
- The full DEB now uses IBus. To continue with Fcitx 5, install the separate keyboard plug-in. See the [Linux installation and update guide](https://abdullahalmaksud.github.io/okkhor/#linux).
- Test both packaged input methods in GNOME Text Editor before publishing.

## 0.1.8

- Check the signed installer and update repository against the current GitHub Pages address before deployment. Local desktop and plug-in builds now report 0.1.8.

## 0.1.7

- Use the renamed lowercase GitHub Pages path for downloads, package metadata and signed updates. The Linux guide includes a one-time remote URL fix for previous installs.
- Publish the signed Flatpak repository and Linux guide in a separate deployment job after GitHub lists the uploaded site. A deployment retry can reuse the verified artifact.

## 0.1.6

- Select individual Linux spelling suggestions with a click or the arrow keys. Both DEBs include optional Okkhor light and dark Fcitx themes.
- Updated the scratchpad suggestion strip and kept the active spelling visible while navigating.
- Added a separate Fcitx 5 keyboard DEB for Flatpak and portable users, with installation instructions in Bengali and English.

## 0.1.5

- Fixed deleted phonetic text returning when switching to English in the scratchpad.
- Added a signed Flatpak repository with an install link and updates via GitHub Pages.
- Added Linux typing tests for the packaged Fcitx plug-in and Flatpak editor.

## 0.1.4

- Fixed excess vertical space around the Linux floating toolbar. It stays at 314 × 68 when switching languages.
- Added a Flatpak desktop bundle with the CPU voice runtime and shared preferences for the host Fcitx 5 plug-in.
- Added automatic Windows and Linux builds, package tests, checksums, releases and website deployment on pushes to main.

## 0.1.3

- The toolbar and tray display a green অ for Bengali and a blue A for English.
- Shortcut and microphone menus follow the active theme and support keyboard selection.
- Added a full Ubuntu 24.04 amd64 DEB with Fcitx 5, a portable Linux desktop archive and a repeatable Windows ZIP build.
- Voice downloads the speech model separately. The Windows ZIP is unsigned.

## 0.1.2 · Preview

- Live phonetic composition in the scratchpad and supported Windows edit fields. Backspace revises a draft and Space commits it once.
- A floating toolbar with separate বাংলা and EN buttons, a redesigned অ icon, three appearance options and Noto Serif typography.
- A searchable reference of 119 phonetic examples, validated against the parser.
- Candidate navigation, local dictionary, optional spelling memory, offline speech and optional Groq transcription.
- Linux Fcitx 5 client preedit support. The Debian amd64 package contains the input method only.

The Windows binaries are unsigned. The portable helper depends on the target control and its accessibility support. Custom editors can reject corrections. Windows TSF registration remains experimental. The Linux package was cross-built and has not been tested in a running Linux desktop session. Save scratchpad text before quitting.
