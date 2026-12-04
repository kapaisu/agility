import hashlib
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

from project import VERSION

spec = importlib.util.spec_from_file_location("agility_install", Path(__file__).with_name("install.py"))
installer = importlib.util.module_from_spec(spec)
spec.loader.exec_module(installer)


class InstallerTest(unittest.TestCase):
    def test_profile_paths_checksums_and_idempotence(self):
        root = Path(__file__).resolve().parents[1]
        loader = root / f"loader/build/libs/agility-loader-{VERSION}.jar"
        with tempfile.TemporaryDirectory(prefix="agility launcher ") as temporary:
            directory = Path(temporary)
            game = directory / "separate instance"
            identifier, version_json, mods = installer.install(directory, game, loader, minecraft_version="1.21.11")
            profile = json.loads(version_json.read_text())
            self.assertEqual("1.21.11", profile["inheritsFrom"])
            self.assertEqual(identifier, profile["id"])
            artifact = profile["libraries"][0]["downloads"]["artifact"]
            installed = directory / "libraries" / artifact["path"]
            self.assertEqual(hashlib.sha1(installed.read_bytes()).hexdigest(), artifact["sha1"])
            self.assertEqual(f"-javaagent:{installed}", profile["arguments"]["jvm"][0])
            self.assertTrue(mods.is_dir())
            installer.install(directory, game, loader, minecraft_version="1.21.11")
            self.assertFalse((directory / "launcher_profiles.json").exists())

    def test_existing_unmanaged_version_is_preserved(self):
        root = Path(__file__).resolve().parents[1]
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            version = directory / f"versions/agility-1.21.11-{VERSION}/agility-1.21.11-{VERSION}.json"
            version.parent.mkdir(parents=True)
            version.write_text('{"id":"custom"}')
            with self.assertRaisesRegex(ValueError, "unmanaged"):
                installer.install(directory, directory, root / f"loader/build/libs/agility-loader-{VERSION}.jar", minecraft_version="1.21.11")
            self.assertEqual('{"id":"custom"}', version.read_text())

class StandaloneInstallerTest(unittest.TestCase):
    def loader(self, directory, version="0.2.0", minecraft="1.21.12", manifest_version=None):
        import zipfile
        path = directory / "candidate.jar"
        with zipfile.ZipFile(path, "w") as archive:
            archive.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nPremain-Class: dev.agility.loader.AgilityAgent\r\n"
                             f"Implementation-Version: {manifest_version or version}\r\n\r\n")
            archive.writestr("dev/agility/loader/AgilityAgent.class", b"fixture")
            archive.writestr("dev/agility/capabilities.json", json.dumps({"version": version,
                             "minecraft": {"versions": [minecraft], "environments": ["client"]}}))
        return path

    def test_version_is_read_from_the_loader_not_the_installer(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            loader = self.loader(root)
            identifier, version_json, mods = installer.install(root / "minecraft", root / "game", loader)
            profile = json.loads(version_json.read_text())
            self.assertEqual("agility-1.21.12-0.2.0", identifier)
            self.assertEqual("dev.agility:agility-loader:0.2.0", profile["libraries"][0]["name"])
            self.assertFalse(list(mods.glob("*.jar")))

    def test_inconsistent_manifest_and_capabilities_are_rejected_before_writing(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            loader = self.loader(root, manifest_version="0.1.0")
            with self.assertRaisesRegex(ValueError, "versions disagree"):
                installer.install(root / "minecraft", root / "game", loader)
            self.assertFalse((root / "minecraft").exists())

    def test_unsupported_game_version_is_rejected_without_installation(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            loader = self.loader(root)
            with self.assertRaisesRegex(ValueError, "Unsupported Minecraft"):
                installer.install(root / "minecraft", root / "game", loader, minecraft_version="1.20.1")
            self.assertFalse((root / "minecraft").exists())

    def test_version_cannot_escape_the_library_directory(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            loader = self.loader(root, version="../../outside")
            with self.assertRaisesRegex(ValueError, "invalid release version"):
                installer.install(root / "minecraft", root / "game", loader)
            self.assertFalse((root / "minecraft").exists())

    def test_failed_atomic_replace_preserves_original_file_and_removes_temporary(self):
        from unittest.mock import patch
        with tempfile.TemporaryDirectory() as temporary:
            target = Path(temporary) / "loader.jar"
            target.write_bytes(b"previous")
            with patch.object(installer.os, "replace", side_effect=OSError("disk failure")):
                with self.assertRaisesRegex(OSError, "disk failure"):
                    installer.atomic_write(target, b"replacement")
            self.assertEqual(b"previous", target.read_bytes())
            self.assertEqual([target], list(target.parent.iterdir()))

    def test_unmanaged_library_is_not_overwritten(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            loader = self.loader(root)
            target = root / "minecraft/libraries/dev/agility/agility-loader/0.2.0/agility-loader-0.2.0.jar"
            target.parent.mkdir(parents=True)
            target.write_bytes(b"unmanaged")
            with self.assertRaisesRegex(ValueError, "unmanaged library"):
                installer.install(root / "minecraft", root / "game", loader)
            self.assertEqual(b"unmanaged", target.read_bytes())


if __name__ == "__main__":
    unittest.main()
