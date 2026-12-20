import { Resvg } from "@resvg/resvg-js";
import { readFileSync, writeFileSync } from "node:fs";
const logo = readFileSync(new URL("../ui/okkhor.svg", import.meta.url), "utf8");

// NSIS Modern UI uses a 164 x 314 sidebar in 24-bit Windows BMP format.
const sidebar = `<svg xmlns="http://www.w3.org/2000/svg" width="164" height="314">
  <defs>
    <linearGradient id="panel" x2="0.4" y2="1">
      <stop stop-color="#e6fff4"/>
      <stop offset="1" stop-color="#79e4cd"/>
    </linearGradient>
  </defs>
  <rect width="164" height="314" fill="url(#panel)"/>
  <g transform="translate(42 68) scale(.833333)">${logo}</g>
  <path fill="#18b49f" d="M0 262 Q55 265 97 219 T175 183 V314 H0Z"/>
  <path fill="#007567" d="M0 271 Q54 286 114 233 T180 211 V314 H0Z"/>
  <path fill="#004750" d="M0 295 Q69 307 129 260 T180 254 V314 H0Z"/>
</svg>`;
const { pixels, width, height } = new Resvg(sidebar, { font: { loadSystemFonts: false } }).render();
const stride = (width * 3 + 3) & ~3;
const bmp = Buffer.alloc(54 + height * stride);
bmp.write("BM");
bmp.writeUInt32LE(bmp.length, 2);
bmp.writeUInt32LE(54, 10);
bmp.writeUInt32LE(40, 14);
bmp.writeUInt32LE(width, 18);
bmp.writeUInt32LE(height, 22);
bmp.writeUInt16LE(1, 26);
bmp.writeUInt16LE(24, 28);
for (let y = 0; y < height; y++) {
  for (let x = 0; x < width; x++) {
    const i = (y * width + x) * 4;
    const j = 54 + (height - 1 - y) * stride + x * 3;
    bmp[j] = pixels[i + 2];
    bmp[j + 1] = pixels[i + 1];
    bmp[j + 2] = pixels[i];
  }
}
writeFileSync(new URL("../build/wizard.bmp", import.meta.url), bmp);
