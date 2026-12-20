import React, { useState, useEffect, useRef } from "react";
import { nationalKey } from "./national";
import { version } from "../package.json";
import { createRoot } from "react-dom/client";
import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import { getCurrentWindow } from "@tauri-apps/api/window";
import {
  Keyboard,
  Mic,
  Settings2,
  Settings,
  Minus,
  BookOpen,
  Check,
  Copy,
  Cloud,
  Download,
  HardDrive,
  Plus,
  Trash2,
  GripVertical,
  Square,
  AudioLines,
  ChevronRight,
  Feather,
  LoaderCircle,
  Palette,
  Grid2X2,
  Info as InfoIcon,
  Sun,
  Moon,
} from "lucide-react";
import "@fontsource-variable/noto-serif";
import "@fontsource-variable/noto-serif-bengali";
import { Choice } from "./Choice";
import "./style.css";
import "./choice.css";
const englishLogo = new URL("./english.svg", import.meta.url).href;
import { About, WindowControls } from "./DesktopChrome";
import { KeyMap } from "./KeyMap";
const logo = new URL("./okkhor.svg", import.meta.url).href;

type Config = {
  bangla: boolean;
  national: boolean;
  system_phonetic: boolean;
  learning: boolean;
  cloud: boolean;
  dark: boolean;
  color: boolean;
  mic: string;
  bar: boolean;
  bar_size: "compact" | "small" | "normal";
  vertical_suggestions: boolean;
  toggle: number;
  voice: number;
  gpu: boolean;
  mixed: boolean;
};
type Info = {
  cfg: Config;
  words: string[][];
  model: boolean;
  cli: boolean;
  startup: boolean | null;
  gnomeSetup: boolean;
  hasKey: boolean;
  mics: string[];
};
const tabs = [
  ["লেখার খাতা", Keyboard],
  ["ভয়েস টাইপিং", Mic],
  ["অভিধান", BookOpen],
  ["সেটিংস", Settings2],
  ["কী-ম্যাপ", Grid2X2],
  ["অক্ষর সম্পর্কে", InfoIcon],
] as const;
const barSizes = [
  ["compact", "কম্প্যাক্ট"],
  ["small", "স্মল"],
  ["normal", "নরমাল"],
] as const;
const shortcuts: Record<number, string> = {
  123: "F12",
  120: "F9",
  119: "F8",
  800: "Ctrl + Alt + Space",
  854: "Ctrl + Alt + V",
  844: "Ctrl + Alt + L",
};
const linux = navigator.userAgent.includes("Linux");
const mini = location.hash === "#bar";
if (mini) document.documentElement.classList.add("floating-window");
const bn = (n: number) => n.toLocaleString("bn-BD");
function Toggle({ on, change }: { on: boolean; change: () => void }) {
  return (
    <button
      className={"toggle " + (on ? "active" : "")}
      role="switch"
      aria-checked={on}
      onClick={change}
    >
      <i />
    </button>
  );
}
function Row({
  title,
  desc,
  children,
}: {
  title: string;
  desc?: string;
  children: React.ReactNode;
}) {
  return (
    <div className="row">
      <div>
        <b>{title}</b>
        <small>{desc}</small>
      </div>
      {children}
    </div>
  );
}

function App() {
  const [loadFailed, setLoadFailed] = useState(false);
  const [info, setInfo] = useState<Info>(),
    [page, pageTo] = useState("__OKKHOR_SETTINGS__" in window ? 3 : 0),
    [message, setMessage] = useState(""),
    [progress, setProgress] = useState(-1);
  const [status, setStatus] = useState("idle"),
    [sec, setSec] = useState(0),
    [token, setToken] = useState("");
  const [roman, romanTo] = useState(""),
    [word, wordTo] = useState(""),
    [query, search] = useState("");
  const [text, write] = useState(""),
    [choices, setChoices] = useState<string[]>([]),
    [selected, select] = useState(0),
    [raw, setRaw] = useState("");
  const [external, setExternal] = useState<boolean | null>(null);
  const pad = useRef<HTMLTextAreaElement>(null),
    activeChoice = useRef<HTMLButtonElement>(null),
    toast = useRef(0),
    dictating = useRef(false);
  const inline = useRef<{
      start: number;
      end: number;
      original: string;
    } | null>(null),
    epoch = useRef(0),
    pending = useRef(0);
  const virama = useRef(false);
  const sequence = useRef(Promise.resolve()),
    buffer = useRef({ raw: "", words: [] as string[], pos: 0 });
  const notice = (s: unknown) => {
    setMessage(String(s));
    clearTimeout(toast.current);
    toast.current = window.setTimeout(() => setMessage(""), 4200);
  };
  const currentText = useRef("");
  currentText.current = text;
  const refreshId = useRef(0);
  const refresh = (section = page) => {
    const id = ++refreshId.current;
    return invoke<Info>("state", { page: section }).then((next) => {
      if (id === refreshId.current) {
        setInfo(next);
        setLoadFailed(false);
        return next;
      }
    }).catch((e) => {
      if (id === refreshId.current) {
        setLoadFailed(true);
        notice(e);
      }
    });
  };
  const sync = (cfg: Config) => setInfo((x) => (x ? { ...x, cfg } : x));
  const edit = (patch: Partial<Config>) =>
    invoke("configure", { cfg: { ...info!.cfg, ...patch } }).catch(notice);
  const ready = !!info;
  useEffect(() => {
    if (!mini && !linux && ready) void invoke("startup_ready");
  }, [ready]);
  const recording = status === "recording",
    busy = status === "processing";
  useEffect(() => {
    activeChoice.current?.scrollIntoView({ block: "nearest", inline: "nearest" });
  }, [selected, choices]);
  useEffect(() => {
    if (!mini && !linux) {
      invoke<string>("editor_draft").then(write).catch(notice).finally(() => refresh());
    } else refresh();
    const checkExternal = () =>
      invoke<boolean | null>("input_available")
        .then(setExternal)
        .catch(() => {});
    checkExternal();
    const health = setInterval(checkExternal, 5000);
    const events = [
      ...(!mini && !linux ? [listen<number>("save-draft", async ({payload}) => {
        await sequence.current;
        if (dictating.current) cancel();
        await invoke("saved_draft", { ticket: payload, text: pad.current?.value ?? currentText.current }).catch(notice);
      })] : []),
      listen<Config>("config", (e) => sync(e.payload)),
      listen<number>("progress", (e) => setProgress(e.payload)),
      listen<string>("voice-status", ({ payload: v }) => {
        if (["idle", "recording", "processing"].includes(v)) {
          setStatus(v);
          if (v === "recording") setSec(0);
        } else {
          notice(v);
          if (!v.includes("অফলাইনে চলছে")) setStatus("idle");
        }
      }),
      listen("open-settings", () => {
        if (!mini) {
          finish();
          pageTo(3);
          refresh(3);
        }
      }),
      listen("open-voice", () => {
        if (!mini) {
          pageTo(0);
          setTimeout(() => pad.current?.focus(), 100);
        }
      }),
    ];
    const blur = () => {
      if (dictating.current) cancel();
    };
    window.addEventListener("blur", blur);
    return () => {
      window.removeEventListener("blur", blur);
      clearInterval(health);
      events.forEach((f) => f.then((off) => off()));
    };
  }, []);
  useEffect(() => {
    if (recording) {
      const t = setInterval(() => setSec((x) => x + 1), 1000);
      return () => clearInterval(t);
    }
  }, [recording]);
  useEffect(() => {
    document.documentElement.classList.toggle("dark", !!info?.cfg.dark);
    document.documentElement.classList.toggle(
      "color",
      !info?.cfg.dark && !!info?.cfg.color,
    );
  }, [info?.cfg.dark, info?.cfg.color]);
  function insert(s: string) {
    const el = pad.current;
    if (!el || !s) return;
    el.setRangeText(s, el.selectionStart, el.selectionEnd, "end");
    write(el.value);
  }
  // The active word occupies a single, owned range of the textarea.
  function paint(value: string) {
    const el = pad.current;
    if (!el) return;
    const start = el.selectionStart,
      end = el.selectionEnd;
    const span = inline.current ?? {
      start,
      end,
      original: el.value.slice(start, end),
    };
    el.setRangeText(value, span.start, span.end, "end");
    inline.current = { ...span, end: span.start + value.length };
    write(el.value);
    if (
      el.scrollHeight > el.clientHeight &&
      el.selectionEnd === el.value.length
    )
      el.scrollTop = el.scrollHeight;
  }
  function clearDraft() {
    virama.current = false;
    buffer.current = { raw: "", words: [], pos: 0 };
    inline.current = null;
    setRaw("");
    setChoices([]);
    select(0);
  }
  function update(r: string, words: string[], pos = 0) {
    if (!r) {
      if (inline.current) paint(inline.current.original);
      clearDraft();
      return;
    }
    buffer.current = { raw: r, words, pos };
    paint(words[pos] ?? r);
    setRaw(r);
    setChoices(words);
    select(pos);
  }
  function commit(suffix = "", index?: number) {
    const { raw, words, pos } = buffer.current,
      n = index ?? pos;
    if (words.length && info?.cfg.learning && n > 0)
      invoke("dictionary", { raw, word: words[n] }).then(() => refresh()).catch(notice);
    if (raw && n !== pos) paint(words[n] ?? raw);
    clearDraft();
    insert(suffix);
  }
  function finish() {
    epoch.current++;
    pending.current = 0;
    commit();
  }
  function queue(f: (ticket: number) => Promise<void>) {
    const ticket = epoch.current;
    pending.current++;
    sequence.current = sequence.current
      .then(async () => {
        if (epoch.current !== ticket) return;
        try {
          await f(ticket);
        } finally {
          if (epoch.current === ticket) pending.current--;
        }
      })
      .catch(notice);
  }
  async function voice() {
    if (!linux && !info?.cli && !dictating.current) {
      finish();
      pageTo(1);
      refresh(1);
      return;
    }
    if (dictating.current) {
      await invoke("dictate", { action: "stop" }).catch(notice);
      return;
    }
    if (recording || busy) return;
    try {
      finish();
      pad.current?.focus();
      dictating.current = true;
      await invoke("dictate", { action: "start" });
      while (dictating.current) {
        await new Promise((r) => setTimeout(r, 140));
        if (!dictating.current) return;
        const result = await invoke<string | null>("dictate", {
          action: "poll",
        });
        if (result !== null) {
          if (document.activeElement === pad.current && pad.current)
            insert(result);
          else if (result) notice("ফোকাস বদলে যাওয়ায় লেখা বাতিল হয়েছে");
          break;
        }
      }
    } catch (e) {
      notice(e);
    } finally {
      dictating.current = false;
    }
  }
  function cancel() {
    dictating.current = false;
    invoke("dictate", { action: "cancel" }).catch(notice);
    setStatus("idle");
  }
  function key(e: React.KeyboardEvent<HTMLTextAreaElement>) {
    const k = e.key,
      cfg = info!.cfg;
    const combo =
      e.keyCode +
      (e.ctrlKey ? 256 : 0) +
      (e.altKey ? 512 : 0) +
      (e.shiftKey ? 1024 : 0);
    if (combo === cfg.toggle || combo === cfg.voice) {
      e.preventDefault();
      if (!e.repeat) {
        if (combo === cfg.toggle) {
          finish();
          edit({ bangla: !cfg.bangla });
        } else voice();
      }
      return;
    }
    if (k === "Escape" && dictating.current) {
      cancel();
      return;
    }
    if (dictating.current && k.length === 1) {
      e.preventDefault();
      return;
    }
    if (cfg.bangla && cfg.national && !e.nativeEvent.isComposing && !e.metaKey) {
      const alt = e.getModifierState("AltGraph");
      if (alt || (!e.ctrlKey && !e.altKey)) {
        const symbol = /^[a-z]$/i.test(k) ? (e.shiftKey ? k.toUpperCase() : k.toLowerCase()) : k;
        const output = nationalKey(symbol, virama.current, alt);
        if (output !== undefined) {
          e.preventDefault();
          if (!virama.current && symbol === "g" && !alt) {
            virama.current = true;
            paint(output);
          } else if (virama.current) {
            paint(output || inline.current?.original || "");
            clearDraft();
          } else insert(output);
          return;
        }
        if (!["Shift", "Control", "Alt", "AltGraph", "CapsLock"].includes(k)) finish();
        return;
      }
    }
    if (e.ctrlKey || e.altKey || e.metaKey || !cfg.bangla) finish();
    if (
      !cfg.bangla ||
      e.ctrlKey ||
      e.altKey ||
      e.metaKey ||
      e.nativeEvent.isComposing
    )
      return;
    if (
      [
        "ArrowLeft",
        "ArrowRight",
        "Tab",
        "Home",
        "End",
        "Delete",
        "PageUp",
        "PageDown",
      ].includes(k)
    ) {
      finish();
      return;
    }
    if (
      k.length !== 1 &&
      !["Backspace", "Enter", "Escape", "ArrowUp", "ArrowDown"].includes(k)
    )
      return;
    if (
      !buffer.current.raw &&
      pending.current === 0 &&
      ["ArrowUp", "ArrowDown", "Backspace", "Enter"].includes(k) &&
      !raw
    )
      return;
    if (k.length === 1 && k.charCodeAt(0) > 127) return;
    e.preventDefault();
    queue(async (ticket) => {
      const { raw, words, pos } = buffer.current;
      if (k === ",") {
        if (raw === ",") {
          paint("্");
          clearDraft();
        } else {
          commit();
          update(",", []);
        }
        return;
      }
      if (raw === "," && k.length === 1) commit();
      if (k === "Escape") {
        update("", []);
        return;
      }
      if (k === "ArrowUp" || k === "ArrowDown") {
        if (words.length)
          update(
            raw,
            words,
            (pos + (k === "ArrowUp" ? -1 : 1) + words.length) % words.length,
          );
        return;
      }
      if (k === "Enter") {
        commit();
        return;
      }
      if (
        k === "Backspace" ||
        /^[A-Za-z0-9^:~]$/.test(k) ||
        k.charCodeAt(0) === 96
      ) {
        if (raw.length === 64 && k !== "Backspace") commit();
        const r = k === "Backspace" ? raw.slice(0, -1) : buffer.current.raw + k;
        const list = r ? await invoke<string[]>("suggest", { raw: r }) : [];
        if (ticket === epoch.current) update(r, list);
        return;
      }
      commit(k === "." ? "।" : k);
    });
  }
  if (!info) return <div className="loading">
    {message || (loadFailed ? "অক্ষর খুলতে সমস্যা হয়েছে" : "অক্ষর খুলছে…")}
    {loadFailed && <button onClick={() => refresh()}>আবার চেষ্টা করুন</button>}
  </div>;
  const c = info.cfg,
    Mode = c.cloud ? Cloud : HardDrive;
  const needsBundle = !linux && !info.cli;
  const voiceText = recording
    ? "শুনছি… " + bn(sec) + " সেকেন্ড"
    : busy
      ? "লেখা তৈরি হচ্ছে…"
      : needsBundle ? "ভয়েস বান্ডেল নিন" : "ভয়েস টাইপিং";
  if (mini) {
    const local = external === false || !c.system_phonetic;
    const openPage = (event: string) =>
      invoke("open_page", { settings: event === "open-settings" })
        .catch(notice);
    return (
      <div className="floating">
        <div className="toolbar" role="toolbar" aria-label="অক্ষর">
          <div
            className="grip"
            title="টেনে সরান"
            onMouseDown={(e) => {
              if (!e.button) getCurrentWindow().startDragging();
            }}
          >
            <GripVertical />
          </div>
          <button
            className="open-okkhor"
            title="অক্ষর খুলুন"
            aria-label="অক্ষর খুলুন"
            onClick={() => openPage("open-voice")}
          >
            <img
              className="app-logo"
              src={c.bangla ? logo : englishLogo}
              alt={c.bangla ? "বাংলা" : "English"}
              draggable={false}
            />
          </button>
          <div className="lang-switch">
            <button
              className={c.bangla ? "active" : ""}
              title={local ? "শুধু লেখার খাতা" : c.national ? "বাংলা জাতীয়" : "বাংলা ফোনেটিক"}
              aria-pressed={c.bangla}
              onClick={() => edit({ bangla: true })}
            >
              বাংলা{local && <i />}
            </button>
            <button
              className={!c.bangla ? "active" : ""}
              title="English"
              aria-pressed={!c.bangla}
              onClick={() => edit({ bangla: false })}
            >
              EN
            </button>
          </div>
          <div className="vline" />
          <button
            className={"tool-mic " + (recording ? "recording" : "")}
            title={recording ? "শুনছি…" : "ভয়েস টাইপিংয়ের খাতা খুলুন"}
            onClick={() => openPage("open-voice")}
          >
            {recording ? (
              <AudioLines />
            ) : busy ? (
              <LoaderCircle className="spin" />
            ) : (
              <Mic />
            )}
          </button>
          <button title="সেটিংস" onClick={() => openPage("open-settings")}>
            <Settings />
          </button>
          <button title="টুলবার লুকান" onClick={() => edit({ bar: false })}>
            <Minus />
          </button>
        </div>
      </div>
    );
  }
  const themes = [
    ["White", Sun],
    ["Color", Palette],
    ["Black", Moon],
  ] as const;
  const activeTheme = c.dark ? 2 : c.color ? 1 : 0;
  const themeSwitch = (compact = false) => (
    <div
      className={"theme-switch" + (compact ? " compact" : "")}
      role="group"
      aria-label="থিম"
    >
      {themes.map(([title, Icon], i) => (
        <button
          key={title}
          type="button"
          title={title}
          aria-label={title}
          aria-pressed={i === activeTheme}
          onClick={() => edit({ dark: i === 2, color: i === 1 })}
        >
          <Icon />
          {!compact && title}
        </button>
      ))}
    </div>
  );
  const counts = text.trim() ? text.trim().split(/\s+/).length : 0;
  const saveWord = () => {
    if (!roman.trim() || !word.trim()) return;
    invoke("dictionary", { raw: roman.trim(), word: word.trim() })
      .then(() => {
        romanTo("");
        wordTo("");
        refresh();
      })
      .catch(notice);
  };
  return (
    <div className={linux ? "shell linux" : "shell windows"}>
      {!linux && <WindowControls onError={notice} />}
      <aside>
        <div className="brand">
          <img className="app-logo" src={logo} alt="" draggable={false} />
          অক্ষর
        </div>
        <nav>
          {tabs.map(([title, Icon], i) => (
            <button
              key={title}
              className={page === i ? "current" : ""}
              onClick={() => {
                if (i !== 0 && dictating.current) cancel();
                commit();
                pageTo(i);
                refresh(i);
              }}
            >
              <Icon />
              {title}
            </button>
          ))}
        </nav>
        <div className="bottom">
          <button className="device" onClick={() => { pageTo(1); refresh(1); }}>
            <Mode />
            <div>
              {needsBundle ? "অক্ষর ভয়েস" : c.cloud ? "Groq Cloud" : "অফলাইন মোড"}
              <small>
                {needsBundle ? "আলাদা বান্ডেল" : c.cloud ? "Whisper Large v3" : "Bangla Whisper Small"}
              </small>
            </div>
            <ChevronRight />
          </button>
          <div className="version">
            Okkhor {version}
            {themeSwitch(true)}
          </div>
        </div>
      </aside>
      <main key={page}>
        <header>
          <div>
            <h1>{tabs[page][0]}</h1>
            <p>
              {
                [
                  c.national ? "জাতীয় লেআউটে gfmd লিখলে আমি হবে।" : "ইংরেজি অক্ষরে টাইপ করলেই বাংলা দেখাবে।",
                  "কণ্ঠ থেকে লেখা তৈরির পদ্ধতি বেছে নিন।",
                  "পছন্দের বানান পরের বার সবার আগে দেখাবে।",
                  "নিজের মতো করে কীবোর্ড সাজান।",
                  "ফোনেটিক ও জাতীয় লেআউটে কোন কী দিয়ে কী লিখবেন দেখুন।",
                  "সংস্করণ, নির্মাতা ও যোগাযোগ",
                ][page]
              }
            </p>
          </div>
          {page === 0 && (
            <div className="segments">
              {["বাংলা", "English"].map((s, i) => (
                <button
                  key={s}
                  className={c.bangla === !i ? "on" : ""}
                  onClick={() => {
                    commit();
                    edit({ bangla: !i });
                    pad.current?.focus();
                  }}
                >
                  {s}
                </button>
              ))}
            </div>
          )}
        </header>
        {page === 0 && (
          <>
            <section className="sheet">
              <div className="top">
                <span>
                  <Feather />
                  <Choice
                    layout
                    label="বাংলা কীবোর্ড লেআউট"
                    value={c.national ? "national" : "phonetic"}
                    options={[
                      { value: "phonetic", label: "ফোনেটিক" },
                      { value: "national", label: "জাতীয়" },
                    ]}
                    onChange={(value) => {
                      finish();
                      edit({ national: value === "national", bangla: true });
                      pad.current?.focus();
                    }}
                  />
                  <button
                    className="view-keymap"
                    title="নির্বাচিত লেআউটের কী-ম্যাপ দেখুন"
                    onClick={() => {
                      if (dictating.current) cancel();
                      finish();
                      pageTo(4);
                    }}
                  >
                    <Grid2X2 /> কী-ম্যাপ
                  </button>
                </span>
                <button
                  title="কপি করুন"
                  onClick={async () => {
                    commit();
                    try {
                      await navigator.clipboard.writeText(pad.current!.value);
                      notice("কপি হয়েছে");
                    } catch {
                      notice("Ctrl + C দিয়ে কপি করুন");
                    }
                  }}
                >
                  <Copy />
                  কপি
                </button>
              </div>
              <textarea
                autoFocus
                ref={pad}
                value={text}
                spellCheck={false}
                placeholder={c.bangla ? "এখানে লিখুন…" : "Start typing…"}
                onKeyDown={key}
                // setRangeText changes the DOM without firing input. React's change
                // tracker can then miss a native edit back to the previous value.
                onInput={(e) => {
                  epoch.current++;
                  pending.current = 0;
                  clearDraft();
                  write(e.currentTarget.value);
                }}
                onMouseDown={finish}
                onBlur={finish}
              />
              <div className={c.vertical_suggestions ? "suggestions vertical" : "suggestions"} role="group" aria-label="বানানের সাজেশন">
                {choices.length > 0 ? (
                  choices.map((w, i) => (
                    <button
                      ref={i === selected ? activeChoice : null}
                      aria-pressed={i === selected}
                      className={i === selected ? "chosen" : ""}
                      key={w}
                      onMouseDown={(e) => {
                        e.preventDefault();
                        commit("", i);
                      }}
                    >
                      {w}
                    </button>
                  ))
                ) : (
                  <span>
                    {bn(counts)} শব্দ <em>·</em> {bn(Array.from(text).length)}{" "}
                    অক্ষর
                  </span>
                )}
              </div>
              <div className="foot">
                <button
                  id="voice-toggle"
                  className={recording ? "primary live" : "primary"}
                  disabled={busy}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={voice}
                >
                  {busy ? (
                    <LoaderCircle className="spin" />
                  ) : recording ? (
                    <Square />
                  ) : (
                    <Mic />
                  )}
                  {voiceText}
                </button>
                {dictating.current ? (
                  <button onClick={cancel}>বাতিল</button>
                ) : (
                  <span>
                    <Mode />
                    {needsBundle ? "ঐচ্ছিক" : c.cloud ? "ক্লাউড" : "অফলাইন"}
                  </span>
                )}
              </div>
            </section>
            <div className="tips">
              <span>
                <kbd>{shortcuts[c.toggle]}</kbd> ভাষা বদল
              </span>
              <span>
                <kbd>{shortcuts[c.voice]}</kbd> ভয়েস
              </span>
              <span>
                <kbd>↑ ↓</kbd> শব্দ নির্বাচন
              </span>
            </div>
          </>
        )}
        {page === 1 && needsBundle && (
          <section className="voice-bundle">
            <Mic />
            <h2>অক্ষর ভয়েস</h2>
            <p>ভয়েস টাইপিং চালু করতে আলাদা বান্ডেলটি একবার ইনস্টল করুন।</p>
            <ol>
              <li>ডাউনলোড পেজ থেকে <b>Okkhor-Voice-x64.exe</b> নিন।</li>
              <li>ফাইলটি চালিয়ে ইনস্টল করুন। তারপর এখানে ফিরে আবার পরীক্ষা করুন।</li>
              <li>অফলাইনে ব্যবহারের জন্য বাংলা মডেল ডাউনলোড করুন অথবা ক্লাউডের জন্য নিজের Groq API Key দিন।</li>
            </ol>
            <div>
              <button className="primary" onClick={() => invoke("voice_bundle_page").catch(notice)}>
                <Download /> ডাউনলোড পেজ খুলুন
              </button>
              <button onClick={() => refresh(1).then((state) => {
                if (state && !state.cli) notice("ভয়েস বান্ডেল পাওয়া যায়নি");
              })}>আবার পরীক্ষা করুন</button>
            </div>
          </section>
        )}
        {page === 1 && !needsBundle && (
          <>
            <div className="modes">
              {["অফলাইন", "ক্লাউড"].map((t, i) => (
                <button
                  key={t}
                  className={c.cloud === !!i ? "mode chosen" : "mode"}
                  onClick={() => edit({ cloud: !!i })}
                >
                  {i ? <Cloud /> : <HardDrive />}
                  <b>{t}</b>
                  <small>
                    {i ? "Groq • ইন্টারনেট প্রয়োজন" : "অডিও এই পিসিতেই থাকে"}
                  </small>
                  {c.cloud === !!i && <Check />}
                </button>
              ))}
            </div>
            <section>
              {c.cloud ? (
                <>
                  <Row
                    title="Groq API Key"
                    desc="ক্লাউড চালু থাকলে অডিও Groq-এ যাবে। নিজের অ্যাকাউন্টের ব্যবহারের সীমা প্রযোজ্য।"
                  >
                    <Cloud />
                  </Row>
                  <div className="form">
                    <input
                      type="password"
                      placeholder={info.hasKey ? "কী সংরক্ষিত আছে" : "gsk_…"}
                      value={token}
                      onChange={(e) => setToken(e.target.value)}
                    />
                    <button
                      className="primary"
                      disabled={!token.trim()}
                      onClick={() =>
                        invoke("credential", { value: token })
                          .then(() => {
                            setToken("");
                            refresh();
                            notice("কী সংরক্ষিত হয়েছে");
                          })
                          .catch(notice)
                      }
                    >
                      সংরক্ষণ
                    </button>
                    {info.hasKey && (
                      <button
                        onClick={() =>
                          invoke("credential", { value: "" })
                            .then(() => refresh())
                            .catch(notice)
                        }
                      >
                        <Trash2 />
                      </button>
                    )}
                  </div>
                </>
              ) : (
                <>
                  <Row
                    title="Bangla Whisper Small"
                    desc={
                      !info.cli
                        ? "whisper-cli ইনস্টল করা নেই"
                        : info.model
                          ? "১৬৭ MiB • ব্যবহারের জন্য প্রস্তুত"
                          : "একবার ১৬৭ MiB ডাউনলোড করুন"
                    }
                  >
                    {info.model ? (
                      <Check />
                    ) : (
                      <button
                        className="primary"
                        disabled={progress >= 0}
                        onClick={() => {
                          setProgress(0);
                          invoke("download")
                            .then(() => refresh())
                            .catch(notice)
                            .finally(() => setProgress(-1));
                        }}
                      >
                        <Download />
                        {progress >= 0 ? bn(progress) + "%" : "ডাউনলোড"}
                      </button>
                    )}
                  </Row>
                  <Row
                    title="GPU ব্যবহার"
                    desc="সমর্থিত Whisper বিল্ডে চালু হবে।"
                  >
                    <Toggle on={c.gpu} change={() => edit({ gpu: !c.gpu })} />
                  </Row>
                </>
              )}
              <Row
                title="বাংলা ও English"
                desc="পরিচিত প্রযুক্তির শব্দ ইংরেজি অক্ষরে রাখুন।"
              >
                <Toggle on={c.mixed} change={() => edit({ mixed: !c.mixed })} />
              </Row>
              <Row title="মাইক্রোফোন" desc="একবারে সর্বোচ্চ ৬০ সেকেন্ড">
                <Choice
                  label="মাইক্রোফোন"
                  value={c.mic}
                  options={[
                    { value: "", label: "সিস্টেম ডিফল্ট" },
                    ...Array.from(new Set(info.mics.filter(Boolean))).map(
                      (value) => ({ value, label: value }),
                    ),
                  ]}
                  onChange={(value) => edit({ mic: value })}
                />
              </Row>
            </section>
          </>
        )}
        {page === 2 && (
          <>
            <section>
              <div className="form">
                <input
                  placeholder="যেমন  bangla"
                  value={roman}
                  onChange={(e) => romanTo(e.target.value)}
                />
                <input
                  placeholder="বাংলা"
                  value={word}
                  onChange={(e) => wordTo(e.target.value)}
                />
                <button className="primary" onClick={saveWord}>
                  <Plus />
                  যোগ করুন
                </button>
              </div>
            </section>
            <div className="filter">
              <b>{bn(info.words.length)}টি শব্দ</b>
              <input
                placeholder="খুঁজুন…"
                value={query}
                onChange={(e) => search(e.target.value)}
              />
            </div>
            <section>
              {info.words.length === 0 && (
                <div className="empty">
                  <BookOpen />
                  সংরক্ষিত শব্দ এখানে দেখা যাবে
                </div>
              )}
              {info.words
                .filter((pair) => pair.some((w) => w.includes(query)))
                .map(([r, w]) => (
                  <Row key={r} title={w} desc={r}>
                    <button
                      title="মুছুন"
                      onClick={() =>
                        invoke("dictionary", { raw: r, word: "" })
                          .then(() => refresh())
                          .catch(notice)
                      }
                    >
                      <Trash2 />
                    </button>
                  </Row>
                ))}
            </section>
          </>
        )}
        {page === 5 && <About logo={logo} version={version} onError={notice} />}
        {page === 4 && <KeyMap initialNational={c.national} />}
        {page === 3 && (
          <section className="settings-panel">
            <Row title="থিম">{themeSwitch()}</Row>
            {info.gnomeSetup && (
              <>
                <Row title="Okkhor Phonetic" desc="আগের কীবোর্ড রেখে Ubuntu-তে অক্ষর যোগ করুন। Super + Space দিয়ে ভাষা বদলান।">
                  <button className="primary" onClick={() => invoke<string>("setup_keyboard", { theme: false }).then(notice).catch(notice)}>
                    কীবোর্ড যোগ করুন
                  </button>
                </Row>
                <Row title="কালো সাজেশন প্যানেল" desc="অক্ষরে কালো প্যানেল ও সাদা বাটনের জন্য Okkhor Suggestions এক্সটেনশন চালু করুন।">
                  <button className="primary" onClick={() => invoke<string>("setup_keyboard", { theme: true }).then(notice).catch(notice)}>
                    চালু করুন
                  </button>
                </Row>
              </>
            )}
            {external !== null && (
              <Row
                title="অন্য অ্যাপে বাংলা"
                desc={
                  external
                    ? "খাতায় বেছে নেওয়া লেআউট অন্য অ্যাপেও ব্যবহার করুন।"
                    : "কীবোর্ড চালু হয়নি। ট্রে থেকে অক্ষর বন্ধ করে আবার খুলুন।"
                }
              >
                <Toggle
                  on={c.system_phonetic}
                  change={() => edit({ system_phonetic: !c.system_phonetic })}
                />
              </Row>
            )}
            <Row title="ভাষা বদল">
              <Choice
                shortcut
                label="ভাষা বদল"
                value={c.toggle}
                options={[123, 120, 119].map((value) => ({
                  value,
                  label: shortcuts[value],
                }))}
                onChange={(value) => edit({ toggle: value })}
              />
            </Row>
            <Row title="ভয়েস টাইপিং">
              <Choice
                shortcut
                label="ভয়েস টাইপিং"
                value={c.voice}
                options={[800, 854, 844].map((value) => ({
                  value,
                  label: shortcuts[value],
                }))}
                onChange={(value) => edit({ voice: value })}
              />
            </Row>
            <Row
              title="বানান মনে রাখুন"
              desc="সাজেশন থেকে বেছে নেওয়া বিকল্প বানান সংরক্ষণ করবে।"
            >
              <Toggle
                on={c.learning}
                change={() => edit({ learning: !c.learning })}
              />
            </Row>
            <Row title="সাজেশনের বিন্যাস">
              <div className="segments suggestions-layout" role="group" aria-label="সাজেশনের বিন্যাস">
                {["পাশাপাশি", "ওপর-নিচে"].map((label, i) => (
                  <button
                    key={label}
                    type="button"
                    aria-pressed={c.vertical_suggestions === !!i}
                    className={c.vertical_suggestions === !!i ? "on" : ""}
                    onClick={() => edit({ vertical_suggestions: !!i })}
                  >
                    {label}
                  </button>
                ))}
              </div>
            </Row>
            <Row title="ভাসমান টুলবার">
              <Toggle on={c.bar} change={() => edit({ bar: !c.bar })} />
            </Row>
            <Row title="টুলবারের মাপ">
              <div role="group" aria-label="টুলবারের মাপ" className="segments bar-sizes">
                {barSizes.map(([value, label]) => (
                  <button
                    key={value}
                    type="button"
                    aria-pressed={c.bar_size === value}
                    className={c.bar_size === value ? "on" : ""}
                    onClick={() => edit({ bar_size: value })}
                  >
                    {label}
                  </button>
                ))}
              </div>
            </Row>
            {info.startup !== null && (
              <Row title="কম্পিউটার চালুর সঙ্গে অক্ষর খুলুন">
                <Toggle
                  on={info.startup}
                  change={() =>
                    invoke("startup", { enabled: !info.startup })
                      .then(() => refresh())
                      .catch(notice)
                  }
                />
              </Row>
            )}
          </section>
        )}
      </main>
      {message && (
        <div role="status" className="toast">
          {message}
        </div>
      )}
    </div>
  );
}
createRoot(document.getElementById("root")!).render(<App />);
