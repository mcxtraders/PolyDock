#!/usr/bin/env python3
"""Instrument the pinned upstream RuStudio NativeActivity with persistent startup checkpoints."""
from pathlib import Path
import sys

path = Path(sys.argv[1])
source = path.read_text(encoding="utf-8")

static_old = """            System.loadLibrary("rustudio_android");
            nativeLibLoaded = true;
        } catch (UnsatisfiedLinkError e) {
            Log.w(TAG, "System.loadLibrary(rustudio_android) deferred", e);
"""
static_new = """            Log.i(TAG, "POLYDOCK_DIAG native library load begin");
            System.loadLibrary("rustudio_android");
            nativeLibLoaded = true;
            Log.i(TAG, "POLYDOCK_DIAG native library load success");
        } catch (UnsatisfiedLinkError e) {
            Log.e(TAG, "POLYDOCK_DIAG native library load failed", e);
            Log.w(TAG, "System.loadLibrary(rustudio_android) deferred", e);
"""
if source.count(static_old) != 1:
    raise SystemExit("Native library initializer did not match pinned upstream source exactly.")
source = source.replace(static_old, static_new)

old = """    @Override
    protected void onCreate(Bundle savedInstanceState) {
        extractBundledResources();
        handleIncomingIntent(getIntent());
        super.onCreate(savedInstanceState);
        try {
            configureWindow();
        } catch (Throwable t) {
            Log.w(TAG, "configureWindow failed", t);
        }
"""
new = """    private void polydockCheckpoint(String stage, Throwable error) {
        String message = stage;
        if (error != null) {
            message += " | " + error.getClass().getName() + ": " + String.valueOf(error.getMessage());
            Log.e(TAG, "POLYDOCK_DIAG " + message, error);
        } else {
            Log.i(TAG, "POLYDOCK_DIAG " + message);
        }
        try {
            java.io.File file = new java.io.File(getFilesDir(), "rustudio-native-startup.log");
            synchronized (RustudioActivity.class) {
                try (java.io.FileOutputStream output = new java.io.FileOutputStream(file, true)) {
                    String line = System.currentTimeMillis() + " " + message + "\\n";
                    output.write(line.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    output.getFD().sync();
                }
            }
        } catch (Throwable writeFailure) {
            Log.e(TAG, "POLYDOCK_DIAG unable to persist startup checkpoint", writeFailure);
        }
    }

    private RuntimeException polydockRethrow(Throwable error) {
        if (error instanceof RuntimeException) return (RuntimeException) error;
        if (error instanceof Error) throw (Error) error;
        return new RuntimeException(error);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        polydockCheckpoint("onCreate entered; nativeLibLoaded=" + nativeLibLoaded, null);
        try {
            polydockCheckpoint("extractBundledResources begin", null);
            extractBundledResources();
            polydockCheckpoint("extractBundledResources complete", null);
            polydockCheckpoint("handleIncomingIntent begin", null);
            handleIncomingIntent(getIntent());
            polydockCheckpoint("handleIncomingIntent complete", null);
        } catch (Throwable error) {
            polydockCheckpoint("pre-super onCreate failed", error);
            throw polydockRethrow(error);
        }

        polydockCheckpoint("NativeActivity super.onCreate begin", null);
        try {
            super.onCreate(savedInstanceState);
        } catch (Throwable error) {
            polydockCheckpoint("NativeActivity super.onCreate failed", error);
            throw polydockRethrow(error);
        }
        polydockCheckpoint("NativeActivity super.onCreate complete", null);
        try {
            configureWindow();
            polydockCheckpoint("configureWindow complete", null);
        } catch (Throwable t) {
            polydockCheckpoint("configureWindow failed", t);
            Log.w(TAG, "configureWindow failed", t);
        }
"""
if source.count(old) != 1:
    raise SystemExit("onCreate method did not match pinned upstream source exactly.")
source = source.replace(old, new)

markers = [
    ("        installImeBridgeView();", '        polydockCheckpoint("installImeBridgeView begin", null);\\n        installImeBridgeView();\\n        polydockCheckpoint("installImeBridgeView complete", null);'),
    ("        installCaptureView();", '        polydockCheckpoint("installCaptureView begin", null);\\n        installCaptureView();\\n        polydockCheckpoint("installCaptureView complete", null);'),
    ("        installWindowMetricsObserver();", '        polydockCheckpoint("installWindowMetricsObserver begin", null);\\n        installWindowMetricsObserver();\\n        polydockCheckpoint("installWindowMetricsObserver complete", null);'),
    ("        installThermalObserver();", '        polydockCheckpoint("installThermalObserver begin", null);\\n        installThermalObserver();\\n        polydockCheckpoint("installThermalObserver complete", null);'),
    ("        refreshMemoryInfoIfStale();", '        polydockCheckpoint("refreshMemoryInfoIfStale begin", null);\\n        refreshMemoryInfoIfStale();\\n        polydockCheckpoint("refreshMemoryInfoIfStale complete", null);'),
    ("        captureRecentAnrTracesAsync();", '        polydockCheckpoint("captureRecentAnrTracesAsync begin", null);\\n        captureRecentAnrTracesAsync();\\n        polydockCheckpoint("onCreate completed", null);'),
]
for before, after in markers:
    if source.count(before) != 1:
        raise SystemExit(f"Expected one occurrence of {before!r}; refusing to patch.")
    source = source.replace(before, after)

path.write_text(source, encoding="utf-8")
print(f"Patched {path}")
