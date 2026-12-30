# M7 — End-to-End Creative Workstation Integration

## Goal

Turn the existing PolyDock shell and protocol foundations into a verifiable Android-first workflow connecting user-authorized project files, a supported 3D authoring runtime, RuStudio asset handoff, and an assistant client. Do not describe protocol scaffolding as a completed integration.

## M7.0 — Entry gate

- [x] M6 crash blocker cleared by user-reported crash-free device launch.
- [x] CI run #122 passes APK integrity, signature, and ARM64 packaging checks.
- [ ] Complete M6 regression matrix and release-signing decision.
- [ ] Preserve current known-good APK/build as rollback baseline.

## M7.1 — Assistant transport and safety boundary

- [ ] Select and document a real assistant client/runtime compatible with the project's deployment and licensing constraints.
- [ ] Connect it to the existing loopback-only Streamable HTTP MCP endpoint.
- [ ] Verify initialize, tools/list, ping, and tools/call end-to-end from the real client.
- [ ] Keep project context explicitly user-selected and read-only by default.
- [ ] Require explicit user confirmation for destructive or write-capable operations.
- [ ] Add authentication, request-size/time limits, lifecycle cleanup, and tests for malformed/unauthorized requests.
- [ ] Do not add arbitrary shell, eval, generated Python execution, or unrestricted filesystem tools.

**Acceptance:** a real assistant client completes MCP initialize/list/call against a live supported engine, with unauthorized and disallowed calls rejected.

## M7.2 — Supported 3D runtime integration

- [ ] Choose and pin a Blender ARM64 Android build compatible with the target Android API and device.
- [ ] Verify redistribution terms, native dependencies, ABI, packaging size, and memory requirements before bundling.
- [ ] Establish a supported runtime lifecycle/launch contract; do not assume the current Blender add-on can connect to an engine that is not installed.
- [ ] Verify loopback bridge connectivity from the actual Blender runtime.
- [ ] Exercise inspect, create primitive, transform, duplicate, and confirmed delete.
- [ ] Add engine availability/health state and recoverable failure reporting to PolyDock.

**Acceptance:** the selected Blender runtime opens on the target device and executes the allowlisted bridge operations. If bundling is not viable, document a supported external-runtime mode rather than claiming a single-APK engine.

## M7.3 — Blender-to-RuStudio asset workflow

- [ ] Support a documented export/import matrix for formats actually accepted by the pinned RuStudio build.
- [ ] Preserve user-selected SAF project permissions and verified SHA-256 asset staging.
- [ ] Validate scale, axes, mesh, UVs, materials/textures, rigging, and animation where supported.
- [ ] Verify import, save, close, reopen, and asset persistence in RuStudio.
- [ ] Surface unsupported formats and conversion requirements clearly; never silently claim conversion.

**Acceptance:** at least one supported sample asset completes export → verified project-folder staging → RuStudio import → save/reopen on the target device.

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
- No claim that Blender is bundled until the actual runtime and its dependencies are present in the APK and pass device tests.

## Delivery order

M7.1 security and real-client interoperability → M7.2 supported 3D runtime → M7.3 verified asset workflow → M7.4 device QA and signed release. Reassess dependencies after each gate; do not start a downstream claim before its prerequisite is verified.
