# Losses And Uncertainties

## Source Fidelity Limits
- Decompiled Java is a reconstruction from bytecode, not the original authoring source.
- Formatting, blank lines, import order, and some expression choices are inherently lossy.
- The selected source shape comes from Vineflower with a conservative Yarn remap pass; it should be treated as high-confidence reconstruction, not exact provenance.

## Dependency And Build Gaps
- The original Gradle wrapper is absent.
- The original `build.gradle`, `settings.gradle`, and any additional build logic are absent.
- The exact `fabric-api` version is unrecoverable because the packaged metadata uses a wildcard dependency.

## Mapping Limits
- The built JAR records `Fabric-Mapping-Namespace: intermediary`, so Minecraft references in bytecode are not directly human-readable.
- The recovered source remaps only the symbols proven by Yarn `1.21.11+build.4`.
- No broader automated rewrite was applied beyond those confirmed symbol mappings.

## Decompiled Code Artifacts
- The lambda in `CropXP.java` includes an explicit cast to `PlayerBlockBreakEvents.After` from the winning decompiler output.
- The control flow is nested because that is how the chosen output decompiled cleanly.
- The constant fields `MIN_CROP_XP` and `MAX_CROP_XP` are preserved, but bytecode alone does not prove whether the original source referenced them directly at the `nextBetween` call site.

## Absent Mod-Specific Features
- No mixin configuration JSON files were present.
- No mixin classes were present.
- No access widener file was present.
- No access transformer file was present.
- No jar-in-jar dependencies were present.
