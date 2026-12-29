# Engine integration status

Last reviewed: 2026-12-29

## PolyDock shell

- Android Kotlin/Jetpack Compose starter shell exists.
- ARM64 is the only configured ABI.
- The current CI workflow assembles a debug APK.
- No third-party engine is bundled in the shell at this point.

## RuStudio

Official upstream: https://github.com/rustudio-org/rustudio

- Native Rust Roblox Studio alternative with Android support.
- Android build is a NativeActivity loading a Rust cdylib, not a documented Android UI library.
- A same-APK integration requires a source-level packaging/lifecycle investigation; simply launching its APK or copying its binary does not embed it.
- Upstream is GPL-3.0. Review source and dependency notices and determine the distribution model before bundling or modifying it.
- PolyDock's first asset exchange path is file-based import/export, not live engine embedding.

## Blender

- Blender provides a Python API for modeling, animation, and import/export.
- The Blender Lab MCP project uses a Blender add-on plus a separate MCP server process over a TCP socket.
- The upstream MCP server warns that its unrestricted generated-Python execution has no guard protecting user data.
- PolyDock's initial bridge uses a separate allowlisted command protocol and must be validated against the exact Blender Android build.
- No Blender engine is currently bundled in this repository.

## Asset import integrity

The PolyDock shell now stages selected assets in its private cache, verifies the observed byte count against provider metadata when available, computes SHA-256, and copies the staged bytes into the user-selected project folder. It then reopens the destination and verifies both size and SHA-256. Existing names are preserved by generating a numbered collision-safe filename; the importer creates a new document rather than opening an existing document for overwrite. Imports are capped at 2 GiB and temporary staging files are deleted after success or failure. This is file handoff only: it does not convert formats or invoke a RuStudio import API.

## Device validation required

1. Build and install PolyDock debug APK on ARM64 Android.
2. Confirm SAF folder grant survives process restart.
3. Install/enable the PolyDock Blender add-on in the chosen Android Blender build.
4. Verify loopback socket availability and Blender main-thread request processing.
5. Create, transform, duplicate, inspect and explicitly confirm deletion of a test object.
6. Export FBX/OBJ/glTF and import into the pinned RuStudio version.
7. Verify materials, UVs, scale, axes, rigs, animations, and project save/reopen.
8. Record memory, GPU use, thermal behavior, background/foreground recovery, and crash logs.

Until these tests pass, MCP editing, engine embedding, and single-APK distribution remain integration targets rather than released capabilities.
