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
- Android-side and Blender-side allowlists; arbitrary Python execution is not exposed.
- Unit tests for the Blender tool safety policy.

Not yet implemented or verified:
- Blender Android engine bundled into PolyDock.
- RuStudio source-level embedding into the same APK.
- Full MCP transport endpoint and connected assistant runtime.
- Automatic asset format conversion/export and live RuStudio scene API integration.
- End-to-end validation of imported file formats and editor behavior on a physical Android device.
- Claude Code service integration.
- Single-APK release and on-device stability.

## Blender MCP tools

The initial tool set is intentionally limited:
1. `scene.inspect`
2. `object.create_primitive`
3. `object.set_transform`
4. `object.duplicate`
5. `object.delete` (requires explicit confirmation)

No arbitrary Python, shell, unrestricted filesystem, or network-facing scene execution tool is exposed.

The Android dispatcher is transport-neutral. A compliant stdio or Streamable HTTP MCP adapter and the internal assistant connection are still required before this can be called a complete end-to-end MCP integration.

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
- **M5.3:** Open the verified SAF destination URI in RuStudio using its supported ACTION_VIEW import path; CI build validation required.
- **M6:** Single-APK packaging, device QA, release readiness.

See `docs/architecture/overview.md`, `docs/architecture/mcp-3d-bridge.md`, `docs/compatibility/engine-integration-status.md`, and `docs/licensing/README.md`.
