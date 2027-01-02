package com.hallofechoes.game.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.*

@Composable
fun ChampionInventoryDialog(
    champion: Champion,
    partyMembers: List<Pair<Int, String>> = emptyList(),
    onEquip: (Int) -> Unit,
    onUnequip: (EquipmentSlot) -> Unit,
    onConsume: (Int) -> Unit,
    onThrow: (Int) -> Unit,
    onDrop: (Int) -> Unit,
    onTransfer: (backpackIndex: Int, targetChampIndex: Int) -> Unit = { _, _ -> },
    onForgeUpgrade: (EquipmentSlot) -> Unit = {},
    onDismiss: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val art = LocalArtBank.current
    val portraitBmp = art.portrait(champion.name)
    val deadFilter = if (champion.isAlive) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.modalCard,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (portraitBmp != null) {
                    Image(
                        bitmap = portraitBmp,
                        contentDescription = champion.name,
                        contentScale = ContentScale.Fit,
                        colorFilter = deadFilter,
                        modifier = Modifier.size(48.dp)
                    )
                }
                Column {
                    val badge = if (champion.reincarnated) " [Reincarnated]" else ""
                    Text("${champion.name} — ${champion.title}$badge", color = tokens.accentPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    val loadText = String.format("%.1f / %.1f kg%s", champion.totalLoadKg(), champion.maxCarryKg(), if (champion.isOverburdened()) " (HEAVY)" else "")
                    Text("DEF ${champion.totalDefense()}  •  Load $loadText", fontSize = 12.sp, color = tokens.textMuted)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("HP ${champion.hp}/${champion.maxHp}  •  STA ${champion.stamina}/${champion.maxStamina}  •  MP ${champion.mana}/${champion.maxMana}", color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("STR ${champion.strength}  •  DEX ${champion.dexterity}  •  WIS ${champion.wisdom}  •  VIT ${champion.vitality}", color = tokens.textPrimary, fontSize = 11.sp)
                val needsSustenance = champion.isAlive && (champion.food < 200 || champion.water < 200)
                Text(
                    text = "Anti-Magic ${champion.antiMagic}  •  Anti-Fire ${champion.antiFire}  •  Food ${champion.food}/1024  •  Water ${champion.water}/1024",
                    color = if (needsSustenance) tokens.runeSol else tokens.textMuted,
                    fontSize = 11.sp,
                    fontWeight = if (needsSustenance) FontWeight.SemiBold else FontWeight.Normal
                )

                if (champion.isAlive && champion.poisonTicks > 0) {
                    Text(
                        text = "Status: Poisoned (cast Purify or Sanctuary Mend)",
                        color = tokens.runeKai,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (champion.wounds.isNotEmpty()) {
                    Text(
                        text = "Wounds: ${champion.wounds.joinToString(", ") { it.name }}",
                        color = tokens.danger,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = "Skills: FTR ${champion.skillLevel(SkillClass.FIGHTER)} • NIN ${champion.skillLevel(SkillClass.NINJA)} • PRI ${champion.skillLevel(SkillClass.PRIEST)} • WIZ ${champion.skillLevel(SkillClass.WIZARD)}",
                    color = tokens.accentSecondary,
                    fontSize = 12.sp
                )

                val topSubSkills = champion.hiddenSkillXp.entries
                    .filter { it.value > 0L }
                    .sortedByDescending { it.value }
                    .take(4)
                if (topSubSkills.isNotEmpty()) {
                    val subText = topSubSkills.joinToString(" • ") { (skill, xp) ->
                        "${skill.name.lowercase().replaceFirstChar { c -> c.uppercase() }} (${xp}xp)"
                    }
                    Text(
                        text = "Specialties: $subText",
                        color = tokens.textMuted,
                        fontSize = 11.sp
                    )
                }

                HorizontalDivider(color = tokens.borderColor)
                Text("Equipped Gear", color = tokens.accentPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                for (slot in EquipmentSlot.entries) {
                    val equipped = champion.equippedItem(slot)
                    val itemArt = equipped?.let { art.itemSprite(it) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (itemArt != null) {
                                Image(
                                    bitmap = itemArt.bitmap,
                                    contentDescription = equipped.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text("${slot.name}: ${equipped?.name ?: "Empty"}", color = tokens.textPrimary, fontSize = 12.sp)
                        }
                        if (equipped != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (GameEngine.canForgeUpgrade(champion, slot)) {
                                    TextButton(onClick = { onForgeUpgrade(slot) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                        Text("Forge +${equipped.upgradeLevel + 1}", color = tokens.accentPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                TextButton(onClick = { onUnequip(slot) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                    Text("Stow", color = tokens.accentSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = tokens.borderColor)
                Text("Backpack (${champion.backpack.size})", color = tokens.accentPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                if (champion.backpack.isEmpty()) {
                    Text("Backpack is empty.", fontSize = 12.sp, color = tokens.textMuted)
                } else {
                    champion.backpack.forEachIndexed { idx, item ->
                        val itemArt = art.itemSprite(item)
                        val equipDelta = GameEngine.equipDeltaSummary(champion, item)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (itemArt != null) {
                                        Image(
                                            bitmap = itemArt.bitmap,
                                            contentDescription = item.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Column {
                                        Text(item.name, color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        val deltaSuffix = if (equipDelta != null) " • $equipDelta" else ""
                                        Text(
                                            "${item.category.name} • ${item.weightKg} kg$deltaSuffix",
                                            fontSize = 11.sp,
                                            color = if (equipDelta != null && equipDelta.contains("+")) tokens.accentSecondary else tokens.textMuted
                                        )
                                    }
                                }
                                if (item.category in setOf(ItemCategory.FOOD, ItemCategory.WATER, ItemCategory.POTION)) {
                                    TextButton(onClick = { onConsume(idx) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                        Text("Use", color = tokens.success, fontSize = 11.sp)
                                    }
                                } else if (GameEngine.isEquippable(item)) {
                                    TextButton(onClick = { onEquip(idx) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                        Text("Equip", color = tokens.accentSecondary, fontSize = 11.sp)
                                    }
                                }
                                TextButton(onClick = { onThrow(idx) }, contentPadding = PaddingValues(horizontal = 5.dp)) {
                                    Text("Throw", color = tokens.accentPrimary, fontSize = 11.sp)
                                }
                                TextButton(onClick = { onDrop(idx) }, contentPadding = PaddingValues(horizontal = 5.dp)) {
                                    Text("Drop", color = tokens.danger, fontSize = 11.sp)
                                }
                            }
                            if (partyMembers.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 36.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Pass:", color = tokens.textMuted, fontSize = 10.sp)
                                    partyMembers.forEach { (targetIdx, targetName) ->
                                        TextButton(
                                            onClick = { onTransfer(idx, targetIdx) },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text(targetName, color = tokens.accentPrimary, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = tokens.accentPrimary) }
        }
    )
}
