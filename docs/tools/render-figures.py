#!/usr/bin/env python3
"""Render the pre-rendered figures listed in figures/render.typ to figures/svg/<name>.svg.

Only stale figures are redrawn: each render records the files it read (typst --deps), and a
figure is redrawn when one of them is newer than its SVG.

    python3 tools/render-figures.py               # stale figures only
    python3 tools/render-figures.py --all         # everything
    python3 tools/render-figures.py light-cone    # just these
"""
import argparse
import json
import os
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

DOCS = Path(__file__).resolve().parent.parent
REGISTRY = DOCS / "figures" / "render.typ"
OUT = DOCS / "figures" / "svg"
DEPS = OUT / ".deps"


def figure_names():
    out = subprocess.run(
        # An empty `fig` input puts the diagram modules in render mode without drawing anything.
        ["typst", "eval", "--root", str(DOCS), "--input", "fig=", "--in", str(REGISTRY),
         "--format", "json", "query(<figure-names>).first().value"],
        check=True, capture_output=True, text=True,
    ).stdout
    return json.loads(out)


def is_stale(name):
    svg = OUT / f"{name}.svg"
    deps = DEPS / f"{name}.json"
    if not svg.exists() or not deps.exists():
        return True
    built = svg.stat().st_mtime
    try:
        inputs = json.loads(deps.read_text())["inputs"]
    except (ValueError, KeyError):
        return True
    paths = [DOCS / p for p in inputs]  # project files are listed relative to the root
    return any(not p.exists() or p.stat().st_mtime > built for p in paths)


def render(name):
    result = subprocess.run(
        [
            "typst", "compile", "--root", str(DOCS), "--input", f"fig={name}",
            "--deps", str(DEPS / f"{name}.json"),
            str(REGISTRY), str(OUT / f"{name}.svg"),
        ],
        capture_output=True, text=True,
    )
    return name, result


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("names", nargs="*", help="figures to render (default: the stale ones)")
    ap.add_argument("--all", action="store_true", help="render every figure")
    args = ap.parse_args()

    known = figure_names()
    unknown = [n for n in args.names if n not in known]
    if unknown:
        sys.exit(f"unknown figure(s): {', '.join(unknown)}\nknown: {', '.join(known)}")
    todo = args.names or (known if args.all else [n for n in known if is_stale(n)])
    if not todo:
        print("All figures are up to date.")
        return

    DEPS.mkdir(parents=True, exist_ok=True)
    failed = False
    with ThreadPoolExecutor(max_workers=os.cpu_count()) as pool:
        for name, result in pool.map(render, todo):
            if result.returncode == 0:
                print(f"rendered figures/svg/{name}.svg")
            else:
                failed = True
                print(f"FAILED {name}:\n{result.stderr}", file=sys.stderr)
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
