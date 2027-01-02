package com.hallofechoes.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.GameState

@Composable
fun BestiaryDialog(
    state: GameState,
    onDismiss: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val art = LocalArtBank.current
    val entries = GameEngine.bestiaryEntries(state)
    val discoveredCount = entries.count { it.discovered }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = tokens.modalCard,
            border = BorderStroke(2.dp, tokens.bronzeTrim),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "MONSTER BESTIARY",
                            color = tokens.accentPrimary,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "$discoveredCount/${entries.size} species catalogued · ${state.monstersSlain} total slain",
                            color = tokens.textMuted,
                            fontSize = 11.sp
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = tokens.textMuted, fontSize = 12.sp)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    entries.forEach { entry ->
                        val sprite = art.monsterSprite(entry.kind)?.bitmap
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(tokens.elevatedSurfaceBg)
                                .border(
                                    1.dp,
                                    if (entry.discovered) tokens.bronzeTrim else tokens.borderColor,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(tokens.surfaceBg)
                                    .border(1.dp, tokens.borderColor, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (sprite != null && entry.discovered) {
                                    Image(
                                        bitmap = sprite,
                                        contentDescription = entry.name,
                                        contentScale = ContentScale.Fit,
                                        filterQuality = FilterQuality.Medium,
                                        modifier = Modifier.size(46.dp)
                                    )
                                } else {
                                    Text(
                                        text = "?",
                                        color = tokens.textMuted,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 20.sp
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (entry.discovered) entry.name else "Unknown Horror",
                                        color = if (entry.discovered) tokens.textPrimary else tokens.textMuted,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Slain: ${entry.defeatedCount}",
                                        color = if (entry.defeatedCount > 0) tokens.accentPrimary else tokens.textMuted,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    text = if (entry.discovered) {
                                        "${entry.habitat} · HP ${entry.baseHp} · ATK ${entry.baseAtk}"
                                    } else {
                                        "Habitat: ${entry.habitat}"
                                    },
                                    color = tokens.accentSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (entry.discovered) {
                                    Text(
                                        text = GameEngine.elementalProfileText(entry.kind),
                                        color = tokens.accentPrimary,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.sp
                                    )
                                }
                                Text(
                                    text = if (entry.discovered) {
                                        entry.tactic
                                    } else {
                                        "Descend further or defeat this foe to unlock tactical notes."
                                    },
                                    color = tokens.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
