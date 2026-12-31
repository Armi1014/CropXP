"""Run real Minecraft survival scenarios in an isolated copy of the build."""

import argparse
import gzip
import hashlib
import json
import os
import re
import shutil
import struct
import subprocess as sp
import sys
from pathlib import Path

SOURCE = Path(__file__).resolve().parents[2]
TEMPLATE = Path(__file__).with_name("CropTest.java.in")


# Minimal big-endian NBT for deterministic flat worlds, without shipping saves.
def txt(s):
    return struct.pack(">H", len(s.encode())) + s.encode()


def compound(**kw):
    return b"".join(bytes([t]) + txt(k) + v for k, (t, v) in kw.items()) + b"\0"


def num(i):
    return 3, struct.pack(">i", i)


def st(s):
    return 8, txt(s)


def obj(**kw):
    return 10, compound(**kw)


def seq(*v):
    return 9, bytes([v[0][0]]) + struct.pack(">i", len(v)) + b"".join(x[1] for x in v)


def flat(world, mc):
    layers = seq(
        *[
            obj(height=num(n), block=st("minecraft:" + b))
            for b, n in [("bedrock", 1), ("dirt", 2), ("grass_block", 1)]
        ]
    )
    overworld = obj(
        type=st("minecraft:overworld"),
        generator=obj(
            type=st("minecraft:flat"),
            settings=obj(biome=st("minecraft:plains"), layers=layers),
        ),
    )

    def dim(d, b):
        return obj(
            type=st("minecraft:" + d),
            generator=obj(
                type=st("minecraft:noise"),
                settings=st("minecraft:" + b),
                biome_source=obj(
                    **(
                        {
                            "type": st("minecraft:multi_noise"),
                            "preset": st("minecraft:nether"),
                        }
                        if b == "nether"
                        else {"type": st("minecraft:the_end")}
                    )
                ),
            ),
        )

    dims = obj(
        **{
            "minecraft:overworld": overworld,
            "minecraft:the_nether": dim("the_nether", "nether"),
            "minecraft:the_end": dim("the_end", "end"),
        }
    )

    def write(file, data):
        path = world / file
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(gzip.compress(b"\x0a\0\0" + data))

    # The split save format avoids an interactive upgrade prompt on 26.x.
    if mc.startswith("26."):
        version = num({"26.1.2": 4790, "26.2": 4903, "26.3": 5023, "26.4.1": 5141}[mc])
        no = (1, b"\0")
        yes = (1, b"\1")
        zero = (5, b"\0" * 4)
        write(
            "level.dat",
            compound(
                Data=obj(
                    difficulty_settings=obj(
                        difficulty=st("peaceful"), hardcore=no, locked=no
                    ),
                    LastPlayed=(4, struct.pack(">q", 123456)),
                    spawn=obj(
                        pos=(11, struct.pack(">iiii", 3, 0, -60, 0)),
                        pitch=zero,
                        dimension=st("minecraft:overworld"),
                        yaw=zero,
                    ),
                    Version=obj(
                        Snapshot=no, Series=st("main"), Id=version, Name=st(mc)
                    ),
                    LevelName=st("CropXP QA"),
                    initialized=yes,
                    GameType=num(0),
                    DataVersion=version,
                    allowCommands=yes,
                    version=num(19133),
                )
            ),
        )
        write(
            "data/minecraft/world_gen_settings.dat",
            compound(
                data=obj(
                    seed=(4, struct.pack(">q", 42)),
                    generate_structures=no,
                    dimensions=dims,
                ),
                DataVersion=version,
            ),
        )
        write(
            "data/minecraft/game_rules.dat",
            compound(
                data=obj(
                    **{
                        "minecraft:advance_time": no,
                        "minecraft:spawn_mobs": no,
                        "minecraft:random_tick_speed": num(0),
                    }
                ),
                DataVersion=version,
            ),
        )
        return
    return b"\x0a\0\0" + compound(
        Data=obj(
            DragonFight=obj(),
            DataVersion=num(3465),
            version=num(19133),
            LevelName=st("CropXP QA"),
            GameType=num(0),
            allowCommands=(1, b"\1"),
            Difficulty=(1, b"\0"),
            initialized=(1, b"\1"),
            SpawnX=num(0),
            SpawnZ=num(0),
            SpawnY=num(-60),
            GameRules=obj(
                doMobSpawning=st("false"),
                randomTickSpeed=st("0"),
                doDaylightCycle=st("false"),
            ),
            WorldGenSettings=obj(
                seed=(4, struct.pack(">q", 42)),
                dimensions=dims,
                generate_features=(1, b"\0"),
            ),
        )
    )


def driver(t, template):
    yarn = t["loader"] == "fabric" and t["build"] == "standard"
    imports = (
        "block.Blocks block.CropBlock block.SweetBerryBushBlock util.math.Direction "
        "util.math.Vec3d util.Hand util.hit.BlockHitResult"
        if yarn
        else "world.level.block.Blocks world.level.block.CropBlock world.level.block.SweetBerryBushBlock "
        "core.Direction world.phys.Vec3 world.InteractionHand world.phys.BlockHitResult"
    )
    if yarn:
        cmd = "server.getCommandManager().getDispatcher().execute(command, server.getCommandSource().withEntity(server.getPlayerManager().getPlayerList().get(0)));"
    else:
        cmd = "server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withEntity(server.getPlayerList().getPlayers().get(0)), command);"
    values = {
        "IMPORTS": "\n".join(
            "import net.minecraft." + s + ";" for s in imports.split()
        ),
        "COMMAND": cmd,
        "SCREENSHOT": 'case 140 -> Class.forName("net.laslow.cropxp.CropTestShot").getMethod("capture").invoke(null);'
        if name(t) == "fabric_1_20_1"
        else "",
        "PLAYERS": "server.getPlayerManager().getPlayerList()"
        if yarn
        else "server.getPlayerList().getPlayers()",
        "WORLD": "server.getOverworld()" if yarn else "server.overworld()",
        "UUID": "getUuid" if yarn else "getUUID",
        "POS": "getBlockPos" if yarn else "blockPosition",
        "AGE": "withAge" if yarn else "getStateForAge",
        "SET": "setBlockState" if yarn else "setBlock",
        "DOWN": "down" if yarn else "below",
        "DEFAULT": "getDefaultState" if yarn else "defaultBlockState",
        "WITH": "with" if yarn else "setValue",
        "BREAK": "interactionManager.tryBreakBlock"
        if yarn
        else "gameMode.destroyBlock",
        "USE": "interactionManager.interactBlock" if yarn else "gameMode.useItemOn",
        "CENTER": "Vec3d.ofCenter" if yarn else "Vec3.atCenterOf",
        "HAND": "Hand" if yarn else "InteractionHand",
        "STACK": "getMainHandStack" if yarn else "getMainHandItem",
        "GET": "get" if yarn else "getValue",
        "CLIENT": "net.minecraft.client.MinecraftClient"
        if yarn
        else "net.minecraft.client.Minecraft",
        "SCREEN": (
            'Class.forName("net.laslow.cropxp.client.ScreenAccess").getMethod("current",type).invoke(null,client)'
            if "mc_26_2plus" in t["sources"]
            else 'type.getField("currentScreen").get(client)'
            if yarn
            else 'type.getField("screen").get(client)'
        ),
        "STOP": "scheduleStop" if yarn else "stop",
    }
    for k, v in values.items():
        template = template.replace("@" + k + "@", v)
    return template


def name(t):
    return t["loader"] + "_" + t["minecraft"].replace(".", "_")


def project_files():
    files = (
        sp.check_output(
            ["git", "ls-files", "--cached", "--others", "--exclude-standard", "-z"],
            cwd=SOURCE,
        )
        .decode()
        .split("\0")
    )
    selected = []
    for f in files:
        if not (
            f.startswith(
                (
                    "gradle/",
                    "modern/",
                    "common/",
                    "mc_",
                    "forge_",
                    "fabric_",
                    "neoforge_",
                )
            )
            or "/" not in f
        ):
            continue
        if not f.endswith(
            (
                ".toml",
                ".gradle",
                ".java",
                ".properties",
                ".png",
                ".mcmeta",
                ".json",
                ".bat",
                ".accesswidener",
                ".cfg",
                "gradle-wrapper.jar",
                "gradlew",
            )
        ):
            continue
        if (SOURCE / f).is_file() and not (SOURCE / f).is_symlink():
            selected.append(f)
    return sorted(selected)


def copy_project(root, targets, files):
    for f in files:
        p = root / f
        p.parent.mkdir(parents=True, exist_ok=True)
        if not p.exists() or p.read_bytes() != (SOURCE / f).read_bytes():
            shutil.copy2(SOURCE / f, p)
    for t in targets:
        p = root / name(t) / "src/main/java/net/laslow/cropxp/CropTest.java"
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(driver(t, TEMPLATE.read_text(encoding="utf8")), encoding="utf8")
    shot = root / "fabric_1_20_1/src/client/java/net/laslow/cropxp/CropTestShot.java"
    shot.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(TEMPLATE.with_name("CropTestShot.java.in"), shot)
    launch = (
        root / "forge_1_21_1/src/client/java/net/laslow/cropxp/ForgeTitleLaunch.java"
    )
    launch.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(TEMPLATE.with_name("ForgeTitleLaunch.java.in"), launch)
    for path in root.glob("*common/src/main/java/net/laslow/cropxp/**/*.java"):
        original = path.read_text(encoding="utf8")
        if "HarvestStats.tick();" not in original:
            continue
        server = (
            "server"
            if path.name == "CropXP.java"
            else (
                "event.server()"
                if "forge_26_common" == path.relative_to(root).parts[0]
                else "event.getServer()"
            )
        )
        call = "net.laslow.cropxp.CropTest.tick(" + server + ");"
        path.write_text(
            original.replace("HarvestStats.tick();", "HarvestStats.tick(); " + call),
            encoding="utf8",
        )
    neo = root / "gradle/neoforge-target.gradle"
    neo.write_text(
        neo.read_text().replace(
            "            client()",
            "            client()\n            programArgument '--quickPlaySingleplayer'\n            programArgument 'CropQA'",
        )
    )
    neo = root / "modern/neoforge-target.gradle"
    neo.write_text(
        neo.read_text().replace(
            "client { client() }",
            "client { client(); programArgument '--quickPlaySingleplayer'; programArgument 'CropQA' }",
        )
    )
    script = root / "gradle/targets.gradle"
    script.write_text(
        "import java.time.Duration\n" + script.read_text(encoding="utf8"),
        encoding="utf8",
    )
    with (root / "gradle/targets.gradle").open("a", encoding="utf8") as out:
        out.write("""
subprojects {
    if (project.hasProperty('qaMinimalAssets')) tasks.matching { it.name == 'downloadAssets' }.configureEach { enabled = false }
    tasks.matching { it.name == 'runClient' }.configureEach {
        timeout.set(Duration.ofSeconds(150))
        if (project.name != 'forge_1_21_1' && (!project.name.startsWith('neoforge_') || project.name == 'neoforge_1_20_1')) args '--quickPlaySingleplayer','CropQA'
        jvmArgs '-Xmx2G', '-XX:ActiveProcessorCount=4'
    }
}
""")


def prepare_world(module):
    r = module / "run"
    if r.exists():
        if not (r / ".cropxp-qa").is_file() or r.resolve() != r.absolute():
            raise RuntimeError(f"Refusing to overwrite unknown directory: {r}")
        shutil.rmtree(r)
    world = r / "saves" / "CropQA"
    world.mkdir(parents=True)
    (r / ".cropxp-qa").touch()
    legacy = flat(world, module.name.split("_", 1)[1].replace("_", "."))
    if legacy:
        (world / "level.dat").write_bytes(gzip.compress(legacy))
    (r / "options.txt").write_text(
        "version:3465\npauseOnLostFocus:false\nsoundCategory_master:0.0\nsoundCategory_music:0.0\nskipMultiplayerWarning:true\ntutorialStep:none\njoinedFirstServer:true\nguiScale:2\nrenderDistance:2\nsimulationDistance:5\nenableVsync:false\nmaxFps:30\nonboardAccessibility:false\nshowAutosaveIndicator:false\n"
    )


def validate(module, output):
    """Require the actual chat, active screen, shutdown save and a successful Gradle task."""
    run = module / "run"
    log_file = run / "logs/latest.log"
    if not log_file.exists():
        return "client did not start"
    # latest.log can roll over at midnight during a single scenario.
    log = output + "\n" + log_file.read_text(encoding="utf8", errors="replace")
    uid = re.search(r"CROPXP_HARVEST_OK ([0-9a-f-]{36}) 3 6", output)
    if "CROPXP_TEST_FAILED" in output or not uid:
        return "harvest scenario failed"
    if "CROPXP_SCREEN_OK " not in output:
        return "settings screen missing"
    if not re.search(
        r"Harvest stats.*3 harvests\s+\+6 XP",
        log.replace("\\n", " ").replace("\n", " "),
    ):
        return "stats panel missing"
    if (
        "CropXP | enabled | XP 1-3 at 100%" not in log
        or "Active settings unchanged" not in log
    ):
        return "debug/reload response missing"
    save = run / "saves/CropQA/data/cropxp" / (uid[1] + ".txt")
    if not save.exists() or save.read_text().strip() != "3 6":
        return "save mismatch"
    if " FAILED" in output or "timed out" in output:
        return "client failed to exit cleanly"
    if (
        module.name == "fabric_1_20_1"
        and not (run / "screenshots/cropxp-stats.png").exists()
    ):
        return "screenshot missing"
    return "PASS"


def run_group(root, family, modules, options):
    modern = family == "modern"
    env = os.environ.copy()
    jdk = "25" if modern else "21"
    home = (
        env.get("CROPXP_" + family.upper() + "_JAVA_HOME")
        or env.get("JAVA_HOME_" + jdk + "_X64")
        or env.get("JAVA" + jdk + "_HOME")
    )
    if home:
        env["JAVA_HOME"] = home
    wrapper = (root / "modern" if modern else root) / (
        "gradlew.bat" if os.name == "nt" else "gradlew"
    )
    cmd = [str(wrapper)] + (["-p", "modern"] if modern else [])
    cmd += [f":{module}:runClient" for module in modules]
    cmd += ["--continue", "--console=plain", "--max-workers=3", "--no-parallel"]
    loaders = {module.split("_", 1)[0] for module in modules}
    if len(loaders) == 1:
        cmd.append("-PcropLoader=" + next(iter(loaders)))
    if options.offline:
        cmd.append("--offline")
    if options.minimal_assets:
        cmd.append("-PqaMinimalAssets=true")
    path = root / (family + ".log")
    print(f"{family}: {len(modules)} clients, log: {path}", flush=True)
    results = {}
    with path.open("w", encoding="utf8") as log:
        proc = sp.Popen(
            cmd,
            cwd=root,
            env=env,
            stdout=sp.PIPE,
            stderr=sp.STDOUT,
            text=True,
            encoding="utf8",
            errors="replace",
        )
        current = None
        lines = []

        def finish():
            if current:
                results[current] = validate(root / current, "".join(lines))
                print(current, results[current], flush=True)

        for line in proc.stdout:
            log.write(line)
            if line.startswith("> Configure project "):
                log.flush()
            if line.startswith("> Task "):
                log.flush()
                task = re.match(r"> Task :(\w+):runClient(?:\s|$)", line)
                if task and task[1] == current:
                    lines.append(line)
                    continue
                finish()
                current = task[1] if task else None
                lines = []
            if current:
                lines.append(line)
        code = proc.wait()
        finish()
    for module in modules:
        results.setdefault(module, "task did not run")
    if code and all(v == "PASS" for v in results.values()):
        results = {m: "Gradle failed; see log" for m in modules}
    return results


def main():
    targets = json.loads((SOURCE / "gradle/targets.json").read_text(encoding="utf8"))
    parser = argparse.ArgumentParser(
        description="Run the CropXP survival scenario in fresh Minecraft clients."
    )
    parser.add_argument(
        "--target",
        action="append",
        choices=[name(t) for t in targets],
        help="Repeat to select specific Gradle projects. Default: full matrix.",
    )
    parser.add_argument(
        "--offline", action="store_true", help="Use the Gradle dependency cache."
    )
    parser.add_argument(
        "--minimal-assets",
        action="store_true",
        help="Skip Gradle sound and language downloads. Launcher downloads may still run.",
    )
    parser.add_argument(
        "--resume",
        action="store_true",
        help="Reuse passes only when source, runner and asset mode match.",
    )
    options = parser.parse_args()
    files = project_files()
    paths = hashlib.sha256("\n".join(files).encode()).hexdigest()[:10]
    root = SOURCE / "build" / "gameplay" / paths
    root.mkdir(exist_ok=True, parents=True)
    digest = hashlib.sha256(str(options.minimal_assets).encode())
    for file in [SOURCE / f for f in files] + [
        Path(__file__),
        TEMPLATE,
        TEMPLATE.with_name("CropTestShot.java.in"),
        TEMPLATE.with_name("ForgeTitleLaunch.java.in"),
    ]:
        digest.update(hashlib.sha256(file.read_bytes()).digest())
    revision = digest.hexdigest()
    report = root / "results.json"
    previous = (
        json.loads(report.read_text()) if report.exists() and options.resume else {}
    )
    results = previous.get("results", {}) if previous.get("inputs") == revision else {}
    selected = [t for t in targets if not options.target or name(t) in options.target]
    todo = [t for t in selected if results.get(name(t)) != "PASS"]
    if todo:
        copy_project(root, targets, files)
    for t in todo:
        module = root / name(t)
        prepare_world(module)
        if (
            options.minimal_assets
            and "neoforge" == t["loader"]
            and t["minecraft"] != "1.20.1"
        ):
            assets = root / "empty-assets"
            assets.mkdir(exist_ok=True)
            index = {
                "1.21.1": 17,
                "1.21.11": 29,
                "26.1.2": 30,
                "26.2": 32,
                "26.3": 34,
                "26.4.1": 36,
            }[t["minecraft"]]
            props = module / "build/moddev/minecraft_assets.properties"
            props.parent.mkdir(parents=True, exist_ok=True)
            props.write_text(
                f"assets_root={assets.as_posix()}\nasset_index={index}\n",
                encoding="ascii",
            )
    for family in ["standard", "modern"]:
        modules = [name(t) for t in todo if t["build"] == family]
        if modules:
            results.update(run_group(root, family, modules, options))
            report.write_text(
                json.dumps({"inputs": revision, "results": results}, indent=2) + "\n"
            )
    passed = sum(results.get(name(t)) == "PASS" for t in selected)
    print(
        f"{passed}/{len(selected)} passed ({len(selected) - len(todo)} cached). {report}"
    )
    return 0 if passed == len(selected) else 1


if __name__ == "__main__":
    sys.exit(main())
