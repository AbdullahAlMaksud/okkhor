//! The optional Windows voice process owns the microphone, networking and model.
//! Only one request per process. Audio never travels through the editor.
#[cfg(windows)]
mod mixed;
#[cfg(windows)]
mod voice;

#[cfg(windows)]
fn send(kind: &str, value: &str) {
    use std::io::Write;
    let mut out = std::io::stdout().lock();
    let _ = writeln!(out, "{}", serde_json::json!([kind, value]));
    let _ = out.flush();
}

#[cfg(windows)]
fn record() -> Result<String, String> {
    use std::{io::Read, sync::mpsc, time::Duration};
    let (tx, rx) = mpsc::channel();
    std::thread::spawn(move || {
        let mut input = std::io::stdin().lock();
        let mut byte = [0];
        while input.read_exact(&mut byte).is_ok() {
            if tx.send(byte[0]).is_err() {
                break;
            }
        }
    });
    if rx.recv_timeout(Duration::from_secs(4)) != Ok(b'R') {
        return Err("No recording request".into());
    }
    #[cfg(feature = "smoke")]
    {
        send("status", "recording");
        while let Ok(command) = rx.recv_timeout(Duration::from_secs(3)) {
            if command == b'S' {
                return Ok("আমার Zoom meeting".into());
            }
            if command != b'.' {
                break;
            }
        }
        Ok(String::new())
    }
    #[cfg(not(feature = "smoke"))]
    {
        let db = okkhor_engine::open().ok_or("ডেটাবেস পাওয়া যায়নি")?;
        let cfg = okkhor_engine::settings(&db);
        drop(db);
        if !cfg.cloud && !voice::model().is_file() {
            return Err("আগে অফলাইন মডেল ডাউনলোড করুন".into());
        }
        voice::record(
            &cfg,
            |s| send("status", s),
            || match rx.try_recv() {
                Ok(c) => Some(c),
                Err(mpsc::TryRecvError::Empty) => None,
                Err(mpsc::TryRecvError::Disconnected) => Some(b'X'),
            },
        )
    }
}

#[cfg(windows)]
fn run() -> Result<String, String> {
    match std::env::args().nth(1).as_deref() {
        Some("--check-package") => {
            let cli = voice::cli();
            if !cli.is_file() {
                return Err("Missing Whisper".into());
            }
            let status = std::process::Command::new(cli)
                .arg("--help")
                .stdout(std::process::Stdio::null())
                .stderr(std::process::Stdio::null())
                .status()
                .map_err(|e| e.to_string())?;
            if !status.success() {
                return Err("Whisper unavailable".into());
            }
            Ok("voice-v1".into())
        }
        Some("--devices") => serde_json::to_string(&voice::devices()).map_err(|e| e.to_string()),
        Some("--download") => {
            voice::download(|n| send("progress", &n.to_string())).map(|_| String::new())
        }
        #[cfg(feature = "smoke")]
        Some("--smoke-record") => record(),
        #[cfg(not(feature = "smoke"))]
        Some("--record") => record(),
        _ => Err("Start voice typing from Okkhor.".into()),
    }
}

fn main() {
    #[cfg(windows)]
    match run() {
        Ok(s) => send("ok", &s),
        Err(e) => {
            send("error", &e);
            std::process::exit(1);
        }
    }
}
