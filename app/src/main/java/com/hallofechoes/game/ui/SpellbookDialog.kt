package com.hallofechoes.game.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.*

@Composable
fun SpellbookDialog(
    caster: Champion,
    infiniteMana: Boolean,
    quickCastSpells: List<String> = emptyList(),
    onQueueSpell: (powerRune: String, sequence: List<String>) -> Unit,
    onCastSpell: (powerRune: String, sequence: List<String>) -> Unit,
    onPinQuickCast: (slotIndex: Int, spellName: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val bp = LocalUiBlueprint.current
    val tokens = bp.tokens
    val touchH = bp.layout.minTouchTargetDp.dp

    var selectedPower by remember { mutableStateOf("SOL") }
    var selectedSchool by remember { mutableStateOf<SkillClass?>(null) }

    val hasFlask = caster.hasEmptyFlask()
    val filteredSpells = remember(selectedSchool) {
        if (selectedSchool == null) RuneMagic.spellBook
        else RuneMagic.spellBook.filter { it.school == selectedSchool }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.modalCard,
        title = {
            Column {
                Text(
                    "Arcane Grimoire",
                    color = tokens.accentPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    "${caster.name} · MP ${caster.mana}/${caster.maxMana} · ${if (hasFlask) "Empty Flask Ready" else "No Empty Flask"}",
                    color = tokens.textMuted,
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
                Text("Power Tier", color = tokens.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RuneRow.POWER.runes.chunked(3).forEach { rowRunes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowRunes.forEach { rune ->
                                val active = rune == selectedPower
                                FilledTonalButton(
                                    onClick = { selectedPower = rune },
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = if (active) tokens.tabActiveBg else tokens.buttonFill,
                                        contentColor = if (active) tokens.accentPrimary else tokens.textPrimary
                                    ),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text(rune, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }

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
                            colors = CardDefaults.cardColors(containerColor = tokens.elevatedSurfaceBg),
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
                                    Text(spell.name, color = tokens.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        "${cost} MP",
                                        color = if (caster.mana >= cost) tokens.manaAccent else tokens.danger,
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
                                    color = tokens.accentPrimary,
                                    fontSize = 11.sp
                                )
                                Text(spell.description, color = tokens.textMuted, fontSize = 11.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            onQueueSpell(selectedPower, spell.sequence)
                                            onDismiss()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier.weight(1f).height(touchH)
                                    ) {
                                        Text("Queue", fontSize = 12.sp)
                                    }
                                    Button(
                                        onClick = {
                                            onCastSpell(selectedPower, spell.sequence)
                                            onDismiss()
                                        },
                                        enabled = canAfford,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier.weight(1f).height(touchH)
                                    ) {
                                        Text(
                                            if (spell.requiresEmptyFlask && !hasFlask) "Need Flask" else "Cast",
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    (0 until 3).forEach { slotIdx ->
                                        val pinnedHere = quickCastSpells.getOrNull(slotIdx) == spell.name
                                        FilledTonalButton(
                                            onClick = { onPinQuickCast(slotIdx, spell.name) },
                                            contentPadding = PaddingValues(horizontal = 4.dp),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = if (pinnedHere) tokens.tabActiveBg else tokens.buttonFill,
                                                contentColor = if (pinnedHere) tokens.accentPrimary else tokens.textMuted
                                            ),
                                            modifier = Modifier.weight(1f).height(34.dp)
                                        ) {
                                            Text(
                                                text = if (pinnedHere) "Slot ${slotIdx + 1} ★" else "Pin ${slotIdx + 1}",
                                                fontSize = 10.sp,
                                                maxLines = 1
                                            )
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
            TextButton(onClick = onDismiss) {
                Text("Close", color = tokens.accentPrimary)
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
    val tokens = LocalUiBlueprint.current.tokens
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 6.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (selected) tokens.tabActiveBg else tokens.buttonFill,
            contentColor = if (selected) tokens.accentPrimary else tokens.textMuted
        ),
        modifier = modifier.height(40.dp)
    ) {
        Text(label, fontSize = 11.sp, maxLines = 1)
    }
}
