#!/usr/bin/env python3
"""Prepare a Minecraft development workspace and turn a named development JAR into a runtime mod JAR."""
import argparse
import os
from pathlib import Path
import zipfile
from build import (ROOT, dependency, remap_tools, workspace, run, compile_module, package,
                   ASM_VERSION, ASM_SHA256, ASM_COMMONS_SHA256)
from project import MINECRAFT, MINECRAFT_VERSIONS


def mark_runtime(source, target):
    with zipfile.ZipFile(source) as archive, zipfile.ZipFile(target, "w", compression=zipfile.ZIP_DEFLATED) as output:
        for entry in archive.infolist():
            data = archive.read(entry)
            if entry.filename == "agility.mod.properties":
                lines = [line for line in data.decode("iso-8859-1").splitlines() if not line.startswith(("namespace=", "mappings="))]
                data = ("\n".join([*lines, "namespace=official"]) + "\n").encode("iso-8859-1")
            output.writestr(entry, data)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path, nargs="?")
    parser.add_argument("output", type=Path, nargs="?")
    parser.add_argument("--prepare", action="store_true")
    parser.add_argument("--java-home", type=Path, default=os.environ.get("JAVA_HOME"))
    parser.add_argument("--minecraft", default=MINECRAFT, choices=MINECRAFT_VERSIONS)
    parser.add_argument("--server", action="store_true", help="Use the dedicated server instead of the client")
    args = parser.parse_args()
    if not args.prepare and (not args.input or not args.output or not args.input.exists() or args.input.resolve() == args.output.resolve()):
        parser.error("Input must exist and output must be a different path")
    java = args.java_home / "bin/java" if args.java_home else "java"
    javac = args.java_home / "bin/javac" if args.java_home else "javac"
    if args.prepare:
        api = compile_module(javac, "api")
        package("api", "agility-api", api)
    asm = dependency("org.ow2.asm", "asm", ASM_VERSION, ASM_SHA256)
    commons = dependency("org.ow2.asm", "asm-commons", ASM_VERSION, ASM_COMMONS_SHA256)
    tools = remap_tools(javac, asm, commons)
    game = workspace(args.minecraft, java, tools)
    if args.prepare:
        return
    if game.mappings is None:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        mark_runtime(args.input, args.output)
        return
    mappings, jar = (game.server_mappings, game.server) if args.server else (game.mappings, game.client)
    run(java, "-cp", tools, "dev.agility.tools.RemapTool", "official", mappings, jar,
        args.input.resolve(), args.output.resolve(), "server" if args.server else "client")


if __name__ == "__main__":
    main()
