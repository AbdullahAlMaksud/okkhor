//! A short-lived child speaks newline-delimited JSON over private process pipes.
//! No localhost listener, credential arguments, or microphone in the keyboard.
use crate::{err, R};
use std::{
    io::{BufRead, BufReader, Read, Write},
    os::windows::process::CommandExt,
    path::PathBuf,
    process::{Child, Command, Stdio},
    sync::{
        mpsc::{self, Receiver, TryRecvError},
        Mutex,
    },
    time::{Duration, Instant},
};
use tauri::{AppHandle, Emitter};

const MISSING: &str = "ভয়েস টাইপিং পেজ থেকে অক্ষর ভয়েস বান্ডেল ইনস্টল করুন।";
pub fn model() -> PathBuf {
    okkhor_engine::folder().join("ggml-bangla-small-q5.bin")
}
pub fn key() -> R<keyring::Entry> {
    keyring::Entry::new("org.okkhor.keyboard", "Groq").map_err(err)
}

fn worker() -> PathBuf {
    #[cfg(feature = "smoke")]
    return std::env::current_exe()
        .unwrap()
        .with_file_name("okkhor-voice.exe");
    #[cfg(not(feature = "smoke"))]
    okkhor_engine::folder()
        .join("voice-v1")
        .join("OkkhorVoice.exe")
}
pub fn installed() -> bool {
    let path = worker();
    path.is_file()
        && (cfg!(feature = "smoke")
            || [
                "whisper-cli.exe",
                "ggml-base.dll",
                "ggml-cpu.dll",
                "ggml.dll",
                "SDL2.dll",
                "whisper.dll",
            ]
            .iter()
            .all(|name| path.with_file_name("whisper").join(name).is_file()))
}

struct Request {
    child: Child,
    events: Receiver<(String, String)>,
    started: Instant,
    heartbeat: Instant,
    stopped: bool,
}
impl Drop for Request {
    fn drop(&mut self) {
        self.child.stdin.take();
        if !matches!(self.child.try_wait(), Ok(Some(_))) {
            let _ = self.child.kill();
            let _ = self.child.wait();
        }
    }
}
impl Request {
    fn new(mode: &str) -> R<Self> {
        if !installed() {
            return Err(MISSING.into());
        }
        let mut child = Command::new(worker())
            .arg(mode)
            .creation_flags(0x08000000)
            .stdin(Stdio::piped())
            .stdout(Stdio::piped())
            .stderr(Stdio::null())
            .spawn()
            .map_err(err)?;
        let output = child.stdout.take().ok_or("ভয়েসের উত্তর পাওয়া যায়নি")?;
        let (tx, events) = mpsc::channel();
        let now = Instant::now();
        let req = Self {
            child,
            events,
            started: now,
            heartbeat: now,
            stopped: false,
        };
        std::thread::Builder::new()
            .name("voice-events".into())
            .spawn(move || {
                // Bound malformed output even if a damaged installation is present.
                for line in BufReader::new(output.take(512 * 1024))
                    .lines()
                    .map_while(Result::ok)
                {
                    let Ok(pair) = serde_json::from_str::<(String, String)>(&line) else {
                        break;
                    };
                    if tx.send(pair).is_err() {
                        break;
                    }
                }
            })
            .map_err(err)?;
        Ok(req)
    }
    fn signal(&mut self, b: u8) -> R<()> {
        self.child
            .stdin
            .as_mut()
            .ok_or("ভয়েস সংযোগ বন্ধ")?
            .write_all(&[b])
            .map_err(err)
    }
    fn next(&mut self, app: Option<&AppHandle>, limit: u64) -> R<Option<String>> {
        if self.started.elapsed() > Duration::from_secs(limit) {
            return Err("ভয়েস টাইপিংয়ের সময়সীমা পেরিয়েছে।".into());
        }
        loop {
            match self.events.try_recv() {
                Ok((k, v)) => match k.as_str() {
                    "ok" => return Ok(Some(v)),
                    "error" => return Err(v),
                    "status" => {
                        if let Some(a) = app {
                            let _ = a.emit("voice-status", v);
                        }
                    }
                    "progress" => {
                        if let (Some(a), Ok(n)) = (app, v.parse::<u32>()) {
                            let _ = a.emit("progress", n);
                        }
                    }
                    _ => return Err("অজানা ভয়েস বার্তা".into()),
                },
                Err(TryRecvError::Empty) => return Ok(None),
                Err(TryRecvError::Disconnected) => {
                    return Err("ভয়েস বান্ডেল সাড়া দেয়নি। আবার চেষ্টা করুন।".into())
                }
            }
        }
    }
    fn wait(mut self, app: Option<&AppHandle>, limit: u64) -> R<String> {
        loop {
            if let Some(result) = self.next(app, limit)? {
                return Ok(result);
            }
            std::thread::sleep(Duration::from_millis(40));
        }
    }
}
pub fn check() -> bool {
    matches!(Request::new("--check-package").and_then(|r|r.wait(None,15)),Ok(reply) if reply=="voice-v1")
}
pub fn devices() -> Vec<String> {
    Request::new("--devices")
        .and_then(|r| r.wait(None, 4))
        .ok()
        .and_then(|s| serde_json::from_str(&s).ok())
        .unwrap_or_default()
}
pub fn download(app: &AppHandle) -> R<()> {
    Request::new("--download")?
        .wait(Some(app), 1810)
        .map(|_| ())
}
pub fn action(app: AppHandle, action: String) -> R<Option<String>> {
    static ACTIVE: Mutex<Option<Request>> = Mutex::new(None);
    let mut active = ACTIVE.lock().unwrap_or_else(|e| e.into_inner());
    let result = (|| -> R<Option<String>> {
        match action.as_str() {
            "start" => {
                let mut req = Request::new(if cfg!(feature = "smoke") {
                    "--smoke-record"
                } else {
                    "--record"
                })?;
                req.signal(b'R')?;
                *active = Some(req);
            }
            "stop" => {
                if let Some(r) = active.as_mut() {
                    if !r.stopped {
                        r.signal(b'S')?;
                        r.stopped = true;
                    }
                }
            }
            "poll" => {
                if let Some(r) = active.as_mut() {
                    let text = r.next(Some(&app), 190)?;
                    if text.is_none()
                        && !r.stopped
                        && r.heartbeat.elapsed() >= Duration::from_millis(500)
                    {
                        r.signal(b'.')?;
                        r.heartbeat = Instant::now();
                    }
                    return Ok(text);
                } else {
                    return Ok(Some(String::new()));
                }
            }
            _ => {
                *active = None;
            }
        }
        Ok(None)
    })();
    if !matches!(result, Ok(None)) || active.is_none() {
        *active = None;
        let _ = app.emit("voice-status", "idle");
    }
    result
}
