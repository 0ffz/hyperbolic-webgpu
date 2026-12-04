#!/usr/bin/env python3
"""Convert every PNG in this folder to WebP (next to the original).

Usage: python3 png_to_webp.py
Requires libwebp's `cwebp` command. Pillow can't be used because it doesn't expose
the near-lossless ("slight loss") setting.
"""

import subprocess
from pathlib import Path

# --- Settings -----------------------------------------------------------------

LOSSLESS = True        # Lossless mode: exact pixels (or nearly, see SLIGHT_LOSS). Good for diagrams/UI.

# Lossy mode (LOSSLESS = False)
QUALITY = 85            # 0-100, lower = smaller files and more visible artifacts.

# Lossless mode (LOSSLESS = True)
SLIGHT_LOSS = 100         # 0-100, 0 = exact pixels. Higher values round colours more to compress better.
EFFORT = 100            # 0-100, how hard to search for a smaller encoding. Never changes pixels.

METHOD = 6              # 0-6, encoder speed/size trade-off in both modes: higher = smaller, slower.
RECURSIVE = False       # Also convert PNGs in subfolders.
OVERWRITE = False       # Re-encode even if an up-to-date .webp already exists.
DELETE_ORIGINALS = False  # Remove each .png after it converts successfully.
CWEBP = "cwebp"         # Path to the cwebp executable.

# ------------------------------------------------------------------------------

FOLDER = Path(__file__).resolve().parent


def cwebp_args() -> list[str]:
    if not LOSSLESS:
        return ["-q", str(QUALITY)]
    # libwebp's own setting is "near_lossless", where 100 means off and 0 means most loss.
    # SLIGHT_LOSS is its inverse, matching how web tools like Squoosh show it.
    return ["-lossless", "-q", str(EFFORT), "-near_lossless", str(100 - SLIGHT_LOSS)]


def convert(png: Path) -> None:
    webp = png.with_suffix(".webp")
    if not OVERWRITE and webp.exists() and webp.stat().st_mtime >= png.stat().st_mtime:
        print(f"skip   {png.relative_to(FOLDER)} (up to date)")
        return

    cmd = [CWEBP, "-quiet", "-m", str(METHOD), *cwebp_args(), str(png), "-o", str(webp)]
    result = subprocess.run(cmd, capture_output=True, text=True)
    if result.returncode != 0:
        print(f"FAILED {png.relative_to(FOLDER)}: {result.stderr.strip()}")
        return

    before, after = png.stat().st_size, webp.stat().st_size
    print(f"wrote  {webp.relative_to(FOLDER)}  {before / 1024:.0f} KiB -> {after / 1024:.0f} KiB "
          f"({100 * after / before:.0f}%)")

    if DELETE_ORIGINALS:
        png.unlink()


def main() -> None:
    pattern = "**/*" if RECURSIVE else "*"
    pngs = sorted(p for p in FOLDER.glob(pattern) if p.is_file() and p.suffix.lower() == ".png")
    if not pngs:
        print("No PNGs found.")
    for png in pngs:
        convert(png)


if __name__ == "__main__":
    main()
