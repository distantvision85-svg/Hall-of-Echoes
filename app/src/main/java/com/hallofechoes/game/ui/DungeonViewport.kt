package com.hallofechoes.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.*

@Composable
fun DungeonViewport(
    state: GameState,
    onInteract: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestInteract by rememberUpdatedState(onInteract)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(260.dp)
            .background(Color(0xFF07070A))
    ) {
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { latestInteract() })
                }
        ) {
            val w = size.width
            val h = size.height
            val flicker = when ((state.tick % 6L).toInt()) {
                0, 3 -> 0.03f
                1, 4 -> -0.02f
                else -> 0.01f
            }
            val baseLight = (0.28f + state.effectiveLightLevel() * 0.12f + flicker).coerceIn(0.18f, 1.0f)
            val lightFactor = if (state.isSleeping) baseLight * 0.32f else baseLight

            // Perspective ceiling & flagged stone floor gradients
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF23252E).copy(alpha = lightFactor),
                        Color(0xFF090A0E)
                    ),
                    startY = 0f,
                    endY = h * 0.52f
                ),
                topLeft = Offset.Zero,
                size = Size(w, h * 0.52f)
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0B0A0D),
                        Color(0xFF36312C).copy(alpha = lightFactor)
                    ),
                    startY = h * 0.48f,
                    endY = h
                ),
                topLeft = Offset(0f, h * 0.48f),
                size = Size(w, h * 0.52f)
            )

            // Floor perspective stone flag lines
            val mortarColor = Color(0xFF121216).copy(alpha = 0.65f)
            for (i in 1..3) {
                val fy = h * (0.5f + i * 0.13f)
                drawLine(mortarColor, Offset(0f, fy), Offset(w, fy), strokeWidth = 1.5f)
            }
            drawLine(mortarColor, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.15f, h), strokeWidth = 1.5f)
            drawLine(mortarColor, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.85f, h), strokeWidth = 1.5f)

            val level = state.currentLevel
            val dir = state.partyFacing
            val leftDir = dir.turnLeft()
            val rightDir = dir.turnRight()

            // Back-to-front 3-tile depth rendering
            for (depth in 3 downTo 1) {
                val shade = (lightFactor * (1f - depth * 0.21f)).coerceIn(0.12f, 0.96f)
                val insetX = w * (0.12f * depth)
                val insetY = h * (0.11f * depth)
                val nextInsetX = w * (0.12f * (depth - 1))
                val nextInsetY = h * (0.11f * (depth - 1))

                val cx = state.partyX + dir.dx * depth
                val cy = state.partyY + dir.dy * depth
                val centerTile = level.tileAt(cx, cy)
                val leftTile = level.tileAt(cx + leftDir.dx, cy + leftDir.dy)
                val rightTile = level.tileAt(cx + rightDir.dx, cy + rightDir.dy)

                if (leftTile.type == TileType.WALL || leftTile.type == TileType.MIRROR || leftTile.type == TileType.FOUNTAIN) {
                    drawSideWall(
                        outerX = nextInsetX, outerTop = nextInsetY, outerBot = h - nextInsetY,
                        innerX = insetX, innerTop = insetY, innerBot = h - insetY,
                        baseColor = Color(0xFF5D616B).copy(alpha = shade)
                    )
                }

                if (rightTile.type == TileType.WALL || rightTile.type == TileType.MIRROR || rightTile.type == TileType.FOUNTAIN) {
                    drawSideWall(
                        outerX = w - nextInsetX, outerTop = nextInsetY, outerBot = h - nextInsetY,
                        innerX = w - insetX, innerTop = insetY, innerBot = h - insetY,
                        baseColor = Color(0xFF4B4E57).copy(alpha = shade)
                    )
                }

                val mirrorHere = level.mirrors.firstOrNull { it.x == cx && it.y == cy }
                val hasSwitch = level.actuators.any {
                    it.x == cx && it.y == cy &&
                        (it.trigger == ActuatorTrigger.WALL_SWITCH || it.trigger == ActuatorTrigger.KEYHOLE) &&
                        (it.wallFacing == null || it.wallFacing == dir.opposite())
                }
                drawCenterTile(
                    tile = centerTile,
                    left = insetX,
                    top = insetY,
                    width = w - insetX * 2f,
                    height = h - insetY * 2f,
                    shade = shade,
                    flicker = flicker,
                    revealSecrets = state.cheats.revealSecrets || state.trueSightTicks > 0,
                    mirrorRecruited = mirrorHere?.recruited ?: false,
                    hasWallSwitch = hasSwitch
                )

                // Floor items at this depth
                val floorItemsHere = level.floorItems.filter { it.x == cx && it.y == cy }
                floorItemsHere.forEachIndexed { idx, fi ->
                    val laneX = if (fi.subTile == SubTile.NW || fi.subTile == SubTile.SW) w * 0.41f else w * 0.59f
                    val itemY = h - insetY - (10f + idx * 4f)
                    val itemColor = when (fi.item.category) {
                        ItemCategory.WEAPON -> Color(0xFFC5D0DE)
                        ItemCategory.POTION -> Color(0xFF4CE0B3)
                        ItemCategory.TORCH -> Color(0xFFFFA94D)
                        else -> Color(0xFFD6A86E)
                    }
                    drawCircle(itemColor.copy(alpha = shade), radius = (11f - depth * 2f).coerceAtLeast(4f), center = Offset(laneX, itemY))
                }

                // Monster silhouette + HP bar
                val monster = level.monsters.firstOrNull { it.x == cx && it.y == cy && it.hp > 0 }
                if (monster != null) {
                    drawMonsterSprite(
                        monster = monster,
                        centerX = w * 0.5f,
                        bottomY = h - insetY,
                        maxWidth = (w - insetX * 2f) * 0.48f,
                        maxHeight = (h - insetY * 2f) * 0.72f,
                        shade = shade
                    )
                }

                // Flying projectiles at this depth
                val proj = state.projectiles.firstOrNull { it.x == cx && it.y == cy }
                if (proj != null) {
                    val orbColor = if (proj.name.contains("Venom", ignoreCase = true)) Color(0xFF4EF07B) else Color(0xFFFF6D2E)
                    val r = (22f - depth * 4f).coerceAtLeast(8f)
                    drawCircle(orbColor.copy(alpha = 0.45f), radius = r * 1.45f, center = Offset(w * 0.5f, h * 0.5f))
                    drawCircle(Color(0xFFFFF1B8), radius = r * 0.65f, center = Offset(w * 0.5f, h * 0.5f))
                }
            }

            // Floor items at the party's feet (depth 0)
            val feetItems = level.floorItems.filter { it.x == state.partyX && it.y == state.partyY }
            feetItems.forEachIndexed { idx, fi ->
                val laneX = w * (0.34f + (idx % 3) * 0.16f)
                val itemY = h - 18f - (idx / 3) * 10f
                val itemColor = when (fi.item.category) {
                    ItemCategory.WEAPON -> Color(0xFFC5D0DE)
                    ItemCategory.POTION -> Color(0xFF4CE0B3)
                    ItemCategory.TORCH -> Color(0xFFFFA94D)
                    ItemCategory.KEY -> Color(0xFFFFD166)
                    else -> Color(0xFFD6A86E)
                }
                drawCircle(Color(0xFF000000).copy(alpha = 0.45f), radius = 11f, center = Offset(laneX, itemY + 2f))
                drawCircle(itemColor.copy(alpha = lightFactor), radius = 9f, center = Offset(laneX, itemY))
            }

            // Warm torchlight radial vignette
            if (state.effectiveLightLevel() > 0 && !state.isSleeping) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFB454).copy(alpha = 0.08f + flicker.coerceAtLeast(0f)), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.45f),
                        radius = w * 0.62f
                    ),
                    topLeft = Offset.Zero,
                    size = Size(w, h)
                )
            }
        }

        // Subtle Compass & Floor Header Overlay
        val statusText = buildString {
            append(state.currentLevel.name)
            append("  •  ")
            append(state.partyFacing.name)
            if (state.isSleeping) append("  •  CAMPING")
        }
        Text(
            text = statusText,
            color = Color(0xFFE6ECF5).copy(alpha = 0.86f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .background(Color(0x880B0C10))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

private fun DrawScope.drawSideWall(
    outerX: Float,
    outerTop: Float,
    outerBot: Float,
    innerX: Float,
    innerTop: Float,
    innerBot: Float,
    baseColor: Color
) {
    val p = Path().apply {
        moveTo(outerX, outerTop)
        lineTo(innerX, innerTop)
        lineTo(innerX, innerBot)
        lineTo(outerX, outerBot)
        close()
    }
    drawPath(p, color = baseColor)

    // Perspective stone mortar courses
    val mortar = Color(0xFF14151A).copy(alpha = 0.55f)
    for (row in 1..3) {
        val frac = row / 4f
        val y1 = outerTop + (outerBot - outerTop) * frac
        val y2 = innerTop + (innerBot - innerTop) * frac
        drawLine(mortar, Offset(outerX, y1), Offset(innerX, y2), strokeWidth = 1.5f)
    }
    drawLine(mortar, Offset(innerX, innerTop), Offset(innerX, innerBot), strokeWidth = 2f)
}

private fun DrawScope.drawStoneMasonryRect(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    baseColor: Color
) {
    drawRect(color = baseColor, topLeft = Offset(left, top), size = Size(width, height))
    val mortar = Color(0xFF14151A).copy(alpha = 0.55f)
    val rows = 4
    val rowH = height / rows
    for (r in 1 until rows) {
        val y = top + r * rowH
        drawLine(mortar, Offset(left, y), Offset(left + width, y), strokeWidth = 1.5f)
    }
    for (r in 0 until rows) {
        val y0 = top + r * rowH
        val y1 = y0 + rowH
        val offset = if (r % 2 == 0) width * 0.33f else width * 0.66f
        drawLine(mortar, Offset(left + offset, y0), Offset(left + offset, y1), strokeWidth = 1.4f)
    }
}

private fun DrawScope.drawCenterTile(
    tile: DungeonTile,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    shade: Float,
    flicker: Float,
    revealSecrets: Boolean,
    mirrorRecruited: Boolean,
    hasWallSwitch: Boolean
) {
    when (tile.type) {
        TileType.WALL -> {
            drawStoneMasonryRect(left, top, width, height, Color(0xFF6B6F7A).copy(alpha = shade))
            if (tile.hasTorchSconce) {
                val tx = left + width * 0.5f
                val ty = top + height * 0.38f
                drawRect(Color(0xFF4A3525), Offset(tx - 4f, ty), Size(8f, height * 0.18f))
                drawCircle(Color(0xFFFF7B29).copy(alpha = 0.7f + flicker), radius = width * 0.09f, center = Offset(tx, ty - 4f))
                drawCircle(Color(0xFFFFE066), radius = width * 0.045f, center = Offset(tx, ty - 5f))
            }
            if (hasWallSwitch) {
                drawRect(Color(0xFF2B2D36), Offset(left + width * 0.68f, top + height * 0.44f), Size(width * 0.12f, height * 0.12f))
                drawRect(Color(0xFFD9B26F), Offset(left + width * 0.71f, top + height * 0.47f), Size(width * 0.06f, height * 0.06f))
            }
        }
        TileType.MIRROR -> {
            drawStoneMasonryRect(left, top, width, height, Color(0xFF6B6F7A).copy(alpha = shade))
            // Ornate mirror frame
            drawRect(
                color = Color(0xFF9E8A64).copy(alpha = shade),
                topLeft = Offset(left + width * 0.22f, top + height * 0.12f),
                size = Size(width * 0.56f, height * 0.60f)
            )
            val glassColor = if (mirrorRecruited) Color(0xFF262A33) else Color(0xFF7BE0FF)
            drawRect(
                color = glassColor.copy(alpha = shade * 0.9f),
                topLeft = Offset(left + width * 0.26f, top + height * 0.16f),
                size = Size(width * 0.48f, height * 0.52f)
            )
        }
        TileType.ILLUSORY_WALL -> {
            val alpha = if (revealSecrets) 0.35f else shade
            val color = if (revealSecrets) Color(0xFF5CE1E6) else Color(0xFF6B6F7A)
            drawStoneMasonryRect(left, top, width, height, color.copy(alpha = alpha))
        }
        TileType.DOOR -> {
            // Stone doorframe pillars
            drawRect(Color(0xFF42454E).copy(alpha = shade), Offset(left, top), Size(width * 0.11f, height))
            drawRect(Color(0xFF42454E).copy(alpha = shade), Offset(left + width * 0.89f, top), Size(width * 0.11f, height))
            drawRect(Color(0xFF42454E).copy(alpha = shade), Offset(left, top), Size(width, height * 0.09f))

            val closedFraction = (4 - tile.doorProgress) / 4f
            if (closedFraction > 0f) {
                val doorH = height * 0.91f * closedFraction
                val doorL = left + width * 0.11f
                val doorW = width * 0.78f
                val doorT = top + height * 0.09f
                drawRect(Color(0xFF6E4C2E).copy(alpha = shade), Offset(doorL, doorT), Size(doorW, doorH))
                // Iron reinforcement bands
                val iron = Color(0xFF2D3038).copy(alpha = shade)
                drawRect(iron, Offset(doorL, doorT + doorH * 0.25f), Size(doorW, 5f))
                drawRect(iron, Offset(doorL, doorT + doorH * 0.72f), Size(doorW, 5f))
            }
        }
        TileType.PIT -> if (tile.pitOpen) {
            drawRect(
                color = if (revealSecrets) Color(0xFFFF6B35) else Color(0xFF040406),
                topLeft = Offset(left + width * 0.14f, top + height * 0.76f),
                size = Size(width * 0.72f, height * 0.20f)
            )
        }
        TileType.FOUNTAIN -> {
            drawStoneMasonryRect(left, top, width, height, Color(0xFF6B6F7A).copy(alpha = shade))
            // Carved stone basin + shimmering crystal water stream
            drawRect(Color(0xFF484C56).copy(alpha = shade), Offset(left + width * 0.24f, top + height * 0.58f), Size(width * 0.52f, height * 0.24f))
            drawRect(Color(0xFF39C6E8).copy(alpha = (0.75f + flicker) * shade), Offset(left + width * 0.45f, top + height * 0.24f), Size(width * 0.10f, height * 0.36f))
            drawRect(Color(0xFF7BE8FF).copy(alpha = 0.85f * shade), Offset(left + width * 0.28f, top + height * 0.60f), Size(width * 0.44f, height * 0.08f))
        }
        TileType.TELEPORTER -> {
            drawCircle(
                color = Color(0xFF9B5DE5).copy(alpha = (0.55f + flicker) * shade),
                radius = width * 0.24f,
                center = Offset(left + width * 0.5f, top + height * 0.56f)
            )
            drawCircle(
                color = Color(0xFFE0AAFF).copy(alpha = 0.7f * shade),
                radius = width * 0.12f,
                center = Offset(left + width * 0.5f, top + height * 0.56f)
            )
        }
        TileType.STAIRS_DOWN, TileType.STAIRS_UP -> {
            val stepColor = Color(0xFF565A64).copy(alpha = shade)
            for (s in 0..3) {
                val stepW = width * (0.68f - s * 0.1f)
                val stepH = height * 0.09f
                val sy = if (tile.type == TileType.STAIRS_DOWN) top + height * (0.56f + s * 0.09f) else top + height * (0.74f - s * 0.11f)
                drawRect(stepColor, Offset(left + (width - stepW) * 0.5f, sy), Size(stepW, stepH))
            }
        }
        else -> Unit
    }
}

private fun DrawScope.drawMonsterSprite(
    monster: Monster,
    centerX: Float,
    bottomY: Float,
    maxWidth: Float,
    maxHeight: Float,
    shade: Float
) {
    val bodyW = maxWidth * 0.58f
    val bodyH = maxHeight * 0.52f
    val bodyTop = bottomY - bodyH - maxHeight * 0.14f

    val (bodyColor, headColor, eyeColor) = when (monster.kind) {
        "crawler" -> Triple(Color(0xFF4D7C4F), Color(0xFF669B69), Color(0xFFFFE066))
        "wraith" -> Triple(Color(0xFF4A3D7A), Color(0xFF7C6BC4), Color(0xFF5CE1E6))
        "golem" -> Triple(Color(0xFF8C6E4F), Color(0xFFA88966), Color(0xFFFF9F1C))
        "warden" -> Triple(Color(0xFF7A2838), Color(0xFFB53B4E), Color(0xFFFFD166))
        else -> Triple(Color(0xFF7B8394), Color(0xFF8F98AA), Color(0xFFFF4D4D))
    }

    // Armored torso & shoulders
    drawRect(
        color = bodyColor.copy(alpha = shade),
        topLeft = Offset(centerX - bodyW * 0.5f, bodyTop),
        size = Size(bodyW, bodyH)
    )
    // Helm + glowing eyes
    val headR = bodyW * 0.34f
    val headY = bodyTop - headR * 0.85f
    drawCircle(headColor.copy(alpha = shade), radius = headR, center = Offset(centerX, headY))
    drawCircle(eyeColor, radius = headR * 0.18f, center = Offset(centerX - headR * 0.32f, headY))
    drawCircle(eyeColor, radius = headR * 0.18f, center = Offset(centerX + headR * 0.32f, headY))

    // Blade raised on right side
    drawRect(
        color = Color(0xFFD6E0EC).copy(alpha = shade),
        topLeft = Offset(centerX + bodyW * 0.52f, bodyTop - bodyH * 0.28f),
        size = Size(bodyW * 0.14f, bodyH * 0.88f)
    )

    // Floating HP bar when damaged
    if (monster.hp < monster.maxHp) {
        val barW = maxWidth * 0.72f
        val barH = 6f
        val hpFrac = (monster.hp.toFloat() / monster.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        drawRect(Color(0xFF1F1215), Offset(centerX - barW * 0.5f, headY - headR - 14f), Size(barW, barH))
        drawRect(Color(0xFFE53935), Offset(centerX - barW * 0.5f, headY - headR - 14f), Size(barW * hpFrac, barH))
    }
}
