fn main() {
    tauri_build::try_build(
        tauri_build::Attributes::new()
            .app_manifest(tauri_build::AppManifest::new().commands(&["bolt_call"])),
    )
    .expect("no se pudo preparar la compilación de Tauri");
}
