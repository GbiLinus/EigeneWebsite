"""Bakes the pictures of the mod's animations.

    python bake.py              bake everything and pack the sheets
    python bake.py light dye    only these scripts, then pack
    python bake.py --quick ...  small and grainy, to try things out
"""
import importlib
import sys

# Which film goes onto which sheet. A scene's own sheet is only read when the scene plays.
SHEETS = {
    "common": ["disc", "disc_big", "glow", "spark", "streak", "shadow", "rays"],
}
SCRIPTS = ["light"]

if __name__ == "__main__":
    wanted = [a for a in sys.argv[1:] if not a.startswith("--")] or SCRIPTS
    for script in wanted:
        importlib.import_module(script).bake("--quick" in sys.argv)
    import pack
    pack.pack(SHEETS)
