import json
import sys
from pathlib import Path

ASSETS_DIR = Path("app/src/main/assets/dungeons")
errors = []

for path in sorted(ASSETS_DIR.glob("*.json")):
    data = json.loads(path.read_text(encoding="utf-8"))
    w, h = data["width"], data["height"]
    tiles = data["tiles"]
    coords = [(t["x"], t["y"]) for t in tiles]
    if len(coords) != len(set(coords)):
        errors.append(f"{path.name}: duplicate tile coordinates")
    if len(tiles) != w * h:
        errors.append(f"{path.name}: expected {w*h} tiles, got {len(tiles)}")
    act_ids = [a["id"] for a in data.get("actuators", [])]
    if len(act_ids) != len(set(act_ids)):
        errors.append(f"{path.name}: duplicate actuator IDs")
    mob_ids = [m["id"] for m in data.get("monsters", [])]
    if len(mob_ids) != len(set(mob_ids)):
        errors.append(f"{path.name}: duplicate monster IDs")

if errors:
    for e in errors:
        print("ERROR:", e)
    sys.exit(1)

print(f"Validated {len(list(ASSETS_DIR.glob('*.json')))} dungeon asset file(s) with 0 errors.")
