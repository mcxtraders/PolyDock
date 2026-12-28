# RuStudio Android Integration Audit (M4.1)

Audit target: upstream `rustudio-org/rustudio` commit `7f68735b0b5162ea98251f7f46ccb14970c3c3f1`.
PolyDock branch: `feat/polydock-workspace-mcp`.

## Verified upstream Android contract

- `crates/rustudio-android` builds a Rust `cdylib` named `rustudio_android`.
- Its `android_main(AndroidApp)` is supplied by `android-activity`'s `native-activity` backend. This is an Android NativeActivity entry point, not a standalone JNI library intended to be started with `System.loadLibrary`.
- Upstream `tools/android/AndroidManifest.xml` declares `io.github.rippelz.rustudio.RustudioActivity`, with metadata `android.app.lib_name=rustudio_android`.
- Upstream `RustudioActivity.java` extends `android.app.NativeActivity`. The Rust library exports JNI callbacks using the exact Java package/class symbol prefix `Java_io_github_rippelz_rustudio_RustudioActivity_...`.
- The upstream Activity depends on companion Java sources including `BrowserPanel`, `DeviceDiscovery`, `KeepAliveService`, and `RustudioDocumentsProvider`; these are not optional if their corresponding methods/components remain enabled.
- The upstream manifest also declares document-provider/service components, permissions, features, configuration handling, and the Rustudio activity theme/launch metadata.

## PolyDock integration constraints

1. Keep PolyDock's existing Compose `MainActivity` as the launcher/workspace shell.
2. Add a distinct internal Rustudio NativeActivity entry point, launched from the workspace when the user opens a Roblox project. Do not replace the PolyDock launcher activity.
3. Preserve the upstream Java package and class name for `RustudioActivity` unless every JNI-exported symbol is deliberately renamed and rebuilt together.
4. Package `librustudio_android.so` at `app/src/main/jniLibs/arm64-v8a/` (or an equivalent Gradle-managed native library source set) and verify the APK contains the ARM64 ELF.
5. Port the required upstream Java classes and manifest declarations as a coherent set. Do not copy only the Activity shell while leaving referenced helper classes or Android components out.
6. Audit upstream resources/assets and the upstream Android build script before packaging. The native library alone does not establish that editor resources, fonts, shaders, icons, or other runtime files are present.
7. Keep the Android package ID of PolyDock separate from the upstream Java package. The Java package is a JNI contract; the application ID does not need to match it.
8. Validate both the 4 KB and 16 KB page-size compatibility requirements on the produced native library; the upstream build script and linker flags are the source of truth.
9. Confirm lifecycle, file-open/document URI grants, keyboard/mouse input, orientation/configuration changes, low-memory callbacks, and returning to the Compose workspace.
10. Complete a GPL-3.0-only compliance review for the upstream Rustudio code and all copied Java/resources before any public distribution. Preserve notices and provide corresponding source/license materials as required.

## Current PolyDock status

- The current PolyDock PR adds the workspace shell and Blender MCP bridge.
- A previous ARM64 CI audit successfully compiled and uploaded `librustudio_android.so`. This proves native compilation only.
- The current PolyDock manifest contains only the Compose `.MainActivity`; it does not yet declare a Rustudio NativeActivity.
- The current PolyDock Gradle file filters native ABIs to `arm64-v8a`, which is consistent with the current ARM64-only build target.
- No claim is made yet that RuStudio launches, renders, opens projects, or works on a physical device.

## M4.1 exit criteria

- [ ] Required upstream Java and Android components are integrated without changing JNI identity.
- [ ] ARM64 native library is packaged and inspected in the built APK.
- [ ] APK installs and the Rustudio NativeActivity starts from PolyDock.
- [ ] Editor reaches a usable rendered scene on a physical ARM64 Android device.
- [ ] Project open/save and app pause/resume work.
- [ ] No unresolved native linker symbols or missing runtime assets.
- [ ] License and notices audit is complete.

Until these checks pass, M4.1 remains **in progress** and RuStudio integration must be described as a build target, not a working feature.
