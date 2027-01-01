"""Tests for native_align_check.py (R1a, #166)."""

from __future__ import annotations

import os
import struct
import tempfile
import unittest
import zipfile

import native_align_check as check


def elf(align: int, segments: int = 2) -> bytes:
    """A minimal 64-bit little-endian ELF header with [segments] LOAD entries of [align]."""
    header = bytearray(64)
    header[0:4] = b"\x7fELF"
    header[4] = 2  # 64-bit
    header[5] = 1  # little-endian
    struct.pack_into("<Q", header, 0x20, 64)  # e_phoff
    struct.pack_into("<HH", header, 0x36, 56, segments)  # e_phentsize, e_phnum
    table = bytearray()
    for _ in range(segments):
        entry = bytearray(56)
        struct.pack_into("<I", entry, 0, 1)  # PT_LOAD
        struct.pack_into("<Q", entry, 0x30, align)
        table += entry
    return bytes(header + table)


class NativeAlignCheckTest(unittest.TestCase):
    def setUp(self) -> None:
        self.dir = tempfile.TemporaryDirectory()

    def tearDown(self) -> None:
        self.dir.cleanup()

    def archive(self, name: str, entries: dict[str, bytes], stored: bool = False) -> str:
        path = os.path.join(self.dir.name, name)
        method = zipfile.ZIP_STORED if stored else zipfile.ZIP_DEFLATED
        with zipfile.ZipFile(path, "w", method) as archive:
            for entry, data in entries.items():
                archive.writestr(entry, data)
        return path

    def test_reads_load_alignments(self) -> None:
        self.assertEqual([16384, 16384], check.load_alignments(elf(16384)))

    def test_rejects_non_elf(self) -> None:
        with self.assertRaises(ValueError):
            check.load_alignments(b"not elf at all")

    def test_aligned_libraries_pass(self) -> None:
        path = self.archive("ok.aab", {"base/lib/arm64-v8a/liba.so": elf(16384)})
        problems, notes = check.check(path)
        self.assertEqual([], problems)
        self.assertIn("ok: base/lib/arm64-v8a/liba.so", notes)

    def test_4k_library_fails(self) -> None:
        path = self.archive("bad.apk", {"lib/x86_64/libb.so": elf(4096)})
        problems, _ = check.check(path)
        self.assertEqual(1, len(problems))
        self.assertIn("aligned to 4096", problems[0])

    def test_32_bit_libraries_are_not_checked(self) -> None:
        path = self.archive("old.apk", {"lib/armeabi-v7a/libc.so": b"anything"})
        problems, notes = check.check(path)
        self.assertEqual([], problems)
        self.assertTrue(notes[0].startswith("not checked"))

    def test_stored_library_off_a_16k_boundary_fails_in_an_apk(self) -> None:
        path = self.archive("stored.apk", {"lib/arm64-v8a/libd.so": elf(16384)}, stored=True)
        problems, _ = check.check(path)
        self.assertEqual(1, len(problems))
        self.assertIn("not a 16 KB boundary", problems[0])

    def test_main_exit_codes(self) -> None:
        good = self.archive("good.aab", {"base/lib/arm64-v8a/liba.so": elf(65536)})
        bad = self.archive("bad.aab", {"base/lib/arm64-v8a/liba.so": elf(4096)})
        self.assertEqual(0, check.main(["x", good]))
        self.assertEqual(1, check.main(["x", bad]))
        self.assertEqual(1, check.main(["x", os.path.join(self.dir.name, "missing.apk")]))
        self.assertEqual(2, check.main(["x"]))


if __name__ == "__main__":
    unittest.main()
