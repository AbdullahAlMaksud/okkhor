// Build the Android assets from the desktop/web sources. No Node runtime on device.
import { readFileSync, writeFileSync, mkdirSync, copyFileSync } from "node:fs";
import { basename } from "node:path";

const dir = new URL("app/build/generated/keyboard/", import.meta.url);
mkdirSync(dir, { recursive: true });
const read = path => readFileSync(new URL("../" + path, import.meta.url), "utf8");
const write = (file, data) => writeFileSync(new URL(file, dir), data);
for (const file of ["engine/tests/LICENSE-okkhor.txt", "engine/LICENSE-jatiya.txt",
                    "ingit/data/LICENSE-upodesh.txt", "ingit/data/common.txt"]) {
  copyFileSync(new URL("../" + file, import.meta.url), new URL(basename(file), dir));
}

const patterns = read("docs/phonetic.js").match(/Object\.entries\((\{[^]*?\})\)\)/)[1];
const tables = { phonetic: JSON.parse(patterns.replace(/,\s*}/, "}")),
                 ...JSON.parse(read("engine/national.json")) };
for (const [name, table] of Object.entries(tables)) {
  write(name + ".tsv", Object.entries(table).map(pair => pair.join("\t")).join("\n"));
}

// Mirror ingit/build.rs. Sort by key length, then spelling. The app can binary
// search the packed data without allocating objects for 140k+ words.
const letters = {};
for (const pair of ("অওো:o আা:a ইঈিী:i উঊুূ:u এে:e ঐৈ:oi ঔৌৗ:ou ঋৃ:ri ক:k খ:kh গ:g ঘ:gh ঙং:ng " +
    "চ:ch ছ:chh জয:j ঝ:jh ঞণন:n টতৎ:t ঠথ:th ডদ:d ঢধ:dh প:p ফ:f ব:b ভ:bh ম:m য়:y রড়ঢ়:r ল:l শষস:s হঃ:h ্:").split(" ")) {
  const [chars, roman] = pair.split(":");
  for (const c of chars) letters[c] = roman;
}
function roman(word) {
  let key = "", pending = false;
  for (const c of word) {
    if ("ঁ়".includes(c)) continue;
    if (!(c in letters)) return "";
    if (pending && !"ািীুূৃেৈোৌ্ৗ".includes(c)) key += "o";
    pending = /[ক-হড়ঢ়য়]/.test(c);
    key += letters[c];
  }
  return key.replaceAll("chh","ch").replaceAll("sh","s").replaceAll("bh","v")
    .replaceAll("ph","f").replaceAll("ee","i").replaceAll("oo","u").replaceAll("aa","a");
}

const rows = [];
for (const word of new Set(read("ingit/data/words.txt").split(/\r?\n/))) {
  const key = roman(word);
  if (key && key.length <= 64) rows.push(String.fromCharCode(key.length) + key + "\0" + word);
}
if (rows.length < 140000) throw Error("Incomplete Ingit data");
rows.sort();
// Bengali characters fit in a byte relative to U+0980. Store one length
// per row so the IME can build offsets without unpacking individual words.
const data = Buffer.alloc(8 + rows.length + rows.reduce((n, row) => n + row.length, 0));
data.writeUInt32BE(rows.length);
data.writeUInt32BE(data.length - 8 - rows.length, 4);
let offset = 8 + rows.length;
rows.forEach((row, i) => {
  if (row.length > 255) throw Error("Oversized entry");
  data[8 + i] = row.length;
  for (let j = 0; j < row.length; j++) {
    const code = row.charCodeAt(j);
    if (code > 127 && (code < 0x980 || code > 0x9ff)) throw Error("Unexpected letter");
    data[offset++] = code < 128 ? code : code - 0x980;
  }
});
write("dictionary.dat", data);
