package com.hallofechoes.game.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.*

@Composable
fun ChampionInventoryDialog(
    champion: Champion,
    onEquip: (Int) -> Unit,
    onUnequip: (EquipmentSlot) -> Unit,
    onConsume: (Int) -> Unit,
    onDrop: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("${champion.name} — ${champion.title}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                val loadText = String.format("%.1f / %.1f kg%s", champion.totalLoadKg(), champion.maxCarryKg(), if (champion.isOverburdened()) " (HEAVY)" else "")
                Text("DEF ${champion.totalDefense()}  •  Load $loadText", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                // Vitals & Survival
                Text("HP ${champion.hp}/${champion.maxHp}  •  STA ${champion.stamina}/${champion.maxStamina}  •  MP ${champion.mana}/${champion.maxMana}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("Food ${champion.food}/1024  •  Water ${champion.water}/1024", fontSize = 12.sp)

                if (champion.wounds.isNotEmpty()) {
                    Text(
                        text = "Wounds: ${champion.wounds.joinToString(", ") { it.name }}",
                        color = Color(0xFFFF6B6B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // 4 Skill Ranks
                Text(
                    text = "Skills: FTR ${champion.skillLevel(SkillClass.FIGHTER)} • NIN ${champion.skillLevel(SkillClass.NINJA)} • PRI ${champion.skillLevel(SkillClass.PRIEST)} • WIZ ${champion.skillLevel(SkillClass.WIZARD)}",
                    fontSize = 12.sp
                )

                HorizontalDivider()
                Text("Equipped Gear", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                for (slot in EquipmentSlot.entries) {
                    val equipped = champion.equippedItem(slot)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${slot.name}: ${equipped?.name ?: "Empty"}", fontSize = 12.sp, modifier = Modifier.weight(1f))
                        if (equipped != null) {
                            TextButton(onClick = { onUnequip(slot) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                Text("Stow", fontSize = 11.sp)
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text("Backpack (${champion.backpack.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                if (champion.backpack.isEmpty()) {
                    Text("Backpack is empty.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    champion.backpack.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text("${item.category.name} • ${item.weightKg} kg", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (item.category in setOf(ItemCategory.FOOD, ItemCategory.WATER, ItemCategory.POTION)) {
                                TextButton(onClick = { onConsume(idx) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                    Text("Use", fontSize = 11.sp)
                                }
                            } else if (GameEngine.isEquippable(item)) {
                                TextButton(onClick = { onEquip(idx) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                    Text("Equip", fontSize = 11.sp)
                                }
                            }
                            TextButton(onClick = { onDrop(idx) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                Text("Drop", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
