import json
import sys
from collections import deque
from pathlib import Path

ASSETS_DIR = Path("app/src/main/assets/dungeons")
DIR_OFFSETS = {"NORTH": (0, -1), "EAST": (1, 0), "SOUTH": (0, 1), "WEST": (-1, 0)}
SOLID_TYPES = {"WALL", "MIRROR", "FOUNTAIN"}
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
            elif tile_map[(dx, dy)]["type"] in SOLID_TYPES:
                errors.append(f"{path.name}: teleporter at ({t['x']},{t['y']}) targets solid tile ({dx},{dy})")

    for act in data.get("actuators", []):
        if act["trigger"] in ("WALL_SWITCH", "KEYHOLE") and act.get("wallFacing"):
            dx, dy = DIR_OFFSETS[act["wallFacing"]]
            sx, sy = act["x"] + dx, act["y"] + dy
            st = tile_map.get((sx, sy))
            if st is None or st["type"] in SOLID_TYPES or st["type"] == "DOOR":
                errors.append(
                    f"{path.name}: actuator {act['id']} at ({act['x']},{act['y']}) facing {act['wallFacing']} "
                    f"has non-walkable standing tile ({sx},{sy}) = {st['type'] if st else 'OOB'}"
                )

    for fi in data.get("floorItems", []):
        all_item_ids.add(fi["item"]["id"])


def bfs_floor(data, start_xy, carried_keys):
    tile_map = {(t["x"], t["y"]): dict(t) for t in data["tiles"]}
    actuators = data.get("actuators", [])
    floor_items = list(data.get("floorItems", []))
    keys = set(carried_keys)
    opened_doors = {
        (t["x"], t["y"]) for t in data["tiles"]
        if t["type"] == "DOOR" and t.get("doorState") == "OPEN"
    }
    closed_pits = {
        (t["x"], t["y"]) for t in data["tiles"]
        if t["type"] == "PIT" and not t.get("pitOpen", True)
    }

    def is_walkable(xy):
        t = tile_map.get(xy)
        if not t or t["type"] in SOLID_TYPES:
            return False
        if t["type"] == "DOOR":
            return xy in opened_doors
        if t["type"] == "PIT":
            return xy in closed_pits
        return True

    changed = True
    visited = set()
    while changed:
        changed = False
        visited = set()
        q = deque([start_xy])
        if is_walkable(start_xy):
            visited.add(start_xy)
        while q:
            x, y = q.popleft()
            t = tile_map[(x, y)]
            for fi in floor_items:
                if (fi["x"], fi["y"]) == (x, y) and fi["item"]["id"] not in keys:
                    keys.add(fi["item"]["id"])
                    changed = True
            for act in actuators:
                if act["trigger"] == "PARTY_STEP" and (act["x"], act["y"]) == (x, y):
                    target = (act["targetX"], act["targetY"])
                    if act["action"] in ("OPEN_DOOR", "TOGGLE_DOOR") and target not in opened_doors:
                        opened_doors.add(target)
                        changed = True
                if act["trigger"] in ("WALL_SWITCH", "KEYHOLE"):
                    req = act.get("requiredItemId")
                    if req and req not in keys:
                        continue
                    facing = act.get("wallFacing")
                    if facing:
                        dx, dy = DIR_OFFSETS[facing]
                        can_reach = (act["x"] + dx, act["y"] + dy) == (x, y)
                    else:
                        can_reach = abs(act["x"] - x) + abs(act["y"] - y) == 1
                    if can_reach:
                        target = (act["targetX"], act["targetY"])
                        if act["action"] in ("OPEN_DOOR", "TOGGLE_DOOR") and target not in opened_doors:
                            opened_doors.add(target)
                            changed = True
                        elif act["action"] == "TOGGLE_PIT" and target not in closed_pits:
                            closed_pits.add(target)
                            changed = True
            if t["type"] == "TELEPORTER":
                dest = (t["teleportDestX"], t["teleportDestY"])
                if is_walkable(dest) and dest not in visited:
                    visited.add(dest)
                    q.append(dest)
                continue
            for dx, dy in DIR_OFFSETS.values():
                nxt = (x + dx, y + dy)
                if nxt not in visited and is_walkable(nxt):
                    visited.add(nxt)
                    q.append(nxt)
    return visited, keys, opened_doors, closed_pits


# Cross-level checks: sequential indices, stairs connectivity, key availability, and BFS reachability
carried_keys = set()
for idx, (fname, data) in enumerate(levels):
    if data.get("levelIndex") != idx:
        errors.append(f"{fname}: expected levelIndex {idx}, got {data.get('levelIndex')}")

    for act in data.get("actuators", []):
        req = act.get("requiredItemId")
        if req and req not in all_item_ids:
            errors.append(f"{fname}: keyhole {act['id']} requires missing item '{req}'")

    if idx == 0:
        entry = (1, 1)
    else:
        up_tiles = [(t["x"], t["y"]) for t in data["tiles"] if t["type"] == "STAIRS_UP"]
        if not up_tiles:
            errors.append(f"{fname}: missing STAIRS_UP entry tile")
            continue
        entry = up_tiles[0]

    visited, carried_keys, _, _ = bfs_floor(data, entry, carried_keys)

    if idx + 1 < len(levels):
        next_fname, next_data = levels[idx + 1]
        down_tiles = [(t["x"], t["y"]) for t in data["tiles"] if t["type"] == "STAIRS_DOWN"]
        has_up = any(t["type"] == "STAIRS_UP" for t in next_data["tiles"])
        if down_tiles and not has_up:
            errors.append(f"{fname} has STAIRS_DOWN but {next_fname} has no STAIRS_UP")
        if down_tiles and down_tiles[0] not in visited:
            errors.append(f"{fname}: soft-lock detected — STAIRS_DOWN {down_tiles[0]} is unreachable from {entry}")
    else:
        crown_tiles = [(fi["x"], fi["y"]) for fi in data.get("floorItems", []) if fi["item"]["id"] == "relic_echo_crown"]
        if not crown_tiles or crown_tiles[0] not in visited:
            errors.append(f"{fname}: soft-lock detected — relic_echo_crown is unreachable from {entry}")

    # Verify teleporters do not create one-way traps away from STAIRS_UP on floors 2..N
    if idx > 0:
        for t in data["tiles"]:
            if t["type"] == "TELEPORTER":
                dest = (t["teleportDestX"], t["teleportDestY"])
                ret_visited, _, _, _ = bfs_floor(data, dest, carried_keys)
                if entry not in ret_visited:
                    errors.append(f"{fname}: one-way trap — teleporter destination {dest} cannot return to STAIRS_UP {entry}")

if errors:
    for e in errors:
        print("ERROR:", e)
    sys.exit(1)

print(f"Validated {len(files)} dungeon asset file(s) with 0 errors (schema + standing tiles + 5-floor BFS reachability).")
