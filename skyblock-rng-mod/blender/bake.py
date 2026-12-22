"""Bakes the pictures of the mod's animations.

    python bake.py              bake everything and pack the sheets
    python bake.py light dye    only these scripts, then pack
    python bake.py --quick ...  small and grainy, to try things out
"""
import importlib
import sys

# Which film goes onto which sheet. A scene's own sheet is only read when the scene plays.
SHEETS = {
    "common": ["disc", "disc_big", "glow", "spark", "streak", "shadow", "rays", "confetti", "cone", "flask"],
    "paint": ["crown", "splat", "drop", "tear"],
    "slosh": ["slosh", "calm"],
    "fire": ["fireball", "puff", "flame"],
    "dragon": ["dragon", "dragon_rim"],
    "phoenix": ["phoenix", "wings"],
    "casino": ["ball", "peg", "bulb", "coin", "lever", "slots"],
    "cave": ["gem"],
    "anime": ["cloud_far", "cloud_near", "moon", "blast", "slash", "aura"],
    "cinema": ["smoke", "moon_real", "nebula", "sea"],
    "voidfire": ["voidfire"],
}
# Sheets of paint: red is how light falls on it, green its gloss. The game's shader adds the colour.
WET = {"paint", "slosh"}
SCRIPTS = ["light", "paint", "fire", "creatures", "casino", "anime", "cinema"]

if __name__ == "__main__":
    wanted = [a for a in sys.argv[1:] if not a.startswith("--")] or SCRIPTS
    for script in wanted:
        importlib.import_module(script).bake("--quick" in sys.argv)
    import pack
    pack.pack(SHEETS, WET)
