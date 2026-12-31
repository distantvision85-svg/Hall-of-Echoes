package com.hallofechoes.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.Champion
import com.hallofechoes.game.engine.ChampionRoster
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.SkillClass

@Composable
fun HallOfChampionsDialog(
    currentParty: List<Champion>,
    onRecruit: (championId: String, reincarnate: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val art = LocalArtBank.current
    val partyNames = currentParty.map { it.name.lowercase() }.toSet()
    val partyFull = currentParty.size >= GameEngine.MAX_PARTY_SIZE

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.modalCard,
        title = {
            Column {
                Text(
                    text = "Hall of Champions (${ChampionRoster.ALL_CHAMPIONS.size})",
                    color = tokens.accentPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    text = "Party ${currentParty.size}/${GameEngine.MAX_PARTY_SIZE} • Resurrect keeps skills; Reincarnate resets skills for +10 HP, +8 STA, +4 stats.",
                    color = tokens.textMuted,
                    fontSize = 11.sp
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ChampionRoster.ALL_CHAMPIONS, key = { it.id }) { champ ->
                    val inParty = champ.name.lowercase() in partyNames
                    val portraitBmp = art.portrait(champ.name)
                    val weaponName = champ.rightHand?.name ?: "Unarmed"
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (inParty) tokens.activeRowBg else tokens.surfaceBg
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (inParty) tokens.accentPrimary else tokens.borderColor
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (portraitBmp != null) {
                                    Image(
                                        bitmap = portraitBmp,
                                        contentDescription = champ.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(48.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${champ.name} — ${champ.title}",
                                        color = tokens.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "HP ${champ.maxHp} • STA ${champ.maxStamina} • MP ${champ.maxMana} • $weaponName",
                                        color = tokens.accentSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "STR ${champ.strength}  DEX ${champ.dexterity}  WIS ${champ.wisdom}  VIT ${champ.vitality}  AM ${champ.antiMagic}  AF ${champ.antiFire}",
                                        color = tokens.textMuted,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "FTR ${champ.skillLevel(SkillClass.FIGHTER)} • NIN ${champ.skillLevel(SkillClass.NINJA)} • PRI ${champ.skillLevel(SkillClass.PRIEST)} • WIZ ${champ.skillLevel(SkillClass.WIZARD)}",
                                        color = tokens.textMuted,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (inParty) {
                                Text(
                                    text = "Currently in Party",
                                    color = tokens.success,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onRecruit(champ.id, false) },
                                        enabled = !partyFull,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text("Resurrect", fontSize = 12.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { onRecruit(champ.id, true) },
                                        enabled = !partyFull,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text("Reincarnate", fontSize = 12.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = tokens.accentPrimary)
            }
        }
    )
}
