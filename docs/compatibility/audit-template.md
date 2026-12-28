# Engine compatibility audit

For each upstream engine, record:
- Repository URL and exact commit/tag
- License and dependency licenses
- Android build steps; min/target SDK
- Supported ABIs, especially arm64-v8a
- NDK/C++ runtime and native dependencies
- Rendering backend and GPU requirements
- Storage and SAF assumptions
- Activity/Service/process lifecycle assumptions
- Network/account requirements
- APK size and packaging conflicts
- Redistribution/modification rights
- Reproducible build and device test procedure

Acceptance: build from a pinned revision, launch on ARM64 Android, survive pause/resume, use authorized storage, and pass save/reopen.

Initial test target: Android 16, ARM64, 8 GB RAM, Mali-G57-class GPU. This is not a confirmed minimum hardware requirement.
