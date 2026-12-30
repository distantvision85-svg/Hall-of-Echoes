package com.hallofechoes.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.hallofechoes.game.engine.DungeonTile
import com.hallofechoes.game.engine.GameState
import com.hallofechoes.game.engine.TileType

@Composable
fun DungeonViewport(
    state: GameState,
    onInteract: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestInteract by rememberUpdatedState(onInteract)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(250.dp)
            .background(Color(0xFF0A0A0D))
            .pointerInput(Unit) {
                detectTapGestures(onTap = { latestInteract() })
            }
    ) {
        val w = size.width
        val h = size.height
        val baseLight = (0.28f + state.effectiveLightLevel() * 0.12f).coerceIn(0.2f, 1.0f)
        val lightFactor = if (state.isSleeping) baseLight * 0.35f else baseLight

        drawRect(
            color = Color(0xFF1A1B20).copy(alpha = lightFactor),
            topLeft = Offset.Zero,
            size = Size(w, h * 0.5f)
        )
        drawRect(
            color = Color(0xFF2B2825).copy(alpha = lightFactor),
            topLeft = Offset(0f, h * 0.5f),
            size = Size(w, h * 0.5f)
        )

        val level = state.currentLevel
        val dir = state.partyFacing
        val leftDir = dir.turnLeft()
        val rightDir = dir.turnRight()

        for (depth in 3 downTo 1) {
            val shade = (lightFactor * (1f - depth * 0.2f)).coerceIn(0.12f, 0.95f)
            val insetX = w * (0.12f * depth)
            val insetY = h * (0.11f * depth)
            val nextInsetX = w * (0.12f * (depth - 1))
            val nextInsetY = h * (0.11f * (depth - 1))

            val cx = state.partyX + dir.dx * depth
            val cy = state.partyY + dir.dy * depth
            val centerTile = level.tileAt(cx, cy)
            val leftTile = level.tileAt(cx + leftDir.dx, cy + leftDir.dy)
            val rightTile = level.tileAt(cx + rightDir.dx, cy + rightDir.dy)

            if (leftTile.type == TileType.WALL) {
                val p = Path().apply {
                    moveTo(nextInsetX, nextInsetY)
                    lineTo(insetX, insetY)
                    lineTo(insetX, h - insetY)
                    lineTo(nextInsetX, h - nextInsetY)
                    close()
                }
                drawPath(p, color = Color(0xFF5A5D66).copy(alpha = shade))
            }

            if (rightTile.type == TileType.WALL) {
                val p = Path().apply {
                    moveTo(w - nextInsetX, nextInsetY)
                    lineTo(w - insetX, insetY)
                    lineTo(w - insetX, h - insetY)
                    lineTo(w - nextInsetX, h - nextInsetY)
                    close()
                }
                drawPath(p, color = Color(0xFF4C4F57).copy(alpha = shade))
            }

            drawCenterTile(
                tile = centerTile,
                left = insetX,
                top = insetY,
                width = w - insetX * 2f,
                height = h - insetY * 2f,
                shade = shade,
                revealSecrets = state.cheats.revealSecrets
            )

            val monster = level.monsters.firstOrNull { it.x == cx && it.y == cy && it.hp > 0 }
            if (monster != null) {
                val mw = (w - insetX * 2f) * 0.42f
                val mh = (h - insetY * 2f) * 0.65f
                drawRect(
                    color = Color(0xFFB33A3A).copy(alpha = shade),
                    topLeft = Offset(w * 0.5f - mw * 0.5f, h - insetY - mh),
                    size = Size(mw, mh)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCenterTile(
    tile: DungeonTile,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    shade: Float,
    revealSecrets: Boolean
) {
    when (tile.type) {
        TileType.MIRROR -> {
            drawRect(
                color = Color(0xFF6B6E78).copy(alpha = shade),
                topLeft = Offset(left, top),
                size = Size(width, height)
            )
            drawRect(
                color = Color(0xFF88D4F5).copy(alpha = shade * 0.85f),
                topLeft = Offset(left + width * 0.25f, top + height * 0.14f),
                size = Size(width * 0.5f, height * 0.55f)
            )
        }
        TileType.WALL -> {
            drawRect(
                color = Color(0xFF6B6E78).copy(alpha = shade),
                topLeft = Offset(left, top),
                size = Size(width, height)
            )
        }
        TileType.ILLUSORY_WALL -> {
            val alpha = if (revealSecrets) 0.35f else shade
            val color = if (revealSecrets) Color(0xFF5CE1E6) else Color(0xFF6B6E78)
            drawRect(
                color = color.copy(alpha = alpha),
                topLeft = Offset(left, top),
                size = Size(width, height)
            )
        }
        TileType.DOOR -> {
            val closedFraction = (4 - tile.doorProgress) / 4f
            if (closedFraction > 0f) {
                drawRect(
                    color = Color(0xFF7B5636).copy(alpha = shade),
                    topLeft = Offset(left + width * 0.1f, top + height * 0.08f),
                    size = Size(width * 0.8f, height * 0.92f * closedFraction)
                )
            }
        }
        TileType.PIT -> if (tile.pitOpen) {
            drawRect(
                color = if (revealSecrets) Color(0xFFFF6B35) else Color(0xFF050507),
                topLeft = Offset(left + width * 0.15f, top + height * 0.78f),
                size = Size(width * 0.7f, height * 0.18f)
            )
        }
        else -> Unit
    }
}
