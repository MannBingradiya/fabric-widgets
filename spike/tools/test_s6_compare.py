"""Tests for spike/tools/s6_compare.py. Run: python -m unittest discover -s spike/tools (needs Pillow)."""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import s6_compare  # noqa: E402


class S6CompareTest(unittest.TestCase):
    def test_nine_cells_in_three_rows(self):
        cells = s6_compare.cells()
        self.assertEqual(9, len(cells))
        self.assertEqual((0, 0, "ivory", "linen", "run"), cells[0])
        self.assertEqual((2, 2, "indigo", "denim", "blanket"), cells[-1])

    def test_cell_origin_spacing(self):
        self.assertEqual((40, 40), s6_compare.cell_origin(0, 0))
        self.assertEqual((40 + 2 * 352, 40 + 192), s6_compare.cell_origin(1, 2))

    def test_page_fits_all_cells(self):
        x, y = s6_compare.cell_origin(2, 2)
        self.assertLessEqual(x + s6_compare.CELL_W, s6_compare.PAGE_W)
        self.assertLessEqual(y + s6_compare.CELL_H, s6_compare.PAGE_H)

    def test_masked_mae_counts_only_masked_pixels(self):
        from PIL import Image
        a = Image.new("RGB", (2, 1), (0, 0, 0))
        b = Image.new("RGB", (2, 1), (0, 0, 0))
        b.putpixel((0, 0), (30, 30, 30))
        b.putpixel((1, 0), (255, 255, 255))
        mask = Image.new("L", (2, 1), 0)
        mask.putpixel((0, 0), 255)
        self.assertAlmostEqual(30.0, s6_compare.masked_mae(a, b, mask))


if __name__ == "__main__":
    unittest.main()
