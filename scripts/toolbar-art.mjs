// Optional regeneration. Commit the PNGs so building never needs local fonts.
import { label } from "./bengali-label.mjs";
import { Resvg } from "@resvg/resvg-js";
import { readFileSync, writeFileSync } from "node:fs";
const palette = {
  white: ["#ffffff","#c3d9d0","#e8f0ed","#ffffff","#086852","#526b64","#def5eb"],
  color: ["url(#pastel)","#d5ceee","#dbd7f6","#ffffff","#5234b4","#544590","#ffffff"],
  black: ["#101113","#393b40","#000000","#272b2e","#98f0d1","#cccccc","#213d35"],
};
for (const [theme, [bg, line, track, active, accent, ink, mic]] of Object.entries(palette)) {
  for (const bn of [true, false]) {
    const name = bn ? "okkhor" : "english";
    const logo = readFileSync(new URL("../ui/" + name + ".svg", import.meta.url), "utf8");
    const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="628" height="136" viewBox="0 0 314 68">
    <defs><linearGradient id="pastel" x2="1" y2=".3">
      <stop stop-color="#e1fcf5"/><stop offset=".55" stop-color="#e9e4ff"/><stop offset="1" stop-color="#ffede2"/>
    </linearGradient></defs>
    <rect x="4" y="7" width="306" height="57" rx="19" fill="#001c16" opacity=".07"/>
    <rect x="5" y="6" width="304" height="56" rx="18" fill="#001c16" opacity=".09"/>
    <rect x="6" y="5" width="302" height="55" rx="17" fill="${bg}" stroke="${line}"/>
    <g fill="${ink}">${[16,21].flatMap(x=>[26,32,38].map(y=>`<circle cx="${x}" cy="${y}" r="1.4"/>`)).join("")}</g>
    <g transform="translate(31 14) scale(.375)">${logo}</g>
    <rect x="76" y="14" width="104" height="37" rx="12" fill="${track}"/>
    <rect x="${bn?79:137}" y="17" width="${bn?58:40}" height="31" rx="10" fill="${active}"/>
    ${label("বাংলা", 108, 20, bn ? accent : ink, 48)}
    ${label("EN", 157, 14, bn ? ink : accent, 32)}
    <path d="M190 22v21" stroke="${line}"/>
    <rect x="200" y="15" width="34" height="35" rx="11" fill="${mic}"/>
    <g stroke="${accent}" stroke-width="1.8" fill="none" stroke-linecap="round">
      <rect x="214" y="23" width="6" height="12" rx="3"/>
      <path d="M210 32a7 7 0 0 0 14 0m-7 7v3"/>
      <path d="M243 28h4m6 0h7m-17 9h8m6 0h3m19-5h12"/>
      <circle cx="250" cy="28" r="3"/><circle cx="254" cy="37" r="3"/>
    </g></svg>`;
    const image = new Resvg(svg, {font:{loadSystemFonts:false}}).render();
    writeFileSync(new URL(`../desktop/art/${theme}-${name}.png`, import.meta.url), image.asPng());
  }
}
