# M5 — Blender ↔ RuStudio asset pipeline

## M5 goal

Provide a safe, inspectable file-based asset handoff between Blender and RuStudio. PolyDock owns the handoff, metadata, validation, and user-authorized storage access. It does not assume a live shared scene or an undocumented RuStudio importer API.

## Current baseline

- The workspace has a Storage Access Framework project-folder grant and a generic asset picker.
- Blender has an allowlisted loopback scene bridge; arbitrary Python execution is not exposed.
- RuStudio is packaged as a separate NativeActivity, but first-launch/editor behavior still requires physical-device QA.
- Automatic asset export/import is not yet complete.

## M5 implementation slices

### M5.1 — portable asset contract (current)

- Define a versioned manifest for one asset payload.
- Record format, payload filename/size/hash, creation time, unit scale, axis convention, and sidecar texture names.
- Validate metadata before handoff.
- Reject path traversal, mismatched extensions, invalid hashes, duplicate texture names, unsupported schema versions, and oversized payloads.
- Unit tests cover the manifest validation rules.

### M5.2 — package and integrity layer

- Prefer a self-contained GLB payload for the first automated path when the selected RuStudio build can import it.
- Support OBJ only as a coordinated OBJ + MTL + texture set; FBX remains capability-gated.
- Copy through user-granted SAF URIs; never assume raw filesystem paths.
- Compute SHA-256 while streaming, enforce the configured size ceiling, and write to a temporary destination before finalizing.
- Never overwrite an existing asset silently.

### M5.3 — Blender export handoff

- Add an explicit export action in the Blender add-on.
- Export only the active/selected objects after user confirmation.
- Include a manifest and all required sidecars.
- Validate output metadata and integrity before presenting it to PolyDock.
- Keep export operations bounded and report unsupported modifiers/material features.

### M5.4 — RuStudio import adapter

- Audit the pinned RuStudio importer and supported formats before implementing an adapter.
- Use only a documented/verified import path.
- If an import API is absent, keep a user-driven file handoff and clearly label the limitation; do not fake a successful import.
- Validate the imported scene by inspecting object count, transforms, materials, and save/reopen behavior.

### M5.5 — round-trip QA

- Test geometry, scale, axes, UVs, textures/materials, rigs, animation, and project save/reopen.
- Record format-specific limitations and test results on a physical ARM64 device.
- Do not mark M5 complete based on packaging or unit tests alone.

## Interchange format policy

| Format | Policy |
|---|---|
| GLB | Preferred first candidate: one binary file can carry mesh data, materials, and embedded textures. RuStudio importer support must be verified first. |
| OBJ + MTL + textures | Fallback for static meshes when all sidecar files are kept together. No native rig/animation pipeline is assumed. |
| FBX | Capability-gated; importer availability and material/rig fidelity must be proven against the pinned RuStudio build. |

No format is considered import-ready until the exact RuStudio build successfully imports a sample asset and survives save/reopen.

## Manifest schema v1

- schemaVersion: integer, currently 1.
- assetId: stable local identifier.
- displayName: user-facing name.
- format: GLB, FBX, or OBJ.
- fileName: payload filename only; no directory components.
- fileSizeBytes: expected payload length.
- sha256: SHA-256 hex digest.
- createdAtEpochMillis: creation timestamp.
- unitScaleToMeters: source-unit conversion factor.
- forwardAxis and upAxis: signed axis labels; dimensions must differ.
- textureFiles: optional unique sidecar texture filenames.

The validator checks manifest metadata. It does not parse GLB/FBX/OBJ bytes, prove texture presence, or verify the digest against the actual file; those belong to M5.2.

## Security and reliability rules

- Use SAF-granted URIs and persisted permissions; do not accept arbitrary paths from MCP.
- Keep file operations within the selected project tree.
- Enforce file-size limits before allocating memory; stream large payloads.
- Verify SHA-256 after copying.
- Use temporary files and atomic rename where the document provider supports it; otherwise use a recoverable staging folder and verify final bytes.
- Treat filenames and manifest contents as untrusted input.
- Do not execute scripts or macros from imported assets.
- Ask before replacing, deleting, or importing into a project.
- Report unsupported features instead of silently dropping them.

## Exit criteria

M5 is complete only when Blender can produce a manifest-backed asset package, PolyDock can transfer and verify it through SAF, RuStudio can import it through a verified path, and a round-trip device test confirms usable results.
