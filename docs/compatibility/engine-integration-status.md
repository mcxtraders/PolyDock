# Engine integration status

Last reviewed: 2026-12-29

## PolyDock shell

- Android Kotlin/Jetpack Compose starter shell exists.
- ARM64 is the only configured ABI.
- The CI workflow assembles ARM64 debug and unsigned release APKs and checks that each contains the pinned RuStudio native payload. Release signing is not configured.
- The CI-built ARM64 debug APK includes the pinned RuStudio Android NativeActivity, its Rust shared library, the Android C++ runtime, resource payload, and GPL-3.0 license text. This is a separate Activity packaged inside the same APK, not a Blender runtime.

## RuStudio

Official upstream: https://github.com/rustudio-org/rustudio

- Native Rust Roblox Studio alternative with Android support.
- Android build is a NativeActivity loading a Rust cdylib, not a documented Android UI library.
- The pinned Android NativeActivity and native runtime are source-built and packaged into the PolyDock APK by CI. This is a same-APK separate-Activity integration, not a merged UI/library embedding.
- Upstream is GPL-3.0. Review source and dependency notices and determine the distribution model before bundling or modifying it.
- PolyDock's asset handoff is file-based, not live engine embedding. The pinned RuStudio Activity accepts ACTION_VIEW content URIs, copies the selected stream into its private Imports area, and signals the native editor to open that staged path. PolyDock now offers this handoff after a verified SAF import.

## Blender

- Blender provides a Python API for modeling, animation, and import/export.
- The Blender Lab MCP project uses a Blender add-on plus a separate MCP server process over a TCP socket.
- The upstream MCP server warns that its unrestricted generated-Python execution has no guard protecting user data.
- PolyDock's initial bridge uses a separate allowlisted command protocol, with JSON-RPC envelope and parameter validation covered by unit tests.
- No Blender engine is currently bundled in this repository; therefore the current Android app cannot provide a working in-app Blender scene-editing endpoint. The add-on's loopback path still needs a compatible Blender runtime or a redesigned, explicitly authenticated transport.

## Asset import integrity

The PolyDock shell stages selected assets in its private cache, verifies the observed byte count against provider metadata when available, computes SHA-256, and copies the staged bytes into the user-selected project folder. It then reopens the destination and verifies both size and SHA-256. Existing names are preserved by generating a numbered collision-safe filename; the importer creates a new document rather than opening an existing document for overwrite. Imports are capped at 2 GiB and temporary staging files are deleted after success or failure. After verification, the user can explicitly open the resulting content URI in the pinned RuStudio Activity. RuStudio's ACTION_VIEW handler copies the stream into its private Imports area and signals the editor to open it. This is a real file-based handoff; it does not convert formats, guarantee that every file type is supported, or provide live scene embedding.

## Device validation required

1. Build and install PolyDock debug APK on ARM64 Android.
2. Confirm SAF folder grant survives process restart.
3. Install/enable the PolyDock Blender add-on in the chosen Android Blender build.
4. Verify loopback socket availability and Blender main-thread request processing.
5. Create, transform, duplicate, inspect and explicitly confirm deletion of a test object.
6. Export FBX/OBJ/glTF and import into the pinned RuStudio version.
7. Verify materials, UVs, scale, axes, rigs, animations, and project save/reopen.
8. Record memory, GPU use, thermal behavior, background/foreground recovery, and crash logs.

CI build/payload checks are not substitutes for physical-device validation. Until the listed tests pass and an actual assistant client completes MCP initialize/list/call against a supported Blender runtime, MCP editing and end-to-end assistant integration remain unverified. The current APK packages PolyDock plus RuStudio, but not Blender; the release APK is unsigned.
