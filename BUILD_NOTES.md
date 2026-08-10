# Build Notes

## Layout

- `common/`: loader-neutral config DTOs, JSON codec, validation, persistence, revisions, editor state, gameplay decisions, and tests
- `fabric_common/`: shared Fabric gameplay and Cloth client UI
- `fabric_1_21_common/`: typed Fabric payload implementation shared by 1.21+
- `forge_common/`: Forge server/gameplay/networking code plus a physically separate client folder
- `neoforge_common/`: NeoForge server/gameplay/networking code plus a physically separate client folder
- `modern/`: isolated Gradle build for Forge 1.21.1 and the Fabric, Forge, and NeoForge 26.2 targets
- Loader/version project folders: dependency versions, metadata, and version-specific adapters

## Required checks before release

1. `.\gradlew.bat cleanAllTargets buildAllTargets` succeeds on JDK 21 and `.\modern\gradlew.bat -p modern clean buildModernTargets` succeeds on JDK 25.
2. All common JUnit tests pass.
3. Every client reaches the main menu with its declared GUI dependencies.
4. Fabric command UI works without Mod Menu; optional Mod Menu integration works when installed.
5. Forge and both NeoForge native Configure buttons and `/cropxp config` open the same loader editor.
6. Mods-screen Configure buttons edit the local file from the title screen; `/cropxp config` is editable for the singleplayer owner and read-only on dedicated servers.
7. Dedicated Fabric, Forge, and NeoForge servers start; Forge/NeoForge do not contain or require Cloth Config.
8. Unmodded client compatibility is smoke-tested for each server loader.
9. `Publish-Modrinth.ps1 -ReleaseVersion <version> -DryRun` succeeds before its live invocation.

## Recovery context

`RECOVERY_REPORT.md`, `LOSSES_AND_UNCERTAINTIES.md`, and `_original_jar_contents/` document the recovered 1.0.0 source baseline. They are retained for provenance and are not part of the 1.1.0 runtime implementation.
