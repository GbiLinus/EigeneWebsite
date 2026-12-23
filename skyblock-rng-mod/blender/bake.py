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
    "phoenix_far": ["phoenix_far"],
    "phoenix_rise": ["phoenix_rise"],
    "phoenix_hover": ["phoenix_hover"],
    "casino": ["ball", "peg", "bulb", "coin", "lever", "slots"],
    "plinko": ["board"],
    "anime": ["cloud_far", "cloud_near", "moon", "blast", "slash", "aura"],
    "cinema": ["moon_real", "nebula", "sea"],
    "smoke": ["smoke", "mist"],
    "revenant": ["blade"],
    "scatha": ["bullet"],
    "tiki": ["tower", "tower_fire"],
    "voidfire": ["voidfire"],
}
# Sheets of paint: red is how light falls on it, green its gloss. The game's shader adds the colour.
WET = {"paint", "slosh"}
# Sheets kept as JPEG with a grey picture of what they cover: a third of the size, and nobody sees it in motion.
PHOTOS = {"dragon", "voidfire", "phoenix", "phoenix_far", "phoenix_rise", "phoenix_hover", "anime", "fire", "cinema", "smoke", "scatha", "revenant", "plinko", "tiki"}
SCRIPTS = ["light", "paint", "fire", "dragon", "creatures", "casino", "anime", "cinema", "guillotine", "graveyard", "bullet", "cavern", "tiki", "bayou"]


def shots():
    """The painted sets, by film and camera."""
    import bayou
    import cavern
    import graveyard
    return {"revenant": graveyard.SHOTS, "scatha": cavern.SHOTS, "tiki": bayou.SHOTS}


if __name__ == "__main__":
    wanted = [a for a in sys.argv[1:] if not a.startswith("--")] or SCRIPTS
    for script in wanted:
        importlib.import_module(script).bake("--quick" in sys.argv)
    import pack
    pack.pack(SHEETS, WET, shots(), PHOTOS)
