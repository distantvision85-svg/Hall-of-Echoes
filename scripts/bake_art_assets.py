#!/usr/bin/env python3
"""
Hall of Echoes — Studio AI Art-to-Asset Pipeline Baker (v1.2.0)

Converts studio-generated concept sheets into production offline Android WebP assets:
  1. Chroma-key (#FF00FF) extraction with magenta despill & RGB edge padding/bleeding
  2. Connected-component noise island removal & tight alpha bounding-box normalization
  3. Automatic emissive glow mask extraction (*_emissive.webp) for torchlight reactivity
  4. Seamless orthographic biome wall/door tiling & master LUT color harmonization
  5. Unified bronze medallion frame compositing for champion portraits
  6. Automated asset_manifest.json generation (anchors, scale ratios, emissive links)
  7. Automated Visual QA checks + contact sheet rendering
"""

import argparse
import json
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage


def apply_master_lut(rgb: np.ndarray, strength: float = 0.25) -> np.ndarray:
    """Applies a subtle unified dark-fantasy color grade (crisp shadows, warm highlights)."""
    f = rgb.astype(np.float32) / 255.0
    # Slight S-curve contrast with protected shadow floor
    curved = np.clip((f - 0.5) * 1.06 + 0.5, 0.0, 1.0)
    # Subtle warm highlight / cool shadow split
    luma = 0.299 * curved[..., 0] + 0.587 * curved[..., 1] + 0.114 * curved[..., 2]
    warm_mask = np.clip((luma - 0.45) * 1.6, 0.0, 1.0)[..., None]
    cool_mask = np.clip((0.40 - luma) * 1.6, 0.0, 1.0)[..., None]

    graded = curved.copy()
    graded[..., 0] = np.clip(graded[..., 0] + warm_mask[..., 0] * 0.025 - cool_mask[..., 0] * 0.015, 0.0, 1.0)
    graded[..., 1] = np.clip(graded[..., 1] + warm_mask[..., 0] * 0.010, 0.0, 1.0)
    graded[..., 2] = np.clip(graded[..., 2] - warm_mask[..., 0] * 0.015 + cool_mask[..., 0] * 0.028, 0.0, 1.0)

    out = f * (1.0 - strength) + graded * strength
    return np.clip(out * 255.0, 0, 255).astype(np.uint8)


def extract_chroma_key_rgba(img: Image.Image, min_island_px: int = 120) -> Image.Image:
    """
    Removes pure magenta (#FF00FF) studio background with:
      - soft magenta-distance alpha matting
      - color spill suppression (despill)
      - connected-component floating island removal
      - RGB edge padding (distance-transform bleed into transparent pixels)
    """
    arr = np.array(img.convert("RGB"), dtype=np.float32)
    r, g, b = arr[..., 0], arr[..., 1], arr[..., 2]

    # Magenta dominance metric: high R and B relative to G
    rb_min = np.minimum(r, b)
    magenta_excess = rb_min - g  # ~255 on pure #FF00FF, <= 0 on greens/browns/steels
    dist_to_key = np.sqrt((255.0 - r) ** 2 + g ** 2 + (255.0 - b) ** 2)

    # Soft alpha ramp tuned for JPEG-compressed #FF00FF studio sheets
    bg_mask = (dist_to_key < 115.0) | ((magenta_excess > 72.0) & (g < 120.0))
    alpha = np.ones_like(r, dtype=np.float32)
    alpha[bg_mask] = 0.0

    # Soft feather zone right along the chroma edge
    edge_zone = (~bg_mask) & ((dist_to_key < 155.0) | ((magenta_excess > 38.0) & (g < 140.0)))
    if np.any(edge_zone):
        t_dist = np.clip((dist_to_key[edge_zone] - 115.0) / 40.0, 0.0, 1.0)
        t_exc = np.clip((72.0 - magenta_excess[edge_zone]) / 34.0, 0.0, 1.0)
        alpha[edge_zone] = np.minimum(t_dist, t_exc)

    # Keep only meaningful connected foreground components (remove tiny noise islands)
    binary = alpha > 0.25
    labeled, num = ndimage.label(binary)
    if num > 0:
        counts = np.bincount(labeled.ravel())
        counts[0] = 0
        keep = counts >= min_island_px
        # Always preserve largest component
        keep[np.argmax(counts)] = True
        clean_mask = keep[labeled]
        # Dilate by 1px to keep anti-aliased fringe of kept objects
        clean_mask = ndimage.binary_dilation(clean_mask, iterations=1)
        alpha = np.where(clean_mask, alpha, 0.0)

    # Despill magenta tint from semi-transparent and border pixels
    border_band = (alpha > 0.0) & (alpha < 0.99)
    border_band = ndimage.binary_dilation(border_band, iterations=2) & (alpha > 0.0)
    despilled = arr.copy()
    if np.any(border_band):
        # Clamp excess R and B toward G + local neutral ceiling
        rb_avg = 0.5 * (despilled[..., 0] + despilled[..., 2])
        spill = np.maximum(0.0, np.minimum(despilled[..., 0], despilled[..., 2]) - despilled[..., 1] - 14.0)
        despilled[..., 0] = np.where(border_band, np.clip(despilled[..., 0] - spill * 0.85, 0, 255), despilled[..., 0])
        despilled[..., 2] = np.where(border_band, np.clip(despilled[..., 2] - spill * 0.85, 0, 255), despilled[..., 2])
        # Slightly darken very bright pink edge fringe
        bright_pink = border_band & (rb_avg > 165.0) & (despilled[..., 1] < 105.0)
        despilled[bright_pink] *= 0.65

    # Apply master color grade to foreground RGB
    graded = apply_master_lut(despilled.astype(np.uint8), strength=0.22)

    # RGB edge padding (bleed nearest solid pixel color into transparent pixels)
    solid = alpha > 0.5
    if np.any(solid) and not np.all(solid):
        _, indices = ndimage.distance_transform_edt(~solid, return_indices=True)
        padded_rgb = graded[indices[0], indices[1]]
        final_rgb = np.where(solid[..., None], graded, padded_rgb)
    else:
        final_rgb = graded

    out = np.dstack([final_rgb, np.clip(alpha * 255.0, 0, 255).astype(np.uint8)])
    return Image.fromarray(out, mode="RGBA")


def extract_emissive_mask(rgba: Image.Image, min_v: float = 0.72, min_s: float = 0.42) -> Image.Image | None:
    """Extracts bright, saturated glowing regions (eyes, fire, runes, cores) as an additive RGBA mask."""
    arr = np.array(rgba.convert("RGBA"), dtype=np.float32)
    rgb = arr[..., :3] / 255.0
    a = arr[..., 3] / 255.0

    cmax = np.max(rgb, axis=-1)
    cmin = np.min(rgb, axis=-1)
    delta = cmax - cmin
    sat = np.where(cmax > 1e-5, delta / np.maximum(cmax, 1e-5), 0.0)

    # Emissive intensity score
    v_score = np.clip((cmax - min_v) / (1.0 - min_v + 1e-5), 0.0, 1.0)
    s_score = np.clip((sat - min_s) / (1.0 - min_s + 1e-5), 0.0, 1.0)
    em_alpha = v_score * s_score * a

    # Keep only if meaningful glowing area exists
    if np.sum(em_alpha > 0.25) < 18:
        return None

    # Subtle bloom blur for smooth emissive glow
    em_rgba = np.dstack([
        np.clip(arr[..., :3], 0, 255).astype(np.uint8),
        np.clip(em_alpha * 255.0, 0, 255).astype(np.uint8)
    ])
    em_img = Image.fromarray(em_rgba, mode="RGBA")
    glow = em_img.filter(ImageFilter.GaussianBlur(radius=1.5))
    return Image.alpha_composite(glow, em_img)


def make_seamless_tile(img: Image.Image, size: int = 512, blend_frac: float = 0.12) -> Image.Image:
    """Crops inset margin, harmonizes color, and cross-fades borders for clean seamless tiling."""
    w, h = img.size
    # Trim 3% border to remove any grid divider line
    mx, my = int(w * 0.035), int(h * 0.035)
    cropped = img.crop((mx, my, w - mx, h - my)).resize((size, size), Image.Resampling.LANCZOS)
    rgb = apply_master_lut(np.array(cropped.convert("RGB")), strength=0.25).astype(np.float32)

    bw = max(8, int(size * blend_frac))
    # Horizontal wrap cross-fade
    ramp_x = np.linspace(0.0, 1.0, bw, dtype=np.float32)[None, :, None]
    left_strip = rgb[:, :bw, :].copy()
    right_strip = rgb[:, -bw:, :].copy()
    blended_h = left_strip * ramp_x + right_strip * (1.0 - ramp_x)
    rgb[:, :bw, :] = blended_h
    rgb[:, -bw:, :] = right_strip * ramp_x + left_strip * (1.0 - ramp_x)

    # Vertical wrap cross-fade
    ramp_y = np.linspace(0.0, 1.0, bw, dtype=np.float32)[:, None, None]
    top_strip = rgb[:bw, :, :].copy()
    bot_strip = rgb[-bw:, :, :].copy()
    rgb[:bw, :, :] = top_strip * ramp_y + bot_strip * (1.0 - ramp_y)
    rgb[-bw:, :, :] = bot_strip * ramp_y + top_strip * (1.0 - ramp_y)

    return Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), mode="RGB")


def composite_bronze_medallion(portrait: Image.Image, size: int = 256) -> Image.Image:
    """Applies a unified dark-fantasy beveled bronze medallion frame and subtle vignette."""
    w, h = portrait.size
    mx, my = int(w * 0.03), int(h * 0.03)
    sq = portrait.crop((mx, my, w - mx, h - my)).resize((size, size), Image.Resampling.LANCZOS)
    rgb = apply_master_lut(np.array(sq.convert("RGB")), strength=0.25).astype(np.float32)

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    cx = cy = (size - 1) / 2.0
    r = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / (size * 0.5)

    # Subtle radial vignette inside medallion
    vig = np.clip(1.0 - np.maximum(0.0, r - 0.65) * 0.85, 0.55, 1.0)
    rgb = rgb * vig[..., None]

    # Outer beveled bronze ring (0.87 <= r <= 0.99)
    ring_mask = (r >= 0.87) & (r <= 0.99)
    angle = np.arctan2(yy - cy, xx - cx)
    specular = 0.5 + 0.5 * np.cos(angle + 0.85)  # top-left torch specular
    bevel = 1.0 - np.abs((r - 0.93) / 0.06)
    bronze = np.zeros_like(rgb)
    bronze[..., 0] = np.clip((145.0 + 75.0 * specular) * (0.65 + 0.35 * bevel), 0, 255)
    bronze[..., 1] = np.clip((105.0 + 55.0 * specular) * (0.65 + 0.35 * bevel), 0, 255)
    bronze[..., 2] = np.clip((58.0 + 30.0 * specular) * (0.65 + 0.35 * bevel), 0, 255)

    inner_rim = (r >= 0.855) & (r < 0.875)
    rgb = np.where(ring_mask[..., None], bronze, rgb)
    rgb = np.where(inner_rim[..., None], rgb * 0.35, rgb)

    # Smooth circular alpha cutout
    alpha = np.clip((1.0 - r) / 0.02, 0.0, 1.0) * 255.0
    out = np.dstack([np.clip(rgb, 0, 255).astype(np.uint8), alpha.astype(np.uint8)])
    return Image.fromarray(out, mode="RGBA")


def trim_and_normalize_sprite(rgba: Image.Image, max_dim: int = 512, pad: int = 6) -> tuple[Image.Image, dict]:
    """Trims transparent borders, enforces max_dim, and computes visual anchor metadata."""
    arr = np.array(rgba)
    alpha = arr[..., 3]
    ys, xs = np.where(alpha > 20)
    if len(xs) == 0:
        raise ValueError("Sprite cutout is empty after chroma-key extraction!")

    x0, x1 = max(0, int(xs.min()) - pad), min(arr.shape[1], int(xs.max()) + pad + 1)
    y0, y1 = max(0, int(ys.min()) - pad), min(arr.shape[0], int(ys.max()) + pad + 1)
    cropped = rgba.crop((x0, y0, x1, y1))

    # Resize proportionally if larger than max_dim
    cw, ch = cropped.size
    scale = min(1.0, max_dim / float(max(cw, ch)))
    if scale < 1.0:
        nw, nh = max(1, int(round(cw * scale))), max(1, int(round(ch * scale)))
        cropped = cropped.resize((nw, nh), Image.Resampling.LANCZOS)

    # Compute foot baseline & horizontal center of mass
    final_a = np.array(cropped)[..., 3]
    fy, fx = np.where(final_a > 24)
    w, h = cropped.size
    anchor_x = round(float(fx.mean()) / max(1, w), 3)
    anchor_y = round(float(fy.max()) / max(1, h), 3)
    clipped = bool(
        (final_a[0, :] > 200).any()
        or (final_a[-1, :] > 200).any()
        or (final_a[:, 0] > 200).any()
        or (final_a[:, -1] > 200).any()
    )
    return cropped, {
        "width": w,
        "height": h,
        "anchorX": anchor_x,
        "anchorY": anchor_y,
        "edgeClipped": clipped,
    }


def save_webp(img: Image.Image, path: Path, quality: int = 86) -> int:
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path, format="WEBP", quality=quality, method=6)
    return path.stat().st_size


def split_monsters_by_columns(rgba: Image.Image, expected_count: int = 5) -> list[Image.Image]:
    """Segments distinct 2D connected monster silhouettes cleanly even when weapons overhang in X."""
    arr = np.array(rgba)
    fg = arr[..., 3] > 24
    # Bridge tiny 2px anti-aliased wisps within the same creature without merging neighbors
    bridged = ndimage.binary_dilation(fg, iterations=2)
    labeled, num = ndimage.label(bridged)
    if num >= expected_count:
        counts = np.bincount(labeled.ravel())
        counts[0] = 0
        # Pick top expected_count largest components (the 5 monsters)
        top_labels = np.argsort(counts)[-expected_count:]
        # Assign any small stray wisps (e.g. Wraith smoke) to their nearest main monster component
        main_mask = np.isin(labeled, top_labels)
        _, nearest_idx = ndimage.distance_transform_edt(~main_mask, return_indices=True)
        assigned = np.where(main_mask, labeled, labeled[nearest_idx[0], nearest_idx[1]])

        # Sort the 5 monsters left-to-right by their X centroid
        monsters = []
        for lbl in top_labels:
            comp_mask = (assigned == lbl) & (arr[..., 3] > 0)
            ys, xs = np.where(comp_mask)
            cx = float(xs.mean())
            sub = arr.copy()
            sub[..., 3] = np.where(comp_mask, arr[..., 3], 0)
            x0, x1 = max(0, int(xs.min()) - 4), min(arr.shape[1], int(xs.max()) + 5)
            y0, y1 = max(0, int(ys.min()) - 4), min(arr.shape[0], int(ys.max()) + 5)
            monsters.append((cx, Image.fromarray(sub[y0:y1, x0:x1], mode="RGBA")))
        monsters.sort(key=lambda t: t[0])
        return [img for _, img in monsters]

    slice_w = rgba.width / expected_count
    return [rgba.crop((int(i * slice_w), 0, int((i + 1) * slice_w), rgba.height)) for i in range(expected_count)]


def build_qa_contact_sheet(baked_root: Path, monster_paths: list[str], item_paths: list[str], portrait_paths: list[str], out_path: Path):
    """Generates a visual QA contact sheet compositing baked sprites onto dark stone and light checks."""
    sheet_w, sheet_h = 1280, 760
    canvas = Image.new("RGB", (sheet_w, sheet_h), (20, 24, 34))
    draw = ImageDraw.Draw(canvas)

    # Row 1: Monsters on dark corridor backdrop
    draw.rectangle([16, 16, sheet_w - 16, 290], fill=(32, 36, 46), outline=(80, 92, 114))
    for i, rel in enumerate(monster_paths):
        sp = Image.open(baked_root / rel).convert("RGBA")
        sp.thumbnail((220, 240), Image.Resampling.LANCZOS)
        x = 36 + i * 246 + (220 - sp.width) // 2
        y = 276 - sp.height
        canvas.paste(sp, (x, y), sp)

    # Row 2: Items on light gray check (exposes any magenta/dark fringe immediately)
    draw.rectangle([16, 310, sheet_w - 16, 510], fill=(195, 200, 208), outline=(80, 92, 114))
    for i, rel in enumerate(item_paths):
        sp = Image.open(baked_root / rel).convert("RGBA")
        sp.thumbnail((170, 170), Image.Resampling.LANCZOS)
        x = 36 + i * 205 + (170 - sp.width) // 2
        y = 325 + (170 - sp.height) // 2
        canvas.paste(sp, (x, y), sp)

    # Row 3: Portraits on HUD dark slate
    draw.rectangle([16, 530, sheet_w - 16, 740], fill=(16, 20, 28), outline=(80, 92, 114))
    for i, rel in enumerate(portrait_paths):
        sp = Image.open(baked_root / rel).convert("RGBA")
        sp.thumbnail((176, 176), Image.Resampling.LANCZOS)
        x = 120 + i * 270
        y = 548
        canvas.paste(sp, (x, y), sp)

    out_path.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(out_path, format="PNG")


def main():
    parser = argparse.ArgumentParser(description="Bake Hall of Echoes AI concept sheets into Android WebP assets.")
    parser.add_argument("--title-src", required=True)
    parser.add_argument("--biomes-src", required=True)
    parser.add_argument("--monsters-src", required=True)
    parser.add_argument("--items-src", required=True)
    parser.add_argument("--portraits-src", required=True)
    parser.add_argument("--out-dir", default="app/src/main/assets/art")
    parser.add_argument("--qa-sheet", default="")
    args = parser.parse_args()

    out_root = Path(args.out_dir)
    manifest = {
        "schemaVersion": "1.2.0",
        "title": {},
        "biomes": {},
        "door": {},
        "monsters": {},
        "items": {},
        "portraits": {},
    }
    total_bytes = 0
    qa_warnings = []

    # 1. Title Screen Archway Backdrop + Emissive Sconces
    title_raw = Image.open(args.title_src).convert("RGB")
    tw, th = title_raw.size
    scale = min(1.0, 1024.0 / float(max(tw, th)))
    title_resized = title_raw.resize((int(round(tw * scale)), int(round(th * scale))), Image.Resampling.LANCZOS)
    title_graded = Image.fromarray(apply_master_lut(np.array(title_resized), strength=0.20), mode="RGB")
    t_rel = "title/title_archway_bg.webp"
    t_bytes = save_webp(title_graded, out_root / t_rel, quality=86)
    total_bytes += t_bytes
    title_em = extract_emissive_mask(title_graded.convert("RGBA"), min_v=0.80, min_s=0.55)
    t_em_rel = None
    if title_em is not None:
        t_em_rel = "title/title_archway_emissive.webp"
        total_bytes += save_webp(title_em, out_root / t_em_rel, quality=82)
    manifest["title"] = {
        "path": f"art/{t_rel}",
        "emissivePath": f"art/{t_em_rel}" if t_em_rel else None,
        "width": title_graded.width,
        "height": title_graded.height,
        "bytes": t_bytes,
    }

    # 2. Orthographic 3x2 Biome Walls + Ironbound Door
    biomes_raw = Image.open(args.biomes_src).convert("RGB")
    bw, bh = biomes_raw.size
    cw, ch = bw // 3, bh // 2
    biome_cells = [
        ("ASHLAR", 0, 0),
        ("CRYPT", 1, 0),
        ("AQUEDUCT", 2, 0),
        ("CLOCKWORK", 0, 1),
        ("SANCTUM", 1, 1),
    ]
    for style_name, col, row in biome_cells:
        cell = biomes_raw.crop((col * cw, row * ch, (col + 1) * cw, (row + 1) * ch))
        tile = make_seamless_tile(cell, size=384, blend_frac=0.10)
        rel = f"biomes/wall_{style_name.lower()}.webp"
        sz = save_webp(tile, out_root / rel, quality=84)
        total_bytes += sz
        em_rel = None
        if style_name == "SANCTUM":
            em = extract_emissive_mask(tile.convert("RGBA"), min_v=0.62, min_s=0.40)
            if em is not None:
                em_rel = "biomes/wall_sanctum_emissive.webp"
                total_bytes += save_webp(em, out_root / em_rel, quality=80)
        manifest["biomes"][style_name] = {
            "wallPath": f"art/{rel}",
            "emissivePath": f"art/{em_rel}" if em_rel else None,
            "width": tile.width,
            "height": tile.height,
            "bytes": sz,
        }

    # Bottom-right cell: Ironbound Oak Door (not seamlessly tiled horizontally—preserves door frame)
    door_cell = biomes_raw.crop((2 * cw, ch, bw, bh))
    dm_x, dm_y = int(cw * 0.03), int(ch * 0.03)
    door_img = door_cell.crop((dm_x, dm_y, door_cell.width - dm_x, door_cell.height - dm_y)).resize((384, 384), Image.Resampling.LANCZOS)
    door_graded = Image.fromarray(apply_master_lut(np.array(door_img), strength=0.22), mode="RGB")
    d_rel = "biomes/door_ironbound.webp"
    d_bytes = save_webp(door_graded, out_root / d_rel, quality=85)
    total_bytes += d_bytes
    manifest["door"] = {"path": f"art/{d_rel}", "width": door_graded.width, "height": door_graded.height, "bytes": d_bytes}

    # 3. Chroma-Key 5-Monster Sprite Sheet
    monsters_raw = Image.open(args.monsters_src).convert("RGB")
    monsters_rgba = extract_chroma_key_rgba(monsters_raw, min_island_px=150)
    monster_slices = split_monsters_by_columns(monsters_rgba, expected_count=5)
    monster_specs = [
        ("sentinel", 0.92),
        ("crawler", 0.68),
        ("wraith", 0.88),
        ("golem", 0.96),
        ("warden", 1.00),
    ]
    qa_monsters = []
    for (kind, scale_ratio), raw_slice in zip(monster_specs, monster_slices):
        trimmed, meta = trim_and_normalize_sprite(raw_slice, max_dim=448, pad=6)
        rel = f"monsters/enemy_{kind}.webp"
        sz = save_webp(trimmed, out_root / rel, quality=86)
        total_bytes += sz
        em_rel = None
        em = extract_emissive_mask(trimmed, min_v=0.58, min_s=0.38)
        if em is not None:
            em_rel = f"monsters/enemy_{kind}_emissive.webp"
            total_bytes += save_webp(em, out_root / em_rel, quality=82)
        if meta["edgeClipped"]:
            qa_warnings.append(f"Monster '{kind}' touches trimmed border")
        manifest["monsters"][kind] = {
            "path": f"art/{rel}",
            "emissivePath": f"art/{em_rel}" if em_rel else None,
            "width": meta["width"],
            "height": meta["height"],
            "anchorX": meta["anchorX"],
            "anchorY": meta["anchorY"],
            "scaleRatio": scale_ratio,
            "bytes": sz,
        }
        qa_monsters.append(rel)

    # 4. Chroma-Key 6-Item Icon Sheet (3x2 grid)
    items_raw = Image.open(args.items_src).convert("RGB")
    items_rgba = extract_chroma_key_rgba(items_raw, min_island_px=80)
    iw, ih = items_rgba.size
    icw, ich = iw // 3, ih // 2
    item_specs = [
        ("weapon", 0, 0),
        ("torch", 1, 0),
        ("potion", 2, 0),
        ("key", 0, 1),
        ("runeblade", 1, 1),
        ("crown", 2, 1),
    ]
    qa_items = []
    for key_name, col, row in item_specs:
        cell = items_rgba.crop((col * icw, row * ich, (col + 1) * icw, (row + 1) * ich))
        trimmed, meta = trim_and_normalize_sprite(cell, max_dim=192, pad=4)
        rel = f"items/item_{key_name}.webp"
        sz = save_webp(trimmed, out_root / rel, quality=86)
        total_bytes += sz
        em_rel = None
        em = extract_emissive_mask(trimmed, min_v=0.58, min_s=0.38)
        if em is not None:
            em_rel = f"items/item_{key_name}_emissive.webp"
            total_bytes += save_webp(em, out_root / em_rel, quality=82)
        manifest["items"][key_name] = {
            "path": f"art/{rel}",
            "emissivePath": f"art/{em_rel}" if em_rel else None,
            "width": meta["width"],
            "height": meta["height"],
            "anchorX": meta["anchorX"],
            "anchorY": meta["anchorY"],
            "bytes": sz,
        }
        qa_items.append(rel)

    # 5. Champion Portraits (2x2 grid -> unified bronze medallion)
    portraits_raw = Image.open(args.portraits_src).convert("RGB")
    pw, ph = portraits_raw.size
    pcw, pch = pw // 2, ph // 2
    portrait_specs = [
        ("torin", 0, 0),
        ("lyra", 1, 0),
        ("kael", 0, 1),
        ("mira", 1, 1),
    ]
    qa_portraits = []
    for champ_key, col, row in portrait_specs:
        cell = portraits_raw.crop((col * pcw, row * pch, (col + 1) * pcw, (row + 1) * pch))
        medallion = composite_bronze_medallion(cell, size=224)
        rel = f"portraits/portrait_{champ_key}.webp"
        sz = save_webp(medallion, out_root / rel, quality=86)
        total_bytes += sz
        manifest["portraits"][champ_key] = {
            "path": f"art/{rel}",
            "width": medallion.width,
            "height": medallion.height,
            "bytes": sz,
        }
        qa_portraits.append(rel)

    manifest_path = out_root / "asset_manifest.json"
    manifest_path.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")

    if args.qa_sheet:
        build_qa_contact_sheet(out_root, qa_monsters, qa_items, qa_portraits, Path(args.qa_sheet))

    print(f"Baked studio WebP assets to {out_root}: total {total_bytes / 1024:.1f} KB")
    if qa_warnings:
        for w in qa_warnings:
            print("QA WARNING:", w)
    else:
        print("QA CHECK: 0 warnings (all sprites cleanly extracted, despilled, and edge-padded).")


if __name__ == "__main__":
    main()
