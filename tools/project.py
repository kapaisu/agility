from pathlib import Path
import hashlib
import os
import json
import sys

ROOT = Path(getattr(sys, "_MEIPASS", Path(__file__).resolve().parents[1]))
PROPERTIES = dict(
    line.strip().split("=", 1)
    for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
    if line.strip() and not line.lstrip().startswith(("#", "!")) and "=" in line
)
VERSION = PROPERTIES["agilityVersion"]
DEFAULT_MINECRAFT = PROPERTIES["minecraftVersion"]
MINECRAFT = os.environ.get("AGILITY_MINECRAFT_VERSION", DEFAULT_MINECRAFT)
TARGETS = json.loads((ROOT / "tools/minecraft_versions.json").read_text(encoding="utf-8"))
if MINECRAFT not in TARGETS:
    raise ValueError(f"Unsupported Minecraft target: {MINECRAFT}")
JAVA_VERSION = TARGETS[MINECRAFT]["java"]
API_CONTRACT = int(PROPERTIES["apiContract"])
LICENSE_ID = "LicenseRef-Agility-Proprietary-1.0"


def source_files(root=ROOT):
    directories = ("api", "loader", "minecraft-bridge", "example-mod", "benchmark-agent",
                   "gradle-plugin", "tools", "docs", "examples", "gradle", ".github", "benchmarks")
    files = set()
    for directory in directories:
        for path in (root / directory).rglob("*"):
            relative = path.relative_to(root)
            if path.is_file() and not any(part in ("build", "__pycache__", ".gradle") for part in relative.parts):
                if path.is_symlink():
                    raise ValueError(f"Release input must not be a symlink: {relative}")
                files.add(relative)
    for name in ("README.md", "LICENSE", "ATTRIBUTION.txt", "THIRD-PARTY-NOTICES.txt", "CHANGELOG.md",
                 "gradle.properties", "build.gradle", "settings.gradle", "gradlew", ".gitignore"):
        if (root / name).is_file():
            files.add(Path(name))
    return sorted(files)


def source_digest(root=ROOT):
    result = hashlib.sha256()
    for relative in source_files(root):
        result.update(relative.as_posix().encode("utf-8") + b"\0")
        result.update(hashlib.sha256((root / relative).read_bytes()).digest())
    return result.hexdigest()
