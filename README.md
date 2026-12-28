# PolyDock

**A unified Android creative-development workstation.**

PolyDock is an Android-first workspace concept bringing 3D creation, Roblox development, and code assistance into one mobile-first application.

## Project direction

- **Platform:** Android (ARM64)
- **App stack:** Kotlin, Jetpack Compose, Android SDK, and native integration where required
- **Primary modules:** RuStudio, Blender for Android, and an in-app coding assistant experience
- **Assistant mode:** Explain selected code, analyze user-selected files, and suggest snippets or diffs. No automatic project-file changes or terminal execution.
- **Distribution goal:** A single installable APK, subject to engine compatibility and licensing review.

## Current phase

**M0/M1 — Foundation and feasibility scaffold.**

This repository starts with the Android shell and architecture documentation. The creative engines are not yet embedded, and no feature should be considered functional until it is implemented and tested on-device.

## Engineering principles

1. Preserve upstream engine behavior and licenses.
2. Keep user files under explicit Android storage permissions and user consent.
3. Enforce assistant read-only access at the filesystem/runtime boundary.
4. Avoid fake performance metrics or placeholder controls presented as working features.
5. Validate memory, GPU, native ABI, packaging, and recovery behavior on real ARM64 devices.

## Planned integration areas

- **RuStudio:** Android-compatible Rust-based development environment.
- **Blender:** ARM64 Android 3D creation and rendering integration; embedding strategy remains under investigation.
- **Assistant:** Read-only code analysis and patch suggestions. Runtime availability and redistribution rights must be verified before integration.

## Build prerequisites

- JDK 17
- Android SDK (compile/target SDK 36)
- Android NDK with arm64-v8a support
- Gradle 8.13 or compatible wrapper

The Gradle wrapper is not included in this initial scaffold. Generate it with an installed Gradle 8.13 distribution before using ./gradlew.

## Status

Blueprint and scaffold only. No APK release is available yet. See docs/architecture/overview.md, docs/compatibility/audit-template.md, and docs/licensing/README.md.
