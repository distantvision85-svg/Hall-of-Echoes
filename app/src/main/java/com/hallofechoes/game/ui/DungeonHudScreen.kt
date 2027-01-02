package com.hallofechoes.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.Champion
import com.hallofechoes.game.engine.ChampionMirror
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.RuneMagic
import com.hallofechoes.game.engine.SoundEvent
import kotlin.math.PI
import kotlin.math.cos
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * Primary gameplay HUD screen framed inside a Gothic iron-and-parchment border.
 *
 * Coordinates display-cutout padding, `keepScreenOn` window flag, hardware keyboard/gamepad
 * focus handling, the first-person [DungeonViewport], party status cards, quick-cast bar,
 * 6-rune casting strip, compact cobblestone directional pad, slide-out formation drawer, and
 * all modal scroll dialogs.
 */
@Composable
fun DungeonHudScreen(viewModel: GameViewModel, onReturnToTitle: () -> Unit = {}) {
    val bp = LocalUiBlueprint.current
    val art = LocalArtBank.current
    val tokens = bp.tokens

    val state by viewModel.state.collectAsState()
    val isMuted by viewModel.isMuted.collectAsState()
    val sfxVolume by viewModel.sfxVolume.collectAsState()
    val ambienceVolume by viewModel.ambienceVolume.collectAsState()
    val showCornerMinimap by viewModel.showCornerMinimap.collectAsState()
    val swipeToTurnEnabled by viewModel.swipeToTurnEnabled.collectAsState()
    val invertSwipeTurn by viewModel.invertSwipeTurn.collectAsState()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsState()
    val keepScreenOn by viewModel.keepScreenOn.collectAsState()
    val autoSaveEnabled by viewModel.autoSaveEnabled.collectAsState()
    val autoCheckUpdates by viewModel.autoCheckUpdates.collectAsState()
    val updateStatus by viewModel.updateStatus.collectAsState()
    val rootView = LocalView.current
    DisposableEffect(rootView, keepScreenOn) {
        rootView.keepScreenOn = keepScreenOn
        onDispose { rootView.keepScreenOn = false }
    }
    val rootFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { rootFocusRequester.requestFocus() } }
    val latestFeatToast by viewModel.latestFeatToast.collectAsState()
    val saveSlots by viewModel.saveSlots.collectAsState()
    val runRecords by viewModel.runRecords.collectAsState()
    val haptics = LocalHapticFeedback.current
    val nextRow = RuneMagic.nextRowFor(state.queuedRunes)

    var showSettings by remember { mutableStateOf(false) }
    var showFormationDrawer by remember { mutableStateOf(false) }
    var showCheatMenu by remember { mutableStateOf(false) }
    var showSpellbook by remember { mutableStateOf(false) }
    var showAutomap by remember { mutableStateOf(false) }
    var showCodex by remember { mutableStateOf(false) }
    var showBestiary by remember { mutableStateOf(false) }
    var showFeats by remember { mutableStateOf(false) }
    var showSaveSlots by remember { mutableStateOf(false) }
    var showHallOfChampions by remember { mutableStateOf(false) }
    var pendingMirror by remember { mutableStateOf<ChampionMirror?>(null) }
    var inspectedChampIndex by remember { mutableStateOf<Int?>(null) }
    var victoryDismissed by remember(state.hasWon) { mutableStateOf(false) }

    val activeIdx = state.activeCasterIndex.coerceIn(0, state.champions.lastIndex.coerceAtLeast(0))
    val activeChamp = state.champions.getOrNull(activeIdx)
    val weaponActions = remember(activeChamp?.rightHand?.id, activeChamp?.rightHand?.name) {
        activeChamp?.let { GameEngine.availableActions(it) } ?: emptyList()
    }

    // Gentle continuous Gothic idle animation for animated weapon, casting orb, bag, tome & gear icons
    val infiniteTransition = rememberInfiniteTransition(label = "gothic_hud_anim")
    val idleFloat by infiniteTransition.animateFloat(
        initialValue = -1.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_float"
    )
    val orbPulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )
    val gearAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gear_spin"
    )

    LaunchedEffect(state.soundSeq, hapticsEnabled) {
        if (hapticsEnabled && state.soundSeq > 0L) {
            when (state.lastSoundEvent) {
                SoundEvent.HURT, SoundEvent.ATTACK, SoundEvent.SPELL, SoundEvent.BOSS_PHASE, SoundEvent.VICTORY ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                SoundEvent.SWITCH, SoundEvent.DOOR ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                else -> Unit
            }
        }
    }

    if (showSettings) {
        val codexPlaques = GameEngine.allLorePlaques(state)
        val bestiary = GameEngine.bestiaryEntries(state)
        SettingsDialog(
            isMuted = isMuted,
            isSleeping = state.isSleeping,
            showCornerMinimap = showCornerMinimap,
            swipeToTurnEnabled = swipeToTurnEnabled,
            invertSwipeTurn = invertSwipeTurn,
            hapticsEnabled = hapticsEnabled,
            keepScreenOn = keepScreenOn,
            autoSaveEnabled = autoSaveEnabled,
            autoCheckUpdates = autoCheckUpdates,
            updateStatus = updateStatus,
            activeCheatCount = state.cheats.activeCount,
            floorName = state.currentLevel.name,
            floorNumber = state.currentLevelIndex + 1,
            difficultyMode = state.difficulty,
            aliveCount = state.champions.count { it.isAlive },
            partySize = state.champions.size,
            monstersSlain = state.monstersSlain,
            ticksElapsed = state.tick,
            runRecords = runRecords,
            saveSlots = saveSlots,
            codexDiscovered = codexPlaques.count { it.discovered },
            codexTotal = codexPlaques.size,
            bestiaryDiscovered = bestiary.count { it.discovered },
            bestiaryTotal = bestiary.size,
            featsUnlocked = runRecords.unlockedFeats.size,
            featsTotal = GameEngine.expeditionFeatCatalog.size,
            onOpenAutomap = { showAutomap = true },
            onOpenCodex = { showCodex = true },
            onOpenBestiary = { showBestiary = true },
            onOpenFeats = { showFeats = true },
            onToggleMinimap = { viewModel.toggleCornerMinimap() },
            onToggleSwipeToTurn = { viewModel.toggleSwipeToTurn() },
            onToggleInvertSwipeTurn = { viewModel.toggleInvertSwipeTurn() },
            onToggleHaptics = { viewModel.toggleHapticsEnabled() },
            onToggleKeepScreenOn = { viewModel.toggleKeepScreenOn() },
            onToggleAutoSave = { viewModel.toggleAutoSaveEnabled() },
            onToggleAutoCheckUpdates = { viewModel.toggleAutoCheckUpdates() },
            onCheckForUpdates = { viewModel.checkForUpdates(silentIfOffline = false) },
            onDownloadUpdate = { viewModel.downloadAndInstallUpdate() },
            onOpenReleases = { viewModel.openReleasesPage() },
            sfxVolume = sfxVolume,
            ambienceVolume = ambienceVolume,
            onSfxVolumeChange = { viewModel.setSfxVolume(it) },
            onAmbienceVolumeChange = { viewModel.setAmbienceVolume(it) },
            onQuickHeal = { viewModel.quickHealParty() },
            onToggleMute = { viewModel.toggleMute() },
            onToggleSleep = { viewModel.toggleSleep() },
            onOpenSaves = { showSaveSlots = true },
            onSaveSlot = { viewModel.saveToSlot(it) },
            onLoadSlot = { viewModel.loadFromSlot(it) },
            onDeleteSlot = { viewModel.deleteSlot(it) },
            onNewGame = { viewModel.startNewExpedition() },
            onReturnToTitle = onReturnToTitle,
            onOpenCheatMenu = { showCheatMenu = true },
            onDismiss = { showSettings = false }
        )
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
            quickCastSpells = GameEngine.resolvedQuickCastSlots(state).map { it.spellName },
            onQueueSpell = { power, seq -> viewModel.queueSpellRunes(power, seq) },
            onCastSpell = { power, seq -> viewModel.queueAndCastSpell(power, seq) },
            onPinQuickCast = { slotIdx, spellName -> viewModel.pinQuickCastSpell(slotIdx, spellName) },
            onDismiss = { showSpellbook = false }
        )
    }

    LaunchedEffect(latestFeatToast) {
        if (latestFeatToast != null) {
            delay(6000L)
            viewModel.dismissFeatToast()
        }
    }

    if (showAutomap) {
        AutomapDialog(
            state = state,
            onTogglePin = { x, y, label -> viewModel.toggleMapPin(state.currentLevelIndex, x, y, label) },
            onDismiss = { showAutomap = false }
        )
    }

    if (showCodex) {
        LoreCodexDialog(state = state, onDismiss = { showCodex = false })
    }

    if (showBestiary) {
        BestiaryDialog(state = state, onDismiss = { showBestiary = false })
    }

    if (showFeats) {
        FeatsDialog(runRecords = runRecords, onDismiss = { showFeats = false })
    }
    if (state.hasWon && !victoryDismissed) {
        VictoryDialog(
            state = state,
            runRecords = runRecords,
            onContinueExploring = { victoryDismissed = true },
            onStartNewGamePlus = {
                victoryDismissed = false
                viewModel.startNewGamePlus()
            },
            onEnterEchoingAbyss = {
                victoryDismissed = true
                viewModel.enterEchoingAbyss()
            },
            onReturnToTitle = {
                victoryDismissed = true
                onReturnToTitle()
            }
        )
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
        AncientScrollDialog(
            title = "Echo Mirror: ${mChamp.name}",
            subtitle = "${mChamp.title} — HP ${mChamp.maxHp} • STA ${mChamp.maxStamina} • MP ${mChamp.maxMana}",
            onDismiss = { pendingMirror = null },
            warmParchment = true,
            footerActions = {
                WaxSealButton(
                    label = "Reincarnate",
                    primary = false,
                    warmParchment = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.recruitMirrorChampion(mirror.id, reincarnate = true)
                        pendingMirror = null
                    }
                )
                WaxSealButton(
                    label = "Resurrect",
                    primary = true,
                    warmParchment = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.recruitMirrorChampion(mirror.id, reincarnate = false)
                        pendingMirror = null
                    }
                )
            }
        ) {
            Text(
                "Resurrect keeps their starting skills. Reincarnate resets skills to 0 in exchange for +10 HP, +8 STA, and +4 to all attributes.",
                color = tokens.parchmentInk,
                fontFamily = FontFamily.Serif,
                fontSize = 12.sp
            )
        }
    }

    inspectedChampIndex?.let { idx ->
        state.champions.getOrNull(idx)?.let { champ ->
            val allies = state.champions.mapIndexedNotNull { i, c ->
                if (i == idx) null else i to c.name
            }
            ChampionInventoryDialog(
                champion = champ,
                partyMembers = allies,
                onEquip = { viewModel.equipFromBackpack(idx, it) },
                onUnequip = { viewModel.unequipToBackpack(idx, it) },
                onConsume = { viewModel.consumeBackpackItem(idx, it) },
                onThrow = { viewModel.throwBackpackItem(idx, it) },
                onDrop = { viewModel.dropBackpackItem(idx, it) },
                onTransfer = { packIdx, targetIdx -> viewModel.transferBackpackItem(idx, packIdx, targetIdx) },
                onForgeUpgrade = { slot -> viewModel.forgeUpgradeEquipped(idx, slot) },
                onDismiss = { inspectedChampIndex = null }
            )
        }
    }

    val partyFallen = state.champions.isNotEmpty() && state.champions.none { it.isAlive }
    if (partyFallen) {
        AncientScrollDialog(
            title = "Your Party Has Fallen",
            subtitle = "The Labyrinth Claims Its Echo",
            onDismiss = {},
            warmParchment = true,
            footerActions = {
                if (saveSlots.any { it.exists }) {
                    WaxSealButton(
                        label = "Load Save",
                        primary = false,
                        warmParchment = true,
                        modifier = Modifier.weight(1f),
                        onClick = { showSaveSlots = true }
                    )
                }
                WaxSealButton(
                    label = "New Expedition",
                    primary = true,
                    warmParchment = true,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.startNewExpedition() }
                )
            }
        ) {
            Text(
                "Silence claims the Hall of Echoes. Load a saved slot or begin a fresh expedition.",
                color = tokens.parchmentInk,
                fontFamily = FontFamily.Serif,
                fontSize = 13.sp
            )
        }
    }

    val mirrorAhead = GameEngine.facingMirror(state)
    val fountainAhead = GameEngine.facingFountain(state)
    val altarAhead = GameEngine.facingAltar(state)
    val inscriptionAhead = GameEngine.facingInscription(state)
    val feetLoot = GameEngine.floorItemsAtParty(state)
    val cobbleBmp = art.uiSprite("cobble_tile")
    val runeStoneBmp = art.uiSprite("runestone_tile")

    val anyModalOpen = showSettings || showCheatMenu || showSpellbook || showAutomap ||
        showCodex || showBestiary || showFeats || showSaveSlots || showHallOfChampions ||
        pendingMirror != null || inspectedChampIndex != null || partyFallen

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.shellBg)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (anyModalOpen || keyEvent.type != KeyEventType.KeyDown) {
                    false
                } else {
                    when (keyEvent.key) {
                        Key.W, Key.DirectionUp -> { viewModel.moveForward(); true }
                        Key.S, Key.DirectionDown -> { viewModel.moveBackward(); true }
                        Key.A, Key.DirectionLeft, Key.ButtonL1 -> { viewModel.turnLeft(); true }
                        Key.D, Key.DirectionRight, Key.ButtonR1 -> { viewModel.turnRight(); true }
                        Key.Q -> { viewModel.strafeLeft(); true }
                        Key.E -> { viewModel.strafeRight(); true }
                        Key.Spacebar, Key.Enter, Key.ButtonA -> { viewModel.attack(activeIdx); true }
                        Key.F, Key.ButtonX -> { viewModel.interact(); true }
                        Key.H, Key.ButtonY -> { viewModel.quickHealParty(); true }
                        Key.M -> { showAutomap = true; true }
                        Key.I, Key.ButtonB -> { inspectedChampIndex = activeIdx; true }
                        else -> false
                    }
                }
            }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .padding(4.dp)
        ) {
            val isTall = maxHeight >= 760.dp
            val topBarH = if (isTall) 48.dp else 44.dp
            val bannerH = if (isTall) 32.dp else 30.dp
            val quickCastH = if (isTall) 30.dp else 28.dp
            val weaponTileH = if (isTall) 46.dp else 42.dp
            val utilityTileH = if (isTall) 42.dp else 38.dp
            val runeTileH = if (isTall) 40.dp else 36.dp
            val dpadTileH = if (isTall) 42.dp else 38.dp
            val frameShape = RoundedCornerShape(10.dp)

            // Unified Gothic double-beveled outer frame around the entire game screen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(frameShape)
                    .background(tokens.cobbleMortar.copy(alpha = 0.55f))
                    .border(2.dp, tokens.bronzeTrim, frameShape)
                    .padding(2.dp)
                    .border(1.dp, tokens.accentPrimary.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            ) {
                // Subtle corner rivets on the outer bronze bezel
                Canvas(modifier = Modifier.matchParentSize()) {
                    val r = 2.6.dp.toPx()
                    val inset = 6.dp.toPx()
                    val rivets = listOf(
                        Offset(inset, inset),
                        Offset(size.width - inset, inset),
                        Offset(inset, size.height - inset),
                        Offset(size.width - inset, size.height - inset)
                    )
                    rivets.forEach { pos ->
                        drawCircle(tokens.shellBg, radius = r + 1f, center = pos)
                        drawCircle(tokens.bronzeTrim, radius = r, center = pos)
                        drawCircle(tokens.accentPrimary.copy(alpha = 0.65f), radius = r * 0.45f, center = Offset(pos.x - 0.6f, pos.y - 0.6f))
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 5.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
            // 1. TOP GOTHIC BAR: Brass Settings Gear | Color-Gem Gothic Character Frames | 2x2 Gem Formation Widget
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topBarH),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Top-left Brass Settings Gear Cobblestone Button
                CobbleTileSurface(
                    cobble = cobbleBmp,
                    borderColor = if (showSettings) tokens.accentPrimary else tokens.bronzeTrim,
                    modifier = Modifier
                        .width(42.dp)
                        .fillMaxHeight(),
                    onClick = { showSettings = true }
                ) {
                    val gearBmp = art.uiSprite("icon_gear")
                    if (gearBmp != null) {
                        Image(
                            bitmap = gearBmp,
                            contentDescription = "Settings",
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer { rotationZ = gearAngle * 0.15f }
                        )
                    } else {
                        Text("⚙", color = tokens.accentPrimary, fontSize = 16.sp)
                    }
                }

                // Center Gothic Character Mini-Frames with Faceted Colored Gems
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    state.champions.forEachIndexed { idx, champ ->
                        GothicMiniChampionFrame(
                            champion = champ,
                            slotIndex = idx,
                            isSelected = idx == activeIdx,
                            cobble = cobbleBmp,
                            gem = art.championGem(idx),
                            portrait = art.portrait(champ.name),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { viewModel.selectCaster(idx) }
                        )
                    }
                }

                // Top-right Classic 2x2 Dungeon Master Gem Formation Display
                CobbleTileSurface(
                    cobble = cobbleBmp,
                    borderColor = if (showFormationDrawer) tokens.accentPrimary else tokens.bronzeTrim,
                    modifier = Modifier
                        .width(48.dp)
                        .fillMaxHeight(),
                    onClick = { showFormationDrawer = !showFormationDrawer }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(3.dp)
                    ) {
                        // Tiny upward marching-direction chevron
                        Canvas(modifier = Modifier.size(10.dp, 5.dp)) {
                            val p = Path().apply {
                                moveTo(size.width * 0.5f, 0f)
                                lineTo(size.width, size.height)
                                lineTo(0f, size.height)
                                close()
                            }
                            drawPath(p, color = tokens.accentPrimary)
                        }
                        // 2x2 Gem Grid matching each champion's faceted gem
                        for (row in 0..1) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                for (col in 0..1) {
                                    val slotIdx = row * 2 + col
                                    val hasChamp = slotIdx < state.champions.size
                                    val gemBmp = if (hasChamp) art.championGem(slotIdx) else null
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(14.dp)
                                    ) {
                                        if (gemBmp != null) {
                                            Image(
                                                bitmap = gemBmp,
                                                contentDescription = state.champions[slotIdx].name,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(tokens.cobbleMortar.copy(alpha = 0.7f))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (latestFeatToast != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(tokens.tabActiveBg)
                        .border(1.dp, tokens.accentPrimary, RoundedCornerShape(8.dp))
                        .clickable {
                            viewModel.dismissFeatToast()
                            showFeats = true
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = latestFeatToast ?: "",
                        color = tokens.accentPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "VIEW",
                        color = tokens.accentSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }

            // 2. ENLARGED 3D DUNGEON HALL VIEWPORT (occupies maximum vertical real estate)
            DungeonViewport(
                state = state,
                onInteract = { viewModel.interact() },
                showMinimap = showCornerMinimap,
                onToggleMinimap = { viewModel.toggleCornerMinimap() },
                swipeToTurnEnabled = swipeToTurnEnabled,
                onSwipeTurnLeft = { if (invertSwipeTurn) viewModel.turnRight() else viewModel.turnLeft() },
                onSwipeTurnRight = { if (invertSwipeTurn) viewModel.turnLeft() else viewModel.turnRight() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .heightIn(min = 180.dp)
            )

            // 3. Single Prioritized Contextual Banner (sleek Gothic stone strip — never steals viewport height)
            val contextAction: Pair<String, () -> Unit>? = when {
                mirrorAhead != null -> "Awaken Echo: ${mirrorAhead.champion.name} (${mirrorAhead.champion.title})" to { pendingMirror = mirrorAhead }
                fountainAhead -> "Drink from Crystal Fountain" to { viewModel.interact() }
                altarAhead -> (if (state.champions.any { !it.isAlive }) "Altar of Vi: Revive Fallen" else "Pray at Altar of Vi") to { viewModel.interact() }
                inscriptionAhead != null -> "Read Carved Stone Plaque" to { viewModel.interact() }
                feetLoot.isNotEmpty() -> {
                    val firstLoot = feetLoot.first().item
                    val extra = if (feetLoot.size > 1) " (+${feetLoot.size - 1})" else ""
                    "Take: ${firstLoot.name}$extra" to { viewModel.pickupFloorItem() }
                }
                state.currentLevelIndex == 0 && state.champions.size < GameEngine.MAX_PARTY_SIZE ->
                    "Hall of Champions (24) — Recruit Party (${state.champions.size}/4)" to { showHallOfChampions = true }
                state.hasWon -> "VICTORY — Crown of Echoes Claimed! (Tap for Summary)" to { victoryDismissed = false }
                else -> null
            }
            if (contextAction != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(bannerH)
                        .clip(RoundedCornerShape(6.dp))
                        .background(tokens.elevatedSurfaceBg)
                        .border(1.dp, tokens.accentPrimary.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                        .clickable(onClick = contextAction.second)
                        .padding(horizontal = 10.dp)
                ) {
                    Text(
                        text = contextAction.first,
                        color = tokens.accentPrimary,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 4. Compact Log Line
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(tokens.surfaceBg)
                    .border(1.dp, tokens.borderColor.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.messageLog.lastOrNull().orEmpty(),
                    color = tokens.textPrimary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                        fontSize = 10.sp
                    )
                }
            }

            // 4b. Sleek Gothic Quick-Cast Spell Strip
            val activeCaster = state.champions.getOrNull(activeIdx)
            val quickSlots = remember(state.quickCastSpells) { GameEngine.resolvedQuickCastSlots(state) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                quickSlots.forEach { slot ->
                    val effectiveCost = if (state.cheats.infiniteMana) 0 else slot.manaCost
                    val hasFlask = !slot.requiresEmptyFlask || (activeCaster?.hasEmptyFlask() == true)
                    val canCast = activeCaster != null && activeCaster.isAlive &&
                        activeCaster.mana >= effectiveCost && hasFlask
                    val pillShape = RoundedCornerShape(5.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(quickCastH)
                            .clip(pillShape)
                            .background(tokens.surfaceBg)
                            .border(
                                1.dp,
                                if (canCast) tokens.accentSecondary.copy(alpha = 0.85f) else tokens.borderColor.copy(alpha = 0.5f),
                                pillShape
                            )
                            .alpha(if (canCast) 1f else 0.5f)
                            .clickable(enabled = canCast) {
                                viewModel.queueAndCastSpell(slot.powerRune, slot.sequence)
                            }
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = "${slot.label} (${effectiveCost} MP)",
                            color = if (canCast) tokens.accentSecondary else tokens.textMuted,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 5. COMPACT ANCIENT COBBLESTONE CONTROL DECK
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(tokens.cobbleMortar)
                    .border(1.dp, tokens.bronzeTrim.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Row A: 3 Animated Weapon Attack Cobblestone Tiles (dynamically matches active champion's held weapon!)
                val weaponBmp = art.weaponIconFor(activeChamp?.rightHand)
                if (weaponActions.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        weaponActions.forEachIndexed { i, action ->
                            val enabled = activeChamp != null && activeChamp.isAlive &&
                                (state.cheats.rapidAttack || activeChamp.actionCooldownTicks == 0)
                            val tilt = when (i) {
                                0 -> -12f + idleFloat * 1.4f
                                1 -> 10f - idleFloat * 1.4f
                                else -> -24f + idleFloat
                            }
                            CobbleTileSurface(
                                cobble = cobbleBmp,
                                borderColor = tokens.bronzeTrim.copy(alpha = if (enabled) 0.7f else 0.3f),
                                enabled = enabled,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(weaponTileH),
                                onClick = { viewModel.performCombatAction(activeIdx, action) }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(vertical = 3.dp, horizontal = 4.dp)
                                ) {
                                    if (weaponBmp != null) {
                                        Image(
                                            bitmap = weaponBmp,
                                            contentDescription = action.label,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .graphicsLayer {
                                                    rotationZ = tilt
                                                    translationY = idleFloat * 0.6f
                                                }
                                        )
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(tokens.shellBg.copy(alpha = 0.82f))
                                            .padding(vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = action.label.uppercase(),
                                            color = tokens.accentPrimary,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Row B: 3 Animated Asset Cobblestone Tiles (BAG, CAST, TOME/CLEAR)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val bagBmp = art.uiSprite("icon_bag")
                    val castBmp = art.uiSprite("icon_cast")
                    val tomeBmp = art.uiSprite("icon_tome")
                    val castReady = state.queuedRunes.size >= 2
                    val castLabel = state.queuedRunes.joinToString(" ").ifEmpty { "CAST" }

                    GothicAssetCobbleTile(
                        label = "BAG",
                        icon = bagBmp,
                        cobble = cobbleBmp,
                        enabled = activeChamp != null,
                        highlight = false,
                        scaleAnim = 1f,
                        floatOffset = idleFloat * 0.5f,
                        modifier = Modifier
                            .weight(1f)
                            .height(utilityTileH),
                        onClick = { inspectedChampIndex = activeIdx }
                    )
                    GothicAssetCobbleTile(
                        label = castLabel,
                        icon = castBmp,
                        cobble = cobbleBmp,
                        enabled = castReady,
                        highlight = castReady,
                        scaleAnim = if (castReady) orbPulse else 1f,
                        floatOffset = 0f,
                        modifier = Modifier
                            .weight(1f)
                            .height(utilityTileH),
                        onClick = { viewModel.castSpell() }
                    )
                    GothicAssetCobbleTile(
                        label = if (state.queuedRunes.isNotEmpty()) "CLEAR" else "TOME",
                        icon = tomeBmp,
                        cobble = cobbleBmp,
                        enabled = true,
                        highlight = false,
                        scaleAnim = 1f,
                        floatOffset = -idleFloat * 0.5f,
                        modifier = Modifier
                            .weight(1f)
                            .height(utilityTileH),
                        onClick = {
                            if (state.queuedRunes.isNotEmpty()) viewModel.clearRunes() else showSpellbook = true
                        }
                    )
                }

                // Row C: All 6 Smaller Borderless Rune Stones in ONE Horizontal Line (Elemental Illumination!)
                val runes = nextRow?.runes ?: emptyList()
                if (runes.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        runes.take(6).forEachIndexed { rIdx, rune ->
                            val elemColor = tokens.runeElementColor(rune, rIdx)
                            BorderlessRuneStoneTile(
                                runeName = rune,
                                runeIndex = rIdx,
                                elementColor = elemColor,
                                runeStone = runeStoneBmp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(runeTileH),
                                onClick = { viewModel.tapRune(rune) }
                            )
                        }
                    }
                }

                // Row D: Compact Centered 3x2 Cobblestone Arrow Pad (Arrows Only — No Words!)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .width(186.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(tokens.surfaceBg.copy(alpha = 0.7f))
                            .border(1.dp, tokens.bronzeTrim.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
                            .padding(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            CobbleArrowTile("TURN_L", cobbleBmp, tokens.textPrimary, Modifier.weight(1f).height(dpadTileH)) { viewModel.turnLeft() }
                            CobbleArrowTile("UP", cobbleBmp, tokens.accentPrimary, Modifier.weight(1f).height(dpadTileH)) { viewModel.moveForward() }
                            CobbleArrowTile("TURN_R", cobbleBmp, tokens.textPrimary, Modifier.weight(1f).height(dpadTileH)) { viewModel.turnRight() }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            CobbleArrowTile("LEFT", cobbleBmp, tokens.textPrimary, Modifier.weight(1f).height(dpadTileH)) { viewModel.strafeLeft() }
                            CobbleArrowTile("DOWN", cobbleBmp, tokens.textPrimary, Modifier.weight(1f).height(dpadTileH)) { viewModel.moveBackward() }
                            CobbleArrowTile("RIGHT", cobbleBmp, tokens.textPrimary, Modifier.weight(1f).height(dpadTileH)) { viewModel.strafeRight() }
                        }
                    }
                }
            }
                }
            }
        }

        // 6. RIGHT-SIDE SLIDE-OUT GOTHIC PARTY & FORMATION DRAWER (opened by tapping the 2x2 Gem Formation Widget)
        AnimatedVisibility(
            visible = showFormationDrawer,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.matchParentSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.modalBackdrop.copy(alpha = 0.55f))
                    .clickable { showFormationDrawer = false }
            )
        }

        AnimatedVisibility(
            visible = showFormationDrawer,
            enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(240)),
            exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(220)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .displayCutoutPadding()
                .fillMaxHeight()
                .width(308.dp)
                .padding(top = 56.dp, bottom = 10.dp, end = 8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = tokens.modalCard,
                border = BorderStroke(2.dp, tokens.bronzeTrim),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "PARTY & FORMATION",
                                color = tokens.accentPrimary,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Tap tile to lead · Swap Front/Back",
                                color = tokens.textMuted,
                                fontSize = 10.sp
                            )
                        }
                        TextButton(onClick = { showFormationDrawer = false }) {
                            Text("Close", color = tokens.textMuted, fontSize = 11.sp)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.champions.forEachIndexed { idx, champ ->
                            GothicDrawerChampionCard(
                                champion = champ,
                                slotIndex = idx,
                                totalParty = state.champions.size,
                                isSelected = idx == activeIdx,
                                cobble = cobbleBmp,
                                gem = art.championGem(idx),
                                portrait = art.portrait(champ.name),
                                weaponIcon = art.weaponIconFor(champ.rightHand),
                                onSelect = { viewModel.selectCaster(idx) },
                                onOpenBag = {
                                    inspectedChampIndex = idx
                                    showFormationDrawer = false
                                },
                                onMoveUp = { if (idx > 0) viewModel.swapChampions(idx, idx - 1) },
                                onMoveDown = { if (idx < state.champions.lastIndex) viewModel.swapChampions(idx, idx + 1) },
                                onPromoteLead = { if (idx > 0) viewModel.promoteChampionToFront(idx) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CobbleTileSurface(
    cobble: ImageBitmap?,
    borderColor: Color,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val shape = RoundedCornerShape(6.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(tokens.elevatedSurfaceBg)
            .border(1.dp, borderColor, shape)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        if (cobble != null) {
            Image(
                bitmap = cobble,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                alpha = 0.85f,
                modifier = Modifier.matchParentSize()
            )
        }
        content()
    }
}

@Composable
private fun GothicMiniChampionFrame(
    champion: Champion,
    slotIndex: Int,
    isSelected: Boolean,
    cobble: ImageBitmap?,
    gem: ImageBitmap?,
    portrait: ImageBitmap?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val hpFrac = (champion.hp.toFloat() / champion.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val stFrac = (champion.stamina.toFloat() / champion.maxStamina.coerceAtLeast(1)).coerceIn(0f, 1f)
    val mpFrac = (champion.mana.toFloat() / champion.maxMana.coerceAtLeast(1)).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(5.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(tokens.surfaceBg)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) tokens.accentPrimary else tokens.bronzeTrim.copy(alpha = 0.7f),
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        if (cobble != null) {
            Image(
                bitmap = cobble,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                alpha = 0.35f,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Dark iron nameplate + Faceted Colored Gem
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.shellBg.copy(alpha = 0.85f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 2.dp, vertical = 1.dp)
            ) {
                if (gem != null) {
                    Image(
                        bitmap = gem,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = champion.name.uppercase(),
                    color = if (champion.isAlive) {
                        if (isSelected) tokens.accentPrimary else tokens.textPrimary
                    } else tokens.danger,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
            // Portrait + 3 vertical DM-style HP/ST/MP bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (portrait != null) {
                    val isPoisoned = champion.isAlive && champion.poisonTicks > 0
                    val isHungryOrThirsty = champion.isAlive && !isPoisoned && (champion.food < 200 || champion.water < 200)
                    val statusBadgeText = when {
                        isPoisoned -> "PSN"
                        isHungryOrThirsty && champion.water < champion.food -> "THR"
                        isHungryOrThirsty -> "HUN"
                        else -> null
                    }
                    val statusColor = when {
                        isPoisoned -> tokens.runeKai
                        isHungryOrThirsty -> tokens.runeSol
                        else -> tokens.bronzeTrim.copy(alpha = 0.8f)
                    }
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .border(
                                width = if (statusBadgeText != null) 1.5.dp else 1.dp,
                                color = statusColor,
                                shape = RoundedCornerShape(3.dp)
                            )
                    ) {
                        Image(
                            bitmap = portrait,
                            contentDescription = champion.name,
                            contentScale = ContentScale.Crop,
                            colorFilter = if (champion.isAlive) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                            modifier = Modifier.matchParentSize()
                        )
                        if (statusBadgeText != null) {
                            if (isPoisoned) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(tokens.runeKai.copy(alpha = 0.22f))
                                )
                            }
                            Text(
                                text = statusBadgeText,
                                color = statusColor,
                                fontSize = 6.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .background(tokens.shellBg.copy(alpha = 0.85f))
                                    .padding(horizontal = 2.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    VerticalStatBar(hpFrac, tokens.danger, Modifier.weight(1f).fillMaxHeight())
                    VerticalStatBar(stFrac, tokens.success, Modifier.weight(1f).fillMaxHeight())
                    VerticalStatBar(mpFrac, tokens.manaAccent, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun VerticalStatBar(fraction: Float, fillColor: Color, modifier: Modifier = Modifier) {
    val tokens = LocalUiBlueprint.current.tokens
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .clip(RoundedCornerShape(2.dp))
            .background(tokens.shellBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(fraction.coerceIn(0f, 1f))
                .background(fillColor)
        )
    }
}

@Composable
private fun GothicAssetCobbleTile(
    label: String,
    icon: ImageBitmap?,
    cobble: ImageBitmap?,
    enabled: Boolean,
    highlight: Boolean,
    scaleAnim: Float,
    floatOffset: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    CobbleTileSurface(
        cobble = cobble,
        borderColor = if (highlight) tokens.accentSecondary else tokens.borderColor.copy(alpha = 0.7f),
        enabled = enabled,
        modifier = modifier,
        onClick = onClick
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 3.dp, horizontal = 4.dp)
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = label,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = scaleAnim
                            scaleY = scaleAnim
                            translationY = floatOffset
                        }
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(tokens.shellBg.copy(alpha = 0.82f))
                    .padding(vertical = 1.dp)
            ) {
                Text(
                    text = label,
                    color = if (highlight) tokens.accentSecondary else tokens.textPrimary,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BorderlessRuneStoneTile(
    runeName: String,
    runeIndex: Int,
    elementColor: Color,
    runeStone: ImageBitmap?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(5.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        // Pure raw carved Norse-gothic rune stone slab with ZERO outer color border!
        if (runeStone != null) {
            Image(
                bitmap = runeStone,
                contentDescription = runeName,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.matchParentSize()
            )
        }
        // Soft elemental inner glow radiating purely from the carved glyph inside the stone
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.40f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(elementColor.copy(alpha = 0.36f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.minDimension * 0.48f
                ),
                radius = size.minDimension * 0.48f,
                center = Offset(cx, cy)
            )
            val r = size.minDimension * 0.21f
            val stroke = Stroke(width = 2.2f, cap = StrokeCap.Round)
            when (runeIndex % 6) {
                0 -> {
                    drawCircle(color = elementColor, radius = r * 0.55f, center = Offset(cx, cy), style = stroke)
                    for (deg in 0 until 360 step 45) {
                        val rad = deg * PI.toFloat() / 180f
                        drawLine(
                            color = elementColor,
                            start = Offset(cx + cos(rad) * r * 0.78f, cy + sin(rad) * r * 0.78f),
                            end = Offset(cx + cos(rad) * r * 1.25f, cy + sin(rad) * r * 1.25f),
                            strokeWidth = 2f
                        )
                    }
                }
                1 -> {
                    drawCircle(color = elementColor, radius = r * 0.9f, center = Offset(cx, cy), style = stroke)
                    drawLine(elementColor, Offset(cx, cy - r * 1.15f), Offset(cx, cy + r * 1.15f), strokeWidth = 2.2f)
                }
                2 -> {
                    val tri = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx - r * 0.95f, cy + r * 0.85f)
                        lineTo(cx + r * 0.95f, cy + r * 0.85f)
                        close()
                    }
                    drawPath(tri, color = elementColor, style = stroke)
                    drawLine(elementColor, Offset(cx, cy - r), Offset(cx, cy + r * 0.85f), strokeWidth = 1.8f)
                }
                3 -> {
                    val dia = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r * 0.95f, cy)
                        lineTo(cx, cy + r)
                        lineTo(cx - r * 0.95f, cy)
                        close()
                    }
                    drawPath(dia, color = elementColor, style = stroke)
                    drawCircle(color = elementColor, radius = 2.5f, center = Offset(cx, cy))
                }
                4 -> {
                    val zig = Path().apply {
                        moveTo(cx - r * 0.8f, cy - r * 0.9f)
                        lineTo(cx + r * 0.8f, cy - r * 0.15f)
                        lineTo(cx - r * 0.8f, cy + r * 0.25f)
                        lineTo(cx + r * 0.8f, cy + r * 0.9f)
                    }
                    drawPath(zig, color = elementColor, style = stroke)
                }
                else -> {
                    val hg = Path().apply {
                        moveTo(cx - r * 0.8f, cy - r * 0.9f)
                        lineTo(cx + r * 0.8f, cy - r * 0.9f)
                        lineTo(cx - r * 0.8f, cy + r * 0.9f)
                        lineTo(cx + r * 0.8f, cy + r * 0.9f)
                        close()
                    }
                    drawPath(hg, color = elementColor, style = stroke)
                }
            }
        }
        Text(
            text = runeName.uppercase(),
            color = elementColor,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 3.dp)
        )
    }
}

@Composable
private fun CobbleArrowTile(
    kind: String,
    cobble: ImageBitmap?,
    arrowColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    CobbleTileSurface(
        cobble = cobble,
        borderColor = tokens.borderColor.copy(alpha = 0.55f),
        modifier = modifier,
        onClick = onClick
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = size.minDimension * 0.42f
            when (kind) {
                "UP" -> {
                    val p = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r * 0.88f, cy + r * 0.25f)
                        lineTo(cx + r * 0.35f, cy + r * 0.25f)
                        lineTo(cx + r * 0.35f, cy + r * 0.92f)
                        lineTo(cx - r * 0.35f, cy + r * 0.92f)
                        lineTo(cx - r * 0.35f, cy + r * 0.25f)
                        lineTo(cx - r * 0.88f, cy + r * 0.25f)
                        close()
                    }
                    drawPath(p, color = arrowColor)
                }
                "DOWN" -> {
                    val p = Path().apply {
                        moveTo(cx, cy + r)
                        lineTo(cx + r * 0.88f, cy - r * 0.25f)
                        lineTo(cx + r * 0.35f, cy - r * 0.25f)
                        lineTo(cx + r * 0.35f, cy - r * 0.92f)
                        lineTo(cx - r * 0.35f, cy - r * 0.92f)
                        lineTo(cx - r * 0.35f, cy - r * 0.25f)
                        lineTo(cx - r * 0.88f, cy - r * 0.25f)
                        close()
                    }
                    drawPath(p, color = arrowColor)
                }
                "LEFT" -> {
                    val p = Path().apply {
                        moveTo(cx - r, cy)
                        lineTo(cx + r * 0.25f, cy - r * 0.85f)
                        lineTo(cx + r * 0.25f, cy - r * 0.35f)
                        lineTo(cx + r * 0.92f, cy - r * 0.35f)
                        lineTo(cx + r * 0.92f, cy + r * 0.35f)
                        lineTo(cx + r * 0.25f, cy + r * 0.35f)
                        lineTo(cx + r * 0.25f, cy + r * 0.85f)
                        close()
                    }
                    drawPath(p, color = arrowColor)
                }
                "RIGHT" -> {
                    val p = Path().apply {
                        moveTo(cx + r, cy)
                        lineTo(cx - r * 0.25f, cy - r * 0.85f)
                        lineTo(cx - r * 0.25f, cy - r * 0.35f)
                        lineTo(cx - r * 0.92f, cy - r * 0.35f)
                        lineTo(cx - r * 0.92f, cy + r * 0.35f)
                        lineTo(cx - r * 0.25f, cy + r * 0.35f)
                        lineTo(cx - r * 0.25f, cy + r * 0.85f)
                        close()
                    }
                    drawPath(p, color = arrowColor)
                }
                "TURN_L" -> {
                    drawArc(
                        color = arrowColor,
                        startAngle = 200f,
                        sweepAngle = 170f,
                        useCenter = false,
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                    )
                    val tip = Path().apply {
                        moveTo(cx - r * 1.05f, cy - r * 0.05f)
                        lineTo(cx - r * 0.32f, cy - r * 0.78f)
                        lineTo(cx - r * 0.18f, cy + r * 0.15f)
                        close()
                    }
                    drawPath(tip, color = arrowColor)
                }
                "TURN_R" -> {
                    drawArc(
                        color = arrowColor,
                        startAngle = 170f,
                        sweepAngle = 170f,
                        useCenter = false,
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                    )
                    val tip = Path().apply {
                        moveTo(cx + r * 1.05f, cy - r * 0.05f)
                        lineTo(cx + r * 0.32f, cy - r * 0.78f)
                        lineTo(cx + r * 0.18f, cy + r * 0.15f)
                        close()
                    }
                    drawPath(tip, color = arrowColor)
                }
            }
        }
    }
}

@Composable
private fun GothicDrawerChampionCard(
    champion: Champion,
    slotIndex: Int,
    totalParty: Int,
    isSelected: Boolean,
    cobble: ImageBitmap?,
    gem: ImageBitmap?,
    portrait: ImageBitmap?,
    weaponIcon: ImageBitmap?,
    onSelect: () -> Unit,
    onOpenBag: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onPromoteLead: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val gemColor = tokens.championGemColor(slotIndex)
    val posLabel = when (slotIndex) {
        0 -> "FRONT LEFT"
        1 -> "FRONT RIGHT"
        2 -> "BACK LEFT"
        else -> "BACK RIGHT"
    }
    val hpFrac = (champion.hp.toFloat() / champion.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val stFrac = (champion.stamina.toFloat() / champion.maxStamina.coerceAtLeast(1)).coerceIn(0f, 1f)
    val mpFrac = (champion.mana.toFloat() / champion.maxMana.coerceAtLeast(1)).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(7.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.surfaceBg)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) tokens.accentPrimary else tokens.bronzeTrim.copy(alpha = 0.75f),
                shape = shape
            )
            .clickable(onClick = onSelect)
    ) {
        if (cobble != null) {
            Image(
                bitmap = cobble,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                alpha = 0.32f,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Ornate header with matching faceted gem + accent underline
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.shellBg.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (gem != null) {
                        Image(bitmap = gem, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = champion.name.uppercase(),
                        color = if (isSelected) tokens.accentPrimary else tokens.textPrimary,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                Text(
                    text = posLabel,
                    color = gemColor,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(gemColor.copy(alpha = 0.85f))
            )

            // Body: Portrait | HP/ST/MP Bars | Held Weapon Slot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (portrait != null) {
                    Image(
                        bitmap = portrait,
                        contentDescription = champion.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .border(1.5.dp, tokens.bronzeTrim, RoundedCornerShape(4.dp))
                            .clickable(onClick = onOpenBag)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DrawerStatRow("HP", "${champion.hp}/${champion.maxHp}", hpFrac, tokens.danger)
                    DrawerStatRow("ST", "${champion.stamina}/${champion.maxStamina}", stFrac, tokens.success)
                    DrawerStatRow("MP", "${champion.mana}/${champion.maxMana}", mpFrac, tokens.manaAccent)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .width(58.dp)
                        .clickable(onClick = onOpenBag)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(tokens.shellBg.copy(alpha = 0.9f))
                            .border(1.dp, tokens.bronzeTrim.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
                    ) {
                        if (weaponIcon != null) {
                            Image(bitmap = weaponIcon, contentDescription = null, modifier = Modifier.size(30.dp))
                        }
                    }
                    Text(
                        text = champion.rightHand?.name ?: "Unarmed",
                        color = tokens.textMuted,
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Compact formation swap & bag controls
            if (totalParty > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onMoveUp,
                        enabled = slotIndex > 0,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                    ) { Text("▲ Forward", fontSize = 10.sp) }
                    OutlinedButton(
                        onClick = onMoveDown,
                        enabled = slotIndex < totalParty - 1,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                    ) { Text("▼ Back", fontSize = 10.sp) }
                    OutlinedButton(
                        onClick = onPromoteLead,
                        enabled = slotIndex > 0,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                    ) { Text("★ Lead", fontSize = 10.sp) }
                }
            }
        }
    }
}

@Composable
private fun DrawerStatRow(label: String, value: String, frac: Float, color: Color) {
    val tokens = LocalUiBlueprint.current.tokens
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = tokens.textPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(value, color = tokens.textMuted, fontSize = 9.sp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(tokens.shellBg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(frac)
                    .background(color)
            )
        }
    }
}
