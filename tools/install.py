import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import sys
import tempfile
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent


def manifest_attributes(payload):
    text = payload.decode("utf-8").replace("\r\n", "\n").replace("\n ", "")
    return dict(line.split(": ", 1) for line in text.split("\n\n", 1)[0].splitlines() if ": " in line)


def loader_metadata(loader):
    with zipfile.ZipFile(loader) as archive:
        if len(archive.namelist()) != len(set(archive.namelist())):
            raise ValueError("Loader JAR contains duplicate entries")
        manifest = manifest_attributes(archive.read("META-INF/MANIFEST.MF"))
        if manifest.get("Premain-Class") != "dev.agility.loader.AgilityAgent":
            raise ValueError("The supplied JAR is not an Agility loader agent")
        archive.getinfo("dev/agility/loader/AgilityAgent.class")
        capabilities = json.loads(archive.read("dev/agility/capabilities.json"))
    if not isinstance(capabilities, dict) or not isinstance(capabilities.get("minecraft"), dict):
        raise ValueError("Loader capability metadata must be a JSON object")
    version = capabilities.get("version", "")
    if not isinstance(version, str) or not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z.-]+)?", version):
        raise ValueError("Loader declares an invalid release version")
    if manifest.get("Implementation-Version") != version:
        raise ValueError("Loader manifest and capability versions disagree")
    versions = capabilities["minecraft"].get("versions", [])
    if not isinstance(versions, list):
        raise ValueError("Loader supported versions must be a list")
    if not versions or not all(isinstance(value, str) and re.fullmatch(r"[0-9]+\.[0-9]+(?:\.[0-9]+)?", value) for value in versions):
        raise ValueError("Loader has no valid supported Minecraft versions")
    if "client" not in capabilities.get("minecraft", {}).get("environments", []):
        raise ValueError("Loader does not support the client environment")
    return version, versions


def atomic_write(target, payload):
    target.parent.mkdir(parents=True, exist_ok=True)
    descriptor, temporary = tempfile.mkstemp(prefix=".agility-", suffix=".tmp", dir=target.parent)
    try:
        with os.fdopen(descriptor, "wb") as output:
            output.write(payload)
            output.flush()
            os.fsync(output.fileno())
        os.replace(temporary, target)
    finally:
        Path(temporary).unlink(missing_ok=True)


def install(minecraft_dir, game_dir, loader, example=None, minecraft_version=None):
    minecraft_dir = Path(minecraft_dir).expanduser().resolve()
    game_dir = Path(game_dir).expanduser().resolve()
    loader = Path(loader).expanduser().resolve()
    if not loader.is_file():
        raise ValueError(f"Loader JAR not found: {loader}")
    version, supported = loader_metadata(loader)
    if minecraft_version is None:
        if len(supported) != 1:
            raise ValueError("Select a supported version with --minecraft-version")
        minecraft_version = supported[0]
    if minecraft_version not in supported:
        raise ValueError(f"Unsupported Minecraft {minecraft_version}; loader supports {', '.join(supported)}")
    if example is not None:
        example = Path(example).expanduser().resolve()
        if not example.is_file():
            raise ValueError(f"Example mod not found: {example}")
    identifier = f"agility-{minecraft_version}-{version}"
    library_path = Path(f"dev/agility/agility-loader/{version}/agility-loader-{version}-mc{minecraft_version}.jar")
    target = minecraft_dir / "libraries" / library_path
    version_dir = minecraft_dir / "versions" / identifier
    version_json = version_dir / f"{identifier}.json"
    if version_json.exists():
        existing = json.loads(version_json.read_text(encoding="utf-8"))
        if not isinstance(existing, dict) or existing.get("agilityManaged") != version:
            raise ValueError(f"Refusing to replace an unmanaged version: {version_json}")
    with zipfile.ZipFile(loader) as archive:
        capabilities = json.loads(archive.read("dev/agility/capabilities.json"))
    java_version = capabilities["minecraft"].get("java", 21)
    if type(java_version) is not int or java_version not in (21, 25):
        raise ValueError("Loader declares an unsupported Java requirement")
    now = datetime.now(timezone.utc).isoformat(timespec="seconds")
    payload = loader.read_bytes()
    profile = {
        "id": identifier,
        "inheritsFrom": minecraft_version,
        "type": "release",
        "time": now,
        "releaseTime": now,
        "mainClass": "net.minecraft.client.main.Main",
        "javaVersion": {"component": "java-runtime-epsilon" if java_version == 25 else "java-runtime-delta", "majorVersion": java_version},
        "agilityManaged": version,
        "arguments": {"jvm": [
            f"-javaagent:{target}",
            "-Dagility.gameDir=${game_directory}",
            f"-Dagility.minecraft={minecraft_version}",
        ]},
        "libraries": [{
            "name": f"dev.agility:agility-loader:{version}:mc{minecraft_version}",
            "downloads": {"artifact": {
                "path": library_path.as_posix(),
                "sha1": hashlib.sha1(payload).hexdigest(),
                "size": len(payload),
            }},
        }],
    }
    if target != loader:
        if target.is_file() and target.read_bytes() != payload and not version_json.exists():
            raise ValueError(f"Refusing to replace an unmanaged library: {target}")
        atomic_write(target, payload)
    atomic_write(version_json, (json.dumps(profile, indent=2) + "\n").encode("utf-8"))
    mods = game_dir / "agility/mods"
    mods.mkdir(parents=True, exist_ok=True)
    if example is not None:
        atomic_write(mods / example.name, example.read_bytes())
    return identifier, version_json, mods


def default_loader():
    candidates = sorted((HERE / "lib").glob("agility-loader-*.jar"))
    if not candidates:
        candidates = sorted((ROOT / "loader/build/libs").glob("agility-loader-*.jar"))
    candidates = [path for path in candidates if not path.stem.endswith(("-sources", "-javadoc"))]
    if len(candidates) == 1:
        return candidates[0]
    return None


def main():
    parser = argparse.ArgumentParser(description="Install Agility into the vanilla Minecraft Launcher")
    parser.add_argument("--minecraft-dir", type=Path, required=True)
    parser.add_argument("--game-dir", type=Path)
    parser.add_argument("--loader", type=Path, default=default_loader())
    parser.add_argument("--minecraft-version")
    parser.add_argument("--with-example", action="store_true", help="Install the optional example from a source checkout")
    args = parser.parse_args()
    if args.loader is None:
        parser.error("Use --loader to select an Agility loader JAR")
    version, versions = loader_metadata(args.loader)
    example = ROOT / f"example-mod/build/libs/agility-example-{version}.jar" if args.with_example else None
    game = (args.game_dir or args.minecraft_dir).expanduser().resolve()
    identifier, version_json, mods = install(args.minecraft_dir, game, args.loader, example, args.minecraft_version)
    selected = args.minecraft_version or versions[0]
    print(f"Installed version: {identifier}\nVersion JSON: {version_json}\nMods: {mods}")
    print(f"Launch vanilla Minecraft {selected} once, then create an installation selecting {identifier}.")
    print(f"Set its Game Directory to {game}. Restart the launcher if necessary.")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, TypeError, zipfile.BadZipFile) as error:
        print(f"Installation failed: {error}", file=sys.stderr)
        sys.exit(1)
