# M7 — End-to-End Creative Workstation Integration

## Goal

Turn PolyDock into a verifiable Android-first creative workstation with Blender and RuStudio bundled in one app, followed by a safe assistant workflow. Protocol scaffolding and APK assembly are not equivalent to completed integration.

## M7.0 — Entry gate

- [x] M6 crash blocker cleared by user-reported crash-free device launch.
- [x] CI run #129 passes unit tests, ARM64 APK assembly, ZIP integrity, signature, alignment, and RuStudio payload checks.
- [x] User confirmed build #129 launches and passes their device test on Infinix X6853.
- [ ] Preserve the tested APK/build as rollback baseline.
- [ ] Complete remaining M6 regression matrix and release-signing decision.

## M7.1 — Bundled Blender Android runtime (priority)

- [x] Select a pinned ARM64 Android Blender candidate with Mali-G57 compatibility evidence.
- [x] Record upstream source tag, commit, release asset SHA-256, licensing obligations, and one-APK integration architecture in `docs/M7.2_BLENDER_BUNDLED_RUNTIME.md`.
- [ ] Verify the pinned upstream APK checksum and audit its native/runtime payload in CI.
- [ ] Merge the Blender Activity/SDL Java support, native libraries, runtime assets, manifest declarations, and resources into PolyDock's existing app module.
- [ ] Keep PolyDock as the sole launcher and expose Blender only as an internal workspace action.
- [ ] Do not include a second APK installer, separate Blender package, or runtime download flow.
- [ ] Keep runtime extraction/configuration in PolyDock private storage and preserve user-authorized project-file access.
- [ ] Preserve GPL-3.0 notices and corresponding source for the exact redistributed Blender revision and Android-port changes.

**Acceptance:** one installable PolyDock APK contains both RuStudio and Blender ARM64 runtimes; Blender opens from the PolyDock dashboard on Infinix X6853 / Android 16, initializes Vulkan, renders a viewport, and can create/save/reopen a simple .blend file.

## M7.2 — Blender-to-RuStudio asset workflow

- [ ] Support a documented export/import matrix for formats actually accepted by the pinned RuStudio build.
- [ ] Preserve user-selected SAF project permissions and verified SHA-256 asset staging.
- [ ] Validate scale, axes, mesh, UVs, materials/textures, rigging, and animation where supported.
- [ ] Verify import, save, close, reopen, and asset persistence in RuStudio.
- [ ] Surface unsupported formats and conversion requirements clearly; never silently claim conversion.

**Acceptance:** at least one supported sample asset completes export → verified project-folder staging → RuStudio import → save/reopen on the target device.

## M7.3 — Assistant transport and safety boundary (deferred until Blender)

- [ ] Select and document a real assistant client/runtime compatible with deployment and licensing constraints.
- [ ] Connect it to the existing loopback-only Streamable HTTP MCP endpoint.
- [ ] Verify initialize, tools/list, ping, and tools/call end-to-end from the real client.
- [ ] Keep project context explicitly user-selected and read-only by default.
- [ ] Require explicit user confirmation for destructive or write-capable operations.
- [ ] Add authentication, request-size/time limits, lifecycle cleanup, and tests for malformed/unauthorized requests.
- [ ] Do not add arbitrary shell, eval, generated Python execution, or unrestricted filesystem tools.

**Acceptance:** a real assistant client completes MCP initialize/list/call against the bundled Blender runtime, with unauthorized and disallowed calls rejected.

## M7.4 — Reliability, performance, and release gate

- [ ] Test cold/warm launch, engine switching, background/foreground, process recreation, and permission persistence.
- [ ] Record memory, GPU, thermal, and storage behavior on target ARM64 hardware.
- [ ] Add regression tests for bridge policy, transport auth, asset integrity, and lifecycle state.
- [ ] Produce reproducible debug and signed release builds with checksums and provenance.
- [ ] Publish a compatibility matrix separating verified, partial, and unsupported capabilities.

**Acceptance:** all M7 acceptance criteria above pass on a physical ARM64 Android device; CI success alone is insufficient.

## Non-goals / safety constraints

- No arbitrary code execution through MCP.
- No silent edits to project files.
- No LAN-exposed local bridge listener.
- No claim of live Blender/RuStudio scene sharing without a tested API.
- No second Blender package install or in-app Blender download.
- No claim that Blender is bundled until its native libraries, runtime assets, and Activity are present in the PolyDock APK and pass device tests.

## Delivery order

Bundled Blender → verified Blender-to-RuStudio asset workflow → assistant interoperability → device QA and signed release. Reassess dependencies after each gate; do not claim a downstream feature before its prerequisite is verified.
