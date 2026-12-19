"""Regression cases for CI policy. Run with python -m unittest discover -s scripts."""
import io
import tempfile
import zipfile
import unittest
from pathlib import Path
from unittest.mock import patch

from check_apk import BRIDGE, verify
from check_kotlin import parse_report
from check_repository import REQUIRED, SENSITIVE, boundaries, check, links


class ApkTests(unittest.TestCase):
    def test_artifact_checks(self):
        header = b"\x7fELF\x02\x01" + bytes(10) + b"\x03\x00\xb7\x00"
        files = {"AndroidManifest.xml": b"xml", "classes.dex": b"dex", BRIDGE: header}

        def validate(entries):
            data = io.BytesIO()
            with zipfile.ZipFile(data, "w") as archive:
                for name, value in entries.items():
                    archive.writestr(name, value)
            with zipfile.ZipFile(data) as archive:
                verify(archive)

        validate(files)
        for invalid in ({BRIDGE: b"bad"}, {"classes.dex": b""},
                        {"lib/x86/foo.so": header}, {"assets/test.session.json": b"{}"}):
            with self.subTest(paths=list(invalid)), self.assertRaises(ValueError):
                validate(files | invalid)


class KotlinTests(unittest.TestCase):
    def test_eof_and_duplicate_diagnostics(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "Example.kt").write_text("fun example() {}\n")
            report = root / "report.xml"
            error = '<error line="2" source="detekt.Wrapping" message="wrap" />'

            def read(count):
                report.write_text('<checkstyle><file name="Example.kt">' +
                                  error * count + '</file></checkstyle>')
                return parse_report(root, report)[0]

            base = read(1)
            self.assertEqual((read(2) - base).total(), 1)
            self.assertEqual((read(1) - base).total(), 0)
            self.assertEqual((read(0) - base).total(), 0)


class RepositoryTests(unittest.TestCase):
    def test_missing_guide(self):
        self.assertIn("Missing required document agent_docs/ui.md", list(check(set())))

    def test_empty_guide(self):
        with patch.object(Path, "read_text", return_value=" "):
            self.assertIn("Empty document AGENTS.md", list(check({"AGENTS.md"})))

    def test_relative_paths(self):
        path = Path("agent_docs/index.md")
        known = REQUIRED | {"agent_docs"}
        content = "[a](../README.md) [b](ui.md) [c](https://example.com)"
        self.assertEqual(list(links(path, content, known)), [])
        for raw in ("unknown.md", "../readme.md", "../../README.md", "ui.md#missing"):
            with self.subTest(raw=raw):
                self.assertTrue(list(links(path, f"[a]({raw})", known)))

    def test_private_paths(self):
        for name in (".env", "app/.env.prod", "user.session.json", "release.JKS",
                     "cache.db", "app/local.properties", "build/sign.p12"):
            self.assertRegex(name, SENSITIVE)
        self.assertNotRegex("app/src/main/Session.kt", SENSITIVE)

    def test_reverse_dependencies(self):
        path = "app/src/main/java/dev/maxgram/app/core/rust/MaxRepository.kt"
        legacy = "import dev.maxgram.app.feature.chat.ChatScrollMemory"
        self.assertFalse(list(boundaries(path, legacy)))
        self.assertTrue(list(boundaries(path.replace("Max", "Other"), legacy)))
        for target in ("dev.maxgram.app.feature.chat.NewType as Alias",
                       "dev.maxgram.app.ui.*", "androidx.compose.runtime.Composable"):
            self.assertTrue(list(boundaries(path, f"import {target}")))

    def test_bridge_ownership(self):
        prefix = "import dev.maxgram.app.core.rust.uniffi."
        for target in ("MaxAndroidBridge", "createBridge", "*"):
            self.assertTrue(list(boundaries("ui/Screen.kt", prefix + target)))
            self.assertFalse(list(boundaries("core/rust/Repo.kt", prefix + target)))
        self.assertFalse(list(boundaries("ui/Screen.kt", prefix + "MessageDto")))
