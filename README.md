# Okkhor · অক্ষর

A Bangla keyboard for Windows, Linux and macOS. Type **ami** with Phonetic or **gfmd** with Bangladesh National to write **আমি**. Typing and suggestions work offline.

**Android preview** · [Build and set up the native Android keyboard](android/README.md) with four Bengali layouts, English, Arabic, Chakma, emoji, key previews and optional on-device dictation.

[বাংলা নির্দেশিকা](Okkhor-BN.md) · [Try it in your browser](https://abdullahalmaksud.github.io/okkhor/#try) · [All downloads](https://abdullahalmaksud.github.io/okkhor/download.html) · [Install with GitHub CLI](#github-cli) · [Build from source](CONTRIBUTING.md)

## Download

| System | Download | Setup |
| --- | --- | --- |
| **Windows** x64 | [Setup](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-Setup-x64.exe) · [Portable](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-Portable-x64.exe) · [Folder ZIP](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-Folder-x64.zip) · [Voice add-on](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-Voice-x64.exe) | [Windows](#windows) |
| **Linux** x86-64 | [Ubuntu / Debian DEB](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/okkhor-ibus_amd64.deb) · [IBus ZIP](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-IBus-x86_64.zip) | [Linux](#linux) |
| **macOS** 13 or later | [ZIP for Apple silicon and Intel](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-macOS.zip) | [macOS](#macos) |

[Typing guide with both key maps · Bengali PDF](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-Layout-BN.pdf) · Checksums for [Windows](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/SHA256SUMS-Windows.txt), [Linux](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/SHA256SUMS.txt) and [macOS](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/SHA256SUMS-macOS.txt)

## Compare platforms

| | Windows | Linux | macOS |
| --- | :---: | :---: | :---: |
| Phonetic and National layouts | ✓ | ✓ | ✓ |
| Offline word suggestions | ✓ | ✓ | ✓ |
| Remembers your spelling choices | ✓ | ✓ | ✓ |
| Suggestions in a row or a column | ✓ | Row | ✓ |
| Voice typing | Offline or cloud, with the add-on | No | On your Mac, macOS 26 or later |
| Writing pad and key map in the app | ✓ | No | No |
| Floating toolbar and color themes | ✓ | No | No |
| Switch language | F12 | Super + Space | Ctrl + Space or 🌐 |
| Installs without an admin password | ✓ | No | ✓ |
| Works on | Windows x64 | Ubuntu 24.04, Debian 13, Fedora 44 | macOS 13+, Apple silicon and Intel |

## Why Okkhor on Linux?

[Try both layouts in your browser](https://abdullahalmaksud.github.io/okkhor/#try) before you install. Use the on-screen keys or your own keyboard, then copy the Bangla text.

- **Switch with Super + Space.** Add `Bangla (Okkhor)` for Phonetic and `Bangla (BD)` for National as separate GNOME input sources. One IBus package supplies both. No extra app or package repository is required.
- **Keep your spelling choices on your computer.** Phonetic suggestions work offline and remember the alternatives you select. The engine skips conversion in fields that apps mark as private, password or PIN.

[ibus-avro](https://linux.omicronlab.com/) offers phonetic typing with dictionary suggestions. [OpenBangla](https://openbangla.org/) also supports more fixed layouts, including Probhat and Munir Optima. If you mainly use Phonetic and National, Okkhor gives you those two layouts with the smallest memory footprint in our test.

| Phonetic engine | Memory after typing (PSS) | Median IBus time per key |
| --- | ---: | ---: |
| Okkhor 0.3.2 | 6.6 MiB | 1.20 ms |
| OpenBangla 2.0.0 | 20.8 MiB | 1.03 ms |
| ibus-avro 1.2+git20230914-3 | 44.2 MiB | 19.53 ms |

We typed the same 60 words with suggestions enabled in six runs per engine on one Ubuntu 26.04 computer. OpenBangla had the shortest median response time. The times measure IBus calls only and exclude screen rendering. [Test setup, ranges and scripts](benchmarks/README.md) · [Raw results](benchmarks/results.jsonl)

## Linux

**Upgrading from the full Okkhor DEB removes the Linux editor, toolbar and voice tools.** Save open notes first. The dictionary stays in your data folder. Use one packaging method at a time. The release build targets Ubuntu 24.04 amd64. Other distributions need compatible GLib, glibc and IBus 1.5.26 or newer.

### Ubuntu and Debian · Install or update

Download `okkhor-ibus_amd64.deb` using the DEB link above.

<details>
<summary>Verify before installing (optional)</summary>

Save [SHA256SUMS.txt](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/SHA256SUMS.txt) from the same release in the same folder. Open a terminal there and run this check. Only proceed if you see `OK`.

```sh
grep -E '^[0-9a-f]{64}  okkhor-ibus_amd64\.deb$' SHA256SUMS.txt | sha256sum -c -
```

</details>

**Double-click the DEB** and choose **Install** in your software installer. Or open a terminal in the folder containing the DEB and run this command.

```sh
sudo apt install ./okkhor-ibus_amd64.deb
```

### GitHub CLI

If you already use [GitHub CLI](https://cli.github.com/), confirm your session with `gh auth status`. Run the command below to install or update on Ubuntu and Debian. It uses a fresh directory and verifies the DEB before invoking APT. Direct downloads above work without a GitHub account.

```sh
dir=$(mktemp -d) && cd "$dir" &&
gh release download -R AbdullahAlMaksud/okkhor \
  -p 'okkhor-ibus_amd64.deb' -p 'SHA256SUMS.txt' &&
grep -E '^[0-9a-f]{64}  okkhor-ibus_amd64\.deb$' SHA256SUMS.txt | sha256sum -c - &&
sudo apt install ./okkhor-ibus_amd64.deb
```

### Fedora and other compatible Linux systems · ZIP

Install IBus first. Download `Okkhor-IBus-x86_64.zip` into an empty folder.

<details>
<summary>Verify before installing (optional)</summary>

Save [SHA256SUMS.txt](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/SHA256SUMS.txt) from the same release in the same folder. Open a terminal there and run this check. Only proceed if you see `OK`.

```sh
grep -E '^[0-9a-f]{64}  Okkhor-IBus-x86_64\.zip$' SHA256SUMS.txt | sha256sum -c -
```

</details>

Open a terminal in that folder and run these commands. The installer checks the CPU, libraries and existing installation before copying files into `/usr`.

```sh
unzip Okkhor-IBus-x86_64.zip &&
cd Okkhor-IBus &&
sudo bash install.sh
```

Keep the extracted `Okkhor-IBus` folder for removal. For updates, repeat these steps with a fresh ZIP.

### Add input sources

Sign out and back in. Open **Settings → Keyboard → Input Sources → Add → Bangla** and add Okkhor followed by BD. Keep your preferred default first. Existing Okkhor Phonetic users already have the first Bangla source. On other desktops use `ibus-setup` with IBus active.

1. **English (US)** — your existing keyboard.
2. **Bangla (Okkhor)** — phonetic. Type `hobe`, choose with ↑ or ↓, accept with Space or Enter, cancel with Esc. For even spacing, enable **Okkhor Suggestions** in GNOME Extensions on Shell 46–50. It keeps the desktop accent colour. Open extension settings to enable **Black panel**.
3. **Bangla (BD)** — National. Type `gfmd hfQVfG` for আমি বাংলা। Hold Shift for uppercase keys. Enter vowel signs after consonants. Try `jd` → কি, `jgN` → ক্ষ, `Aj` → র্ক, `jz` → ক্র and `jZ` → ক্য. Press `gg` for an explicit virama. See the [key table](engine/national.json) and [sources](THIRD-PARTY.md).

[View the Ubuntu Settings screenshot](docs/assets/input-sources.png)

Switch with **Super + Space**. If a source is missing, check `ibus list-engine | grep okkhor` after signing back in. On Ubuntu configured for Fcitx, use Input Method Configuration (`im-config`) to select IBus and sign back in. Do this only if you intend to switch frameworks. Installing Okkhor leaves your input sources unchanged.

### Remove or migrate

Select US, remove the two Bangla sources and run `sudo apt remove okkhor-ibus` or `sudo bash uninstall.sh` in the extracted ZIP directory. Sign back in. Remove a ZIP installation before switching to the DEB and vice versa.

The [v0.2.0 desktop, Fcitx and bundle](https://github.com/AbdullahAlMaksud/okkhor/releases/tag/v0.2.0) and [signed Flatpak repository](https://abdullahalmaksud.github.io/okkhor/okkhor.flatpakref) remain available. Flatpak does not install these IBus sources. Save notes, exit the desktop and disable the old Fcitx entry before switching. You can remove that add-on with `sudo apt remove fcitx5-okkhor` or the user Flatpak with `flatpak uninstall --user org.okkhor.keyboard`. Keep the data directory if you want to reuse your dictionary.

## macOS

### Install or update

1. Download [Okkhor-macOS.zip](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-macOS.zip) and open it to extract the files.
2. Open `install.command`. It installs Okkhor for your account and needs no admin password.
3. In **System Settings → Keyboard → Text Input → Edit**, click **+**, choose **Bangla** and add **Bangla (Okkhor)** for Phonetic. Add **Bangla (BD)** only if you use the National layout.

The app has no Apple Developer ID and is not notarized, so macOS may block `install.command`. If you downloaded it from this page, open **System Settings → Privacy & Security** and choose **Open Anyway**. If macOS then blocks Okkhor too, allow it the same way and open `install.command` again. To check the file first, save [SHA256SUMS-macOS.txt](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/SHA256SUMS-macOS.txt) next to the ZIP and run this command.

```sh
shasum -a 256 -c SHA256SUMS-macOS.txt
```

If the keyboards are missing from the list, reopen it, then try logging out and back in.

### Type

Switch with **Ctrl + Space**, the **🌐** key or the input menu.

- **Phonetic** · Type `ami` for আমি. Use ↑ or ↓ to choose, Return to accept, Space to add a space or Esc to cancel. Type `,,` for ্.
- **National** · Type `gfmd` for আমি. Use Shift for the upper layer and either Option key for AltGr.

The input menu also has **Vertical suggestions** and **Remember my choices**.

### Voice typing

On macOS 26 or later, press **Control + Option + V** in any app and speak. Press it again to insert the text or **Esc** to cancel. Recording stops after 60 seconds. The first time, choose **Download Bangla voice model** from the input menu. The model comes from Apple and your audio stays on your Mac. Accuracy with Bangladeshi speech has not been measured.

### Remove

Remove the keyboards in Keyboard settings and open `uninstall.command`. The app moves to the Trash. Your dictionary stays in `~/Library/Application Support/Okkhor`.

## Windows

Windows x64 requires Microsoft Edge WebView2 Runtime. Save your notes and exit any running copy from the system tray. Choose one download.

- [Setup](https://github.com/AbdullahAlMaksud/Okkhor/releases/latest/download/Okkhor-Setup-x64.exe) installs for your account, with folder selection, optional shortcuts and an uninstaller.
- [Portable](https://github.com/AbdullahAlMaksud/Okkhor/releases/latest/download/Okkhor-Portable-x64.exe) runs from a single file. It extracts the runtime temporarily. All editions share settings, the personal dictionary and downloaded models in `%LOCALAPPDATA%\Okkhor`.
- [Folder ZIP](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-Folder-x64.zip) extracts once. Keep the files together and run `Okkhor.exe`. Use `Okkhor.exe --portable --hidden` to start in the tray.

The Windows files are unsigned. Compare `Get-FileHash .\Okkhor-*-x64.*` with [Windows checksums](https://github.com/AbdullahAlMaksud/Okkhor/releases/latest/download/SHA256SUMS-Windows.txt). Choose an English keyboard in Windows, use F12 to switch languages and try `ami`. For dictation, install [Okkhor Voice](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-Voice-x64.exe) once per account. Both offline and cloud modes need the add-on. Open Voice Typing and click **আবার পরীক্ষা করুন** to detect it. Download the 167 MiB offline model once or enter your Groq API key for cloud transcription. Cloud mode sends audio to Groq. Existing models are reused. Remove Okkhor Voice separately in Windows Settings. See the [Bengali voice guide](VOICE-BN.md).

### Language and toolbar settings

A white **অ** on teal means Bangla. A white **A** on violet means English. In Settings, choose Compact, Small or Normal for the floating toolbar. Choose horizontal or vertical suggestions for the editor and Windows apps. In Phonetic, type `,,` for a hasanta, as in `k,,` → ক্.

### Keyboard reference in the desktop app

Select **কী-ম্যাপ** in the sidebar or beside the scratchpad layout. Switch between **ফোনেটিক** and **জাতীয়** without changing the typing layout. The National diagram shows the unmodified keys, Shift, g followed by a key, g followed by a shifted key, and AltGr. Search by Bengali text or a case-sensitive key sequence such as `jgN`.

### Windows memory and recovery

For a light startup use `Okkhor-Portable-x64.exe /TRAY` or enable launch at sign-in in the installed edition. The Windows tray, floating toolbar and phonetic helper run without starting the editor. Open the editor from the tray menu or the toolbar logo. Closing the editor releases its WebView after the text is handed to the tray process. The draft stays in memory for this session only. Save important notes before Exit, updating or shutting down.

The tray retries a failed keyboard helper with a delay of 1 to 30 seconds. The microphone and offline decoder run on demand. See the [Windows memory and recovery test](benchmarks/WINDOWS-0.5.0.md).

## Ingit · ইঙ্গিত

[Ingit](ingit/) suggests Bengali words offline. For example, `bang` finds বাংলা, বাংলাদেশ and বাঙালি. A saved choice stays first, followed by the literal phonetic conversion, other unique suggestions and the original Roman input.

## Project

The Rust engine uses [okkhor](https://github.com/gulshan/okkhor) for phonetic conversion and [Ingit](ingit/) for suggestions. Tauri and React power the desktop UI. Offline dictation uses [whisper.cpp](https://github.com/ggml-org/whisper.cpp). Noto Serif Bengali and Noto Serif are bundled for the UI. See [third-party notices](THIRD-PARTY.md) and [release notes](CHANGELOG.md). Screenshots use sample content.
