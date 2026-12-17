"""Unit tests for scripts/docs_sync.py. Run: python -m unittest discover -s scripts"""
import contextlib
import io
import sys
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))
import docs_sync  # noqa: E402


class DocsSyncTest(unittest.TestCase):
    def test_each_kind_of_code_change_without_docs_warns(self):
        for path in (
            "app/src/main/java/com/widgets/widgetsapp/MainActivity.kt",
            "core-data/src/main/AndroidManifest.xml",
            "app/src/debug/res/values/strings.xml",
            "build.gradle.kts",
            "settings.gradle.kts",
            "widgets/build.gradle.kts",
            "gradle/libs.versions.toml",
            "scripts/coverage_verify.py",
            ".github/workflows/ci.yml",
        ):
            with self.subTest(path=path):
                self.assertTrue(docs_sync.needs_warning([path]))

    def test_code_change_with_either_doc_does_not_warn(self):
        for doc in ("docs/features/ci.md", "docs/project_status.md"):
            with self.subTest(doc=doc):
                self.assertFalse(docs_sync.needs_warning(["app/src/main/java/A.kt", doc]))

    def test_other_docs_do_not_silence_the_warning(self):
        for doc in ("docs/Architecture.md", "AGENTS.md", "docs/features_old.md", "docs/project_status.md.bak"):
            with self.subTest(doc=doc):
                self.assertTrue(docs_sync.needs_warning(["app/src/main/java/A.kt", doc]))

    def test_changes_without_code_do_not_warn(self):
        for path in (
            "README.md",
            "docs/Architecture.md",
            "app/src/test/java/ATest.kt",
            "app/src/androidTest/java/ATest.kt",
            "scripts/test_docs_sync.py",
            ".github/PULL_REQUEST_TEMPLATE.md",
        ):
            with self.subTest(path=path):
                self.assertFalse(docs_sync.needs_warning([path]))

    def test_empty_diff_does_not_warn(self):
        self.assertFalse(docs_sync.needs_warning([]))

    def run_main(self, stdin):
        out = io.StringIO()
        with mock.patch.object(sys, "stdin", io.StringIO(stdin)), contextlib.redirect_stdout(out):
            code = docs_sync.main()
        return code, out.getvalue()

    def test_main_prints_marked_comment_and_still_exits_zero(self):
        code, out = self.run_main("app/src/main/java/A.kt\r\n\n")
        self.assertEqual(0, code)
        self.assertTrue(out.startswith(docs_sync.MARKER))

    def test_main_prints_nothing_when_docs_changed(self):
        self.assertEqual((0, ""), self.run_main("app/src/main/java/A.kt\ndocs/features/ci.md\n"))


if __name__ == "__main__":
    unittest.main()
