"""Regenerates COINT Blocks textures and models (run from the repo root).

Actual work lives in the per-set generators:
  xmas_props.py  — gifts and wall wreath
  xmas_tree.py   — four-block Christmas tree (single block, tall model)
  xmas_decor.py  — solid New Year decor blocks (wraps, candy cane, knit, ...)
"""
import os
import runpy

HERE = os.path.dirname(os.path.abspath(__file__))
for module in ("xmas_props.py", "xmas_tree.py", "xmas_decor.py", "xmas_props3d.py"):
    runpy.run_path(os.path.join(HERE, module), run_name="__main__")
print("coint_blocks assets regenerated")
