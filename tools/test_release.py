import hashlib
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import release


class ReleaseTest(unittest.TestCase):
    def test_archives_are_reproducible_and_reject_parent_paths(self):
        first = release.archive_bytes({"b.txt": b"b", "a.txt": b"a"})
        second = release.archive_bytes({"a.txt": b"a", "b.txt": b"b"})
        self.assertEqual(first, second)
        with zipfile.ZipFile(io.BytesIO(first)) as archive:
            self.assertEqual(["a.txt", "b.txt"], archive.namelist())
            self.assertTrue(all(value.date_time == (1980, 1, 1, 0, 0, 0) for value in archive.infolist()))
        with self.assertRaisesRegex(ValueError, "Invalid release entry"):
            release.archive_bytes({"../escape": b"invalid"})

    def test_checksum_verification_detects_tampered_artifact(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            payload = b"binary"
            artifact = {"size": len(payload), "sha256": hashlib.sha256(payload).hexdigest()}
            manifest = json.dumps({"version": "test", "artifacts": {"loader.jar": artifact}}).encode()
            (root / "loader.jar").write_bytes(payload)
            (root / "release.json").write_bytes(manifest)
            (root / "SHA256SUMS").write_text(f"{hashlib.sha256(payload).hexdigest()}  loader.jar\n"
                                           f"{hashlib.sha256(manifest).hexdigest()}  release.json\n")
            self.assertEqual("test", release.verify_release(root)["version"])
            (root / "loader.jar").write_bytes(b"tampered")
            with self.assertRaisesRegex(ValueError, "checksum mismatch"):
                release.verify_release(root)

    def test_release_refuses_unverified_or_changed_source(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            (root / "build").mkdir()
            record = {"schema": 1, "version": release.VERSION, "minecraft": release.MINECRAFT_VERSIONS,
                      "minecraftVerified": False, "sourceSha256": "previous", "artifacts": {}}
            path = root / "build/verification.json"
            path.write_text(json.dumps(record))
            with patch.object(release, "ROOT", root), patch.object(release, "source_digest", return_value="current"):
                with self.assertRaisesRegex(ValueError, "real Minecraft"):
                    release.verification()
                record["minecraftVerified"] = True
                path.write_text(json.dumps(record))
                with self.assertRaisesRegex(ValueError, "Source changed"):
                    release.verification()

    def test_runtime_jar_contains_no_game_classes_and_bundles_licenses(self):
        path = release.ROOT / f"loader/build/libs/agility-loader-{release.VERSION}.jar"
        self.assertTrue(path.is_file(), "Build the loader before running release checks")
        entries = release.validate_jar(path, "loader")
        self.assertNotIn("agility.mod.properties", entries)
        with tempfile.TemporaryDirectory() as temporary:
            corrupted = Path(temporary) / "loader.jar"
            entries["net/minecraft/Fake.class"] = b"fixture"
            corrupted.write_bytes(release.archive_bytes(entries))
            with self.assertRaisesRegex(ValueError, "bundled game class"):
                release.validate_jar(corrupted, "loader")

    def test_api_jar_does_not_bundle_loader_or_asm(self):
        path = release.ROOT / f"api/build/libs/agility-api-{release.VERSION}.jar"
        entries = release.validate_jar(path, "api")
        self.assertFalse(any(name.startswith(("dev/agility/loader/", "org/objectweb/asm/")) for name in entries))

    def test_maven_marker_resolves_the_plugin_implementation(self):
        from xml.etree import ElementTree
        content = release.pom("dev.agility.mod", "dev.agility.mod.gradle.plugin", "Agility plugin",
                              ("dev.agility", "agility-gradle-plugin", release.VERSION), "pom")
        tree = ElementTree.fromstring(content)
        ns = {"m": "http://maven.apache.org/POM/4.0.0"}
        self.assertEqual("agility-gradle-plugin", tree.findtext("m:dependencies/m:dependency/m:artifactId", namespaces=ns))
        self.assertEqual("Agility Proprietary License 1.0", tree.findtext("m:licenses/m:license/m:name", namespaces=ns))

    def test_sdk_includes_development_tools_without_loader_implementation_sources(self):
        entries = release.sdk_entries(b"api", b"loader", b"server", b"plugin", {})
        self.assertIn("api/src/main/java/dev/agility/api/AgilityMod.java", entries)
        self.assertIn("tools/remap_mod.py", entries)
        self.assertIn("tools/project.py", entries)
        self.assertIn("examples/hello-agility/build.gradle", entries)
        self.assertIn("tools/dev_server.py", entries)
        self.assertIn("example-server-mod/src/main/java/dev/agility/example/server/ServerExample.java", entries)
        self.assertEqual(b"server", entries[f"loader/build/libs/agility-server-{release.VERSION}.jar"])
        self.assertIn("README.md", entries)
        self.assertFalse(any(name.startswith(("loader/src/main/", "minecraft-bridge/src/main/", "server-bridge/src/main/")) for name in entries))
        self.assertFalse(any("/.deps/game/" in name or "/.deps/" in name for name in entries))

class DiagnosticCommandTest(unittest.TestCase):
    def test_version_and_invalid_command_have_distinct_exit_statuses(self):
        import os
        import shutil
        import subprocess
        java = Path(os.environ.get("JAVA_HOME", "/usr/lib/jvm/java-21-openjdk")) / "bin/java"
        program = str(java) if java.is_file() else shutil.which("java")
        self.assertIsNotNone(program, "A Java runtime is required")
        loader = release.ROOT / f"loader/build/libs/agility-loader-{release.VERSION}.jar"
        result = subprocess.run([program, "-jar", str(loader), "--version"], capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(release.VERSION, result.stdout.strip())
        invalid = subprocess.run([program, "-jar", str(loader), "not-a-command"], capture_output=True, text=True)
        self.assertNotEqual(0, invalid.returncode)
        self.assertIn("--help", invalid.stderr)


if __name__ == "__main__":
    unittest.main()
