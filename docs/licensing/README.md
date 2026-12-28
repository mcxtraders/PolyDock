# Licensing and redistribution audit

PolyDock must not bundle upstream components until their licenses, dependency licenses, trademarks, and redistribution terms have been reviewed.

For every component:
1. Pin an exact release or commit.
2. Record the project license and all relevant dependency licenses.
3. Identify source-distribution, notice, attribution, and modification obligations.
4. Confirm whether Android binary redistribution and single-APK bundling are permitted.
5. Keep proprietary services and credentials out of the repository.
6. Document any required source offers, notices, or build scripts.

A public repository or downloadable APK does not automatically grant redistribution rights. Claude Code and related Anthropic services must not be assumed redistributable or embeddable; verify the current official terms and supported integration model before implementation.

This document is an engineering checklist, not legal advice.
