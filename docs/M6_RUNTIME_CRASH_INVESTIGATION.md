# M6.0 — Runtime Stability & Crash Investigation

## Device evidence

Target device: Infinix X6853, Android 16 / SDK 36, ARM64.

The user has confirmed that the current PolyDock build launches and runs without the previously observed crash. This is a user-reported physical-device result, separate from CI validation.

The earlier diagnostic log showed the PolyDock launcher successfully calling `startActivity()` and RuStudio reaching `onCreate completed` with `nativeLibLoaded=true`. It also recorded main-process CRASH exits and RuStudio-process SIGNALED exits without a Java exception, native tombstone, or backtrace.

## Important upstream behavior

The pinned RuStudio Activity intentionally calls `android.os.Process.killProcess()` and `System.exit(0)` from `onDestroy()`. Its source comment explains this is used because calling `NativeActivity.super.onDestroy()` can deadlock the native winit runtime. A SIGNALED exit for `:rustudio` alone is therefore not proof of a native crash.

## Diagnostics and packaging validation

- Record RuStudio `onStart`, `onResume`, `onPause`, window-focus, and `onDestroy` transitions.
- Record a checkpoint immediately before the upstream intentional process termination.
- Include the PolyDock process name and PID in launcher diagnostics.
- Preserve up to 256 KiB of Android's retained process-exit trace and record missing/empty/read-failure states.
- CI validates every APK ZIP entry with `unzip -t`, verifies the debug APK signature with `apksigner`, checks alignment, and prints SHA-256 hashes.
- GitHub Actions run #122 completed successfully on commit `d37ab5d`.

## Current status

- [x] User-reported PolyDock launch/runtime without the previously observed crash.
- [x] ARM64 APK build and packaging checks pass in CI.
- [x] APK ZIP integrity and debug-signature checks pass in CI.
- [ ] Full device regression matrix: repeated cold/warm launch, background/foreground, rotation/configuration changes, storage permission persistence, and engine handoff.
- [ ] Release signing and distribution readiness.

The crash blocker is considered cleared based on the user's device confirmation. This does not imply every M6 release-readiness gate or every engine integration is complete.
