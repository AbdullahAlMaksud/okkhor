use cpal::traits::{DeviceTrait, HostTrait, StreamTrait};
#[cfg(not(windows))]
use interprocess::local_socket::{prelude::*, GenericNamespaced, ListenerOptions, Stream};
use okkhor_engine::*;
use reqwest::blocking::{multipart, Client};
use std::{
    io::{Cursor, Read, Write},
    path::PathBuf,
    process::{Command, Stdio},
    sync::{Arc, Mutex},
    thread,
    time::{Duration, Instant},
};
#[cfg(not(windows))]
use tauri::{AppHandle, Emitter};

type R<T> = Result<T, String>;
const PROMPT:&str="আজ Zoom meeting আছে। Google Drive থেকে file download করো। বাংলাদেশ, বাংলা, Windows, Linux, AI, API, GitHub, email।";
pub const HASH: &str = "e0b683fd0a516b28348310a965a964abcfab391b5a20ba2e619b720b75327d39";
pub fn model() -> PathBuf {
    folder().join("ggml-bangla-small-q5.bin")
}
pub fn cli() -> PathBuf {
    if let Some(path) = std::env::var_os("OKKHOR_TEST_CLI").filter(|_| cfg!(test)) {
        return path.into();
    }
    let dir = std::env::current_exe()
        .unwrap()
        .parent()
        .unwrap()
        .to_owned();
    let path = dir.join("whisper").join(if cfg!(windows) {
        "whisper-cli.exe"
    } else {
        "whisper-cli"
    });
    if cfg!(unix) && !path.is_file() {
        PathBuf::from("/usr/bin/whisper-cli")
    } else {
        path
    }
}
pub fn key() -> R<keyring::Entry> {
    keyring::Entry::new("org.okkhor.keyboard", "Groq").map_err(|e| e.to_string())
}
pub fn devices() -> Vec<String> {
    cpal::default_host()
        .input_devices()
        .map(|ds| ds.filter_map(|d| d.name().ok()).collect())
        .unwrap_or_default()
}
fn capture(mic: &str) -> R<(cpal::Stream, Arc<Mutex<Vec<f32>>>, u32)> {
    let host = cpal::default_host();
    let device = if mic.is_empty() {
        host.default_input_device()
    } else {
        host.input_devices()
            .ok()
            .and_then(|mut ds| ds.find(|d| d.name().ok().as_deref() == Some(mic)))
    }
    .ok_or("মাইক্রোফোন পাওয়া যায়নি")?;
    let fmt = device.default_input_config().map_err(|e| e.to_string())?;
    let config = fmt.config();
    let rate = config.sample_rate.0;
    let channels = config.channels as usize;
    if channels == 0 || rate == 0 {
        return Err("মাইক্রোফোনের স্যাম্পল রেট বা চ্যানেল সঠিক নয়".into());
    }
    let data = Arc::new(Mutex::new(Vec::new()));
    let output = data.clone();
    macro_rules! record {
        ($t:ty) => {
            device.build_input_stream(
                &config,
                move |samples: &[$t], _| {
                    let Ok(mut dst) = output.lock() else { return };
                    if dst.len() < rate as usize * 60 {
                        dst.extend(samples.chunks_exact(channels).map(|frame| {
                            frame
                                .iter()
                                .map(|&s| <f32 as cpal::FromSample<$t>>::from_sample_(s))
                                .sum::<f32>()
                                / channels as f32
                        }));
                    }
                },
                |_| {},
                None,
            )
        };
    }
    let stream = match fmt.sample_format() {
        cpal::SampleFormat::F32 => record!(f32),
        cpal::SampleFormat::I16 => record!(i16),
        cpal::SampleFormat::U16 => record!(u16),
        cpal::SampleFormat::I32 => record!(i32),
        _ => return Err("এই মাইক্রোফোনের অডিও ফরম্যাট সমর্থিত নয়".into()),
    }
    .map_err(|e| e.to_string())?;
    stream.play().map_err(|e| e.to_string())?;
    Ok((stream, data, rate))
}
fn encode(data: &[f32], rate: u32) -> R<Vec<u8>> {
    if data.len() < rate as usize / 4 || !data.iter().any(|x| x.abs() > 0.006) {
        return Err("কথা শোনা যায়নি".into());
    }
    let mut buf = Cursor::new(Vec::new());
    let mut w = hound::WavWriter::new(
        &mut buf,
        hound::WavSpec {
            channels: 1,
            sample_rate: 16000,
            bits_per_sample: 16,
            sample_format: hound::SampleFormat::Int,
        },
    )
    .map_err(|e| e.to_string())?;
    for i in 0..data.len() * 16000 / rate as usize {
        let a = i * rate as usize / 16000;
        let b = ((i + 1) * rate as usize / 16000).max(a + 1);
        let x = data[a..b].iter().sum::<f32>() / (b - a) as f32;
        w.write_sample((x * 32767.) as i16)
            .map_err(|e| e.to_string())?;
    }
    w.finalize().map_err(|e| e.to_string())?;
    Ok(buf.into_inner())
}
// A stalled decoder can block while receiving the very first audio buffer.
// Keep both pipes off the watchdog thread and reap only the child we started.
fn decode(mut child: std::process::Child, wav: &[u8], timeout: Duration) -> R<Option<Vec<u8>>> {
    thread::scope(|scope| {
        let mut input = child.stdin.take().ok_or("অডিও পাঠানো যায়নি")?;
        let output = child.stdout.take().ok_or("ফলাফল পড়া যায়নি")?;
        let sent = scope.spawn(move || input.write_all(wav));
        let read = scope.spawn(move || {
            let mut bytes = Vec::new();
            output.take(65537).read_to_end(&mut bytes).map(|_| bytes)
        });
        let start = Instant::now();
        let status = loop {
            match child.try_wait() {
                Ok(Some(status)) => break status,
                Ok(None) if start.elapsed() < timeout => thread::sleep(Duration::from_millis(50)),
                _ => {
                    let _ = child.kill();
                    let _ = child.wait();
                    return Err("ভয়েস টাইপিংয়ের সময়সীমা পেরিয়েছে। আবার চেষ্টা করুন।".into());
                }
            }
        };
        let bytes = read.join().ok().and_then(Result::ok);
        if !status.success() || !matches!(sent.join(), Ok(Ok(()))) {
            return Ok(None);
        }
        Ok(bytes.filter(|b| b.len() <= 65536))
    })
}
fn offline(wav: &[u8], gpu: bool, lang: &str, deadline: Instant) -> R<String> {
    let selected = if lang == "en" {
        folder().join("ggml-small.bin")
    } else {
        model()
    };
    if !selected.is_file() {
        return Err("আগে অফলাইন মডেল ডাউনলোড করুন".into());
    }
    let cuda = folder().join("cuda").join("whisper-cli.exe");
    let accelerated = cfg!(windows) && gpu && cuda.is_file();
    let mut cmd = Command::new(if accelerated { cuda } else { cli() });
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        cmd.creation_flags(0x08000000);
    }
    if !gpu {
        cmd.arg("-ng");
    }
    if lang == "bn" {
        cmd.args(["--prompt", PROMPT]);
    }
    // Pipe PCM directly to the child. Never persist microphone recordings.
    let child = cmd
        .arg("-m")
        .arg(selected)
        .args([
            "-l", lang, "-nt", "-bs", "1", "-bo", "1", "-of", "okkhor", "-f", "-",
        ])
        .stdin(Stdio::piped())
        .stdout(Stdio::piped())
        .stderr(Stdio::null())
        .spawn()
        .map_err(|_| "whisper-cli পাওয়া যায়নি")?;
    let Some(output) = decode(
        child,
        wav,
        deadline.saturating_duration_since(Instant::now()),
    )?
    else {
        if accelerated {
            return offline(wav, false, lang, deadline);
        }
        return Err("অফলাইন মডেল চালানো যায়নি".into());
    };
    let result = String::from_utf8_lossy(&output).trim().to_owned();
    if !result.chars().any(char::is_alphanumeric) {
        return Err("কথা শনাক্ত হয়নি".into());
    }
    Ok(result)
}
fn transcribe(wav: Vec<u8>, cfg: &Settings, status: &impl Fn(&str)) -> R<String> {
    // Voice::poll allows 190s including up to 60s of capture. Share the
    // remaining budget between cloud, GPU and CPU attempts.
    let deadline = Instant::now() + Duration::from_secs(120);
    if cfg.cloud {
        let token = key()?.get_password().map_err(|_| "Groq API Key দিন")?;
        let form = multipart::Form::new()
            .text("model", "whisper-large-v3")
            .text("language", "bn")
            .text("prompt", PROMPT)
            .part(
                "file",
                multipart::Part::bytes(wav.clone())
                    .file_name("voice.wav")
                    .mime_str("audio/wav")
                    .unwrap(),
            );
        let result = Client::new()
            .post("https://api.groq.com/openai/v1/audio/transcriptions")
            .timeout(Duration::from_secs(60))
            .bearer_auth(token)
            .multipart(form)
            .send();
        match result {
            Ok(r) if r.status().is_success() => {
                return r
                    .json::<serde_json::Value>()
                    .ok()
                    .and_then(|v| v["text"].as_str().map(str::to_string))
                    .ok_or("Groq উত্তর পাওয়া যায়নি".into())
            }
            Ok(r) if r.status().as_u16() != 429 && !r.status().is_server_error() => {
                return Err(format!("Groq • {}", r.status()))
            }
            _ => {
                status("ক্লাউড পাওয়া যায়নি, অফলাইনে চলছে");
            }
        }
    }
    offline(&wav, cfg.gpu, "bn", deadline)
}
#[cfg(not(windows))]
pub fn installed() -> bool {
    cli().is_file()
}
#[cfg(not(windows))]
fn dictate(stream: &mut Stream, app: &AppHandle) -> R<String> {
    let cfg = settings(&open().ok_or("ডেটাবেস পাওয়া যায়নি")?);
    if !cfg!(feature = "smoke") && !cfg.cloud && (!model().is_file() || !cli().is_file()) {
        return Err("অফলাইন মডেল এবং whisper-cli প্রয়োজন".into());
    }
    #[cfg(feature = "smoke")]
    {
        // The UI smoke build must never capture audio, even on failure.
        let _ = app.emit("voice-status", "recording");
        stream.set_nonblocking(false).map_err(|e| e.to_string())?;
        let mut b = [0];
        while stream.read_exact(&mut b).is_ok() {
            if b == [b'S'] {
                return Ok("আমার Zoom meeting".into());
            }
            if b == [b'X'] {
                break;
            }
        }
        return Ok(String::new());
    }
    #[cfg(not(feature = "smoke"))]
    {
        stream.set_nonblocking(true).map_err(|e| e.to_string())?;
        record(
            &cfg,
            |s| {
                let _ = app.emit("voice-status", s);
            },
            || {
                let mut cmd = [0];
                match stream.read(&mut cmd) {
                    Ok(1) => Some(cmd[0]),
                    Err(e) if e.kind() == std::io::ErrorKind::WouldBlock => None,
                    _ => Some(b'X'),
                }
            },
        )
    }
}

#[cfg(not(feature = "smoke"))]
pub fn record(
    cfg: &Settings,
    status: impl Fn(&str),
    mut signal: impl FnMut() -> Option<u8>,
) -> R<String> {
    let (mic, data, rate) = capture(&cfg.mic)?;
    status("recording");
    let start = Instant::now();
    let mut last = start;
    loop {
        match signal() {
            Some(b'S') => break,
            Some(b'.') => last = Instant::now(),
            None => {}
            _ => return Ok(String::new()),
        }
        if last.elapsed() > Duration::from_secs(3) {
            return Ok(String::new());
        }
        if start.elapsed().as_secs() >= 60 {
            break;
        }
        thread::sleep(Duration::from_millis(40));
    }
    drop(mic);
    status("processing");
    let audio = encode(&data.lock().map_err(|_| "অডিও পড়া যায়নি")?, rate)?;
    let result = transcribe(audio, cfg, &status)?;
    if result.trim().is_empty() {
        return Err("কথা শনাক্ত হয়নি".into());
    }
    let result = if cfg.mixed {
        crate::mixed::normalize(&result)
    } else {
        result
    };
    Ok(result.split_whitespace().collect::<Vec<_>>().join(" "))
}
#[cfg(not(windows))]
pub fn serve(app: AppHandle) -> Result<(), Box<dyn std::error::Error>> {
    let db = open().ok_or("Database unavailable")?;
    let random = || {
        db.query_row("SELECT lower(hex(randomblob(16)))", [], |r| {
            r.get::<_, String>(0)
        })
    };
    let address = format!("okkhor-{}", random()?);
    let proof = random()?;
    let listener = ListenerOptions::new()
        .name(address.as_str().to_ns_name::<GenericNamespaced>()?)
        .create_sync()?;
    db.execute(
        "INSERT OR REPLACE INTO pref VALUES ('socket',?),('proof',?)",
        [&address, &proof],
    )?;
    thread::spawn(move || {
        for mut stream in listener.incoming().flatten() {
            let mut token = [0; 32];
            if stream.set_nonblocking(true).is_err() {
                continue;
            }
            let start = Instant::now();
            let mut n = 0;
            while start.elapsed() < Duration::from_secs(2) && n < token.len() {
                match stream.read(&mut token[n..]) {
                    Ok(count) => n += count,
                    Err(e) if e.kind() == std::io::ErrorKind::WouldBlock => {}
                    Err(_) => break,
                }
                if n < token.len() {
                    thread::sleep(Duration::from_millis(10))
                }
            }
            if token != proof.as_bytes() {
                continue;
            }
            let result = dictate(&mut stream, &app);
            let _ = stream.set_nonblocking(false);
            let _ = app.emit(
                "voice-status",
                result.as_ref().err().map(String::as_str).unwrap_or("idle"),
            );
            let mut bytes = result.unwrap_or_default().into_bytes();
            bytes.push(0);
            let _ = stream.write_all(&bytes);
        }
    });
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn stalled_decoder() {
        if std::env::var_os("OKKHOR_STALL_CHILD").is_some() {
            thread::sleep(Duration::from_secs(10));
            return;
        }
        let child = Command::new(std::env::current_exe().unwrap())
            .args(["--exact", "voice::tests::stalled_decoder"])
            .env("OKKHOR_STALL_CHILD", "1")
            .stdin(Stdio::piped())
            .stdout(Stdio::piped())
            .spawn()
            .unwrap();
        let start = Instant::now();
        let result = decode(child, &vec![0; 1_920_000], Duration::from_millis(300));
        assert!(result.unwrap_err().contains("সময়সীমা"));
        assert!(start.elapsed() < Duration::from_secs(4));
    }
    #[test]
    #[ignore = "Requires a FLEURS Bengali WAV and the local Bangla model"]
    fn bengali() {
        let data = std::fs::read(std::env::var("OKKHOR_BENGALI").unwrap()).unwrap();
        let text = offline(&data, true, "bn", Instant::now() + Duration::from_secs(120)).unwrap();
        assert!(text.contains("কেটে") && text.contains("কথা"), "{text}");
    }
    #[test]
    fn wav() {
        assert!(encode(&[0.; 48000], 48000).is_err());
        let bytes = encode(&vec![0.2; 44100], 44100).unwrap();
        assert_eq!(bytes.len(), 32044);
    }
    #[test]
    #[ignore = "Requires Whisper and a local JFK sample"]
    fn speech() {
        let wav = std::fs::read(std::env::var("OKKHOR_SAMPLE").unwrap()).unwrap();
        let text = offline(&wav, false, "en", Instant::now() + Duration::from_secs(120)).unwrap();
        assert!(text.contains("country"), "{text}");
    }
}

pub fn download(progress: impl Fn(usize)) -> R<()> {
    fn err(e: impl ToString) -> String {
        e.to_string()
    }
    use sha2::{Digest, Sha256};
    if model().exists() {
        return Ok(());
    }
    let mut response=reqwest::blocking::Client::builder().timeout(std::time::Duration::from_secs(1800)).build().map_err(err)?
            .get("https://huggingface.co/tastudioby0mf99/tas-bangla-whisper/resolve/main/ggml-bangla-small-q5.bin").send().and_then(|r|r.error_for_status()).map_err(err)?;
    let mut dest = tempfile::NamedTempFile::new_in(folder()).map_err(err)?;
    let mut hash = Sha256::new();
    let mut buf = [0; 65536];
    let mut total = 0;
    let mut last = 0;
    loop {
        let n = response.read(&mut buf).map_err(err)?;
        if n == 0 {
            break;
        }
        total += n;
        if total > 175209680 {
            return Err("Invalid model size".into());
        }
        hash.update(&buf[..n]);
        dest.write_all(&buf[..n]).map_err(err)?;
        let pct = total * 100 / 175209680;
        if pct > last {
            progress(pct);
            last = pct;
        }
    }
    if format!("{:x}", hash.finalize()) != HASH {
        return Err("মডেলের হ্যাশ মেলেনি".into());
    }
    dest.persist_noclobber(model()).map_err(err)?;
    Ok(())
}
