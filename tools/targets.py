import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TARGETS = json.loads((ROOT / "tools/minecraft_versions.json").read_text(encoding="utf-8"))


def target(version):
    try:
        return TARGETS[version]
    except KeyError as error:
        raise ValueError(f"Unsupported release target {version}; available: {', '.join(TARGETS)}") from error
