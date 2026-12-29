# RuStudio Android integration audit (M4)

**Audit date:** 2026-12-29  
**Upstream:** https://github.com/rustudio-org/rustudio  
**Audited source version:** workspace version `0.11.4`, pinned to upstream commit `7f68735b0b5162ea98251f7f46ccb14970c3c3f1` for the native-build prototype. This is a commit pin, not a release tag.

## Findings

### Native Android implementation exists

The upstream Cargo workspace includes `crates/rustudio-android`, a `cdylib` entry point. It depends on `android-activity` with the `native-activity` backend and exports `android_main(AndroidApp)`. The entry point initializes the JNI bridge, app-private storage paths, diagnostics, telemetry, and then calls `rustudio::run_android(app)`.

The Android manifest declares `RustudioActivity` as a subclass of `android.app.NativeActivity` and sets `android.app.lib_name=rustudio_android`. Therefore the native library is loaded by Android as part of a dedicated NativeActivity launch. It is not a normal Android View or Compose surface that can be mounted inside PolyDock's existing Activity.

### Upstream APK packaging requirements

The upstream `tools/android/build-apk.sh` script performs a custom Android packaging pipeline:

1. Build `rustudio-android` for the selected Rust Android target (default `aarch64-linux-android`) using the NDK clang linker.
2. Place `librustudio_android.so` under `lib/arm64-v8a/`.
3. Stage runtime assets, including `api-dump.json` and the `plugins/` directory when present.
4. Compile upstream Java sources into DEX. These include the NativeActivity and its Android integration classes.
5. Compile/link Android resources and manifest with `aapt2`, then package, align, and sign the APK.

The custom build compiles all Java files in `tools/android/java/io/github/rippelz/rustudio/`. The source inventory confirmed these integration classes: `RustudioActivity.java` (NativeActivity and JNI-facing Android APIs), `RustudioDocumentsProvider.java` (DocumentsUI bridge), `KeepAliveService.java` (foreground keep-alive service), `BrowserPanel.java` (WebView panel), and `DeviceDiscovery.java` (local-network discovery). The manifest declares the Activity, provider, and service; the build script compiles the complete Java source folder, so all five classes must be included even when some are not manifest components. The manifest also declares upstream permissions and a data-extraction XML resource. Those declarations and implementation classes must be reviewed and reconciled rather than copied blindly into PolyDock.

The native build script targets Android API 28. The manifest sets minSdk 28 and targetSdk 35. PolyDock currently targets minSdk 26, so the combined application must raise minSdk to at least 28 or build a deliberate compatibility adaptation; do not silently retain 26.

### Packaging / lifecycle decision

**Recommended single-APK shape:** retain PolyDock's Kotlin/Compose Activity as the launcher and add a separate Rustudio NativeActivity in the same APK. Package the Rustudio native library, Java integration classes, manifest declarations, resources, and runtime assets into PolyDock's application package. Launch the native editor Activity explicitly from the PolyDock dashboard.

This meets the one-APK distribution goal without pretending that a NativeActivity can be embedded as a Compose child. It does mean the editor is a dedicated full-screen Activity, with Android handling Activity transitions and lifecycle. A true split-screen or in-process Compose-hosted editor is not established by the upstream architecture.

### Shared project / asset handoff

PolyDock's SAF-selected project folder is a document-provider URI, while Rustudio's current Android integration expects app-accessible filesystem paths and includes its own document picker/provider. A SAF URI cannot be passed as if it were a normal filesystem path.

Initial safe integration should use an explicit import/export handoff:
- user selects an asset or project through SAF;
- PolyDock copies/imports it into a clearly defined app-private workspace or a shared app-specific directory, with user consent;
- Rustudio opens the staged file/project through its supported Android intent or file-opening path;
- exports are returned through SAF / Android document APIs.

A common project directory requires a deliberate storage bridge and conflict policy. Do not assume both apps can directly access the same URI or that the upstream provider's private storage is automatically shared.

### ABI and device compatibility

- Upstream script's default ABI is `arm64-v8a`.
- Upstream native build adds `-Wl,-z,max-page-size=16384` for 64-bit Android shared libraries. This is an explicit packaging requirement for newer Android devices using 16 KB memory pages.
- Upstream uses wgpu with Android NativeActivity support. Vulkan/GLES availability and driver behavior still require device testing.
- PolyDock's initial ARM64-only packaging is aligned with the upstream default ABI, but the merged APK must include every native dependency and runtime asset required by the upstream library.

### Licensing

The upstream workspace declares `GPL-3.0-only`, and its README requires forks/redistributed builds to comply with GPL-3.0, preserve attribution, and mark modifications. If PolyDock distributes a combined app containing a modified or linked Rustudio component, source availability, notices, corresponding-source and other GPL obligations need a proper compliance review. This is an engineering audit, not legal advice. Preserve upstream LICENSE and notices and record the exact upstream commit used.

## M4 / M5 status

| Area | Result |
|---|---|
| Native Android entry point | Confirmed |
| Dedicated NativeActivity requirement | Confirmed |
| ARM64 Rust cdylib build path | Confirmed |
| Upstream packaging pipeline | Confirmed |
| Single APK technically plausible | Yes, via separate Activity and merged package |
| Compose-view embedding | Not supported by the inspected architecture |
| Shared SAF/filesystem workspace | Requires adapter / staging |
| Runtime resource and Java dependency inventory | Further audit required |
| Build inside PolyDock CI | Dedicated pinned-source workflow added; first run pending |
| On-device launch on target device | Not yet verified |
| GPL redistribution review | Required before distribution |

## M5 native-build prototype

Added `.github/workflows/rustudio-native-audit.yml`. It checks out the exact upstream commit above, installs the Android NDK and Rust ARM64 target, and attempts to build `librustudio_android.so` using the upstream `release-android` profile. The resulting shared library is uploaded as a short-lived CI artifact for inspection. This deliberately stops before APK merging: a successful `.so` build alone does not prove the Android Java integration, resources, manifest components, or runtime asset packaging are complete.

The first workflow result must be inspected before treating the native build as validated. The workflow is a build feasibility probe, not yet the production APK integration.

## Next implementation gate

Before importing upstream source into the PolyDock repository:
1. Pin an exact upstream commit or release tag.
2. Inventory every Java class, provider, service, XML resource, and runtime asset referenced by the upstream manifest/build script.
3. Decide whether to vendor the upstream source as a submodule or reproducibly fetch a pinned source archive in CI.
4. Add a dedicated ARM64 native build job with the NDK and Rust target, then package the resulting `.so` and upstream Android integration into the app.
5. Resolve package/authority collisions and merge manifest declarations.
6. Run APK inspection, install, launch, suspend/resume, file-open, and GPU smoke tests on physical ARM64 hardware.

Do not report the native editor as integrated until the merged APK builds and launches successfully on-device.
