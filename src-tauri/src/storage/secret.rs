use std::path::{Path, PathBuf};

use anyhow::Result;

use super::{dpapi, electron_safe};

pub struct SecretFile {
    pub new: PathBuf,
    pub legacy: Option<PathBuf>,
    pub legacy_encrypted: bool,
}

impl SecretFile {
    pub fn read(&self, user_data: &Path) -> Option<String> {
        if let Ok(enc) = std::fs::read(&self.new) {
            return dpapi::unprotect(&enc)
                .ok()
                .and_then(|b| String::from_utf8(b).ok())
                .filter(|t| !t.is_empty());
        }
        let legacy = self.legacy.as_ref()?;
        if !legacy.exists() {
            return None;
        }
        let text = if self.legacy_encrypted {
            electron_safe::decrypt_file(user_data, legacy).ok()?
        } else {
            std::fs::read_to_string(legacy).ok()?
        };
        let _ = self.write(&text);
        Some(text)
    }

    pub fn write(&self, text: &str) -> Result<()> {
        let enc = dpapi::protect(text.as_bytes())?;
        if let Some(dir) = self.new.parent() {
            std::fs::create_dir_all(dir)?;
        }
        super::write_atomic(&self.new, &enc)
    }

    pub fn remove(&self) {
        let _ = self.write("");
    }
}
