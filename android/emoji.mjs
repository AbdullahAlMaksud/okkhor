// Refresh with node emoji.mjs path/to/emoji-test.txt (Unicode 17.0).
import { readFileSync, writeFileSync } from "node:fs";

const rows = [];
let group = -1, count = 0;
for (const line of readFileSync(process.argv[2], "utf8").split(/\r?\n/)) {
  if (line.startsWith("# group:")) group++;
  const match = line.match(/;\s+(?:fully-qualified|component)\s+# (\S+) E[\d.]+ (.+)$/u);
  if (!match) continue;
  const [, glyph, name] = match;
  if (group !== 2 && /\p{Emoji_Modifier}/u.test(glyph)) {
    const [label, details] = name.split(": ");
    const keep = details.split(", ").filter(part => !part.endsWith("skin tone")).join(", ");
    const base = keep && keep !== "person, person" ? label + ": " + keep : label;
    const row = rows.find(row => row[1] === base);
    if (!row) throw Error("Unknown base " + base);
    row.push(glyph);
  } else {
    rows.push([group, name, glyph]);
  }
  count++;
}
if (group !== 9 || count !== 3953) throw Error("Expected Unicode Emoji 17.0 data");
writeFileSync(new URL("app/src/main/assets/emoji.tsv", import.meta.url),
  rows.map(row => row.join("\t")).join("\n") + "\n");
