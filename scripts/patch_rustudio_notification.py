#!/usr/bin/env python3
"""Guarantee RuStudio's foreground notification always has a valid small icon."""
from pathlib import Path
import sys

path = Path(sys.argv[1])
source = path.read_text(encoding="utf-8")

old = """        int icon = getApplicationInfo().icon;
        if (icon != 0) {
            b.setSmallIcon(icon);
        }
"""
new = """        int icon = getApplicationInfo().icon;
        // PolyDock's application icon may be absent in an embedded-engine build.
        // Android rejects startForeground notifications without a valid small icon.
        b.setSmallIcon(icon != 0 ? icon : android.R.drawable.stat_notify_sync);
"""
if source.count(old) != 1:
    raise SystemExit("Expected exactly one optional application-icon block in KeepAliveService.java; refusing an ambiguous patch.")

source = source.replace(old, new)

if "b.setSmallIcon(icon != 0 ? icon : android.R.drawable.stat_notify_sync);" not in source:
    raise SystemExit("Foreground notification fallback icon was not installed.")
if 'new Notification.Builder(this, CHANNEL_ID)' not in source:
    raise SystemExit("Expected channel-aware Notification.Builder on Android 8+.")
if 'nm.createNotificationChannel(ch)' not in source:
    raise SystemExit("Expected notification channel creation in KeepAliveService.")

path.write_text(source, encoding="utf-8")
print(f"Patched {path}: guaranteed non-zero small icon with Android system fallback.")
