# PolyDock 3D MCP bridge

## Goal

Expose a small, reviewable set of Blender scene tools to PolyDock's assistant layer. Blender remains the 3D authoring engine; RuStudio remains the Roblox editor/runtime. PolyDock coordinates project access and asset handoff.

## Current implementation

- `BlenderToolPolicy` defines the Android-side allowlist and validates arguments.
- `McpToolCatalog` publishes MCP tool schemas.
- `McpRequestDispatcher` handles JSON-RPC `initialize`, `ping`, `tools/list`, and `tools/call`.
- `BlenderBridgeClient` connects only to `127.0.0.1:8765` using line-delimited JSON.
- `integrations/blender_addon/polydock_bridge.py` is a Blender add-on that binds only to loopback, queues requests, and runs Blender API operations from Blender's main-thread timer.
- Initial tools: `scene.inspect`, `object.create_primitive`, `object.set_transform`, `object.duplicate`, and `object.delete`.
- Delete requires an explicit `confirm: true`; unknown tools and arguments are rejected.

## Security model

The upstream Blender Lab MCP server documents that it can execute LLM-generated Python without guards in place to protect user data. PolyDock does not expose arbitrary Python, shell commands, eval, file deletion, or unrestricted filesystem paths through this bridge.

The allowlist is enforced on both the Android side and inside the Blender add-on. The app generates a temporary 256-bit pairing token; paste it into the add-on preferences before starting the listener. The token changes when PolyDock restarts. Requests are checked with a constant-time comparison. The add-on listens on IPv4 loopback only. It is intended for same-device communication. Do not change the bind address to `0.0.0.0` or expose the port to a LAN. Request size and wait time are bounded.

## Bridge protocol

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

## MCP protocol

The transport-neutral dispatcher supports:
- `initialize`
- `notifications/initialized`
- `ping`
- `tools/list`
- `tools/call`

It publishes the five allowlisted tools and routes calls through the same validation policy. The app exposes a stateless Streamable HTTP POST endpoint at 127.0.0.1:8766/mcp while the workspace is active. It requires an Authorization: Bearer token and binds only to IPv4 loopback. GET/SSE streaming and stdio are not implemented. The endpoint is not yet connected to Claude Code or another assistant runtime. Do not describe this as a finished end-to-end assistant integration until a real MCP client has completed initialize, tools/list, and tools/call against it.

## Blender Android integration caveat

The add-on is ordinary Blender Python and must be tested against the exact Android Blender build. It is not evidence that a compatible Blender ARM64 Android engine is already bundled in PolyDock. The current app still needs a supported Blender runtime/embedding strategy and on-device validation.

## Roblox asset pipeline

The planned path is Blender export (FBX/OBJ/glTF where supported) -> user-authorized PolyDock project directory -> RuStudio import. Validate scale, axes, mesh/material fidelity, texture references, rigging, and animation on the pinned RuStudio build. Do not claim direct live scene sharing until an actual RuStudio import/bridge API exists.
