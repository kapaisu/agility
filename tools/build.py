#!/usr/bin/env python3
"""Build, test and verify the Agility loader and public API with a JDK."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import urllib.request
import zipfile

from project import ROOT, VERSION, MINECRAFT, source_digest
ASM_SHA256 = "6f3828a215c920059a5efa2fb55c233d6c54ec5cadca99ce1b1bdd10077c7ddd"
ASM_COMMONS_SHA256 = "c2319e014ce7199f2b7f7d56d6bb991863168c3f4b6cd6c9f542a4937ef7ef88"
ASM_TREE_SHA256 = "0f3555096b720b820bbacab0b515589bee0200bee099bda14c561738ae837ba1"
ASM_ANALYSIS_SHA256 = "6260bffc8ec008dd1b713702c7994e2c94d188a3da5bef9e87278a16df6a7522"
ANNOTATIONS_SHA256 = "2037be378980d3ba9333e97955f3b2cde392aa124d04ca73ce2eee6657199297"
JUNIT_SHA256 = "b016ef6b1c3454d6d7c2c88ce081dabf289699686af6622d6e4e2e1b54b4a2fc"


def run(*args):
    subprocess.run([str(arg) for arg in args], cwd=ROOT, check=True)


def dependency(group, name, version, digest=None):
    filename = f"{name}-{version}.jar"
    local = ROOT / ".deps" / filename
    gradle_cache = Path.home() / ".gradle/caches/modules-2/files-2.1" / group / name / version
    candidates = [local, *sorted(gradle_cache.glob(f"*/{filename}"))]
    for candidate in candidates:
        if candidate.is_file() and (digest is None or hashlib.sha256(candidate.read_bytes()).hexdigest() == digest):
            return candidate
    local.parent.mkdir(exist_ok=True)
    url = f"https://repo1.maven.org/maven2/{group.replace('.', '/')}/{name}/{version}/{filename}"
    print(f"Downloading {filename}", flush=True)
    temporary = local.with_suffix(".part")
    try:
        with urllib.request.urlopen(url, timeout=60) as response:
            temporary.write_bytes(response.read())
        if digest and hashlib.sha256(temporary.read_bytes()).hexdigest() != digest:
            raise RuntimeError(f"Checksum mismatch: {filename}")
        temporary.replace(local)
    finally:
        temporary.unlink(missing_ok=True)
    return local


def compile_module(javac, module, source_set="main", classpath=()):
    destination = ROOT / module / "build/classes/java" / source_set
    if destination.exists():
        shutil.rmtree(destination)
    destination.mkdir(parents=True)
    sources = sorted((ROOT / module / f"src/{source_set}/java").rglob("*.java"))
    command = [javac, "--release", "21", "-encoding", "UTF-8", "-proc:none", "-Xlint:all", "-Werror", "-d", destination]
    if classpath:
        command.extend(["-cp", os.pathsep.join(map(str, classpath))])
    run(*command, *sources)
    resources = ROOT / module / f"src/{source_set}/resources"
    if resources.is_dir():
        shutil.copytree(resources, destination, dirs_exist_ok=True)
    return destination


def package(module, name, classes, bundled=(), agent=False, extra_dirs=(), premain=None):
    destination = ROOT / module / "build/libs" / f"{name}-{VERSION}.jar"
    destination.parent.mkdir(parents=True, exist_ok=True)
    entries = {}
    manifest = f"Manifest-Version: 1.0\r\nImplementation-Version: {VERSION}\r\n"
    if agent:
        manifest += f"Premain-Class: {premain or 'dev.agility.loader.AgilityAgent'}\r\n"
        if premain is None:
            manifest += "Main-Class: dev.agility.loader.Diagnostics\r\n"
    for notice in ("LICENSE", "ATTRIBUTION.txt"):
        entries[f"META-INF/{notice}"] = (ROOT / notice).read_bytes()
    entries["META-INF/MANIFEST.MF"] = (manifest + "\r\n").encode()
    for directory in [classes, ROOT / module / "src/main/resources", *extra_dirs]:
        if directory.is_dir():
            for path in sorted(directory.rglob("*")):
                if path.is_file():
                    entries[path.relative_to(directory).as_posix()] = path.read_bytes()
    for jar in bundled:
        with zipfile.ZipFile(jar) as archive:
            for entry in archive.infolist():
                if not entry.is_dir() and entry.filename != "module-info.class" and not entry.filename.startswith("META-INF/"):
                    entries.setdefault(entry.filename, archive.read(entry))
    if agent:
        entries["META-INF/THIRD-PARTY-NOTICES.txt"] = (ROOT / "THIRD-PARTY-NOTICES.txt").read_bytes()
    temporary = destination.with_suffix(".jar.tmp")
    with zipfile.ZipFile(temporary, "w", compression=zipfile.ZIP_DEFLATED) as archive:
        for name, data in sorted(entries.items()):
            entry = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
            entry.compress_type = zipfile.ZIP_DEFLATED
            entry.external_attr = 0o644 << 16
            archive.writestr(entry, data)
    temporary.replace(destination)
    return destination


def game_workspace(java, javac, asm, commons, game_jar=None, minecraft_version=MINECRAFT):
    sys.path.insert(0, str(ROOT))
    from tools.game_runtime import Downloader, Installation, allowed, matches, safe_path
    from targets import target
    selected = target(minecraft_version)
    installation = Installation(ROOT / ".deps/game")
    downloader = Downloader()
    manifest = installation.cache / f"versions/{minecraft_version}/{minecraft_version}.json"
    downloader.fetch({"url": selected["metadataUrl"], "sha1": selected["metadataSha1"]}, manifest,
                     [source / f"versions/{minecraft_version}/{minecraft_version}.json" for source in installation.sources])
    metadata = json.loads(manifest.read_text())
    if metadata["id"] != minecraft_version or metadata["javaVersion"]["majorVersion"] != selected["java"]:
        raise RuntimeError("Minecraft metadata disagrees with the pinned target")
    client_spec = metadata["downloads"]["client"]
    client = ROOT / f".deps/minecraft-{minecraft_version}-client.jar"
    candidates = [installation.cache / f"versions/{minecraft_version}/client.jar"]
    candidates += [source / f"versions/{minecraft_version}/{minecraft_version}.jar" for source in installation.sources]
    candidates += [source / f"libraries/com/mojang/minecraft/{minecraft_version}/minecraft-{minecraft_version}-client.jar" for source in installation.sources]
    if game_jar:
        if not matches(game_jar, client_spec):
            raise RuntimeError(f"The supplied Minecraft JAR must be an unmodified {minecraft_version} client")
        candidates.insert(0, game_jar)
    downloader.fetch(client_spec, client, candidates)
    mappings = ROOT / f".deps/minecraft-{minecraft_version}-mappings.txt"
    if "client_mappings" in metadata["downloads"]:
        downloader.fetch(metadata["downloads"]["client_mappings"], mappings)
    else:
        mappings.write_text("", encoding="utf-8")
    libraries = []
    for library in metadata["libraries"]:
        spec = library.get("downloads", {}).get("artifact")
        if allowed(library.get("rules")) and spec:
            destination = safe_path(installation.cache / "compile-libraries" / minecraft_version, spec["path"])
            downloader.fetch(spec, destination, [installation.cache / "libraries" / spec["path"], *[source / "libraries" / spec["path"] for source in installation.sources]])
            libraries.append(destination)
    tool_classes = ROOT / "build/game-tools"
    tool_classes.mkdir(parents=True, exist_ok=True)
    tools = os.pathsep.join(map(str, [tool_classes, asm, commons]))
    source = ROOT / "tools/java/dev/agility/tools/RemapTool.java"
    run(javac, "--release", "21", "-Xlint:all", "-Werror", "-cp", os.pathsep.join(map(str, [asm, commons])), "-d", tool_classes,
        source, ROOT / "tools/java/dev/agility/tools/RelocateTool.java")
    named = ROOT / f"build/minecraft/named-{minecraft_version}.jar"
    named.parent.mkdir(parents=True, exist_ok=True)
    marker = named.with_suffix(".key")
    key = hashlib.sha256(source.read_bytes() + client_spec["sha1"].encode()).hexdigest()
    if not named.is_file() or not marker.exists() or marker.read_text() != key:
        if "client_mappings" in metadata["downloads"]:
            run(java, "-cp", tools, "dev.agility.tools.RemapTool", "named", mappings, client, client, named)
        else:
            shutil.copyfile(client, named)
        marker.write_text(key)
    return named, libraries, tools, mappings, client


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java-home", type=Path, default=os.environ.get("JAVA_HOME"))
    parser.add_argument("--minecraft-jar", type=Path, help="Also verify genuine Minecraft client bytecode")
    parser.add_argument("--verify-minecraft", action="store_true", help="Verify and link the pinned official client after building")
    parser.add_argument("--benchmark", action="store_true", help="Also run the scheduler microbenchmark")
    parser.add_argument("--prepare-game", action="store_true", help="Only prepare the named compile-time Minecraft workspace")
    args = parser.parse_args()
    verification = ROOT / "build/verification.json"
    if not args.prepare_game:
        verification.unlink(missing_ok=True)
    suffix = ".exe" if os.name == "nt" else ""
    java = args.java_home / "bin" / f"java{suffix}" if args.java_home else f"java{suffix}"
    javac = args.java_home / "bin" / f"javac{suffix}" if args.java_home else f"javac{suffix}"
    asm = dependency("org.ow2.asm", "asm", "9.9.1", ASM_SHA256)
    commons = dependency("org.ow2.asm", "asm-commons", "9.9.1", ASM_COMMONS_SHA256)
    named_game, libraries, game_tools, mappings, client = game_workspace(java, javac, asm, commons, args.minecraft_jar)
    if args.prepare_game:
        return
    junit = dependency("org.junit.platform", "junit-platform-console-standalone", "1.11.4", JUNIT_SHA256)
    api = compile_module(javac, "api")
    api_jar = package("api", "agility-api", api)
    baseline = ROOT / "api/compatibility/api-1.json"
    if baseline.is_file():
        run(sys.executable, ROOT / "tools/check_api.py", "--javap", Path(javac).with_name(f"javap{suffix}"))
    compile_module(javac, "examples/hello-agility", classpath=[api])
    run(Path(javac).with_name(f"javadoc{suffix}"), "-quiet", "-Werror", "-notimestamp", "-Xdoclint:all,-missing",
        "-d", ROOT / "build/docs/api", "-sourcepath", ROOT / "api/src/main/java", "-subpackages", "dev.agility.api")
    run(sys.executable, ROOT / "tools/build_site_reference.py")
    tree = dependency("org.ow2.asm", "asm-tree", "9.9.1", ASM_TREE_SHA256)
    analysis = dependency("org.ow2.asm", "asm-analysis", "9.9.1", ASM_ANALYSIS_SHA256)
    loader_asm = [asm, tree, analysis]
    loader = compile_module(javac, "loader", classpath=[api, *loader_asm])
    annotations = dependency("org.jetbrains", "annotations", "26.0.2", ANNOTATIONS_SHA256)
    bridge = compile_module(javac, "minecraft-bridge", classpath=[api, loader, named_game, annotations, *libraries])
    remapped_bridge = ROOT / "minecraft-bridge/build/classes/official"
    if remapped_bridge.exists():
        shutil.rmtree(remapped_bridge)
    run(java, "-cp", game_tools, "dev.agility.tools.RemapTool", "official", mappings, client, bridge, remapped_bridge)
    relocated_loader = ROOT / "loader/build/classes/relocated"
    run(java, "-cp", game_tools, "dev.agility.tools.RelocateTool", relocated_loader, loader, *loader_asm)
    agent = package("loader", "agility-loader", relocated_loader, bundled=[api_jar], agent=True, extra_dirs=[remapped_bridge])
    example = compile_module(javac, "example-mod", classpath=[api])
    example_jar = package("example-mod", "agility-example", example)
    probe = compile_module(javac, "benchmark-agent", classpath=[asm])
    package("benchmark-agent", "agility-benchmark-agent", probe, bundled=[asm], agent=True,
            premain="dev.agility.benchmark.StartupProbe")
    tests = compile_module(javac, "loader", "test", [api, loader, *loader_asm, junit])
    classpath = os.pathsep.join(map(str, [tests, api, loader, *loader_asm]))
    run(java, "-jar", junit, "execute", "--class-path", classpath, "--scan-class-path", "--fail-if-no-tests", "--details=summary")
    smoke = ROOT / "loader/build/smoke-run"
    if smoke.exists():
        shutil.rmtree(smoke)
    mods = smoke / "agility/mods"
    mods.mkdir(parents=True)
    shutil.copy2(example_jar, mods)
    run(java, f"-javaagent:{agent}", f"-Dagility.gameDir={smoke}", "-Dagility.profileEvery=1",
        "-cp", tests, "dev.agility.loader.AgentSmoke")
    report = json.loads((smoke / "agility/profile.json").read_text())
    if report.get("ticks") != 100 or report.get("frames") != 100:
        raise RuntimeError(f"Agent smoke test failed: {report}")
    callback = report["callbacks"][0]
    if callback["mod"] != "agility_example" or callback["calls"] != 5 or callback["samples"] != 5:
        raise RuntimeError(f"Example mod was not scheduled correctly: {callback}")
    if args.minecraft_jar or args.verify_minecraft:
        run(java, "-cp", classpath, "dev.agility.loader.MinecraftVerifier", client.resolve())
        link_run = ROOT / "loader/build/real-link-run"
        link_mods = link_run / "agility/mods"
        if link_run.exists():
            shutil.rmtree(link_run)
        link_mods.mkdir(parents=True)
        shutil.copy2(example_jar, link_mods)
        # Actual client before the test fixture; verify bytecode and bridge links without game initialization.
        link_classpath = os.pathsep.join(map(str, [*loader_asm, client, *libraries, tests]))
        run(java, "-Xverify:all", "-Dagility.verifyAdvancedHooks=true", f"-javaagent:{agent}", f"-Dagility.gameDir={link_run}",
            "-cp", link_classpath, "dev.agility.loader.RealClientLinkCheck")
    run(sys.executable, "-m", "unittest", "discover", "-s", "tools", "-p", "test_*.py")
    if args.benchmark:
        run(java, "-cp", classpath, "dev.agility.loader.SchedulerBenchmark", "64")
    artifacts = [api_jar, agent, example_jar]
    verification.write_text(json.dumps({
        "schema": 1, "version": VERSION, "minecraft": MINECRAFT,
        "sourceSha256": source_digest(),
        "minecraftVerified": bool(args.minecraft_jar or args.verify_minecraft),
        "checks": ["java-tests", "python-tests", "api-compatibility", "packaged-agent-smoke", "javadoc"],
        "artifacts": {path.relative_to(ROOT).as_posix(): hashlib.sha256(path.read_bytes()).hexdigest() for path in artifacts},
    }, indent=2) + "\n", encoding="utf-8")
    print(f"\nBuild and verification passed. Loader: {agent.relative_to(ROOT)} ({agent.stat().st_size:,} bytes)")


if __name__ == "__main__":
    try:
        main()
    except (OSError, RuntimeError, subprocess.CalledProcessError) as error:
        print(f"Build failed: {error}", file=sys.stderr)
        sys.exit(1)
