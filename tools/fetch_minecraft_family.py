import argparse
import hashlib
import json
from pathlib import Path
import os
import subprocess
import sys
import tempfile
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
from tools.game_runtime import allowed, safe_path

DEFAULT_MANIFEST = Path.home() / "manifest.json"


def digest(path):
    value = hashlib.sha1()
    with path.open("rb") as source:
        while chunk := source.read(1024 * 1024):
            value.update(chunk)
    return value.hexdigest()


def fetch(spec, destination):
    destination.parent.mkdir(parents=True, exist_ok=True)
    if destination.is_file() and destination.stat().st_size == spec["size"] and digest(destination) == spec["sha1"]:
        return False
    if urlparse(spec["url"]).scheme != "https":
        raise ValueError(f"Refusing non-HTTPS download: {spec['url']}")
    handle, temporary_name = tempfile.mkstemp(prefix=destination.name + ".", suffix=".part", dir=destination.parent)
    os.close(handle)
    Path(temporary_name).unlink()
    temporary = Path(temporary_name)
    try:
        subprocess.run(["curl", "--fail", "--location", "--silent", "--show-error", "--retry", "3",
                        "--retry-all-errors", "--output", temporary, spec["url"]], check=True)
        if temporary.stat().st_size != spec["size"] or digest(temporary) != spec["sha1"]:
            raise ValueError(f"Downloaded file failed size or SHA-1 validation: {destination}")
        temporary.replace(destination)
    finally:
        temporary.unlink(missing_ok=True)
    return True


def family_versions(manifest):
    return [entry for entry in manifest["versions"] if entry["type"] == "release"
            and (entry["id"] == "1.21" or entry["id"].startswith("1.21.") or entry["id"].startswith("26."))]


def prepare(manifest_path, cache, plan_only):
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    versions = family_versions(manifest)
    if not versions:
        raise ValueError("The manifest contains no released 1.21.x or 26.x versions")
    tasks = []
    for entry in versions:
        metadata_path = cache / "versions" / entry["id"] / f"{entry['id']}.json"
        if metadata_path.is_file() and digest(metadata_path) == entry["sha1"]:
            metadata = json.loads(metadata_path.read_text(encoding="utf-8"))
        else:
            metadata_path.parent.mkdir(parents=True, exist_ok=True)
            with tempfile.NamedTemporaryFile(dir=metadata_path.parent, suffix=".part", delete=False) as stream:
                temporary = Path(stream.name)
            try:
                subprocess.run(["curl", "--fail", "--location", "--silent", "--show-error", "--retry", "3",
                                "--retry-all-errors", "--output", temporary, entry["url"]], check=True)
                if digest(temporary) != entry["sha1"]:
                    raise ValueError(f"Metadata SHA-1 mismatch for Minecraft {entry['id']}")
                temporary.replace(metadata_path)
            finally:
                temporary.unlink(missing_ok=True)
            metadata = json.loads(metadata_path.read_text(encoding="utf-8"))
        if metadata.get("id") != entry["id"] or metadata.get("type") != "release":
            raise ValueError(f"Metadata does not describe the released version {entry['id']}")
        client = metadata["downloads"]["client"]
        tasks.append((entry["id"], client, cache / "versions" / entry["id"] / "client.jar"))
        mappings = metadata["downloads"].get("client_mappings")
        mappings_path = ROOT / ".deps" / f"minecraft-{entry['id']}-mappings.txt"
        if mappings:
            tasks.append((entry["id"] + " mappings", mappings, mappings_path))
        else:
            mappings_path.write_text("", encoding="utf-8")
        for library in metadata.get("libraries", []):
            artifact = library.get("downloads", {}).get("artifact")
            if artifact and allowed(library.get("rules")):
                destination = safe_path(cache / "libraries", artifact["path"])
                tasks.append((entry["id"] + " library", artifact, destination))
    total_bytes = sum(task[1]["size"] for task in tasks if not task[2].is_file()
                      or task[2].stat().st_size != task[1]["size"]
                      or digest(task[2]) != task[1]["sha1"])
    print(f"Minecraft versions: {', '.join(entry['id'] for entry in versions)}")
    print(f"Missing download size: {total_bytes / (1024 ** 2):.1f} MiB")
    if plan_only:
        return
    downloaded = 0
    for label, spec, destination in tasks:
        if fetch(spec, destination):
            downloaded += 1
            print(f"Downloaded {label}: {destination}", flush=True)
    print(f"Family cache ready. New files downloaded: {downloaded}")


def main():
    parser = argparse.ArgumentParser(description="Cache released Minecraft client files for the 1.21.x and 26.x families")
    parser.add_argument("--manifest", type=Path, default=DEFAULT_MANIFEST)
    parser.add_argument("--cache", type=Path, default=ROOT / ".deps/game/cache")
    parser.add_argument("--plan", action="store_true")
    args = parser.parse_args()
    prepare(args.manifest, args.cache, args.plan)


if __name__ == "__main__":
    main()
