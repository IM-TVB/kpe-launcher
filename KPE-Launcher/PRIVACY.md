# Privacy Policy: KPE Launcher

**Version:** 2.2.111  
**Last updated:** December 23, 2026

KPE Launcher is a free, open-source Minecraft launcher for Windows. We respect your privacy. This page explains what the launcher does with your data.

## Data stored on your computer

The launcher saves these files locally in `%APPDATA%\.kpelauncher\`:

- **Settings** (`settings.json`): window size, theme, RAM, selected version, and wallpaper path.
- **Offline username**: the last offline username you typed (only if you use offline mode).
- **Microsoft sign-in session** (`ms-session.dat`): if you sign in with a Microsoft account, your Minecraft session token and OAuth refresh token are saved locally encrypted with AES-256-GCM so you stay signed in when reopening the launcher. Clicking **Sign out** deletes `ms-session.dat` immediately.
- **Imported modpacks list** (`modpacks.json`), **game launch logs** (`logs\latest.log`, with session tokens redacted), and **downloaded Java runtimes** (`runtimes\`).

This data never leaves your computer (except when your Microsoft token is sent directly to official Microsoft / Xbox Live / Minecraft endpoints to sign you in). You can delete `%APPDATA%\.kpelauncher\` at any time, or choose **Delete** when uninstalling the launcher.

## Network connections

The launcher connects to the internet only to:

| Service | Purpose |
|---|---|
| Microsoft / Xbox Live / Minecraft Services (`login.microsoftonline.com`, `xboxlive.com`, `api.minecraftservices.com`) | Sign in with your Microsoft account and verify game ownership |
| Mojang (`launchermeta.mojang.com`, `resources.download.minecraft.net`, `libraries.minecraft.net`) | Download game versions, libraries, assets, and official Java runtimes |
| Fabric / Quilt / Forge / NeoForge / OptiFine (`meta.fabricmc.net`, `meta.quiltmc.org`, `files.minecraftforge.net`, `maven.minecraftforge.net`, `maven.neoforged.net`, `optifine.net`) | Download mod loaders and loader metadata |
| Maven Central (`repo1.maven.org`, `repo.maven.apache.org`) & BMCLAPI (`bmclapi2.bangbang93.com`, OptiFine index metadata only) | Resolve loader libraries and OptiFine version index |
| Modrinth (`api.modrinth.com`, `cdn.modrinth.com`) | Search and download mods and modpacks |
| `kpeclub.site` (`https://kpeclub.site/launcher/version.json`) | Check for verified launcher updates |
| `kpelauncher.vercel.app` (`/api/capes`), used by the KPE Client mod while you play | Share your equipped cape with other players and look up theirs |
| GitHub & 7-Zip (`github.com/pal1000/mesa-dist-win`, `7-zip.org`, `sourceforge.net`) | Download optional Old PC GPU bypass tools (Mesa3D and standalone 7-Zip) when enabled |

These services receive normal connection data (such as your IP address and standard HTTP User-Agent), as with any website. Their own privacy policies apply to that data.

## Microsoft sign-in

When you sign in, a Microsoft page opens in your default web browser. You type your password there, directly on Microsoft's website. The launcher never sees, collects, or stores your Microsoft password. It only receives an OAuth token to start Minecraft for you, stores it encrypted (`AES-256-GCM`) in `%APPDATA%\.kpelauncher\ms-session.dat` so you stay signed in across restarts, and deletes it permanently as soon as you click **Sign out**.

## Children

While you play with KPE Client, the mod sends your Minecraft username and equipped cape to the cape service, and sends the usernames of players it renders so it can show their capes. As with any web request, the server also sees your IP address. These requests carry no password or access token.

Apart from that, and the sign-in and download services listed above, we do not knowingly collect or store personal data from anyone, including children.

## Changes

If this policy changes, we will update this page, the version number, and the date above.
