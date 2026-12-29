"""Verify emulator test ordering and diagnostics without requiring a device."""
import unittest
from unittest.mock import patch
from scripts import android_smoke as smoke


class RestartChecks(unittest.TestCase):
    def exercise(self, enabled, missing=None):
        events = []
        def find(label, **kwargs):
            events.append(label)
            if label == missing:
                raise TimeoutError(label)
        with patch.object(smoke, "tap", side_effect=events.append), \
             patch.object(smoke, "find", side_effect=find), \
             patch.object(smoke, "adb", side_effect=lambda *args: events.append(args[2])):
            smoke.restart_after_save(enabled)
        return events

    def test_waits_for_setting_then_checks_url_before_network(self):
        self.assertEqual(self.exercise(True), [
            "Browser menu", "Restore tabs · On", "force-stop", "start",
            "Show tabs, 1 open", "https://example.org", "Remove bookmark", "Example Domain"])

    def test_off_requires_start_page(self):
        self.assertEqual(self.exercise(False), [
            "Browser menu", "Restore tabs · Off", "force-stop", "start",
            "Show tabs, 1 open", "Search DuckDuckGo"])

    def test_restore_and_render_have_distinct_errors(self):
        with self.assertRaisesRegex(AssertionError, "saved origin"):
            self.exercise(True, "https://example.org")
        with self.assertRaisesRegex(AssertionError, "URL restored"):
            self.exercise(True, "Example Domain")
