# Build Notes

## Layout

- `common/`: loader-neutral config DTOs, JSON codec, validation, persistence, revisions, editor state, gameplay decisions, and tests
- `fabric_common/`: shared Fabric gameplay and Cloth client UI
- `fabric_1_21_common/`: typed Fabric payload implementation shared by 1.21+
- `forge_common/`: Forge server/gameplay/networking code plus a physically separate client folder
- `neoforge_common/`: NeoForge server/gameplay/networking code plus a physically separate client folder
- `modern/` uses Gradle with JDK 25 for Forge 1.21.1 and 1.21.11 and every 26.x target. The root build uses JDK 21 for the other eight targets.
- `gradle/targets.json` is the authoritative list. Source directories can be shared across multiple versions or loaders. In particular, NeoForge 1.20.1 uses Forge APIs. Keep permission checks and other version differences in the adapters named in that matrix.
- Loader/version project folders contain dependency versions, metadata and version-specific adapters.

## Local development

Open the repository root in PowerShell 7. Point `CROPXP_STANDARD_JAVA_HOME` at a JDK 21 installation and `CROPXP_MODERN_JAVA_HOME` at JDK 25. These are local settings. The release script switches between them. The 1.20.1 modules also need a Java 17 toolchain. Gradle can download missing toolchains when online.

```powershell
$env:JAVA_HOME = $env:CROPXP_STANDARD_JAVA_HOME
.\gradlew.bat -PcropLoader=fabric :fabric_1_20_1:test :fabric_1_20_1:verifyReleaseJar
$env:JAVA_HOME = $env:CROPXP_MODERN_JAVA_HOME
.\modern\gradlew.bat -p modern -PcropLoader=forge :forge_1_21_11:verifyReleaseJar
.\scripts\Test-Release.ps1
```

A module named `fabric_1_20_1` writes test XML under `fabric_1_20_1/build/test-results/test` and the distributable JAR under `fabric_1_20_1/build/libs`. Ignore sources and development JARs. See [launch tasks](README.md#build-and-test) and [adding a version](README.md#adding-a-minecraft-target). A passing compilation does not exercise a running server or the GUI.

## Automated gameplay tests

Use a graphical desktop with Python 3.10+, Git and the JDKs above. Run from the checkout. The default runs every target from `gradle/targets.json`. No manual world creation or clicking is needed.

```powershell
python scripts/gameplay/run.py
python scripts/gameplay/run.py --target fabric_1_20_1 --target forge_1_21_1
python scripts/gameplay/run.py --resume
```

The runner copies build inputs to `build/gameplay/<id>/` and adds the test driver there only. It creates a fresh flat world per target, starts a client with its integrated server, runs survival interactions and closes the client. A run replaces only marked test directories. Check `results.json`, the Gradle logs and each module's `run/logs/latest.log` in that copy. The Fabric 1.20.1 client also saves `run/screenshots/cropxp-stats.png`.

Forge 1.21.1 opens the test world on a client tick after the title screen appears. In Forge 52.1.16 and 52.1.24, launching straight into a save with Quick Play could skip the mod's server startup events. Other targets use Quick Play.

Each scenario checks debug output, good and broken reloads, immature wheat, repeated mature breaks, right-click berry picking, collected XP, zero chance, stats in chat, the config screen and saved player totals. The driver invokes server game-mode methods. Dedicated servers, packet latency, input devices and compatibility with other mods need separate coverage.

Clients run sequentially in two Gradle batches with a 150-second limit per client. Warm caches help. Use `--offline` for cached Gradle dependencies. Use `--minimal-assets` to skip optional Gradle asset downloads on a prepared machine. This can produce missing sound and icon warnings. Launchers may still use the network. Keep the same flags with `--resume` to reuse passing results with matching source and test inputs. Omit it for a fresh run after changing the JDK or environment.

## Testing the admin commands

`AdminCommands` builds two Brigadier children. The loader supplies its native owner check and message callbacks. Only the children require owner permission so that the ordinary config command remains available. Keep server changes inside the synchronized config manager. A successful reload advances the revision and invalidates open editors. A failed one blocks saves until a good file is loaded.

Use an isolated test world. Back up the test configuration before editing it. In the console omit the leading slash.

1. Run `/cropxp debug` as owner. Note the reward and revision. As an ordinary player, verify neither admin command is available and `/cropxp config` still opens with CropXP installed.
2. Save `{"enabled":false,"chance":0.25}` in `config/cropxp.json`. Debug should still show the previous values until `/cropxp reload`. Then check for disabled rewards, 25% chance and a newer revision.
3. Save malformed JSON. Reload must return failure, preserve the file, keep the same active revision and log the problem without exposing a server path in chat. Also test a missing file.
4. Restore the backup and reload. Check the original rewards, then try saving a stale open editor. It must not overwrite the restored file.
5. Break ripe and unripe wheat in Survival. Check berry picking, disabled rewards, cancelled breaks, duplicate events, Creative and Spectator mode. For an exact XP check use equal minimum and maximum XP and 100% chance.

## Required checks before release

1. `.\gradlew.bat cleanAllTargets buildAllTargets` succeeds on JDK 21 and `.\modern\gradlew.bat -p modern cleanAllTargets buildModernTargets` succeeds on JDK 25.
2. All common JUnit tests pass.
3. Every client reaches the main menu with its declared GUI dependencies.
4. Fabric command UI works without Mod Menu; optional Mod Menu integration works when installed.
5. Forge and NeoForge native Configure buttons and `/cropxp config` open the same loader editor.
6. Mods-screen Configure buttons edit the local file from the title screen; `/cropxp config` is editable for the singleplayer owner and read-only on dedicated servers.
7. Dedicated Fabric, Forge, and NeoForge servers start; Forge/NeoForge do not contain or require Cloth Config.
8. Unmodded client compatibility is smoke-tested for each server loader.
9. `Publish-Modrinth.ps1 -ReleaseVersion <version> -DryRun` succeeds before its live invocation.

## Release process

### Local packaging

Run `.\Publish-Modrinth.ps1 -ReleaseVersion 1.2.0-dev -PrepareOnly` to run both clean builds and stage all JARs plus `SHA256SUMS.txt` under `build/releases/1.2.0-dev/`. The heading in `MODRINTH_CHANGELOG.md` must match. This mode does not request credentials or call publishing APIs. Gradle may still download dependencies. The release script rejects live development builds.

### Combined release

Use the local GitHub CLI signed in to github.com as Armi1014. The combined path checks the account, a clean working tree at the GitHub main commit, a matching stable version in `gradle.properties`, the shared changelog, and the absence of an existing tag or release. Check the CI results for this commit and complete the play tests above. Set `MODRINTH_TOKEN` in the process environment or supply a Windows DPAPI file via `-PermanentTokenFile`. Never commit credentials. The existing temporary token fallback is consumed and removed only when used.

After setting the intended stable version and committing it, prepare and validate it. The example uses a future stable version.

```powershell
.\Publish-Modrinth.ps1 -ReleaseVersion 1.2.0 -IncludeGitHub -DryRun
```

The first run stages the exact JARs and records the commit next to the bundle. Keep the bundle, checksum list and commit marker together. Gradle's Modrinth upload task uses these staged files. Review the dry run and obtain release approval before performing a live upload.

```powershell
.\Publish-Modrinth.ps1 -ReleaseVersion 1.2.0 -IncludeGitHub -Resume
```

The live command resumes that same set of files. It checks Modrinth loader, game version, filename and SHA512 for each file before creating a GitHub draft. The draft's SHA256 digests must match before publishing. The final check verifies the public assets and tag commit. GitHub and Modrinth are separate services, so interruption can leave a partial release.

- Before a GitHub draft exists, use `-IncludeGitHub -DryRun -Resume` to check a partial upload. Resume skips only matching Modrinth versions. A changed bundle, changed source or mismatched remote version stops the process. Do not rebuild over the original files.
- If a GitHub draft already exists, inspect its tag, author, source and assets. The script refuses to replace it. Resolve the incomplete draft separately before retrying.
- Without `-IncludeGitHub`, the original Modrinth-only workflow is still available. Its manual GitHub Actions job never creates a GitHub release. See [workflow setup](README.md#github-actions).
- Use the [CurseForge uploader](docs/curseforge/README.md#api-uploads) on the same verified release bundle. It runs separately and defaults to a plan without uploads.

## Recovery context

`RECOVERY_REPORT.md`, `LOSSES_AND_UNCERTAINTIES.md`, and `_original_jar_contents/` document the recovered 1.0.0 source baseline. They are retained for provenance and are not part of the runtime implementation.
