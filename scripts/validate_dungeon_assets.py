import json
import sys
from pathlib import Path

ASSETS_DIR = Path("app/src/main/assets/dungeons")
errors = []

files = sorted(ASSETS_DIR.glob("*.json"))
levels = []
all_item_ids = set()

for path in files:
    data = json.loads(path.read_text(encoding="utf-8"))
    levels.append((path.name, data))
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

    tile_map = {(t["x"], t["y"]): t for t in tiles}
    for t in tiles:
        if t["type"] == "TELEPORTER":
            dx, dy = t.get("teleportDestX"), t.get("teleportDestY")
            if dx is None or dy is None or (dx, dy) not in tile_map:
                errors.append(f"{path.name}: teleporter at ({t['x']},{t['y']}) has invalid destination")
            elif tile_map[(dx, dy)]["type"] in ("WALL", "MIRROR", "FOUNTAIN"):
                errors.append(f"{path.name}: teleporter at ({t['x']},{t['y']}) targets solid tile ({dx},{dy})")

    for fi in data.get("floorItems", []):
        all_item_ids.add(fi["item"]["id"])

# Cross-level checks: sequential indices, stairs connectivity, key availability
for idx, (fname, data) in enumerate(levels):
    if data.get("levelIndex") != idx:
        errors.append(f"{fname}: expected levelIndex {idx}, got {data.get('levelIndex')}")

    for act in data.get("actuators", []):
        req = act.get("requiredItemId")
        if req and req not in all_item_ids:
            errors.append(f"{fname}: keyhole {act['id']} requires missing item '{req}'")

    if idx + 1 < len(levels):
        next_fname, next_data = levels[idx + 1]
        has_down = any(t["type"] == "STAIRS_DOWN" for t in data["tiles"])
        has_up = any(t["type"] == "STAIRS_UP" for t in next_data["tiles"])
        if has_down and not has_up:
            errors.append(f"{fname} has STAIRS_DOWN but {next_fname} has no STAIRS_UP")

if errors:
    for e in errors:
        print("ERROR:", e)
    sys.exit(1)

print(f"Validated {len(files)} dungeon asset file(s) with 0 errors.")
