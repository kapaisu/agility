#!/usr/bin/env python3
"""Run or debug a remapped server mod on a local dedicated server started through Agility."""
import argparse
import json
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from project import VERSION, MINECRAFT_VERSIONS


class DevServerError(Exception):
    pass


def read_descriptor(mod):
    import zipfile
    try:
        with zipfile.ZipFile(mod) as archive:
            text = archive.read("agility.mod.properties").decode("iso-8859-1")
    except (KeyError, zipfile.BadZipFile, OSError):
        raise DevServerError(f"{mod.name} is not a native Agility mod") from None
    values = dict(line.split("=", 1) for line in text.splitlines() if "=" in line and not line.startswith("#"))
    if values.get("namespace", "official") != "official":
        raise DevServerError("Build the remapped mod JAR, not the -dev JAR")
    if values.get("environment") not in ("server", "*"):
        raise DevServerError(f"{values.get('id', mod.name)} is a {values.get('environment')} mod; set environment to server or *")
    if values.get("mappings") == "client":
        raise DevServerError("This mod was remapped with client mappings; remap it with --server")
    return values


def prepare(directory, mod, java, accept_eula=False, port=None, debug=False, debug_port=5005, suspend=True, minecraft=None):
    mod = Path(mod).resolve()
    if not mod.is_file():
        raise DevServerError("Build a remapped server mod JAR before running the development server")
    read_descriptor(mod)
    launcher = ROOT / f"loader/build/libs/agility-server-{VERSION}.jar"
    minecraft = minecraft or MINECRAFT_VERSIONS[-1]
    if minecraft not in MINECRAFT_VERSIONS:
        raise DevServerError(f"Agility supports servers for Minecraft {', '.join(MINECRAFT_VERSIONS)}")
    bundle = ROOT / f".deps/minecraft-{minecraft}-server.jar"
    if not launcher.is_file() or not bundle.is_file():
        raise DevServerError("Build Agility first: python3 tools/build.py")
    if debug and not 1024 <= debug_port <= 65535:
        raise DevServerError("debug-port must be between 1024 and 65535")
    directory = Path(directory).resolve()
    mods = directory / "agility/mods"
    mods.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(bundle, directory / "server.jar")
    shutil.copyfile(mod, mods / "agility-development.jar")
    eula = directory / "eula.txt"
    if accept_eula:
        eula.write_text("eula=true\n")
    if "eula=true" not in (eula.read_text() if eula.is_file() else ""):
        raise DevServerError(f"Accept the Minecraft EULA (https://aka.ms/MinecraftEULA) in {eula} or pass --accept-eula")
    properties = directory / "server.properties"
    if not properties.is_file():
        properties.write_text(f"online-mode=false\nwhite-list=false\nserver-port={port or 25565}\nmotd=Agility development server\n")
    command = [str(java)]
    if debug:
        command.append(f"-agentlib:jdwp=transport=dt_socket,server=y,suspend={'y' if suspend else 'n'},address=127.0.0.1:{debug_port}")
    command += ["-jar", str(launcher), "nogui"]
    return directory, command


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--state-dir", type=Path, required=True)
    parser.add_argument("--mod", type=Path, required=True)
    parser.add_argument("--java", default="java")
    parser.add_argument("--minecraft", choices=MINECRAFT_VERSIONS, default=MINECRAFT_VERSIONS[-1])
    parser.add_argument("--accept-eula", action="store_true")
    parser.add_argument("--port", type=int)
    parser.add_argument("--debug", action="store_true")
    parser.add_argument("--debug-port", type=int, default=5005)
    parser.add_argument("--suspend", action=argparse.BooleanOptionalAction, default=True)
    parser.add_argument("--print-command", action="store_true", help="Prepare and print JSON without starting the server")
    args = parser.parse_args()
    directory, command = prepare(args.state_dir, args.mod, args.java, args.accept_eula, args.port,
                                 args.debug, args.debug_port, args.suspend, args.minecraft)
    if args.print_command:
        print(json.dumps({"program": command[0], "arguments": command[1:], "workingDirectory": str(directory)}, indent=2))
        return 0
    if args.debug:
        print(f"Debugger: 127.0.0.1:{args.debug_port}; suspend={args.suspend}", flush=True)
    try:
        return subprocess.run(command, cwd=directory).returncode
    except KeyboardInterrupt:
        return 130


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (DevServerError, OSError) as error:
        print(f"Agility development server: {error}", file=sys.stderr)
        sys.exit(1)
