# CurseForge submission kit

Prepared for the stable 1.1.2 files. The listing has not been submitted. Verify name availability in the [submission form](https://authors.curseforge.com/#/projects/create/choose-game) before publishing.

| Field | Suggested value |
| --- | --- |
| Game and type | Minecraft Java Edition, Mods |
| Name | CropXP |
| Slug | cropxp (subject to availability) |
| Summary | Earn XP from ripe crops and berries. Set the chance and XP per crop, even on servers where players don't have the mod. |
| Categories | Farming, Server Utility where available |
| License | CC0-1.0 |
| Avatar | [512 × 512 PNG](../../common/src/main/resources/assets/cropxp/icon.png) |
| Description | [English copy](description.md) |
| Source | https://github.com/Armi1014/CropXP |
| Issues | https://github.com/Armi1014/CropXP/issues |

## Gallery order

1. [Harvest at sunset](../media/sunset.png) • Ripe wheat drops seeds, wheat and XP.
2. [Before](../media/field.png) • Let the field ripen before harvesting.
3. [After](../media/wheat.png) • Gather the XP orbs with your crops.
4. [Settings](../media/settings.png) • Pick an XP range and a chance per harvest.

Captured on a development build. These four features are available in 1.1.2. Hold back the [debug shot](../media/debug.png) and the two admin commands until 1.2.0. The stable files still have the original in-game icon.

## Files

Use the [1.1.2 upload sheet](uploads-1.1.2.csv) and upload each matching **JAR individually** as a release. Do not upload the submission ZIP, source archives or development builds. Each file has exactly one loader and one game version. Use the same binaries as the [GitHub release](https://github.com/Armi1014/CropXP/releases/tag/v1.1.2). Verify the SHA256 column first.

Start with Fabric 26.2, NeoForge 1.21.1, Fabric 1.21.11 and Forge 1.20.1. Add the remaining files where the exact versions are supported in the form. Never substitute a similar game version. Add Fabric dependencies per file, not to the entire project. Note the NeoForge 47.1.106 requirement on Minecraft 1.20.1 and beta loader builds on 26.2 and 26.4.1.

Review the [submission guide](https://support.curseforge.com/support/solutions/articles/9000199552-overview-of-the-project-submission-page) before submitting.
