import argparse
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile

from project import ROOT, VERSION, MINECRAFT, MINECRAFT_VERSIONS, SUPPORTED_LABEL, LEGACY_VERSIONS, JAVA_VERSION, API_CONTRACT, LICENSE_ID, source_digest, source_files
from install import loader_metadata

LEGAL = ("LICENSE", "ATTRIBUTION.txt", "THIRD-PARTY-NOTICES.txt")


def archive_bytes(entries):
    output = io.BytesIO()
    with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for name, payload in sorted(entries.items()):
            path = PurePosixPath(name)
            if path.is_absolute() or ".." in path.parts or "\\" in name:
                raise ValueError(f"Invalid release entry: {name}")
            entry = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
            entry.compress_type = zipfile.ZIP_DEFLATED
            entry.create_system = 3
            entry.external_attr = (0o755 if path.name == "gradlew" else 0o644) << 16
            archive.writestr(entry, payload, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
    return output.getvalue()


def jar_entries(path):
    with zipfile.ZipFile(path) as archive:
        if archive.testzip() is not None:
            raise ValueError(f"Corrupt JAR: {path}")
        names = archive.namelist()
        if len(names) != len(set(names)):
            raise ValueError(f"Duplicate entries in {path}")
        return {name: archive.read(name) for name in names if not name.endswith("/")}


def validate_jar(path, role):
    entries = jar_entries(path)
    for legal in ("LICENSE", "ATTRIBUTION.txt"):
        if entries.get(f"META-INF/{legal}") != (ROOT / legal).read_bytes():
            raise ValueError(f"Missing or outdated {legal} in {path}")
    for name in entries:
        if name.endswith(".class"):
            prefixes = ("dev/agility/api/",) if role == "api" else (("dev/agility/gradle/",) if role == "plugin" else ("dev/agility/",))
            if not name.startswith(prefixes):
                raise ValueError(f"Unexpected or bundled game class in {path}: {name}")
    required = {"api": "dev/agility/api/AgilityMod.class", "loader": "dev/agility/loader/AgilityAgent.class",
                "server": "dev/agility/loader/ServerLauncher.class", "plugin": "dev/agility/gradle/AgilityPlugin.class"}
    if required[role] not in entries:
        raise ValueError(f"Not an Agility {role} JAR: {path}")
    if role in ("loader", "server"):
        version, supported = loader_metadata(path)
        if version != VERSION or supported != MINECRAFT_VERSIONS:
            raise ValueError("Loader metadata does not match the release version")
        if entries.get("META-INF/THIRD-PARTY-NOTICES.txt") != (ROOT / "THIRD-PARTY-NOTICES.txt").read_bytes():
            raise ValueError("Loader is missing its third-party notice")
        for name in ("dev/agility/asm/ClassReader.class", *[f"META-INF/agility/bridges/{game}.jar" for game in MINECRAFT_VERSIONS]):
            if name not in entries:
                raise ValueError(f"Incomplete standalone loader: {name}")
        for game in MINECRAFT_VERSIONS:
            with zipfile.ZipFile(io.BytesIO(entries[f"META-INF/agility/bridges/{game}.jar"])) as bridge:
                for name in ("dev/agility/bridge/GameHooks.class", "dev/agility/bridge/server/GameServer.class"):
                    if name not in bridge.namelist():
                        raise ValueError(f"Minecraft {game} bridge is missing {name}")
    return entries


def verification():
    path = ROOT / "build/verification.json"
    if not path.is_file():
        raise ValueError("Run tools/build.py --verify-minecraft before packaging a release")
    result = json.loads(path.read_text(encoding="utf-8"))
    if result.get("schema") != 1 or result.get("version") != VERSION or result.get("minecraft") != MINECRAFT_VERSIONS:
        raise ValueError("Build verification metadata does not match this release")
    if not result.get("minecraftVerified"):
        raise ValueError("The build has not verified the real Minecraft client")
    if result.get("sourceSha256") != source_digest():
        raise ValueError("Source changed after verification; rebuild before packaging")
    required = {f"api/build/libs/agility-api-{VERSION}.jar", f"loader/build/libs/agility-loader-{VERSION}.jar",
                f"loader/build/libs/agility-server-{VERSION}.jar"}
    if not required.issubset(result.get("artifacts", {})):
        raise ValueError("Verification record does not identify the release artifacts")
    for name, digest in result.get("artifacts", {}).items():
        path = ROOT / name
        if not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest() != digest:
            raise ValueError(f"Artifact changed after verification: {name}")
    return result


def pom(group, artifact, description, dependency=None, packaging="jar"):
    project = ET.Element("project", {"xmlns": "http://maven.apache.org/POM/4.0.0"})
    for name, value in (("modelVersion", "4.0.0"), ("groupId", group), ("artifactId", artifact),
                        ("version", VERSION), ("packaging", packaging), ("name", description)):
        ET.SubElement(project, name).text = value
    license = ET.SubElement(ET.SubElement(project, "licenses"), "license")
    ET.SubElement(license, "name").text = "Agility Proprietary License 1.0"
    ET.SubElement(license, "distribution").text = "repo"
    if dependency:
        node = ET.SubElement(ET.SubElement(project, "dependencies"), "dependency")
        for name, value in zip(("groupId", "artifactId", "version"), dependency):
            ET.SubElement(node, name).text = value
    ET.indent(project, space="  ")
    return ET.tostring(project, encoding="utf-8", xml_declaration=True) + b"\n"


def source_jar(module):
    directory = ROOT / module / "src/main/java"
    entries = {path.relative_to(directory).as_posix(): path.read_bytes() for path in sorted(directory.rglob("*.java"))}
    entries.update({f"META-INF/{name}": (ROOT / name).read_bytes() for name in LEGAL})
    return archive_bytes(entries)


def collect_reference():
    directory = ROOT / "build/docs/api"
    if not (directory / "index.html").is_file():
        raise ValueError("Generate the Java reference before packaging")
    entries = {path.relative_to(directory).as_posix(): path.read_bytes() for path in sorted(directory.rglob("*")) if path.is_file()}
    entries.update({f"META-INF/{name}": (ROOT / name).read_bytes() for name in LEGAL})
    return archive_bytes(entries)


def repository(api, loader, plugin, javadoc):
    entries = {}
    artifacts = (("agility-api", api, source_jar("api"), javadoc),
                 ("agility-loader", loader, None, None),
                 ("agility-gradle-plugin", plugin, source_jar("gradle-plugin"), None))
    for artifact, binary, sources, docs in artifacts:
        prefix = f"dev/agility/{artifact}/{VERSION}/{artifact}-{VERSION}"
        entries[prefix + ".jar"] = binary
        entries[prefix + ".pom"] = pom("dev.agility", artifact, artifact.replace("-", " ").title())
        if sources:
            entries[prefix + "-sources.jar"] = sources
        if docs:
            entries[prefix + "-javadoc.jar"] = docs
    marker = "dev.agility.mod.gradle.plugin"
    prefix = f"dev/agility/mod/{marker}/{VERSION}/{marker}-{VERSION}.pom"
    entries[prefix] = pom("dev.agility.mod", marker, "Agility Gradle plugin marker",
                          ("dev.agility", "agility-gradle-plugin", VERSION), "pom")
    for name, payload in list(entries.items()):
        for algorithm in ("sha256", "sha512"):
            entries[name + "." + algorithm] = (hashlib.new(algorithm, payload).hexdigest() + "\n").encode("ascii")
    return entries


def sdk_entries(api, loader, server, plugin, maven):
    directories = ("api/src/main", "api/compatibility", "tools/java", "gradle-plugin/src/main", "docs",
                   "examples/hello-agility", "example-mod/src/main", "example-server-mod/src/main", "gradle",
                   "loader/src/test/java/transformfixture")
    selected = {path for path in source_files() if any(path.as_posix().startswith(folder + "/") for folder in directories)}
    selected.update(Path(name) for name in (*LEGAL, "gradle.properties", "gradlew", "gradle-plugin/build.gradle",
                    "gradle-plugin/settings.gradle", "gradle-plugin/README.md", "example-mod/build.gradle", "example-server-mod/build.gradle",
                    "tools/project.py", "tools/build.py", "tools/remap_mod.py",
                    "tools/dev_client.py", "tools/dev_server.py", "tools/install.py", "tools/game_runtime.py", "tools/log4j2.xml",
                    "loader/src/test/java/dev/agility/loader/InstructionTest.java"))
    entries = {path.as_posix(): (ROOT / path).read_bytes() for path in selected}
    with zipfile.ZipFile(ROOT / "gradle/wrapper/gradle-wrapper.jar") as wrapper:
        entries["third-party/gradle-wrapper-LICENSE.txt"] = wrapper.read("META-INF/LICENSE")
    entries[f"api/build/libs/agility-api-{VERSION}.jar"] = api
    entries[f"loader/build/libs/agility-loader-{VERSION}.jar"] = loader
    entries[f"loader/build/libs/agility-server-{VERSION}.jar"] = server
    entries[f"gradle-plugin/build/libs/agility-gradle-plugin-{VERSION}.jar"] = plugin
    entries.update({"maven/" + name: payload for name, payload in maven.items()})
    for path in sorted((ROOT / "build/docs/api").rglob("*")):
        if path.is_file():
            entries[path.relative_to(ROOT).as_posix()] = path.read_bytes()
    entries["README.txt"] = (f"Agility SDK {VERSION}\n\n"
        f"Requires Java {JAVA_VERSION}, Python 3.11+ and Gradle 9.8. Minecraft {SUPPORTED_LABEL} client and server.\n\n"
        "Start with examples/hello-agility. Its included Gradle build uses this SDK's\n"
        "gradle-plugin and tooling. Run gradle build from that example directory.\n"
        "The first named-game workspace preparation downloads verified Minecraft\n"
        "files into local caches. Minecraft code and mappings are not distributed here.\n\n"
        "For API-only development, the maven directory is a local Maven repository.\n"
        f"Dependency: dev.agility:agility-api:{VERSION} (compileOnly, do not shade).\n"
        "Open docs/api-site/index.html for the full documentation.\n\n"
        "The API sources and development tooling are included under the Agility Proprietary\n"
        "License 1.0. Loader and Minecraft bridge sources are in the main repository.\n"
        "The loader is already built; the documentation's root-build step is only\n"
        "for a separate source checkout. Start this SDK at the example-project step.\n\n"
        "This is a release candidate. See RELEASE-NOTES.txt for validation limits.\n"
        "See LICENSE and ATTRIBUTION.txt for code reuse and redistribution terms.\n").encode("utf-8")
    entries["README.md"] = entries["README.txt"]
    return entries


def package_release(destination):
    verified = verification()
    paths = {role: ROOT / f"{module}/build/libs/{name}-{VERSION}.jar" for role, module, name in (
        ("api", "api", "agility-api"), ("loader", "loader", "agility-loader"), ("server", "loader", "agility-server"),
        ("plugin", "gradle-plugin", "agility-gradle-plugin"))}
    for role, path in paths.items():
        validate_jar(path, role)
    plugin_verification = json.loads((ROOT / "build/plugin-verification.json").read_text(encoding="utf-8"))
    if (plugin_verification.get("sourceSha256") != source_digest()
            or plugin_verification.get("version") != VERSION
            or plugin_verification.get("artifactSha256") != hashlib.sha256(paths["plugin"].read_bytes()).hexdigest()):
        raise ValueError("Plugin changed after compilation; rebuild tools/build_plugin.py")
    binaries = {role: path.read_bytes() for role, path in paths.items()}
    javadoc = collect_reference()
    maven = repository(binaries["api"], binaries["loader"], binaries["plugin"], javadoc)
    release_notes = (ROOT / "docs/releasing.md").read_bytes()
    runtime = {name: (ROOT / name).read_bytes() for name in LEGAL}
    runtime.update({f"lib/agility-loader-{VERSION}.jar": binaries["loader"], "install.py": (ROOT / "tools/install.py").read_bytes(),
                    f"server/agility-server-{VERSION}.jar": binaries["server"]})
    runtime["README.txt"] = (f"Agility {VERSION}\n\nMinecraft {SUPPORTED_LABEL} client and dedicated server loader.\n"
        f"Minecraft {LEGACY_VERSIONS[0]} to {LEGACY_VERSIONS[-1]} run on Java {JAVA_VERSION} or newer; Minecraft {MINECRAFT_VERSIONS[len(LEGACY_VERSIONS)]} to {MINECRAFT_VERSIONS[-1]} need Java 25.\n\n"
        "Client\n\n"
        "Launch this Minecraft version once in the vanilla Minecraft Launcher.\n"
        "Then, with Python 3.11 or later, run:\n\n"
        f"  python3 install.py --minecraft-dir PATH --game-dir INSTANCE --minecraft-version {MINECRAFT_VERSIONS[-1]}\n\n"
        "Use your launcher's data directory for PATH and a separate game directory\n"
        "for INSTANCE. Create a launcher installation selecting the printed Agility\n"
        "version, and set its Game Directory to INSTANCE.\n\n"
        "Put native mod JARs in INSTANCE/agility/mods. No demo mods are installed.\n"
        "Microsoft account sign-in remains handled by the official launcher.\n\n"
        "Dedicated server\n\n"
        f"Put server/agility-server-{VERSION}.jar next to an official Minecraft {SUPPORTED_LABEL}\n"
        "server.jar, put server mods in agility/mods and start the server with:\n\n"
        f"  java -Xmx4G -jar agility-server-{VERSION}.jar nogui\n\n"
        "Arguments after the JAR are passed to Minecraft unchanged.\n\n"
        f"Diagnostics: java -jar lib/agility-loader-{VERSION}.jar capabilities\n\n"
        "This is a release candidate. See RELEASE-NOTES.txt for validation limits.\n"
        "See LICENSE and ATTRIBUTION.txt for redistribution terms.\n").encode("utf-8")
    sdk = sdk_entries(binaries["api"], binaries["loader"], binaries["server"], binaries["plugin"], maven)
    runtime["RELEASE-NOTES.txt"] = release_notes
    sdk["RELEASE-NOTES.txt"] = release_notes
    outputs = {
        f"agility-{VERSION}-runtime.zip": archive_bytes({f"agility-{VERSION}/" + name: value for name, value in runtime.items()}),
        f"agility-{VERSION}-sdk.zip": archive_bytes({f"agility-sdk-{VERSION}/" + name: value for name, value in sdk.items()}),
        f"agility-{VERSION}-maven.zip": archive_bytes(maven),
        f"agility-loader-{VERSION}.jar": binaries["loader"],
        f"agility-server-{VERSION}.jar": binaries["server"],
        f"agility-api-{VERSION}.jar": binaries["api"],
        f"agility-api-{VERSION}-sources.jar": source_jar("api"),
        f"agility-api-{VERSION}-javadoc.jar": javadoc,
        f"agility-gradle-plugin-{VERSION}.jar": binaries["plugin"],
    }
    manifest = {
        "schema": 1, "version": VERSION, "channel": "release-candidate", "apiContract": API_CONTRACT,
        "minecraft": MINECRAFT_VERSIONS, "environments": ["client", "server"], "java": JAVA_VERSION,
        "license": LICENSE_ID, "requiredCredit": "Inspired by Agility API",
        "verification": verified,
        "pluginVerification": plugin_verification,
        "unverified": ["interactive-gameplay", "full-gradle-task-execution", "windows-macos-installation"],
        "artifacts": {name: {"size": len(payload), "sha256": hashlib.sha256(payload).hexdigest()} for name, payload in sorted(outputs.items())},
    }
    outputs["release.json"] = (json.dumps(manifest, indent=2) + "\n").encode("utf-8")
    outputs["SHA256SUMS"] = "".join(f"{hashlib.sha256(payload).hexdigest()}  {name}\n" for name, payload in sorted(outputs.items())).encode("ascii")
    destination = Path(destination).resolve()
    if destination.exists():
        raise ValueError(f"Refusing to overwrite an existing release directory: {destination}")
    destination.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix=".agility-release-", dir=destination.parent) as temporary:
        staged = Path(temporary) / "release"
        staged.mkdir()
        for name, payload in outputs.items():
            (staged / name).write_bytes(payload)
        staged.rename(destination)
    verify_release(destination)
    return manifest


def verify_release(directory):
    directory = Path(directory)
    manifest = json.loads((directory / "release.json").read_text(encoding="utf-8"))
    checksums = (directory / "SHA256SUMS").read_text(encoding="ascii").splitlines()
    if len(checksums) != len(manifest["artifacts"]) + 1:
        raise ValueError("Release checksum index is incomplete")
    for line in checksums:
        digest, name = line.split("  ", 1)
        if not re.fullmatch(r"[a-zA-Z0-9_.-]+", name):
            raise ValueError("Invalid release artifact name")
        payload = (directory / name).read_bytes()
        if hashlib.sha256(payload).hexdigest() != digest:
            raise ValueError(f"Release checksum mismatch: {name}")
    for name, expected in manifest["artifacts"].items():
        if not re.fullmatch(r"[a-zA-Z0-9_.-]+", name):
            raise ValueError("Invalid manifest artifact name")
        payload = (directory / name).read_bytes()
        if len(payload) != expected["size"] or hashlib.sha256(payload).hexdigest() != expected["sha256"]:
            raise ValueError(f"Release manifest mismatch: {name}")
    return manifest


def main():
    parser = argparse.ArgumentParser(description="Build and validate Agility runtime, SDK and Maven release artifacts")
    parser.add_argument("--output", type=Path, default=ROOT / f"build/releases/{VERSION}")
    parser.add_argument("--java-home", type=Path)
    parser.add_argument("--gradle-home", type=Path)
    parser.add_argument("--skip-build", action="store_true", help="Package only when an unchanged, fully verified build exists")
    parser.add_argument("--verify", type=Path, help="Verify a completed release directory instead of building")
    args = parser.parse_args()
    if args.verify:
        manifest = verify_release(args.verify)
        print(f"Release checksums verified: {manifest['version']}")
        return
    if args.output.exists():
        parser.error("Output exists; select a new directory with --output")
    if not args.skip_build:
        command = [sys.executable, str(ROOT / "tools/build.py"), "--verify-minecraft"]
        if args.java_home:
            command += ["--java-home", str(args.java_home)]
        subprocess.run(command, cwd=ROOT, check=True)
        command = [sys.executable, str(ROOT / "tools/build_plugin.py")]
        if args.java_home:
            command += ["--java-home", str(args.java_home)]
        if args.gradle_home:
            command += ["--gradle-home", str(args.gradle_home)]
        subprocess.run(command, cwd=ROOT, check=True)
    manifest = package_release(args.output)
    print(f"Packaged {len(manifest['artifacts'])} release artifacts in {args.output}")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, zipfile.BadZipFile, subprocess.CalledProcessError) as error:
        print(f"Release failed: {error}", file=sys.stderr)
        sys.exit(1)
