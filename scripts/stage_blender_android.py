#!/usr/bin/env python3
"""Stage a checksum-pinned Blender Android APK payload into PolyDock's app module.

Only the ARM64 native libraries and the upstream Blender runtime ZIP are copied.
The Blender APK itself is never embedded or installed as a second application.
"""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import shutil
import zipfile
from pathlib import Path

EXPECTED_SHA256 = "0ab0d8455f05c927a8cdeed0426171a2222a9ae98d01768f62287507f2748e1b"
RELEASE_TAG = "v5.3.0-android.20261130"
SOURCE_COMMIT = "ee5957e36dc9330f84fa0b8569748f98b05233d9"
ABI_PREFIX = "lib/arm64-v8a/"
REQUIRED_LIBS = {
    "libblender.so",
    "libpython3.13.so",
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
    parser.add_argument("--python-launcher", required=True, type=Path)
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
        runtime_candidates = sorted(
            name for name in names
            if Path(name).name.startswith("blender_runtime") and name.lower().endswith(".zip")
        )

        # Some published APKs contain the extracted runtime tree directly under
        # assets/extract/<version>/ instead of the runtime ZIP used by the source
        # packaging script. Repack that exact tree into the asset name expected by
        # the pinned BlenderActivity. Strip only the assets/extract/<version> root.
        runtime_tree_prefix = None
        if len(runtime_candidates) == 1:
            with apk.open(runtime_candidates[0]) as source:
                runtime_bytes = source.read()
        elif len(runtime_candidates) == 0:
            prefixes = sorted({
                "/".join(name.split("/")[:3]) + "/"
                for name in names
                if name.startswith("assets/extract/") and len(name.split("/")) >= 4
            })
            valid_prefixes = []
            for prefix in prefixes:
                tree_names = [name[len(prefix):] for name in names if name.startswith(prefix)]
                if (
                    any(name.startswith("datafiles/") for name in tree_names)
                    and any(name.startswith("scripts/") for name in tree_names)
                    and any(name.startswith("python/lib/python3.13/") for name in tree_names)
                ):
                    valid_prefixes.append(prefix)
            if len(valid_prefixes) != 1:
                runtime_related = [name for name in sorted(names) if name.startswith("assets/extract/")][:120]
                raise SystemExit(
                    "No single extracted Blender runtime tree found under assets/extract/<version>/. "
                    f"Valid roots: {valid_prefixes}. Extract entries: {runtime_related}"
                )
            runtime_tree_prefix = valid_prefixes[0]
            buffer = io.BytesIO()
            with zipfile.ZipFile(buffer, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as runtime_zip:
                for entry in sorted(names):
                    if entry.startswith(runtime_tree_prefix) and not entry.endswith("/"):
                        relative = entry[len(runtime_tree_prefix):]
                        if relative:
                            runtime_zip.writestr(relative, apk.read(entry))
            runtime_bytes = buffer.getvalue()
        else:
            raise SystemExit(f"Ambiguous Blender runtime ZIPs in APK: {runtime_candidates}")

        native_entries = sorted(
            name for name in names
            if name.endswith(".so") and (
                name.startswith(ABI_PREFIX) or "/arm64-v8a/" in name
            )
        )
        native_names = {Path(name).name for name in native_entries}
        missing = REQUIRED_LIBS - native_names
        if missing:
            raise SystemExit(f"Missing required ARM64 native libraries: {sorted(missing)}")
        if not native_entries:
            raise SystemExit("No ARM64 native libraries found in Blender APK")

        if not args.python_launcher.is_file() or args.python_launcher.stat().st_size == 0:
            raise SystemExit(f"Python launcher is missing or empty: {args.python_launcher}")

        for entry in native_entries:
            destination = native_out / Path(entry).name
            with apk.open(entry) as source, destination.open("wb") as target:
                shutil.copyfileobj(source, target)

        launcher_name = "libpython3_13_bin.so"
        shutil.copy2(args.python_launcher, native_out / launcher_name)
        native_names.add(launcher_name)

        runtime_path = assets_out / "blender_runtime.zip"
        runtime_path.write_bytes(runtime_bytes)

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
        "runtime_archive_source": runtime_candidates[0] if runtime_candidates else runtime_tree_prefix,
        "runtime_archive": "blender_runtime.zip",
        "runtime_archive_bytes": runtime_path.stat().st_size,
    }
    (assets_out / "blender-runtime.json").write_text(
        json.dumps(metadata, indent=2) + "\n", encoding="utf-8"
    )
    print(json.dumps(metadata, indent=2))


if __name__ == "__main__":
    main()
