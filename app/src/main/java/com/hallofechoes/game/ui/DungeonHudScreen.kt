package com.hallofechoes.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.RuneMagic

@Composable
fun DungeonHudScreen(viewModel: GameViewModel) {
    val state by viewModel.state.collectAsState()
    val nextRow = RuneMagic.nextRowFor(state.queuedRunes)
    var showCheatMenu by remember { mutableStateOf(false) }

    if (showCheatMenu) {
        CheatMenuDialog(
            cheats = state.cheats,
            onUpdate = { viewModel.updateCheats(it) },
            onRestoreParty = { viewModel.restorePartyFull() },
            onDismiss = { showCheatMenu = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121318))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Top Party Status Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            state.champions.forEachIndexed { idx, champ ->
                val isSelected = idx == state.activeCasterIndex
                Card(
                    onClick = { viewModel.selectCaster(idx) },
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) Color(0xFF28354A) else Color(0xFF1E2028)
                    )
                ) {
                    Column(Modifier.padding(8.dp)) {
                        Text(champ.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("HP ${champ.hp}/${champ.maxHp}", color = Color(0xFFFF6B6B), fontSize = 11.sp)
                        Text("MP ${champ.mana}/${champ.maxMana}", color = Color(0xFF6BB5FF), fontSize = 11.sp)
                        Button(
                            onClick = { viewModel.attack(idx) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text("Strike", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // 2. First-Person 2.5D Viewport
        DungeonViewport(state = state, onInteract = { viewModel.interact() })

        // 3. Message Log
        Text(
            text = state.messageLog.lastOrNull().orEmpty(),
            color = Color(0xFFDCE2EC),
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        // 4. Rune Spellcaster Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            (nextRow?.runes ?: emptyList()).forEach { rune ->
                FilledTonalButton(
                    onClick = { viewModel.tapRune(rune) },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(rune, fontSize = 11.sp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = { viewModel.castSpell() },
                enabled = state.queuedRunes.size >= 2,
                modifier = Modifier.weight(1f)
            ) {
                Text("Cast: ${state.queuedRunes.joinToString(" ").ifEmpty { "Runes" }}", fontSize = 12.sp)
            }
            OutlinedButton(onClick = { viewModel.clearRunes() }) { Text("Clear", fontSize = 12.sp) }
            OutlinedButton(onClick = { showCheatMenu = true }) {
                val badge = if (state.cheats.activeCount > 0) " (${state.cheats.activeCount})" else ""
                Text("Cheats$badge", fontSize = 12.sp)
            }
            OutlinedButton(onClick = { viewModel.saveGame() }) { Text("Save", fontSize = 12.sp) }
        }

        // 5. Classic 6-Button Movement Pad
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { viewModel.turnLeft() }, modifier = Modifier.weight(1f)) { Text("Turn L") }
                Button(onClick = { viewModel.moveForward() }, modifier = Modifier.weight(1f)) { Text("Forward") }
                Button(onClick = { viewModel.turnRight() }, modifier = Modifier.weight(1f)) { Text("Turn R") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { viewModel.strafeLeft() }, modifier = Modifier.weight(1f)) { Text("Left") }
                Button(onClick = { viewModel.moveBackward() }, modifier = Modifier.weight(1f)) { Text("Back") }
                Button(onClick = { viewModel.strafeRight() }, modifier = Modifier.weight(1f)) { Text("Right") }
            }
        }
    }
}
