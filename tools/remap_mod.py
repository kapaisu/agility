#!/usr/bin/env python3
"""Remap a native mod and agility.targets.properties using pinned official Minecraft mappings."""
import argparse
import os
from pathlib import Path
import sys
from build import ROOT, dependency, game_workspace, run, compile_module, package, ASM_SHA256, ASM_COMMONS_SHA256


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path, nargs="?")
    parser.add_argument("output", type=Path, nargs="?")
    parser.add_argument("--prepare", action="store_true")
    parser.add_argument("--java-home", type=Path, default=os.environ.get("JAVA_HOME"))
    args = parser.parse_args()
    if not args.prepare and (not args.input or not args.output or not args.input.exists() or args.input.resolve() == args.output.resolve()):
        parser.error("Input must exist and output must be a different path")
    java = args.java_home / "bin/java" if args.java_home else "java"
    javac = args.java_home / "bin/javac" if args.java_home else "javac"
    if args.prepare:
        api = compile_module(javac, "api")
        package("api", "agility-api", api)
    asm = dependency("org.ow2.asm", "asm", "9.7.1", ASM_SHA256)
    commons = dependency("org.ow2.asm", "asm-commons", "9.7.1", ASM_COMMONS_SHA256)
    _, _, tools, mappings, client = game_workspace(java, javac, asm, commons)
    if args.prepare:
        return
    run(java, "-cp", tools, "dev.agility.tools.RemapTool", "official", mappings, client,
        args.input.resolve(), args.output.resolve())


if __name__ == "__main__":
    main()
