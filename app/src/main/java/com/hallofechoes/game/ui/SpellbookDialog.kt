package com.hallofechoes.game.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.*

@Composable
fun SpellbookDialog(
    caster: Champion,
    infiniteMana: Boolean,
    onQueueSpell: (powerRune: String, sequence: List<String>) -> Unit,
    onCastSpell: (powerRune: String, sequence: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedPower by remember { mutableStateOf("SOL") }
    var selectedSchool by remember { mutableStateOf<SkillClass?>(null) }

    val hasFlask = caster.hasEmptyFlask()
    val filteredSpells = remember(selectedSchool) {
        if (selectedSchool == null) RuneMagic.spellBook
        else RuneMagic.spellBook.filter { it.school == selectedSchool }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1D24),
        title = {
            Column {
                Text(
                    "Arcane Grimoire",
                    color = Color(0xFFFFD166),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    "${caster.name} · MP ${caster.mana}/${caster.maxMana} · ${if (hasFlask) "Empty Flask Ready" else "No Empty Flask"}",
                    color = Color(0xFF9FB0C7),
                    fontSize = 12.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Power Tier Selector
                Text("Power Tier", color = Color(0xFFDCE2EC), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RuneRow.POWER.runes.forEach { rune ->
                        val active = rune == selectedPower
                        FilledTonalButton(
                            onClick = { selectedPower = rune },
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (active) Color(0xFF3E5C8A) else Color(0xFF252A34),
                                contentColor = if (active) Color(0xFFFFD166) else Color(0xFFDCE2EC)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                        ) {
                            Text(rune, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }

                // School Filter Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SchoolFilterChip("All (${RuneMagic.spellBook.size})", selectedSchool == null, Modifier.weight(1f)) {
                        selectedSchool = null
                    }
                    SchoolFilterChip("Wizard", selectedSchool == SkillClass.WIZARD, Modifier.weight(1f)) {
                        selectedSchool = SkillClass.WIZARD
                    }
                    SchoolFilterChip("Priest", selectedSchool == SkillClass.PRIEST, Modifier.weight(1f)) {
                        selectedSchool = SkillClass.PRIEST
                    }
                }

                // Spell List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filteredSpells.forEach { spell ->
                        val cost = if (infiniteMana) 0 else RuneMagic.manaCost(selectedPower, spell)
                        val canAfford = caster.isAlive && caster.mana >= cost && (!spell.requiresEmptyFlask || hasFlask)
                        val runeLine = (listOf(selectedPower) + spell.sequence).joinToString(" · ")

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF222733)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        spell.name,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        "${cost} MP",
                                        color = if (caster.mana >= cost) Color(0xFF6BB5FF) else Color(0xFFFF6B6B),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    text = buildString {
                                        append(runeLine)
                                        append("  [")
                                        append(spell.school.name.lowercase().replaceFirstChar { it.uppercase() })
                                        if (spell.requiresEmptyFlask) append(" · Flask")
                                        append("]")
                                    },
                                    color = Color(0xFFFFD166),
                                    fontSize = 11.sp
                                )
                                Text(
                                    spell.description,
                                    color = Color(0xFFB5C0D0),
                                    fontSize = 11.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            onQueueSpell(selectedPower, spell.sequence)
                                            onDismiss()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp)
                                    ) {
                                        Text("Queue", fontSize = 11.sp)
                                    }
                                    Button(
                                        onClick = {
                                            onCastSpell(selectedPower, spell.sequence)
                                            onDismiss()
                                        },
                                        enabled = canAfford,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp)
                                    ) {
                                        Text(
                                            if (spell.requiresEmptyFlask && !hasFlask) "Need Flask" else "Cast",
                                            fontSize = 11.sp
                                        )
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
                Text("Close", color = Color(0xFFFFD166))
            }
        }
    )
}

@Composable
private fun SchoolFilterChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (selected) Color(0xFF3E5C8A) else Color(0xFF252A34),
            contentColor = if (selected) Color.White else Color(0xFFB5C0D0)
        ),
        modifier = modifier.height(30.dp)
    ) {
        Text(label, fontSize = 11.sp, maxLines = 1)
    }
}
