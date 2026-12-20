//! Windows startup artwork. The layered window lives on Tauri's UI thread.
//! No extra WebView, taskbar entry, focus change or input interception.
use std::{
    ptr::{null, null_mut},
    sync::Mutex,
    time::Duration,
};
use tauri::{AppHandle, Manager};
use windows_sys::{
    core::w,
    Win32::{
        Foundation::{HWND, POINT, RECT, SIZE},
        Graphics::Gdi::*,
        UI::{HiDpi::GetDpiForSystem, WindowsAndMessaging::*},
    },
};

struct Opening(Mutex<Option<usize>>);

pub fn install(
    builder: tauri::Builder<tauri::Wry>,
    ctx: &mut tauri::Context<tauri::Wry>,
) -> tauri::Builder<tauri::Wry> {
    let Some(main) = ctx
        .config_mut()
        .app
        .windows
        .iter_mut()
        .find(|w| w.label == "main")
    else {
        return builder;
    };
    main.visible = false;
    if std::env::args().any(|a| a == "--hidden") {
        return builder;
    }
    builder.plugin(
        tauri::plugin::Builder::<tauri::Wry>::new("opening")
            .setup(|app, _| {
                let hwnd = draw().unwrap_or_default();
                #[cfg(feature = "smoke")]
                eprintln!(
                    "opening: visible={}",
                    hwnd != 0 && unsafe { IsWindowVisible(hwnd as HWND) != 0 }
                );
                app.manage(Opening(Mutex::new(Some(hwnd))));
                // Still reveal the page if the renderer fails to signal readiness.
                let handle = app.clone();
                std::thread::spawn(move || {
                    std::thread::sleep(Duration::from_secs(8));
                    finish(handle);
                });
                Ok(())
            })
            .build(),
    )
}

pub fn finish(app: AppHandle) {
    let handle = app.clone();
    let _ = app.run_on_main_thread(move || {
        let Some(state) = handle.try_state::<Opening>() else {
            return;
        };
        let Some(hwnd) = state.0.lock().unwrap().take() else {
            return;
        };
        if hwnd != 0 {
            // Only draw() creates this window. Destruction is one-shot and on its owner thread.
            unsafe {
                DestroyWindow(hwnd as HWND);
            }
        }
        super::show(handle);
        #[cfg(feature = "smoke")]
        eprintln!("opening: complete");
    });
}

fn layout(width: u32) -> Option<image::RgbaImage> {
    let original = image::load_from_memory_with_format(
        include_bytes!("../art/opening-2x.png"),
        image::ImageFormat::Png,
    )
    .ok()?;
    let height = (width * original.height() / original.width()).max(1);
    let title = image::load_from_memory_with_format(
        include_bytes!("../art/title.png"),
        image::ImageFormat::Png,
    )
    .ok()?;
    // Lay the brand over the space between the treetops.
    let label_width = (width * 34 / 100).max(1);
    let label_height = (label_width * title.height() / title.width()).max(1);
    let inset = label_height / 2;
    let mut canvas = image::RgbaImage::new(width, height + inset);
    image::imageops::overlay(
        &mut canvas,
        &original.thumbnail_exact(width, height),
        0,
        i64::from(inset),
    );
    image::imageops::overlay(
        &mut canvas,
        &title.thumbnail_exact(label_width, label_height),
        i64::from((width - label_width) / 2),
        0,
    );
    Some(canvas)
}

fn pixels(width: u32) -> Option<(Vec<u8>, i32)> {
    let canvas = layout(width)?;
    let height = canvas.height();
    Some((bgra(canvas), height as i32))
}
pub fn bgra(canvas: image::RgbaImage) -> Vec<u8> {
    let mut data = canvas.into_raw();
    // UpdateLayeredWindow uses premultiplied BGRA.
    for p in data.chunks_exact_mut(4) {
        p.swap(0, 2);
        let alpha = p[3] as u16;
        for channel in &mut p[..3] {
            *channel = ((*channel as u16 * alpha + 127) / 255) as u8;
        }
    }
    data
}

fn draw() -> Option<usize> {
    // All GDI buffers are owned by this call. The compositor retains a copy.
    unsafe {
        let mut area = RECT::default();
        if SystemParametersInfoW(SPI_GETWORKAREA, 0, (&raw mut area).cast(), 0) == 0 {
            return None;
        }
        let width = (450 * GetDpiForSystem() as i32 / 96)
            .min((area.right - area.left) / 2)
            .min(area.bottom - area.top)
            .max(1);
        let (data, height) = pixels(width as u32)?;
        let pos = POINT {
            x: area.left + (area.right - area.left - width) / 2,
            y: area.top + (area.bottom - area.top - height) / 2,
        };
        let size = SIZE {
            cx: width,
            cy: height,
        };
        let hwnd = CreateWindowExW(
            WS_EX_TOOLWINDOW | WS_EX_LAYERED | WS_EX_NOACTIVATE | WS_EX_TRANSPARENT,
            w!("STATIC"),
            w!("Okkhor opening"),
            WS_POPUP,
            pos.x,
            pos.y,
            width,
            height,
            null_mut(),
            null_mut(),
            null_mut(),
            null(),
        );
        if hwnd.is_null() {
            return None;
        }
        if !paint(hwnd, pos, size, &data) {
            DestroyWindow(hwnd);
            return None;
        }
        ShowWindow(hwnd, SW_SHOWNOACTIVATE);
        Some(hwnd as usize)
    }
}

pub unsafe fn paint(hwnd: HWND, pos: POINT, size: SIZE, data: &[u8]) -> bool {
    let width = size.cx;
    let height = size.cy;
    if width <= 0 || height <= 0 || data.len() != width as usize * height as usize * 4 {
        return false;
    }
    {
        let dc = CreateCompatibleDC(null_mut());
        let mut info = BITMAPINFO::default();
        info.bmiHeader.biSize = std::mem::size_of::<BITMAPINFOHEADER>() as u32;
        info.bmiHeader.biWidth = width;
        info.bmiHeader.biHeight = -height;
        info.bmiHeader.biPlanes = 1;
        info.bmiHeader.biBitCount = 32;
        let mut bits = null_mut();
        let bitmap = CreateDIBSection(dc, &info, DIB_RGB_COLORS, &mut bits, null_mut(), 0);
        let mut ok = false;
        if !dc.is_null() && !bitmap.is_null() && !bits.is_null() {
            std::ptr::copy_nonoverlapping(data.as_ptr(), bits.cast::<u8>(), data.len());
            let old = SelectObject(dc, bitmap);
            let blend = BLENDFUNCTION {
                BlendOp: AC_SRC_OVER as u8,
                BlendFlags: 0,
                SourceConstantAlpha: 255,
                AlphaFormat: AC_SRC_ALPHA as u8,
            };
            ok = UpdateLayeredWindow(
                hwnd,
                null_mut(),
                &pos,
                &size,
                dc,
                &POINT::default(),
                0,
                &blend,
                ULW_ALPHA,
            ) != 0;
            SelectObject(dc, old);
        }
        if !bitmap.is_null() {
            DeleteObject(bitmap);
        }
        if !dc.is_null() {
            DeleteDC(dc);
        }
        ok
    }
}

#[test]
fn opening_is_cut_out() {
    let (pixels, height) = pixels(360).unwrap();
    assert!(height > 100);
    assert_eq!(pixels.len(), 360 * height as usize * 4);
    assert_eq!(pixels[3], 0);
    assert!(pixels[(12 * 360 + 180) * 4 + 3] >= 245);
    if let Some(path) = std::env::var_os("OKKHOR_OPENING_PREVIEW") {
        layout(540)
            .unwrap()
            .save_with_format(path, image::ImageFormat::Png)
            .unwrap();
    }
    assert!(pixels.chunks_exact(4).any(|p| p[3] >= 245));
    assert!(pixels
        .chunks_exact(4)
        .all(|p| p[..3].iter().all(|v| *v <= p[3])));
}
