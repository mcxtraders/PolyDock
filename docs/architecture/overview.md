# PolyDock architecture

## Layers

- Presentation: Compose workspace, engine status, SAF project selection, asset selection, bridge health.
- Application: workspace orchestration and MCP request dispatch.
- Domain: project, asset, engine, and assistant contracts.
- Platform/data: Storage Access Framework grants, local bridge socket, lifecycle, and planned Room metadata.
- Engine adapters: Blender loopback add-on, RuStudio integration adapter, and assistant boundary.

## Implemented integration pieces

| Component | Current responsibility |
|---|---|
| Workspace UI | Select a user-authorized project folder and an asset document |
| BlenderToolPolicy | Allowlist tool names and validate argument types/ranges |
| McpToolCatalog | Publish JSON schemas for the supported scene tools |
| McpRequestDispatcher | Handle MCP JSON-RPC initialize, ping, tools/list, and tools/call |
| BlenderBridgeClient | Send one line-delimited JSON request to 127.0.0.1:8765 |
| PolyDock Blender add-on | Process requests on Blender's main thread and return results |

The dispatcher is transport-neutral. A compliant stdio or Streamable HTTP transport and an in-app assistant connection are not yet implemented.

## Proposed engine contracts

| Contract | Responsibility |
|---|---|
| ProjectBridge | Open and coordinate user-authorized projects |
| FileBridge | Access files through granted Android permissions |
| AssetBridge | Exchange supported assets and metadata |
| ContextBridge | Provide explicitly selected context to the assistant |
| EventBridge | Deliver engine lifecycle/task events |
| RecoveryBridge | Save recoverable state and surface failures |

## Blender tool safety

Only these operations are exposed: scene inspection, primitive creation, object transform, object duplication, and explicitly confirmed object deletion. The Android policy and Blender add-on both reject unknown tools and arguments. Arbitrary Python/eval and shell execution are intentionally excluded.

The Blender add-on binds only to IPv4 loopback. Do not expose its port on a LAN. See `mcp-3d-bridge.md` for protocol and limitations.

## Lifecycle

Only one heavyweight 3D/editor engine should own the active rendering session until device tests prove concurrent operation is safe. Inactive engines should release or suspend rendering resources where supported.

## Assistant boundary

Read-only by default: explain code, inspect user-selected files, and propose diffs. No automatic project-file edits, shell execution, or silent expansion of file access. Enforce this in the integration boundary, not only in UI copy.

## Single APK

A goal, not a proven capability. Audit ABI, Android API level, native dependencies, packaging, and redistribution rights. An installer that downloads separate APKs does not meet the goal.
