# KPE Client (Minecraft 1.16.5 · Fabric)

Lightweight Lunar-style client mod for **KPE Launcher** targeting **Minecraft 1.16.5** (Java 8 runtime target, Fabric Loader 0.15.11, Fabric API `0.42.0+1.16`, Official Mojang Mappings).

## Included Features
- **Custom Window Branding** — Prefixes the game title with `KPE Client 1.16.5`.
- **Translucent Glass HUD** — **FPS** (self-contained frame counter), **CPS (L | R)**, **XYZ Coordinates**, **Ping (ms)**, and **[SPRINT ON]** with `#3B82F6` accent bar. Auto-hides on F1 / F3.
- **ToggleSprint** — Press **`G`** in-game to toggle automatic sprinting.
- **In-Game Settings Screen** — Press **`Right Shift`** to toggle any HUD module or ToggleSprint; saved to `config/kpeclient.json`.
- **Recommended 1.16.5 FPS Stack** — Pairs smoothly with Sodium (`mc1.16.5-0.2.0`), Lithium (`mc1.16.5-0.6.6`), FerriteCore (`2.1.1-fabric`), EntityCulling (`1.5.2-fabric-1.16`), Dynamic FPS (`2.0.2`), and ModernFix (`5.7.2+mc1.16.5`).

## How to Build
Requires **JDK 17 or 21** to run Gradle Loom (the compiled JAR targets **Java 8** for Minecraft 1.16.5):

```bash
gradle build
```

Drop `build/libs/kpeclient-1.16.5-1.0.0.jar` into `.minecraft/mods/` alongside Fabric API `0.42.0+1.16`, then launch Minecraft `1.16.5` with **KPE Client** in KPE Launcher.
