import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

from build import ASM_SHA256, ASM_COMMONS_SHA256, ANNOTATIONS_SHA256, dependency, game_workspace
from project import ROOT, VERSION, DEFAULT_MINECRAFT, source_digest
from release import archive_bytes, jar_entries, verification
from targets import TARGETS, target
from adapter_matrix import generate as generate_adapter


def run(arguments, **options):
    subprocess.run(list(map(str, arguments)), cwd=ROOT, check=True, **options)


def release_tag(minecraft):
    target(minecraft)
    return f"v{VERSION}-mc{minecraft}"


def selected_target(tag):
    prefix = f"v{VERSION}-mc"
    if not tag.startswith(prefix):
        raise ValueError(f"Release tag must start with {prefix}")
    minecraft = tag[len(prefix):]
    target(minecraft)
    return minecraft


def build_target(minecraft, java_home, verify_only=False):
    selected = target(minecraft)
    suffix = ".exe" if os.name == "nt" else ""
    java = java_home / "bin" / f"java{suffix}"
    javac = java_home / "bin" / f"javac{suffix}"
    process = subprocess.run([str(java), "-version"], capture_output=True, text=True, check=True)
    match = re.search(r'version "(\d+)', process.stdout + process.stderr)
    if not match or int(match[1]) < selected["java"]:
        raise ValueError(f"Minecraft {minecraft} requires Java {selected['java']} or newer")
    baseline = None if verify_only else verification()
    if minecraft == DEFAULT_MINECRAFT:
        return baseline
    asm = dependency("org.ow2.asm", "asm", "9.9.1", ASM_SHA256)
    commons = dependency("org.ow2.asm", "asm-commons", "9.9.1", ASM_COMMONS_SHA256)
    named, libraries, game_tools, mappings, client = game_workspace(java, javac, asm, commons, minecraft_version=minecraft)
    annotations = dependency("org.jetbrains", "annotations", "26.0.2", ANNOTATIONS_SHA256)
    directory = ROOT / f"build/targets/{minecraft}"
    directory.mkdir(parents=True, exist_ok=True)
    record = directory / "verification.json"
    record.unlink(missing_ok=True)
    classes = directory / "bridge"
    if classes.exists():
        shutil.rmtree(classes)
    classes.mkdir()
    classpath = [ROOT / "api/build/classes/java/main", ROOT / "loader/build/classes/java/main", named, annotations, *libraries]
    sources = sorted((ROOT / f"minecraft-bridge/src/{selected['bridge']}/java").rglob("*.java"))
    if not sources:
        raise ValueError(f"No bridge sources for {minecraft}")
    run([javac, "--release", "21", "-encoding", "UTF-8", "-proc:none", "-Xlint:all", "-Werror", "-cp",
         os.pathsep.join(map(str, classpath)), "-d", classes, *sources])
    official_classes = directory / "bridge-official"
    if official_classes.exists():
        shutil.rmtree(official_classes)
    run([java, "-cp", game_tools, "dev.agility.tools.RemapTool", "official", mappings, client, classes, official_classes])
    agent = directory / f"agility-loader-{VERSION}.jar"
    entries = jar_entries(ROOT / f"loader/build/libs/agility-loader-{VERSION}.jar")
    entries = {name: value for name, value in entries.items() if not name.startswith("dev/agility/bridge/")}
    entries.update({path.relative_to(official_classes).as_posix(): path.read_bytes() for path in official_classes.rglob("*.class")})
    entries["dev/agility/adapters/index.properties"] = f"versions={minecraft}\n".encode()
    adapter_path = directory / "adapter.properties"
    generate_adapter(minecraft, adapter_path)
    entries[f"dev/agility/adapters/{minecraft}.properties"] = adapter_path.read_bytes()
    capabilities = json.loads(entries["dev/agility/capabilities.json"])
    capabilities["minecraft"]["versions"] = [minecraft]
    capabilities["minecraft"]["java"] = selected["java"]
    entries["dev/agility/capabilities.json"] = (json.dumps(capabilities, indent=2) + "\n").encode()
    agent.write_bytes(archive_bytes(entries))
    example = jar_entries(ROOT / f"example-mod/build/libs/agility-example-{VERSION}.jar")
    example["agility.mod.properties"] = example["agility.mod.properties"].replace(b"minecraft=1.21.11", f"minecraft={minecraft}".encode())
    mods = directory / "verify-instance/agility/mods"
    mods.mkdir(parents=True, exist_ok=True)
    for path in mods.glob("*.jar"):
        path.unlink()
    (mods / "agility-example.jar").write_bytes(archive_bytes(example))
    runtime = os.pathsep.join(map(str, [asm, commons, client, *libraries, ROOT / "loader/build/classes/java/test"]))
    run([java, "-Xverify:all", f"-javaagent:{agent}", f"-Dagility.minecraft={minecraft}",
         f"-Dagility.gameDir={directory / 'verify-instance'}", "-cp", runtime, "dev.agility.loader.VersionLinkCheck"])
    api = ROOT / f"api/build/libs/agility-api-{VERSION}.jar"
    if verify_only:
        return {"minecraft": minecraft, "java": selected["java"], "minecraftVerified": True}
    result = {
        "schema": 1, "version": VERSION, "minecraft": minecraft, "java": selected["java"],
        "sourceSha256": source_digest(), "minecraftVerified": True,
        "checks": [*baseline["checks"], "target-jvm-verification", "target-bridge-linkage"],
        "baselineVerification": baseline,
        "artifacts": {path.relative_to(ROOT).as_posix(): hashlib.sha256(path.read_bytes()).hexdigest() for path in (api, agent)},
    }
    record.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    return result


def main():
    parser = argparse.ArgumentParser(description="Build a verified Minecraft-specific Agility release")
    parser.add_argument("--minecraft", choices=TARGETS)
    parser.add_argument("--tag")
    parser.add_argument("--java-home", type=Path, default=os.environ.get("JAVA_HOME"))
    parser.add_argument("--base-java-home", type=Path)
    parser.add_argument("--gradle-home", type=Path, default=os.environ.get("GRADLE_HOME"))
    parser.add_argument("--skip-base", action="store_true")
    parser.add_argument("--verify-only", action="store_true")
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    minecraft = selected_target(args.tag) if args.tag else args.minecraft
    if not minecraft or (args.minecraft and args.tag and args.minecraft != minecraft):
        parser.error("Select one matching Minecraft target or release tag")
    if not args.java_home:
        parser.error("Set JAVA_HOME or pass --java-home")
    environment = os.environ.copy()
    environment.pop("AGILITY_MINECRAFT_VERSION", None)
    if not args.skip_base:
        run([sys.executable, "tools/build.py", "--java-home", args.base_java_home or args.java_home, "--verify-minecraft"], env=environment)
        command = [sys.executable, "tools/build_plugin.py", "--java-home", args.base_java_home or args.java_home]
        if args.gradle_home:
            command += ["--gradle-home", args.gradle_home]
        run(command, env=environment)
    build_target(minecraft, args.java_home, args.verify_only)
    if args.verify_only:
        print(f"Verified Minecraft {minecraft}")
        return
    environment["AGILITY_MINECRAFT_VERSION"] = minecraft
    destination = args.output or ROOT / f"build/releases/{VERSION}-mc{minecraft}"
    run([sys.executable, "tools/release.py", "--skip-build", "--output", destination], env=environment)
    print(f"Prepared {release_tag(minecraft)} at {destination}")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, RuntimeError, subprocess.CalledProcessError) as error:
        print(f"Release target failed: {error}", file=sys.stderr)
        sys.exit(1)
