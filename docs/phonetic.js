/* Phonetic rules adapted from okkhor 0.10.0 (src/phonetic.rs and parser.rs).
MIT License

Copyright (c) 2021 Gulshanur Rahman

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/
const phoneticText = (() => {
  const patterns = new Map(Object.entries({
    "$": "৳", ",": ",", ",,": "্", ".": "।", "..": "।।",
    "...": "...", ".`": ".", "0": "০", "1": "১", "2": "২",
    "3": "৩", "4": "৪", "5": "৫", "6": "৬", "7": "৭",
    "8": "৮", "9": "৯", ":": "ঃ", ":`": ":", "AZ": "অ্যা",
    "A`": "া", "D": "ড", "DD": "ড্ড", "Dh": "ঢ", "G": "গ",
    "GG": "জ্ঞ", "GN": "গ্ণ", "Gdh": "গ্ধ", "Gg": "জ্ঞ", "Gh": "ঘ",
    "Ghn": "ঘ্ন", "Gl": "গ্ল", "Gm": "গ্ম", "Gn": "গ্ন", "I": "ী",
    "I`": "ী", "J": "জ", "N": "ণ", "ND": "ণ্ড", "NDh": "ণ্ঢ",
    "NG": "ঞ", "NGc": "ঞ্চ", "NGch": "ঞ্ছ", "NGj": "ঞ্জ", "NGjh": "ঞ্ঝ",
    "NGr": "ঞর", "NN": "ণ্ণ", "NT": "ণ্ট", "NTh": "ণ্ঠ", "Ng": "ঙ",
    "Ngg": "ঙ্গ", "Nggh": "ঙ্ঘ", "Ngk": "ঙ্ক", "NgkSh": "ঙ্ক্ষ", "Ngkh": "ঙ্খ",
    "Ngkkh": "ঙ্ক্ষ", "Ngkx": "ঙ্ক্ষ", "Ngm": "ঙ্ম", "Ngr": "ঙর", "Ngx": "ঙ্ষ",
    "Nm": "ণ্ম", "Nn": "ণ্ন", "O": "ো", "OI": "ৈ", "OI`": "ৈ",
    "OU": "ৌ", "OU`": "ৌ", "O`": "ো", "R": "ড়", "Rg": "ড়্গ",
    "Rh": "ঢ়", "S": "শ", "Sc": "শ্চ", "Sch": "শ্ছ", "Sh": "ষ",
    "ShN": "ষ্ণ", "ShT": "ষ্ট", "ShTh": "ষ্ঠ", "Shf": "ষ্ফ", "Shk": "ষ্ক",
    "Shm": "ষ্ম", "Shp": "ষ্প", "Shph": "ষ্ফ", "Sl": "শ্ল", "Sm": "শ্ম",
    "Sn": "শ্ন", "St": "শ্ত", "T": "ট", "TT": "ট্ট", "Th": "ঠ",
    "Tm": "ট্ম", "U": "ূ", "U`": "ূ", "Y": "য়", "Z": "্য",
    "^": "ঁ", "^`": "^", "`": "", "a": "া", "aZ": "অ্যা",
    "a`": "া", "b": "ব", "bb": "ব্ব", "bd": "ব্দ", "bdh": "ব্ধ",
    "bh": "ভ", "bhl": "ভ্ল", "bj": "ব্জ", "bl": "ব্ল", "c": "চ",
    "cNG": "চ্ঞ", "cc": "চ্চ", "cch": "চ্ছ", "ch": "ছ", "d": "দ",
    "dbh": "দ্ভ", "dd": "দ্দ", "ddh": "দ্ধ", "dg": "দ্গ", "dgh": "দ্ঘ",
    "dh": "ধ", "dhm": "ধ্ম", "dhn": "ধ্ন", "dm": "দ্ম", "dv": "দ্ভ",
    "e": "ে", "e`": "ে", "ee": "ী", "ee`": "ী", "f": "ফ",
    "fl": "ফ্ল", "g": "গ", "gG": "জ্ঞ", "gN": "গ্ণ", "gdh": "গ্ধ",
    "gg": "জ্ঞ", "gh": "ঘ", "ghn": "ঘ্ন", "gl": "গ্ল", "gm": "গ্ম",
    "gn": "গ্ন", "h": "হ", "hN": "হ্ণ", "hl": "হ্ল", "hm": "হ্ম",
    "hn": "হ্ন", "i": "ি", "i`": "ি", "j": "জ", "jNG": "জ্ঞ",
    "jh": "ঝ", "jj": "জ্জ", "jjh": "জ্ঝ", "k": "ক", "kSh": "ক্ষ",
    "kShN": "ক্ষ্ণ", "kShm": "ক্ষ্ম", "kT": "ক্ট", "kh": "খ", "kk": "ক্ক",
    "kkh": "ক্ষ", "kkhN": "ক্ষ্ণ", "kkhm": "ক্ষ্ম", "kl": "ক্ল", "ks": "ক্স",
    "ksh": "কশ", "kt": "ক্ত", "kx": "ক্ষ", "kxN": "ক্ষ্ণ", "kxm": "ক্ষ্ম",
    "l": "ল", "lD": "ল্ড", "lT": "ল্ট", "lb": "ল্ব", "lbh": "ল্ভ",
    "ldh": "ল্ধ", "lg": "ল্গ", "lgh": "লঘ", "lk": "ল্ক", "lkh": "লখ",
    "ll": "ল্ল", "lm": "ল্ম", "lp": "ল্প", "lph": "লফ", "lv": "ল্ভ",
    "m": "ম", "mb": "ম্ব", "mbh": "ম্ভ", "mf": "ম্ফ", "ml": "ম্ল",
    "mm": "ম্ম", "mn": "ম্ন", "mp": "ম্প", "mph": "ম্ফ", "mpl": "মপ্ল",
    "mth": "ম্থ", "mv": "ম্ভ", "n": "ন", "nD": "ন্ড", "nT": "ন্ট",
    "nTh": "ন্ঠ", "nc": "ঞ্চ", "nch": "ঞ্ছ", "nd": "ন্দ", "ndh": "ন্ধ",
    "ng": "ং", "ngI": "ঙ্গী", "ngO": "ঙ্গো", "ngOI": "ঙ্গৈ", "ngOU": "ঙ্গৌ",
    "ngU": "ঙ্গূ", "nga": "ঙ্গা", "nge": "ঙ্গে", "ngh": "ঙ্ঘ", "ngi": "ঙ্গি",
    "ngo": "ঙ্গ", "ngr": "ংর", "ngu": "ঙ্গু", "nj": "ঞ্জ", "njh": "ঞ্ঝ",
    "nk": "ঙ্ক", "nkh": "ঙ্খ", "nm": "ন্ম", "nn": "ন্ন", "ns": "ন্স",
    "nsh": "নশ", "nt": "ন্ত", "nth": "ন্থ", "o": "", "oZ": "অ্য",
    "o`": "", "oo": "ু", "oo`": "ু", "p": "প", "pT": "প্ট",
    "ph": "ফ", "phl": "ফ্ল", "pl": "প্ল", "pn": "প্ন", "pp": "প্প",
    "ps": "প্স", "psh": "পশ", "pt": "প্ত", "q": "ক", "r": "র",
    "rZ": "র‍্য", "rr": "রর", "rrZ": "রর‍্য", "rri": "ৃ", "rri`": "ৃ",
    "rry": "রর‍্য", "ry": "র‍্য", "s": "স", "sT": "স্ট", "sf": "স্ফ",
    "sh": "শ", "shc": "শ্চ", "shch": "শ্ছ", "shl": "শ্ল", "shm": "শ্ম",
    "shn": "শ্ন", "sht": "শ্ত", "sk": "স্ক", "skh": "স্খ", "skl": "স্ক্ল",
    "sl": "স্ল", "sm": "স্ম", "sn": "স্ন", "sp": "স্প", "sph": "স্ফ",
    "spl": "স্প্ল", "st": "স্ত", "sth": "স্থ", "t": "ত", "t``": "ৎ",
    "th": "থ", "tm": "ত্ম", "tn": "ত্ন", "tt": "ত্ত", "tth": "ত্থ",
    "u": "ু", "u`": "ু", "v": "ভ", "vl": "ভ্ল", "w": "ও",
    "x": "ক্স", "y": "্য", "z": "য",
  }));
  const longest = Math.max(...Array.from(patterns.keys(), key => key.length));
  const vowel = c => /[aeiou]/i.test(c);
  const letter = c => /[a-z]/i.test(c);
  const consonant = c => letter(c) && !vowel(c);
  const vowels = { OI: "ঐ", OU: "ঔ", O: "ও", rri: "ঋ", oo: "উ", i: "ই", I: "ঈ", u: "উ", U: "ঊ", ee: "ঈ", e: "এ" };

  function replace(key, prev, next) {
    const start = !letter(prev);
    const afterConsonant = consonant(prev);
    if (key in vowels && !afterConsonant &&
        (next !== "`" || ["OI", "OU", "O", "rri"].includes(key))) return vowels[key];
    switch (key) {
      case ".": if (/[0-9]/.test(next)) return "."; break;
      case "o": if (!afterConsonant) return start || prev === "o" ? "অ" : "ও"; break;
      case "a": if (!afterConsonant && next !== "`") return start || prev === "a" ? "আ" : "য়া"; break;
      case "y": if (!afterConsonant) return start ? "ইয়" : "য়"; break;
      case "x": if (start) return "এক্স"; break;
      case "w":
        if (start && vowel(next)) return "ওয়";
        if (afterConsonant) return "্ব";
        break;
      case "rr":
        if (!afterConsonant && consonant(next) && next !== "r") return "র্";
        if (afterConsonant && prev !== "r") return "্রর";
        break;
      case "r": if (afterConsonant && !"rywxZ".includes(prev)) return "্র"; break;
      case "ry": case "rZ": if (afterConsonant && !"rywx".includes(prev)) return "্র্য"; break;
    }
    return patterns.get(key);
  }

  return raw => {
    const input = raw.replace(/[A-Z]/g, c => "OIUDGJNRSTYZ".includes(c) ? c : c.toLowerCase());
    let result = "";
    for (let i = 0; i < input.length;) {
      let key = input.slice(i, i + longest);
      while (key && !patterns.has(key)) key = key.slice(0, -1);
      if (!key) result += input[i++];
      else {
        result += replace(key, input[i - 1] || " ", input[i + key.length] || " ");
        i += key.length;
      }
    }
    return result;
  };
})();
