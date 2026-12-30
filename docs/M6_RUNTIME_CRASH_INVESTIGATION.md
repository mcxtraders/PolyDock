# M6.0 — Runtime Stability & Crash Investigation

## Device evidence

Target device: Infinix X6853, Android SDK 36, ARM64.

The supplied diagnostic log shows that the PolyDock launcher successfully calls
`startActivity()` and that RuStudio's native Activity reaches
`onCreate completed` with `nativeLibLoaded=true`. It also records repeated
`CRASH` exits for the main `com.mcxtraders.polydock` process and
`SIGNALED` exits for `com.mcxtraders.polydock:rustudio`.

These records do not include a Java exception, native tombstone, or backtrace.
The process-exit reason alone is insufficient to identify the root cause.

## Important upstream behavior

The pinned RuStudio Activity intentionally calls `android.os.Process.killProcess()`
and `System.exit(0)` from `onDestroy()`. Its source comment explains this is
used because calling `NativeActivity.super.onDestroy()` can deadlock the native
winit runtime. Therefore a `SIGNALED` exit for the `:rustudio` process may be
an intentional teardown. It must not be treated as proof of a crash without the
matching Activity lifecycle checkpoints.

## Diagnostics added in this branch

- Record RuStudio `onStart`, `onResume`, `onPause`, window-focus, and
  `onDestroy` transitions to the persistent native startup log.
- Record an explicit checkpoint immediately before the upstream intentional
  process termination in `onDestroy()`.
- Include the PolyDock process name and PID in its launcher diagnostic header.
- Attempt to preserve up to 256 KiB of Android's retained process-exit trace.
- Explicitly record when Android supplies no trace, an empty trace, or a read
  failure instead of silently omitting that evidence.
- Keep the existing native library, asset, and Activity startup checkpoints.

## Validation boundary

CI can verify that the patch applies to the pinned RuStudio source and that the
integrated ARM64 APK builds. It cannot reproduce the Infinix device crash.
The root cause remains open until a new diagnostic APK is installed and the
lifecycle/exit trace from the device is reviewed.

Do not mark M6 device stability as passed based on CI packaging alone.
