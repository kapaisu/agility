#!/usr/bin/env python3
"""Build and test with a JDK directly, for environments where Gradle cannot open sockets."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import urllib.request
import zipfile

from project import ROOT, VERSION, MINECRAFT, MINECRAFT_VERSIONS, GAME_VERSIONS, source_digest
ASM_VERSION = "9.11"
ASM_SHA256 = "5fe3b469b8646e5bc53a897840952d63b712d4923d2a7a26aebc585f1fec7676"
ASM_COMMONS_SHA256 = "fcff37e6a0227a9f5ee81a7c07f51249307fa15889b56a359ae6f773c164c22b"
ASM_TREE_SHA256 = "da8ad24d0bf7efb0674a906f59a7d441692b641718371f3bce6762b191a169fd"
ASM_ANALYSIS_SHA256 = "a1421c20978ca0a330f241b17923a751a23fb1c9423fda1aba7591bb086b01d8"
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


def compile_module(javac, module, source_set="main", classpath=(), release=21, output=None, overlays=()):
    destination = ROOT / module / "build/classes/java" / (output or source_set)
    if destination.exists():
        shutil.rmtree(destination)
    destination.mkdir(parents=True)
    base = ROOT / module / f"src/{source_set}/java"
    files = {path.relative_to(base): path for path in base.rglob("*.java")}
    for replacement in (ROOT / module / f"src/{name}/java" for name in overlays):
        files |= {path.relative_to(replacement): path for path in replacement.rglob("*.java")}
    sources = [files[name] for name in sorted(files)]
    lint = "-Xlint:all,-classfile" if module.endswith("-bridge") else "-Xlint:all"
    command = [javac, "--release", str(release), "-encoding", "UTF-8", "-proc:none", lint, "-Werror", "-d", destination]
    if classpath:
        command.extend(["-cp", os.pathsep.join(map(str, classpath))])
    run(*command, *sources)
    resources = ROOT / module / f"src/{source_set}/resources"
    if resources.is_dir():
        shutil.copytree(resources, destination, dirs_exist_ok=True)
    return destination


def package(module, name, classes, bundled=(), agent=False, extra_dirs=(), premain=None, main_class="dev.agility.loader.Diagnostics"):
    destination = ROOT / module / "build/libs" / f"{name}-{VERSION}.jar"
    destination.parent.mkdir(parents=True, exist_ok=True)
    entries = {}
    manifest = f"Manifest-Version: 1.0\r\nImplementation-Version: {VERSION}\r\n"
    if agent:
        manifest += f"Premain-Class: {premain or 'dev.agility.loader.AgilityAgent'}\r\n"
        if premain is None:
            manifest += "Launcher-Agent-Class: dev.agility.loader.ServerLauncher\r\n"
            manifest += f"Main-Class: {main_class}\r\n"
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


@dataclass
class Game:
    version: str
    client: Path
    libraries: list
    server: Path
    server_libraries: list
    bundle: Path
    mappings: Path | None = None
    server_mappings: Path | None = None
    named_client: Path | None = None
    named_server: Path | None = None


def remap_tools(javac, asm, commons):
    tool_classes = ROOT / "build/game-tools"
    tool_classes.mkdir(parents=True, exist_ok=True)
    sources = [ROOT / f"tools/java/dev/agility/tools/{name}.java" for name in ("RemapTool", "Relocate")]
    run(javac, "--release", "21", "-Xlint:all", "-Werror", "-cp", os.pathsep.join(map(str, [asm, commons])), "-d", tool_classes, *sources)
    return os.pathsep.join(map(str, [tool_classes, asm, commons]))


def unpack_server(bundle, destination):
    with zipfile.ZipFile(bundle) as archive:
        rows = {}
        for listing in ("versions", "libraries"):
            rows[listing] = [line.split("\t") for line in archive.read(f"META-INF/{listing}.list").decode().splitlines() if line.strip()]
        outputs = {}
        for listing, entries in rows.items():
            for digest, _, path in entries:
                target = (destination / listing / path).resolve()
                if not target.is_relative_to(destination.resolve()):
                    raise RuntimeError(f"Unsafe server bundle path: {path}")
                if not target.is_file() or hashlib.sha256(target.read_bytes()).hexdigest() != digest:
                    data = archive.read(f"META-INF/{listing}/{path}")
                    if hashlib.sha256(data).hexdigest() != digest:
                        raise RuntimeError(f"Checksum mismatch in server bundle: {path}")
                    target.parent.mkdir(parents=True, exist_ok=True)
                    target.write_bytes(data)
                outputs.setdefault(listing, []).append(target)
    return outputs["versions"][0], outputs["libraries"]


def write_classpath(version, side, jars):
    target = ROOT / f"build/minecraft/{version}-{side}.classpath"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text("".join(f"{Path(jar).resolve()}\n" for jar in jars), encoding="utf-8")


def named(java, tools, version, side, mappings, jar):
    target = ROOT / f"build/minecraft/named-{'server-' if side == 'server' else ''}{version}.jar"
    marker = target.with_suffix(".key")
    key = hashlib.sha256((ROOT / "tools/java/dev/agility/tools/RemapTool.java").read_bytes()).hexdigest()
    if not target.is_file() or not marker.exists() or marker.read_text() != key:
        run(java, "-cp", tools, "dev.agility.tools.RemapTool", "named", mappings, jar, jar, target)
        marker.write_text(key)
    return target


def workspace(version, java, tools, game_jar=None):
    sys.path.insert(0, str(ROOT))
    from tools.game_runtime import Downloader, Installation, allowed, matches
    installation = Installation(ROOT / ".deps/game")
    downloader = Downloader()
    sha1 = GAME_VERSIONS[version]["manifest"]
    manifest = installation.cache / f"versions/{version}/{version}.json"
    downloader.fetch({"sha1": sha1, "url": f"https://piston-meta.mojang.com/v1/packages/{sha1}/{version}.json"}, manifest,
                     [source / f"versions/{version}/{version}.json" for source in installation.sources])
    metadata = json.loads(manifest.read_text())
    downloads = metadata["downloads"]
    client = ROOT / f".deps/minecraft-{version}-client.jar"
    candidates = [installation.cache / f"versions/{version}/client.jar"]
    candidates += [source / f"versions/{version}/{version}.jar" for source in installation.sources]
    if game_jar:
        if not matches(game_jar, downloads["client"]):
            raise RuntimeError(f"The supplied Minecraft JAR must be an unmodified {version} client")
        candidates.insert(0, game_jar)
    downloader.fetch(downloads["client"], client, candidates)
    libraries = []
    for library in metadata["libraries"]:
        if allowed(library.get("rules")) and not library["name"].split(":")[-1].startswith("natives"):
            spec = library["downloads"]["artifact"]
            target = installation.cache / "libraries" / spec["path"]
            downloader.fetch(spec, target, [source / "libraries" / spec["path"] for source in installation.sources])
            libraries.append(target)
    bundle = ROOT / f".deps/minecraft-{version}-server.jar"
    downloader.fetch(downloads["server"], bundle)
    server, server_libraries = unpack_server(bundle, ROOT / f"build/minecraft/server-{version}")
    game = Game(version, client, libraries, server, server_libraries, bundle, named_client=client, named_server=server)
    if "client_mappings" in downloads:
        game.mappings = ROOT / f".deps/minecraft-{version}-mappings.txt"
        downloader.fetch(downloads["client_mappings"], game.mappings)
        game.server_mappings = ROOT / f".deps/minecraft-{version}-server-mappings.txt"
        downloader.fetch(downloads["server_mappings"], game.server_mappings)
        game.named_client = named(java, tools, version, "client", game.mappings, client)
        game.named_server = named(java, tools, version, "server", game.server_mappings, server)
    write_classpath(version, "client", [game.named_client, *libraries])
    write_classpath(version, "server", [game.named_server, *server_libraries])
    return game


BRIDGES_RESOURCE = "META-INF/agility/bridges"
ASM_PACKAGE = "dev/agility/asm/"


def relocate(java, tools, module, inputs):
    destination = ROOT / module / "build/classes/relocated"
    if destination.exists():
        shutil.rmtree(destination)
    run(java, "-cp", tools, "dev.agility.tools.Relocate", "org/objectweb/asm/", ASM_PACKAGE, destination, *inputs)
    return destination


def bridge_jar(version, directories):
    destination = ROOT / "loader/build/bridges" / BRIDGES_RESOURCE / f"{version}.jar"
    destination.parent.mkdir(parents=True, exist_ok=True)
    entries = {}
    for directory in directories:
        for path in sorted(directory.rglob("*.class")):
            name = path.relative_to(directory).as_posix()
            if name in entries:
                raise RuntimeError(f"Duplicate bridge class {name} for Minecraft {version}")
            entries[name] = path.read_bytes()
    with zipfile.ZipFile(destination, "w", compression=zipfile.ZIP_DEFLATED) as archive:
        for name, data in sorted(entries.items()):
            entry = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
            entry.compress_type = zipfile.ZIP_DEFLATED
            entry.external_attr = 0o644 << 16
            archive.writestr(entry, data)
    return destination



def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java-home", type=Path, default=os.environ.get("JAVA_HOME"))
    parser.add_argument("--minecraft-jar", type=Path, help=f"Also verify genuine Minecraft {MINECRAFT} bytecode")
    parser.add_argument("--verify-minecraft", action="store_true", help="Verify and link the pinned official client after building")
    parser.add_argument("--verify-server", action="store_true", help="Also start a real dedicated server with the example server mod")
    parser.add_argument("--benchmark", action="store_true", help="Also run the scheduler microbenchmark")
    parser.add_argument("--prepare-game", action="store_true", help="Only prepare the named compile-time Minecraft workspace")
    args = parser.parse_args()
    verification = ROOT / "build/verification.json"
    if not args.prepare_game:
        verification.unlink(missing_ok=True)
    suffix = ".exe" if os.name == "nt" else ""
    java = args.java_home / "bin" / f"java{suffix}" if args.java_home else f"java{suffix}"
    javac = args.java_home / "bin" / f"javac{suffix}" if args.java_home else f"javac{suffix}"
    asm = dependency("org.ow2.asm", "asm", ASM_VERSION, ASM_SHA256)
    commons = dependency("org.ow2.asm", "asm-commons", ASM_VERSION, ASM_COMMONS_SHA256)
    game_tools = remap_tools(javac, asm, commons)
    games = [workspace(version, java, game_tools, args.minecraft_jar if version == MINECRAFT else None) for version in MINECRAFT_VERSIONS]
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
    tree = dependency("org.ow2.asm", "asm-tree", ASM_VERSION, ASM_TREE_SHA256)
    analysis = dependency("org.ow2.asm", "asm-analysis", ASM_VERSION, ASM_ANALYSIS_SHA256)
    loader_asm = [asm, tree, analysis]
    loader = compile_module(javac, "loader", classpath=[api, *loader_asm])
    annotations = dependency("org.jetbrains", "annotations", "26.0.2", ANNOTATIONS_SHA256)
    staging = ROOT / "loader/build/bridges"
    if staging.exists():
        shutil.rmtree(staging)

    def bridge(game):
        overlays, release = GAME_VERSIONS[game.version]["bridge"], GAME_VERSIONS[game.version]["java"]
        sides = [("minecraft-bridge", "client", [game.named_client, annotations, *game.libraries], game.mappings, game.client),
                 ("server-bridge", "server", [game.named_server, annotations, *game.server_libraries], game.server_mappings, game.server)]
        directories = []
        for module, side, classpath, side_mappings, jar in sides:
            classes = compile_module(javac, module, classpath=[api, loader, *classpath], release=release, output=game.version, overlays=overlays)
            if side_mappings:
                official = ROOT / module / f"build/classes/official/{game.version}"
                if official.exists():
                    shutil.rmtree(official)
                run(java, "-cp", game_tools, "dev.agility.tools.RemapTool", "official", side_mappings, jar, classes, official, side)
                classes = official
            directories.append(classes)
        bridge_jar(game.version, directories)

    with ThreadPoolExecutor(max(1, min(len(games), (os.cpu_count() or 2) // 2))) as pool:
        list(pool.map(bridge, games))
    bridges = [staging]
    runtime = relocate(java, game_tools, "loader", [loader, *loader_asm])
    agent = package("loader", "agility-loader", runtime, bundled=[api_jar], agent=True, extra_dirs=bridges)
    server_launcher = package("loader", "agility-server", runtime, bundled=[api_jar], agent=True, extra_dirs=bridges,
                              main_class="dev.agility.loader.ServerLauncher")
    example = compile_module(javac, "example-mod", classpath=[api])
    example_jar = package("example-mod", "agility-example", example)
    server_example = compile_module(javac, "example-server-mod", classpath=[api])
    server_example_jar = package("example-server-mod", "agility-example-server", server_example)
    probe = compile_module(javac, "benchmark-agent", classpath=[asm])
    package("benchmark-agent", "agility-benchmark-agent", relocate(java, game_tools, "benchmark-agent", [probe, asm]), agent=True,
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
    shutil.copy2(server_example_jar, mods)
    run(java, f"-javaagent:{agent}", f"-Dagility.gameDir={smoke}", "-Dagility.profileEvery=1",
        "-cp", tests, "dev.agility.loader.AgentSmoke")
    report = json.loads((smoke / "agility/profile.json").read_text())
    if report.get("ticks") != 100 or report.get("frames") != 100:
        raise RuntimeError(f"Agent smoke test failed: {report}")
    callback = report["callbacks"][0]
    if callback["mod"] != "agility_example" or callback["calls"] != 5 or callback["samples"] != 5:
        raise RuntimeError(f"Example mod was not scheduled correctly: {callback}")
    if args.minecraft_jar or args.verify_minecraft:
        for game in games:
            version = game.version
            run(java, "-cp", classpath, "dev.agility.loader.MinecraftVerifier", game.client.resolve(), version, "client")
            run(java, "-cp", classpath, "dev.agility.loader.MinecraftVerifier", game.server.resolve(), version, "server")
            link_run = ROOT / f"loader/build/real-link-run-{version}"
            if link_run.exists():
                shutil.rmtree(link_run)
            (link_run / "agility/mods").mkdir(parents=True)
            shutil.copy2(example_jar, link_run / "agility/mods")
            link_classpath = os.pathsep.join(map(str, [*loader_asm, game.client, *game.libraries, tests]))
            run(java, "-Xverify:all", "-Dagility.verifyAdvancedHooks=true", f"-javaagent:{agent}", f"-Dagility.gameDir={link_run}",
                "-cp", link_classpath, "dev.agility.loader.RealClientLinkCheck")
            server_link_run = ROOT / f"loader/build/real-server-link-run-{version}"
            if server_link_run.exists():
                shutil.rmtree(server_link_run)
            (server_link_run / "agility/mods").mkdir(parents=True)
            shutil.copy2(server_example_jar, server_link_run / "agility/mods")
            server_classpath = os.pathsep.join(map(str, [*loader_asm, game.server, *game.server_libraries, tests]))
            run(java, "-Xverify:all", f"-javaagent:{agent}", f"-Dagility.gameDir={server_link_run}",
                "-cp", server_classpath, "dev.agility.loader.RealServerLinkCheck")
    if args.verify_server:
        for game in games:
            run(sys.executable, ROOT / "tools/server_smoke.py", "--java", java, "--server-jar", game.bundle,
                "--launcher", server_launcher, "--mod", server_example_jar, "--directory", ROOT / f"build/server-run-{game.version}")
    run(sys.executable, "-m", "unittest", "discover", "-s", "tools", "-p", "test_*.py")
    if args.benchmark:
        run(java, "-cp", classpath, "dev.agility.loader.SchedulerBenchmark", "64")
    artifacts = [api_jar, agent, server_launcher, example_jar, server_example_jar]
    verification.write_text(json.dumps({
        "schema": 1, "version": VERSION, "minecraft": MINECRAFT_VERSIONS,
        "sourceSha256": source_digest(),
        "minecraftVerified": bool(args.minecraft_jar or args.verify_minecraft),
        "serverVerified": bool(args.verify_server),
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
