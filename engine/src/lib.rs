//! Shared by the desktop editor, the TSF text service and Fcitx.
use okkhor::parser::Parser;
use okkhor_ingit::Suggest;
use rusqlite::Connection;
use serde::{Deserialize, Serialize};
use std::{path::PathBuf, sync::LazyLock, time::Duration};
mod adapter;
mod national;
#[cfg(feature = "voice")]
mod voice;
#[cfg(feature = "voice")]
pub use voice::Voice;

// Keep automated WebView input and its preferences out of the user's dictionary.
#[cfg(feature = "smoke")]
pub fn folder() -> PathBuf {
    std::env::temp_dir().join(format!("okkhor-smoke-{}", std::process::id()))
}

#[cfg(not(feature = "smoke"))]
pub fn folder() -> PathBuf {
    // The host Fcitx add-on and the Flatpak desktop need the same preferences and voice socket.
    #[cfg(target_os = "linux")]
    if std::env::var("FLATPAK_ID").as_deref() == Ok("org.okkhor.keyboard") {
        let data = std::env::var_os("HOST_XDG_DATA_HOME")
            .map(PathBuf::from)
            .filter(|path| path.is_absolute())
            .or_else(|| dirs::home_dir().map(|home| home.join(".local/share")));
        if let Some(dir) = data {
            return dir.join("Okkhor");
        }
    }
    dirs::data_local_dir()
        .expect("User data location")
        .join("Okkhor")
}

#[derive(Clone, Copy, Serialize, Deserialize, Debug, Default, PartialEq, Eq)]
#[serde(rename_all = "lowercase")]
pub enum BarSize {
    Compact,
    Small,
    #[default]
    #[serde(other)]
    Normal,
}
impl BarSize {
    pub fn dimensions(self) -> (i32, i32) {
        match self {
            Self::Compact => (248, 54),
            Self::Small => (280, 61),
            Self::Normal => (314, 68),
        }
    }
}

#[derive(Clone, Serialize, Deserialize, Debug)]
#[serde(default)]
pub struct Settings {
    pub bangla: bool,
    pub national: bool,
    pub system_phonetic: bool,
    pub learning: bool,
    pub cloud: bool,
    pub dark: bool,
    pub color: bool,
    pub mic: String,
    pub bar: bool,
    pub bar_size: BarSize,
    pub vertical_suggestions: bool,
    pub toggle: i32,
    pub voice: i32,
    pub gpu: bool,
    pub mixed: bool,
}
impl Default for Settings {
    fn default() -> Self {
        Self {
            bangla: true,
            national: false,
            system_phonetic: true,
            learning: true,
            cloud: false,
            dark: false,
            color: false,
            mic: String::new(),
            bar: false,
            bar_size: BarSize::Normal,
            vertical_suggestions: false,
            toggle: 112 + 11,
            voice: 768 + 32,
            gpu: true,
            mixed: true,
        }
    }
}
pub fn open() -> Option<Connection> {
    std::fs::create_dir_all(folder()).ok()?;
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        let dir = folder();
        if std::fs::metadata(&dir).ok()?.permissions().mode() & 0o077 != 0 {
            std::fs::set_permissions(dir, std::fs::Permissions::from_mode(0o700)).ok()?;
        }
    }
    init(Connection::open(folder().join("keyboard.sqlite3")).ok()?).ok()
}
fn init(c: Connection) -> rusqlite::Result<Connection> {
    c.busy_timeout(Duration::from_millis(25))?;
    c.execute_batch(
        "CREATE TABLE IF NOT EXISTS pref(k TEXT PRIMARY KEY,v TEXT NOT NULL);
    CREATE TABLE IF NOT EXISTS words(roman TEXT PRIMARY KEY,word TEXT NOT NULL);",
    )?;
    Ok(c)
}
pub fn read(db: &Connection, k: &str) -> String {
    db.query_row("SELECT v FROM pref WHERE k=?", [k], |r| r.get(0))
        .unwrap_or_default()
}
pub fn settings(db: &Connection) -> Settings {
    serde_json::from_str(&read(db, "settings")).unwrap_or_default()
}
pub fn save(db: &Connection, cfg: &Settings) -> rusqlite::Result<()> {
    db.execute(
        "INSERT OR REPLACE INTO pref VALUES ('settings',?)",
        [serde_json::to_string(cfg).unwrap()],
    )?;
    Ok(())
}
pub fn remember(db: &Connection, raw: &str, word: &str) -> rusqlite::Result<usize> {
    db.execute("INSERT OR REPLACE INTO words VALUES (?,?)", [raw, word])
}
pub fn candidates(db: Option<&Connection>, raw: &str) -> Vec<String> {
    if raw.is_empty() || raw.len() > 64 || !raw.is_ascii() {
        return vec![];
    }
    static AVRO: LazyLock<Parser> = LazyLock::new(Parser::new_phonetic);
    const WORDS: Suggest = Suggest::new();
    let mut result = Vec::new();
    if let Some(c) = db {
        if let Ok(word) =
            c.query_row::<String, _, _>("SELECT word FROM words WHERE roman=?", [raw], |r| r.get(0))
        {
            result.push(word);
        }
    }
    let literal = if raw.contains(",,") {
        // The keyboard shortcut inserts the joinable virama without a trailing ZWNJ.
        raw.split(",,")
            .map(|part| AVRO.convert(part))
            .collect::<Vec<_>>()
            .join("্")
    } else {
        AVRO.convert(raw)
    };
    if !literal.is_empty() && !result.contains(&literal) {
        result.push(literal.clone());
    }
    if (2..=24).contains(&raw.len()) && raw.bytes().all(|c| c.is_ascii_alphabetic()) {
        for word in WORDS.suggest(raw) {
            if !result.iter().any(|value| value == word) {
                result.push(word.to_owned())
            }
            if result.len() >= 5 {
                break;
            }
        }
    }
    if !result.iter().any(|x| x == raw) {
        result.push(raw.to_owned());
    }
    result
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn toolbar_preferences() {
        let db = init(Connection::open_in_memory().unwrap()).unwrap();
        for legacy in [r#"{"bar":true}"#, r#"{"bar":true,"bar_size":"unknown"}"#] {
            db.execute(
                "INSERT OR REPLACE INTO pref VALUES ('settings',?)",
                [legacy],
            )
            .unwrap();
            let cfg = settings(&db);
            assert!(cfg.bar);
            assert!(!cfg.vertical_suggestions);
            assert_eq!(cfg.bar_size, BarSize::Normal);
        }
        let mut cfg = settings(&db);
        cfg.vertical_suggestions = true;
        for size in [BarSize::Compact, BarSize::Small, BarSize::Normal] {
            cfg.bar_size = size;
            save(&db, &cfg).unwrap();
            assert_eq!(settings(&db).bar_size, size);
            assert!(settings(&db).vertical_suggestions);
        }
    }
    #[test]
    fn phrase() {
        let p = Parser::new_phonetic();
        assert_eq!(p.convert("ami banglay gan gai"), "আমি বাংলায় গান গাই");
        assert_eq!(p.convert("kSh"), "ক্ষ");
        assert_eq!(p.convert("bangla"), "বাংলা");
        assert_eq!(p.convert("123"), "১২৩");
    }
    #[test]
    fn completions_preserve_user_and_literal_order() {
        let db = init(Connection::open_in_memory().unwrap()).unwrap();
        let direct = Parser::new_phonetic().convert("bang");
        let words = candidates(None, "bang");
        assert_eq!(words[0], direct);
        assert!(words.iter().any(|s| s == "বাংলাদেশ"));
        remember(&db, "bang", "বাংলাদেশ").unwrap();
        let learned = candidates(Some(&db), "bang");
        assert_eq!(learned[0], "বাংলাদেশ");
        assert_eq!(learned[1], direct);
        assert_eq!(learned.last().unwrap(), "bang");
        assert!(learned.len() <= 6);
        assert_eq!(
            learned
                .iter()
                .collect::<std::collections::HashSet<_>>()
                .len(),
            learned.len()
        );
    }
    #[test]
    fn preferences() {
        let db = init(Connection::open_in_memory().unwrap()).unwrap();
        assert_eq!(candidates(Some(&db), "ami")[0], "আমি");
        remember(&db, "ami", "আমি!").unwrap();
        let v = candidates(Some(&db), "ami");
        assert_eq!(v[0], "আমি!");
        assert!(v.contains(&"আমি".to_string()));
        assert_eq!(v.last().unwrap(), "ami");
        assert!(candidates(None, "").is_empty());
        assert!(candidates(None, "বাংলা").is_empty());
        let mut cfg = settings(&db);
        cfg.cloud = true;
        save(&db, &cfg).unwrap();
        assert!(settings(&db).cloud);
    }
}
