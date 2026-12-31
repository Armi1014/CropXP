# CropXP

[![Build and test](https://github.com/Armi1014/CropXP/actions/workflows/ci.yml/badge.svg)](https://github.com/Armi1014/CropXP/actions/workflows/ci.yml)

**Grow wheat. Pick berries. Earn XP.** A ripe crop drops 1–3 XP by default. Pick it early and you get none. Change the rewards per crop, or keep the defaults and start farming.

[![CropXP farm at golden hour, with wheat fields and a windmill](docs/media/01-cropxp.jpg)](docs/GALLERY.md)

Install CropXP in singleplayer or on a server. Players can earn XP without installing the mod on their clients. Choose one file for your Minecraft version and loader. Fabric also needs Fabric API and Cloth Config.

**Latest release** [1.1.2](https://github.com/Armi1014/CropXP/releases/tag/v1.1.2) · **Development** 1.2.0-dev · [Gallery](docs/GALLERY.md) · [Developer guide](BUILD_NOTES.md)

[Download on Modrinth](https://modrinth.com/mod/agricultureplus) · [Report a bug or request a feature](https://github.com/Armi1014/CropXP/issues)

## Supported targets

| Loader | Minecraft | Java | Configuration UI |
| --- | --- | --- | --- |
| Fabric | 1.20.1 | 17 | Cloth Config 11.1.136 |
| Fabric | 1.21 | 21 | Cloth Config 15.0.140 |
| Fabric | 1.21.1 | 21 | Cloth Config 15.0.140 |
| Fabric | 1.21.11 | 21 | Cloth Config 21.11.153 |
| Fabric | 26.1.2 | 25 | Cloth Config 26.1.170 |
| Fabric | 26.2 | 25 | Cloth Config 26.2.155 |
| Fabric | 26.3 | 25 | Cloth Config 26.3.172 |
| Fabric | 26.4.1 | 25 | Cloth Config 26.4.173 |
| Forge | 1.20.1 | 17 | Native Mods screen + vanilla widgets |
| Forge | 1.21.1 | 21 | Native Mods screen + vanilla widgets |
| Forge | 1.21.11 | 21 | Native Mods screen + vanilla widgets |
| Forge | 26.1.2 | 25 | Native Mods screen + vanilla widgets |
| Forge | 26.2 | 25 | Native Mods screen + vanilla widgets |
| Forge | 26.3 | 25 | Native Mods screen + vanilla widgets |
| Forge | 26.4.1 | 25 | Native Mods screen + vanilla widgets |
| NeoForge | 1.20.1 | 17 | Native Mods screen + vanilla widgets |
| NeoForge | 1.21.1 | 21 | Native Mods screen + vanilla widgets |
| NeoForge | 1.21.11 | 21 | Native Mods screen + vanilla widgets |
| NeoForge | 26.1.2 | 25 | Native Mods screen + vanilla widgets |
| NeoForge | 26.2 | 25 | Native Mods screen + vanilla widgets |
| NeoForge | 26.3 | 25 | Native Mods screen + vanilla widgets |
| NeoForge | 26.4.1 | 25 | Native Mods screen + vanilla widgets |

Fabric API and Cloth Config are required on Fabric. Mod Menu is optional. Forge and NeoForge do not use Cloth Config or Mod Menu.

Minecraft 1.20.1 uses NeoForge 47.1.106. This loader still uses Forge's API and `META-INF/mods.toml`. The NeoForge JAR is built against the NeoForged distribution. Install only the file for your loader. Forge 1.21.11 was tested with Forge 61.2.7.

The 26.2 and 26.4.1 NeoForge builds target NeoForge 26.2.0.54-beta and 26.4.1.8-beta respectively. Use the exact Minecraft version listed on the file.

Release files follow `cropxp-<loader>-<minecraft>-<version>.jar`, for example `cropxp-fabric-26.3-1.1.2.jar`. For that release, the in-game version is `1.1.2`. Modrinth displays `1.1.2 | Fabric 26.3` and uses `1.1.2-fabric-26.3` as the unique version number for updates and duplicate detection.

## Issues and feedback

Please report reproducible bugs and feature requests through the [GitHub issue tracker](https://github.com/Armi1014/CropXP/issues). Include the Minecraft version, loader, CropXP version, reproduction steps, and relevant logs. Never include access tokens or private server credentials.

## Gameplay

By default, a mature crop awards 1–3 XP with a 100% chance when it is broken or successfully right-click harvested. Creative players receive no XP unless enabled; Spectator players never receive XP.

CropXP recognizes:

- Vanilla `CropBlock` crops and modded subclasses
- Nether wart, cocoa, sweet berries, pitcher crops, and berry-bearing cave vines
- Fully grown melon and pumpkin stems (age 7). The fruit itself does not give XP by default.
- Other modded crops configured by block ID and mature block-state properties

Right-click XP is awarded only when the same mature block remains and changes to a non-mature state. Break and right-click rewards share one chance roll per crop position and dimension for the current tick and the next tick, even if the roll fails. NeoForge checks the final cancellation state and block change at tick end. CropXP excludes Fabric and NeoForge fake players and checks the active server player on Forge. Machines that impersonate the actual connected player cannot always be distinguished from manual harvesting.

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

Use JSON booleans and numbers for the switches, XP limits and chances. State property values must be strings. Unknown or repeated keys and incorrect types are rejected to prevent a typo from silently changing rewards. Omitted settings use defaults.

Saves use a temporary file and atomic replacement where supported. They preserve the previous valid file as `cropxp.json.bak`. If the file changes or disappears while the editor is open, the save is rejected. Reopen the local editor to load the latest settings. On 1.1.2, restart the world or server after a manual edit. In 1.2.0-dev use `/cropxp reload`. If the existing file is malformed, CropXP leaves it untouched, runs with the last valid configuration or defaults, and disables GUI saving until the file is repaired.

## Configuration screens

The loader's **Mods → CropXP → Config** button edits this installation's local `config/cropxp.json` at any time, including from the title screen or while connected to another server. Local changes apply immediately to a running singleplayer world and otherwise apply the next time a singleplayer world starts.

Run `/cropxp config` while connected to inspect the active world's authoritative settings. In singleplayer, the world owner can also save through that screen. On a dedicated server it is read-only: the server owner edits `config/cropxp.json` on the server.

- Fabric opens the Cloth Config editor. `/cropxp config` works without Mod Menu; when Mod Menu is installed, its Configure button edits the local configuration from any screen.
- Forge and NeoForge expose `Mods → CropXP → Config` through native configuration-screen hooks and edit the local configuration from any screen.
- The Mods-screen editor never changes a dedicated server's settings. `/cropxp config` shows the connected server's effective settings read-only.
- A client without CropXP receives a chat explanation when it tries to use the command. Such clients can still join and receive server-side CropXP gameplay.

## Harvest stats (1.2.0-dev)

Use `/cropxp stats` to see your harvest count and the XP dropped for you in this world. The compact chat panel works without operator permissions or a client mod. A mature, eligible harvest counts even if the chance roll gives no XP. Picking up another player's XP does not change your total.

The server saves changed totals to `<world>/data/cropxp/<uuid>.txt` every 1,200 ticks and on clean shutdown. Back up this folder with the world. Counting starts when the feature is installed.

## Admin commands (1.2.0-dev)

Use these from the server console (omit the slash) or as a player with owner permissions (level 4). The client does not need CropXP for these commands. On singleplayer, enable commands to use them.

| Command | Result |
| --- | --- |
| `/cropxp reload` | Read and validate `config/cropxp.json` immediately. A failed reload leaves rewards unchanged and writes the reason to the server log. Correct the file, reload, then reopen any old settings screen. |
| `/cropxp debug` | Show effective global XP, chance, harvest methods, Creative mode, automatic crop detection, override and warning counts, and the active revision. This command only reads memory. |

Players can still use `/cropxp config` with CropXP installed locally. This command has separate editing permissions.

## Build and test

Run the root/standard build with JDK 21 and the isolated `modern` build with JDK 25. The targets themselves use Java 17 for Minecraft 1.20.1, Java 21 for the 1.21.x line, and Java 25 for Minecraft 26.x. GitHub Actions selects the correct build JDK automatically.

```powershell
.\gradlew.bat cleanAllTargets buildAllTargets
.\modern\gradlew.bat -p modern cleanAllTargets buildModernTargets
```

Both aggregate tasks run each module's tests and check the actual release JAR, including the mod version, Minecraft version, entry point and icon. Use `:module:verifyReleaseJar` to build and check just one target. The two builds share the release version in `gradle.properties`.

To configure just one loader, add `-PcropLoader=fabric`, `-PcropLoader=forge` or `-PcropLoader=neoforge`. For example, `.\modern\gradlew.bat -p modern -PcropLoader=fabric :fabric_26_3:verifyReleaseJar` skips Forge and NeoForge setup. Omit the filter for full release builds.

Run one client:

```powershell
.\gradlew.bat runClient_1_20_1
.\gradlew.bat runClient_1_21
.\gradlew.bat runClient_1_21_1
.\gradlew.bat runClient_1_21_11
.\gradlew.bat runClient_forge_1_20_1
.\gradlew.bat runClient_neoforge_1_20_1
.\gradlew.bat runClient_neoforge_1_21_1
.\gradlew.bat runClient_neoforge_1_21_11
.\modern\gradlew.bat -p modern :forge_1_21_1:runClient
.\modern\gradlew.bat -p modern :forge_1_21_11:runClient
.\modern\gradlew.bat -p modern :fabric_26_2:runClient
.\modern\gradlew.bat -p modern :forge_26_2:runClient
.\modern\gradlew.bat -p modern :neoforge_26_2:runClient
```

Add `-PincludeModMenuRuntime=true` to a Fabric client command to test the optional Mod Menu Configure button. Without that property, the same launch verifies that `/cropxp config` works with Cloth Config and no Mod Menu.

Loader-specific `runServer` tasks are also available. Development servers stop at the EULA prompt until the generated run directory has an accepted `eula.txt`.

## Adding a Minecraft target

1. Copy the nearest compatible loader module, including its resource templates and version-specific Java adapters. Exclude generated directories such as `build`, `run` and `.gradle`. Name the module after the loader and Minecraft version with dots replaced by underscores.
2. Add one entry to [gradle/targets.json](gradle/targets.json). For example, the existing Forge 1.21.1 module uses the modern Gradle build with Java 21 output and two source directories.

   ```json
   {"loader":"forge","minecraft":"1.21.1","build":"modern","java":21,"sources":["forge_common","forge_1_21_common"]}
   ```

3. Choose `standard` or `modern` according to the required Gradle plugins. Update the module's `build.gradle` dependencies, mappings and loader metadata. The shared source directories are explicit. If Minecraft changes an API, add a version adapter or a separate source directory. Never infer compatibility from a version number alone.
4. Run both aggregate builds above. The manifest drives project inclusion, source selection, build and clean tasks, client shortcuts, CI builds and publication order. The existing CI jobs cover additions to either family automatically.
5. Launch the new client and a dedicated server. Check mature and immature crops, berry picking, stems, cancelled breaks, automated harvests, XP chance limits, the config UI and a client without CropXP. Test the actual release JAR against each game version before listing it. Update the support table and changelog.

## Release preparation

Run `./Publish-Modrinth.ps1 -ReleaseVersion 1.2.0-dev -PrepareOnly` from PowerShell 7 with both build JDKs configured. It creates a local set of verified JARs and checksums without publishing. See the [release guide](BUILD_NOTES.md#release-process) for the combined GitHub and Modrinth procedure, resume checks and the manual Modrinth workflow. [CurseForge listing materials](docs/curseforge/README.md) are separate.

## GitHub Actions

`Build and test` runs automatically for pushes to `main` and for pull requests. Its two parallel jobs build and test the standard and modern targets, then retain the release JARs as downloadable workflow artifacts for 14 days.

`Release to Modrinth` is manual-only. Before using it, create a GitHub environment named `modrinth-release`, add an environment secret named `MODRINTH_TOKEN`, and optionally require approval for that environment. Update `MODRINTH_CHANGELOG.md`, then run the workflow from the repository's Actions page. Dry-run is enabled by default; a live run requires dry-run to be disabled and the confirmation value to be exactly `PUBLISH`.

CropXP is released under [CC0 1.0 Universal](https://creativecommons.org/publicdomain/zero/1.0/).
