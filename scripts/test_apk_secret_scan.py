"""Tests for apk_secret_scan.py (T1b, #162). Standard library only."""

import io
import os
import sys
import tempfile
import unittest
import zipfile
from contextlib import redirect_stdout

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import apk_secret_scan as scan  # noqa: E402

FAKE_KEY = b"AIza" + b"A" * 35


def archive(entries: dict[str, bytes]) -> str:
    handle, path = tempfile.mkstemp(suffix=".apk")
    os.close(handle)
    with zipfile.ZipFile(path, "w") as out:
        for name, data in entries.items():
            out.writestr(name, data)
    return path


class ScanTest(unittest.TestCase):
    def run_main(self, path: str) -> tuple[int, str]:
        buffer = io.StringIO()
        with redirect_stdout(buffer):
            code = scan.main(["scan", path])
        return code, buffer.getvalue()

    def test_clean_archive_passes_and_ignores_namespaces(self):
        path = archive(
            {
                "AndroidManifest.xml": b"xmlns:android=\"http://schemas.android.com/apk/res\"",
                "classes.dex": b"https://api.met.no/weatherapi https://github.com/example",
            }
        )
        code, out = self.run_main(path)
        os.remove(path)
        self.assertEqual(0, code)
        self.assertIn("2 files scanned: 0 secrets, 0 warnings", out)

    def test_each_secret_pattern_fails_and_is_masked(self):
        samples = {
            "a.dex": FAKE_KEY,
            "b.pem": b"-----BEGIN PRIVATE KEY-----",
            "c.json": b'{"private_key_id": "x"}',
            "d.txt": b"AKIA" + b"B" * 16,
            "e.dex": b"MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAxyz",
        }
        path = archive(samples)
        code, out = self.run_main(path)
        os.remove(path)
        self.assertEqual(1, code)
        self.assertEqual(5, out.count("[fail]"))
        self.assertNotIn(FAKE_KEY.decode(), out)
        self.assertIn("AIza********", out)

    def test_plain_http_is_a_warning_only(self):
        path = archive({"classes.dex": b"http://example.com/feed http://www.w3.org/2000/svg"})
        code, out = self.run_main(path)
        os.remove(path)
        self.assertEqual(0, code)
        self.assertIn("[warn] plain HTTP URL in classes.dex: http://example.com/feed", out)
        self.assertNotIn("w3.org", out)

    def test_wrong_arguments_print_usage(self):
        buffer = io.StringIO()
        with redirect_stdout(buffer):
            self.assertEqual(2, scan.main(["scan"]))
        self.assertIn("Usage", buffer.getvalue())


if __name__ == "__main__":
    unittest.main()
