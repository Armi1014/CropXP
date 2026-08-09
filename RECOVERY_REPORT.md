# CropXP Recovery Report

## Artifact Summary
- Source artifact: `cropxp-1.0.0.jar`
- Detected loader: Fabric
- Detected mod id/name/version: `cropxp` / `CropXP` / `1.0.0`
- Detected entrypoint: `net.laslow.cropxp.CropXP`
- Detected Minecraft version: `1.21.11`
- Detected Fabric Loader version: `0.18.4`
- Detected Loom version: `1.14.10`
- Detected Java target: 21
- Detected mapping namespace inside the built JAR: Fabric intermediary
- Selected remap target for recovered source: Yarn `1.21.11+build.4`

## Archive Inspection
- Total archive entries recovered into `_original_jar_contents/`: 11
- Class files: 1
- Non-class resources preserved exactly:
  - `fabric.mod.json`
  - `LICENSE_cropxp`
  - `META-INF/MANIFEST.MF`
  - `assets/cropxp/icon.png`
- No mixin configs were present.
- No access widener or access transformer files were present.
- No Forge, NeoForge, or Quilt metadata files were present.
- No nested JARs or jar-in-jar dependencies were present.

## What Recovered Well
- The JAR contains a single mod entrypoint class, so the code surface is small and fully enumerable.
- The mod package/class name was preserved in the built artifact: `net.laslow.cropxp.CropXP`.
- The class file contains `Compiled from "CropXP.java"`, indicating Java-originated bytecode rather than Kotlin/Scala/Groovy.
- Local variable names in the event lambda were recoverable from bytecode debug information.
- Fabric metadata was complete enough to identify the loader, Minecraft version, Java target, entrypoint, and dependency floor values.
- Yarn `1.21.11+build.4` resolves every Minecraft intermediary symbol used by this class to a human-readable named symbol.

## What Is Uncertain Or Lossy
- Exact original formatting, whitespace, and import ordering are not recoverable.
- Exact original control-flow style is not recoverable. The selected Vineflower output preserves logic, but the original source may have used early returns rather than nested `if` blocks.
- The presence of `MIN_CROP_XP` and `MAX_CROP_XP` fields is proven by bytecode, but the bytecode does not prove whether the original source referenced those constants at the call site or used literals there.
- The explicit `(After)` cast on the lambda comes from the selected decompiler output and may be a decompiler artifact rather than original source.
- The recovered source remaps only symbols proven against Yarn `1.21.11+build.4`; it does not claim byte-for-byte equivalence with the original development sources.

## What Could Not Be Recovered
- Original Gradle files, Gradle wrapper, and any unpublished build scripts.
- The exact original `fabric-api` version. The JAR only declares `"fabric-api": "*"`.
- Any original comments, tests, README files, CI configuration, or repository metadata not packaged into the JAR.

## Decompiler Selection

| Class / Package | Vineflower | CFR | Chosen Tool | Reason |
| --- | --- | --- | --- | --- |
| `net.laslow.cropxp.CropXP` | Clean lambda body, pattern matching preserved, fewer noisy casts | Extra casts, noisier decompilation header, same logic | Vineflower 1.11.2 | Best readability with no loss of proven logic |

## Output Layout
- `_original_jar_contents/`: byte-faithful extraction of the original JAR
- `src/main/java/`: recovered source tree
- `src/main/resources/`: exact preserved non-class resources at jar-relative paths
- `build.gradle`, `settings.gradle`, `gradle.properties`: conservative rebuild scaffold
