//! Keep the keyboard and tray alive without keeping an invisible browser alive.
use std::sync::{
    atomic::{AtomicU64, Ordering},
    Mutex,
};
use tauri::{AppHandle, Emitter, Manager, WebviewWindowBuilder};

static REQUEST: AtomicU64 = AtomicU64::new(0);
static DRAFT: Mutex<String> = Mutex::new(String::new());
static BUILD: Mutex<()> = Mutex::new(());

pub fn configure(ctx: &mut tauri::Context<tauri::Wry>) {
    for window in &mut ctx.config_mut().app.windows {
        if matches!(window.label.as_str(), "bar" | "main") {
            window.create = false;
        }
    }
}

pub fn draft() -> String {
    DRAFT.lock().unwrap_or_else(|e| e.into_inner()).clone()
}

pub fn close(window: &tauri::Window) {
    let ticket = REQUEST.fetch_add(1, Ordering::SeqCst) + 1;
    // Hide immediately, but never destroy the editor before JS has handed
    // its text back to Rust. A stalled renderer retains its original window.
    let _ = window.hide();
    let _ = window.emit_to("main", "save-draft", ticket);
}

pub fn saved(app: AppHandle, ticket: u64, text: String) {
    let handle = app.clone();
    let _ = app.run_on_main_thread(move || {
        if REQUEST
            .compare_exchange(ticket, ticket + 1, Ordering::SeqCst, Ordering::SeqCst)
            .is_err()
        {
            return;
        }
        if let Some(window) = handle.get_webview_window("main") {
            if window.is_visible().unwrap_or(true) {
                return;
            }
            *DRAFT.lock().unwrap_or_else(|e| e.into_inner()) = text;
            let _ = window.destroy();
        }
    });
}

pub fn start(app: AppHandle) {
    if std::env::args().any(|a| a == "--hidden") {
        return;
    }
    // Start the input service first. A failed renderer must not abort tray setup.
    tauri::async_runtime::spawn_blocking(move || {
        let _lock = BUILD.lock().unwrap_or_else(|e| e.into_inner());
        if let Err(e) = build(&app, "main", false, false) {
            eprintln!("Could not initialize editor: {e}");
            super::opening::finish(app);
        }
    });
}

fn build(app: &AppHandle, label: &str, settings: bool, visible: bool) -> tauri::Result<()> {
    if let Some(w) = app.get_webview_window(label) {
        if !visible {
            return Ok(());
        }
        w.show()?;
        if label == "main" {
            let _ = w.unminimize();
            let _ = w.set_focus();
            if settings {
                let _ = w.emit_to("main", "open-settings", ());
            }
        }
        return Ok(());
    }
    let Some(cfg) = app.config().app.windows.iter().find(|w| w.label == label) else {
        return Ok(());
    };
    let mut builder = WebviewWindowBuilder::from_config(app, cfg)?.visible(visible);
    if label == "main" {
        builder = builder.decorations(false);
    }
    if settings {
        builder = builder.initialization_script("window.__OKKHOR_SETTINGS__ = true;");
    }
    builder.build()?;
    Ok(())
}

pub fn show(app: AppHandle, settings: bool, focus_pad: bool) {
    let ticket = REQUEST.fetch_add(1, Ordering::SeqCst) + 1;
    // WebView2 creation can block when called synchronously in a Windows IPC handler.
    tauri::async_runtime::spawn_blocking(move || {
        let _lock = BUILD.lock().unwrap_or_else(|e| e.into_inner());
        if REQUEST.load(Ordering::SeqCst) != ticket {
            return;
        }
        if let Err(e) = build(&app, "main", settings, true) {
            eprintln!("Could not open Okkhor editor: {e}");
            drop(_lock);
            super::report_webview_error();
        } else if focus_pad {
            let _ = app.emit_to("main", "open-voice", ());
        }
    });
}

// Exercise the actual window lifecycle, including the last-window exit path.
#[cfg(feature = "smoke")]
pub fn cycle(app: AppHandle, message: &str) -> bool {
    use std::{thread, time::Duration};
    static PHASE: AtomicU64 = AtomicU64::new(0);
    let phase = PHASE.fetch_add(1, Ordering::SeqCst);
    if phase != 0 && message != "restored" {
        eprintln!("Missing restored editor");
        app.exit(13);
        return true;
    }
    if phase == 3 {
        eprintln!("editor: restored three times");
        return false;
    }
    thread::spawn(move || {
        let wait = |label: &str, present: bool| {
            for _ in 0..120 {
                if app.get_webview_window(label).is_some() == present {
                    return true;
                }
                thread::sleep(Duration::from_millis(50));
            }
            eprintln!("Unexpected window state: {label}, wanted present={present}");
            app.exit(13);
            false
        };
        if phase == 0 {
            if !super::toolbar::test_controls(&app) {
                eprintln!("Native toolbar test failed");
                app.exit(13);
                return;
            }
            eprintln!("Native toolbar passed");
        }
        let Some(editor) = app.get_webview_window("main") else {
            app.exit(13);
            return;
        };
        if phase == 0 {
            for (button, maximized, minimized) in
                [(2, true, false), (2, false, false), (1, false, true)]
            {
                let _ = editor.eval(format!(
                    "document.querySelector('.traffic button:nth-child({button})').click()"
                ));
                let matched = (0..120).any(|_| {
                    thread::sleep(Duration::from_millis(50));
                    editor.is_maximized().ok() == Some(maximized)
                        && editor.is_minimized().ok() == Some(minimized)
                });
                if !matched {
                    eprintln!("Window button {button} failed");
                    app.exit(13);
                    return;
                }
            }
            eprintln!("Window controls passed");
            let _ = editor.unminimize();
            let _ = editor.eval("document.querySelector('.traffic button:last-child').click()");
        } else if editor.close().is_err() {
            app.exit(13);
            return;
        }
        if !wait("main", false) {
            return;
        }
        if !draft().ends_with("আমার Zoom meeting") {
            eprintln!("Draft not saved");
            app.exit(13);
            return;
        }
        eprintln!("editor: closed {phase}");
        if phase == 0 {
            let seconds = std::env::var("OKKHOR_SMOKE_IDLE")
                .ok()
                .and_then(|v| v.parse::<u64>().ok())
                .unwrap_or(1)
                .min(20);
            thread::sleep(Duration::from_secs(seconds));
        }
        show(app, false, false);
    });
    true
}
