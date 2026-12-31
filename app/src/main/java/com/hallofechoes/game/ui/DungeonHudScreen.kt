package com.hallofechoes.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.RuneMagic
import com.hallofechoes.game.engine.SoundEvent

@Composable
fun DungeonHudScreen(viewModel: GameViewModel, onReturnToTitle: () -> Unit = {}) {
    val state by viewModel.state.collectAsState()
    val isMuted by viewModel.isMuted.collectAsState()
    val saveSlots by viewModel.saveSlots.collectAsState()
    val haptics = LocalHapticFeedback.current
    val nextRow = RuneMagic.nextRowFor(state.queuedRunes)

    var showCheatMenu by remember { mutableStateOf(false) }
    var showSpellbook by remember { mutableStateOf(false) }
    var showAutomap by remember { mutableStateOf(false) }
    var showSaveSlots by remember { mutableStateOf(false) }
    var inspectedChampIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(state.soundSeq) {
        if (state.soundSeq > 0L) {
            when (state.lastSoundEvent) {
                SoundEvent.HURT, SoundEvent.ATTACK, SoundEvent.SPELL ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                SoundEvent.SWITCH, SoundEvent.DOOR ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                else -> Unit
            }
        }
    }

    if (showCheatMenu) {
        CheatMenuDialog(
            cheats = state.cheats,
            onUpdate = { viewModel.updateCheats(it) },
            onRestoreParty = { viewModel.restorePartyFull() },
            onDismiss = { showCheatMenu = false }
        )
    }

    if (showSpellbook) {
        val caster = state.champions.getOrNull(state.activeCasterIndex.coerceIn(0, state.champions.lastIndex.coerceAtLeast(0)))
        if (caster != null) {
            SpellbookDialog(
                caster = caster,
                infiniteMana = state.cheats.infiniteMana,
                onQueueSpell = { power, seq -> viewModel.queueSpellRunes(power, seq) },
                onCastSpell = { power, seq -> viewModel.queueAndCastSpell(power, seq) },
                onDismiss = { showSpellbook = false }
            )
        }
    }

    if (showAutomap) {
        AutomapDialog(state = state, onDismiss = { showAutomap = false })
    }

    if (showSaveSlots) {
        SaveSlotsDialog(
            slots = saveSlots,
            onSaveSlot = { viewModel.saveToSlot(it) },
            onLoadSlot = { viewModel.loadFromSlot(it) },
            onDeleteSlot = { viewModel.deleteSlot(it) },
            onNewGame = { viewModel.startNewExpedition() },
            onDismiss = { showSaveSlots = false },
            onReturnToTitle = onReturnToTitle
        )
    }

    inspectedChampIndex?.let { idx ->
        state.champions.getOrNull(idx)?.let { champ ->
            ChampionInventoryDialog(
                champion = champ,
                onEquip = { viewModel.equipFromBackpack(idx, it) },
                onUnequip = { viewModel.unequipToBackpack(idx, it) },
                onConsume = { viewModel.consumeBackpackItem(idx, it) },
                onDrop = { viewModel.dropBackpackItem(idx, it) },
                onDismiss = { inspectedChampIndex = null }
            )
        }
    }

    val partyFallen = state.champions.isNotEmpty() && state.champions.none { it.isAlive }
    if (partyFallen) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = Color(0xFF1F1418),
            title = {
                Text("Your Party Has Fallen", color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Silence claims the Hall of Echoes. Load a saved slot or begin a fresh expedition.",
                    color = Color(0xFFDCE2EC),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.startNewExpedition() }) {
                    Text("New Expedition")
                }
            },
            dismissButton = {
                if (saveSlots.any { it.exists }) {
                    OutlinedButton(onClick = { showSaveSlots = true }) {
                        Text("Load Save")
                    }
                }
            }
        )
    }

    val mirrorAhead = GameEngine.facingMirror(state)
    val fountainAhead = GameEngine.facingFountain(state)
    val feetLoot = GameEngine.floorItemsAtParty(state)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121318))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Top Party Status Strip (supports up to 4 champions)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                    Column(Modifier.padding(6.dp)) {
                        Text(champ.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        Text("HP ${champ.hp}/${champ.maxHp}", color = Color(0xFFFF6B6B), fontSize = 10.sp)
                        Text("MP ${champ.mana}/${champ.maxMana}", color = Color(0xFF6BB5FF), fontSize = 10.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                            Button(
                                onClick = { viewModel.attack(idx) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) { Text("Hit", fontSize = 10.sp) }
                            OutlinedButton(
                                onClick = { inspectedChampIndex = idx },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) { Text("Bag", fontSize = 10.sp) }
                        }
                    }
                }
            }
        }

        // 2. First-Person 2.5D Viewport
        DungeonViewport(state = state, onInteract = { viewModel.interact() })

        // Contextual prompts
        if (mirrorAhead != null) {
            Button(
                onClick = { viewModel.interact() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Awaken Echo: ${mirrorAhead.champion.name} (${mirrorAhead.champion.title})")
            }
        }

        if (fountainAhead) {
            FilledTonalButton(
                onClick = { viewModel.interact() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Drink from Crystal Fountain (Restores Water & HP)")
            }
        }

        if (feetLoot.isNotEmpty()) {
            val firstLoot = feetLoot.first().item
            val extra = if (feetLoot.size > 1) " (+${feetLoot.size - 1} more)" else ""
            FilledTonalButton(
                onClick = { viewModel.pickupFloorItem() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Take: ${firstLoot.name}$extra")
            }
        }

        if (state.hasWon) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2514)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "VICTORY — Crown of Echoes Claimed! Keep exploring or save your party.",
                    color = Color(0xFFFFD166),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        // 3. Message Log + Active Spell Buff Badges
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = state.messageLog.lastOrNull().orEmpty(),
                color = Color(0xFFDCE2EC),
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            if (state.partyShieldTicks > 0 || state.trueSightTicks > 0) {
                val badges = buildList {
                    if (state.partyShieldTicks > 0) add("Ward +${state.partyShieldBonus}")
                    if (state.trueSightTicks > 0) add("Sight")
                }.joinToString(" · ")
                Text(
                    text = badges,
                    color = Color(0xFF5CE1E6),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                )
            }
        }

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

        // 5. Utility & Cast Bar (2 compact rows for clean ergonomics on all screens)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Button(
                onClick = { viewModel.castSpell() },
                enabled = state.queuedRunes.size >= 2,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    "Cast: ${state.queuedRunes.joinToString(" ").ifEmpty { "Runes" }}",
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            OutlinedButton(onClick = { showSpellbook = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("Tome", fontSize = 11.sp)
            }
            OutlinedButton(onClick = { viewModel.clearRunes() }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("Clr", fontSize = 11.sp)
            }
            OutlinedButton(onClick = { showAutomap = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("Map", fontSize = 11.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OutlinedButton(
                onClick = { viewModel.toggleSleep() },
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (state.isSleeping) "Wake" else "Camp", fontSize = 11.sp)
            }
            OutlinedButton(
                onClick = { showCheatMenu = true },
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                val badge = if (state.cheats.activeCount > 0) " (${state.cheats.activeCount})" else ""
                Text("Cheats$badge", fontSize = 11.sp)
            }
            OutlinedButton(
                onClick = { viewModel.toggleMute() },
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isMuted) "Muted" else "SFX", fontSize = 11.sp)
            }
            OutlinedButton(
                onClick = { showSaveSlots = true },
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Saves", fontSize = 11.sp)
            }
        }

        // 6. Classic 6-Button Movement Pad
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
