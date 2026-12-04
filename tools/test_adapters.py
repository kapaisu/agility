import json
import unittest

from adapters import ADAPTERS, generate, obfuscated_versions
from project import GAME_VERSIONS, ROOT


class AdapterTest(unittest.TestCase):
    def test_every_version_has_a_client_and_server_adapter(self):
        index = dict(line.split("=", 1) for line in (ADAPTERS / "index.properties").read_text().splitlines() if line)
        self.assertEqual(list(GAME_VERSIONS), index["versions"].split(","))
        self.assertEqual(list(GAME_VERSIONS), index["serverVersions"].split(","))
        capabilities = json.loads((ROOT / "loader/src/main/resources/dev/agility/capabilities.json").read_text())
        self.assertEqual(list(GAME_VERSIONS), capabilities["minecraft"]["versions"])
        for version in GAME_VERSIONS:
            self.assertTrue((ADAPTERS / f"{version}.properties").is_file(), version)
            self.assertTrue((ADAPTERS / f"{version}-server.properties").is_file(), version)

    def test_obfuscated_adapters_match_the_official_mappings(self):
        versions = [v for v in obfuscated_versions() if (ROOT / f".deps/minecraft-{v}-server-mappings.txt").is_file()
                    and (ROOT / f".deps/minecraft-{v}-mappings.txt").is_file()]
        if not versions:
            self.skipTest("Run tools/build.py --prepare-game first")
        for version in versions:
            for name, text in generate(version).items():
                self.assertEqual(text, (ADAPTERS / name).read_text(encoding="utf-8"), name)


if __name__ == "__main__":
    unittest.main()
