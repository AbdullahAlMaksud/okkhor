(async () => {
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
  const check = async (f) => {
    for (let i = 0; i < 100; i++) {
      if (f()) return;
      await sleep(50);
    }
    throw new Error(String(f));
  };
  let success = false,
    message = "";
  try {
    await check(() => document.querySelector("textarea"));
    const pad = document.querySelector("textarea");
    if (pad.value.endsWith("আমার Zoom meeting")) {
      await window.__TAURI_INTERNALS__.invoke("test_finish", { success: true, message: "restored" });
      return;
    }
    await check(() => document.querySelector(".brand img")?.naturalWidth > 0);
    for (const [family, sample] of [
      ["Noto Serif Bengali Variable", "অক্ষর"],
      ["Noto Serif Variable", "EN"],
    ]) {
      const faces = await document.fonts.load('16px "' + family + '"', sample);
      if (!faces.length || !getComputedStyle(pad).fontFamily.includes(family))
        throw Error("Missing " + family);
    }
    await document.fonts.ready;
    for (const element of document.querySelectorAll("aside, .device, .version, main")) {
      if (element.scrollWidth > element.clientWidth + 1)
        throw Error("Horizontal overflow in " + (element.className || element.tagName));
    }
    pad.focus();
    const keydown = (key) =>
      pad.dispatchEvent(new KeyboardEvent("keydown", { bubbles: true, key, shiftKey: /^[A-Z]$/.test(key) }));
    for (const [key, value] of [
      ["a", "আ"],
      ["m", "আম"],
      ["i", "আমি"],
      ["Backspace", "আম"],
      ["i", "আমি"],
      ["ArrowUp", "ami"],
      ["ArrowDown", "আমি"],
      ["Escape", ""],
      ["k", "ক"],
      ["h", "খ"],
      [" ", "খ "],
    ]) {
      keydown(key);
      await check(() => pad.value === value).catch(() => {
        throw Error("Key " + key + " expected " + value + " got " + pad.value);
      });
    }
    pad.setSelectionRange(0, pad.value.length);
    for (const key of "k,,k, ") keydown(key);
    await check(() => pad.value === "ক্ক, ");
    pad.setSelectionRange(0, pad.value.length);
    for (const key of "ami banglay gan gai ") {
      pad.dispatchEvent(new KeyboardEvent("keydown", { bubbles: true, key, shiftKey: /^[A-Z]$/.test(key) }));
    }
    await check(() => pad.value.trim() === "আমি বাংলায় গান গাই");
    if (pad.value !== "আমি বাংলায় গান গাই ") throw Error("duplicate commit");
    const switchLayout = async (national) => {
      const layout = document.querySelector(".layout-select");
      layout.click();
      await check(() => document.querySelectorAll(".layouts [role=option]").length === 2);
      document.querySelectorAll(".layouts [role=option]")[national ? 1 : 0].click();
      await check(() => layout.value === (national ? "national" : "phonetic"));
    };
    await switchLayout(true);
    pad.setSelectionRange(0, pad.value.length);
    for (const key of "gfmd hfQVfG jgN") keydown(key);
    await check(() => pad.value === "আমি বাংলা। ক্ষ").catch(() => {
      throw Error("National layout produced " + JSON.stringify(pad.value));
    });
    keydown("g");
    keydown("Backspace");
    await check(() => pad.value === "আমি বাংলা। ক্ষ");
    await switchLayout(false);
    const voice = document.querySelector("#voice-toggle");
    voice.click();
    await check(() => voice.classList.contains("live"));
    voice.click();
    await check(() => pad.value.endsWith("আমার Zoom meeting"));
    const language = document.querySelectorAll(".segments button");
    for (const index of [1, 0]) {
      language[index].click();
      await check(() => language[index].classList.contains("on"));
      if (
        !(await window.__TAURI_INTERNALS__.invoke("test_tray", {
          bangla: index === 0,
        }))
      )
        throw Error("Tray language mismatch");
    }
    const nav = document.querySelectorAll("nav button");
    nav[1].click();
    await check(() => document.querySelector(".modes"));
    nav[2].click();
    await check(() => document.querySelector(".filter"));
    nav[3].click();
    // The smoke build intentionally has no external keyboard helper.
    await check(
      () =>
        document.querySelectorAll("main .toggle").length === 3 &&
        document.querySelectorAll('main [role="combobox"]').length === 2,
    );
    await check(
      () => document.querySelectorAll("main .theme-switch button").length === 3,
    );
    for (const [index, theme] of [
      [1, "color"],
      [2, "dark"],
      [0, "white"],
    ]) {
      document.querySelectorAll("main .theme-switch button")[index].click();
      await check(() =>
        theme === "white"
          ? !document.documentElement.matches(".color,.dark")
          : document.documentElement.classList.contains(theme),
      );
    }
    const direction = document.querySelectorAll(".suggestions-layout button");
    for (const button of [direction[1], direction[0]]) {
      button.click();
      await check(() => button.getAttribute("aria-pressed") === "true");
    }
    const sizes = document.querySelectorAll(".bar-sizes button");
    if (sizes.length !== 3 || sizes[2].getAttribute("aria-pressed") !== "true")
      throw Error("Missing default toolbar size");
    for (const button of sizes) {
      button.click();
      await check(() => button.getAttribute("aria-pressed") === "true");
    }
    const shortcut = document.querySelectorAll('main [role="combobox"]')[1];
    shortcut.click();
    await check(
      () => document.querySelectorAll('[role="option"]').length === 3,
    );
    const key = (key) =>
      shortcut.dispatchEvent(
        new KeyboardEvent("keydown", { key, bubbles: true }),
      );
    key("ArrowDown");
    await check(() =>
      document
        .querySelectorAll('[role="option"]')[1]
        .classList.contains("pointed"),
    );
    key("Enter");
    await check(() => shortcut.title === "Ctrl + Alt + V");
    shortcut.click();
    await check(() => shortcut.getAttribute("aria-expanded") === "true");
    key("Escape");
    await check(() => !document.querySelector('[role="listbox"]'));
    nav[5].click();
    await check(() => document.querySelector(".about-flowcopy")?.textContent.includes("FlowCopy"));
    nav[4].click();
    await check(() => document.querySelectorAll(".key-pair").length > 100);
    const search = document.querySelector(".key-search input");
    Object.getOwnPropertyDescriptor(
      HTMLInputElement.prototype,
      "value",
    ).set.call(search, "kSh");
    search.dispatchEvent(new Event("input", { bubbles: true }));
    await check(
      () => document.querySelector(".key-pair strong")?.textContent === "ক্ষ",
    );
    const chooseMap = async (index) => {
      const button = document.querySelectorAll(".map-controls button")[index];
      button.click();
      await check(() => button.getAttribute("aria-pressed") === "true");
    };
    await chooseMap(1);
    await check(() => search.value === "" && document.querySelectorAll(".map-row kbd").length === 47);
    const mapPage = document.querySelector("main");
    if (mapPage.scrollWidth > mapPage.clientWidth + 1)
      throw Error("National keyboard overflows horizontally");
    for (const [i, symbol, expected] of [
      [0, "j", "ক"], [1, "J", "খ"], [2, "f", "আ"], [3, "D", "ঈ"],
      [4, "j", "ক্ষ"], [4, "[", "ZWNJ"], [4, "]", "ZWJ"],
    ]) {
      document.querySelectorAll(".map-layers button")[i].click();
      await check(() => [...document.querySelectorAll(".map-row kbd")].some(
        (key) => key.dataset.symbol === symbol && key.querySelector("b").textContent === expected,
      ));
    }
    for (const [term, result] of [["jgN", "ক্ষ"], ["gfmd", "আমি"], ["AltGr+i", "জ্ঞ"]]) {
      Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value").set.call(search, term);
      search.dispatchEvent(new Event("input", { bubbles: true }));
      await check(() => document.querySelector(".key-pair strong")?.textContent === result);
    }
    nav[0].click();
    await check(() => document.querySelector(".layout-select")?.value === "phonetic");
    await switchLayout(true);
    document.querySelector(".view-keymap").click();
    await check(() => document.querySelector(".national-board"));
    await chooseMap(0);
    await check(() => !document.querySelector(".national-board"));
    nav[0].click();
    await check(() => document.querySelector(".layout-select")?.value === "national");
    if (!document.querySelector("textarea").value.endsWith("আমার Zoom meeting"))
      throw Error("Draft changed while browsing layouts");
    success = true;
  } catch (error) {
    message = String(error);
    console.error(error);
  }
  await window.__TAURI_INTERNALS__.invoke("test_finish", { success, message });
})();
