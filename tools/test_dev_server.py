from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import dev_server
from dev_server import DevServerError, prepare
from project import VERSION, MINECRAFT_VERSIONS


class DevelopmentServerTest(unittest.TestCase):
    def mod(self, directory, environment="server", extra=""):
        file = directory / f"mod-{environment}.jar"
        with zipfile.ZipFile(file, "w") as archive:
            archive.writestr("agility.mod.properties", f"id=dev_server_mod\nversion=1.0.0\napi=1\nnamespace=official\n"
                             f"minecraft=1.21.11\nenvironment={environment}\nentrypoint=example.Mod\n{extra}")
        return file

    def home(self, directory):
        (directory / "loader/build/libs").mkdir(parents=True)
        (directory / f"loader/build/libs/agility-server-{VERSION}.jar").write_bytes(b"launcher")
        (directory / ".deps").mkdir()
        for version in MINECRAFT_VERSIONS:
            (directory / f".deps/minecraft-{version}-server.jar").write_bytes(f"bundle {version}".encode())
        return patch.object(dev_server, "ROOT", directory)

    def test_server_is_prepared_with_the_mod_and_optional_debugger(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            with self.home(directory):
                run, command = prepare(directory / "run", self.mod(directory), "java", accept_eula=True)
                _, debug = prepare(directory / "run", self.mod(directory, "*"), "java", debug=True, debug_port=5007, suspend=False)
            self.assertEqual(["java", "-jar", str(directory / f"loader/build/libs/agility-server-{VERSION}.jar"), "nogui"], command)
            self.assertIn("-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5007", debug)
            self.assertEqual(f"bundle {MINECRAFT_VERSIONS[-1]}".encode(), (run / "server.jar").read_bytes())
            with self.home(directory / "older"):
                older, _ = prepare(directory / "older-run", self.mod(directory), "java", accept_eula=True, minecraft=MINECRAFT_VERSIONS[0])
            self.assertEqual(f"bundle {MINECRAFT_VERSIONS[0]}".encode(), (older / "server.jar").read_bytes())
            self.assertIn("white-list=false", (run / "server.properties").read_text())
            self.assertEqual(["agility-development.jar"], [path.name for path in (run / "agility/mods").iterdir()])
            self.assertIn("online-mode=false", (run / "server.properties").read_text())

    def test_wrong_mods_and_missing_eula_fail_before_starting(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            with self.home(directory):
                with self.assertRaisesRegex(DevServerError, "client mod"):
                    prepare(directory / "run", self.mod(directory, "client"), "java", accept_eula=True)
                with self.assertRaisesRegex(DevServerError, "client mappings"):
                    prepare(directory / "run", self.mod(directory, "*", "mappings=client\n"), "java", accept_eula=True)
                with self.assertRaisesRegex(DevServerError, "EULA"):
                    prepare(directory / "fresh", self.mod(directory), "java")
                with self.assertRaisesRegex(DevServerError, "supports servers"):
                    prepare(directory / "run", self.mod(directory), "java", accept_eula=True, minecraft="1.20.1")
                with self.assertRaisesRegex(DevServerError, "debug-port"):
                    prepare(directory / "run", self.mod(directory), "java", accept_eula=True, debug=True, debug_port=80)


if __name__ == "__main__":
    unittest.main()
