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

def wrapped_checkpoint(method):
    return "\n".join([
        f'        polydockCheckpoint("{method} begin", null);',
        f'        {method}();',
        f'        polydockCheckpoint("{method} complete", null);',
    ])

for method in (
    "installImeBridgeView",
    "installCaptureView",
    "installWindowMetricsObserver",
    "installThermalObserver",
    "refreshMemoryInfoIfStale",
):
    old_call = f"        {method}();"
    count = source.count(old_call)
    if count == 0:
        print(f"Skipping {method}: no direct call found in pinned source.")
        continue
    if count != 1:
        # Some upstream methods call themselves from internal callbacks. Do not
        # patch ambiguous occurrences; keep the rest of startup instrumentation.
        print(f"Skipping {method}: found {count} call sites; refusing ambiguous patch.")
        continue
    source = source.replace(old_call, wrapped_checkpoint(method))

old_call = "        captureRecentAnrTracesAsync();"
if source.count(old_call) != 1:
    raise SystemExit("Expected exactly one captureRecentAnrTracesAsync call.")
source = source.replace(old_call, "\n".join([
    '        polydockCheckpoint("captureRecentAnrTracesAsync begin", null);',
    old_call,
    '        polydockCheckpoint("onCreate completed", null);',
]))


# Record Activity lifecycle transitions, including the upstream intentional process
# termination in onDestroy. This distinguishes normal teardown from a native crash.
lifecycle_patches = [
    ("""    @Override
    protected void onStart() {
        super.onStart();
        if (!isTestLoopLaunch) {
            startKeepAliveService();
        }
    }
""", """    @Override
    protected void onStart() {
        polydockCheckpoint("onStart entered", null);
        super.onStart();
        if (!isTestLoopLaunch) {
            startKeepAliveService();
        }
        polydockCheckpoint("onStart completed", null);
    }
"""),
    ("""    @Override
    protected void onResume() {
        super.onResume();
        if (!imeDesired && lastImeHeightDp <= 10.0f) {
            applyImmersiveMode();
        }
        browserPanel.onResume();
        pushClipboardHasTextToNative();
    }
""", """    @Override
    protected void onResume() {
        polydockCheckpoint("onResume entered", null);
        super.onResume();
        if (!imeDesired && lastImeHeightDp <= 10.0f) {
            applyImmersiveMode();
        }
        browserPanel.onResume();
        pushClipboardHasTextToNative();
        polydockCheckpoint("onResume completed", null);
    }
"""),
    ("""    @Override
    protected void onPause() {
        browserPanel.onPause();
        releaseHardwareMouseCapture(false);
        super.onPause();
    }
""", """    @Override
    protected void onPause() {
        polydockCheckpoint("onPause entered", null);
        browserPanel.onPause();
        releaseHardwareMouseCapture(false);
        super.onPause();
        polydockCheckpoint("onPause completed", null);
    }
"""),
    ("""    @Override
    protected void onDestroy() {
        browserPanel.destroy();
""", """    @Override
    protected void onDestroy() {
        polydockCheckpoint("onDestroy entered", null);
        browserPanel.destroy();
"""),
    ("""        android.os.Process.killProcess(android.os.Process.myPid());
        System.exit(0);
""", """        polydockCheckpoint("onDestroy intentional process termination; killProcess follows", null);
        android.os.Process.killProcess(android.os.Process.myPid());
        System.exit(0);
"""),
    ("""    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
""", """    public void onWindowFocusChanged(boolean hasFocus) {
        polydockCheckpoint("onWindowFocusChanged hasFocus=" + hasFocus, null);
        super.onWindowFocusChanged(hasFocus);
"""),
]
for old_lifecycle, new_lifecycle in lifecycle_patches:
    if source.count(old_lifecycle) != 1:
        raise SystemExit("Lifecycle source did not match pinned upstream exactly.")
    source = source.replace(old_lifecycle, new_lifecycle)

# Fail the CI patch step if any critical lifecycle marker was not injected.
for marker in (
    'polydockCheckpoint("onStart entered", null);',
    'polydockCheckpoint("onResume entered", null);',
    'polydockCheckpoint("onPause entered", null);',
    'polydockCheckpoint("onDestroy entered", null);',
    'polydockCheckpoint("onDestroy intentional process termination; killProcess follows", null);',
):
    if marker not in source:
        raise SystemExit("Missing required RuStudio lifecycle checkpoint: " + marker)

path.write_text(source, encoding="utf-8")
print(f"Patched {path}")
print("RuStudio startup checkpoints are enabled; ambiguous upstream call sites were left untouched.")
