import argparse
import html
import json
import re
from html.parser import HTMLParser
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


class Text(HTMLParser):
    def __init__(self):
        super().__init__()
        self.parts = []

    def handle_data(self, data):
        self.parts.append(data)


def plain(fragment):
    parser = Text()
    parser.feed(fragment)
    return re.sub(r"\s+", " ", "".join(parser.parts)).strip().replace("\u2014", ", ")


def build(output):
    baseline = json.loads((ROOT / "api/compatibility/api-1.json").read_text())
    types = dict(baseline["types"])
    for reference in (ROOT / "build/docs/api/dev/agility/api").rglob("*.html"):
        relative = reference.relative_to(ROOT / "build/docs/api")
        if '<div class="type-signature">' not in reference.read_text(encoding="utf-8"):
            continue
        package = ".".join(relative.parts[:-1])
        qualified = package + "." + reference.stem.replace(".", "$")
        types.setdefault(qualified, {"declaration": ""})
    entries = []
    for qualified, contract in sorted(types.items()):
        package, raw_name = qualified.rsplit(".", 1)
        name = raw_name.replace("$", ".")
        relative = package.replace(".", "/") + "/" + name + ".html"
        reference = ROOT / "build/docs/api" / relative
        if not reference.exists():
            raise SystemExit("Build the Java reference first: " + str(reference))
        source_name = raw_name.split("$", 1)[0] + ".java"
        source_path = "api/src/main/java/" + package.replace(".", "/") + "/" + source_name
        document = reference.read_text()
        description = re.search(r'<section class="class-description".*?</section>', document, re.S)
        summary = re.search(r'<div class="block">(.*?)</div>', description.group(0), re.S) if description else None
        members = []
        for anchor, fragment in re.findall(r'<section class="detail" id="([^"]+)">(.*?)</section>', document, re.S):
            signature = re.search(r'<div class="member-signature">(.*?)</div>', fragment, re.S)
            title = re.search(r'<h3>(.*?)</h3>', fragment, re.S)
            block = re.search(r'<div class="block">(.*?)</div>', fragment, re.S)
            if not signature or not title:
                continue
            members.append({"id": html.unescape(anchor), "name": plain(title.group(1)), "signature": plain(signature.group(1)), "description": plain(block.group(1)) if block else ""})
        signature = re.search(r'<div class="type-signature">(.*?)</div>', document, re.S)
        declaration = plain(signature.group(1)) if signature else contract["declaration"].rstrip(" {")
        kind = "annotation" if "@interface " in declaration else "enum" if " enum " in declaration else "record" if " record " in declaration else "interface" if "interface " in declaration else "class"
        group = {"dev.agility.api": "Client", "dev.agility.api.event": "Events", "dev.agility.api.thread": "Threads", "dev.agility.api.ui": "UI", "dev.agility.api.transform": "Transformations"}[package]
        entries.append({"name": name, "qualified": qualified.replace("$", "."), "package": package, "group": group, "kind": kind, "declaration": declaration, "description": plain(summary.group(1)) if summary else "", "members": members, "source": "../../" + source_path, "reference": "../../build/docs/api/" + relative})
    output.write_text("const AGILITY_REFERENCE = " + json.dumps(entries, ensure_ascii=False, indent=2) + ";\n")
    print("Wrote " + str(len(entries)) + " types and " + str(sum(len(e["members"]) for e in entries)) + " members to " + str(output))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, default=ROOT / "docs/api-site/api-data.js")
    build(parser.parse_args().output)
