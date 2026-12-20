"""Tests for the tile pipeline. Needs Pillow and numpy, so CI (no imaging libraries) does not run
them; run locally: python -m unittest discover -s scripts/tiles -v
The committed tiles themselves are checked in CI by core-fabric AssetTileSourceTest."""
import os
import sys
import unittest

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import build_tiles as bt  # noqa: E402


class BuildTilesTest(unittest.TestCase):
    def test_thread_period_finds_a_sine_period(self):
        x = np.arange(512)
        a = np.tile(np.sin(2 * np.pi * x / 16.0), (512, 1))
        self.assertAlmostEqual(bt.thread_period(a), 16.0, delta=0.3)

    def test_seamless_wraps_and_keeps_contrast(self):
        rng = np.random.default_rng(1)
        a = rng.normal(0.5, 0.1, (128 + 28, 128 + 28))
        out = bt.seamless(a, 28)
        self.assertEqual(out.shape, (128, 128))
        inner = np.abs(np.diff(out, axis=1)).mean()
        edge = np.abs(out[:, 0] - out[:, -1]).mean()
        self.assertLess(edge / inner, 1.3)
        self.assertAlmostEqual(out[:, :28].std() / out[:, 60:].std(), 1.0, delta=0.15)

    def test_gaussian_wrap_keeps_mean_and_smooths(self):
        rng = np.random.default_rng(2)
        a = rng.normal(0.0, 1.0, (64, 64))
        b = bt.gaussian_wrap(a, 4.0)
        self.assertAlmostEqual(a.mean(), b.mean(), places=9)
        self.assertLess(b.std(), a.std() / 3)

    def test_normalise_hits_mean_and_std(self):
        rng = np.random.default_rng(3)
        a = bt.normalise(rng.normal(3.0, 2.0, (256, 256)), 0.15)
        self.assertAlmostEqual(a.mean(), 0.5, delta=0.005)
        self.assertAlmostEqual(a.std(), 0.15, delta=0.005)
        self.assertGreaterEqual(a.min(), 0.0)
        self.assertLessEqual(a.max(), 1.0)

    def test_procedural_maps_wrap_exactly_and_are_seeded(self):
        f = bt.fold(7)
        self.assertEqual(f.shape, (1024, 1024))
        np.testing.assert_allclose(f, bt.fold(7))
        inner = np.abs(np.diff(f, axis=0)).mean()
        self.assertLess(np.abs(f[0] - f[-1]).mean() / inner, 1.5)
        w = bt.warp(11)
        self.assertEqual(w.shape, (512, 1024))
        inner = np.abs(np.diff(w, axis=1)).mean()
        self.assertLess(np.abs(w[:, 0] - w[:, -1]).mean() / inner, 2.0)

    def test_manifest_pins_every_photo_source(self):
        import json

        with open(bt.MANIFEST, encoding="utf-8") as f:
            m = json.load(f)
        for name, src in m["sources"].items():
            self.assertRegex(src["sha256"], r"^[0-9a-f]{64}$", name)
            self.assertIn("CC0", src["licence"], name)
            self.assertTrue(src["page"].startswith("https://"), name)
        for tile in m["tiles"]:
            self.assertTrue(tile.get("procedural") or tile.get("source") in m["sources"], tile)


if __name__ == "__main__":
    unittest.main()
