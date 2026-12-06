use std::path::Path;

use aes_gcm::aead::Aead;
use aes_gcm::{Aes256Gcm, KeyInit, Nonce};
use anyhow::{anyhow, bail, Context, Result};
use base64::Engine;

fn master_key(user_data: &Path) -> Result<Vec<u8>> {
    let state = super::read_json(&user_data.join("Local State")).context("falta Local State")?;
    let b64 = state["os_crypt"]["encrypted_key"]
        .as_str()
        .context("sin clave de os_crypt")?;
    let raw = base64::engine::general_purpose::STANDARD.decode(b64)?;
    let Some(dpapi) = raw.strip_prefix(b"DPAPI") else {
        bail!("clave con formato desconocido")
    };
    super::dpapi::unprotect_raw(dpapi)
}

pub fn decrypt_file(user_data: &Path, file: &Path) -> Result<String> {
    let data = std::fs::read(file)?;
    let Some(rest) = data.strip_prefix(b"v10") else {
        return Ok(String::from_utf8(data)?);
    };
    if rest.len() < 12 + 16 {
        bail!("archivo cifrado demasiado corto");
    }
    let key = master_key(user_data)?;
    let cipher = Aes256Gcm::new_from_slice(&key).map_err(|_| anyhow!("clave AES inválida"))?;
    let (nonce, ct) = rest.split_at(12);
    let plain = cipher
        .decrypt(Nonce::from_slice(nonce), ct)
        .map_err(|_| anyhow!("no se pudo descifrar"))?;
    Ok(String::from_utf8(plain)?)
}
