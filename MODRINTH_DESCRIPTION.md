# CropXP

Break a fully grown wheat plant and you get **1–3 XP** along with the wheat and seeds. Harvest it too early and you get no XP. Picking sweet berries or glow berries works too.

CropXP also works with many modded crops. If a mod lets you right-click to harvest, the plant needs to stay in place and return to an unripe state for the reward to trigger. CropXP doesn't add a replanting mechanic.

## Installation

Choose the file for your Minecraft version and loader.

- **Fabric** needs [Fabric API](https://modrinth.com/mod/fabric-api) and [Cloth Config](https://modrinth.com/mod/cloth-config). [Mod Menu](https://modrinth.com/mod/modmenu) adds a shortcut to the settings.
- **Forge and NeoForge** need no extra mods.

For singleplayer, put the JAR in your mods folder. For multiplayer, install it on the server. Players can earn XP without installing CropXP on their clients.

## Changing the rewards

Use `/cropxp config` with CropXP installed on your client. In singleplayer you can change the XP range, reward chance and individual crops. For example, you can give wheat a 50% chance to drop XP and leave carrots at 100%.

On a dedicated server the command shows the current settings. To change them, edit `config/cropxp.json` on the server and restart it.

[Report a bug](https://github.com/Armi1014/CropXP/issues)
