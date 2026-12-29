# RuStudio Android Integration Audit (M4.2)

Audit target: upstream `rustudio-org/rustudio` commit `7f68735b0b5162ea98251f7f46ccb14970c3c3f1`.
PolyDock branch: `feat/polydock-workspace-mcp`.

## Verified upstream Android contract

- `crates/rustudio-android` builds a Rust `cdylib` named `rustudio_android`.
- Its `android_main(AndroidApp)` uses the `android-activity` NativeActivity backend. This is not a generic JNI library to load independently.
- The Android entry point is `io.github.rippelz.rustudio.RustudioActivity`, extending `android.app.NativeActivity`, with manifest metadata `android.app.lib_name=rustudio_android`.
- JNI callback names encode the exact Java package/class identity. PolyDock keeps that identity unchanged.
- The Activity depends on companion Java classes: `BrowserPanel`, `DeviceDiscovery`, `KeepAliveService`, and `RustudioDocumentsProvider`. The CI integration stages the complete upstream Java package.
- Runtime resources include `api-dump.json` and optional bundled plugins. The upstream Android build also includes data-extraction rules and GPL-3.0 license text.

## M4.2 integration implemented

- PolyDock's Compose `MainActivity` remains the app launcher and workspace shell.
- A separate internal `RustudioActivity` is registered in the PolyDock manifest and launched from a dedicated **Launch RuStudio Editor** button.
- Required upstream permissions, document-provider declaration, special-use keep-alive service declaration, NativeActivity metadata, and configuration handling are added.
- Gradle source sets consume generated upstream Java, assets, resources, and ARM64 JNI libraries from `app/src/main/rustudioGenerated/`.
- The integrated Android CI workflow checks out the pinned upstream commit, builds `librustudio_android.so` for `aarch64-linux-android`, stages the complete Android Java package and runtime resources, copies the GPL-3.0 license, runs tests, assembles the debug APK, and checks that the native library and key assets are present in the APK.
- The standalone native audit workflow is manual-only to avoid duplicating the long native compilation on every push. The integrated Android workflow owns the end-to-end build.

## Important limits

- CI packaging proves the APK contains the expected native library, Java classes, and runtime resources. It does **not** prove the Activity successfully launches, renders a usable editor, or behaves correctly on a physical device.
- Physical-device validation is still required for first launch, graphics/rendering, input, keyboard/IME, file open/save and URI grants, pause/resume, low-memory behavior, and return to the Compose workspace.
- 16 KB page-size compatibility must be explicitly checked on the final native binary and tested on a compatible Android environment before release.
- GPL-3.0-only compliance must be completed before public distribution. The CI APK includes the upstream license text, but a complete corresponding-source and distribution-notice process is still required.
- Blender runtime bundling, Blender ↔ RuStudio asset conversion, Claude Code service integration, and final single-APK product QA remain separate milestones.

## M4.2 exit criteria

- [x] Preserve the Compose workspace launcher.
- [x] Register the upstream NativeActivity with the exact JNI class/package name.
- [x] Stage the complete upstream Java helper package and runtime assets in CI.
- [x] Add an in-workspace launch entry point.
- [x] Integrated ARM64 debug APK build passes (workflow run #43).
- [x] APK payload inspection passes (workflow run #43).
- [ ] Install and launch on a physical ARM64 Android device.
- [ ] Verify a usable rendered editor and project open/save.
- [ ] Verify lifecycle, input, and return-to-workspace behavior.
- [ ] Complete 16 KB page-size and GPL-3.0 distribution audits.

Until the pending checks pass, describe RuStudio as **integrated into the build pipeline; device runtime validation pending**, not as fully working.
