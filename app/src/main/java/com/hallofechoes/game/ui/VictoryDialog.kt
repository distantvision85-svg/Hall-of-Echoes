package com.hallofechoes.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.GameState
import com.hallofechoes.game.engine.Item
import com.hallofechoes.game.engine.ItemCategory
import com.hallofechoes.game.engine.RunRecords
import com.hallofechoes.game.engine.SkillClass

/**
 * Post-sanctum victory scroll summarizing expedition statistics and offering New Game+ or
 * descent into the endless Echoing Abyss.
 */
@Composable
fun VictoryDialog(
    state: GameState,
    runRecords: RunRecords = RunRecords(),
    onContinueExploring: () -> Unit,
    onStartNewGamePlus: () -> Unit = {},
    onEnterEchoingAbyss: () -> Unit = {},
    onReturnToTitle: () -> Unit
) {
    val bp = LocalUiBlueprint.current
    val tokens = bp.tokens
    val art = LocalArtBank.current
    val touchH = bp.layout.minTouchTargetDp.dp

    val crownBitmap = art.itemSprite(
        Item(
            id = "relic_echo_crown",
            name = "Crown of Echoes",
            category = ItemCategory.MISC,
            weightKg = 1.2f
        )
    )?.bitmap
    val stats = GameEngine.expeditionStats(state)

    Dialog(
        onDismissRequest = onContinueExploring,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AncientScrollSurface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 660.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (crownBitmap != null) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.elevatedSurfaceBg)
                            .border(1.5.dp, tokens.accentPrimary, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = crownBitmap,
                            contentDescription = "Crown of Echoes",
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.Medium,
                            modifier = Modifier.size(58.dp)
                        )
                    }
                }

                Text(
                    text = "VICTORY",
                    color = tokens.accentPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "You have shattered the Echo Sanctum and claimed the Crown of Echoes.",
                    color = tokens.textPrimary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )

                // Expedition Summary Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VictoryStatCard(
                        label = "Monsters Slain",
                        value = "${stats.monstersSlain}",
                        modifier = Modifier.weight(1f)
                    )
                    VictoryStatCard(
                        label = "Lore Plaques",
                        value = "${stats.plaquesDiscovered}/${stats.plaquesTotal}",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VictoryStatCard(
                        label = "Floors Explored",
                        value = "${stats.levelsVisited}/${stats.totalLevels}",
                        modifier = Modifier.weight(1f)
                    )
                    VictoryStatCard(
                        label = "Survivors",
                        value = "${stats.survivors}/${stats.partySize}",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Party Honor Roll
                if (state.champions.isNotEmpty()) {
                    Text(
                        text = "CHAMPIONS OF THE EXPEDITION",
                        color = tokens.bronzeTrim,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.champions.forEach { champ ->
                            val topSkill = SkillClass.entries.maxByOrNull { champ.skillLevel(it) } ?: SkillClass.FIGHTER
                            val topLvl = champ.skillLevel(topSkill)
                            val rankText = if (topLvl > 0) {
                                "${champ.skillRankLabel(topLvl)} ${topSkill.name.lowercase().replaceFirstChar { it.uppercase() }}"
                            } else {
                                champ.title
                            }
                            val portrait = art.portrait(champ.name)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(tokens.elevatedSurfaceBg)
                                    .border(
                                        1.dp,
                                        if (champ.isAlive) tokens.bronzeTrim else tokens.danger,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (portrait != null) {
                                    Image(
                                        bitmap = portrait,
                                        contentDescription = champ.name,
                                        contentScale = ContentScale.Crop,
                                        filterQuality = FilterQuality.Medium,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = champ.name,
                                        color = if (champ.isAlive) tokens.textPrimary else tokens.danger,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (champ.isAlive) rankText else "Fallen in the Halls",
                                        color = tokens.textMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "HP ${champ.hp}/${champ.maxHp}",
                                    color = if (champ.isAlive) tokens.success else tokens.danger,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // All-Time Expedition Records Plaque
                if (runRecords.totalVictories > 0) {
                    val bestCycle = if (runRecords.highestNgPlusCycle > 0) "NG+${runRecords.highestNgPlusCycle}" else "Standard"
                    val fastest = runRecords.bestClearTick?.let { "${it} ticks" } ?: "--"
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(tokens.surfaceBg)
                            .border(1.dp, tokens.bronzeTrim, RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "HALL OF RECORDS",
                            color = tokens.bronzeTrim,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Victories: ${runRecords.totalVictories} · Best Cycle: $bestCycle · Fastest: $fastest · Total Slain: ${runRecords.totalMonstersSlain}" + if (runRecords.deepestAbyssFloor >= 6) " · Deepest Abyss: F${runRecords.deepestAbyssFloor}" else "",
                            color = tokens.textPrimary,
                            fontSize = 11.sp
                        )
                    }
                }

                // Action Buttons
                Button(
                    onClick = onStartNewGamePlus,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.elevatedSurfaceBg,
                        contentColor = tokens.accentSecondary
                    ),
                    border = BorderStroke(1.5.dp, tokens.accentSecondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(touchH)
                ) {
                    Text(
                        text = "New Game+ (Cycle ${state.newGamePlusCycle + 1}) — Keep Party & Gear",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onEnterEchoingAbyss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.surfaceBg,
                        contentColor = tokens.accentSecondary
                    ),
                    border = BorderStroke(1.5.dp, tokens.accentSecondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(touchH)
                ) {
                    Text(
                        text = "Descend into Echoing Abyss (Endless)",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onContinueExploring,
                        border = BorderStroke(1.dp, tokens.bronzeTrim),
                        modifier = Modifier
                            .weight(1f)
                            .height(touchH)
                    ) {
                        Text(
                            text = "Keep Exploring",
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onReturnToTitle,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.accentPrimary,
                            contentColor = tokens.shellBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(touchH)
                    ) {
                        Text(
                            text = "Title Screen",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VictoryStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUiBlueprint.current.tokens
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tokens.surfaceBg)
            .border(1.dp, tokens.borderColor, RoundedCornerShape(8.dp))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = tokens.accentPrimary,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 18.sp
        )
        Text(
            text = label,
            color = tokens.textMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
