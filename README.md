# PolyDock

**An Android-first creative-development workstation.**

PolyDock brings 3D creation, Roblox development, and AI-assisted coding into one mobile-first workspace.

## Product direction

- **Platform:** Android ARM64 first.
- **App shell:** Kotlin + Jetpack Compose.
- **3D engine:** Blender ARM64 Android build, subject to a verified packaging and lifecycle strategy.
- **Roblox engine:** RuStudio, the native Rust Roblox Studio alternative.
- **Assistant:** Claude Code in Assistant mode — explain selected code, inspect explicitly selected files, and suggest snippets or diffs. No silent project-file edits or terminal execution.
- **Distribution goal:** One APK, only if native dependencies, licenses, and memory constraints permit it.

## Current implementation

This repository contains the PolyDock Android shell and the first workspace/MCP bridge foundation.

Implemented in the current development branch:
- Compose workspace dashboard.
- Android Storage Access Framework folder picker with persisted user-granted folder access.
- Staged asset import into the selected project folder with size checks, SHA-256 verification, collision-safe naming, and destination re-hashing.
- Explicit ACTION_VIEW handoff of the verified content URI to the pinned RuStudio Activity; RuStudio stages the incoming stream in its private Imports area and signals the editor to open it.
- 3D asset document picker.
- Blender localhost bridge client.
- Blender add-on with a loopback-only socket listener, temporary 256-bit pairing token, and main-thread request queue.
- MCP JSON-RPC dispatcher and typed tool catalog for five Blender scene operations.
- JSON-RPC envelope/parameter validation and dispatcher tests; Android-side and Blender-side allowlists reject arbitrary Python execution.
- CI assembles both ARM64 debug and unsigned release APK variants and verifies the bundled RuStudio native payload in each.

Not yet implemented or verified:
- Blender Android engine bundled into PolyDock.
- RuStudio source-level embedding into the same APK.
- A real Claude Code/Assistant runtime connected to the MCP endpoint; the current endpoint and tool dispatcher are protocol foundations, not a completed assistant.
- A compatible Blender Android runtime; the Blender add-on/client loopback path cannot edit the bundled RuStudio scene.
- Automatic asset format conversion/export and live RuStudio scene API integration.
- Signed release distribution and full on-device stability/performance validation.

## Blender MCP tools

The initial tool set is intentionally limited:
1. `scene.inspect`
2. `object.create_primitive`
3. `object.set_transform`
4. `object.duplicate`
5. `object.delete` (requires explicit confirmation)

No arbitrary Python, shell, unrestricted filesystem, or network-facing scene execution tool is exposed.

The Android dispatcher and loopback Streamable HTTP POST adapter are implemented and covered by protocol-level tests. The endpoint is not yet connected to Claude Code or another assistant runtime, and the current Android app does not bundle Blender. This is not yet a working end-to-end assistant-to-3D-editor pipeline.

## Blender → Roblox workflow

Planned pipeline:
1. Create or edit a model in Blender.
2. Export a supported interchange format (FBX, OBJ, or glTF, subject to the target engine's importer).
3. Place the asset in a user-authorized project directory.
4. Import it into RuStudio.
5. Validate scale, axes, mesh, UVs, materials, rigging, animation, and save/reopen behavior.

This is file-based asset handoff first; direct live scene sharing is not assumed.

## Engineering principles

1. Preserve upstream engine behavior, licenses, and notices.
2. Keep user files behind explicit Android storage permissions.
3. Enforce assistant read-only access at the filesystem/runtime boundary.
4. Avoid arbitrary code execution through MCP tools.
5. Use previews/checkpoints and explicit confirmation for destructive actions.
6. Do not claim an engine or feature is functional until it passes device tests.
7. Test memory, GPU, thermals, ABI, packaging, and recovery on real ARM64 devices.

## Build prerequisites

- JDK 17
- Android SDK platform 36 and Build Tools 36.0.0
- Gradle 8.13
- Python 3 for Blender add-on syntax validation

The CI workflow installs Gradle and Android SDK packages. A Gradle wrapper has not yet been added.

## Development plan

- **M0/M1:** Android foundation and CI.
- **M2:** Workspace and user-authorized file access.
- **M3:** Blender bridge + MCP protocol core; validate against a compatible Android Blender build.
- **M4:** RuStudio packaging/lifecycle and GPL-3.0 audit.
- **M5:** Verified asset exchange and RuStudio file handoff implemented in code; format conversion, broad format compatibility, and physical-device QA remain pending.
- **M5.3:** Verified asset handoff into RuStudio via its supported ACTION_VIEW import path; CI and user-reported device launch passed.
- **M5.4:** MCP JSON-RPC validation and protocol test coverage; end-to-end assistant and Blender runtime remain separate integration gates.
- **M6:** ARM64 APK packaging, ZIP integrity, debug-signature, and alignment checks pass in CI. The user confirmed the previously observed crash is cleared on the Infinix X6853; broader regression QA and release signing remain pending.
- **M7:** End-to-end assistant + supported 3D runtime + verified Blender-to-RuStudio asset workflow. See `docs/M7_END_TO_END_WORKSTATION.md`; each integration has explicit device acceptance gates and is not considered complete from protocol tests alone.

See `docs/architecture/overview.md`, `docs/architecture/mcp-3d-bridge.md`, `docs/compatibility/engine-integration-status.md`, and `docs/licensing/README.md`.
