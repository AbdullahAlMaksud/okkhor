import { useState } from "react";
import { Search } from "lucide-react";
import groups from "./keymap.json";
import layout from "../engine/national.json";

const rows = [
  ["`1234567890-=", "~!@#$%^&*()_+"],
  ["qwertyuiop[]\\", "QWERTYUIOP{}|"],
  ["asdfghjkl;'", 'ASDFGHJKL:"'],
  ["zxcvbnm,./", "ZXCVBNM<>?"],
];

const layers = [
  { name: "সাধারণ", table: layout.keys, shifted: false, prefix: "" },
  { name: "Shift", table: layout.keys, shifted: true, prefix: "" },
  { name: "g-এর পর", table: layout.afterG, shifted: false, prefix: "g" },
  { name: "g → Shift", table: layout.afterG, shifted: true, prefix: "g" },
  { name: "AltGr", table: layout.altGr, shifted: false, prefix: "AltGr+" },
];

function visible(value: string) {
  if (value === "\u200c") return "ZWNJ";
  if (value === "\u200d") return "ZWJ";
  return /^\p{M}/u.test(value) ? "◌" + value : value;
}

const entries = (table: Record<string, string>, prefix = "") =>
  Object.entries(table).map(([key, value]) => [prefix + key, value]);

const examples = {
  title: "উদাহরণ",
  items: [
    ["gfmd", "আমি"], ["hfQVfG", "বাংলা।"], ["jgN", "ক্ষ"], ["jd", "কি"],
    ["Aj", "র্ক"], ["jz", "ক্র"], ["jZ", "ক্য"], ["gg", "্"],
  ],
};
const nationalGroups = [
  examples,
  { title: "অক্ষর ও চিহ্ন", items: entries(layout.keys) },
  { title: "হসন্তের পর", items: entries(layout.afterG, "g") },
  { title: "AltGr", items: entries(layout.altGr, "AltGr+") },
];

function NationalBoard() {
  const [layer, setLayer] = useState(0);
  const { table, prefix, shifted } = layers[layer];
  const values: Record<string, string> = table;
  return (
    <section className="national-board" aria-label="জাতীয় কীবোর্ড">
      <div className="map-layers" role="group" aria-label="কী সমন্বয়">
        {layers.map(({ name }, i) => (
          <button key={name} aria-pressed={layer === i} onClick={() => setLayer(i)}>
            {name}
          </button>
        ))}
      </div>
      <div className="map-rows" aria-live="polite">
        {rows.map(([plain, upper]) => (
          <div className="map-row" key={plain}>
            {Array.from(shifted ? upper : plain, (key) => {
              const value = values[key] ?? (prefix === "g" && key === "g" ? "্" : "");
              return (
                <kbd key={key} data-symbol={key}
                  className={value ? "" : "unmapped"}
                  title={value ? prefix + key + " → " + visible(value) : undefined}>
                  <small>{key}</small>
                  <b className={value === "\u200c" || value === "\u200d" ? "joiner" : ""}>
                    {visible(value)}
                  </b>
                </kbd>
              );
            })}
          </div>
        ))}
      </div>
      <p className="map-hint">
        {prefix === "AltGr+" ? "ডান দিকের Alt (AltGr) ধরে কী চাপুন। AltGr + j দিয়ে ক্ষ।"
          : prefix === "g" ? "প্রথমে g ছেড়ে তারপর পরের কী চাপুন। gf দিয়ে আ, gD দিয়ে ঈ।"
          : shifted ? "Shift ধরে কী চাপুন। যেমন Shift + j দিয়ে খ।"
          : "কার ও ফলার জায়গা বোঝাতে ◌ দেখানো হয়েছে। হসন্তের জন্য g চাপুন।"}
      </p>
    </section>
  );
}

export function KeyMap({ initialNational }: { initialNational: boolean }) {
  const [national, setNational] = useState(initialNational);
  const [query, setQuery] = useState("");
  const q = query.trim().normalize();
  const results = (national ? nationalGroups : groups)
    .map(({ title, items }) => ({
      title,
      items: items.filter(
        ([keys, bn]) => keys.includes(q) || bn.normalize().includes(q) ||
          (national && visible(bn).normalize().includes(q)) ||
          (!national && keys === ",," && "হসন্ত".includes(q)),
      ),
    }))
    .filter((group) => group.items.length);
  return (
    <div className="key-map">
      <div className="map-controls">
        <div className="segments" role="group" aria-label="কী-ম্যাপের লেআউট">
          {["ফোনেটিক", "জাতীয়"].map((label, index) => {
            const active = national === (index === 1);
            return (
              <button key={label} className={active ? "on" : ""} aria-pressed={active}
                onClick={() => {
                  if (!active) { setNational(!national); setQuery(""); }
                }}>
                {label}
              </button>
            );
          })}
        </div>
        <label className="key-search">
          <Search />
          <input
            type="search"
            autoFocus
            aria-label="কী-ম্যাপে খুঁজুন"
            placeholder={national ? "খুঁজুন  ·  ক, j, ক্ষ, jgN" : "খুঁজুন  ·  খ, kh, ক্ষ, kSh"}
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
        </label>
      </div>
      {national && !q && <NationalBoard />}
      {!results.length && (
        <div className="empty">
          মিল পাওয়া যায়নি। বড় ও ছোট হাতের অক্ষর মিলিয়ে দেখুন।
        </div>
      )}
      {results.map(({ title, items }) => (
        <div key={title}>
          <h2>{title}</h2>
          <section className="key-grid">
            {items.map(([keys, bn]) => (
              <div className="key-pair" key={keys}>
                <strong>{national || keys === ",," ? visible(bn) : bn}</strong>
                <kbd>{keys}</kbd>
              </div>
            ))}
          </section>
        </div>
      ))}
    </div>
  );
}
