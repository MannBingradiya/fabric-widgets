"""Docs-sync warning: a PR changes code but no project docs. Informs only, never fails a PR.

Reads changed file paths (one per line) on stdin. Prints the PR comment text when code changed but
neither docs/features/ nor docs/project_status.md did. Prints nothing otherwise. Always exits 0.
Usage: git diff --name-only BASE...HEAD | python scripts/docs_sync.py
"""
import re
import sys

# The workflow finds its own comment by this first line.
MARKER = "<!-- docs-sync -->"

# App sources and resources, Gradle build files, CI scripts and workflows. Test-only changes do not count.
CODE = re.compile(
    r"^(?:[^/]+/src/(?!test|androidTest)"
    r"|(?:[^/]+/)?[^/]+\.gradle\.kts$"
    r"|gradle/"
    r"|scripts/(?!test_)"
    r"|\.github/workflows/)"
)
DOCS = re.compile(r"^docs/(?:features/.|project_status\.md$)")

WARNING = f"""{MARKER}
**Docs check (a warning only, it does not block this PR)**

This PR changes code but not `docs/features/` or `docs/project_status.md`.
- If behaviour, workflows or progress changed, update the matching doc in this PR.
- If not, ignore this comment. It is removed once one of those docs changes."""


def needs_warning(paths):
    return any(CODE.match(p) for p in paths) and not any(DOCS.match(p) for p in paths)


def main():
    if needs_warning([line.strip() for line in sys.stdin if line.strip()]):
        print(WARNING)
    return 0


if __name__ == "__main__":
    sys.exit(main())
