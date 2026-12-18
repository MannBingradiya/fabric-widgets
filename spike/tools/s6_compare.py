"""Spike S6: compare the native cloth bake with the prototype.

export  : inject a script into a copy of the prototype HTML that draws the 9 cells
          (Ivory, Charcoal, Indigo x run, top, blanket; Light; 312x152 CSS px) on a white page,
          then screenshot it with headless Chrome at 2x.
compare : crop the 9 prototype cells, load the native PNGs pulled from the phone
          (<preset>_<style>.png, 624x304), and write a side-by-side sheet plus the mean absolute
          difference per cell (0-255, inside the rounded rectangle only).

Usage:
  python spike/tools/s6_compare.py export  --chrome <chrome.exe> --out <dir>
  python spike/tools/s6_compare.py compare --native <dir> --prototype <dir>/prototype.png --out <dir>
Requires Pillow (compare only). Debug tooling for the throwaway :spike module.
"""
import argparse
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PROTOTYPE = ROOT / "docs/knowledge/Prototype/Fabric Studio – Linen & Denim Widgets.html"
PRESETS = [("ivory", "linen"), ("char", "linen"), ("indigo", "denim")]
STYLES = [("run", "run"), ("top", "top"), ("blanket", "blanket")]
CELL_W, CELL_H, PAD, SCALE = 312, 152, 40, 2
PAGE_W = PAD + len(STYLES) * (CELL_W + PAD)
PAGE_H = PAD + len(PRESETS) * (CELL_H + PAD)

EXPORT_SCRIPT = """
<script>
P.ap = 'light';
document.querySelector('.app').style.display = 'none';
for (const el of document.querySelectorAll('#ov, #toast')) el.style.display = 'none';
document.body.style.background = '#ffffff';
const S6 = __CELLS__;
S6.forEach(([key, mat, style, x, y]) => {
  const w = {id: 's6_' + key + '_' + style, n: 0, cat: 'clk', fabc: {p: key, stitch: style}};
  const d = document.createElement('div');
  d.innerHTML = `<div class="w" style="${fabStyle(w, 1, mat)}position:absolute;left:${x}px;top:${y}px;width:__W__px;height:__H__px;">${stitchSVG(__W__, __H__, 20, style)}</div>`;
  document.body.appendChild(d.firstChild);
});
</script>
"""


def cell_origin(row, col):
    """Top-left of a cell in CSS px."""
    return PAD + col * (CELL_W + PAD), PAD + row * (CELL_H + PAD)


def cells():
    """(row, col, preset key, material, style) for every cell."""
    return [(r, c, key, mat, style) for r, (key, mat) in enumerate(PRESETS) for c, (style, _) in enumerate(STYLES)]


def export(chrome, out):
    out = out.resolve()
    out.mkdir(parents=True, exist_ok=True)
    spec =[[key, mat, style, *cell_origin(r, c)] for r, c, key, mat, style in cells()]
    script = (EXPORT_SCRIPT.replace("__CELLS__", repr(spec).replace("'", '"'))
              .replace("__W__", str(CELL_W)).replace("__H__", str(CELL_H)))
    html = PROTOTYPE.read_text(encoding="utf-8").replace("</body>", script + "</body>", 1)
    page = out / "prototype_export.html"
    page.write_text(html, encoding="utf-8")
    shot = out / "prototype.png"
    cmd = [chrome, "--headless=new", "--disable-gpu", "--hide-scrollbars", f"--force-device-scale-factor={SCALE}",
           f"--window-size={PAGE_W},{PAGE_H}", "--virtual-time-budget=8000", f"--screenshot={shot}", page.as_uri()]
    print("running:", " ".join(cmd[:2]), "...")
    subprocess.run(cmd, check=True, capture_output=True, timeout=120)
    print("prototype screenshot:", shot)
    return shot


def masked_mae(a, b, mask):
    """Mean absolute RGB difference (0-255) over pixels where mask > 0."""
    from PIL import ImageChops, ImageStat
    diff = ImageChops.difference(a.convert("RGB"), b.convert("RGB"))
    stat = ImageStat.Stat(diff, mask)
    return sum(stat.mean) / 3


def compare(native_dir, prototype_png, out):
    from PIL import Image, ImageChops, ImageDraw
    out.mkdir(parents=True, exist_ok=True)
    proto = Image.open(prototype_png).convert("RGB")
    cw, ch = CELL_W * SCALE, CELL_H * SCALE
    sheet = Image.new("RGB", (3 * cw + 40, len(cells()) * (ch + 24) + 10), "white")
    draw = ImageDraw.Draw(sheet)
    rows = []
    for i, (r, c, key, _, style) in enumerate(cells()):
        x, y = cell_origin(r, c)
        p_cell = proto.crop((x * SCALE, y * SCALE, x * SCALE + cw, y * SCALE + ch))
        native = Image.open(native_dir / f"{key}_{style}.png").convert("RGBA").resize((cw, ch))
        mask = native.getchannel("A").point(lambda a: 255 if a == 255 else 0)
        n_rgb = Image.new("RGB", (cw, ch), "white")
        n_rgb.paste(native, mask=native.getchannel("A"))
        mae = masked_mae(p_cell, n_rgb, mask)
        rows.append((f"{key}_{style}", mae))
        heat = ImageChops.difference(p_cell, n_rgb).point(lambda v: min(255, v * 4))
        top = i * (ch + 24) + 20
        draw.text((10, top - 16), f"{key} / {style}: prototype | native | diff x4   MAE {mae:.1f}", fill="black")
        for j, img in enumerate((p_cell, n_rgb, heat)):
            sheet.paste(img, (10 + j * (cw + 10), top))
    sheet_path = out / "s6_compare.jpg"
    sheet.save(sheet_path, quality=85)
    for name, mae in rows:
        print(f"{name:16s} MAE {mae:5.1f}")
    print(f"{'mean':16s} MAE {sum(m for _, m in rows) / len(rows):5.1f}")
    print("sheet:", sheet_path)
    return rows


def main(argv=None):
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)
    e = sub.add_parser("export")
    e.add_argument("--chrome", required=True)
    e.add_argument("--out", type=Path, required=True)
    c = sub.add_parser("compare")
    c.add_argument("--native", type=Path, required=True)
    c.add_argument("--prototype", type=Path, required=True)
    c.add_argument("--out", type=Path, required=True)
    args = ap.parse_args(argv)
    if args.cmd == "export":
        export(args.chrome, args.out)
    else:
        compare(args.native, args.prototype, args.out)
    return 0


if __name__ == "__main__":
    sys.exit(main())
