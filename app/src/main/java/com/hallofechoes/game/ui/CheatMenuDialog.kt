package com.hallofechoes.game.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.CheatConfig

/**
 * Hidden "Forbidden Echoes" cheat and testing scroll unlocked via 5 taps on the Settings
 * version seal; toggles god mode, infinite resources, reveal secrets, and party restoration.
 */
@Composable
fun CheatMenuDialog(
    cheats: CheatConfig,
    onUpdate: ((CheatConfig) -> CheatConfig) -> Unit,
    onRestoreParty: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens

    AncientScrollDialog(
        title = "Arcane Cheat Menu (${cheats.activeCount} active)",
        onDismiss = onDismiss,
        footerActions = {
            WaxSealButton(
                label = "Reset All",
                primary = false,
                onClick = { onUpdate { CheatConfig() } }
            )
            WaxSealButton(
                label = "Done",
                primary = true,
                onClick = onDismiss
            )
        }
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CheatToggleRow("God Mode", "Immune to monster & pit damage", cheats.godMode) {
                    onUpdate { c -> c.copy(godMode = it) }
                }
                CheatToggleRow("Infinite Mana", "Spells cost 0 mana", cheats.infiniteMana) {
                    onUpdate { c -> c.copy(infiniteMana = it) }
                }
                CheatToggleRow("Infinite Stamina", "Zero stamina drain on strikes", cheats.infiniteStamina) {
                    onUpdate { c -> c.copy(infiniteStamina = it) }
                }
                CheatToggleRow("No Hunger / Thirst", "Freeze food & water meters", cheats.noSurvivalDecay) {
                    onUpdate { c -> c.copy(noSurvivalDecay = it) }
                }
                CheatToggleRow("Eternal Torchlight", "Max dungeon brightness", cheats.fullBright) {
                    onUpdate { c -> c.copy(fullBright = it) }
                }
                CheatToggleRow("Rapid Strike", "Remove weapon cooldowns", cheats.rapidAttack) {
                    onUpdate { c -> c.copy(rapidAttack = it) }
                }
                CheatToggleRow("5x Skill XP Boost", "Fast skill-by-use progression", cheats.boostedXp) {
                    onUpdate { c -> c.copy(boostedXp = it) }
                }
                CheatToggleRow("Skeleton Key", "Tap any door or lock to open", cheats.skeletonKey) {
                    onUpdate { c -> c.copy(skeletonKey = it) }
                }
                CheatToggleRow("Reveal Secrets", "Highlight illusory walls & pits", cheats.revealSecrets) {
                    onUpdate { c -> c.copy(revealSecrets = it) }
                }

                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onRestoreParty,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Full Party Heal & Restore")
                }
            }
    }
}

@Composable
private fun CheatToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = tokens.textPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(subtitle, fontSize = 12.sp, color = tokens.textMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
