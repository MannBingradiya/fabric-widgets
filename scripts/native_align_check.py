"""Check that 64-bit native libraries support 16 KB memory pages (R1a, #166; Play requirement).

Usage: python scripts/native_align_check.py app/build/outputs/apk/release/app-release-unsigned.apk
       python scripts/native_align_check.py app/build/outputs/bundle/release/app-release.aab

Google Play requires apps that ship native code to run on devices with 16 KB memory pages. For
every 64-bit library (arm64-v8a, x86_64) in the APK or AAB this checks:
- each ELF LOAD segment is aligned to at least 16 KB;
- in an APK, a library stored uncompressed starts on a 16 KB boundary in the zip.
32-bit libraries are listed but not checked (16 KB pages exist only on 64-bit devices).
Exit 1 when a 64-bit library fails, or when the file is not a zip.
"""

from __future__ import annotations

import struct
import sys
import zipfile

PAGE_16K = 16384
CHECKED_ABIS = ("arm64-v8a", "x86_64")
PT_LOAD = 1
ELF_MAGIC = b"\x7fELF"
ELFCLASS64 = 2


def load_alignments(elf: bytes) -> list[int]:
    """The p_align of every LOAD segment of a 64-bit little-endian ELF file."""
    if elf[:4] != ELF_MAGIC or elf[4] != ELFCLASS64:
        raise ValueError("not a 64-bit ELF file")
    phoff = struct.unpack_from("<Q", elf, 0x20)[0]
    phentsize, phnum = struct.unpack_from("<HH", elf, 0x36)
    aligns = []
    for index in range(phnum):
        base = phoff + index * phentsize
        p_type = struct.unpack_from("<I", elf, base)[0]
        if p_type == PT_LOAD:
            aligns.append(struct.unpack_from("<Q", elf, base + 0x30)[0])
    return aligns


def data_offset(archive: zipfile.ZipFile, info: zipfile.ZipInfo) -> int:
    """Where the entry's data starts in the zip (after its local header)."""
    fp = archive.fp
    assert fp is not None
    fp.seek(info.header_offset)
    header = fp.read(30)
    name_len, extra_len = struct.unpack_from("<HH", header, 26)
    return info.header_offset + 30 + name_len + extra_len


def check(path: str) -> tuple[list[str], list[str]]:
    """Returns (problems, notes) for the archive at [path]."""
    problems: list[str] = []
    notes: list[str] = []
    is_apk = path.lower().endswith(".apk")
    with zipfile.ZipFile(path) as archive:
        for info in archive.infolist():
            name = info.filename
            if not name.endswith(".so"):
                continue
            abi = next((a for a in CHECKED_ABIS if f"lib/{a}/" in name), None)
            if abi is None:
                notes.append(f"not checked (32-bit): {name}")
                continue
            aligns = load_alignments(archive.read(info))
            small = [a for a in aligns if a < PAGE_16K]
            if small:
                problems.append(f"{name}: LOAD segment aligned to {min(small)} bytes, need 16384")
            if is_apk and info.compress_type == zipfile.ZIP_STORED:
                offset = data_offset(archive, info)
                if offset % PAGE_16K:
                    problems.append(f"{name}: stored at zip offset {offset}, not a 16 KB boundary")
            if not small:
                notes.append(f"ok: {name}")
    return problems, notes


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        print(__doc__)
        return 2
    try:
        problems, notes = check(argv[1])
    except (OSError, zipfile.BadZipFile, ValueError) as error:
        print(f"error: {error}")
        return 1
    for note in notes:
        print(note)
    for problem in problems:
        print(f"FAIL {problem}")
    print(f"{len(problems)} problem(s)")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
