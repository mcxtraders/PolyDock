#!/usr/bin/env python3
"""Stage a checksum-pinned Blender Android APK payload into PolyDock's app module.

Only the ARM64 native libraries and the upstream Blender runtime ZIP are copied.
The Blender APK itself is never embedded or installed as a second application.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import shutil
import zipfile
from pathlib import Path

EXPECTED_SHA256 = "0ab0d8455f05c927a8cdeed0426171a2222a9ae98d01768f62287507f2748e1b"
RELEASE_TAG = "v5.3.0-android.20261130"
SOURCE_COMMIT = "ee5957e36dc9330f84fa0b8569748f98b05233d9"
ABI_PREFIX = "lib/arm64-v8a/"
RUNTIME_ENTRY = "assets/blender_runtime.zip"
REQUIRED_LIBS = {
    "libblender.so",
    "libpython3_13_bin.so",
    "libc++_shared.so",
}


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()

    actual = sha256(args.apk)
    if actual != EXPECTED_SHA256:
        raise SystemExit(
            f"Blender APK checksum mismatch: expected {EXPECTED_SHA256}, got {actual}"
        )

    native_out = args.output / "jniLibs" / "arm64-v8a"
    assets_out = args.output / "assets"
    native_out.mkdir(parents=True, exist_ok=True)
    assets_out.mkdir(parents=True, exist_ok=True)

    with zipfile.ZipFile(args.apk) as apk:
        corrupt = apk.testzip()
        if corrupt:
            raise SystemExit(f"Corrupt Blender APK entry: {corrupt}")

        names = set(apk.namelist())
        if RUNTIME_ENTRY not in names:
            raise SystemExit(f"Missing required Blender runtime asset: {RUNTIME_ENTRY}")

        native_entries = sorted(
            name for name in names
            if name.startswith(ABI_PREFIX) and name.endswith(".so")
        )
        native_names = {Path(name).name for name in native_entries}
        missing = REQUIRED_LIBS - native_names
        if missing:
            raise SystemExit(f"Missing required ARM64 native libraries: {sorted(missing)}")
        if not native_entries:
            raise SystemExit("No ARM64 native libraries found in Blender APK")

        for entry in native_entries:
            destination = native_out / Path(entry).name
            with apk.open(entry) as source, destination.open("wb") as target:
                shutil.copyfileobj(source, target)

        runtime_path = assets_out / "blender_runtime.zip"
        with apk.open(RUNTIME_ENTRY) as source, runtime_path.open("wb") as target:
            shutil.copyfileobj(source, target)

    with zipfile.ZipFile(runtime_path) as runtime:
        corrupt = runtime.testzip()
        if corrupt:
            raise SystemExit(f"Corrupt Blender runtime entry: {corrupt}")
        runtime_names = runtime.namelist()
        required_prefixes = ("datafiles/", "scripts/", "python/lib/python3.13/")
        missing_prefixes = [
            prefix for prefix in required_prefixes
            if not any(name.startswith(prefix) for name in runtime_names)
        ]
        if missing_prefixes:
            raise SystemExit(f"Blender runtime ZIP is incomplete: {missing_prefixes}")

    metadata = {
        "engine": "Blender",
        "version": "5.3.0",
        "release_tag": RELEASE_TAG,
        "source_commit": SOURCE_COMMIT,
        "source_apk_sha256": actual,
        "abi": "arm64-v8a",
        "native_libraries": sorted(native_names),
        "runtime_archive": "blender_runtime.zip",
        "runtime_archive_bytes": runtime_path.stat().st_size,
    }
    (assets_out / "blender-runtime.json").write_text(
        json.dumps(metadata, indent=2) + "\n", encoding="utf-8"
    )
    print(json.dumps(metadata, indent=2))


if __name__ == "__main__":
    main()
