package com.hallofechoes.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.ChampionMirror
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.RuneMagic
import com.hallofechoes.game.engine.SoundEvent

@Composable
fun DungeonHudScreen(viewModel: GameViewModel, onReturnToTitle: () -> Unit = {}) {
    val bp = LocalUiBlueprint.current
    val art = LocalArtBank.current
    val tokens = bp.tokens
    val touchH = bp.layout.minTouchTargetDp.dp
    val gap = bp.layout.minControlGapDp.dp

    val state by viewModel.state.collectAsState()
    val isMuted by viewModel.isMuted.collectAsState()
    val saveSlots by viewModel.saveSlots.collectAsState()
    val haptics = LocalHapticFeedback.current
    val nextRow = RuneMagic.nextRowFor(state.queuedRunes)

    var showCheatMenu by remember { mutableStateOf(false) }
    var showSpellbook by remember { mutableStateOf(false) }
    var showAutomap by remember { mutableStateOf(false) }
    var showSaveSlots by remember { mutableStateOf(false) }
    var showHallOfChampions by remember { mutableStateOf(false) }
    var pendingMirror by remember { mutableStateOf<ChampionMirror?>(null) }
    var inspectedChampIndex by remember { mutableStateOf<Int?>(null) }

    val activeIdx = state.activeCasterIndex.coerceIn(0, state.champions.lastIndex.coerceAtLeast(0))
    val activeChamp = state.champions.getOrNull(activeIdx)
    val weaponActions = remember(activeChamp?.rightHand?.id, activeChamp?.rightHand?.name) {
        activeChamp?.let { GameEngine.availableActions(it) } ?: emptyList()
    }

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

    if (showSpellbook && activeChamp != null) {
        SpellbookDialog(
            caster = activeChamp,
            infiniteMana = state.cheats.infiniteMana,
            onQueueSpell = { power, seq -> viewModel.queueSpellRunes(power, seq) },
            onCastSpell = { power, seq -> viewModel.queueAndCastSpell(power, seq) },
            onDismiss = { showSpellbook = false }
        )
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

    if (showHallOfChampions) {
        HallOfChampionsDialog(
            currentParty = state.champions,
            onRecruit = { champId, reincarnate ->
                viewModel.recruitRosterChampion(champId, reincarnate)
            },
            onDismiss = { showHallOfChampions = false }
        )
    }

    pendingMirror?.let { mirror ->
        val mChamp = mirror.champion
        AlertDialog(
            onDismissRequest = { pendingMirror = null },
            containerColor = tokens.modalCard,
            title = {
                Text(
                    "Echo Mirror: ${mChamp.name}",
                    color = tokens.accentPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${mChamp.title} — HP ${mChamp.maxHp} • STA ${mChamp.maxStamina} • MP ${mChamp.maxMana}", color = tokens.textPrimary, fontSize = 13.sp)
                    Text("Resurrect keeps their starting skills. Reincarnate resets skills to 0 in exchange for +10 HP, +8 STA, and +4 to all attributes.", color = tokens.textMuted, fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.recruitMirrorChampion(mirror.id, reincarnate = false)
                    pendingMirror = null
                }) {
                    Text("Resurrect")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    viewModel.recruitMirrorChampion(mirror.id, reincarnate = true)
                    pendingMirror = null
                }) {
                    Text("Reincarnate")
                }
            }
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
            containerColor = tokens.modalCard,
            title = {
                Text("Your Party Has Fallen", color = tokens.danger, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Silence claims the Hall of Echoes. Load a saved slot or begin a fresh expedition.",
                    color = tokens.textPrimary,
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
            .background(tokens.shellBg)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        // 1. Selectable Party Strip (clean >= 56dp tap targets, zero cramped mini-buttons)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            state.champions.forEachIndexed { idx, champ ->
                val isSelected = idx == activeIdx
                val hpFrac = (champ.hp.toFloat() / champ.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                val mpFrac = (champ.mana.toFloat() / champ.maxMana.coerceAtLeast(1)).coerceIn(0f, 1f)
                Card(
                    onClick = { viewModel.selectCaster(idx) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) tokens.accentPrimary else tokens.borderColor
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) tokens.activeRowBg else tokens.surfaceBg
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val portraitBmp = art.portrait(champ.name)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (portraitBmp != null) {
                                Image(
                                    bitmap = portraitBmp,
                                    contentDescription = champ.name,
                                    contentScale = ContentScale.Fit,
                                    colorFilter = if (champ.isAlive) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = champ.name,
                                color = if (champ.isAlive) tokens.textPrimary else tokens.danger,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(tokens.screenBg)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(hpFrac)
                                    .background(tokens.danger)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(tokens.screenBg)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(mpFrac)
                                    .background(tokens.manaAccent)
                            )
                        }
                        Text(
                            text = "${champ.hp}/${champ.maxHp} · ${champ.mana}MP",
                            color = tokens.textMuted,
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 2. Proportional First-Person 2.5D Viewport (34-40% screen allocation, zero clipping)
        DungeonViewport(
            state = state,
            onInteract = { viewModel.interact() },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 172.dp)
        )

        // 3. Single Prioritized Contextual Banner (48dp target, never crowds layout)
        when {
            mirrorAhead != null -> Button(
                onClick = { pendingMirror = mirrorAhead },
                modifier = Modifier.fillMaxWidth().height(touchH)
            ) {
                Text("Awaken Echo: ${mirrorAhead.champion.name} (${mirrorAhead.champion.title})", maxLines = 1)
            }
            fountainAhead -> FilledTonalButton(
                onClick = { viewModel.interact() },
                modifier = Modifier.fillMaxWidth().height(touchH)
            ) {
                Text("Drink from Crystal Fountain", maxLines = 1)
            }
            feetLoot.isNotEmpty() -> {
                val firstLoot = feetLoot.first().item
                val extra = if (feetLoot.size > 1) " (+${feetLoot.size - 1})" else ""
                FilledTonalButton(
                    onClick = { viewModel.pickupFloorItem() },
                    modifier = Modifier.fillMaxWidth().height(touchH)
                ) {
                    Text("Take: ${firstLoot.name}$extra", maxLines = 1)
                }
            }
            state.currentLevelIndex == 0 && state.champions.size < GameEngine.MAX_PARTY_SIZE -> FilledTonalButton(
                onClick = { showHallOfChampions = true },
                modifier = Modifier.fillMaxWidth().height(touchH)
            ) {
                Text("Hall of Champions (24) — Recruit Party (${state.champions.size}/4)", maxLines = 1)
            }
            state.hasWon -> Card(
                colors = CardDefaults.cardColors(containerColor = tokens.elevatedSurfaceBg),
                border = BorderStroke(1.dp, tokens.accentPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "VICTORY — Crown of Echoes Claimed!",
                    color = tokens.accentPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        // 4. Compact Event Log + Active Buff Badges
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.messageLog.lastOrNull().orEmpty(),
                color = tokens.textPrimary,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (state.partyShieldTicks > 0 || state.trueSightTicks > 0) {
                val badges = buildList {
                    if (state.partyShieldTicks > 0) add("Ward +${state.partyShieldBonus}")
                    if (state.trueSightTicks > 0) add("Sight")
                }.joinToString(" · ")
                Text(
                    text = badges,
                    color = tokens.accentSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                )
            }
        }

        // 5. Weapon-Bound 3-Action Combat Palette (classic DM contextual weapon actions, 48dp height)
        if (weaponActions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                weaponActions.forEach { action ->
                    Button(
                        onClick = { viewModel.performCombatAction(activeIdx, action) },
                        enabled = activeChamp != null && activeChamp.isAlive && (state.cheats.rapidAttack || activeChamp.actionCooldownTicks == 0),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f).height(touchH)
                    ) {
                        Text(action.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        // 6. Primary Champion Gear & Spell Casting Row (3 controls, 48dp height)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            OutlinedButton(
                onClick = { inspectedChampIndex = activeIdx },
                enabled = activeChamp != null,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f).height(touchH)
            ) {
                Text("Bag", fontSize = 12.sp, maxLines = 1)
            }
            Button(
                onClick = { viewModel.castSpell() },
                enabled = state.queuedRunes.size >= 2,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1.5f).height(touchH)
            ) {
                val label = state.queuedRunes.joinToString(" ").ifEmpty { "Cast" }
                Text(label, fontSize = 11.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    if (state.queuedRunes.isNotEmpty()) viewModel.clearRunes() else showSpellbook = true
                },
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(1f).height(touchH)
            ) {
                Text(if (state.queuedRunes.isNotEmpty()) "Clear" else "Tome", fontSize = 12.sp, maxLines = 1)
            }
        }

        // 7. Ergonomic 2x3 Rune Grid (max 3 per row, 48dp targets)
        val runes = nextRow?.runes ?: emptyList()
        if (runes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                runes.chunked(3).forEach { rowRunes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        rowRunes.forEach { rune ->
                            FilledTonalButton(
                                onClick = { viewModel.tapRune(rune) },
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.weight(1f).height(touchH)
                            ) {
                                Text(rune, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // 8. Utility Row (5 controls max, 48dp height)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            OutlinedButton(
                onClick = { showAutomap = true },
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.weight(1f).height(touchH)
            ) { Text("Map", fontSize = 11.sp, maxLines = 1) }
            OutlinedButton(
                onClick = { viewModel.toggleMute() },
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.weight(1f).height(touchH)
            ) { Text(if (isMuted) "Muted" else "SFX", fontSize = 11.sp, maxLines = 1) }
            OutlinedButton(
                onClick = { viewModel.toggleSleep() },
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.weight(1f).height(touchH)
            ) { Text(if (state.isSleeping) "Wake" else "Camp", fontSize = 11.sp, maxLines = 1) }
            OutlinedButton(
                onClick = { showCheatMenu = true },
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.weight(1f).height(touchH)
            ) {
                val badge = if (state.cheats.activeCount > 0) " (${state.cheats.activeCount})" else ""
                Text("Cheat$badge", fontSize = 11.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = { showSaveSlots = true },
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.weight(1f).height(touchH)
            ) { Text("Saves", fontSize = 11.sp, maxLines = 1) }
        }

        // 9. Classic 6-Button Movement Pad (3 per row, 48dp height)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                Button(onClick = { viewModel.turnLeft() }, modifier = Modifier.weight(1f).height(touchH)) { Text("Turn L") }
                Button(onClick = { viewModel.moveForward() }, modifier = Modifier.weight(1f).height(touchH)) { Text("Forward") }
                Button(onClick = { viewModel.turnRight() }, modifier = Modifier.weight(1f).height(touchH)) { Text("Turn R") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                Button(onClick = { viewModel.strafeLeft() }, modifier = Modifier.weight(1f).height(touchH)) { Text("Left") }
                Button(onClick = { viewModel.moveBackward() }, modifier = Modifier.weight(1f).height(touchH)) { Text("Back") }
                Button(onClick = { viewModel.strafeRight() }, modifier = Modifier.weight(1f).height(touchH)) { Text("Right") }
            }
        }
    }
}
