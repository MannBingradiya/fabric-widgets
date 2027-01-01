"""Scan a built APK or AAB for secrets before it is shared (T1b, #162; PLAN_03 security).

Usage: python scripts/apk_secret_scan.py app/build/outputs/apk/release/app-release-unsigned.apk

Fails (exit 1) on key or credential patterns in any file inside the archive: Google API keys,
private key blocks, service-account JSON, AWS access keys, Play Billing public keys put in the
code. Plain-HTTP URLs are listed as warnings (the app calls HTTPS only); XML namespace URLs are
ignored. The MET Norway contact in the User-Agent is meant to ship and is not a secret.

Only the pattern name, the file inside the archive and a short masked sample are printed, never
the full match.
"""

from __future__ import annotations

import re
import sys
import zipfile

SECRET_PATTERNS: dict[str, re.Pattern[bytes]] = {
    "Google API key": re.compile(rb"AIza[0-9A-Za-z_\-]{35}"),
    "private key block": re.compile(rb"-----BEGIN (?:RSA |EC |DSA |OPENSSH )?PRIVATE KEY-----"),
    "service-account JSON": re.compile(rb"\"private_key_id\"\s*:"),
    "AWS access key": re.compile(rb"AKIA[0-9A-Z]{16}"),
    "Play licence key": re.compile(rb"MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA"),
}

HTTP_URL = re.compile(rb"http://[A-Za-z0-9.\-]+[^\s\"'<>\x00]*")

# Namespace and schema identifiers are never fetched.
NAMESPACE_HOSTS = (
    b"http://schemas.android.com",
    b"http://www.w3.org",
    b"http://ns.adobe.com",
    b"http://purl.org",
    b"http://xml.org",
    b"http://java.sun.com",
    b"http://xmlpull.org",
    b"http://www.apache.org/licenses",
    b"http://localhost",
)


def mask(sample: bytes) -> str:
    """First 4 characters, then stars: enough to find it, not enough to use it."""
    text = sample.decode("ascii", "replace")
    return text[:4] + "*" * max(0, min(len(text), 12) - 4)


def scan_bytes(name: str, data: bytes) -> tuple[list[str], list[str]]:
    """Return (secrets, warnings) found in one archive entry."""
    secrets = [
        f"{label} in {name}: {mask(match.group(0))}"
        for label, pattern in SECRET_PATTERNS.items()
        for match in pattern.finditer(data)
    ]
    urls = sorted(
        {
            match.group(0).decode("ascii", "replace")
            for match in HTTP_URL.finditer(data)
            if not match.group(0).startswith(NAMESPACE_HOSTS)
        }
    )
    warnings = [f"plain HTTP URL in {name}: {url}" for url in urls]
    return secrets, warnings


def scan_archive(path: str) -> tuple[list[str], list[str], int]:
    """Scan every entry of the APK or AAB at [path]; returns (secrets, warnings, entries)."""
    secrets: list[str] = []
    warnings: list[str] = []
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        for name in names:
            found, warned = scan_bytes(name, archive.read(name))
            secrets += found
            warnings += warned
    return secrets, warnings, len(names)


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        print(__doc__.strip().splitlines()[2])
        return 2
    secrets, warnings, entries = scan_archive(argv[1])
    for line in warnings:
        print("[warn] " + line)
    for line in secrets:
        print("[fail] " + line)
    print(f"{entries} files scanned: {len(secrets)} secrets, {len(warnings)} warnings")
    return 1 if secrets else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
