package com.hallofechoes.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.*

@Composable
fun AutomapDialog(
    state: GameState,
    onDismiss: () -> Unit
) {
    val level = state.currentLevel
    val visited = state.visitedTiles[state.currentLevelIndex].orEmpty()
    val revealAll = state.cheats.revealSecrets || state.trueSightTicks > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF161920),
        title = {
            Column {
                Text(
                    "Labyrinth Automap",
                    color = Color(0xFFFFD166),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    "${level.name} · (${state.partyX}, ${state.partyY}) Facing ${state.partyFacing.name}",
                    color = Color(0xFF9FB0C7),
                    fontSize = 12.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(Color(0xFF0C0E13))
                        .padding(8.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cellW = size.width / level.width.coerceAtLeast(1)
                        val cellH = size.height / level.height.coerceAtLeast(1)
                        val cell = minOf(cellW, cellH)
                        val offsetX = (size.width - cell * level.width) * 0.5f
                        val offsetY = (size.height - cell * level.height) * 0.5f

                        for (y in 0 until level.height) {
                            for (x in 0 until level.width) {
                                val key = "$x,$y"
                                val seen = revealAll || key in visited || (x == state.partyX && y == state.partyY)
                                val left = offsetX + x * cell
                                val top = offsetY + y * cell
                                if (!seen) {
                                    drawRect(Color(0xFF12151C), Offset(left + 1f, top + 1f), Size(cell - 2f, cell - 2f))
                                    continue
                                }
                                val tile = level.tileAt(x, y)
                                val tileColor = when (tile.type) {
                                    TileType.WALL -> Color(0xFF3E4452)
                                    TileType.FLOOR -> Color(0xFF232834)
                                    TileType.DOOR -> if (tile.doorState == DoorState.OPEN) Color(0xFF5D7A4C) else Color(0xFFB57B3E)
                                    TileType.STAIRS_DOWN -> Color(0xFFE0A93E)
                                    TileType.STAIRS_UP -> Color(0xFFA8C5E8)
                                    TileType.PIT -> if (tile.pitOpen) Color(0xFF9E2A2B) else Color(0xFF383D4A)
                                    TileType.TELEPORTER -> Color(0xFF8A4FFF)
                                    TileType.ILLUSORY_WALL -> if (revealAll) Color(0xFF4CC9F0) else Color(0xFF3E4452)
                                    TileType.MIRROR -> Color(0xFF64DFDF)
                                    TileType.FOUNTAIN -> Color(0xFF00B4D8)
                                }
                                drawRect(tileColor, Offset(left + 1f, top + 1f), Size(cell - 2f, cell - 2f))
                            }
                        }

                        // Monsters on explored tiles
                        level.monsters.forEach { m ->
                            val seen = revealAll || "${m.x},${m.y}" in visited
                            if (seen && m.hp > 0) {
                                val cx = offsetX + (m.x + 0.5f) * cell
                                val cy = offsetY + (m.y + 0.5f) * cell
                                drawCircle(Color(0xFFFF4D4D), radius = cell * 0.22f, center = Offset(cx, cy))
                            }
                        }

                        // Party marker + facing indicator
                        val px = offsetX + (state.partyX + 0.5f) * cell
                        val py = offsetY + (state.partyY + 0.5f) * cell
                        drawCircle(Color(0xFFFFD166), radius = cell * 0.28f, center = Offset(px, py))
                        drawCircle(
                            color = Color(0xFF161920),
                            radius = cell * 0.11f,
                            center = Offset(px + state.partyFacing.dx * cell * 0.20f, py + state.partyFacing.dy * cell * 0.20f)
                        )
                    }
                }

                Text(
                    "Gold: Party / Stairs Down · Blue: Stairs Up / Fountain · Amber: Door · Violet: Teleporter · Red: Pit / Foe",
                    color = Color(0xFF9FB0C7),
                    fontSize = 10.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Color(0xFFFFD166))
            }
        }
    )
}
