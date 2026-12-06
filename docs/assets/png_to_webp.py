#!/usr/bin/env python3
"""Convert every PNG in this folder to WebP (next to the original).

Each PNG is encoded both lossless and lossy, and the smaller result is kept.

Usage: python3 png_to_webp.py
Requires libwebp's `cwebp` command. Pillow can't be used because it doesn't expose
the near-lossless ("slight loss") setting.
"""

import subprocess
import tempfile
from pathlib import Path

# --- Settings -----------------------------------------------------------------

# Which encodings to try: "both" keeps the smaller of the two, "lossless" or "lossy" forces one.
MODE = "lossless"

# Lossy encoding
QUALITY = 90            # 0-100, lower = smaller files and more visible artifacts.

# Lossless encoding
SLIGHT_LOSS = 50       # 0-100, 0 = exact pixels. Higher values round colours more to compress better.
EFFORT = 100            # 0-100, how hard to search for a smaller encoding. Never changes pixels.

METHOD = 6              # 0-6, encoder speed/size trade-off in both modes: higher = smaller, slower.
RECURSIVE = True        # Also convert PNGs in subfolders.
OVERWRITE = False       # Re-encode even if an up-to-date .webp already exists.
DELETE_ORIGINALS = False  # Remove each .png after it converts successfully.
CWEBP = "cwebp"         # Path to the cwebp executable.

# ------------------------------------------------------------------------------

FOLDER = Path(__file__).resolve().parent

ENCODINGS = {
    "lossy": ["-q", str(QUALITY)],
    # libwebp's own setting is "near_lossless", where 100 means off and 0 means most loss.
    # SLIGHT_LOSS is its inverse, matching how web tools like Squoosh show it.
    "lossless": ["-lossless", "-q", str(EFFORT), "-near_lossless", str(100 - SLIGHT_LOSS)],
}


def kib(n: int) -> str:
    return f"{n / 1024:.0f} KiB"


def encode(png: Path, out: Path, args: list[str]) -> str | None:
    """Encode png to out. Returns an error message on failure."""
    cmd = [CWEBP, "-quiet", "-m", str(METHOD), *args, str(png), "-o", str(out)]
    result = subprocess.run(cmd, capture_output=True, text=True)
    if result.returncode != 0:
        return result.stderr.strip() or "cwebp failed"
    return None


def convert(png: Path) -> None:
    name = png.relative_to(FOLDER)
    webp = png.with_suffix(".webp")
    if not OVERWRITE and webp.exists() and webp.stat().st_mtime >= png.stat().st_mtime:
        print(f"skip   {name} (up to date)")
        return

    modes = list(ENCODINGS) if MODE == "both" else [MODE]
    sizes: dict[str, int] = {}
    with tempfile.TemporaryDirectory(dir=png.parent) as tmp:
        for mode in modes:
            out = Path(tmp) / f"{mode}.webp"
            error = encode(png, out, ENCODINGS[mode])
            if error:
                print(f"FAILED {name} ({mode}): {error}")
                continue
            sizes[mode] = out.stat().st_size

        if not sizes:
            return
        best = min(sizes, key=sizes.get)
        (Path(tmp) / f"{best}.webp").replace(webp)

    before = png.stat().st_size
    tried = ", ".join(f"{m} {kib(s)}" + (" *" if m == best else "") for m, s in sizes.items())
    print(f"wrote  {webp.relative_to(FOLDER)}  {kib(before)} -> {kib(sizes[best])} "
          f"({100 * sizes[best] / before:.0f}%, {best})  [{tried}]")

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
