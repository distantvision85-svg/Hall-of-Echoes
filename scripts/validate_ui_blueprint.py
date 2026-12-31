import json
import re
import sys
from pathlib import Path

SCHEMA_PATH = Path("schemas/ui-blueprint.schema.json")
BLUEPRINT_PATH = Path("app/src/main/assets/blueprints/hall_of_echoes_blueprint.json")
UI_DIR = Path("app/src/main/java/com/hallofechoes/game/ui")
HEX_RE = re.compile(r"^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")

errors = []


def parse_rgb(hex_color: str):
    h = hex_color.lstrip("#")
    if len(h) == 8:
        h = h[2:]  # strip alpha
    return tuple(int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4))


def rel_luminance(hex_color: str) -> float:
    def lin(c):
        return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    r, g, b = parse_rgb(hex_color)
    return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)


def contrast_ratio(fg: str, bg: str) -> float:
    l1, l2 = rel_luminance(fg), rel_luminance(bg)
    hi, lo = max(l1, l2), min(l1, l2)
    return (hi + 0.05) / (lo + 0.05)


schema = json.loads(SCHEMA_PATH.read_text(encoding="utf-8"))
bp = json.loads(BLUEPRINT_PATH.read_text(encoding="utf-8"))

# Required top-level fields
for key in schema["required"]:
    if key not in bp:
        errors.append(f"Blueprint missing required key '{key}'")

# Token validation
tokens = bp.get("tokens", {})
for req_tok in schema["properties"]["tokens"]["required"]:
    val = tokens.get(req_tok)
    if not val or not HEX_RE.match(val):
        errors.append(f"Token '{req_tok}' missing or invalid hex: {val}")

# WCAG contrast validation (>= 4.5:1 primary text, >= 3.0:1 accents & muted text)
surfaces = ["shellBg", "surfaceBg", "elevatedSurfaceBg", "modalCard"]
for surf in surfaces:
    if surf in tokens and "textPrimary" in tokens:
        cr = contrast_ratio(tokens["textPrimary"], tokens[surf])
        if cr < 4.5:
            errors.append(f"WCAG fail: textPrimary vs {surf} contrast {cr:.2f}:1 < 4.5:1")
    for accent in ("accentPrimary", "accentSecondary", "textMuted", "danger", "manaAccent"):
        if surf in tokens and accent in tokens:
            cr = contrast_ratio(tokens[accent], tokens[surf])
            if cr < 3.0:
                errors.append(f"WCAG fail: {accent} vs {surf} contrast {cr:.2f}:1 < 3.0:1")

# Layout & animation budget validation
layout = bp.get("layout", {})
if layout.get("minTouchTargetDp", 0) < 48:
    errors.append("layout.minTouchTargetDp must be >= 48")
if layout.get("minControlGapDp", 0) < 6:
    errors.append("layout.minControlGapDp must be >= 6")
if layout.get("maxControlsPerRow", 99) > 5:
    errors.append("layout.maxControlsPerRow must be <= 5")
if layout.get("maxParticles", 999) > 32:
    errors.append("layout.maxParticles must be <= 32")
vhf = layout.get("viewportHeightFraction", 0.0)
if not (0.30 <= vhf <= 0.42):
    errors.append(f"layout.viewportHeightFraction {vhf} out of [0.30, 0.42]")

# Biomes validation
biomes = bp.get("biomes", [])
if len(biomes) < 5:
    errors.append(f"Expected >= 5 biomes, got {len(biomes)}")
valid_styles = set(schema["properties"]["biomes"]["items"]["properties"]["style"]["enum"])
valid_particles = set(schema["properties"]["biomes"]["items"]["properties"]["particleKind"]["enum"])
for i, b in enumerate(biomes):
    if b.get("levelIndex") != i:
        errors.append(f"Biome {i} has levelIndex {b.get('levelIndex')}")
    if b.get("style") not in valid_styles:
        errors.append(f"Biome {i} invalid style {b.get('style')}")
    if b.get("particleKind") not in valid_particles:
        errors.append(f"Biome {i} invalid particleKind {b.get('particleKind')}")
    for ck in ("ceilingNear", "ceilingFar", "floorNear", "floorFar", "wallPrimary",
               "wallSecondary", "mortar", "trimAccent", "torchGlow", "fogTint",
               "waterReflect", "particleColor"):
        val = b.get(ck)
        if not val or not HEX_RE.match(val):
            errors.append(f"Biome {i} color '{ck}' invalid: {val}")

# Anti-hardcoded-color enforcement across UI Kotlin files (except UiBlueprint.kt)
for kt in sorted(UI_DIR.glob("*.kt")):
    if kt.name == "UiBlueprint.kt":
        continue
    matches = re.findall(r"Color\(0x[0-9A-Fa-f]{6,8}\)", kt.read_text(encoding="utf-8"))
    if matches:
        errors.append(f"{kt.name}: contains {len(matches)} hardcoded Color(0x...) literal(s); bind to LocalUiBlueprint instead")


# Art manifest & WebP asset budget validation (v1.2.0+)
art_manifest_rel = bp.get("artManifest")
if art_manifest_rel:
    manifest_file = Path("app/src/main/assets") / art_manifest_rel
    if not manifest_file.exists():
        errors.append(f"Art manifest missing: {manifest_file}")
    else:
        am = json.loads(manifest_file.read_text(encoding="utf-8"))
        total_art_bytes = [0]
        def check_asset(rel_path, max_dim, label):
            if not rel_path:
                return
            fp = Path("app/src/main/assets") / rel_path
            if not fp.exists():
                errors.append(f"Art asset missing ({label}): {fp}")
            else:
                total_art_bytes[0] += fp.stat().st_size

        t_entry = am.get("title", {})
        check_asset(t_entry.get("path"), 1024, "title")
        check_asset(t_entry.get("emissivePath"), 1024, "title_emissive")
        if t_entry.get("height", 0) > 1024 or t_entry.get("width", 0) > 1024:
            errors.append("Title backdrop exceeds 1024px budget")

        d_entry = am.get("door", {})
        check_asset(d_entry.get("path"), 512, "door")

        for bname, bentry in am.get("biomes", {}).items():
            check_asset(bentry.get("wallPath"), 512, f"biome:{bname}")
            check_asset(bentry.get("emissivePath"), 512, f"biome:{bname}_emissive")
            if max(bentry.get("width", 0), bentry.get("height", 0)) > 512:
                errors.append(f"Biome texture {bname} exceeds 512px budget")

        for mname, mentry in am.get("monsters", {}).items():
            check_asset(mentry.get("path"), 512, f"monster:{mname}")
            check_asset(mentry.get("emissivePath"), 512, f"monster:{mname}_emissive")
            if max(mentry.get("width", 0), mentry.get("height", 0)) > 512:
                errors.append(f"Monster sprite {mname} exceeds 512px budget")

        for iname, ientry in am.get("items", {}).items():
            check_asset(ientry.get("path"), 512, f"item:{iname}")
            check_asset(ientry.get("emissivePath"), 512, f"item:{iname}_emissive")

        for pname, pentry in am.get("portraits", {}).items():
            check_asset(pentry.get("path"), 512, f"portrait:{pname}")

        if total_art_bytes[0] > 15 * 1024 * 1024:
            errors.append(f"Total art bundle {total_art_bytes[0]} bytes exceeds 15 MB budget")

if errors:
    for e in errors:
        print("ERROR:", e)
    sys.exit(1)

print(f"Validated UI blueprint '{bp['blueprintId']}' v{bp['version']}: 5 biomes, WCAG contrast >= 4.5:1/3.0:1, 0 hardcoded UI colors.")
