# CurseForge submission kit

Project 1924706. All 22 stable 1.1.2 files have been submitted, including two reported by the author. See the [submission records](submitted-1.1.2.csv) for the 20 API file IDs. Check approval in Authors.

| Field | Suggested value |
| --- | --- |
| Game and type | Minecraft Java Edition, Mods |
| Name | CropXP |
| Project ID | 1924706 |
| Summary | Earn XP from ripe crops and berries. Set the chance and XP per crop, even on servers where players don't have the mod. |
| Categories | Farming, Server Utility where available |
| License | CC0-1.0 |
| Avatar | [512 × 512 PNG](icon-1.1.2.png) |
| Description | [English copy](description.md) |
| Source | https://github.com/Armi1014/CropXP |
| Issues | https://github.com/Armi1014/CropXP/issues |

## Gallery order

1. [Harvest crops. Earn XP.](../media/01-cropxp.jpg) • CropXP adds experience to your harvest.
2. [Golden hour](../media/02-wheat.jpg) • Ripe wheat drops 1–3 XP by default, alongside wheat and seeds.
3. [Down the carrot rows](../media/03-carrots.jpg) • Gather the carrots and collect the XP orbs before moving to the next row.
4. [After sunset](../media/04-sweet-berries.jpg) • Right-click a ripe sweet berry bush to pick the berries and earn XP. The bush stays planted.
5. [Survival harvest](../media/05-potatoes.jpg) • Pick up XP in Survival as you dig up potatoes.
6. [Underground harvest](../media/06-glow-berries.jpg) • Pick glow berries from cave vines and collect XP underground.
7. [Your reward rules](../media/07-settings.png) • Set the XP range, reward chance and crop overrides in the Fabric settings screen.

The images show the published Fabric 1.20.1 build of CropXP 1.1.2 in a staged Minecraft world. The cover has a promotional title. The lighting comes from [Complementary Reimagined](https://modrinth.com/shader/complementary-reimagined/version/fokAwHpM) with Iris. The shader is optional. Keep the 1.2.0-dev commands out of this release.

## API uploads

The [Authors dashboard](https://authors.curseforge.com/#/projects/1924706/files) is the source of truth for moderation and visibility. Use the [author upload API](https://support.curseforge.com/support/solutions/articles/9000197321-curseforge-upload-api) with PowerShell 7 on Windows. The script targets CropXP project 1924706 only. It submits individual release JARs for automatic publication after approval. Project artwork, screenshots and listing text are managed separately in Authors.

Run `.\scripts\Save-CurseForgeToken.ps1` once and paste the [author token](https://authors.curseforge.com/#/settings/api-tokens) at the masked prompt. Windows protects it with the current account's DPAPI key in `%USERPROFILE%\.codex\secrets\cropxp-curseforge.dpapi`. Never put a token in the command line, repository, changelog or logs.

Use the exact bundle prepared for GitHub and Modrinth. For 1.1.2 use the original release files and `SHA256SUMS.txt`. The [upload sheet](uploads-1.1.2.csv) pins the original checksums, including the five Forge files that predate shared source changes. The two 26.2 Fabric and Forge files were submitted manually. For each stable release, keep confirmed submission IDs in the matching `submitted-<version>.csv` to prevent re-uploading from another machine. Use `manual` when the author confirms a prior upload without an ID.

```powershell
# Example for a future stable version. Omit -Upload to validate without writing to CurseForge.
$release = @{ Version = '1.2.0'; Bundle = '.\build\releases\1.2.0' }
.\scripts\Publish-CurseForge.ps1 @release
# Only after approval to publish
.\scripts\Publish-CurseForge.ps1 @release -Upload -Limit 1
.\scripts\Publish-CurseForge.ps1 @release -Upload
```

The plan checks every checksum, the loader metadata path, changelog heading and live Minecraft, loader, Java and environment IDs before any POST. A new game series requires a reviewed Java Edition version group. Fabric API and Cloth Config are required on Fabric. Mod Menu is optional. Forge and NeoForge have no additional dependencies.

The uploader stores one receipt per JAR in `%LOCALAPPDATA%\CropXP\CurseForge\1924706\<version>`. Keep these receipts when moving machines. A file ID confirms submission, not approval. If a submission has no ID, the next run stops. Check the dashboard before reconciling its receipt. Set the confirmed ID for a matching file, or move the pending receipt aside only if the upload definitely failed. The upload API does not inventory manual submissions. Check for these in Authors before each release.

Review the [submission guide](https://support.curseforge.com/support/solutions/articles/9000199552-overview-of-the-project-submission-page) before submitting.
