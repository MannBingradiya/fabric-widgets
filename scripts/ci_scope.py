"""CI scope: decide whether a PR needs the heavy CI jobs (Quality, Build and test).

Reads changed file paths (one per line) on stdin and the event from environment variables:
EVENT (github.event_name), DRAFT ("true" for a draft PR), HEAD_REF, BASE_REF.
Prints "heavy=true" or "heavy=false" on the first line, then the reason. Always exits 0.
Usage: git diff --name-only BASE...HEAD | python scripts/ci_scope.py >> "$GITHUB_OUTPUT"
"""
import os
import re
import sys

# Paths that never change the build. Workflows, scripts, Gradle files and sources are not here.
DOCS_ONLY = re.compile(
    r"^(?:docs/"
    r"|\.claude/"
    r"|\.agents/"
    r"|\.github/ISSUE_TEMPLATE/"
    r"|\.github/pull_request_template\.md$"
    r"|(?:.*/)?[^/]+\.md$)"
)


def decide(paths, event, draft, head_ref, base_ref):
    """Return (heavy, reason)."""
    if event != "pull_request":
        return True, f"event '{event}': always run"
    if draft:
        return False, "draft PR: heavy jobs run once it is marked ready for review"
    if head_ref == "dev" and base_ref == "prod":
        return False, "dev -> prod promotion: the same code passed CI in main -> dev"
    if not paths:
        return True, "no changed paths found: run to be safe"
    if all(DOCS_ONLY.match(p) for p in paths):
        return False, "docs-only change"
    return True, "code, build or CI files changed"


def main():
    paths = [line.strip() for line in sys.stdin if line.strip()]
    heavy, reason = decide(
        paths,
        os.environ.get("EVENT", ""),
        os.environ.get("DRAFT", "").lower() == "true",
        os.environ.get("HEAD_REF", ""),
        os.environ.get("BASE_REF", ""),
    )
    print(f"heavy={'true' if heavy else 'false'}")
    print(f"reason={reason}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
