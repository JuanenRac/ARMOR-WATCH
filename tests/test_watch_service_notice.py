# =============================================================================
# ARMOR-WATCH - tests/test_watch_service_notice.py
# Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
# GPL-3.0-or-later - see LICENSE
# =============================================================================
"""The events of the battery service mode: the id prefix, the strengths and the words of the notifications agree between the Kotlin code, the protocol notes and the eight languages."""
from __future__ import annotations

import json
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parent.parent
NOTICE = ROOT / "src" / "main" / "kotlin" / "armor" / "watch" / "ServiceNotice.kt"
RES = ROOT / "wear" / "src" / "main" / "res"
FOLDERS = ("values", "values-es", "values-de", "values-fr", "values-it", "values-ja", "values-zh", "values-pt-rPT")
KEYS = ("service_channel_soft", "service_channel_strong", "service_channel_strongest", "service_tag")


class ServiceNoticeAgrees(unittest.TestCase):
    def test_the_prefix_of_the_events_is_the_one_of_the_notes(self):
        source = NOTICE.read_text(encoding="utf-8")
        prefix = re.search(r'ID_PREFIX = "([^"]+)"', source).group(1)
        self.assertEqual(prefix, "svc-")
        self.assertIn(f"`{prefix}`", (ROOT / "docs" / "PROTOCOL.md").read_text(encoding="utf-8"))

    def test_the_apple_watch_core_agrees_with_the_kotlin_core(self):
        swift = (ROOT / "watchos" / "Sources" / "ArmorWatchCore" / "ServiceNotice.swift").read_text(encoding="utf-8")
        self.assertEqual(re.search(r'idPrefix = "([^"]+)"', swift).group(1), re.search(r'ID_PREFIX = "([^"]+)"', NOTICE.read_text(encoding="utf-8")).group(1))
        taps = {name: int(n) for name, n in re.findall(r"\.(soft|strong|strongest): (\d+)", swift)}
        self.assertEqual(set(taps), {"soft", "strong", "strongest"})
        self.assertLess(taps["soft"], taps["strong"])
        self.assertLess(taps["strong"], taps["strongest"])
        notifier = (ROOT / "watchos" / "App" / "ServiceNotifier.swift").read_text(encoding="utf-8")
        self.assertIn("content.sound = nil", notifier)   # the tap of the wrist, never a sound
        self.assertIn("ServiceNotifier.shared.apply", (ROOT / "watchos" / "App" / "ArmorWatchApp.swift").read_text(encoding="utf-8"))

    def test_an_id_with_the_prefix_still_fits_the_ids_of_the_contract(self):
        pattern = re.compile(r"^[A-Za-z0-9_-]{1,64}$")
        for sample in ("svc-q-c3c3c3c312345678", "svc-open-c3c3c3c312345678", "svc-cut-n41", "svc-err-" + "o" * 40):
            self.assertRegex(sample, pattern)
        # the make of the battery travels inside the text of the alert, which the watch shows as it is: the notes say so and the limit of the text still holds
        notes = (ROOT / "docs" / "PROTOCOL.md").read_text(encoding="utf-8")
        self.assertIn("`node/group (Make)`", notes)
        contract = json.loads((ROOT / "docs" / "watch_alert_contract.json").read_text(encoding="utf-8"))
        text = "Grupo solar-1/battery-1 (Turbo Energy): hay una serie nueva. Léela con el QR para darla de alta."
        self.assertLessEqual(len(text), contract["limits"]["textMax"])

    def test_the_vibration_grows_with_the_strength(self):
        source = NOTICE.read_text(encoding="utf-8")
        patterns = {name: [int(n) for n in re.findall(r"\d+", body)] for name, body in re.findall(r"NoticeStrength\.(\w+) to longArrayOf\(([^)]*)\)", source)}
        self.assertEqual(set(patterns), {"SOFT", "STRONG", "STRONGEST"})
        self.assertLess(sum(patterns["SOFT"]), sum(patterns["STRONG"]))
        self.assertLess(sum(patterns["STRONG"]), sum(patterns["STRONGEST"]))
        for pattern in patterns.values():
            self.assertEqual(pattern[0], 0)
            self.assertEqual(len(pattern) % 2, 0)

    def test_the_channels_and_the_tag_are_written_in_the_eight_languages(self):
        for folder in FOLDERS:
            names = {node.get("name"): (node.text or "").strip() for node in ET.parse(RES / folder / "strings.xml").getroot()}
            for key in KEYS:
                self.assertTrue(names.get(key), f"{folder} lacks {key}")
        english = {n.get("name"): n.text for n in ET.parse(RES / "values" / "strings.xml").getroot()}
        for folder in FOLDERS[1:]:
            words = {n.get("name"): n.text for n in ET.parse(RES / folder / "strings.xml").getroot()}
            for key in KEYS:
                self.assertNotEqual(words[key], english[key], f"{folder} has the English text for {key}")

    def test_the_manifest_asks_for_the_permission_to_notify(self):
        manifest = (ROOT / "wear" / "src" / "main" / "AndroidManifest.xml").read_text(encoding="utf-8")
        self.assertIn("android.permission.POST_NOTIFICATIONS", manifest)

    def test_the_service_of_the_data_layer_raises_only_through_the_notifier(self):
        holder = (ROOT / "wear" / "src" / "main" / "kotlin" / "es" / "electrohobby3d" / "armor" / "watch" / "DataLayer.kt").read_text(encoding="utf-8")
        self.assertIn("ServiceNotifier.apply(", holder)
        notifier = (ROOT / "wear" / "src" / "main" / "kotlin" / "es" / "electrohobby3d" / "armor" / "watch" / "ServiceNotifier.kt").read_text(encoding="utf-8")
        self.assertIn("setSound(null, null)", notifier)   # a vibration, never a sound


if __name__ == "__main__":
    unittest.main()
