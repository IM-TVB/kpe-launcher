# KPE Client (Minecraft 1.21.11 · Fabric)

Lightweight Lunar-style client mod for **KPE Launcher** targeting **Minecraft 1.21.11** (Java 21, Fabric Loader 0.18.1, Fabric API 0.141.7+1.21.11, Official Mojang Mappings).

## Included Features
- **Custom Window Branding** — Prefixes the game title with `KPE Client 1.21.11`.
- **Translucent Glass HUD** — Shows **FPS**, **CPS (L | R)**, **XYZ Coordinates**, **Ping (ms)**, and **[SPRINT ON]** indicator with electric-blue `#3B82F6` accent bar.
- **ToggleSprint** — Press **`G`** in-game to toggle automatic sprinting.
- **In-Game Settings Screen** — Press **`Right Shift`** to toggle any HUD module or ToggleSprint. Settings save automatically to `config/kpeclient.json`.
- **Full Performance Stack Compatibility** — Runs on unmodified Fabric Loader alongside Sodium, Lithium, FerriteCore, ImmediatelyFast, EntityCulling, MoreCulling, ModernFix, and Dynamic FPS.

## How to Build
Requires **JDK 21** and **Gradle 9.2+** (or IntelliJ IDEA with the Minecraft Development plugin):

```bash
gradle build
```

Take the compiled JAR from `build/libs/kpeclient-1.0.0.jar` and drop it into `.minecraft/mods/` alongside Fabric API `0.141.7+1.21.11`, then launch Minecraft `1.21.11` with **KPE Client** in KPE Launcher.
