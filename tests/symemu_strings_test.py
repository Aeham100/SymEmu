"""The app's texts: every language has every text of res/values/strings.xml, with the same placeholders and in its own script, and
the three lists of languages (Look.kt, res/xml/locales.xml, res/values-*) agree. No SDK needed."""
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

MAIN = Path(__file__).resolve().parents[1] / "android-hosted/app/src/main"
RES = MAIN / "res"
KEPT = re.compile(r"%\d\$s|\\n|\.symphone|SymEmu|QEMU|arm64|qembian|emgfc|OpenVG|ROM(?![A-Za-z])|docs/\S+\.md|2004-12-31")
SCRIPT = {"ar": "\u0600-\u06ff", "fa": "\u0600-\u06ff", "ru": "\u0400-\u04ff", "uk": "\u0400-\u04ff", "hi": "\u0900-\u097f",
          "zh-Hans": "\u4e00-\u9fff", "zh-Hant": "\u4e00-\u9fff", "ja": "\u3040-\u30ff\u4e00-\u9fff", "ko": "\uac00-\ud7a3"}


def folder(tag):
    """the resource folder of a language tag: Android writes Indonesian "in", and values-pt is the Portuguese of Portugal"""
    special = {"en": "values", "id": "values-in", "pt-PT": "values-pt", "pt-BR": "values-pt-rBR"}
    return special.get(tag) or ("values-b+" + tag.replace("-", "+") if "-" in tag else "values-" + tag)


def texts(tag):
    return {s.get("name"): s.text or "" for s in ET.parse(RES / folder(tag) / "strings.xml").getroot()}


TAGS = [e.get("{http://schemas.android.com/apk/res/android}name") for e in ET.parse(RES / "xml/locales.xml").getroot()]
EN = texts("en")


class Strings(unittest.TestCase):
    def test_the_three_lists_agree(self):
        look = (MAIN / "java/com/symemu/android/Look.kt").read_text(encoding="utf-8")
        table = look.split("val LANGUAGES = linkedMapOf(")[1].split("\n\n")[0]
        self.assertEqual(TAGS, re.findall(r'"([A-Za-z-]+)" to "', table))
        self.assertEqual(20, len(set(TAGS)))
        self.assertEqual({folder(t) for t in TAGS}, {p.parent.name for p in RES.glob("values*/strings.xml")})

    def test_every_text_in_every_language(self):
        for tag in TAGS:
            t = texts(tag)
            with self.subTest(tag):
                self.assertEqual(list(EN), list(t))
                for k, v in t.items():
                    self.assertTrue(v.strip(), k)
                    self.assertEqual(sorted(KEPT.findall(EN[k])), sorted(KEPT.findall(v)), f"{k}: {v}")
                    self.assertNotRegex(v, r"(?<!\\)'|TODO|\?\?\?|\ufffd", k)

    def test_translated(self):
        """a sentence is not the English one, and is written in the language's own script"""
        for tag in TAGS[1:]:
            t = texts(tag)
            with self.subTest(tag):
                same = [k for k, v in t.items() if v == EN[k] and v.count(" ") >= 2]
                self.assertEqual([], same)
                if tag in SCRIPT:
                    self.assertEqual([], [k for k, v in t.items() if re.search("[a-z]{3}", KEPT.sub("", EN[k])) and not re.search(f"[{SCRIPT[tag]}]", v)])

    def test_used(self):
        """no text without a use, none missing, and none written into the code by its name only"""
        code = "\n".join(p.read_text(encoding="utf-8") for p in (MAIN / "java").rglob("*.kt")) + (MAIN / "AndroidManifest.xml").read_text()
        used = set(re.findall(r"R\.string\.(\w+)|@string/(\w+)", code))
        self.assertEqual(set(EN), {a or b for a, b in used})


if __name__ == "__main__":
    unittest.main()
