package com.hallofechoes.game.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.BuildConfig
import com.hallofechoes.game.engine.DifficultyMode
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.RunRecords
import com.hallofechoes.game.update.UpdateStatus

private enum class MenuTab(val label: String) {
    EXPEDITION("EXPEDITION"),
    SAVES("SAVES"),
    SETTINGS("SETTINGS")
}

/**
 * Unified 3-tab Ancient Scroll modal (`EXPEDITION`, `SAVES`, `SETTINGS`).
 *
 * Consolidates live expedition telemetry, quick-save/quick-heal/camp utilities, 3-slot save
 * management, persisted audio/control/display toggles, GitHub Releases update controls, and
 * the 5-tap Arcane Cheat Seal into a single cohesive menu.
 */
@Composable
fun SettingsDialog(
    isMuted: Boolean,
    isSleeping: Boolean,
    showCornerMinimap: Boolean = true,
    swipeToTurnEnabled: Boolean = true,
    invertSwipeTurn: Boolean = false,
    hapticsEnabled: Boolean = true,
    keepScreenOn: Boolean = true,
    autoSaveEnabled: Boolean = true,
    autoCheckUpdates: Boolean = true,
    updateStatus: UpdateStatus = UpdateStatus.Idle,
    activeCheatCount: Int,
    floorName: String = "Hall of Echoes",
    floorNumber: Int = 1,
    difficultyMode: DifficultyMode = DifficultyMode.STANDARD,
    aliveCount: Int = 4,
    partySize: Int = 4,
    monstersSlain: Int = 0,
    ticksElapsed: Long = 0L,
    runRecords: RunRecords = RunRecords(),
    saveSlots: List<SaveSlotSummary> = emptyList(),
    codexDiscovered: Int = 0,
    codexTotal: Int = 0,
    bestiaryDiscovered: Int = 0,
    bestiaryTotal: Int = 5,
    featsUnlocked: Int = 0,
    featsTotal: Int = GameEngine.expeditionFeatCatalog.size,
    onOpenAutomap: () -> Unit,
    onOpenCodex: () -> Unit = {},
    onOpenBestiary: () -> Unit = {},
    onOpenFeats: () -> Unit = {},
    onToggleMinimap: () -> Unit = {},
    onToggleSwipeToTurn: () -> Unit = {},
    onToggleInvertSwipeTurn: () -> Unit = {},
    onToggleHaptics: () -> Unit = {},
    onToggleKeepScreenOn: () -> Unit = {},
    onToggleAutoSave: () -> Unit = {},
    onToggleAutoCheckUpdates: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onOpenReleases: () -> Unit = {},
    sfxVolume: Float = 1.0f,
    ambienceVolume: Float = 0.75f,
    onSfxVolumeChange: (Float) -> Unit = {},
    onAmbienceVolumeChange: (Float) -> Unit = {},
    onQuickHeal: () -> Unit = {},
    onToggleMute: () -> Unit,
    onToggleSleep: () -> Unit,
    onOpenSaves: () -> Unit = {},
    onSaveSlot: (Int) -> Unit = {},
    onLoadSlot: (Int) -> Unit = {},
    onDeleteSlot: (Int) -> Unit = {},
    onNewGame: () -> Unit = {},
    onReturnToTitle: (() -> Unit)? = null,
    onOpenCheatMenu: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val art = LocalArtBank.current
    val cobble = art.uiSprite("cobble_tile")
    val gearIcon = art.uiSprite("icon_gear")

    var activeTab by remember { mutableStateOf(MenuTab.EXPEDITION) }
    var sealTapCount by remember { mutableIntStateOf(0) }
    var sealUnlocked by remember { mutableStateOf(activeCheatCount > 0) }
    var confirmDeleteSlot by remember { mutableStateOf<Int?>(null) }
    var confirmNewExpedition by remember { mutableStateOf(false) }
    var confirmTitleReturn by remember { mutableStateOf(false) }
    var showControlsGuide by remember { mutableStateOf(false) }
    var quickSaveBanner by remember { mutableStateOf<String?>(null) }

    AncientScrollDialog(
        title = "Settings & Expedition",
        subtitle = "Floor $floorNumber · $floorName · ${difficultyMode.label}",
        onDismiss = onDismiss,
        warmParchment = false,
        headerContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (gearIcon != null) {
                    Image(
                        bitmap = gearIcon,
                        contentDescription = "Settings",
                        modifier = Modifier.size(28.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "EXPEDITION & SETTINGS",
                        color = tokens.accentPrimary,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1
                    )
                    Text(
                        text = "Floor $floorNumber · $floorName · ${difficultyMode.label}",
                        color = tokens.textMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    ) {
        // 3-Tab Ribbon: EXPEDITION | SAVES | SETTINGS
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MenuTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val shape = RoundedCornerShape(5.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(shape)
                        .background(if (selected) tokens.waxSeal else tokens.slotRecess)
                        .border(
                            1.dp,
                            if (selected) tokens.accentPrimary else tokens.slotIronBorder,
                            shape
                        )
                        .clickable {
                            activeTab = tab
                            confirmDeleteSlot = null
                            confirmNewExpedition = false
                            confirmTitleReturn = false
                        }
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) tokens.parchmentLight else tokens.textMuted,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 430.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (activeTab) {
                MenuTab.EXPEDITION -> {
                    // Live Expedition Telemetry Strip
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(tokens.slotRecess)
                            .border(1.dp, tokens.slotIronBorder, RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Party: $aliveCount/$partySize standing  •  Slain: $monstersSlain  •  Ticks: $ticksElapsed",
                                color = tokens.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            val abyssText = if (runRecords.deepestAbyssFloor >= 6) {
                                "Deepest Abyss: Floor ${runRecords.deepestAbyssFloor}"
                            } else {
                                "Victories: ${runRecords.totalVictories}"
                            }
                            Text(
                                text = "$abyssText  •  Feats: $featsUnlocked/$featsTotal  •  Codex: $codexDiscovered/$codexTotal",
                                color = tokens.textMuted,
                                fontSize = 10.sp
                            )
                        }
                    }

                    // Primary Party Actions (Quick-Save & Quick-Heal)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WaxSealButton(
                            label = "Quick-Save (Slot 1)",
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onSaveSlot(1)
                                quickSaveBanner = "Saved to Slot 1"
                            }
                        )
                        WaxSealButton(
                            label = "Quick-Heal Party",
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onQuickHeal()
                                quickSaveBanner = "Healed most injured champion"
                            }
                        )
                    }
                    if (quickSaveBanner != null) {
                        Text(
                            text = quickSaveBanner ?: "",
                            color = tokens.success,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // 2x3 Expedition Utilities Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CobbleUtilityTile(
                            title = if (isSleeping) "WAKE PARTY" else "CAMP & REST",
                            subtitle = if (isSleeping) "Resume dungeon" else "Recover HP & MP",
                            cobble = cobble,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onToggleSleep()
                                onDismiss()
                            }
                        )
                        CobbleUtilityTile(
                            title = "AUTOMAP",
                            subtitle = "Explored halls & pins",
                            cobble = cobble,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onDismiss()
                                onOpenAutomap()
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CobbleUtilityTile(
                            title = "ECHOES CODEX",
                            subtitle = if (codexTotal > 0) "$codexDiscovered/$codexTotal plaques" else "Lore journal",
                            cobble = cobble,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onDismiss()
                                onOpenCodex()
                            }
                        )
                        CobbleUtilityTile(
                            title = "BESTIARY",
                            subtitle = "$bestiaryDiscovered/$bestiaryTotal species",
                            cobble = cobble,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onDismiss()
                                onOpenBestiary()
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CobbleUtilityTile(
                            title = "FEATS",
                            subtitle = "$featsUnlocked/$featsTotal unlocked",
                            cobble = cobble,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onDismiss()
                                onOpenFeats()
                            }
                        )
                        CobbleUtilityTile(
                            title = "SAVE SLOTS",
                            subtitle = "${saveSlots.count { it.exists }}/3 active saves",
                            cobble = cobble,
                            modifier = Modifier.weight(1f),
                            onClick = { activeTab = MenuTab.SAVES }
                        )
                    }

                    if (onReturnToTitle != null) {
                        if (confirmTitleReturn) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WaxSealButton(
                                    label = "Cancel",
                                    primary = false,
                                    modifier = Modifier.weight(1f),
                                    onClick = { confirmTitleReturn = false }
                                )
                                WaxSealButton(
                                    label = "Save & Exit to Title",
                                    primary = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onSaveSlot(1)
                                        onDismiss()
                                        onReturnToTitle()
                                    }
                                )
                            }
                        } else {
                            WaxSealButton(
                                label = "Return to Title Screen",
                                primary = false,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { confirmTitleReturn = true }
                            )
                        }
                    }
                }

                MenuTab.SAVES -> {
                    Text(
                        text = if (autoSaveEnabled) "Auto-save on floor change is ON (writes to Slot 1)." else "Auto-save on floor change is OFF.",
                        color = tokens.textMuted,
                        fontSize = 10.sp
                    )

                    if (saveSlots.isEmpty()) {
                        WaxSealButton(
                            label = "Open Save Slots Manager",
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                onDismiss()
                                onOpenSaves()
                            }
                        )
                    } else {
                        saveSlots.forEach { slot ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(tokens.slotRecess)
                                    .border(1.dp, if (slot.exists) tokens.bronzeTrim else tokens.slotIronBorder, RoundedCornerShape(7.dp))
                                    .padding(9.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Slot ${slot.slotNumber}: ${slot.floorName}",
                                        color = if (slot.exists) tokens.accentPrimary else tokens.textMuted,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (slot.exists) {
                                        Text(
                                            text = "${slot.partySize} heroes · T${slot.tick}",
                                            color = tokens.textMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                if (confirmDeleteSlot == slot.slotNumber) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        WaxSealButton(
                                            label = "Keep Slot",
                                            primary = false,
                                            modifier = Modifier.weight(1f),
                                            onClick = { confirmDeleteSlot = null }
                                        )
                                        WaxSealButton(
                                            label = "Confirm Erase",
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                onDeleteSlot(slot.slotNumber)
                                                confirmDeleteSlot = null
                                            }
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        WaxSealButton(
                                            label = "Save",
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                onSaveSlot(slot.slotNumber)
                                                onDismiss()
                                            }
                                        )
                                        WaxSealButton(
                                            label = "Load",
                                            primary = false,
                                            enabled = slot.exists,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                onLoadSlot(slot.slotNumber)
                                                onDismiss()
                                            }
                                        )
                                        WaxSealButton(
                                            label = "Del",
                                            primary = false,
                                            enabled = slot.exists,
                                            onClick = { confirmDeleteSlot = slot.slotNumber }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // New Expedition with safe inline confirmation
                    if (confirmNewExpedition) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WaxSealButton(
                                label = "Cancel",
                                primary = false,
                                modifier = Modifier.weight(1f),
                                onClick = { confirmNewExpedition = false }
                            )
                            WaxSealButton(
                                label = "Confirm Fresh Run",
                                primary = true,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onNewGame()
                                    onDismiss()
                                }
                            )
                        }
                    } else {
                        WaxSealButton(
                            label = "Start New Expedition",
                            primary = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { confirmNewExpedition = true }
                        )
                    }
                }

                MenuTab.SETTINGS -> {
                    // AUDIO SECTION
                    SettingsSectionHeader("AUDIO & SOUND")
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(tokens.slotRecess)
                            .border(1.dp, tokens.slotIronBorder, RoundedCornerShape(7.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        SettingsToggleRow(
                            title = "Master Audio",
                            subtitle = if (isMuted) "All sound muted" else "SFX & dungeon ambience active",
                            checked = !isMuted,
                            onCheckedChange = { onToggleMute() }
                        )
                        Text(
                            text = "SFX Volume: ${(sfxVolume * 100).toInt()}%",
                            color = tokens.textPrimary,
                            fontSize = 11.sp
                        )
                        Slider(
                            value = sfxVolume,
                            onValueChange = onSfxVolumeChange,
                            enabled = !isMuted,
                            valueRange = 0f..1f
                        )
                        Text(
                            text = "Dungeon Ambience: ${(ambienceVolume * 100).toInt()}%",
                            color = tokens.textPrimary,
                            fontSize = 11.sp
                        )
                        Slider(
                            value = ambienceVolume,
                            onValueChange = onAmbienceVolumeChange,
                            enabled = !isMuted,
                            valueRange = 0f..1f
                        )
                    }

                    // CONTROLS & FEEDBACK SECTION
                    SettingsSectionHeader("CONTROLS & FEEDBACK")
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(tokens.slotRecess)
                            .border(1.dp, tokens.slotIronBorder, RoundedCornerShape(7.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        SettingsToggleRow(
                            title = "Haptic Feedback",
                            subtitle = "Tactile pulse on combat, doors & switches",
                            checked = hapticsEnabled,
                            onCheckedChange = { onToggleHaptics() }
                        )
                        SettingsToggleRow(
                            title = "Swipe Viewport to Turn",
                            subtitle = "Horizontal drag on 3D view turns party",
                            checked = swipeToTurnEnabled,
                            onCheckedChange = { onToggleSwipeToTurn() }
                        )
                        SettingsToggleRow(
                            title = "Invert Swipe Direction",
                            subtitle = "Reverse left/right viewport swipe turning",
                            checked = invertSwipeTurn,
                            enabled = swipeToTurnEnabled,
                            onCheckedChange = { onToggleInvertSwipeTurn() }
                        )
                    }

                    // DISPLAY & GAMEPLAY SECTION
                    SettingsSectionHeader("DISPLAY & GAMEPLAY")
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(tokens.slotRecess)
                            .border(1.dp, tokens.slotIronBorder, RoundedCornerShape(7.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        SettingsToggleRow(
                            title = "Corner 5×5 Radar",
                            subtitle = "Show live mini-compass in viewport corner",
                            checked = showCornerMinimap,
                            onCheckedChange = { onToggleMinimap() }
                        )
                        SettingsToggleRow(
                            title = "Auto-Save on Floor Change",
                            subtitle = "Automatically save to Slot 1 when descending",
                            checked = autoSaveEnabled,
                            onCheckedChange = { onToggleAutoSave() }
                        )
                        SettingsToggleRow(
                            title = "Keep Screen Awake",
                            subtitle = "Prevent screen sleep while exploring",
                            checked = keepScreenOn,
                            onCheckedChange = { onToggleKeepScreenOn() }
                        )
                    }

                    // APP UPDATES SECTION (GitHub Releases)
                    SettingsSectionHeader("APP UPDATES")
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(tokens.slotRecess)
                            .border(1.dp, tokens.slotIronBorder, RoundedCornerShape(7.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        SettingsToggleRow(
                            title = "Check Updates on Launch",
                            subtitle = "Quietly check GitHub Releases for newer APKs",
                            checked = autoCheckUpdates,
                            onCheckedChange = { onToggleAutoCheckUpdates() }
                        )
                        val statusText = when (val u = updateStatus) {
                            UpdateStatus.Idle -> "Installed: v${BuildConfig.VERSION_NAME} · Tap below to check GitHub Releases."
                            UpdateStatus.Checking -> "Checking GitHub Releases…"
                            is UpdateStatus.UpToDate -> "Up to date (v${u.currentVersion})."
                            is UpdateStatus.UpdateAvailable -> "New version ${u.release.tagName} available!"
                            is UpdateStatus.Downloading -> "Downloading ${u.release.tagName}… ${u.progressPercent}%"
                            is UpdateStatus.ReadyToInstall -> if (u.needsPermissionPrompt) {
                                "Enable 'Install unknown apps' for Hall of Echoes, then tap Install."
                            } else {
                                "Downloaded ${u.release.tagName}. Tap Install to update."
                            }
                            is UpdateStatus.Error -> u.message
                        }
                        Text(
                            text = statusText,
                            color = when (updateStatus) {
                                is UpdateStatus.UpdateAvailable, is UpdateStatus.ReadyToInstall -> tokens.accentPrimary
                                is UpdateStatus.Error -> tokens.danger
                                else -> tokens.textMuted
                            },
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        )
                        if (updateStatus is UpdateStatus.Downloading) {
                            LinearProgressIndicator(
                                progress = { (updateStatus.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = tokens.accentPrimary,
                                trackColor = tokens.shellBg
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            when (updateStatus) {
                                is UpdateStatus.UpdateAvailable -> WaxSealButton(
                                    label = "Download ${updateStatus.release.tagName}",
                                    primary = true,
                                    modifier = Modifier.weight(1.3f),
                                    onClick = onDownloadUpdate
                                )
                                is UpdateStatus.ReadyToInstall -> WaxSealButton(
                                    label = "Install ${updateStatus.release.tagName}",
                                    primary = true,
                                    modifier = Modifier.weight(1.3f),
                                    onClick = onDownloadUpdate
                                )
                                is UpdateStatus.Downloading -> WaxSealButton(
                                    label = "Downloading ${updateStatus.progressPercent}%",
                                    primary = false,
                                    enabled = false,
                                    modifier = Modifier.weight(1.3f),
                                    onClick = {}
                                )
                                is UpdateStatus.Checking -> WaxSealButton(
                                    label = "Checking…",
                                    primary = false,
                                    enabled = false,
                                    modifier = Modifier.weight(1.3f),
                                    onClick = {}
                                )
                                else -> WaxSealButton(
                                    label = "Check for Updates",
                                    primary = true,
                                    modifier = Modifier.weight(1.3f),
                                    onClick = onCheckForUpdates
                                )
                            }
                            WaxSealButton(
                                label = "Releases",
                                primary = false,
                                modifier = Modifier.weight(0.9f),
                                onClick = onOpenReleases
                            )
                        }
                    }

                    // CONTROLS & GAMEPAD GUIDE
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(tokens.slotRecess)
                            .border(1.dp, tokens.slotIronBorder, RoundedCornerShape(7.dp))
                            .clickable { showControlsGuide = !showControlsGuide }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Gamepad & Keyboard Bindings",
                                    color = tokens.accentPrimary,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = if (showControlsGuide) "Hide ▲" else "Show ▼",
                                    color = tokens.textMuted,
                                    fontSize = 10.sp
                                )
                            }
                            if (showControlsGuide) {
                                Text(
                                    text = "Move: W/S or D-Pad Up/Down · Turn: A/D or L1/R1 · Strafe: Q/E\nAttack: Space/A · Interact: F/X · Quick-Heal: H/Y · Bag: I/B · Map: M\nSystem Bars: Swipe from top or bottom edge to reveal Android bars.",
                                    color = tokens.textMuted,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }

                    // Semi-hidden Arcane Cheat Seal (tap 5x to reveal Forbidden Echoes button)
                    if (sealUnlocked) {
                        val badge = if (activeCheatCount > 0) " ($activeCheatCount active)" else ""
                        WaxSealButton(
                            label = "Forbidden Echoes — Cheat Menu$badge",
                            primary = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                onDismiss()
                                onOpenCheatMenu()
                            }
                        )
                    } else {
                        val remaining = (5 - sealTapCount).coerceAtLeast(1)
                        val sealHint = if (sealTapCount == 0) {
                            "Hall of Echoes v${BuildConfig.VERSION_NAME} · GitHub Edition"
                        } else {
                            "Arcane Seal stirs… ($remaining more)"
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(tokens.shellBg)
                                .border(1.dp, tokens.borderColor.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .clickable {
                                    sealTapCount += 1
                                    if (sealTapCount >= 5) {
                                        sealUnlocked = true
                                    }
                                }
                        ) {
                            Text(
                                text = sealHint,
                                color = tokens.textMuted.copy(alpha = 0.78f),
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    val tokens = LocalUiBlueprint.current.tokens
    Text(
        text = title,
        color = tokens.accentPrimary,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                color = if (enabled) tokens.textPrimary else tokens.textMuted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
            Text(
                text = subtitle,
                color = tokens.textMuted,
                fontSize = 10.sp
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun CobbleUtilityTile(
    title: String,
    subtitle: String,
    cobble: androidx.compose.ui.graphics.ImageBitmap?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(tokens.elevatedSurfaceBg)
            .border(1.dp, tokens.bronzeTrim.copy(alpha = 0.75f), shape)
            .clickable(onClick = onClick)
    ) {
        if (cobble != null) {
            Image(
                bitmap = cobble,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                alpha = 0.72f,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.shellBg.copy(alpha = 0.45f))
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                color = tokens.accentPrimary,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1
            )
            Text(
                text = subtitle,
                color = tokens.textPrimary,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
