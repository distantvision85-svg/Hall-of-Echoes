package com.hallofechoes.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.*

@Composable
fun AutomapDialog(
    state: GameState,
    onTogglePin: (x: Int, y: Int, label: String) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit
) {
    val bp = LocalUiBlueprint.current
    val tokens = bp.tokens
    val biome = bp.biomeForLevel(state.currentLevelIndex)
    val level = state.currentLevel
    val visited = state.visitedTiles[state.currentLevelIndex].orEmpty()
    val pins = state.mapPins[state.currentLevelIndex].orEmpty()
    val revealAll = state.cheats.revealSecrets || state.trueSightTicks > 0
    var selectedPinLabel by remember { mutableStateOf(GameEngine.mapPinLabels.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.modalCard,
        title = {
            Column {
                Text(
                    "Labyrinth Automap",
                    color = tokens.accentPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    "${level.name} · (${state.partyX}, ${state.partyY}) Facing ${state.partyFacing.name}",
                    color = tokens.textMuted,
                    fontSize = 12.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GameEngine.mapPinLabels.forEach { pinLabel ->
                        val active = pinLabel == selectedPinLabel
                        FilledTonalButton(
                            onClick = { selectedPinLabel = pinLabel },
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (active) tokens.tabActiveBg else tokens.buttonFill,
                                contentColor = if (active) tokens.accentPrimary else tokens.textMuted
                            ),
                            modifier = Modifier.weight(1f).height(34.dp)
                        ) {
                            Text(pinLabel, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(tokens.screenBg)
                        .padding(8.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(level.levelIndex, level.width, level.height, selectedPinLabel) {
                                detectTapGestures { tap ->
                                    val cellW = size.width.toFloat() / level.width.coerceAtLeast(1)
                                    val cellH = size.height.toFloat() / level.height.coerceAtLeast(1)
                                    val cell = minOf(cellW, cellH)
                                    val offsetX = (size.width - cell * level.width) * 0.5f
                                    val offsetY = (size.height - cell * level.height) * 0.5f
                                    val tx = ((tap.x - offsetX) / cell).toInt()
                                    val ty = ((tap.y - offsetY) / cell).toInt()
                                    if (tx in 0 until level.width && ty in 0 until level.height) {
                                        onTogglePin(tx, ty, selectedPinLabel)
                                    }
                                }
                            }
                    ) {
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
                                    drawRect(tokens.shellBg, Offset(left + 1f, top + 1f), Size(cell - 2f, cell - 2f))
                                    continue
                                }
                                val tile = level.tileAt(x, y)
                                val tileColor = when (tile.type) {
                                    TileType.WALL -> biome.wallSecondary
                                    TileType.FLOOR -> tokens.elevatedSurfaceBg
                                    TileType.DOOR -> if (tile.doorState == DoorState.OPEN) tokens.success else biome.trimAccent
                                    TileType.STAIRS_DOWN -> tokens.accentPrimary
                                    TileType.STAIRS_UP -> tokens.manaAccent
                                    TileType.PIT -> if (tile.pitOpen) tokens.danger else biome.wallSecondary
                                    TileType.TELEPORTER -> tokens.tabActiveBg
                                    TileType.ILLUSORY_WALL -> if (revealAll) tokens.accentSecondary else biome.wallSecondary
                                    TileType.MIRROR -> tokens.accentSecondary
                                    TileType.FOUNTAIN -> tokens.manaAccent
                                    TileType.ALTAR -> tokens.runeKai
                                }
                                drawRect(tileColor, Offset(left + 1f, top + 1f), Size(cell - 2f, cell - 2f))
                                if (tile.type == TileType.FLOOR && GameEngine.hasPressurePlateAt(level, x, y)) {
                                    val pad = cell * 0.28f
                                    drawRect(
                                        color = tokens.bronzeTrim,
                                        topLeft = Offset(left + pad, top + pad),
                                        size = Size(cell - pad * 2f, cell - pad * 2f)
                                    )
                                }
                                if (GameEngine.isLorePlaqueAt(level, x, y)) {
                                    val pad = cell * 0.30f
                                    drawRect(
                                        color = tokens.accentSecondary,
                                        topLeft = Offset(left + pad, top + pad),
                                        size = Size(cell - pad * 2f, cell - pad * 2f)
                                    )
                                }
                            }
                        }

                        level.monsters.forEach { m ->
                            val seen = revealAll || "${m.x},${m.y}" in visited
                            if (seen && m.hp > 0) {
                                val cx = offsetX + (m.x + 0.5f) * cell
                                val cy = offsetY + (m.y + 0.5f) * cell
                                drawCircle(tokens.danger, radius = cell * 0.22f, center = Offset(cx, cy))
                            }
                        }

                        pins.forEach { (coord, _) ->
                            val parts = coord.split(",")
                            val pinX = parts.getOrNull(0)?.toIntOrNull()
                            val pinY = parts.getOrNull(1)?.toIntOrNull()
                            if (pinX != null && pinY != null) {
                                val cx = offsetX + (pinX + 0.5f) * cell
                                val cy = offsetY + (pinY + 0.5f) * cell
                                val r = cell * 0.28f
                                val diamond = Path().apply {
                                    moveTo(cx, cy - r)
                                    lineTo(cx + r, cy)
                                    lineTo(cx, cy + r)
                                    lineTo(cx - r, cy)
                                    close()
                                }
                                drawPath(diamond, color = tokens.accentPrimary)
                            }
                        }

                        val px = offsetX + (state.partyX + 0.5f) * cell
                        val py = offsetY + (state.partyY + 0.5f) * cell
                        drawCircle(tokens.accentPrimary, radius = cell * 0.28f, center = Offset(px, py))
                        drawCircle(
                            color = tokens.screenBg,
                            radius = cell * 0.11f,
                            center = Offset(px + state.partyFacing.dx * cell * 0.20f, py + state.partyFacing.dy * cell * 0.20f)
                        )
                    }
                }

                if (pins.isNotEmpty()) {
                    val pinSummary = pins.entries.joinToString(" · ") { (k, v) -> "$v ($k)" }
                    Text(
                        text = "Pins: $pinSummary",
                        color = tokens.accentPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    "Tap any explored tile to pin or clear a marker. Gold: Party / Stairs / Pin · Blue: Up / Fountain · Green: Altar · Cyan: Mirror / Plaque · Red: Pit / Foe",
                    color = tokens.textMuted,
                    fontSize = 10.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = tokens.accentPrimary)
            }
        }
    )
}
