# PolyDock architecture

## Layers
- Presentation: Compose screens, navigation, accessibility, and UI state.
- Application: workspace use cases and orchestration.
- Domain: project, asset, engine, and assistant contracts.
- Platform/data: Storage Access Framework, file operations, lifecycle, and planned Room metadata.
- Engine adapters: RuStudio, Blender, and assistant boundaries.

## Proposed integration contracts
| Contract | Responsibility |
|---|---|
| ProjectBridge | Open and coordinate user-authorized projects |
| FileBridge | Access files through granted Android permissions |
| AssetBridge | Exchange supported assets and metadata |
| ContextBridge | Provide explicitly selected context to the assistant |
| EventBridge | Deliver engine lifecycle/task events |
| RecoveryBridge | Save recoverable state and surface failures |

These are design contracts, not implemented APIs.

## Lifecycle
Only one heavyweight 3D/editor engine should own the active rendering session until device tests prove concurrent operation is safe. Inactive engines should release or suspend rendering resources where supported.

## Assistant boundary
Read-only by default: explain code, inspect user-selected files, and propose diffs. No automatic edits, shell execution, or silent expansion of file access. Enforce this in the integration boundary, not only in UI copy.

## Single APK
A goal, not a proven capability. Audit ABI, Android API level, native dependencies, packaging, and redistribution rights. An installer that downloads separate APKs does not meet the goal.
