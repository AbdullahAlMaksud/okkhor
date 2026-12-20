# Okkhor opening and icons

The [supplied transparent illustration](opening.png) is the master for the Windows opening. Its original green lettering, river and farmland stay the same in all themes. Windows reveals the layers over 280 ms when animation is enabled. The editor opens as soon as it is ready. Tray-only startup skips the scene.

The [Bangla](../../ui/okkhor.svg) and [English](../../ui/english.svg) icons use white Noto Serif Bengali ExtraBold outlines, teal and violet gradients and subtle shadows. Their paths render without installed fonts.

## Exporting replacements

Normal builds use checked-in assets. Run these commands from the repository root after replacing a source file.

- With Sharp 0.34.5 available, `node scripts/paper-art.mjs` exports the 1080 px startup image with transparency.
- `node scripts/toolbar-art.mjs path/to/NotoSerifBengali-SemiBold.ttf` renders all six Windows toolbar variants. Preserve the 314 × 68 reference geometry and align hit regions in `desktop/src/toolbar.rs`.
- `npm run build` regenerates the multi-resolution ICO, app PNG and both tray PNGs. Keep `docs/assets/okkhor.svg` synchronized with `ui/okkhor.svg`.
- On Windows set `OKKHOR_OPENING_PREVIEW` to an output PNG path and run `cargo test --release --locked -p okkhor-desktop opening_is_cut_out` to render the native 540 px preview.
