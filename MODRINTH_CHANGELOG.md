# CropXP 1.1.0

- Added server-authoritative configuration in `config/cropxp.json`.
- Added in-game configuration screens. Fabric uses Cloth Config; Forge and NeoForge use their native Mods-screen Configure buttons and vanilla widgets.
- Added `/cropxp config` for every loader. Singleplayer owners can edit every setting; dedicated-server settings are read-only in game and are changed in `config/cropxp.json` by the server owner.
- Loader Configure buttons can edit the local `config/cropxp.json` at any time, including from the title screen; these local settings never override a dedicated server.
- Added configurable XP range, chance, Creative rewards, break rewards, right-click rewards, and automatic `CropBlock` detection.
- Added per-block enablement, XP/chance overrides, and custom mature-state properties for modded crops.
- Added special handling for nether wart, cocoa, sweet berries, pitcher crops, and berry-bearing cave vines.
- Added right-click harvest rewards with mature-to-harvested transition checks and duplicate prevention.
- Added atomic configuration saves, backups, validation, unresolved-mod warnings, and revision conflict protection.
- Clients without CropXP can still join a CropXP server and receive its gameplay behavior.
- Added Fabric 1.21, Forge 1.20.1, NeoForge 1.21.1, and NeoForge 1.21.11 releases to the public matrix.

License: CC0-1.0.
