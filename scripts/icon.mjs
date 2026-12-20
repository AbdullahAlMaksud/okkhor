import { Resvg } from "@resvg/resvg-js";
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";

const dir = new URL("../desktop/icons/", import.meta.url);
mkdirSync(dir, { recursive: true });
const svg = readFileSync(new URL("../ui/okkhor.svg", import.meta.url));
const sizes = [256, 128, 64, 48, 40, 32, 24, 20, 16];
const frames = sizes.map((width) =>
  new Resvg(svg, { font: { loadSystemFonts: false }, fitTo: { mode: "width", value: width } }).render().asPng(),
);

writeFileSync(new URL("icon.png", dir), frames[0]);

for (const name of ["okkhor", "english"]) {
  const source = readFileSync(
    new URL("../ui/" + name + ".svg", import.meta.url),
  );
  const image = new Resvg(source, {
    font: { loadSystemFonts: false },
    fitTo: { mode: "width", value: 64 },
  }).render();
  writeFileSync(new URL(name + "-tray.png", dir), image.asPng());
}

// ICO stores square 256px images with both size bytes set to zero.
const header = Buffer.alloc(6 + sizes.length * 16);
header.writeUInt16LE(1, 2);
header.writeUInt16LE(sizes.length, 4);
let offset = header.length;
frames.forEach((png, i) => {
  const entry = 6 + i * 16;
  header[entry] = header[entry + 1] = sizes[i] % 256;
  header.writeUInt16LE(1, entry + 4);
  header.writeUInt16LE(32, entry + 6);
  header.writeUInt32LE(png.length, entry + 8);
  header.writeUInt32LE(offset, entry + 12);
  offset += png.length;
});
writeFileSync(new URL("icon.ico", dir), Buffer.concat([header, ...frames]));
