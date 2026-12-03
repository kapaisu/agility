import hashlib
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location("agility_install", Path(__file__).with_name("install.py"))
installer = importlib.util.module_from_spec(spec)
spec.loader.exec_module(installer)


class InstallerTest(unittest.TestCase):
    def test_profile_paths_checksums_and_idempotence(self):
        root = Path(__file__).resolve().parents[1]
        loader = root / "loader/build/libs/agility-loader-0.1.0.jar"
        with tempfile.TemporaryDirectory(prefix="agility launcher ") as temporary:
            directory = Path(temporary)
            game = directory / "separate instance"
            identifier, version_json, mods = installer.install(directory, game, loader)
            profile = json.loads(version_json.read_text())
            self.assertEqual("1.21.11", profile["inheritsFrom"])
            self.assertEqual(identifier, profile["id"])
            artifact = profile["libraries"][0]["downloads"]["artifact"]
            installed = directory / "libraries" / artifact["path"]
            self.assertEqual(hashlib.sha1(installed.read_bytes()).hexdigest(), artifact["sha1"])
            self.assertEqual(f"-javaagent:{installed}", profile["arguments"]["jvm"][0])
            self.assertTrue(mods.is_dir())
            installer.install(directory, game, loader)
            self.assertFalse((directory / "launcher_profiles.json").exists())

    def test_existing_unmanaged_version_is_preserved(self):
        root = Path(__file__).resolve().parents[1]
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            version = directory / "versions/agility-1.21.11-0.1.0/agility-1.21.11-0.1.0.json"
            version.parent.mkdir(parents=True)
            version.write_text('{"id":"custom"}')
            with self.assertRaisesRegex(ValueError, "unmanaged"):
                installer.install(directory, directory, root / "loader/build/libs/agility-loader-0.1.0.jar")
            self.assertEqual('{"id":"custom"}', version.read_text())

class StandaloneInstallerTest(unittest.TestCase):
    def loader(self, directory, version="0.2.0", minecraft="1.21.12", manifest_version=None, java=21):
        import zipfile
        path = directory / "candidate.jar"
        with zipfile.ZipFile(path, "w") as archive:
            archive.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nPremain-Class: dev.agility.loader.AgilityAgent\r\n"
                             f"Implementation-Version: {manifest_version or version}\r\n\r\n")
            archive.writestr("dev/agility/loader/AgilityAgent.class", b"fixture")
            archive.writestr("dev/agility/capabilities.json", json.dumps({"version": version,
                             "minecraft": {"versions": [minecraft], "environments": ["client"], "java": java}}))
        return path

    def test_version_is_read_from_the_loader_not_the_installer(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            loader = self.loader(root)
            identifier, version_json, mods = installer.install(root / "minecraft", root / "game", loader)
            profile = json.loads(version_json.read_text())
            self.assertEqual("agility-1.21.12-0.2.0", identifier)
            self.assertEqual("dev.agility:agility-loader:0.2.0:mc1.21.12", profile["libraries"][0]["name"])
            self.assertFalse(list(mods.glob("*.jar")))

    def test_minecraft_variants_install_side_by_side_with_the_correct_java(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            first = self.loader(root, version="0.1.0", minecraft="1.21.11", java=21)
            _, first_json, _ = installer.install(root / "minecraft", root / "game-21", first)
            first_profile = json.loads(first_json.read_text())
            first_library = root / "minecraft/libraries" / first_profile["libraries"][0]["downloads"]["artifact"]["path"]
            first_payload = first_library.read_bytes()
            second = self.loader(root, version="0.1.0", minecraft="26.3", java=25)
            _, second_json, _ = installer.install(root / "minecraft", root / "game-26", second)
            second_profile = json.loads(second_json.read_text())
            second_library = root / "minecraft/libraries" / second_profile["libraries"][0]["downloads"]["artifact"]["path"]
            self.assertNotEqual(first_library, second_library)
            self.assertEqual(first_payload, first_library.read_bytes())
            self.assertEqual(21, first_profile["javaVersion"]["majorVersion"])
            self.assertEqual(25, second_profile["javaVersion"]["majorVersion"])
            self.assertEqual("java-runtime-epsilon", second_profile["javaVersion"]["component"])

    def test_invalid_java_requirement_is_rejected_before_writing(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            loader = self.loader(root, java=True)
            with self.assertRaisesRegex(ValueError, "Java requirement"):
                installer.install(root / "minecraft", root / "game", loader)
            self.assertFalse((root / "minecraft").exists())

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
            target = root / "minecraft/libraries/dev/agility/agility-loader/0.2.0/agility-loader-0.2.0-mc1.21.12.jar"
            target.parent.mkdir(parents=True)
            target.write_bytes(b"unmanaged")
            with self.assertRaisesRegex(ValueError, "unmanaged library"):
                installer.install(root / "minecraft", root / "game", loader)
            self.assertEqual(b"unmanaged", target.read_bytes())


if __name__ == "__main__":
    unittest.main()
