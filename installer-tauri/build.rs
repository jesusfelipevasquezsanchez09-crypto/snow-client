fn main() {
    tauri_build::try_build(tauri_build::Attributes::new().app_manifest(
        tauri_build::AppManifest::new().commands(&["setup_start", "setup_play", "setup_window"]),
    ))
    .expect("no se pudo preparar la compilación de Tauri");
}
