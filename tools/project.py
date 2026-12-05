from pathlib import Path
import hashlib
import sys

ROOT = Path(getattr(sys, "_MEIPASS", Path(__file__).resolve().parents[1]))
PROPERTIES = dict(
    line.strip().split("=", 1)
    for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
    if line.strip() and not line.lstrip().startswith(("#", "!")) and "=" in line
)
VERSION = PROPERTIES["agilityVersion"]
MINECRAFT = PROPERTIES["minecraftVersion"]
GAME_VERSIONS = {
    "1.21": {"manifest": "d09e5b8160a556576b87ba24d75ad9fe8bde8ba2", "java": 21, "bridge": ("1.21.10", "1.21.8", "1.21.5", "1.21.1")},
    "1.21.1": {"manifest": "c2edce3f2e7ea75b0bb0cdf778c6876aa00f2b14", "java": 21, "bridge": ("1.21.10", "1.21.8", "1.21.5", "1.21.1")},
    "1.21.2": {"manifest": "d7b69aa9d943c3047bb8ce5b3b9a15cfacdb4428", "java": 21, "bridge": ("1.21.10", "1.21.8", "1.21.5", "1.21.4")},
    "1.21.3": {"manifest": "0f1f474a915d7af11c14db0dbf6e502a907d0eb3", "java": 21, "bridge": ("1.21.10", "1.21.8", "1.21.5", "1.21.4")},
    "1.21.4": {"manifest": "0d60e4fb1a88854370b1b17da2ce78878f04a00c", "java": 21, "bridge": ("1.21.10", "1.21.8", "1.21.5", "1.21.4")},
    "1.21.5": {"manifest": "503fd8a4d138b3824c75255d62d3cb36e0cca39f", "java": 21, "bridge": ("1.21.10", "1.21.8", "1.21.5")},
    "1.21.6": {"manifest": "ed751bf1f57ef942c50d56627de36b2eca9e2ff9", "java": 21, "bridge": ("1.21.10", "1.21.8")},
    "1.21.7": {"manifest": "acabd0ce56c2ee92524640c7e6c251e40808018d", "java": 21, "bridge": ("1.21.10", "1.21.8")},
    "1.21.8": {"manifest": "592a04e0877cc3f7366d7b348fdd3caba7c73447", "java": 21, "bridge": ("1.21.10", "1.21.8")},
    "1.21.9": {"manifest": "13b25aa39f27963559ea88cb9c11eb57f8022dc5", "java": 21, "bridge": ("1.21.10",)},
    "1.21.10": {"manifest": "e64d5f0e02f5b6d6a7a5eefc11419d33ca120ad9", "java": 21, "bridge": ("1.21.10",)},
    "1.21.11": {"manifest": "2988a8ff8246ef562daea6e39ab74a3f6c9b798e", "java": 21, "bridge": ()},
    "26.1": {"manifest": "4d43f0a7dce9c5ed3d23de550070114d8e09a65b", "java": 25, "bridge": ("26.3", "26.1")},
    "26.1.1": {"manifest": "e5371d433710dca37a371b6f6f938f6c45f85643", "java": 25, "bridge": ("26.3", "26.1")},
    "26.1.2": {"manifest": "2e24cd7bdce60b3877c9099e16bd1da74e5eb6b7", "java": 25, "bridge": ("26.3", "26.1")},
    "26.2": {"manifest": "014ad484f47f238930708435310d64482631a969", "java": 25, "bridge": ("26.3", "26.2")},
    "26.3": {"manifest": "1b9e8c024b5f63994b6fe842d1adec0ea25bc264", "java": 25, "bridge": ("26.3",)},
}
MINECRAFT_VERSIONS = PROPERTIES["minecraftVersions"].split(",")
if MINECRAFT_VERSIONS != list(GAME_VERSIONS):
    raise ValueError("gradle.properties minecraftVersions must match GAME_VERSIONS")
LEGACY_VERSIONS = [version for version in MINECRAFT_VERSIONS if GAME_VERSIONS[version]["java"] == 21]
SUPPORTED_LABEL = f"{LEGACY_VERSIONS[0]} to {LEGACY_VERSIONS[-1]} and {MINECRAFT_VERSIONS[len(LEGACY_VERSIONS)]} to {MINECRAFT_VERSIONS[-1]}"
JAVA_VERSION = int(PROPERTIES["javaVersion"])
API_CONTRACT = int(PROPERTIES["apiContract"])
LICENSE_ID = "LicenseRef-Agility-Proprietary-1.0"


def source_files(root=ROOT):
    directories = ("api", "loader", "minecraft-bridge", "server-bridge", "example-mod", "example-server-mod", "benchmark-agent",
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
