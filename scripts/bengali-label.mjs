import * as hb from "harfbuzzjs";
import { readFileSync } from "node:fs";
const font = process.argv[2];
if (!font) throw Error("Pass NotoSerifBengali-SemiBold.ttf");
// Shape the entire word before rasterization. Splitting the Bengali marks
// into independent SVG text runs can collapse the anusvara into the next glyph.
const bytes = readFileSync(font);
const face = new hb.Face(new hb.Blob(bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength)));
const typeface = new hb.Font(face);
export function label(text, center, size, color, maxWidth, centerY = 32.5) {
  const buffer = new hb.Buffer();
  buffer.addText(text);
  buffer.guessSegmentProperties();
  hb.shape(typeface, buffer);
  const positions = buffer.getGlyphPositions();
  let x = 0, top = -Infinity, bottom = Infinity;
  const paths = buffer.getGlyphInfos().map(({ codepoint: id }, i) => {
    if (!id) throw Error("Missing glyph in " + text);
    const { xAdvance, xOffset, yOffset } = positions[i];
    const { yBearing, height } = typeface.glyphExtents(id);
    top = Math.max(top, yOffset + yBearing);
    bottom = Math.min(bottom, yOffset + yBearing + height);
    const path = `<path transform="translate(${x + xOffset} ${yOffset})" d="${typeface.glyphToPath(id)}"/>`;
    x += xAdvance;
    return path;
  });
  const scale = size / face.upem;
  if (x * scale > maxWidth || (top - bottom) * scale > 22) throw Error("Label too large: " + text);
  const left = center - x * scale / 2;
  const baseline = Math.round(centerY + (top + bottom) * scale / 2);
  return `<g fill="${color}" transform="translate(${left} ${baseline}) scale(${scale} ${-scale})">${paths.join("")}</g>`;
}
