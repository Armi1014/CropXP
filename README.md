# CropXP

[![Build and test](https://github.com/Armi1014/CropXP/actions/workflows/ci.yml/badge.svg)](https://github.com/Armi1014/CropXP/actions/workflows/ci.yml)

CropXP awards configurable experience when players harvest mature vanilla or modded crops. Version 1.1.0 is server-authoritative and supports Fabric, Forge, and NeoForge without requiring every connecting client to install the mod.

[Download on Modrinth](https://modrinth.com/mod/agricultureplus) · [Report a bug or request a feature](https://github.com/Armi1014/CropXP/issues)

## Supported targets

| Loader | Minecraft | Java | Configuration UI |
| --- | --- | --- | --- |
| Fabric | 1.20.1 | 17 | Cloth Config 11.1.136 |
| Fabric | 1.21 | 21 | Cloth Config 15.0.140 |
| Fabric | 1.21.1 | 21 | Cloth Config 15.0.140 |
| Fabric | 1.21.11 | 21 | Cloth Config 21.11.153 |
| Fabric | 26.2 | 25 | Cloth Config 26.2.155 |
| Forge | 1.20.1 | 17 | Native Mods screen + vanilla widgets |
| Forge | 1.21.1 | 21 | Native Mods screen + vanilla widgets |
| Forge | 26.2 | 25 | Native Mods screen + vanilla widgets |
| NeoForge | 1.21.1 | 21 | Native Mods screen + vanilla widgets |
| NeoForge | 1.21.11 | 21 | Native Mods screen + vanilla widgets |
| NeoForge | 26.2 | 25 | Native Mods screen + vanilla widgets |

Fabric API and Cloth Config are required on Fabric. Mod Menu is optional. Forge and NeoForge do not use Cloth Config or Mod Menu.

## Issues and feedback

Please report reproducible bugs and feature requests through the [GitHub issue tracker](https://github.com/Armi1014/CropXP/issues). Include the Minecraft version, loader, CropXP version, reproduction steps, and relevant logs. Never include access tokens or private server credentials.

## Gameplay

By default, a mature crop awards 1–3 XP with a 100% chance when it is broken or successfully right-click harvested. Creative players receive no XP unless enabled; Spectator players never receive XP.

CropXP recognizes:

- Vanilla `CropBlock` crops and modded subclasses
- Nether wart, cocoa, sweet berries, pitcher crops, and berry-bearing cave vines
- Other modded crops configured by block ID and mature block-state properties

Right-click XP is awarded only when the same mature block remains and changes to a non-mature state. Break and right-click rewards share a short deduplication window. Automated and fake-player harvesting is intentionally excluded.

## Configuration

The server or integrated world owns the only configuration file:

```text
config/cropxp.json
```

Defaults:

```json
{
  "schemaVersion": 1,
  "enabled": true,
  "xp": {
    "min": 1,
    "max": 3
  },
  "chance": 1.0,
  "allowCreative": false,
  "awardOnBreak": true,
  "awardOnRightClick": true,
  "automaticCropBlockDetection": true,
  "crops": {}
}
```

Example modded crop override:

```json
{
  "examplemod:corn_crop": {
    "enabled": true,
    "xpMin": 2,
    "xpMax": 6,
    "chance": 0.75,
    "matureState": {
      "age": "7"
    }
  }
}
```

Global and override XP values must be 1–1000, and minimum XP cannot exceed maximum XP. Configuration screens show chance as `0–100%`; the JSON file stores the equivalent decimal from `0–1` for backward compatibility. Missing modded block IDs remain in the file and produce an inactive warning. Invalid property names or values are rejected.

Saves are atomic and preserve the previous valid file as `cropxp.json.bak`. If the existing file is malformed, CropXP leaves it untouched, runs with the last valid configuration or defaults, and disables GUI saving until the file is repaired.

## Configuration screens

The loader's **Mods → CropXP → Config** button edits this installation's local `config/cropxp.json` at any time, including from the title screen or while connected to another server. Local changes apply immediately to a running singleplayer world and otherwise apply the next time a singleplayer world starts.

Run `/cropxp config` while connected to inspect the active world's authoritative settings. In singleplayer, the world owner can also save through that screen. On a dedicated server it is read-only: the server owner edits `config/cropxp.json` on the server and restarts it to apply changes.

- Fabric opens the Cloth Config editor. `/cropxp config` works without Mod Menu; when Mod Menu is installed, its Configure button edits the local configuration from any screen.
- Forge and NeoForge expose `Mods → CropXP → Config` through native configuration-screen hooks and edit the local configuration from any screen.
- The Mods-screen editor never changes a dedicated server's settings. `/cropxp config` shows the connected server's effective settings read-only.
- A client without CropXP receives a chat explanation when it tries to use the command. Such clients can still join and receive server-side CropXP gameplay.

## Build and test

Run the root/standard build with JDK 21 and the isolated `modern` build with JDK 25. The targets themselves use Java 17 for Minecraft 1.20.1, Java 21 for the 1.21.x line, and Java 25 for Minecraft 26.2. GitHub Actions selects the correct build JDK automatically.

```powershell
.\gradlew.bat cleanAllTargets buildAllTargets
.\modern\gradlew.bat -p modern clean buildModernTargets
```

The root build covers the original seven released targets. The `modern` build covers Forge 1.21.1 plus Fabric, Forge, and NeoForge 26.2.

Run one client:

```powershell
.\gradlew.bat runClient_1_20_1
.\gradlew.bat runClient_1_21
.\gradlew.bat runClient_1_21_1
.\gradlew.bat runClient_1_21_11
.\gradlew.bat runClient_forge_1_20_1
.\gradlew.bat runClient_neoforge_1_21_1
.\gradlew.bat runClient_neoforge_1_21_11
.\modern\gradlew.bat -p modern :forge_1_21_1:runClient
.\modern\gradlew.bat -p modern :fabric_26_2:runClient
.\modern\gradlew.bat -p modern :forge_26_2:runClient
.\modern\gradlew.bat -p modern :neoforge_26_2:runClient
```

Add `-PincludeModMenuRuntime=true` to a Fabric client command to test the optional Mod Menu Configure button. Without that property, the same launch verifies that `/cropxp config` works with Cloth Config and no Mod Menu.

Loader-specific `runServer` tasks are also available. Development servers stop at the EULA prompt until the generated run directory has an accepted `eula.txt`.

## Modrinth publication

`Publish-Modrinth.ps1` publishes the complete eleven-target release matrix for the version supplied with `-ReleaseVersion`. It performs both clean builds, updates the project to CC0-1.0/client-optional/server-required, and checks live version numbers before every upload. It stops at the first failure, reports the exact partial state, and supports safe resumed publishing.

Dry-run the complete payload first:

```powershell
.\Publish-Modrinth.ps1 -ReleaseVersion 1.1.1 -DryRun
```

After a partial publication, use resume mode so versions already visible on Modrinth are skipped:

```powershell
.\Publish-Modrinth.ps1 -ReleaseVersion 1.1.1 -DryRun -Resume
.\Publish-Modrinth.ps1 -ReleaseVersion 1.1.1 -Resume
```

Live publication:

```powershell
.\Publish-Modrinth.ps1 -ReleaseVersion 1.1.1
```

The token is read from `MODRINTH_TOKEN`, the temporary `%USERPROFILE%\.codex\modrinth-token.tmp`, or the Windows DPAPI-encrypted `%USERPROFILE%\.codex\modrinth-token.dpapi`; it is never stored in the project.

## GitHub Actions

`Build and test` runs automatically for pushes to `main` and for pull requests. Its two parallel jobs build and test the seven standard targets and four modern targets, then retain the release JARs as downloadable workflow artifacts for 14 days.

`Release to Modrinth` is manual-only. Before using it, create a GitHub environment named `modrinth-release`, add an environment secret named `MODRINTH_TOKEN`, and optionally require approval for that environment. Update `MODRINTH_CHANGELOG.md`, then run the workflow from the repository's Actions page. Dry-run is enabled by default; a live run requires dry-run to be disabled and the confirmation value to be exactly `PUBLISH`.

CropXP is released under [CC0 1.0 Universal](https://creativecommons.org/publicdomain/zero/1.0/).
