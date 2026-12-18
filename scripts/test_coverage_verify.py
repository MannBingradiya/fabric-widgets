"""Unit tests for scripts/coverage_verify.py. Run: python -m unittest discover -s scripts"""
import contextlib
import io
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))
import coverage_verify  # noqa: E402

CONFIG = """line.minimum=80
branch.minimum=70
newcode.minimum=90
exclude.generated=*Hilt_*
exclude.ui=*/ui/*
"""


def report_xml(classes):
    body = "".join(
        f'<class name="{name}"><counter type="LINE" missed="{lm}" covered="{lc}"/>'
        f'<counter type="BRANCH" missed="{bm}" covered="{bc}"/></class>'
        for name, lm, lc, bm, bc in classes
    )
    return f'<report name="t"><package name="p">{body}</package></report>'


class CoverageVerifyTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        (self.root / "config").mkdir()
        (self.root / "config/coverage.properties").write_text(CONFIG, encoding="utf-8")
        (self.root / "settings.gradle.kts").write_text(
            'include(":app")\ninclude(":empty")\n', encoding="utf-8"
        )
        (self.root / "app/src/main/java").mkdir(parents=True)
        (self.root / "app/src/main/java/A.kt").write_text("class A", encoding="utf-8")
        (self.root / "empty/src/main").mkdir(parents=True)
        patcher = mock.patch.object(coverage_verify, "ROOT", self.root)
        patcher.start()
        self.addCleanup(patcher.stop)
        self.addCleanup(self.tmp.cleanup)

    def write_report(self, classes):
        path = self.root / "app" / coverage_verify.REPORT
        path.parent.mkdir(parents=True)
        path.write_text(report_xml(classes), encoding="utf-8")

    def run_main(self, *args):
        out = io.StringIO()
        with mock.patch.object(sys, "argv", ["coverage_verify.py", *args]), contextlib.redirect_stdout(out):
            code = coverage_verify.main()
        return code, out.getvalue()

    def test_module_with_sources_and_no_report_fails(self):
        code, out = self.run_main()
        self.assertEqual(1, code)
        self.assertIn(":app has sources but no coverage report", out)

    def test_module_without_sources_is_skipped(self):
        self.write_report([("com/x/Logic", 0, 10, 0, 4)])
        code, out = self.run_main()
        self.assertEqual(0, code)
        self.assertIn("[skip] :empty has no sources", out)

    def test_coverage_at_or_above_minimum_passes(self):
        self.write_report([("com/x/Logic", 2, 8, 3, 7)])  # 80% line, 70% branch
        code, _ = self.run_main()
        self.assertEqual(0, code)

    def test_line_coverage_under_minimum_fails(self):
        self.write_report([("com/x/Logic", 5, 5, 0, 4)])
        code, out = self.run_main()
        self.assertEqual(1, code)
        self.assertIn("LINE coverage 50.0% is under the minimum 80%", out)

    def test_branch_coverage_under_minimum_fails(self):
        self.write_report([("com/x/Logic", 0, 10, 5, 5)])
        code, out = self.run_main()
        self.assertEqual(1, code)
        self.assertIn("BRANCH coverage 50.0% is under the minimum 70%", out)

    def test_excluded_classes_are_not_counted(self):
        self.write_report([
            ("com/x/Logic", 0, 10, 0, 2),
            ("com/x/Hilt_Main", 100, 0, 10, 0),
            ("com/x/ui/Screen", 100, 0, 10, 0),
        ])
        code, out = self.run_main()
        self.assertEqual(0, code)
        self.assertIn("LINE: 100.0% (10/10)", out)

    def test_print_tasks_lists_only_modules_with_sources(self):
        code, out = self.run_main("--print-tasks")
        self.assertEqual(0, code)
        self.assertEqual(":app:createDebugUnitTestCoverageReport", out.strip())

    def add_excluded_spike_module(self):
        (self.root / "config/coverage.properties").write_text(
            CONFIG + "exclude.modules=spike\n", encoding="utf-8"
        )
        (self.root / "settings.gradle.kts").write_text(
            'include(":app")\ninclude(":empty")\ninclude(":spike")\n', encoding="utf-8"
        )
        (self.root / "spike/src/main/java").mkdir(parents=True)
        (self.root / "spike/src/main/java/S.kt").write_text("class S", encoding="utf-8")

    def test_excluded_module_with_sources_and_no_report_is_skipped(self):
        self.add_excluded_spike_module()
        self.write_report([("com/x/Logic", 0, 10, 0, 4)])
        code, out = self.run_main()
        self.assertEqual(0, code)
        self.assertIn("[skip] :spike excluded by exclude.modules", out)

    def test_print_tasks_leaves_out_excluded_module(self):
        self.add_excluded_spike_module()
        code, out = self.run_main("--print-tasks")
        self.assertEqual(0, code)
        self.assertEqual(":app:createDebugUnitTestCoverageReport", out.strip())


if __name__ == "__main__":
    unittest.main()
