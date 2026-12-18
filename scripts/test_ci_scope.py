"""Unit tests for scripts/ci_scope.py. Run: python -m unittest discover -s scripts"""
import contextlib
import io
import sys
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))
import ci_scope  # noqa: E402

CODE = ["app/src/main/java/com/widgets/widgetsapp/MainActivity.kt"]
DOCS = ["docs/features/ci.md"]


def heavy(paths, event="pull_request", draft=False, head="feature/1-x", base="main"):
    return ci_scope.decide(paths, event, draft, head, base)[0]


class CiScopeTest(unittest.TestCase):
    def test_manual_run_is_always_heavy(self):
        self.assertTrue(heavy(DOCS, event="workflow_dispatch"))

    def test_draft_pr_skips_even_with_code(self):
        self.assertFalse(heavy(CODE, draft=True))

    def test_dev_to_prod_promotion_skips(self):
        self.assertFalse(heavy(CODE, head="dev", base="prod"))

    def test_other_promotions_and_hotfixes_are_heavy(self):
        for head, base in (("main", "dev"), ("hotfix/9-crash", "prod"), ("hotfix/9-crash", "dev")):
            with self.subTest(head=head, base=base):
                self.assertTrue(heavy(CODE, head=head, base=base))

    def test_empty_diff_is_heavy(self):
        self.assertTrue(heavy([]))

    def test_each_docs_only_path_skips(self):
        for path in (
            "docs/features/ci.md",
            "docs/project_status.md",
            "AGENTS.md",
            "CONTRIBUTING.md",
            "core-data/README.md",
            ".claude/commands/commit.md",
            ".claude/settings.json",
            ".agents/skills/feature-ci/SKILL.md",
            ".github/ISSUE_TEMPLATE/feature.yml",
            ".github/pull_request_template.md",
        ):
            with self.subTest(path=path):
                self.assertFalse(heavy([path]))

    def test_each_build_relevant_path_is_heavy(self):
        for path in (
            CODE[0],
            "app/src/test/java/com/widgets/widgetsapp/ExampleUnitTest.kt",
            "build.gradle.kts",
            "gradle/libs.versions.toml",
            "gradle.properties",
            "scripts/coverage_verify.py",
            ".github/workflows/ci.yml",
            "config/coverage.properties",
            ".editorconfig",
        ):
            with self.subTest(path=path):
                self.assertTrue(heavy([path]))

    def test_docs_mixed_with_code_is_heavy(self):
        self.assertTrue(heavy(DOCS + CODE))

    def test_main_prints_output_lines_and_exits_zero(self):
        env = {"EVENT": "pull_request", "DRAFT": "false", "HEAD_REF": "docs/5-x", "BASE_REF": "main"}
        out = io.StringIO()
        with mock.patch.dict("os.environ", env, clear=True), \
                mock.patch("sys.stdin", io.StringIO("docs/a.md\n\n")), \
                contextlib.redirect_stdout(out):
            self.assertEqual(ci_scope.main(), 0)
        lines = out.getvalue().splitlines()
        self.assertEqual(lines[0], "heavy=false")
        self.assertEqual(lines[1], "reason=docs-only change")

    def test_main_reads_draft_flag(self):
        env = {"EVENT": "pull_request", "DRAFT": "true", "HEAD_REF": "feature/1-x", "BASE_REF": "main"}
        out = io.StringIO()
        with mock.patch.dict("os.environ", env, clear=True), \
                mock.patch("sys.stdin", io.StringIO(CODE[0] + "\n")), \
                contextlib.redirect_stdout(out):
            ci_scope.main()
        self.assertTrue(out.getvalue().startswith("heavy=false"))


if __name__ == "__main__":
    unittest.main()
