use super::*;
use std::{
    ffi::{c_char, CString},
    time::Instant,
};

pub struct Input {
    db: Option<Connection>,
    cfg: Settings,
    updated: Instant,
    raw: String,
    words: Vec<CString>,
    pos: usize,
    #[cfg(feature = "voice")]
    voice: Option<Voice>,
    national: national::National,
    fixed_layout: bool,
    commit: CString,
    label: CString,
    preedit: CString,
}
impl Input {
    fn new(db: Option<Connection>) -> Self {
        let cfg = db.as_ref().map(settings).unwrap_or_default();
        Self {
            db,
            cfg,
            updated: Instant::now(),
            raw: String::new(),
            words: vec![],
            pos: 0,
            #[cfg(feature = "voice")]
            voice: None,
            national: Default::default(),
            fixed_layout: false,
            commit: CString::default(),
            label: CString::default(),
            preedit: CString::default(),
        }
    }
    fn refresh(&mut self) {
        if !self.fixed_layout && self.updated.elapsed() > Duration::from_millis(300) {
            if let Some(db) = &self.db {
                let cfg = settings(db);
                if self.cfg.bangla != cfg.bangla || self.cfg.national != cfg.national {
                    self.clear();
                }
                self.cfg = cfg;
            }
            self.updated = Instant::now();
        }
    }
    fn clear(&mut self) {
        self.national.pending = false;
        self.raw.clear();
        self.words.clear();
        self.pos = 0;
        #[cfg(feature = "voice")]
        {
            self.voice = None;
        }
        self.label = CString::default();
        self.preedit = CString::default();
        self.commit = CString::default();
    }
    fn choose(&mut self, suffix: &str) {
        let word = self.words[self.pos].to_string_lossy().into_owned();
        if self.cfg.learning && self.pos > 0 {
            if let Some(db) = &self.db {
                let _ = remember(db, &self.raw, &word);
            }
        }
        self.clear();
        self.commit = CString::new(word + suffix).unwrap_or_default();
    }
    fn show(&mut self) {
        self.preedit = self.words.get(self.pos).cloned().unwrap_or_default();
        self.label = CString::new(
            self.words
                .iter()
                .enumerate()
                .map(|(i, w)| {
                    let w = w.to_string_lossy();
                    if i == self.pos {
                        format!("【{w}】")
                    } else {
                        w.into_owned()
                    }
                })
                .collect::<Vec<_>>()
                .join("  "),
        )
        .unwrap_or_default();
    }
    // 256..259 are previous, next, toggle and dictate. 260 flushes before navigation.
    fn key(&mut self, k: i32, apply: bool) -> bool {
        self.refresh();
        if self.cfg.national && self.cfg.bangla && k != 258 && k != 259 {
            let Some(text) = self.national.input(k, apply) else {
                return false;
            };
            if apply {
                self.commit = CString::new(text).unwrap_or_default();
                // IBus owns its preedit range. Windows waits for the second key.
                if self.fixed_layout {
                    self.preedit =
                        CString::new(if self.national.pending { "্" } else { "" }).unwrap();
                }
            }
            return true;
        }
        let comma = self.raw == ",";
        let active = !self.words.is_empty() || comma;
        let printable = (32..127).contains(&k);
        let ch = k as u8 as char;
        let word = printable && (ch.is_ascii_alphanumeric() || "^:~".contains(ch) || k == 96);
        let eat = k == 258
            || (cfg!(feature = "voice") && k == 259)
            || (k == 27 && ok_recording(self))
            || (self.cfg.bangla
                && (word
                    || (active && (printable || matches!(k, 8 | 13 | 27 | 256 | 257 | 260)))
                    || matches!(k, 44 | 46)));
        if !apply || !eat {
            return eat;
        }
        self.commit = CString::default();
        // A single comma is visible preedit, never a candidate or a learned word.
        // Only replace our own comma, never punctuation from the surrounding text.
        if k == 44 {
            if comma {
                self.clear();
                self.commit = CString::new("্").unwrap();
            } else {
                if active {
                    self.choose("");
                }
                self.raw.push(',');
                self.preedit = CString::new(",").unwrap();
            }
            return true;
        }
        if comma {
            self.clear();
            if matches!(k, 8 | 27) {
                return true;
            }
            let mut text = String::from(",");
            if printable && !word {
                text.push(if k == 46 { '।' } else { ch });
            }
            self.commit = CString::new(text).unwrap();
            if !word && !matches!(k, 258 | 259) {
                return true;
            }
        }
        let active = !self.words.is_empty();
        if k == 258 {
            if active {
                self.choose("")
            } else {
                self.clear()
            }
            self.cfg.bangla = !self.cfg.bangla;
            if let Some(db) = self.db.as_ref().filter(|_| !self.fixed_layout) {
                let _ = save(db, &self.cfg);
            }
        } else if k == 259 {
            #[cfg(feature = "voice")]
            if let Some(v) = &mut self.voice {
                let _ = v.stop();
                self.label = CString::new("লেখা তৈরি হচ্ছে…").unwrap();
            } else {
                if active {
                    self.choose("")
                }
                self.voice = self.db.as_ref().and_then(|c| Voice::start(c).ok());
                self.label = CString::new(if self.voice.is_some() {
                    "শুনছি…"
                } else {
                    "অক্ষর অ্যাপটি চালু করুন"
                })
                .unwrap();
            }
        } else if k == 27 {
            self.clear()
        } else if matches!(k, 256 | 257) {
            self.pos =
                (self.pos + if k == 256 { self.words.len() - 1 } else { 1 }) % self.words.len();
            self.show();
        } else if word || k == 8 {
            #[cfg(feature = "voice")]
            {
                self.voice = None;
            }
            if k == 8 {
                self.raw.pop();
            } else {
                if self.raw.len() >= 64 {
                    self.choose("");
                }
                self.raw.push(ch)
            }
            self.words = candidates(self.db.as_ref(), &self.raw)
                .into_iter()
                .filter_map(|w| CString::new(w).ok())
                .collect();
            self.pos = 0;
            self.show();
        } else {
            let suffix = match k {
                13 | 260 => String::new(),
                46 => "।".to_owned(),
                _ => ch.to_string(),
            };
            if active {
                self.choose(&suffix)
            } else {
                self.commit = CString::new(suffix).unwrap_or_default();
            }
        }
        true
    }
}

#[no_mangle]
pub extern "C" fn ok_fixed(national: bool) -> *mut Input {
    let mut i = Input::new(if national { None } else { open() });
    i.cfg.national = national;
    i.cfg.bangla = true;
    i.fixed_layout = true;
    Box::into_raw(Box::new(i))
}
#[no_mangle]
pub extern "C" fn ok_preview() -> *mut Input {
    Box::into_raw(Box::new(Input::new(None)))
}
#[no_mangle]
pub extern "C" fn ok_create() -> *mut Input {
    Box::into_raw(Box::new(Input::new(open())))
}
#[no_mangle]
pub unsafe extern "C" fn ok_destroy(i: *mut Input) {
    drop(Box::from_raw(i))
}
#[no_mangle]
pub extern "C" fn ok_reset(i: &mut Input) {
    i.clear()
}
// Refresh outside the Windows keyboard callback, which must return promptly.
#[no_mangle]
pub extern "C" fn ok_mode(i: &mut Input) -> i32 {
    if let Some(db) = &i.db {
        let raw = read(db, "settings");
        if let Ok(cfg) = serde_json::from_str::<Settings>(&raw) {
            if i.cfg.bangla != cfg.bangla || i.cfg.national != cfg.national {
                i.clear();
            }
            i.cfg = cfg;
        }
        i.updated = Instant::now();
    }
    if !i.cfg.system_phonetic {
        return 0;
    }
    i.cfg.toggle | (i.cfg.bangla as i32) << 16 | (i.cfg.national as i32) << 17
}
#[no_mangle]
pub extern "C" fn ok_pending(i: &Input) -> bool {
    i.national.pending || !i.words.is_empty() || i.raw == ","
}
#[no_mangle]
pub extern "C" fn ok_recording(i: &Input) -> bool {
    #[cfg(feature = "voice")]
    {
        i.voice.is_some()
    }
    #[cfg(not(feature = "voice"))]
    {
        let _ = i;
        false
    }
}
/// Borrowed until the next mutation. A null pointer marks the end of the list.
#[no_mangle]
pub extern "C" fn ok_candidate(i: &Input, index: usize) -> *const c_char {
    i.words.get(index).map_or(std::ptr::null(), |w| w.as_ptr())
}
#[no_mangle]
pub extern "C" fn ok_selected(i: &Input) -> usize {
    i.pos
}
#[no_mangle]
pub extern "C" fn ok_select(i: &mut Input, index: usize) -> bool {
    if index >= i.words.len() {
        return false;
    }
    i.pos = index;
    i.choose("");
    true
}
/// Current candidate, separate from final text and from the decorated display label.
#[no_mangle]
pub extern "C" fn ok_preedit(i: &Input) -> *const c_char {
    i.preedit.as_ptr()
}
#[no_mangle]
pub extern "C" fn ok_vertical_suggestions(i: &Input) -> bool {
    i.cfg.vertical_suggestions
}
#[no_mangle]
pub extern "C" fn ok_learning(i: &Input) -> bool {
    i.cfg.learning
}
fn update_setting(i: &mut Input, change: impl Fn(&mut Settings)) {
    if let Some(db) = &i.db {
        let mut cfg = settings(db);
        change(&mut cfg);
        let _ = save(db, &cfg);
    }
    change(&mut i.cfg);
}
#[no_mangle]
pub extern "C" fn ok_set_learning(i: &mut Input, enabled: bool) {
    update_setting(i, |cfg| cfg.learning = enabled);
}
#[no_mangle]
pub extern "C" fn ok_set_vertical_suggestions(i: &mut Input, vertical: bool) {
    update_setting(i, |cfg| cfg.vertical_suggestions = vertical);
}
#[no_mangle]
pub extern "C" fn ok_dark(i: &Input) -> bool {
    i.cfg.dark
}
#[no_mangle]
pub extern "C" fn ok_label(i: &Input) -> *const c_char {
    i.label.as_ptr()
}
#[no_mangle]
pub extern "C" fn ok_commit(i: &Input) -> *const c_char {
    i.commit.as_ptr()
}
#[no_mangle]
pub extern "C" fn ok_shortcut(i: &mut Input, combo: i32) -> i32 {
    i.refresh();
    if combo == i.cfg.toggle {
        258
    } else if cfg!(feature = "voice") && !i.fixed_layout && combo == i.cfg.voice {
        259
    } else {
        0
    }
}
#[no_mangle]
pub extern "C" fn ok_key(i: &mut Input, k: i32, apply: bool) -> bool {
    std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| i.key(k, apply))).unwrap_or_else(
        |_| {
            i.clear();
            false
        },
    )
}
#[cfg(feature = "voice")]
#[no_mangle]
pub extern "C" fn ok_poll(i: &mut Input) -> bool {
    let Some(v) = &mut i.voice else { return false };
    match v.poll() {
        Ok(None) => false,
        end => {
            i.clear();
            i.commit = CString::new(end.ok().flatten().unwrap_or_default()).unwrap_or_default();
            true
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn menu_settings_preserve_saved_layout() {
        let mut i = Input::new(Some(init(Connection::open_in_memory().unwrap()).unwrap()));
        let mut cfg = Settings::default();
        cfg.national = true;
        save(i.db.as_ref().unwrap(), &cfg).unwrap();
        ok_set_learning(&mut i, false);
        assert!(!ok_learning(&i));
        cfg = settings(i.db.as_ref().unwrap());
        assert!(cfg.national && !cfg.learning);
        cfg.dark = true;
        save(i.db.as_ref().unwrap(), &cfg).unwrap();
        ok_set_vertical_suggestions(&mut i, true);
        assert!(ok_vertical_suggestions(&i));
        cfg = settings(i.db.as_ref().unwrap());
        assert!(cfg.dark && cfg.vertical_suggestions && !cfg.learning);
        assert!(!i.cfg.national);
    }
    #[test]
    fn phonetic_commas() {
        for (keys, expected) in [
            ("k,", "ক,"),
            ("k,,", "ক্"),
            ("k,,k", "ক্ক"),
            (",,", "্"),
            ("k,a", "ক,আ"),
            ("k, ", "ক, "),
            (",.", ",।"),
            (",\x08", ""),
            (",\x1b", ""),
            (",,,", "্,"),
            ("ka", "কা"),
            ("ke", "কে"),
        ] {
            let mut i = Input::new(None);
            let mut result = String::new();
            for k in keys.bytes() {
                assert!(i.key(k.into(), false));
                assert!(i.key(k.into(), true));
                result.push_str(i.commit.to_str().unwrap());
            }
            result.push_str(i.preedit.to_str().unwrap());
            assert_eq!(result, expected, "{keys}");
        }
    }
    #[test]
    fn candidate_selection() {
        let mut i = Input::new(None);
        for &k in b"hobe" {
            i.key(k as i32, true);
        }
        assert_eq!(i.words[0].to_str().unwrap(), "হবে");
        assert_eq!(ok_selected(&i), 0);
        assert!(ok_candidate(&i, i.words.len()).is_null());
        assert!(!ok_select(&mut i, usize::MAX));
        i.key(256, true);
        let last = ok_selected(&i);
        assert_eq!(i.words[last].to_str().unwrap(), "hobe");
        assert!(ok_select(&mut i, 0));
        assert_eq!(i.commit.to_str().unwrap(), "হবে");
        assert!(!ok_select(&mut i, last));
        assert!(ok_candidate(&i, 0).is_null());
    }
    #[test]
    fn typing() {
        let mut i = Input::new(None);
        for k in b"ami" {
            assert!(i.key(*k as i32, false));
            assert!(i.key(*k as i32, true));
        }
        assert_eq!(i.raw, "ami");
        i.key(8, true);
        i.key(105, true);
        i.key(32, true);
        assert_eq!(i.commit.to_str().unwrap(), "আমি ");
        i.key(97, true);
        i.key(27, true);
        assert!(!ok_pending(&i));
        i.key(258, true);
        assert!(!i.key(97, true));
    }
}
