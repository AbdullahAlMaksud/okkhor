#![cfg_attr(not(test), windows_subsystem = "windows")]
#[cfg(windows)]
mod lifecycle;
#[cfg(not(windows))]
mod mixed;
#[cfg(windows)]
mod opening;
mod phonetic;
#[cfg(windows)]
mod toolbar;
#[cfg(not(windows))]
mod voice;
#[cfg(windows)]
#[path = "voice_client.rs"]
mod voice;
use okkhor_engine::*;
use serde_json::{json, Value};
use std::sync::Mutex;
use tauri::{
    menu::{Menu, MenuItem},
    tray::TrayIconBuilder,
    AppHandle, Emitter, Manager,
};
use tauri_plugin_autostart::ManagerExt;
type R<T> = Result<T, String>;
#[cfg(not(windows))]
static CLIENT: Mutex<Option<Voice>> = Mutex::new(None);
fn err(e: impl ToString) -> String {
    e.to_string()
}
#[tauri::command]
async fn state(app: AppHandle, page: Option<u8>) -> R<Value> {
    tauri::async_runtime::spawn_blocking(move || load_state(app, page.unwrap_or(0)))
        .await
        .map_err(err)?
}
fn load_state(app: AppHandle, page: u8) -> R<Value> {
    let db = open().ok_or("ডেটাবেস খোলা যায়নি")?;
    let words = if page == 2 {
        let mut q = db
            .prepare("SELECT roman,word FROM words ORDER BY rowid DESC")
            .map_err(err)?;
        let entries = q
            .query_map([], |row| {
                Ok([row.get::<_, String>(0)?, row.get::<_, String>(1)?])
            })
            .map_err(err)?
            .flatten()
            .collect::<Vec<_>>();
        entries
    } else {
        Vec::new()
    };
    // The native autostart plug-in writes a host .desktop file, which Flatpak cannot install.
    let portable = std::env::args().any(|arg| arg == "--portable");
    let startup = (!cfg!(feature = "flatpak") && !portable)
        .then(|| app.autolaunch().is_enabled().unwrap_or(false));
    Ok(
        json!({"cfg":settings(&db),"words":words,"model":voice::model().is_file(),"cli":voice::installed(),
        "gnomeSetup":phonetic::gnome_setup_available(),"startup":startup,"hasKey":page==1 && !cfg!(feature = "smoke") && voice::key().and_then(|k|k.get_password().map_err(err)).is_ok(),"mics":if page!=1 || cfg!(feature = "smoke") { vec![] } else { voice::devices() }}),
    )
}
// A native F12 switch is persisted outside this process. Hidden webviews can
// suspend timers, so watch SQLite from one thread shared by both windows.
fn watch_language(app: AppHandle) {
    std::thread::spawn(move || {
        let db = loop {
            if let Some(db) = open() {
                break db;
            }
            std::thread::sleep(std::time::Duration::from_secs(2));
        };
        let mut last = -1_i64;
        loop {
            std::thread::sleep(std::time::Duration::from_millis(300));
            let Ok(version) = db.query_row("PRAGMA data_version", [], |row| row.get::<_, i64>(0))
            else {
                continue;
            };
            if version == last {
                continue;
            }
            let Ok(raw) = db.query_row("SELECT v FROM pref WHERE k='settings'", [], |r| {
                r.get::<_, String>(0)
            }) else {
                continue;
            };
            last = version;
            let Ok(cfg) = serde_json::from_str::<Settings>(&raw) else {
                continue;
            };
            let latest = app.clone();
            if app
                .run_on_main_thread(move || {
                    sync_tray(&latest, cfg.bangla);
                    #[cfg(windows)]
                    toolbar::sync(&cfg);
                    let _ = latest.emit("config", &cfg);
                })
                .is_err()
            {
                break;
            }
        }
    });
}
fn read_config() -> Settings {
    open().as_ref().map(settings).unwrap_or_default()
}
static TRAY_BANGLA: std::sync::atomic::AtomicBool = std::sync::atomic::AtomicBool::new(true);
fn tray_icon(bangla: bool) -> tauri::Result<tauri::image::Image<'static>> {
    let bytes: &[u8] = if bangla {
        include_bytes!("../icons/okkhor-tray.png")
    } else {
        include_bytes!("../icons/english-tray.png")
    };
    tauri::image::Image::from_bytes(bytes)
}
fn tray_title(bangla: bool) -> &'static str {
    if bangla {
        "অক্ষর • বাংলা"
    } else {
        "Okkhor • English"
    }
}
fn sync_tray(app: &AppHandle, bangla: bool) {
    use std::sync::atomic::Ordering::Relaxed;
    if TRAY_BANGLA.load(Relaxed) == bangla {
        return;
    }
    if let Some(tray) = app.tray_by_id("language") {
        if tray_icon(bangla)
            .and_then(|icon| tray.set_icon(Some(icon)))
            .is_ok()
        {
            TRAY_BANGLA.store(bangla, Relaxed);
            let _ = tray.set_tooltip(Some(tray_title(bangla)));
        }
    }
}
#[tauri::command]
fn configure(app: AppHandle, cfg: Settings) -> R<()> {
    if cfg.voice == cfg.toggle {
        return Err("দুটি ভিন্ন শর্টকাট দিন".into());
    }
    save(&open().ok_or("ডেটাবেস খোলা যায়নি")?, &cfg).map_err(err)?;
    #[cfg(not(windows))]
    if let Some(bar) = app.get_webview_window("bar") {
        if cfg.bar {
            let (width, height) = cfg.bar_size.dimensions();
            bar.set_size(tauri::LogicalSize::new(width, height))
                .map_err(err)?;
            bar.show()
        } else {
            bar.hide()
        }
        .map_err(err)?;
    }
    sync_tray(&app, cfg.bangla);
    app.emit("config", &cfg).map_err(err)
}
#[tauri::command]
fn startup(app: AppHandle, enabled: bool) -> R<()> {
    let a = app.autolaunch();
    if enabled { a.enable() } else { a.disable() }.map_err(err)
}
#[tauri::command]
async fn credential(value: String) -> R<()> {
    tauri::async_runtime::spawn_blocking(move || store_credential(value))
        .await
        .map_err(err)?
}
fn store_credential(value: String) -> R<()> {
    let k = voice::key()?;
    if value.is_empty() {
        k.delete_credential()
    } else {
        k.set_password(value.trim())
    }
    .map_err(err)
}
#[tauri::command]
async fn suggest(raw: String) -> R<Vec<String>> {
    tauri::async_runtime::spawn_blocking(move || {
        static DB: Mutex<Option<rusqlite::Connection>> = Mutex::new(None);
        let mut db = DB.lock().unwrap_or_else(|e| e.into_inner());
        if db.is_none() {
            *db = open();
        }
        candidates(db.as_ref(), &raw)
    })
    .await
    .map_err(err)
}
#[tauri::command]
fn dictionary(raw: String, word: String) -> R<()> {
    let db = open().ok_or("ডেটাবেস খোলা যায়নি")?;
    if raw.is_empty() || raw.len() > 64 || !raw.is_ascii() || word.len() > 512 {
        return Err("শব্দটি যাচাই করুন".into());
    }
    if word.is_empty() {
        db.execute("DELETE FROM words WHERE roman=?", [raw])
    } else {
        remember(&db, &raw, &word)
    }
    .map_err(err)?;
    Ok(())
}
#[tauri::command]
async fn dictate(app: AppHandle, action: String) -> R<Option<String>> {
    tauri::async_runtime::spawn_blocking(move || voice_action(app, action))
        .await
        .map_err(err)?
}
#[cfg(windows)]
fn voice_action(app: AppHandle, action: String) -> R<Option<String>> {
    voice::action(app, action)
}
#[cfg(not(windows))]
fn voice_action(_app: AppHandle, action: String) -> R<Option<String>> {
    let mut c = CLIENT.lock().unwrap_or_else(|e| e.into_inner());
    match action.as_str() {
        "start" => {
            *c = Some(Voice::start(&open().ok_or("Database")?).map_err(err)?);
        }
        "stop" => {
            if let Some(v) = c.as_mut() {
                v.stop().map_err(err)?
            }
        }
        "poll" => {
            if let Some(v) = c.as_mut() {
                let result = v.poll();
                if !matches!(result, Ok(None)) {
                    *c = None;
                }
                return result.map_err(err);
            }
        }
        _ => *c = None,
    }
    Ok(None)
}
#[tauri::command]
async fn download(app: AppHandle) -> R<()> {
    tauri::async_runtime::spawn_blocking(move || {
        #[cfg(windows)]
        return voice::download(&app);
        #[cfg(not(windows))]
        voice::download(|n| {
            let _ = app.emit("progress", n);
        })
    })
    .await
    .map_err(err)?
}

#[tauri::command]
async fn about_link(target: String) -> R<()> {
    let url = match target.as_str() {
        "website" => "https://abdullahalmaksud.com/",
        "contact" => "mailto:maksud.workspace@gmail.com",
        "flowcopy" => "https://abdullahalmaksud.github.io/flowcopy/",
        _ => return Err("অজানা লিংক".into()),
    };
    #[cfg(windows)]
    {
        let opened = tauri::async_runtime::spawn_blocking(move || {
            use std::ptr::{null, null_mut};
            use windows_sys::Win32::UI::{
                Shell::ShellExecuteW, WindowsAndMessaging::SW_SHOWNORMAL,
            };
            let uri: Vec<_> = url.encode_utf16().chain([0]).collect();
            unsafe {
                ShellExecuteW(
                    null_mut(),
                    null(),
                    uri.as_ptr(),
                    null(),
                    null(),
                    SW_SHOWNORMAL,
                ) as isize
                    > 32
            }
        })
        .await
        .map_err(err)?;
        if !opened {
            return Err("লিংক খুলতে উপযুক্ত অ্যাপ পাওয়া যায়নি।".into());
        }
    }
    #[cfg(not(windows))]
    std::process::Command::new("xdg-open")
        .arg(url)
        .spawn()
        .map_err(err)?;
    Ok(())
}

#[tauri::command]
fn voice_bundle_page() -> R<()> {
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        std::process::Command::new("explorer.exe")
            .arg("https://abdullahalmaksud.github.io/okkhor/download.html#windows")
            .creation_flags(0x08000000)
            .spawn()
            .map_err(err)?;
    }
    Ok(())
}

#[tauri::command]
fn editor_draft(window: tauri::WebviewWindow) -> String {
    #[cfg(windows)]
    if window.label() == "main" {
        return lifecycle::draft();
    }
    let _ = window;
    String::new()
}
#[tauri::command]
fn saved_draft(window: tauri::WebviewWindow, ticket: u64, text: String) {
    #[cfg(windows)]
    if window.label() == "main" {
        lifecycle::saved(window.app_handle().clone(), ticket, text);
    }
    #[cfg(not(windows))]
    let _ = (window, ticket, text);
}
#[tauri::command]
fn open_page(app: AppHandle, settings: bool) {
    #[cfg(windows)]
    lifecycle::show(app, settings, !settings);
    #[cfg(not(windows))]
    {
        show(app.clone());
        let _ = app.emit(
            if settings {
                "open-settings"
            } else {
                "open-voice"
            },
            (),
        );
    }
}
#[tauri::command]
fn show(app: AppHandle) {
    #[cfg(windows)]
    lifecycle::show(app, false, false);
    #[cfg(not(windows))]
    if let Some(w) = app.get_webview_window("main") {
        let _ = w.show();
        let _ = w.unminimize();
        let _ = w.set_focus();
    }
}
#[tauri::command]
fn test_tray(bangla: bool) -> bool {
    cfg!(feature = "smoke") && TRAY_BANGLA.load(std::sync::atomic::Ordering::Relaxed) == bangla
}
#[tauri::command]
fn test_finish(app: AppHandle, success: bool, message: String) {
    if cfg!(feature = "smoke") {
        #[cfg(all(windows, feature = "smoke"))]
        if success && lifecycle::cycle(app.clone(), &message) {
            return;
        }
        if !success {
            eprintln!("WebView smoke error {message}");
        }
        app.exit(if success { 0 } else { 12 })
    }
}
#[cfg(windows)]
fn report_webview_error() {
    #[link(name = "user32")]
    extern "system" {
        fn MessageBoxW(hwnd: isize, text: *const u16, title: *const u16, flags: u32) -> i32;
    }
    let text: Vec<_> = "Okkhor could not open the editor. The tray remains active. Check Microsoft Edge WebView2 Runtime and try again from the tray.\0".encode_utf16().collect();
    let title: Vec<_> = "Okkhor\0".encode_utf16().collect();
    unsafe { MessageBoxW(0, text.as_ptr(), title.as_ptr(), 0x10) };
}

#[cfg(windows)]
fn check_runtime() {
    if std::env::args().any(|arg| arg == "--check-voice") {
        std::process::exit(if voice::check() { 0 } else { 12 });
    }
    if std::env::args().any(|arg| arg == "--check-package") {
        if tauri::webview_version().is_err() {
            std::process::exit(10);
        }
        let exe = std::env::current_exe().unwrap();
        let dir = exe.parent().unwrap();
        let present = [
            "OkkhorPhonetic.exe",
            "WebView2Loader.dll",
            "notices/jatiya.txt",
        ]
        .iter()
        .all(|file| dir.join(file).is_file());
        std::process::exit(if present { 0 } else { 11 });
    }
}

#[tauri::command]
fn startup_ready(window: tauri::WebviewWindow) {
    #[cfg(windows)]
    if window.label() == "main" {
        opening::finish(window.app_handle().clone());
    }
    #[cfg(not(windows))]
    let _ = window;
}

fn main() {
    #[cfg(windows)]
    check_runtime();
    let builder = tauri::Builder::default();
    #[cfg(not(feature = "smoke"))]
    let builder = builder.plugin(tauri_plugin_single_instance::init(|app, _, _| {
        show(app.clone())
    }));
    #[cfg(windows)]
    let mut context = tauri::generate_context!();
    #[cfg(windows)]
    let builder = opening::install(builder, &mut context);
    #[cfg(windows)]
    lifecycle::configure(&mut context);
    #[cfg(not(windows))]
    let context = tauri::generate_context!();
    builder
        .on_page_load(|w, p| {
            if cfg!(feature = "smoke")
                && w.label() == "main"
                && matches!(p.event(), tauri::webview::PageLoadEvent::Finished)
            {
                let _ = w.eval(include_str!("smoke.js"));
            }
        })
        .plugin(
            tauri_plugin_autostart::Builder::new()
                .args(["--hidden"])
                .build(),
        )
        .invoke_handler(tauri::generate_handler![
            startup_ready,
            editor_draft,
            saved_draft,
            open_page,
            test_tray,
            test_finish,
            phonetic::input_available,
            phonetic::setup_keyboard,
            state,
            configure,
            startup,
            credential,
            suggest,
            dictionary,
            dictate,
            download,
            voice_bundle_page,
            about_link,
            show
        ])
        .setup(|app| {
            let open = MenuItem::with_id(app, "open", "অক্ষর খুলুন", true, None::<&str>)?;
            let quit = MenuItem::with_id(app, "quit", "বন্ধ করুন", true, None::<&str>)?;
            let menu = Menu::with_items(app, &[&open, &quit])?;
            let cfg = read_config();
            TRAY_BANGLA.store(cfg.bangla, std::sync::atomic::Ordering::Relaxed);
            TrayIconBuilder::with_id("language")
                .icon(tray_icon(cfg.bangla)?)
                .tooltip(tray_title(cfg.bangla))
                .menu(&menu)
                .on_menu_event(|a, e| match e.id.as_ref() {
                    "open" => show(a.clone()),
                    "quit" => a.exit(0),
                    _ => {}
                })
                .build(app)?;
            #[cfg(windows)]
            {
                toolbar::init(app.handle().clone());
                toolbar::sync(&cfg);
            }
            #[cfg(not(windows))]
            {
                if std::env::args().any(|a| a == "--hidden") {
                    app.get_webview_window("main").unwrap().hide()?
                }
                let bar = app.get_webview_window("bar").unwrap();
                #[cfg(target_os = "linux")]
                {
                    use gtk::prelude::WidgetExt;

                    // GTK falls back to 200 px for a fixed window with zero natural content height.
                    bar.default_vbox()?.set_size_request(-1, 1);
                }
                if !cfg!(feature = "smoke") && cfg.bar {
                    let (width, height) = cfg.bar_size.dimensions();
                    bar.set_size(tauri::LogicalSize::new(width, height))?;
                    bar.show()?;
                }
                if let Err(e) = voice::serve(app.handle().clone()) {
                    eprintln!("Voice unavailable: {e}");
                }
            }
            watch_language(app.handle().clone());
            phonetic::start();
            #[cfg(windows)]
            lifecycle::start(app.handle().clone());
            Ok(())
        })
        .on_window_event(|w, e| {
            if let tauri::WindowEvent::CloseRequested { api, .. } = e {
                api.prevent_close();
                #[cfg(windows)]
                if w.label() == "main" {
                    lifecycle::close(w);
                    return;
                }
                let _ = w.hide();
            }
        })
        .build(context)
        .expect("Okkhor desktop failed")
        .run(|_app, _event| {
            #[cfg(windows)]
            match _event {
                tauri::RunEvent::ExitRequested {
                    code: None, api, ..
                } => api.prevent_exit(),
                tauri::RunEvent::Exit => phonetic::shutdown(),
                _ => {}
            }
        });
}
