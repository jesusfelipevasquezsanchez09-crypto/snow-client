use anyhow::{bail, Result};
use windows::Win32::Foundation::{LocalFree, HLOCAL};
use windows::Win32::Security::Cryptography::{
    CryptProtectData, CryptUnprotectData, CRYPTPROTECT_UI_FORBIDDEN, CRYPT_INTEGER_BLOB,
};

const ENTROPY: &[u8] = b"snow-client-v2";

fn blob(data: &[u8]) -> CRYPT_INTEGER_BLOB {
    CRYPT_INTEGER_BLOB {
        cbData: data.len() as u32,
        pbData: data.as_ptr() as *mut u8,
    }
}

fn take(out: CRYPT_INTEGER_BLOB) -> Vec<u8> {
    unsafe {
        let v = std::slice::from_raw_parts(out.pbData, out.cbData as usize).to_vec();
        let _ = LocalFree(Some(HLOCAL(out.pbData.cast())));
        v
    }
}

pub fn protect(data: &[u8]) -> Result<Vec<u8>> {
    protect_with(data, Some(ENTROPY))
}

pub fn unprotect(data: &[u8]) -> Result<Vec<u8>> {
    unprotect_with(data, Some(ENTROPY))
}

fn protect_with(data: &[u8], entropy: Option<&[u8]>) -> Result<Vec<u8>> {
    let input = blob(data);
    let ent = entropy.map(blob);
    let mut out = CRYPT_INTEGER_BLOB::default();
    let ok = unsafe {
        CryptProtectData(
            &input,
            None,
            ent.as_ref().map(|e| e as *const _),
            None,
            None,
            CRYPTPROTECT_UI_FORBIDDEN,
            &mut out,
        )
    };
    if ok.is_err() {
        bail!("no se pudo cifrar con DPAPI");
    }
    Ok(take(out))
}

pub fn unprotect_raw(data: &[u8]) -> Result<Vec<u8>> {
    unprotect_with(data, None)
}

fn unprotect_with(data: &[u8], entropy: Option<&[u8]>) -> Result<Vec<u8>> {
    let input = blob(data);
    let ent = entropy.map(blob);
    let mut out = CRYPT_INTEGER_BLOB::default();
    let ok = unsafe {
        CryptUnprotectData(
            &input,
            None,
            ent.as_ref().map(|e| e as *const _),
            None,
            None,
            CRYPTPROTECT_UI_FORBIDDEN,
            &mut out,
        )
    };
    if ok.is_err() {
        bail!("no se pudo descifrar con DPAPI");
    }
    Ok(take(out))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn protect_roundtrip_returns_original_bytes() {
        let secret = b"clave de prueba";
        let enc = protect(secret).unwrap();
        assert_ne!(enc.as_slice(), secret);
        assert_eq!(unprotect(&enc).unwrap(), secret);
    }
}
