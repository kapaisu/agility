import unittest

from publish_release import notes, validate_release
from project import source_digest
from unittest.mock import patch
from release_target import release_tag, selected_target
from targets import target


class ReleaseTargetTest(unittest.TestCase):
    def test_each_supported_target_has_a_version_specific_tag(self):
        for minecraft in ("1.21.11", "26.3"):
            self.assertEqual(minecraft, selected_target(release_tag(minecraft)))
        for tag in ("v0.1.0", "v0.2.0-mc26.3", "v0.1.0-mc26.x", "v0.1.0-mc1.21.1", "v0.1.0-mc26.3\nextra"):
            with self.assertRaises(ValueError):
                selected_target(tag)

    def test_java_requirements_and_bridge_selection_are_explicit(self):
        self.assertEqual(21, target("1.21.11")["java"])
        self.assertEqual(25, target("26.3")["java"])
        self.assertEqual("minecraft26", target("26.3")["bridge"])

    def test_release_notes_name_the_exact_loader_and_do_not_claim_a_family(self):
        text = notes({"minecraft": "26.3", "java": 25})
        self.assertIn("agility-loader-0.1.0-mc26.3.jar", text)
        self.assertIn("Only Minecraft 26.3 is supported", text)
        self.assertNotIn("1.21.x", text)
        self.assertNotIn("\u2014", text)

    def test_publisher_rejects_the_wrong_target_or_changed_source(self):
        manifest = {"version": "0.1.0", "minecraft": "26.3", "java": 25,
                    "verification": {"sourceSha256": source_digest()}}
        with patch("publish_release.verify_release", return_value=manifest):
            self.assertEqual(manifest, validate_release("unused", "v0.1.0-mc26.3"))
            with self.assertRaisesRegex(ValueError, "selected tag"):
                validate_release("unused", "v0.1.0-mc1.21.11")
            manifest["verification"]["sourceSha256"] = "outdated"
            with self.assertRaisesRegex(ValueError, "source changed"):
                validate_release("unused", "v0.1.0-mc26.3")
