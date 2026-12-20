// Optional export. The native window uses a compact, transparent copy of the
// supplied PNG. Normal builds use the checked-in export and don't need Sharp.
import { createRequire } from "node:module";
import { fileURLToPath } from "node:url";
const sharp = createRequire(import.meta.url)("sharp");
const art = (file) => fileURLToPath(new URL("../desktop/art/" + file, import.meta.url));
await sharp(art("opening.png"))
  .resize({ width: 1080 })
  .png({ palette: true, colours: 256, dither: 0.45, compressionLevel: 9 })
  .toFile(art("opening-2x.png"));
