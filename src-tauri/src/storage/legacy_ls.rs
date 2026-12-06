use std::collections::BTreeMap;
use std::path::Path;

use anyhow::{Context, Result};
use rusty_leveldb::{LdbIterator, Options, DB};

const ORIGIN_PREFIX: &[u8] = b"_file://\x00";

fn decode(bytes: &[u8]) -> Option<String> {
    let (&kind, rest) = bytes.split_first()?;
    match kind {
        0 => {
            if rest.len() % 2 != 0 {
                return None;
            }
            let units: Vec<u16> = rest
                .chunks_exact(2)
                .map(|c| u16::from_le_bytes([c[0], c[1]]))
                .collect();
            String::from_utf16(&units).ok()
        }
        1 => Some(rest.iter().map(|&b| b as char).collect()),
        _ => None,
    }
}

fn copy_dir(src: &Path, dst: &Path) -> Result<()> {
    std::fs::create_dir_all(dst)?;
    for entry in std::fs::read_dir(src)? {
        let entry = entry?;
        let name = entry.file_name();
        if name == "LOCK" || !entry.file_type()?.is_file() {
            continue;
        }
        std::fs::copy(entry.path(), dst.join(&name))?;
    }
    Ok(())
}

pub fn read_electron_local_storage(user_data: &Path) -> Result<BTreeMap<String, String>> {
    let src = user_data.join("Local Storage").join("leveldb");
    if !src.is_dir() {
        return Ok(BTreeMap::new());
    }
    let tmp = std::env::temp_dir().join(format!("snow-ls-{}", uuid::Uuid::new_v4().simple()));
    copy_dir(&src, &tmp).context("no se pudo copiar el localStorage de Electron")?;
    let result = (|| -> Result<BTreeMap<String, String>> {
        let opts = Options {
            create_if_missing: false,
            ..Options::default()
        };
        let mut db = DB::open(&tmp, opts).map_err(|e| anyhow::anyhow!("LevelDB: {e:?}"))?;
        let mut it = db
            .new_iter()
            .map_err(|e| anyhow::anyhow!("LevelDB: {e:?}"))?;
        let mut out = BTreeMap::new();
        it.seek_to_first();
        while let Some((k, v)) = it.next() {
            let Some(key) = k.strip_prefix(ORIGIN_PREFIX) else {
                continue;
            };
            if let (Some(key), Some(val)) = (decode(key), decode(&v)) {
                out.insert(key, val);
            }
        }
        Ok(out)
    })();
    let _ = std::fs::remove_dir_all(&tmp);
    result
}

pub fn import_script(data: &BTreeMap<String, String>) -> String {
    let json = serde_json::to_string(data).unwrap_or_else(|_| "{}".into());
    format!(
        "(function(){{try{{if(localStorage.getItem('__snowImport')){{if(window.bolt)window.bolt.call('legacy:imported',{{keys:0}}).catch(function(){{}});return;}}var d={json};\
         for(var k in d){{if(localStorage.getItem(k)==null)localStorage.setItem(k,d[k]);}}\
         localStorage.setItem('__snowImport',String(Date.now()));\
         var n=Object.keys(d).length;window.__snowImported=n;\
         if(window.bolt)window.bolt.call('legacy:imported',{{keys:n}}).catch(function(){{}});}}\
         catch(e){{console.error('import',e)}}}})();"
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn decode_latin1_and_utf16() {
        assert_eq!(decode(b"\x01set").as_deref(), Some("set"));
        assert_eq!(decode(&[0, b'h', 0, b'i', 0]).as_deref(), Some("hi"));
        assert_eq!(decode(&[2, 1]), None);
    }
}
