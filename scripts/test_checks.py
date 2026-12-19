"""Regression cases for CI policy. Run with python -m unittest discover -s scripts."""
import unittest
from pathlib import Path
from unittest.mock import patch

from check_repository import REQUIRED, SENSITIVE, boundaries, check, links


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
