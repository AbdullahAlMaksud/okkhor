# Third-party notices

The repository contains original application code and third-party materials. Each third-party project retains its own license.

The Android keyboard packages the phonetic rules, National table and Ingit word list with their MIT notices. Its [emoji catalog](android/app/src/main/assets/emoji.tsv) is derived from [Unicode Emoji 17.0 test data](https://unicode.org/Public/17.0.0/emoji/emoji-test.txt), © 2025 Unicode, Inc. See the [Unicode License v3](android/app/src/main/assets/LICENSE-unicode.txt). Android supplies the glyphs.

- [okkhor](https://github.com/gulshan/okkhor) powers phonetic conversion. The parser regression examples in engine/tests/upstream.rs retain the [upstream MIT notice](engine/tests/LICENSE-okkhor.txt).
- [Ingit](ingit/) uses the [Bengali word list](https://github.com/OpenBangla/upodesh/blob/2aee9a5c8270cfe3c7abb578df1884f0913fff80/data/source-words.txt) from OpenBangla/upodesh 0.4.0. The [MIT notice](ingit/data/LICENSE-upodesh.txt) ships in both Linux and Windows packages. The search and ranking implementation is original to Okkhor.
- [whisper.cpp](https://github.com/ggml-org/whisper.cpp) provides the Windows CPU transcription runtime. Its MIT notice is included in the optional Windows Okkhor Voice bundle.
- The [Bangla Whisper model](https://huggingface.co/tastudioby0mf99/tas-bangla-whisper) is downloaded separately when requested. Refer to the provider for model terms and attribution.
- [Noto Serif Bengali](docs/assets/noto.txt) and [Noto Serif](docs/assets/noto-serif.txt) are distributed under the SIL Open Font License. The website serves local WOFF2 subsets.
- The desktop uses [Tauri](https://github.com/tauri-apps/tauri), [React](https://github.com/facebook/react), [Lucide](https://lucide.dev/) and the [WebView2](https://developer.microsoft.com/microsoft-edge/webview2/) loader on Windows. See Cargo.lock and package-lock.json for dependency versions.

The National layout uses the Unicode key assignments and composition table from
[Ekushey's Jatiya.klc](https://github.com/ekushey-org/bangla-bsti-windows/blob/main/layout/Jatiya.klc)
under its [MIT license](engine/LICENSE-jatiya.txt). The printed BDS 1738:2018
chart appears in [Computer Jagat, December 2019, p. 29](https://archive.computerjagat.com.bd/archive/articleimage/Unicode_Beyond_Dec_19_%28Q%29.pdf#page=3).
Okkhor uses logical Unicode order (consonant before vowel sign) and the extra
AltGr shortcuts from the Unicode adaptation. This is not a certification of
compliance by BSTI.
