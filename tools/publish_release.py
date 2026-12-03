import argparse
import json
import os
from pathlib import Path
import subprocess
import sys

from project import ROOT, VERSION, source_digest
from release import verify_release
from release_target import release_tag, selected_target
from targets import target


def notes(manifest):
    minecraft = manifest["minecraft"]
    return f"""Agility {VERSION} for Minecraft {minecraft}

Java {manifest['java']} or newer required
Client loader and public API release candidate

| Download | Use |
| :--- | :--- |
| agility-loader-{VERSION}-mc{minecraft}.jar | Embed in a Minecraft launcher as a startup agent |
| agility-api-{VERSION}.jar | Compile native mods with a compile-only dependency |
| agility-api-{VERSION}-sources.jar | Public API sources |
| agility-api-{VERSION}-javadoc.jar | Java API reference |
| agility-{VERSION}-runtime.zip | Loader and official-launcher installer |
| agility-{VERSION}-sdk.zip | Development tools, examples and documentation |
| agility-{VERSION}-maven.zip | Static Maven repository |
| agility-gradle-plugin-{VERSION}.jar | Local development plugin |
| SHA256SUMS | Download checksums |

Only Minecraft {minecraft} is supported by this loader build
Other patches require their own verified adapters

The build verifies transformed game classes and bridge linkage without initializing Minecraft
Interactive gameplay and complete Gradle run and debugger behavior remain pending validation
No measured FPS or power advantage is claimed

The desktop launcher and Right Shift mod are excluded
Redistribution terms are in the included Agility Proprietary License
"""


def validate_release(directory, tag):
    minecraft = selected_target(tag)
    manifest = verify_release(directory)
    if manifest.get("version") != VERSION or manifest.get("minecraft") != minecraft:
        raise ValueError("Release artifacts do not match the selected tag")
    if manifest.get("verification", {}).get("sourceSha256") != source_digest():
        raise ValueError("Release source changed after verification")
    if manifest.get("java") != target(minecraft)["java"]:
        raise ValueError("Release Java requirement disagrees with its target")
    return manifest


def main():
    parser = argparse.ArgumentParser(description="Publish a verified Agility release candidate to GitHub")
    parser.add_argument("--tag")
    parser.add_argument("--minecraft")
    parser.add_argument("--directory", type=Path)
    parser.add_argument("--repository", default=os.environ.get("GITHUB_REPOSITORY", "kapaisu/agility"))
    parser.add_argument("--plan", action="store_true")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()
    tag = args.tag or (release_tag(args.minecraft) if args.minecraft else None)
    if not tag:
        parser.error("Select --minecraft or --tag")
    minecraft = selected_target(tag)
    if args.minecraft and args.minecraft != minecraft:
        parser.error("Tag and Minecraft version disagree")
    selected = target(minecraft)
    if args.plan:
        values = {"minecraft": minecraft, "java": str(selected["java"]), "tag": tag}
        if os.environ.get("GITHUB_OUTPUT"):
            with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
                output.write("".join(f"{key}={value}\n" for key, value in values.items()))
        print(json.dumps(values))
        return
    directory = (args.directory or ROOT / f"build/releases/{VERSION}-mc{minecraft}").resolve()
    manifest = validate_release(directory, tag)
    notes_file = directory / "github-release-notes.md"
    notes_file.write_text(notes(manifest), encoding="utf-8")
    files = [directory / name for name in sorted(manifest["artifacts"])]
    files += [directory / "release.json", directory / "SHA256SUMS"]
    command = ["gh", "release", "create", tag, "--repo", args.repository,
               "--title", f"Agility {VERSION} for Minecraft {minecraft}",
               "--notes-file", str(notes_file), "--prerelease", "--target",
               subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip(),
               *map(str, files)]
    if args.dry_run:
        print(json.dumps({"tag": tag, "minecraft": minecraft, "assets": [path.name for path in files], "notesFile": str(notes_file)}, indent=2))
        return
    status = subprocess.check_output(["git", "status", "--porcelain"], cwd=ROOT, text=True)
    if status.strip():
        raise ValueError("Commit the complete source tree before publishing")
    tagged = subprocess.run(["git", "rev-parse", f"refs/tags/{tag}^{{commit}}"], cwd=ROOT, capture_output=True, text=True)
    head = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    if tagged.returncode == 0 and tagged.stdout.strip() != head:
        raise ValueError("The release tag does not point to the verified source commit")
    subprocess.run(command, cwd=ROOT, check=True)


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, subprocess.CalledProcessError) as error:
        print(f"Release publication failed: {error}", file=sys.stderr)
        sys.exit(1)
