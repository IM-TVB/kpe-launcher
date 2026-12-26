# KPE Club — Open Source Projects

This repository contains the MIT-licensed source of:

- **KPE-Launcher/** — KPE Launcher (JavaFX 21 / Java 17, Windows x64 & x86), including the build scripts, Inno Setup installer definition, and SignPath signing workflow (`.github/workflows/release.yml`, `.signpath/artifact-configuration.xml`).
- **KPE-Client-1.16.5/** — KPE Client Fabric mod for Minecraft 1.16.5.
- **KPE-Client-1.21.11/** — KPE Client Fabric mod for Minecraft 1.21.11.

All three projects are licensed under the MIT License (see `LICENSE` in each folder).

## Building

See `KPE-Launcher/README.md` for full build instructions. Quick start (Windows x64):

```bat
cd KPE-Launcher
build-win64.bat
```

## Code signing policy

Free code signing provided by SignPath.io, certificate by SignPath Foundation.

- **Maintainers / Authors:** KPE Club maintainers with write access to this repository.
- **Reviewers:** Project maintainers review all changes from non-committers before merge.
- **Approvers:** Designated KPE Club maintainers approve each release signing request after verifying build provenance and release contents.
- **Signed artifacts:** Official Windows installer executables (`KPE-Launcher-Setup-*-x64.exe`, `KPE-Launcher-Setup-*-x86.exe`) built from this repository by GitHub Actions on GitHub-hosted runners.
- **Privacy:** Launcher settings are stored locally in `%APPDATA%\.kpelauncher` and game files in `%APPDATA%\.minecraft`. No telemetry is collected. See `KPE-Launcher/PRIVACY.md`.
- **Reporting:** Report suspected compromise or unauthorized signing requests privately to the KPE Club maintainers.
