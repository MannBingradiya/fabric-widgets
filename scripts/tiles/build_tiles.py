"""Fabric texture tile pipeline (02 §7, 01 §7): CC0 photos and procedural maps to engine tiles.

Run from the repo root (needs Pillow and numpy):
    python scripts/tiles/build_tiles.py            # download (pinned SHA-256), process, write
    python scripts/tiles/build_tiles.py --check    # rebuild in memory, compare with the committed files

Sources are listed in scripts/tiles/manifest.json with URL, SHA-256, page, authors and licence.
Originals are cached in build/tile-sources/ (not committed). Output: 8-bit grayscale lossless
WebP in core-fabric/src/main/assets/tiles/. Steps for a photo, in the 02 §7 order:
  1. centre crop sized so the measured thread period becomes about 14 px at 1024;
  2. resample to 1024 + 28 px; 3. 28 px seamless edge blend, cropped to 1024;
  4. subtract a 26 px Gaussian blur (circular, so the tile stays seamless);
  5. normalise to mean 0.5 and the target standard deviation ("amplitude").
Fold and warp maps are generated (own work) from integer-frequency noise, so they wrap exactly.
"""
import argparse
import hashlib
import json
import os
import sys
import urllib.request

import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
MANIFEST = os.path.join(os.path.dirname(__file__), "manifest.json")
CACHE = os.path.join(ROOT, "build", "tile-sources")
OUT = os.path.join(ROOT, "core-fabric", "src", "main", "assets", "tiles")

SIZE = 1024
THREAD_PX = 14.0
BLEND_PX = 28
BLUR_PX = 26.0
MEASURE_PX = 2048


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def fetch(name, source):
    """Download a source once into the cache and verify its pinned SHA-256."""
    os.makedirs(CACHE, exist_ok=True)
    path = os.path.join(CACHE, name + os.path.splitext(source["url"])[1])
    if not os.path.exists(path):
        print(f"download {name}")
        req = urllib.request.Request(source["url"], headers={"User-Agent": "fabric-tiles/1"})
        with urllib.request.urlopen(req) as r, open(path, "wb") as f:
            f.write(r.read())
    digest = sha256(path)
    if digest != source["sha256"]:
        raise SystemExit(f"{name}: SHA-256 {digest} does not match the manifest")
    return path


def gray(img):
    """Rec. 709 luma as float in 0..1."""
    a = np.asarray(img.convert("RGB"), dtype=np.float64) / 255.0
    return a @ np.array([0.2126, 0.7152, 0.0722])


def thread_period(a):
    """Dominant weave period in px: the strongest FFT peak away from the low frequencies."""
    n = min(a.shape)
    a = a[:n, :n] - a[:n, :n].mean()
    window = np.outer(np.hanning(n), np.hanning(n))
    mag = np.abs(np.fft.fftshift(np.fft.fft2(a * window)))
    c = n // 2
    y, x = np.indices(mag.shape)
    r = np.hypot(x - c, y - c)
    mag[(r < n / 64) | (r > n / 2.5)] = 0
    py, px = np.unravel_index(np.argmax(mag), mag.shape)
    return n / np.hypot(px - c, py - c)


def seamless(a, blend):
    """a is (size + blend) square; fold the extra band onto the start so the tile wraps.

    The cross-fade is variance-preserving (weights divided by sqrt(w0^2 + w1^2)), so the blend
    zone keeps the texture's contrast instead of showing a flatter band.
    """
    size = a.shape[0] - blend
    mean = a.mean()
    a = a - mean
    t = np.linspace(0.0, 1.0, blend, endpoint=False)
    w0, w1 = 1 - t, t
    norm = np.sqrt(w0**2 + w1**2)
    out = a.copy()
    out[:, :blend] = (a[:, size:] * w0 + a[:, :blend] * w1) / norm
    out = out[:, :size]
    rows = out.copy()
    rows[:blend, :] = (out[size:, :] * w0[:, None] + out[:blend, :] * w1[:, None]) / norm[:, None]
    return rows[:size, :] + mean


def gaussian_wrap(a, sigma):
    """Circular Gaussian blur via FFT (keeps a seamless tile seamless)."""
    fy = np.fft.fftfreq(a.shape[0])[:, None]
    fx = np.fft.fftfreq(a.shape[1])[None, :]
    kernel = np.exp(-2 * (np.pi * sigma) ** 2 * (fx**2 + fy**2))
    return np.real(np.fft.ifft2(np.fft.fft2(a) * kernel))


def normalise(a, std):
    a = a - a.mean()
    return np.clip(0.5 + a * (std / a.std()), 0.0, 1.0)


def from_photo(path, period=None):
    """[period] (px in the source) overrides the measurement when the FFT locks onto fibre noise."""
    img = Image.open(path)
    w, h = img.size
    m = min(MEASURE_PX, w, h)
    probe = gray(img.crop(((w - m) // 2, (h - m) // 2, (w + m) // 2, (h + m) // 2)))
    measured = thread_period(probe)
    if period is not None:
        print(f"  measured {measured:.2f} px, manifest period {period:.2f} px used")
    period = period or measured
    crop = int(round((SIZE + BLEND_PX) * period / THREAD_PX))
    crop = min(crop, w, h)
    box = ((w - crop) // 2, (h - crop) // 2, (w + crop) // 2, (h + crop) // 2)
    full = SIZE + BLEND_PX
    a = gray(img.crop(box).resize((full, full), Image.Resampling.LANCZOS))
    a = seamless(a, BLEND_PX)
    a = a - gaussian_wrap(a, BLUR_PX)
    print(f"  period {period:.2f} px, crop {crop} px -> {period * full / crop:.1f} px per thread")
    return a


def periodic_noise(rng, shape, kmax, count, falloff):
    """Sum of sinusoids with integer wave numbers: wraps exactly on both axes."""
    h, w = shape
    y, x = np.mgrid[0:h, 0:w]
    a = np.zeros(shape)
    for _ in range(count):
        kx = int(rng.integers(-kmax, kmax + 1))
        ky = int(rng.integers(-kmax, kmax + 1))
        if kx == 0 and ky == 0:
            continue
        amp = (kx * kx + ky * ky) ** (-falloff / 2)
        a += amp * np.cos(2 * np.pi * (kx * x / w + ky * y / h) + rng.uniform(0, 2 * np.pi))
    return a


def directional_noise(rng, angle, count):
    """Integer-frequency waves whose direction stays near [angle]: long parallel folds."""
    y, x = np.mgrid[0:SIZE, 0:SIZE]
    a = np.zeros((SIZE, SIZE))
    for _ in range(count):
        theta = angle + rng.normal(0, 0.35)
        k = rng.uniform(2, 7)
        kx, ky = int(round(k * np.cos(theta))), int(round(k * np.sin(theta)))
        if kx == 0 and ky == 0:
            continue
        a += (kx * kx + ky * ky) ** -0.5 * np.cos(2 * np.pi * (kx * x + ky * y) / SIZE + rng.uniform(0, 2 * np.pi))
    return a


def fold(seed):
    """Soft fold lighting: broad swells plus long, mostly diagonal ridges, then blurred."""
    rng = np.random.default_rng(seed)
    swell = periodic_noise(rng, (SIZE, SIZE), 2, 16, 1.0)
    ridges = directional_noise(rng, np.pi / 4, 10) + 0.6 * directional_noise(rng, -np.pi / 5, 8)
    ridges = 1 - np.abs(ridges / np.abs(ridges).max())
    a = 0.6 * swell / np.abs(swell).max() + ridges**3
    return gaussian_wrap(a, 14.0)


def warp(seed):
    """Vertical warp streaks (2:1 tile): banded across x, slow change down y, fine grain."""
    rng = np.random.default_rng(seed)
    h, w = SIZE // 2, SIZE
    x = np.arange(w)
    bands = np.zeros(w)
    for k in range(1, 120):
        bands += rng.normal() / k**0.6 * np.cos(2 * np.pi * k * x / w + rng.uniform(0, 2 * np.pi))
    slow = periodic_noise(rng, (h, w), 3, 12, 1.0)
    grain = periodic_noise(rng, (h, w), 90, 60, 0.2)
    a = bands[None, :] * (1 + 0.25 * slow / np.abs(slow).max())
    return a / a.std() + 0.15 * grain / grain.std()


def build(tile, manifest):
    kind = tile.get("procedural")
    if kind == "fold":
        a = fold(tile["seed"])
    elif kind == "warp":
        a = warp(tile["seed"])
    else:
        source = manifest["sources"][tile["source"]]
        a = from_photo(fetch(tile["source"], source), tile.get("period_px"))
    return Image.fromarray(np.round(normalise(a, tile["std"]) * 255).astype(np.uint8), "L")


def encode(img):
    from io import BytesIO

    buf = BytesIO()
    img.save(buf, "WEBP", lossless=True, quality=100, method=6, exact=True)
    return buf.getvalue()


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--check", action="store_true", help="compare with committed tiles, write nothing")
    args = p.parse_args(argv)
    with open(MANIFEST, encoding="utf-8") as f:
        manifest = json.load(f)
    os.makedirs(OUT, exist_ok=True)
    differs = []
    for tile in manifest["tiles"]:
        print(tile["out"])
        data = encode(build(tile, manifest))
        target = os.path.join(OUT, tile["out"])
        if args.check:
            old = Image.open(target).convert("L") if os.path.exists(target) else None
            new = Image.open(__import__("io").BytesIO(data)).convert("L")
            if old is None or np.any(np.asarray(old) != np.asarray(new)):
                differs.append(tile["out"])
        else:
            with open(target, "wb") as f:
                f.write(data)
            print(f"  wrote {os.path.relpath(target, ROOT)} ({len(data)} bytes)")
    if differs:
        print("differs:", ", ".join(differs))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
