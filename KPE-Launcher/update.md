# KPE Launcher & KPE Client — Update Log

## KPE Launcher v2.2.121 (2026-12-29)

* **Fixed: a player-chosen max FPS (e.g. 30) no longer resets to "Unlimited" on launch:** `FpsBoost.applyFpsOptions` used to rewrite `options.txt` `maxFps` to `260` on every launch whenever the value was below 260, so a 30 FPS cap set in Video Settings became Unlimited again on the next start. An existing `maxFps` is now always preserved; the launcher only adds `maxFps:260` when the key is missing. "Low graphics" preset likewise no longer overwrites an existing FPS cap.
* **Fixed: Minecraft no longer eats the whole PC when it is not the focused window (idle FPS cap actually works now):**
  * The old idle cap only wrote `options.framerateLimit`, which in 1.16.5 never reached the real frame limiter (`Window.framerateLimit`), so an unfocused game kept rendering at Unlimited FPS and starved the CPU/GPU from Chrome and other apps. In 1.21.11 the same code rewrote the player's saved `maxFps` option.
  * New `IdleFpsMixin` clamps the real frame limiter (`Minecraft.getFramerateLimit` on 1.16.5, `FramerateLimitTracker.getFramerateLimit` on 1.21.11) to the idle cap whenever `Minecraft.isWindowActive()` is false — focused FPS is untouched and the player's `maxFps` is never modified.
  * New config `idleFpsCap` (default **15 FPS**, slider **Idle FPS** 5–60 in **FPS Boost** settings, next to "Idle FPS Cap"). Any leftover `framerateLimit` override from older builds is restored from the backup ledger on first launch.
* Bundled mod checksums updated: 1.16.5 v1.2.100, 1.21.11 v1.2.101 — existing installs auto-upgrade on next launch.

## KPE Launcher v2.2.120 (2026-12-29)

* **Unicode Font is now OFF by default (opt-in toggle):** the launcher no longer forces `forceUnicodeFont:true` on 1.16.5 launch, and the bundled mod no longer forces it on options load. Text now uses the crisp default font by default, both at game launch and after joining a server. Players who need Khmer/Unicode hologram text can switch it on in **KPE Client Settings → VIS → Unicode Font** (saved to `kpeclient.json`, enforced on every tick and persisted to `options.txt`).
* **Recording performance optimized (`KpeRecorder`):**
  * Lower default capture profile: **24 fps**, **1280×720** max output (downscaled by ffmpeg with bilinear), **CRF 24**, and ffmpeg limited to **2 encoder threads** so Minecraft keeps the CPU cores.
  * **Adaptive profile** (on by default): when in-game FPS is already low, recording automatically downgrades — `< 25 FPS` → 15 fps, 854×480, CRF 28, 1 thread; `< 45 FPS` → 20 fps, 1280×720, 2 threads; otherwise 24 fps, 1280×720.
  * New `config/kpeclient-record.properties` keys: `maxWidth`, `threads`, `adaptive` (alongside `fps`, `crf`, `maxMinutes`, `showIndicator`, `ffmpegPath`).
  * Pure-Java AVI fallback now also caps at 960×540 / 15 fps max and follows the adaptive profile.
  * Status/start chat messages now show the active profile (e.g. `Recording MP4 (24fps 1280x720)`).
* Bundled mod checksums updated: 1.16.5 v1.2.99, 1.21.11 v1.2.100 — existing installs auto-upgrade on next launch.

## KPE Launcher v2.2.119 (2026-12-29)

* **Built-in Video Recording for KPE Client (1.16.5 & 1.21.11):** record gameplay clips directly from the client — no OBS or external recorder setup needed.
  * Press **F9** (or type **`/kpe-record start [fps]`**) to start/stop recording; an on-screen `REC` timer badge shows elapsed time.
  * Saves **H.264 MP4** files to the game's `videos/` folder using ffmpeg's Windows GDI window grab (exact game client area, HUD included, mouse cursor hidden, near-zero impact on game FPS). ffmpeg is auto-detected from PATH, WinGet links or `%APPDATA%\.kpelauncher\tools\ffmpeg.exe`; a custom path can be set in `config/kpeclient-record.properties`.
  * If ffmpeg is not installed, automatically falls back to a **pure-Java MJPEG AVI** recorder (AWT Robot, capped at 15 fps / 720p) so recording still works offline with zero dependencies.
  * Commands: `/kpe-record start [fps]`, `/kpe-record stop`, `/kpe-record status`, `/kpe-record folder`, `/kpe-record help`. Settings (`fps`, `crf`, `maxMinutes`, `showIndicator`, `ffmpegPath`) live in `config/kpeclient-record.properties`; recording auto-stops on disconnect and at the safety duration cap (30 min default), and is finalized cleanly on exit.
  * Bundled mod checksums updated: 1.16.5 v1.2.98, 1.21.11 v1.2.99 — existing installs auto-upgrade on next launch.

## KPE Launcher v2.2.118 (2026-12-27)

* **Client-only scale recovery for KPE Client 1.16.5 (no server plugin needed):** ViaBackwards explicitly drops the `minecraft:scale` attribute during 1.21 → 1.20.5 and 1.20.5 → 1.20.3 translation, so arbitrary server-set scale can never arrive in a 1.16.5 attribute packet. This release adds the best client-only paths available:
  * **`/attribute` chat feedback parsing (`ChatScaleMixin`):** when someone runs `/attribute @s minecraft:scale base set 2.0` (or 10.0, 0.5, …) on the server, the server's chat feedback is read locally and the named entity is scaled on the client — no server plugin or ViaBackwards change required.
  * **Client-only `/kpe-scale` command (`ClientScaleCommandMixin`):** scale players, entity types or holograms on your own client without touching the server. Stored in `config/kpeclient-scale.properties` so overrides survive relaunches:
    * `/kpe-scale player <name> <size>` — scale a named player/NPC
    * `/kpe-scale entity <minecraft:type> <size>` — scale all entities of that type
    * `/kpe-scale hologram <size>` — scale all named ArmorStand (ViaVersion TextDisplay) holograms
    * `/kpe-scale debug` — log every custom payload channel once to find any server-provided scale data
    * `/kpe-scale reset` — clear all client-side overrides
  * **Known limit:** if a server plugin sets scale silently (no `/attribute` chat output and no `kpe:scale` plugin message), that value is removed by ViaBackwards and cannot be recovered by any 1.16.5 client mod. `/kpe-scale` lets you set the size yourself locally in that case.
* Bundled 1.16.5 KPE Client JAR checksum updated (v1.2.97) so existing installs auto-upgrade on next launch.

## KPE Launcher v2.2.117 (2026-12-27)

* **Fixed Khmer/Unicode Font Not Applying On KPE Client 1.16.5 (`FpsBoost.java`, `GameLauncher.java`, bundled 1.16.5 mod):** In v2.2.116 the launcher wrote `forceUnicodeFont:true` into `options.txt` before launching, but a game session that was still open (or exited seconds later) re-saved its own `options.txt` with `forceUnicodeFont:false`, and the new session read the stale value — so Khmer/Unicode hologram text still rendered as `????`. The write is now re-applied on every 1.16.5 KPE Client launch (the one-time marker is gone), and the bundled mod itself enforces the option in-game right after 1.16.5 loads options (`UnicodeFontMixin` on `Options.load`), which makes the fix immune to that race. The value is persisted as `true` on the next settings save.
* **New `kpe:scale` plugin channel for real entity scale on 1.16.5 (bundled 1.16.5 mod):** Deeper analysis of the live server traffic proved ViaBackwards strips `minecraft:scale` from attribute packets before they ever reach a 1.16.5 client (it has no pre-1.20.5 equivalent, and ViaBackwards explicitly lists legacy attribute handling as unfixable) — so client-side capture of scale from attribute packets can never fire. The mod now also listens for a custom `kpe:scale` plugin message (`ScalePluginMessageMixin`; payload = repeated `VarInt entityId`, `Float scale`), letting servers that want real scaled players/mobs/holograms on 1.16.5 forward the data through ViaVersion; the existing `EntityScaleRenderMixin` renders it immediately.
* **Compatibility note:** Modern hologram visibility (named ArmorStands exempted from FPS culling) from v2.2.116 is confirmed working on 1.16.5.
* Bundled 1.16.5 KPE Client JAR checksum updated (v1.2.96) so existing installs auto-upgrade on next launch.

## KPE Launcher v2.2.116 (2026-12-27)

* **Modern Holograms & Attribute Scale on KPE Client 1.16.5:** Backported client-side support for modern (1.20.5–1.21.11) server features so 1.16.5 can play on ViaVersion-backed servers like the newest client:
  * `KpeModernCompat` registers modern attribute IDs (`minecraft:scale`, `gravity`, `step_height`, `jump_strength`, `fall_damage_multiplier`, `attack_knockback`, `safe_fall_distance`, `block_interaction_range`, `entity_interaction_range`, `max_absorption`, `burning_time`, `oxygen_bonus`, `flying_speed` and their `generic.*` aliases), eliminating `Entity ... does not have attribute null` warnings.
  * `ModernAttributePacketMixin` captures the server's `scale` attribute on players, mobs and holograms; `EntityScaleRenderMixin` applies it around `EntityRenderer.render` so models, nametags and hologram text scale uniformly without shifting position.
  * `NameTagCullMixin` and `EntityRenderCullMixin` now exempt named ArmorStand holograms (ViaVersion's TextDisplay translation) from distance/crowd culling, so modern holograms stay visible at any distance like in 1.21.11.
  * `FpsBoost.enableUnicodeFontOnce` enables `forceUnicodeFont:true` once in 1.16.5's `options.txt` so Khmer/Unicode hologram text renders properly instead of `????` (one-time marker respects later player changes).
  * Bundled 1.16.5 KPE Client JAR checksum updated so existing installs auto-upgrade on next launch.

## KPE Launcher v2.2.115 (2026-12-27)

* **Optimized KPE Client Mods (1.16.5 & 1.21.11):** Rebuilt both bundled KPE Client Fabric mods with hot-path optimizations for smoother gameplay, especially on low-core CPUs and high FPS:
  * `EntityTickCullMixin` — player position, active state, Smart Zoom, and performance tier are now resolved once per client tick instead of once per entity, and squared distance uses direct coordinate deltas.
  * `NameTagCullMixin` — config, zoom, tier, local player, and crosshair target are cached once per frame, with direct squared distance instead of `entity.distanceToSqr()`.
  * `KpeHudRenderer` — per-widget `font.width()` measurement cache avoids re-measuring unchanged HUD text every frame.
  * `KpeClient` — `applyVideoSettings()` now runs at 10 Hz instead of every client tick, halving main-thread option reads while still applying player overrides within 100 ms.
  * Bundled JAR checksums were updated so existing KPE Client installations are automatically upgraded on the next launch.

## KPE Launcher v2.2.114 (2026-12-27)

* **More KPE Client FPS (`FpsBoost.java`, `GameLauncher.java`):** Enables five safe opt-in ModernFix performance mixins (`clear_fabric_mapping_tables`, `deduplicate_location`, `faster_item_rendering`, `blast_search_trees`, `reuse_datapacks`) and raises BadOptimizations' lightmap/sky-color recalculation intervals (80 → 160 ticks, 3 → 10 ticks) while preserving any higher user values or explicit overrides. Caps `simulationDistance` at 6 once on KPE Client launch (one-time marker, so raising it later in-game is respected; multiplayer servers still control their own simulation distance). Adds `clumps` (XP orb merging) to the FPS mod stack and keeps JIT hotness counters from decaying (`-XX:+UnlockDiagnosticVMOptions -XX:-UseCounterDecay`).

## KPE Launcher v2.2.113 (2026-12-26)

* **Fixed missing app icon (`icon.ico`):** Rebuilt the Windows icon with BMP images from 16 to 128 px and a PNG image at 256 px. The old file stored its 16, 32 and 48 px images as PNG.

## KPE Launcher v2.2.112 (2026-12-26)

* **Fixed KPE Client Installations Missing From "My Games" (`MainController.java`):** KPE Client rows are synthesized from the mod JAR present in `.minecraft/mods/`, but the launcher deletes that JAR after the game exits (it crashes other launchers), so after a normal session the rows vanished even though KPE Client was still installed and recorded. The scan now also reads the persisted install records in `kpeclient-installations.json` (written when KPE Client is installed, cleared when it is removed), so **KPE Client 1.21.11** and **KPE Client 1.16.5** stay listed and remain launchable — clicking Play re-installs the JAR. Records for unsupported versions are ignored, and the row still disappears when the player removes KPE Client.

## KPE Launcher v2.2.111 (2026-12-26)

* **Fixed Mod / Resource Pack / Modpack Icons Still Showing Only Letter Placeholders (`optimize-runtime.ps1`, `WebpSupport.java`, `MainController.java`):** The bundled runtime image was pruned after `jlink` by deleting `awt.dll` (and the other AWT natives), but `javax.imageio.ImageIO` — which `WebpSupport` uses to decode Modrinth's WebP icons — loads `awt.dll` while `ImageIO` initialises. In the packaged launcher that threw `UnsatisfiedLinkError: no awt in system library path`, which was swallowed, so every icon decode returned `null` and all cards kept their placeholder letter. `awt.dll` is no longer pruned (only ~1.5 MB), so the WebP/PNG/GIF icon pipeline from v2.2.108 now actually runs in the installed launcher. Decode failures now also print a one-time `[Icons]` / `[WebP]` diagnostic to stderr instead of failing silently.

## KPE Launcher v2.2.110 (2026-12-26)

* **Fixed Modpack / Mod / Resource Pack Card Buttons Showing `"..."` (`MainController.java`):** On cards with long titles, author lines, or descriptions (e.g. Cobbleverse), the blue **Install** button collapsed to a tiny width and rendered only `...`. The text `VBox` had `HBox.setHgrow(ALWAYS)` but no `setMinWidth(0)`, so JavaFX used the unwrapped label's full text width as the VBox's minimum width and squeezed the button to its minimum (ellipsis-only) width. The Modpacks button box also lacked the `110px` minimum that Mods and Resource Packs already had. All three Modrinth card builders now set `minWidth = 0` on their text/labels, ellipsize the metadata line, and pin the action buttons to their preferred width so **Install / Installed ✓ / Play / Remove** always show in full.

## KPE Launcher v2.2.109 (2026-12-26)

* **Fixed Launcher Showing Light Mode on Some PCs (`ThemeManager.java`, `LauncherSettings.java`, `MainController.java`):** The theme preference defaulted to **System**, so on any Windows PC with Light app theme (`AppsUseLightTheme = 1`) the launcher automatically applied `style-light.css`, while on Dark-mode PCs it looked dark — the same build appeared in two different themes. Dark is now the consistent default, with a one-time migration of legacy `System` defaults to `Dark` (you can still pick Light or System in Settings). Windows theme detection now parses only the exact `AppsUseLightTheme` DWORD line instead of matching any `0x1` substring in `reg.exe` output, and defaults to Dark whenever the value is missing, localized, blocked, or times out. An inline dark palette fallback also prevents JavaFX's default light stylesheet if a CSS resource is missing.

## KPE Launcher v2.2.108 (2026-12-26)

* **Fixed Mods & Resource Pack Installer Icons Not Loading (`WebpSupport.java`, `MainController.java`):** Modrinth serves most mod and resource-pack icons as WebP (`_96.webp`) or animated GIF, which JavaFX 21 cannot display directly — the launcher previously skipped them, so most cards only showed a placeholder letter. A bundled Apache-2.0 WebP ImageIO reader (with native libwebp for Windows) now decodes WebP and GIF icons to PNG on a background thread, so mod, resource-pack and modpack cards show their real icons (verified against 60 live Modrinth icons, 41 WebP + 19 PNG/GIF).
* **Icon Retry:** transient icon download failures are cleared on the next successful search instead of staying blocked for the whole launcher session.

## KPE Launcher v2.2.107 (2026-12-25)

* **Fixed 1.16.5 Cracked / Offline Multiplayer Being Disabled (`AuthlibCompat.java`, `GameLauncher.java`, `GameDownloader.java`):** Minecraft 1.16.4/1.16.5 ships with `com.mojang:authlib:2.1.28`, whose legacy session check greys out the **Multiplayer** button and disables chat for offline/cracked accounts. The launcher now automatically upgrades that official library to Mojang's `authlib:2.3.31` (pinned SHA-1 `bbd00ca33b...`, downloaded from `libraries.minecraft.net` with checksum verification) when preparing or launching 1.16.4/1.16.5 — including Fabric/Forge profiles that inherit from it, and existing installs without needing a reinstall. No authentication or server-side check is bypassed: cracked accounts can now use the normal Multiplayer menu and chat on offline-mode servers.

## KPE Launcher v2.2.106 (2026-12-25)

* **KPE Client: More FPS Out of the Box (`FpsBoost.java`, `GameLauncher.java`):** The launcher now tunes `config/kpeclient.json` before a KPE Client launch: it enables the master `fpsBoost` switch, all high-impact culling/particle/weather/lighting toggles, and `fpsBoostFastLight` (ambient occlusion off — shipped **false** by default in the mod). Missing keys added by newer mod versions are seeded on every launch (Gson otherwise leaves them `false`), and a one-time upgrade flag flips the old AO default without overriding choices you later make in the in-game menu. Visual-heavy toggles (`fpsBoostNoSky`, `fpsBoostCloserFog`) stay opt-in unless you use **Low Graphics**.
* **Unlocked Frame Rate (`FpsBoost.java`):** FPS Boost / KPE Client now disables VSync and raises `maxFps` to at least 260 in `options.txt` (preserving any higher cap you set), so Minecraft's 60 FPS default no longer throttles every other optimization. Render distance and all other options are left untouched.
* **Existing Configs Finally Get Tuned (`FpsBoost.java`):** Previously Sodium, Sodium Extra, MoreCulling and ImmediatelyFast configs were only written when the file did not exist, so existing installs never received performance fixes. They are now upgraded in place, idempotently and without discarding your other settings: sodium's chunk builder threads are capped at 6 on high-core CPUs (auto = cores-1 caused CPU/RAM contention), fog occlusion is restored, entity/texture culling and HUD batching are enabled, and missing MoreCulling keys are appended.
* **Better GC & GPU Compatibility Flags (`FpsBoost.java`, `GameLauncher.java`):** GC worker threads are now capped on high-core CPUs (`ParallelGCThreads <= 8`, `ConcGCThreads <= 4`) so background GC stops starving the render thread, and KPE Client uses a tighter 30 ms GC pause target for smoother frame pacing. Sodium/Embeddium false-positive GPU check overrides are applied to every FPS Boost / KPE Client launch, not only Mesa driver bypass.
* **Faster KPE Client Startup (`FpsBoost.java`, `FpsBoost.setHighPriority`):** Already-installed FPS mods now skip the 13+ Modrinth API round-trips on every launch, and process priority uses PowerShell directly instead of deprecated, frequently blocked `wmic.exe`.

## KPE Launcher v2.2.105 (2026-12-25)

* **KPE Client: No More Cross-Version JAR Deletion (`FpsBoost.java`):** The legacy-filename cleanup list no longer contains versioned JAR names (e.g. `kpeclient-1.16.5-1.2.93.jar`), which previously **deleted the other Minecraft version's current KPE Client JAR** on every launch. Installing a KPE Client mod now only removes version-less old names and older builds **of the same Minecraft version** — the 1.16.5 and 1.21.11 JARs can coexist in `mods/` (Fabric ignores the one for the other version). Launching without KPE Client mode / exiting the game still removes only the bundled KPE Client JARs so other launchers are unaffected. With no bundled mod for the requested version, nothing is deleted at all.
* **KPE Client: Custom-Named Fabric Profiles (`GameLauncher.java`):** `-Dfabric.addMods` (bundled KPE Client + Fabric API from the private cache) now resolves the Minecraft version via `LauncherSettings.mcVersionOf(...)` (reads `inheritsFrom` from the version JSON) before falling back to the version id, so custom-named Fabric installations get the KPE Client mod injected too.
* **KPE Client: No Stale `-Dfabric.addMods` (`GameLauncher.java`):** When KPE Client mode is launched **without** a custom mods folder (JAR installed into `mods/`), any `-Dfabric.addMods` coming from the version JSON is stripped, so the game can never load an old KPE Client from the private cache.
* **KPE Client: Installations List Accuracy (`MainController.java`):** KPE Client rows in **My Games** now only appear when the KPE Client JAR is actually installed in `mods/` (or cached for a configured custom mods folder) and its Fabric profile exists on disk — leftover `kpeclient-installations.json` records from earlier launches no longer show a row that cannot be launched. The list also refreshes automatically right after a KPE Client launch starts and after the JAR is cleaned up on game exit. The mod-size column now sums all matching KPE Client JARs for that version.
* **KPE Client: Version Whitelist (`MainController.java`):** Switching the loader to **KPE Client** now defaults to the newest supported version (**1.21.11**) instead of hard-coding 1.16.5, and restoring the last-used version/loader on startup no longer re-selects a non-whitelisted Minecraft version while KPE Client is selected. Launching from a KPE Client row in My Games no longer overwrites the saved Play-screen selection with the whitelist entries.
* **KPE Client: Launch Attestation (`GameLauncher.java`):** The per-launch attestation nonce now uses a shared `SecureRandom` instance instead of creating a new one on every launch.

## KPE Launcher v2.2.104 (2026-12-25)

* **Fixed JVM Argument Filtering (`Safe.java`, `GameLauncher.java`):** Two-token JVM options (`--module-path`, `-p`, `--add-opens`, `--add-exports`, `--add-modules`, `--enable-native-access`) are now kept or dropped **together with their value**, so a rejected flag can never strand a path that Java would mistake for the main class. Bare `ALL-MODULE-PATH` / `ALL-UNNAMED` tokens are removed. Added the missing `legacy_classpath` variable plus `-DlegacyClassPath=`, `-Djava.net.preferIPv4Stack=` and `-Dstdout.encoding=` to the allow-list so Forge 1.14–1.16.5 and NeoForge launch correctly.
* **Fixed Installer Failure Detection (`FabricInstaller.java`):** The OptiFine and Forge/NeoForge installers now check the child process **exit code**, not just the timeout. A failed headless OptiFine install no longer falls through to the GUI installer with a misleading "finished" message, and a failed Forge/NeoForge install can no longer silently accept an older existing profile.
* **Fixed Update Button (`MainController.java`):** The **Check for Updates** button is no longer permanently rewired to a stale `UpdateInfo` after an update is found — it returns to "Check for Updates" so you can re-check for a newer version.
* **Fixed Concurrent Settings Writes (`LauncherConfig.java`, `MainController.java`):** `settings.json` load/save is now synchronized, and the background selection save no longer writes a stale whole-settings snapshot, so custom mods folders, wallpaper and RAM settings can no longer be silently reverted.
* **Fixed Installed/Ready Badges & Loader Detection (`MainController.java`):** Vanilla installs made by the official launcher are now correctly marked **INSTALLED & READY**, and loader builds no longer claim to be installed without a client jar on disk. Loader detection now inspects libraries **before** falling back to `bootstraplauncher`, so custom-named NeoForge and Quilt installs are classified correctly. The loader dropdown no longer hides valid builds via substring matching.
* **Fixed Mesa Driver-Bypass Detection (`FpsBoost.java`):** `isMesaInstalled()` now verifies the local Mesa manifest instead of only the size/architecture of `opengl32.dll`, so a corrupt companion DLL can no longer cause the bypass to force `opengl32.dll` without staging the rest of the runtime. The `7za.exe` sidecar hash is re-verified against the pinned hash rather than trusting a locally-written sidecar.
* **Fixed Mod Removal & Registry Races (`ModInstaller.java`):** Removing a mod now also clears its stashed copies from the `auto` and `replaced` buckets, so a removed mod no longer reappears on a later version switch. `isInstalledFor` no longer swallows concurrent-modification errors as "not installed".
* **Fixed Modpack Custom Mod Jars (`ModpackImporter.java`):** Modpacks that ship custom mod jars in `overrides/mods/` are no longer rejected outright. Jars are accepted **only** inside a `mods/` folder; executables, scripts and other extensions remain blocked, and all path-traversal, symlink and size-limit protections are unchanged.
* **Fixed Installer OS Requirement (`KPEClubLauncher.iss`, `README.md`):** The launcher now requires Windows 10 or newer, matching the bundled Java 17 runtime — the previous "Windows 7 supported" claim produced installs that could never start.
* **Fixed Session Restore & Other Issues (`MicrosoftAuth.java`, `StartupLog.java`, `MainController.java`):** Session restore now attempts a token refresh when the access token is missing instead of forcing a browser login, and no longer returns another account's UUID for an unknown username. The startup log now lives inside `.kpelauncher` so uninstall cleanup removes it. Closing the launcher during a running game no longer leaves a headless process behind, the crash log cap was raised from 60 to 400 lines (so earlier GL-driver errors are visible and the Mesa one-click fix is offered), the RAM **Auto** button now also resets the slider, and the status line is cleared after a mods-folder reset.

## KPE Launcher v2.2.103 (2026-12-24)

* **Custom Mods Folder Support in Mods Tab & Private Fabric API Cache (`ModInstaller.java`, `ModrinthClient.java`, `FpsBoost.java`, `GameLauncher.java`, `MainController.java`):** Scoped Mods-tab installs, removals, and status checks to the active custom mods folder via `ModInstaller.inFolder(...)` and `ModrinthClient.downloadModFile(file, targetModsDir)`. When launching KPE Client with a custom mods folder that does not already include Fabric API, the launcher automatically caches the matching Fabric API in `.kpelauncher/kpe-client-mods/api/<mc>/` and injects it via `-Dfabric.addMods` without touching `.minecraft/mods`. Also synced the Mods tab folder bar and **Open** button with per-build custom folders set in **My Games**.
* **Hardened Custom Mods Bridge & NeoForge Resolution (`GameLauncher.java`, `LauncherSettings.java`):** Verified `mklink /J` exit status and `Files.isSameFile`, rejected `cmd.exe` metacharacters (`& ^ | < > %`), shared extra `.minecraft` folders, synced `options.txt` / `optionsof.txt` / `optionsshaders.txt` / `servers.dat` before launch and on exit, and added `LauncherSettings.mcVersionOf(...)` to read `inheritsFrom` from `<versionId>.json` for NeoForge profiles.
* **Uninstall Junction Safety (`KPEClubLauncher.iss`):** Unlinks NTFS junctions inside `.kpelauncher/custom-mods-bridge` before `DelTree` during uninstall (and keeps the settings folder if any link cannot be removed safely) so `.minecraft/saves` can never be touched.

## KPE Launcher v2.2.102 (2026-12-23)

* **Keep Default `mods` Folder Clean When Using a Custom Mods Folder (`MainController.java`):** When a custom mods folder is configured for **KPE Client**, launching now skips auto-downloading `fabric-api` and FPS Boost mods into the default `.minecraft/mods` directory, leaving full control of mods to your chosen custom folder while still injecting the matching bundled KPE Client JAR via `-Dfabric.addMods`.

## KPE Launcher v2.2.101 (2026-12-23)

* **Fixed Installer Signing File-Lock Error (`installer/sign-installer.ps1`, `build-win64.bat`, `build-win32.bat`):** Added an automatic file-unlock wait (up to 30 seconds) and multi-attempt retry loop before running `Set-AuthenticodeSignature`, so Windows Defender or Search Indexer locks immediately after Inno Setup compiles no longer cause `The process cannot access the file because it is being used by another process`. Also enforces a proper non-zero exit code if signing fails instead of silently reporting success on an unsigned installer.

## KPE Launcher v2.2.100 (2026-12-23)

* **Cleaner My Games (Installations) View:** Removed the duplicate **Mods** and **Resource Packs** sections from the bottom of the Installations page (since Mods and Resource Packs already have their own dedicated tabs in the sidebar) and skipped those unnecessary background disk scans when opening My Games.

## KPE Launcher v2.2.99 (2026-12-23)

* **Single Clean Sidebar Toggle:** Removed the two redundant sidebar header buttons (`«` compact and `☰` hide) so only the single top-left `☰` header button controls the sidebar (`Expanded -> Compact -> Hidden -> Expanded`, or `Ctrl+B`), with a dynamic tooltip showing the next state.

* **Cleaner Compact Rail:** Automatically hides the empty brand row in Compact icon-rail mode so the account avatar sits cleanly at the top with balanced spacing.

## KPE Launcher `v2.2.98` (2026-12-23)

### Modern Frameless Custom Mods Folder Dialog

* **Modernized Folder Picker (`ModernDialog.java`, `MainController.java`)**: Replaced the stock JavaFX `Dialog` (which showed a white native Windows title bar and dim unreadable hint text) with a frameless, rounded, theme-aware `ModernDialog.showFolderPicker(...)` card featuring a vector folder badge, top accent strip, dimmed backdrop, smooth entrance animation, readable hint text, and themed `Reset Default` / `Cancel` / `Save` controls.

## KPE Launcher `v2.2.97` (2026-12-23)

### Cleaner Installations Layout & Isolated Custom Mods Folders

* **Compact 2-Button Row & Fixed Button Truncation (`MainController.java`, `main.fxml`, `style-base.css`)**: Consolidated `Mods Dir`, `Folder`, and `Delete` into a single styled `⋯` dropdown menu next to `Play`, and locked button minimum widths (`USE_PREF_SIZE`) with center-ellipsized path labels so long custom mods paths never squish buttons into `P...` / `Fol...` / `Del...`.

* **Isolated KPE Client vs. Fabric Custom Mods Folders (`MainController.java`, `LauncherSettings.java`)**: Keyed `KPE Client` rows by `kpe-client:<mc>` separately from standard `Fabric` installations and stopped `KPE Client` launches from inheriting `Fabric`'s custom mods folder, so each profile keeps its own independent mods path.

## KPE Launcher `v2.2.96` (2026-12-23)

### Build Fix

* **Regex Escape Fix (`LauncherSettings.java`)**: Fixed double-backslash regex escaping in `extractMcVersionFromId(...)` so `v2.2.96` compiles cleanly under Java 17/21.

## KPE Launcher `v2.2.95` (2026-12-23)

### Per-Profile Custom `mods` Folder (All Loaders)

* **Custom Mods Folder Anywhere (`LauncherSettings.java`, `GameLauncher.java`, `FpsBoost.java`)**: Added per-profile custom `mods` folder paths for **KPE Client** (`kpe-client:<mc>`), **Fabric** (e.g. `fabric-loader-0.20.1-1.16.5`), **Quilt**, **Forge**, and **NeoForge**. Fabric/KPE Client launches with `-Dfabric.modsFolder=<path>` (plus `-Dfabric.addMods=<cachedKpeJar>` so KPE Client loads cleanly without touching your custom folder), Quilt uses `-Dloader.modsDir=<path>`, and Forge/NeoForge/other loaders use a zero-admin Windows NTFS directory-junction bridge so worlds, configs, and resource packs stay shared.

* **Mods Tab & My Games UI (`main.fxml`, `MainController.java`)**: Added a live **Custom Mods Folder** bar (`Change Folder`, `Open`, `Reset`) in the **Mods** tab and a **`Mods Dir`** button on every modded installation card in **My Games** so you can browse or paste any folder path per loader/version.

## KPE Launcher `v2.2.94` (2026-12-23)

### Bundled KPE Client Update (`1.16.5 v1.2.95` & `1.21.11 v1.2.98`)

* **Updated Bundled KPE Client JARs (`FpsBoost.java`, `src/main/resources/mods/`)**: Bundled `kpeclient-1.16.5-1.2.95.jar` and `kpeclient-1.21.11-1.2.98.jar` (including `KpeOptionLedger`, Night Vision preservation, and zoom/combat culling fixes) with verified SHA-256 hashes, and added `1.2.94`/`1.2.97`/`1.2.98` legacy filenames to automatic duplicate-mod cleanup.

## KPE Launcher `v2.2.93` (2026-12-23)

### Stability, Session Renewal, Multi-Instance Logs & Config Migration

* **Per-Process Game Output & Logs (`GameLauncher.java`, `MainController.java`)**: Isolated stdout/crash buffers and log files (`latest-<pid>.log`) per running process so two simultaneous Minecraft instances never mix crash dialogs.

* **Automatic Session Refresh & Leftover Mod Cleanup (`MainController.java`)**: Renews expired Microsoft sessions before launch, syncs mods for inherited loaders, and cleans up bundled KPE Client JARs on exit/startup so other launchers never crash.

* **Fail-Fast Modpack Validation (`ModpackImporter.java`)**: Added `checkOverrides(...)` before downloading pack index files and ignored harmless root images/notes (`*.png`, `*.jpg`, `*.md`, `*.txt`).

* **One-Time Config Repairs & Corrupt File Safety (`FpsBoost.java`, `LauncherConfig.java`)**: Added `migrateOnce(...)` to repair older Sodium Extra (`sky`/`sun_moon`) and ImmediatelyFast (`experimental_screen_batching: false`) configs once, and backed up unreadable `modpacks.json` files instead of overwriting them.

* **GPU Detection, JVM Flags, Cert Order & Privacy (`PlatformInfo.java`, `Safe.java`, `build-win64.bat`, `build-win32.bat`, `PRIVACY.md`)**: Fixed legacy GPU regex so GeForce 920M/940MX aren't misclassified, allowed standard Mojang/Forge JVM flags and space-separated `--add-opens`, prepared the publisher certificate before Maven builds, and disclosed `kpelauncher.vercel.app/api/capes` in `PRIVACY.md`.

## KPE Client `1.16.5 v1.2.95` & `1.21.11 v1.2.98` (2026-12-23)

### Persistent Video Option Ledger & Culling Improvements

* **Crash-Safe Video Settings Ledger (`KpeOptionLedger.java`, `KpeClient.java`)**: Persists original player video settings to `config/kpeclient-video-backup.properties` before applying FPS Boost/Fullbright overrides, respects manual player edits, repairs leftover `gamma = 16.0` on `1.16.5`, and avoids overwriting real Night Vision effects on `1.21.11`.

* **Zoom & Combat Culling Fixes (`EntityTickCullMixin.java`, `ParticleCullMixin.java`)**: Ticks distant mobs normally while Smart Zoom is active, removes the Tier 3 complete freeze beyond 36 blocks, and preserves PvP/combat particles (`CRIT`, `TOTEM`, `DAMAGE_INDICATOR`, `HEART`) at range.

## KPE Launcher `v2.2.92` (2026-12-22)

### Bundled KPE Client Cape Sync Update

* **Updated Bundled KPE Client JARs (`FpsBoost.java`, `src/main/resources/mods/`)**: Bundled `kpeclient-1.16.5-1.2.94.jar` and `kpeclient-1.21.11-1.2.97.jar` (both synced to `https://kpelauncher.vercel.app/api/capes`) with verified SHA-256 hashes, and added `1.2.93`/`1.2.96`/`1.2.97` legacy filenames to automatic duplicate-mod cleanup.

## KPE Client `1.16.5 v1.2.94` & `1.21.11 v1.2.97` (2026-12-22)

### Live Cape Sync API Update

* **Updated Cape Sync Endpoint (`KpeCapeManager.java`)**: Switched `DEFAULT_CAPE_API` from `https://kpeclub.site/api/capes` to `https://kpelauncher.vercel.app/api/capes` so equipped capes sync directly with the live Vercel API and match the `KPECapes v1.1.2` Paper plugin.

## KPE Launcher `v2.2.91` (2026-12-22)

### Multi-Version Mod Safety, Modpack Upgrade & Cancel Fixes

* **Strict Loader/OptiFine Build Matching (`FabricInstaller.java`)**: Removed the unpinned OptiFine fallback and added exact token matching (`hasExactBuildToken`) so requesting a specific build (e.g. `HD_U_I5`) never silently matches `HD_U_I5_pre3` or substitutes an older build.

* **Version-Scoped Mod Install & Remove (`ModInstaller.java`, `MainController.java`)**: Recorded `project` and `slug` in `.kpe-mods-meta.json`, added `retireReplacedFiles(...)` to stash cross-version JARs instead of deleting them, and added `remove(projectId, mc, loader)` that deletes both active and stashed copies for that specific Minecraft version/loader (with null-safe JSON handling).

* **Safe Modpack Upgrade Cleanup (`ModpackImporter.java`)**: Added `retireOldPackMods(...)` running after `applyOverridesFromZip(...)` to track both index and override mods, move removed pack JARs to `mods-replaced/` while preserving player-added mods, and recover safely if `.kpe-pack-mods.json` is corrupted.

* **Late-Cancel Launch Guard (`MainController.java`)**: Added `isCancelled()` guards before and immediately after `GameLauncher.launch(...)` (destroying the spawned process if cancelled mid-start) so clicking Cancel late never leaves a stray Minecraft window launching.

## KPE Launcher `v2.2.90` (2026-12-22)

### Bug Fixes & Stability

* **7-Zip Download Stream Safety (`FpsBoost.java`)**: Closed `7za920.zip` and `7zr.exe` HTTP response streams on all status codes and added a `30s` idle-read stall timeout so failed or stalled downloads never leak connections or hang.

* **Stashed Mods Restore (`ModInstaller.java`)**: `syncModsForVersion()` now restores previously stashed mods for the target version even if `.minecraft/mods/` does not exist yet.

* **Clean Auto-Updater Exit (`LauncherUpdater.java`)**: `runInstallerAndExit()` now dispatches `Platform.runLater(Platform::exit)` with a `350ms` `System.exit(0)` fallback so Inno Setup never hits locked files during upgrades.

* **Process Watcher Interrupt Handling (`MainController.java`)**: Restored thread interrupt status and returned cleanly in `kpe-hide-watch` and `kpe-crash-watch`.

## KPE Launcher `v2.2.89` (2026-12-22)

### FPS Boost Fixes

* **Sodium Extra Normal-Launch Visuals (`FpsBoost.java`)**: Preserved sky, sun/moon, biome colors, sky colors, and water/lava/fire/portal animations on normal launches (only turning them off in Low Graphics / Potato mode), and kept moving pistons always visible (`piston: true`).

* **Non-Destructive Sodium Config (`FpsBoost.java`)**: `tuneSodiumConfig()` now respects `forceOverwrite` so user edits in `sodium-options.json` are not overwritten on every launch.

* **1.16.5 Smooth Lighting Format (`FpsBoost.java`)**: `applyLowGraphics()` detects numeric `ao` (`0`/`1`/`2`) in `options.txt` and writes `ao:0` for `1.16.5` while writing `ao:false` for `1.19.4+`.

* **ImmediatelyFast GUI Compatibility (`FpsBoost.java`)**: Set `experimental_screen_batching: false` to prevent custom KPE Client GUI/HUD rendering glitches.

* **Bidirectional ModernFix Guard (`FpsBoost.java`)**: Skips installing `modernfix` if `modernfix-mvus` is already present (and vice versa) to prevent duplicate mod-ID crashes.

* **1-Core CPU GC Pacing (`FpsBoost.java`)**: Uses `-XX:ParallelGCThreads=<Math.max(1, cores)>` on low-core CPUs.

## KPE Launcher `v2.2.88` (2026-12-22)

### Anti-Stuck / Anti-Hang Fixes

* **Download Stall Watchdog (`FileDownloader.java`)**: Added `FileDownloader.withIdleTimeout(...)` (`30s` for metadata/JSON, `45s` for file downloads) so dropped Wi-Fi or cellular connections abort cleanly and trigger automatic HTTP/1.1 retry instead of freezing `in.read()` forever.

* **Shared HTTP Client & Mesa3D Watchdog (`FpsBoost.java`)**: Reused `FileDownloader.http()` in `ensureSevenZipExtractor()` and `ensureMesaInstalled()`, and guarded the Mesa3D stream with the `45s` idle watchdog.

* **Responsive Cancel (`GameDownloader.java`, `JreManager.java`, `FileDownloader.java`)**: Added `Thread.isInterrupted()` checks inside download loops and `250ms` `Future.get(...)` cancel polling so clicking Cancel stops workers immediately.

* **Hidden Launcher Restore (`MainController.java`)**: Restores the launcher window whenever `runningGameProcess` is null or no longer alive so it can never get stuck hidden in the background.

## KPE Launcher `v2.2.87` (2026-12-22)

### Bundled KPE Client Update

* Updated bundled KPE Client Fabric mods to **`1.16.5 v1.2.93`** (`kpeclient-1.16.5-1.2.93.jar`) and **`1.21.11 v1.2.96`** (`kpeclient-1.21.11-1.2.96.jar`) with verified SHA-256 hashes and automatic legacy JAR cleanup.

## KPE Client `1.16.5 v1.2.93` & `1.21.11 v1.2.96` (2026-12-22)

### Smooth Play Engine (Active Without Potato PC Mode)

* **Smart Sound Culling (`SoundCullMixin`)**: Deduplicates repeated distant (`> 18` blocks) world/mob/block sounds per tick and caps distant sound bursts (`6 -> 4 -> 2`/tick) while keeping all nearby, UI, music, voice, and player sounds untouched. Uses `sound.getLocation()` on `1.16.5` and `sound.getIdentifier()` + `SoundEngine.PlayResult.NOT_STARTED` on `1.21.11`.

* **Behind-Camera Block-Entity Culling (`BlockEntityCullMixin`)**: Skips rendering chests, signs, banners, beds, and hoppers behind the camera look plane (`> 6` blocks) using `camera.getPosition()` (`1.16.5`) and `camera.position()` (`1.21.11`) for accurate F5 third-person support.

* **Instant Frame-Spike Guard (`KpeClient.java`)**: Immediately steps up `perfTier` on sudden `> 45%` FPS drops or `< 22 FPS` spikes without counting the spike tick as a calm recovery window.

* **Smooth Per-Tick Particle Budget (`ParticleCullMixin`)**: Caps non-combat particles beyond `6` blocks (`28 -> 16 -> 10 -> 5`/tick) while always preserving PvP/combat particles (`CRIT`, `ENCHANTED_HIT`, `SWEEP_ATTACK`, `TOTEM_OF_UNDYING`, `DAMAGE_INDICATOR`, `HEART`).

### Bug Fixes

* **Scrollbar Rendering (`KpeExtensionConfigScreen.java`, both)**: Moved scrollbar `drawRoundedRect(...)` rendering from `mouseClicked(...)` into `render(...)`.

* **Profile Sub-Toggle Copy (`KpeConfig.java`, both)**: Updated `copyModuleFlagsFrom(...)` to copy all `fpsBoost*` sub-toggles when switching profiles.

* **Potato PC Mode Indicator & Restore (`KpeExtensionConfigScreen.java`, both)**: Fixed active state detection and ensured `Fast Leaves` (`1.21.11`) is restored when turning Potato PC Mode off.

* **Closer Fog (`FarFogMixin`, both)**: Added optional **Closer Fog** toggle (auto-enabled in Potato PC Mode) for Sodium Fog Occlusion with automatic `100%` view-distance restore during **Smart Zoom**.