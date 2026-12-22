const tabs = [...document.querySelectorAll('[role="tab"]')];
function showPlatform() {
  const hash = location.hash;
  const linuxSection = ["#deb", "#cli", "#zip"].includes(hash);
  const selected = linuxSection ? "#linux" :
    tabs.find((tab) => tab.hash === hash)?.hash || "#" + (detectPlatform() || "linux");
  for (const tab of tabs) {
    const active = tab.hash === selected;
    tab.setAttribute("aria-selected", String(active));
    tab.tabIndex = active ? 0 : -1;
    document.getElementById(tab.getAttribute("aria-controls")).hidden = !active;
  }
  if (linuxSection) {
    if (hash === "#cli") $(hash).open = true;
    $(hash).scrollIntoView({ behavior: "instant" });
  } else {
    window.scrollTo({ top: 0, behavior: "instant" });
  }
}
for (const tab of tabs) {
  tab.onclick = (event) => {
    if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    event.preventDefault();
    if (location.hash !== tab.hash) history.pushState(null, "", tab.hash);
    showPlatform();
    tab.focus({ preventScroll: true });
  };
  tab.onkeydown = (event) => {
    const index = tabs.indexOf(tab);
    const target = {
      ArrowLeft: tabs.at(index - 1),
      ArrowRight: tabs[(index + 1) % tabs.length],
      Home: tabs[0], End: tabs.at(-1), " ": tab,
    }[event.key];
    if (target) {
      event.preventDefault();
      target.click();
    }
  };
}
for (const link of document.querySelectorAll('a[href="#deb"], a[href="#cli"], a[href="#zip"]')) {
  link.addEventListener("click", () => {
    if (link.hash === location.hash) showPlatform();
  });
}
window.addEventListener("hashchange", showPlatform);
window.addEventListener("load", showPlatform);
showPlatform();

for (const block of document.querySelectorAll(".download-page pre")) {
  const button = document.createElement("button");
  button.type = "button";
  button.dataset.bn = "কপি";
  button.dataset.en = "Copy";
  button.textContent = english ? button.dataset.en : button.dataset.bn;
  button.setAttribute("aria-live", "polite");
  texts.push(button);
  const code = block.querySelector("code");
  button.onclick = async () => {
    try {
      await navigator.clipboard.writeText(code.textContent);
      button.textContent = english ? "Copied" : "কপি হয়েছে";
    } catch {
      const range = document.createRange();
      range.selectNodeContents(code);
      const selection = window.getSelection();
      selection.removeAllRanges();
      selection.addRange(range);
      button.textContent = "Ctrl + C";
    }
    setTimeout(() => (button.textContent = english ? "Copy" : "কপি"), 1800);
  };
  block.append(button);
}
