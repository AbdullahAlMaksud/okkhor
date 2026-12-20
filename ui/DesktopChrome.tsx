import { useEffect, useState } from "react";
import { getCurrentWindow } from "@tauri-apps/api/window";
import { invoke } from "@tauri-apps/api/core";
import { ArrowUpRight, Copy, Globe, Mail, Maximize2, Minimize2, Minus, X } from "lucide-react";
import "./desktop.css";

type Feedback = { onError: (reason: unknown) => void };

export function WindowControls({ onError }: Feedback) {
  const [maximized, setMaximized] = useState(false);
  useEffect(() => {
    const win = getCurrentWindow();
    const update = () => win.isMaximized().then(setMaximized);
    void update();
    const subscription = win.onResized(update);
    return () => { void subscription.then((off) => off()); };
  }, []);
  const resize = maximized ? "আগের মাপে ফেরান" : "বড় করুন";
  return (
    <div className="title-strip" data-tauri-drag-region>
      <div className="traffic" role="group" aria-label="উইন্ডো নিয়ন্ত্রণ">
        <button aria-label="মিনিমাইজ করুন" title="মিনিমাইজ করুন"
          onClick={() => getCurrentWindow().minimize().catch(onError)}><Minus /></button>
        <button aria-label={resize} title={resize} aria-pressed={maximized}
          onClick={() => getCurrentWindow().toggleMaximize().catch(onError)}>
          {maximized ? <Minimize2 /> : <Maximize2 />}
        </button>
        <button aria-label="খাতা বন্ধ করুন" title="খাতা বন্ধ করুন · কীবোর্ড চালু থাকবে"
          onClick={() => getCurrentWindow().close().catch(onError)}><X /></button>
      </div>
    </div>
  );
}

export function About({ logo, version, onError }: Feedback & { logo: string; version: string }) {
  const open = (target: string) => invoke("about_link", { target }).catch(onError);
  return (
    <div className="about">
      <section>
        <div className="about-brand">
          <img src={logo} alt="" width="66" height="66" />
          <div>
            <div className="about-name">অক্ষর <span>v{version}</span></div>
            <small>ফোনেটিক ও জাতীয় বাংলা কীবোর্ড</small>
          </div>
        </div>
        <div className="author">
          <small>নির্মাতা</small>
          <b>Abdullah Al Maksud</b>
          <button onClick={() => open("contact")}><Mail />maksud.workspace@gmail.com<ArrowUpRight /></button>
          <button onClick={() => open("website")}><Globe />abdullahalmaksud.com<ArrowUpRight /></button>
        </div>
      </section>
      <h2>আরও সফটওয়্যার</h2>
      <section>
        <button className="about-flowcopy" onClick={() => open("flowcopy")}>
          <Copy />
          <span>FlowCopy<small>Windows-এ ফাইল কপি ও স্থানান্তর করুন</small></span>
          <ArrowUpRight />
        </button>
      </section>
    </div>
  );
}
