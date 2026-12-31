# CurseForge submission kit

Prepared for the stable 1.1.2 files. Verify name availability in the [submission form](https://authors.curseforge.com/#/projects/create/choose-game) before publishing.

| Field | Suggested value |
| --- | --- |
| Game and type | Minecraft Java Edition, Mods |
| Name | CropXP |
| Slug | cropxp (subject to availability) |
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

## Files

Use the [1.1.2 upload sheet](uploads-1.1.2.csv) and upload each matching **JAR individually** as a release. Do not upload the submission ZIP, source archives or development builds. Each file has exactly one loader and one game version. Use the same binaries as the [GitHub release](https://github.com/Armi1014/CropXP/releases/tag/v1.1.2). Verify the SHA256 column first.

Start with Fabric 26.2, NeoForge 1.21.1, Fabric 1.21.11 and Forge 1.20.1. Add the remaining files where the exact versions are supported in the form. Never substitute a similar game version. Add Fabric dependencies per file, not to the entire project. Note the NeoForge 47.1.106 requirement on Minecraft 1.20.1 and beta loader builds on 26.2 and 26.4.1.

Review the [submission guide](https://support.curseforge.com/support/solutions/articles/9000199552-overview-of-the-project-submission-page) before submitting.
