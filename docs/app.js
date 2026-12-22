// Keep links shared before the download page was added.
function followDownloadLink() {
  if (["#linux", "#windows", "#macos", "#deb", "#zip", "#cli"].includes(location.hash)) {
    location.replace("download.html" + location.hash);
  } else if (["#guide", "#map"].includes(location.hash)) {
    $(location.hash).open = true;
  }
}
followDownloadLink();
window.addEventListener("hashchange", followDownloadLink);
const platform = detectPlatform();
if (platform) {
  for (const link of document.querySelectorAll(".downloads a")) {
    const active = link.hash === "#" + platform;
    link.classList.toggle("alt", !active);
    if (active) {
      $("#computer strong").textContent = link.textContent.trim();
      $("#computer").hidden = false;
      link.setAttribute("aria-describedby", "computer");
    }
  }
  $("#compare ." + platform).classList.add("current");
}

let layouts = {}, layout = "phonetic";
let groups = [],
  selected = 0;
const labels = { national: ["Letters and symbols", "After g", "AltGr", "Examples"], phonetic: [
  "Vowels",
  "Consonants",
  "Vowel signs & forms",
  "Conjuncts",
  "Digits & symbols",
  "Words",
] };
function renderKeys() {
  const query = $("input").value.trim().normalize();
  const matches = groups.flatMap((group, i) =>
    !query && selected !== i
      ? []
      : group.items.filter(
          ([key, value]) =>
            key.includes(query) || value.normalize().includes(query),
        ),
  );
  $("#filters").replaceChildren(
    ...groups.map(({ title }, i) => {
      const button = document.createElement("button");
      button.textContent = english ? labels[layout][i] : title;
      button.setAttribute("aria-pressed", String(!query && selected === i));
      button.onclick = () => {
        selected = i;
        $("input").value = "";
        renderKeys();
        $("#filters").children[i].focus({ preventScroll: true });
      };
      return button;
    }),
  );
  $("#keys").replaceChildren(
    ...matches.map(([key, value]) => {
      const item = document.createElement("div"),
        keycap = document.createElement("kbd"),
        bn = document.createElement("strong");
      keycap.textContent = key;
      bn.textContent = key === ",," ? "◌্" : value;
      item.append(bn, keycap);
      return item;
    }),
  );
  const total = groups.reduce((n, group) => n + group.items.length, 0);
  $("#count").textContent = english
    ? matches.length + " of " + total + " examples"
    : total.toLocaleString("bn-BD") + "টির মধ্যে " + matches.length.toLocaleString("bn-BD") + "টি উদাহরণ";
}
function localizeMap() {
  $("#manual").href = "https://github.com/AbdullahAlMaksud/okkhor" +
    (english ? "#readme" : "/blob/main/Okkhor-BN.md");
  renderKeys();
}
document.addEventListener("languagechange", localizeMap);
localizeMap();
function choices(selector, choose) {
  const buttons = document.querySelectorAll(selector);
  for (const button of buttons) {
    button.onclick = () => {
      for (const other of buttons) other.setAttribute("aria-pressed", String(button === other));
      choose(button);
    };
  }
}
choices("[data-layout]", (button) => {
  layout = button.dataset.layout;
  selected = 0;
  groups = layouts[layout] || [];
  $("input").value = "";
  $("input").placeholder = layout === "national" ? "ক, j, ক্ষ, jgN…" : "খ, kh, ক্ষ, kSh…";
  renderKeys();
});
$("input").addEventListener("input", renderKeys);
const nationalMap = fetch("assets/national.json").then(res => res.json());
Promise.all([fetch("assets/keymap.json").then(res => res.json()), nationalMap])
  .then(([phonetic, map]) => {
    const entries = (table, prefix = "") => Object.entries(table).map(([k, value]) =>
      [prefix + k, value === "\u200c" ? "ZWNJ" : value === "\u200d" ? "ZWJ" : value]
    );
    layouts = { phonetic, national: [
      { title: "অক্ষর ও চিহ্ন", items: entries(map.keys) },
      { title: "হসন্তের পর", items: entries(map.afterG, "g") },
      { title: "AltGr", items: entries(map.altGr, "AltGr+") },
      { title: "উদাহরণ", items: [["gfmd", "আমি"], ["hfQVfG", "বাংলা।"], ["jgN", "ক্ষ"], ["jd", "কি"], ["Aj", "র্ক"], ["jz", "ক্র"], ["jZ", "ক্য"]] },
    ] };
    groups = layouts[layout];
    renderKeys();
  })
  .catch(() => ($("#count").textContent = "Key map unavailable"));
