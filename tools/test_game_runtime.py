from dataclasses import replace
import hashlib
import io
import json
import os
from pathlib import Path
import sys
import tempfile
import threading
import unittest
from unittest.mock import call, patch
import zipfile

from tools.game_runtime import (Cancelled, Downloader, Installation, LaunchError, Settings,
                           allowed, default_java, default_state_dir, expand_arguments, matches,
                           external_library_path, offline_uuid, process_identity, process_options, safe_path, read_mod)


class GameRuntimeTest(unittest.TestCase):
    def test_version_ranges_reach_authoritative_java_validation(self):
        with tempfile.TemporaryDirectory() as temporary:
            jar = Path(temporary) / "range-mod.jar"
            with zipfile.ZipFile(jar, "w") as archive:
                archive.writestr("agility.mod.properties", "id=test_mod\nversion=1.0.0\napi=1\n"
                                 "minecraft=>=1.21.11 <1.22.0\nenvironment=client\nentrypoint=example.Mod\n"
                                 "depends=base@^1.0.0\n")
            self.assertEqual(">=1.21.11 <1.22.0", read_mod(jar)["minecraft"])

    def test_settings_roundtrip_and_validation(self):
        with tempfile.TemporaryDirectory() as temporary:
            settings = Settings(java="/path with spaces/java", memory_mb=2048)
            settings.save(temporary)
            self.assertEqual(settings, Settings.load(temporary))
            for changes in ({"username": "bad name"}, {"memory_mb": True}, {"memory_mb": 32},
                            {"profile_every": -1}, {"agility": "yes"}):
                with self.assertRaises(LaunchError):
                    replace(settings, **changes).validate()

    def test_corrupt_settings_produce_an_actionable_error(self):
        with tempfile.TemporaryDirectory() as temporary:
            (Path(temporary) / "settings.json").write_text("[]")
            with self.assertRaisesRegex(LaunchError, "Cannot read"):
                Settings.load(temporary)

    def test_rules_match_os_features_and_last_matching_rule(self):
        rules = [{"action": "allow"}, {"action": "disallow", "os": {"name": "windows"}}]
        self.assertTrue(allowed(rules, os_name="linux"))
        self.assertFalse(allowed(rules, os_name="windows"))
        self.assertFalse(allowed([{"action": "allow", "features": {"is_demo_user": True}}]))
        self.assertTrue(allowed([{"action": "allow", "features": {"is_demo_user": True}}], {"is_demo_user": True}))
        self.assertFalse(allowed([{"action": "allow", "os": {"arch": "^aarch64$"}}], arch="x86_64"))
        self.assertFalse(allowed([{"action": "allow", "os": {"arch": "x86"}}], arch="x86_64"))

    def test_argument_expansion_preserves_spaces_and_excludes_unmatched_rules(self):
        arguments = ["--gameDir", "${directory}", {"rules": [{"action": "allow", "features": {"demo": True}}], "value": "--demo"}]
        self.assertEqual(["--gameDir", "/path with spaces/game"], expand_arguments(arguments, {"directory": "/path with spaces/game"}, {}))
        with self.assertRaisesRegex(LaunchError, "Unsupported"):
            expand_arguments(["${missing}"], {}, {})

    def test_offline_identity_matches_minecraft_name_uuid(self):
        self.assertEqual("b50ad385829d3141a2167e7d7539ba7f", offline_uuid("Notch"))
        self.assertNotEqual(offline_uuid("Notch"), offline_uuid("notch"))

    def test_artifact_paths_cannot_escape_the_cache(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            self.assertEqual(root / "inside/file.jar", safe_path(root, "inside/file.jar"))
            for path in ("../outside.jar", "/tmp/outside.jar", "."):
                with self.assertRaises(LaunchError):
                    safe_path(root, path)

    def test_verified_cache_reuse_never_needs_network(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            source = root / "installed.jar"
            source.write_bytes(b"verified game data")
            spec = {"sha1": hashlib.sha1(source.read_bytes()).hexdigest(), "size": source.stat().st_size}
            destination = root / "own/game.jar"
            downloader = Downloader()
            with patch("urllib.request.urlopen", side_effect=AssertionError("No network expected")):
                downloader.fetch(spec, destination, [source])
                downloader.fetch(spec, destination)
            self.assertTrue(matches(destination, spec))
            self.assertEqual(1, downloader.reused)
            # Replacing an invalid local file cannot modify the installed source's hard link.
            destination.unlink()
            destination.write_bytes(b"broken")
            downloader.fetch(spec, destination, [source])
            self.assertEqual(b"verified game data", source.read_bytes())

    def test_download_checksum_failure_preserves_existing_file(self):
        with tempfile.TemporaryDirectory() as temporary:
            destination = Path(temporary) / "game.jar"
            destination.write_bytes(b"old data")
            spec = {"url": "https://example.invalid/game.jar", "sha1": hashlib.sha1(b"expected").hexdigest()}
            with patch("urllib.request.urlopen", return_value=io.BytesIO(b"wrong data")):
                with self.assertRaisesRegex(LaunchError, "checksum"):
                    Downloader().fetch(spec, destination)
            self.assertEqual(b"old data", destination.read_bytes())
            self.assertEqual([], list(destination.parent.glob("*.part")))

    def test_valid_download_is_atomically_installed(self):
        with tempfile.TemporaryDirectory() as temporary:
            destination = Path(temporary) / "game.jar"
            data = b"expected"
            spec = {"url": "https://example.invalid/game.jar", "sha1": hashlib.sha1(data).hexdigest(), "size": len(data)}
            with patch("urllib.request.urlopen", return_value=io.BytesIO(data)):
                Downloader().fetch(spec, destination)
            self.assertEqual(data, destination.read_bytes())

    def test_cancelled_preparation_does_not_access_network(self):
        cancel = threading.Event()
        cancel.set()
        with self.assertRaises(Cancelled):
            Downloader(cancel).fetch({}, Path("/nonexistent"))

    def test_mod_import_disable_enable_and_foreign_mod_rejection(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            installation = Installation(root / "state", sources=[])
            jar = root / "example.jar"
            with zipfile.ZipFile(jar, "w") as archive:
                archive.writestr("agility.mod.properties", "id=test_mod\nversion=1.0\napi=1\nminecraft=1.21.11\nenvironment=client\nentrypoint=example.Mod\n")
            installed = installation.import_mod(jar)
            self.assertTrue(installation.list_mods()[0]["enabled"])
            installation.toggle_mod(installed)
            self.assertFalse(installation.list_mods()[0]["enabled"])
            installation.toggle_mod(installed.with_name(installed.name + ".disabled"))
            self.assertTrue(installation.list_mods()[0]["enabled"])
            foreign = root / "fabric.jar"
            with zipfile.ZipFile(foreign, "w") as archive:
                archive.writestr("fabric.mod.json", "{}")
            with self.assertRaisesRegex(LaunchError, "native Agility"):
                installation.import_mod(foreign)

    def test_bundled_mod_update_preserves_disabled_state(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            installation = Installation(root / "state", sources=[])
            jar = root / "managed.jar"
            def write(version):
                with zipfile.ZipFile(jar, "w") as archive:
                    archive.writestr("agility.mod.properties", f"id=managed_mod\nversion={version}\napi=1\nminecraft=1.21.11\nenvironment=client\nentrypoint=example.Mod\n")
            write("1.0")
            installed = installation.install_bundled_mod(jar)
            installation.toggle_mod(installed)
            write("1.1")
            updated = installation.install_bundled_mod(jar)
            self.assertTrue(updated.name.endswith(".jar.disabled"))
            self.assertFalse(installed.exists())
            self.assertEqual("1.1", installation.list_mods()[0]["version"])
            self.assertFalse(installation.list_mods()[0]["enabled"])

    def test_launch_plan_switches_loader_without_changing_instance(self):
        with tempfile.TemporaryDirectory(prefix="agility test ") as temporary:
            installation = Installation(temporary, sources=[])
            installation.initialize()
            client = installation.cache / "versions/1.21.11/client.jar"
            client.parent.mkdir(parents=True)
            client.write_bytes(b"test fixture")
            manifest = {"libraries": [], "assetIndex": {"id": "29"}, "mainClass": "example.Main",
                        "arguments": {"jvm": ["-cp", "${classpath}"],
                                      "game": ["--gameDir", "${game_directory}", "--username", "${auth_player_name}",
                                               {"rules": [{"action": "allow", "features": {"is_demo_user": True}}], "value": "--demo"}]}}
            settings = Settings(java="java", agility=False)
            baseline = installation.plan(settings, manifest, validate_java=False)
            self.assertFalse(any(argument.startswith("-javaagent:") for argument in baseline.arguments))
            with patch("tools.game_runtime.LOADER_JAR", client), patch("tools.game_runtime.subprocess.run") as inspect:
                inspect.return_value.returncode = 0
                modded = installation.plan(replace(settings, agility=True, demo=True), manifest, validate_java=False)
            self.assertIn(f"-javaagent:{client}", modded.arguments)
            self.assertIn("--demo", modded.arguments)
            self.assertEqual(baseline.game_dir, modded.game_dir)
            self.assertEqual(str(installation.game), modded.arguments[modded.arguments.index("--gameDir") + 1])
            self.assertNotIn("--demo", baseline.arguments)
            with patch("tools.game_runtime.LOADER_JAR", client), patch("tools.game_runtime.subprocess.run") as inspect:
                inspect.return_value.returncode = 1
                inspect.return_value.stderr = "test_mod requires base@^1.0.0, installed 2.0.0"
                with self.assertRaisesRegex(LaunchError, "installed 2.0.0"):
                    installation.plan(replace(settings, agility=True), manifest, validate_java=False)

    def test_running_instance_cannot_be_launched_twice(self):
        from tools.game_runtime import LaunchPlan
        with tempfile.TemporaryDirectory() as temporary:
            installation = Installation(temporary, sources=[])
            installation.initialize()
            plan = LaunchPlan(sys.executable, ["-c", "import time; time.sleep(10)", str(installation.game)], installation.game)
            with (Path(temporary) / "test.log").open("wb") as output:
                process = installation.spawn_game(plan, output)
                try:
                    self.assertEqual(process.pid, installation.running_pid())
                    with self.assertRaisesRegex(LaunchError, "already running"):
                        installation.spawn_game(plan, output)
                finally:
                    process.terminate()
                    process.wait(timeout=5)
                    installation.clear_running(process.pid)
            self.assertIsNone(installation.running_pid())

    def test_windows_java_home_and_data_location(self):
        with tempfile.TemporaryDirectory() as temporary:
            java = Path(temporary) / "JDK 21/bin/java.exe"
            java.parent.mkdir(parents=True)
            java.touch()
            with patch("tools.game_runtime.platform_name", return_value="windows"), \
                 patch.dict(os.environ, {"JAVA_HOME": str(java.parents[1]), "LOCALAPPDATA": temporary}), \
                 patch("tools.game_runtime.ROOT", Path(temporary) / "app"):
                self.assertEqual(str(java), default_java())
                self.assertEqual(Path(temporary) / "Agility", default_state_dir())

    def test_running_marker_does_not_match_a_reused_pid(self):
        with tempfile.TemporaryDirectory() as temporary:
            installation = Installation(temporary, sources=[])
            (installation.state / "running.json").write_text(json.dumps({"pid": os.getpid(), "identity": "old-process"}))
            with patch("tools.game_runtime.process_identity", return_value="new-process"):
                self.assertIsNone(installation.running_pid())

    def test_current_process_has_a_stable_identity(self):
        identity = process_identity(os.getpid())
        self.assertIsNotNone(identity)
        self.assertEqual(identity, process_identity(os.getpid()))

    def test_packaged_children_do_not_inherit_bundled_linux_libraries(self):
        with tempfile.TemporaryDirectory() as temporary:
            with patch.object(sys, "frozen", True, create=True), \
                 patch.object(sys, "_MEIPASS", temporary, create=True), \
                 patch.dict(os.environ, {"LD_LIBRARY_PATH": temporary, "LD_LIBRARY_PATH_ORIG": "/system-libs",
                                         "PATH": temporary + os.pathsep + "/system-bin"}):
                environment = process_options()["env"]
                self.assertEqual("/system-libs", environment["LD_LIBRARY_PATH"])
                self.assertNotIn(temporary, environment["PATH"])
                self.assertEqual(temporary, os.environ["LD_LIBRARY_PATH"])

    def test_windows_library_search_is_restored_after_process_failure(self):
        import ctypes
        with patch("tools.game_runtime.os.name", "nt"), \
             patch.object(sys, "frozen", True, create=True), \
             patch.object(sys, "_MEIPASS", "C:/Agility/_internal", create=True), \
             patch.object(ctypes, "windll", create=True) as windows:
            with self.assertRaisesRegex(RuntimeError, "failed"):
                with external_library_path():
                    raise RuntimeError("failed")
            self.assertEqual([call(None), call("C:/Agility/_internal")], windows.kernel32.SetDllDirectoryW.call_args_list)


if __name__ == "__main__":
    unittest.main()
