//! A no-activate Windows toolbar. No browser, key hooks or polling in this window.
use super::{lifecycle, opening, phonetic};
use okkhor_engine::{BarSize, Settings};
use std::{
    cell::Cell,
    ptr::{null, null_mut},
    sync::OnceLock,
};
use tauri::{AppHandle, Listener};
use windows_sys::{
    core::w,
    Win32::{
        Foundation::{HWND, POINT, RECT, SIZE},
        Graphics::Gdi::{
            GetMonitorInfoW, MonitorFromWindow, MONITORINFO, MONITOR_DEFAULTTONEAREST,
        },
        UI::{
            HiDpi::GetDpiForSystem,
            Shell::{DefSubclassProc, SetWindowSubclass},
            WindowsAndMessaging::*,
        },
    },
};

static APP: OnceLock<AppHandle> = OnceLock::new();
thread_local! {
    static HWND_BAR: Cell<HWND> = const {Cell::new(null_mut())};
    static STYLE: Cell<Option<Style>> = const {Cell::new(None)};
    static VOICE: Cell<u8> = const { Cell::new(0) };
}

#[derive(Clone, Copy, PartialEq)]
struct Style {
    size: BarSize,
    theme: u8,
    bangla: bool,
    local: bool,
    voice: u8,
}

fn artwork(s: Style) -> &'static [u8] {
    match (s.theme, s.bangla) {
        (2, true) => include_bytes!("../art/black-okkhor.png"),
        (2, false) => include_bytes!("../art/black-english.png"),
        (1, true) => include_bytes!("../art/color-okkhor.png"),
        (1, false) => include_bytes!("../art/color-english.png"),
        (_, true) => include_bytes!("../art/white-okkhor.png"),
        (_, false) => include_bytes!("../art/white-english.png"),
    }
}

fn image(s: Style, width: u32, height: u32) -> Option<Vec<u8>> {
    let mut canvas = image::load_from_memory_with_format(artwork(s), image::ImageFormat::Png)
        .ok()?
        .into_rgba8();
    let mut dot = |x: i32, y: i32, color| {
        for dx in -6..=6 {
            for dy in -6..=6 {
                if dx * dx + dy * dy <= 36 {
                    canvas.put_pixel((x + dx) as u32, (y + dy) as u32, image::Rgba(color));
                }
            }
        }
    };
    if s.local {
        dot(261, 42, [232, 151, 54, 255]);
    }
    if s.voice != 0 {
        dot(
            457,
            40,
            if s.voice == 1 {
                [218, 58, 67, 255]
            } else {
                [232, 151, 54, 255]
            },
        );
    }
    let resized = image::imageops::resize(
        &canvas,
        width,
        height,
        image::imageops::FilterType::CatmullRom,
    );
    Some(opening::bgra(resized))
}

fn physical_size(preset: BarSize, dpi: u32) -> SIZE {
    let (width, height) = preset.dimensions();
    let scale = dpi.clamp(96, 384) as i32;
    SIZE {
        cx: width * scale / 96,
        cy: height * scale / 96,
    }
}

fn render(s: Style) -> bool {
    unsafe {
        let size = physical_size(s.size, GetDpiForSystem());
        let Some(data) = image(s, size.cx as u32, size.cy as u32) else {
            return false;
        };
        let mut rect = RECT::default();
        let mut hwnd = HWND_BAR.get();
        let new = hwnd.is_null();
        if new {
            if SystemParametersInfoW(SPI_GETWORKAREA, 0, (&raw mut rect).cast(), 0) == 0 {
                return false;
            }
            rect.left = (rect.right - size.cx - 24).max(rect.left);
            rect.top += 12;
            hwnd = CreateWindowExW(
                WS_EX_TOOLWINDOW | WS_EX_LAYERED | WS_EX_NOACTIVATE | WS_EX_TOPMOST,
                w!("STATIC"),
                w!("Okkhor toolbar"),
                WS_POPUP | 0x0100, /* SS_NOTIFY */
                rect.left,
                rect.top,
                size.cx,
                size.cy,
                null_mut(),
                null_mut(),
                null_mut(),
                null(),
            );
            if hwnd.is_null() {
                return false;
            }
            if SetWindowSubclass(hwnd, Some(proc), 1, 0) == 0 {
                DestroyWindow(hwnd);
                return false;
            }
            HWND_BAR.set(hwnd);
        } else if GetWindowRect(hwnd, &mut rect) == 0 {
            return false;
        }
        // Keep the right-hand controls reachable after enlarging a dragged bar.
        if !new && STYLE.get().is_some_and(|old| old.size != s.size) {
            let mut monitor = MONITORINFO::default();
            monitor.cbSize = std::mem::size_of::<MONITORINFO>() as u32;
            if GetMonitorInfoW(
                MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST),
                &mut monitor,
            ) != 0
            {
                let work = monitor.rcWork;
                rect.left = rect.left.min(work.right - size.cx).max(work.left);
                rect.top = rect.top.min(work.bottom - size.cy).max(work.top);
            }
        }
        if !opening::paint(
            hwnd,
            POINT {
                x: rect.left,
                y: rect.top,
            },
            size,
            &data,
        ) {
            DestroyWindow(hwnd);
            return false;
        }
        if new {
            ShowWindow(hwnd, SW_SHOWNOACTIVATE);
        }
        STYLE.set(Some(s));
        true
    }
}

pub fn init(app: AppHandle) {
    let _ = APP.set(app.clone());
    let handle = app.clone();
    app.listen("voice-status", move |event| {
        let status = match event.payload() {
            "\"recording\"" => 1,
            "\"processing\"" => 2,
            _ => 0,
        };
        let _ = handle.run_on_main_thread(move || {
            VOICE.set(status);
            if let Some(mut s) = STYLE.get() {
                if s.voice != status {
                    s.voice = status;
                    render(s);
                }
            }
        });
    });
}

// All HWND operations run on the tray thread. Avoid repainting for unrelated preferences.
pub fn sync(cfg: &Settings) {
    SYSTEM_INPUT.set(cfg.system_phonetic);
    if !cfg.bar {
        let hwnd = HWND_BAR.get();
        if !hwnd.is_null() {
            unsafe {
                DestroyWindow(hwnd);
            }
        }
        return;
    }
    let s = Style {
        size: cfg.bar_size,
        theme: if cfg.dark {
            2
        } else if cfg.color {
            1
        } else {
            0
        },
        bangla: cfg.bangla,
        local: !cfg.system_phonetic || phonetic::input_available() == Some(false),
        voice: VOICE.get(),
    };
    if STYLE.get() != Some(s) && !render(s) {
        eprintln!("Cannot draw toolbar");
    }
}

pub fn health(available: bool) {
    if let Some(app) = APP.get() {
        let _ = app.run_on_main_thread(move || {
            if let Some(mut s) = STYLE.get() {
                s.local = !available || !SYSTEM_INPUT.get();
                if STYLE.get() != Some(s) {
                    render(s);
                }
            }
        });
    }
}
thread_local! { static SYSTEM_INPUT: Cell<bool> = const {Cell::new(true)}; }

#[derive(PartialEq, Debug, Clone, Copy)]
enum Action {
    Drag,
    Editor,
    Language(bool),
    Settings,
    Hide,
}
fn hit(x: i32) -> Action {
    match x {
        ..=28 => Action::Drag,
        29..=73 | 181..=234 => Action::Editor,
        74..=136 => Action::Language(true),
        137..=180 => Action::Language(false),
        235..=268 => Action::Settings,
        _ => Action::Hide,
    }
}

fn activate(action: Action) {
    let Some(app) = APP.get().cloned() else {
        return;
    };
    match action {
        Action::Drag => {}
        Action::Settings => lifecycle::show(app, true, false),
        Action::Editor => lifecycle::show(app, false, true),
        Action::Language(_) | Action::Hide => {
            // Load the latest settings off the message loop. Never overwrite
            // the user's preferences with defaults on a database read error.
            tauri::async_runtime::spawn_blocking(move || {
                let Some(db) = okkhor_engine::open() else {
                    return;
                };
                let (key, value) = match action {
                    Action::Language(bn) => ("$.bangla", bn),
                    Action::Hide => ("$.bar", false),
                    _ => return,
                };
                if db
                    .execute(
                        "UPDATE pref SET v=json_set(v,?1,json(?2)) WHERE k='settings'",
                        (key, if value { "true" } else { "false" }),
                    )
                    .is_err()
                {
                    eprintln!("Could not update toolbar preferences");
                }
            });
        }
    }
}

unsafe extern "system" fn proc(
    hwnd: HWND,
    msg: u32,
    wp: usize,
    lp: isize,
    _id: usize,
    _data: usize,
) -> isize {
    match msg {
        WM_MOUSEACTIVATE => return MA_NOACTIVATE as isize,
        WM_LBUTTONDOWN => {
            let mut r = RECT::default();
            if GetClientRect(hwnd, &mut r) != 0 && r.right > 0 {
                let action = hit((lp as u16 as i32) * 314 / r.right);
                if action == Action::Drag {
                    SendMessageW(
                        hwnd,
                        WM_NCLBUTTONDOWN,
                        HTCAPTION as usize,
                        GetMessagePos() as isize,
                    );
                } else {
                    activate(action);
                }
            }
            return 0;
        }
        WM_SETCURSOR => {
            SetCursor(LoadCursorW(null_mut(), IDC_HAND));
            return 1;
        }
        WM_CLOSE => {
            activate(Action::Hide);
            return 0;
        }
        WM_NCDESTROY => {
            HWND_BAR.set(null_mut());
            STYLE.set(None);
        }
        _ => {}
    }
    DefSubclassProc(hwnd, msg, wp, lp)
}

#[cfg(feature = "smoke")]
pub fn visible() -> bool {
    let w = HWND_BAR.get();
    !w.is_null() && unsafe { IsWindowVisible(w) != 0 }
}

#[cfg(feature = "smoke")]
pub fn test_controls(app: &AppHandle) -> bool {
    let Some(db) = okkhor_engine::open() else {
        return false;
    };
    let mut cfg = okkhor_engine::settings(&db);
    cfg.bar = true;
    cfg.bangla = true;
    for preset in [BarSize::Compact, BarSize::Small, BarSize::Normal] {
        cfg.bar_size = preset;
        if okkhor_engine::save(&db, &cfg).is_err() || !check_controls(app, preset) {
            return false;
        }
    }
    let after = okkhor_engine::settings(&db);
    !after.bar && after.bangla && after.voice == cfg.voice && after.toggle == cfg.toggle
}

#[cfg(feature = "smoke")]
fn check_controls(app: &AppHandle, preset: BarSize) -> bool {
    use std::time::Duration;
    for (bn, visible, x) in [
        (true, true, 157),
        (false, true, 108),
        (true, true, 285),
        (true, false, 0),
    ] {
        let mut matched = false;
        for _ in 0..60 {
            let (tx, rx) = std::sync::mpsc::channel();
            let _ = app.run_on_main_thread(move || {
                let hit = if visible {
                    self::visible()
                        && STYLE
                            .get()
                            .is_some_and(|s| s.bangla == bn && s.size == preset)
                        && unsafe {
                            let expected = physical_size(preset, GetDpiForSystem());
                            let mut r = RECT::default();
                            GetClientRect(HWND_BAR.get(), &mut r) != 0
                                && r.right == expected.cx
                                && r.bottom == expected.cy
                        }
                } else {
                    !self::visible()
                };
                if hit && x > 0 {
                    unsafe {
                        let hwnd = HWND_BAR.get();
                        let mut rect = RECT::default();
                        GetClientRect(hwnd, &mut rect);
                        let pos = (x * rect.right / 314) | ((rect.bottom / 2) << 16);
                        SendMessageW(hwnd, WM_LBUTTONDOWN, 1, pos as isize);
                        SendMessageW(hwnd, WM_LBUTTONUP, 0, pos as isize);
                    }
                }
                let _ = tx.send(hit);
            });
            if rx.recv_timeout(Duration::from_secs(2)) == Ok(true) {
                matched = true;
                break;
            }
            std::thread::sleep(Duration::from_millis(50));
        }
        if !matched {
            return false;
        }
    }
    true
}

#[test]
fn native_toolbar_controls() {
    for theme in 0..3 {
        for bangla in [false, true] {
            let pixels = image(
                Style {
                    size: BarSize::Normal,
                    theme,
                    bangla,
                    local: true,
                    voice: 1,
                },
                314,
                68,
            )
            .unwrap();
            assert_eq!(pixels.len(), 314 * 68 * 4);
            assert_eq!(pixels[3], 0);
            // Ensure the বাংলা label still spans its segment at 100% DPI.
            // An unshaped or missing run collapses into the center of the switch.
            let pixel = |x: usize, y: usize| &pixels[(y * 314 + x) * 4..][..3];
            // The language tile stays teal for অ and violet for A in every theme.
            let tile = pixel(49, 19);
            assert!(tile[1].abs_diff(tile[0]) > 10);
            assert_eq!(tile[1] > tile[0], bangla); // premultiplied BGRA
            let bg = pixel(108, 21);
            for edge in [91, 124] {
                assert!((24..41).any(|y| {
                    pixel(edge, y)
                        .iter()
                        .zip(bg)
                        .any(|(a, b)| a.abs_diff(*b) > 65)
                }));
            }
        }
    }
    use Action::*;
    assert_eq!(
        [18, 48, 108, 157, 217, 252, 285].map(hit),
        [
            Drag,
            Editor,
            Language(true),
            Language(false),
            Editor,
            Settings,
            Hide
        ]
    );
}
