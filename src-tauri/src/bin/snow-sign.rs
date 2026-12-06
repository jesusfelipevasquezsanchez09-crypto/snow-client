
use std::path::{Path, PathBuf};

use base64::Engine;
use ed25519_dalek::{Signer, SigningKey};
use sha2::{Digest, Sha256};

const CONTEXT: &[u8] = b"snow-client-update-v1\n";
const B64: base64::engine::GeneralPurpose = base64::engine::general_purpose::STANDARD;

fn fail(msg: &str) -> ! {
    eprintln!("snow-sign: {msg}");
    std::process::exit(1);
}

fn load(key_file: &Path) -> SigningKey {
    let text = std::fs::read_to_string(key_file)
        .unwrap_or_else(|_| fail("no se pudo leer la clave privada"));
    let raw = B64
        .decode(text.trim())
        .unwrap_or_else(|_| fail("clave privada ilegible"));
    let seed: [u8; 32] = raw
        .try_into()
        .unwrap_or_else(|_| fail("clave privada con tamaño incorrecto"));
    SigningKey::from_bytes(&seed)
}

fn main() {
    let args: Vec<String> = std::env::args().collect();
    match args.get(1).map(String::as_str) {
        Some("keygen") => {
            let key_file = PathBuf::from(
                args.get(2)
                    .unwrap_or_else(|| fail("falta la ruta de la clave privada")),
            );
            if key_file.exists() {
                fail("la clave ya existe: no se sobrescribe");
            }
            let mut seed = [0u8; 32];
            seed[..16].copy_from_slice(uuid::Uuid::new_v4().as_bytes());
            seed[16..].copy_from_slice(uuid::Uuid::new_v4().as_bytes());
            let key = SigningKey::from_bytes(&seed);
            if let Some(d) = key_file.parent() {
                std::fs::create_dir_all(d)
                    .unwrap_or_else(|_| fail("no se pudo crear la carpeta de la clave"));
            }
            std::fs::write(&key_file, B64.encode(seed))
                .unwrap_or_else(|_| fail("no se pudo guardar la clave privada"));
            let public = B64.encode(key.verifying_key().to_bytes());
            let pub_file = Path::new(env!("CARGO_MANIFEST_DIR")).join("update-key.pub");
            std::fs::write(&pub_file, format!("{public}\n"))
                .unwrap_or_else(|_| fail("no se pudo guardar la clave pública"));
            println!(
                "Clave creada. Pública: {public} (guardada en {})",
                pub_file.display()
            );
        }
        Some("sign") => {
            let key = load(Path::new(
                args.get(2)
                    .unwrap_or_else(|| fail("falta la clave privada")),
            ));
            let file = PathBuf::from(
                args.get(3)
                    .unwrap_or_else(|| fail("falta el archivo a firmar")),
            );
            let data = std::fs::read(&file).unwrap_or_else(|_| fail("no se pudo leer el archivo"));
            let sha = hex::encode(Sha256::digest(&data));
            let mut msg = CONTEXT.to_vec();
            msg.extend_from_slice(sha.as_bytes());
            let sig = key.sign(&msg);
            let mut out = file.clone().into_os_string();
            out.push(".sig");
            std::fs::write(&out, B64.encode(sig.to_bytes()))
                .unwrap_or_else(|_| fail("no se pudo guardar la firma"));
            println!("Firmado: {} (SHA-256 {sha})", PathBuf::from(out).display());
        }
        _ => fail("uso: snow-sign keygen <clave> | snow-sign sign <clave> <archivo>"),
    }
}
