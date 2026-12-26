# Security Policy & Architecture (v2.2.109)

## Supported Versions

| Version | Supported          |
| ------- | ------------------ |
| 2.2.109   | :white_check_mark: |
| < 2.2.109 | :x:                |

## Security Controls & Honest Threat Model

### 1. Authenticated & Hash-Verified Updates (`LauncherUpdater.java`)
- **Mandatory Authenticode Verification**: Every update installer `.exe` (whether auto-downloaded or selected manually) is verified via `Get-AuthenticodeSignature` (`Status == Valid` and pinned certificate thumbprint / publisher subject).
- **Isolated Update Staging & SHA-256**: Online updates are downloaded over HTTPS into `%APPDATA%\.kpelauncher\updates\` and checked against the manifest SHA-256 digest.

### 2. Modpack & Mod Isolation (`ModpackImporter.java`, `ModInstaller.java`)
- **Per-Modpack Isolated Instances**: Each `.mrpack` modpack is imported into its own `%APPDATA%\.kpelauncher\instances\<id>` folder so modpacks cannot overwrite `.minecraft` worlds or mix mods.
- **Strict Path Allow-Lists**: `files[].path` only allows `mods/` (`.jar` only), `resourcepacks/`, `shaderpacks/`, and `config/` with mandatory SHA-1 verification and Modrinth CDN host allow-listing (including after HTTP redirects). `overrides/` blocks trailing dots/spaces, executables, `.dll`, and script extensions; `.jar` files are allowed only inside an `overrides/mods/` (or `client-overrides/mods/`) folder, since many packs ship custom mods that are not listed in the index and therefore cannot be hash-verified.

### 3. Supply-Chain & Game File Verification (`GameDownloader.java`, `FabricInstaller.java`, `FpsBoost.java`)
- **Mojang & Loader Libraries**: All game JARs, assets, and Maven-coordinate libraries (Fabric/Quilt) require HTTPS, allow-listed hosts (verified on final redirect URI), and SHA-1 verification.
- **Loader Installers**: Forge and NeoForge installers require a valid `.sha1` checksum from Maven before `java -jar` runs. OptiFine downloads only from official `https://optifine.net` (no unverified mirror fallback) and verifies `optifine/Installer.class`.
- **Mesa3D & 7-Zip**: Downloads enforce pinned SHA-256 hashes (`mesa3d-26.2.6-release-mingw.7z`, `7za920.zip`, `7zr.exe`). Extracted Mesa3D DLLs and `7za.exe` are re-verified against local `.properties`/`.sha256` manifests before launch to detect accidental corruption (local manifests sit beside the files and do not defend against an attacker with write access to `%APPDATA%`).

### 4. Local Account Storage & Process Hardening (`MicrosoftAuth.java`, `RuntimeIntegrityGuard.java`, `Safe.java`)
- **Windows DPAPI + Required `vaultMac`**: `ms-session.dat` is encrypted with Windows DPAPI (`CurrentUser`) and requires a valid `vaultMac` field. *Honest limitation:* because the launcher runs locally on the user's PC, another process running under the same Windows user account can access DPAPI or inspect local files; these checks protect against casual tampering, cross-machine file copying, and accidental corruption rather than a local administrator.
- **JVM & Log4Shell Hardening**: `Safe.isAllowedVersionJsonJvmArg` enforces an allow-list for version JSON JVM flags, `-Dlog4j2.formatMsgNoLookups=true` is always set, and game logs scrub OAuth/JWT tokens.
