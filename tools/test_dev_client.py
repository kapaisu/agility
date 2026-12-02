from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

from dev_client import prepare_plan
from tools.game_runtime import Installation, LaunchError, LaunchPlan, read_mod


class DevelopmentClientTest(unittest.TestCase):
    def mod(self, directory, version='1.0.0', namespace='official'):
        file = directory / f'mod-{version}.jar'
        with zipfile.ZipFile(file,'w') as archive:
            archive.writestr('agility.mod.properties', f'id=dev_mod\nversion={version}\napi=1\nnamespace={namespace}\nminecraft=1.21.11\nenvironment=client\nentrypoint=example.Mod\n')
        return file

    def prepare(self, installation, progress):
        installation.initialize()
        return {}

    def plan(self, installation, settings, manifest):
        return LaunchPlan(settings.java, ['example.Main'], installation.game)

    def test_run_and_debug_use_separate_instance_and_one_managed_mod_across_versions(self):
        with tempfile.TemporaryDirectory(prefix='agility dev ') as temporary:
            directory=Path(temporary)
            first=self.mod(directory)
            with patch.object(Installation,'prepare',lambda installation, progress: self.prepare(installation, progress)), patch.object(Installation,'plan',lambda installation, settings, manifest: self.plan(installation, settings, manifest)):
                installation, normal = prepare_plan(directory/'run',first,'java')
                _, debug = prepare_plan(directory/'run',self.mod(directory,'2.0.0'),'java',True,5007,False)
            self.assertEqual([], [value for value in normal.arguments if value.startswith('-agentlib:jdwp')])
            self.assertIn('-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5007',debug.arguments)
            mods=list(installation.mods.glob('*.jar'))
            self.assertEqual(1,len(mods))
            self.assertEqual('2.0.0',read_mod(mods[0])['version'])
            self.assertTrue(str(debug.game_dir).startswith(str(directory/'run')))

    def test_unmapped_mod_running_instance_and_invalid_debug_port_fail_before_preparation(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory=Path(temporary)
            bad=self.mod(directory,namespace='named')
            with patch.object(Installation,'prepare') as prepare:
                with self.assertRaisesRegex(LaunchError,'unmapped development JAR'):
                    prepare_plan(directory/'run',bad,'java')
                prepare.assert_not_called()
            good=self.mod(directory)
            with patch.object(Installation,'prepare') as prepare, patch.object(Installation,'running_pid',return_value=100):
                with self.assertRaisesRegex(LaunchError,'already running'):
                    prepare_plan(directory/'run',good,'java')
                prepare.assert_not_called()
            with self.assertRaisesRegex(LaunchError,'debug-port'):
                prepare_plan(directory/'run',good,'java',True,100)
