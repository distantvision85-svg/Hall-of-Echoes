package com.hallofechoes.game.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import com.hallofechoes.game.BuildConfig
import com.hallofechoes.game.engine.DifficultyMode
import com.hallofechoes.game.update.UpdateStatus
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.RunRecords

/**
 * Entry screen displaying animated torchlit archway artwork, Hall of Records summary,
 * difficulty selector (Standard, Veteran, Ironman), save-slot loader, quick guide, and a
 * tappable update banner when [AppUpdater] detects a newer GitHub Release.
 */
@Composable
fun TitleScreen(
    saveSlots: List<SaveSlotSummary>,
    runRecords: RunRecords = RunRecords(),
    updateStatus: UpdateStatus = UpdateStatus.Idle,
    onDownloadUpdate: () -> Unit = {},
    onOpenReleases: () -> Unit = {},
    onContinue: () -> Unit,
    onNewExpedition: (DifficultyMode) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit
) {
    val bp = LocalUiBlueprint.current
    val art = LocalArtBank.current
    val tokens = bp.tokens
    val biome = bp.biomeForLevel(0)
    val touchH = bp.layout.minTouchTargetDp.dp

    val hasAnySave = saveSlots.any { it.exists }
    var showLoadDialog by remember { mutableStateOf(false) }
    var showQuickGuide by remember { mutableStateOf(false) }
    var selectedDifficulty by remember { mutableStateOf(DifficultyMode.STANDARD) }

    val flickerTransition = rememberInfiniteTransition(label = "titleTorchFlicker")
    val torchPulse by flickerTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "torchPulse"
    )

    if (showLoadDialog) {
        SaveSlotsDialog(
            slots = saveSlots,
            onSaveSlot = {},
            onLoadSlot = { slot ->
                onLoadSlot(slot)
                showLoadDialog = false
            },
            onDeleteSlot = onDeleteSlot,
            onNewGame = {
                onNewExpedition(selectedDifficulty)
                showLoadDialog = false
            },
            onDismiss = { showLoadDialog = false },
            allowSave = false
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.shellBg)
    ) {
        if (art.titleBg != null) {
            Image(
                bitmap = art.titleBg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            art.titleEmissive?.let { emissive ->
                Image(
                    bitmap = emissive,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = torchPulse,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // High-contrast top/bottom atmospheric scrim so typography & buttons stay WCAG-legible
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to tokens.screenBg.copy(alpha = 0.78f),
                                0.28f to tokens.screenBg.copy(alpha = 0.18f),
                                0.56f to tokens.screenBg.copy(alpha = 0.22f),
                                1.0f to tokens.screenBg.copy(alpha = 0.88f)
                            )
                        )
                    )
            )
        } else {
            // Graceful procedural fallback if bitmap assets are unavailable
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(tokens.surfaceBg, tokens.screenBg)
                    )
                )
                drawRect(tokens.elevatedSurfaceBg, Offset(w * 0.08f, h * 0.14f), Size(w * 0.14f, h * 0.72f))
                drawRect(tokens.elevatedSurfaceBg, Offset(w * 0.78f, h * 0.14f), Size(w * 0.14f, h * 0.72f))
                drawRect(tokens.buttonFill, Offset(w * 0.06f, h * 0.10f), Size(w * 0.88f, h * 0.07f))

                val leftTorch = Offset(w * 0.15f, h * 0.34f)
                val rightTorch = Offset(w * 0.85f, h * 0.34f)
                listOf(leftTorch, rightTorch).forEach { pos ->
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(biome.torchGlow.copy(alpha = 0.42f * torchPulse), Color.Transparent),
                            center = pos,
                            radius = w * 0.34f
                        ),
                        radius = w * 0.34f,
                        center = pos
                    )
                    drawCircle(tokens.accentPrimary, radius = 10f, center = pos)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .padding(horizontal = 28.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "HALL OF ECHOES",
                    color = tokens.accentPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "A 5-Floor Real-Time Grid Dungeon Crawler",
                    color = tokens.textPrimary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                if (runRecords.totalVictories > 0 || runRecords.unlockedFeats.isNotEmpty() || runRecords.deepestAbyssFloor >= 6) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .background(tokens.modalBackdrop, RoundedCornerShape(10.dp))
                            .border(1.dp, tokens.bronzeTrim, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val bestCycle = if (runRecords.highestNgPlusCycle > 0) "NG+${runRecords.highestNgPlusCycle}" else "Std"
                        val fastest = runRecords.bestClearTick?.let { "${it}t" } ?: "--"
                        val featCount = runRecords.unlockedFeats.size
                        val diffTag = if (runRecords.highestDifficultyCleared.isNotBlank() && runRecords.highestDifficultyCleared != "Standard") {
                            " · ${runRecords.highestDifficultyCleared}"
                        } else ""
                        val totalFeats = GameEngine.expeditionFeatCatalog.size
                        val abyssTag = if (runRecords.deepestAbyssFloor >= 6) " · Abyss F${runRecords.deepestAbyssFloor}" else ""
                        val summaryText = if (runRecords.totalVictories > 0) {
                            "Clears ${runRecords.totalVictories} · Best $bestCycle$diffTag$abyssTag · Fastest $fastest · Feats $featCount/$totalFeats"
                        } else {
                            "Hall of Records$abyssTag · Feats $featCount/$totalFeats Unlocked"
                        }
                        Text(
                            text = summaryText,
                            color = tokens.accentPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val updateBannerText = when (val u = updateStatus) {
                    is UpdateStatus.UpdateAvailable -> "Update ${u.release.tagName} Available · Tap to Download & Install"
                    is UpdateStatus.Downloading -> "Downloading ${u.release.tagName}… ${u.progressPercent}%"
                    is UpdateStatus.ReadyToInstall -> if (u.needsPermissionPrompt) {
                        "Allow 'Install unknown apps', then tap to install ${u.release.tagName}"
                    } else {
                        "Update ${u.release.tagName} Ready · Tap to Install"
                    }
                    else -> null
                }
                if (updateBannerText != null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tokens.waxSeal.copy(alpha = 0.92f), RoundedCornerShape(8.dp))
                            .border(1.dp, tokens.accentPrimary, RoundedCornerShape(8.dp))
                            .clickable(enabled = updateStatus !is UpdateStatus.Downloading) {
                                onDownloadUpdate()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = updateBannerText,
                            color = tokens.parchmentLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                if (hasAnySave) {
                    Button(
                        onClick = onContinue,
                        modifier = Modifier.fillMaxWidth().height(touchH)
                    ) {
                        Text("Continue Expedition", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DifficultyMode.entries.forEach { mode ->
                        val active = mode == selectedDifficulty
                        FilledTonalButton(
                            onClick = { selectedDifficulty = mode },
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (active) tokens.tabActiveBg else tokens.buttonFill,
                                contentColor = if (active) tokens.accentPrimary else tokens.textMuted
                            ),
                            modifier = Modifier.weight(1f).height(40.dp)
                        ) {
                            Text(mode.label, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
                FilledTonalButton(
                    onClick = { onNewExpedition(selectedDifficulty) },
                    modifier = Modifier.fillMaxWidth().height(touchH)
                ) {
                    val label = if (selectedDifficulty == DifficultyMode.STANDARD) {
                        "New Expedition"
                    } else {
                        "New ${selectedDifficulty.label} Expedition"
                    }
                    Text(label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                OutlinedButton(
                    onClick = { showLoadDialog = true },
                    enabled = hasAnySave,
                    modifier = Modifier.fillMaxWidth().height(touchH)
                ) {
                    Text("Load Save Slot", fontSize = 14.sp)
                }
                TextButton(
                    onClick = { showQuickGuide = !showQuickGuide },
                    modifier = Modifier.align(Alignment.CenterHorizontally).height(touchH)
                ) {
                    Text(
                        if (showQuickGuide) "Hide Quick Guide" else "How to Play",
                        color = tokens.accentPrimary,
                        fontSize = 13.sp
                    )
                }

                if (showQuickGuide) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = tokens.modalCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("• Tap viewport to flip switches, unlock doors, awaken Mirrors, or drink from Fountains.", color = tokens.textPrimary, fontSize = 11.sp)
                            Text("• Tap a champion card to select them, then use Strike, Bag, Cast, or Tome.", color = tokens.textPrimary, fontSize = 11.sp)
                            Text("• Tap Map for the fog-of-war automap and Cheat for the Arcane Cheat Menu.", color = tokens.textPrimary, fontSize = 11.sp)
                            Text("• Descend 5 distinct biome floors to claim the Crown of Echoes.", color = tokens.textPrimary, fontSize = 11.sp)
                        }
                    }
                }
            }

            Text(
                text = "v${BuildConfig.VERSION_NAME} · Offline Gameplay · GitHub Updates",
                color = tokens.textMuted,
                fontSize = 11.sp,
                modifier = Modifier.clickable { onOpenReleases() }
            )
        }
    }
}
