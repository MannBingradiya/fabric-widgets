"""Verify JaCoCo unit-test coverage for every Gradle module against config/coverage.properties.

Fails when a module that has Kotlin/Java sources has no report or an empty one, or when the
combined line/branch coverage of measured classes is under the minimum. Modules with no sources,
or whose classes are all excluded, are skipped and logged. Read-only: never changes source.
Usage: python scripts/coverage_verify.py   (after the coverage report tasks ran)
       python scripts/coverage_verify.py --print-tasks   (report tasks for modules with sources;
       AGP fails that task when a module has no tests, which enforces POLICY_FILES.md §11)
"""
import fnmatch
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REPORT = Path("build/reports/coverage/test/debug/report.xml")


def load_config():
    cfg = {}
    for raw in (ROOT / "config/coverage.properties").read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if line and not line.startswith("#") and "=" in line:
            key, value = line.split("=", 1)
            cfg[key.strip()] = value.strip()
    return cfg


def modules():
    settings = (ROOT / "settings.gradle.kts").read_text(encoding="utf-8")
    return re.findall(r'include\("?:([\w-]+)"?\)', settings)


def excluded_modules(cfg):
    return {m.strip() for m in cfg.get("exclude.modules", "").split(",") if m.strip()}


def has_sources(module):
    src = ROOT / module / "src/main"
    return any(src.rglob("*.kt")) or any(src.rglob("*.java"))


def main():
    cfg = load_config()
    skipped = excluded_modules(cfg)
    if "--print-tasks" in sys.argv:
        print(" ".join(
            f":{m}:createDebugUnitTestCoverageReport"
            for m in modules() if m not in skipped and has_sources(m)
        ))
        return 0
    patterns = [p for key in ("exclude.generated", "exclude.ui") for p in cfg[key].split(",") if p]
    line_min, branch_min = float(cfg["line.minimum"]), float(cfg["branch.minimum"])
    totals = {"LINE": [0, 0], "BRANCH": [0, 0]}  # missed, covered
    errors = []

    for module in modules():
        if module in skipped:
            print(f"[skip] :{module} excluded by exclude.modules")
            continue
        if not has_sources(module):
            print(f"[skip] :{module} has no sources")
            continue
        report = ROOT / module / REPORT
        if not report.is_file() or report.stat().st_size == 0:
            errors.append(f":{module} has sources but no coverage report at {report.relative_to(ROOT)}")
            continue
        measured = 0
        for cls in ET.parse(report).getroot().iter("class"):
            name = cls.get("name", "")
            if any(fnmatch.fnmatchcase(name, p) for p in patterns):
                continue
            for counter in cls.findall("counter"):
                kind = counter.get("type")
                if kind in totals:
                    totals[kind][0] += int(counter.get("missed"))
                    totals[kind][1] += int(counter.get("covered"))
                    if kind == "LINE":
                        measured += int(counter.get("missed")) + int(counter.get("covered"))
        print(f"[ok]   :{module} report read, {measured} measured lines after exclusions")

    for kind, minimum in (("LINE", line_min), ("BRANCH", branch_min)):
        missed, covered = totals[kind]
        total = missed + covered
        if total == 0:
            print(f"{kind}: nothing measured for {kind} after exclusions (nothing to verify)")
            continue
        pct = 100.0 * covered / total
        print(f"{kind}: {pct:.1f}% ({covered}/{total}), minimum {minimum:.0f}%")
        if pct < minimum:
            errors.append(f"{kind} coverage {pct:.1f}% is under the minimum {minimum:.0f}%")

    for error in errors:
        print(f"ERROR: {error}")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
