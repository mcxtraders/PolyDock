# PolyDock 3D MCP bridge

## Goal

Expose a small, reviewable set of Blender scene tools to PolyDock's assistant layer. Blender remains the 3D authoring engine; RuStudio remains the Roblox editor/runtime. PolyDock coordinates project access and asset handoff.

## Current implementation in this branch

- `BlenderToolPolicy` defines the Android-side allowlist and validates arguments.
- `BlenderBridgeClient` connects only to `127.0.0.1:8765` using line-delimited JSON.
- `integrations/blender_addon/polydock_bridge.py` is a Blender add-on that binds only to loopback, queues requests, and runs Blender API operations from Blender's main-thread timer.
- Initial tools: `scene.inspect`, `object.create_primitive`, `object.set_transform`, `object.duplicate`, and `object.delete`.
- Delete requires an explicit `confirm: true`; unknown tools and arguments are rejected.

## Security model

The upstream Blender Lab MCP server documents that it can execute LLM-generated Python without guards. PolyDock does not expose arbitrary Python, shell commands, eval, file deletion, or unrestricted filesystem paths through this bridge. The allowlist is enforced on both the Android side and inside the Blender add-on.

The add-on listens on IPv4 loopback only. It is intended for same-device communication. Do not change the bind address to `0.0.0.0` or expose the port to a LAN. The request size and wait time are bounded.

## Protocol

One request per TCP connection, UTF-8 JSON followed by a newline:

```json
{"tool":"scene.inspect","arguments":{}}
```

Successful response:

```json
{"ok":true,"result":{"scene":"Scene","object_count":1,"objects":[{"name":"Cube","type":"MESH"}]}}
```

Error response:

```json
{"ok":false,"error":"Tool is not allowlisted"}
```

## MCP host adapter

The tool policy is the boundary for a future MCP host adapter. A compliant MCP transport must map its `tools/list` and `tools/call` requests to this same allowlist; it must not add an arbitrary-code tool. The current Android client is a bridge client/probe, not yet a complete MCP server or an integrated Claude Code connection.

## Blender Android integration caveat

The add-on is ordinary Blender Python and must be tested against the exact Android Blender build. It is not evidence that a compatible Blender ARM64 Android engine is already bundled in PolyDock. The current app still needs a supported Blender runtime/embedding strategy and on-device validation.

## Roblox asset pipeline

The planned path is Blender export (FBX/OBJ/glTF where supported) -> user-authorized PolyDock project directory -> RuStudio import. Validate scale, axes, mesh/material fidelity, texture references, rigging, and animation on the pinned RuStudio build. Do not claim direct live scene sharing until an actual RuStudio import/bridge API exists.
