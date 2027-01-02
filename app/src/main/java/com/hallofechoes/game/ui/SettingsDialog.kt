package com.hallofechoes.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.hallofechoes.game.engine.GameEngine

@Composable
fun SettingsDialog(
    isMuted: Boolean,
    isSleeping: Boolean,
    showCornerMinimap: Boolean = true,
    swipeToTurnEnabled: Boolean = true,
    activeCheatCount: Int,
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
    sfxVolume: Float = 1.0f,
    ambienceVolume: Float = 0.75f,
    onSfxVolumeChange: (Float) -> Unit = {},
    onAmbienceVolumeChange: (Float) -> Unit = {},
    onQuickHeal: () -> Unit = {},
    onToggleMute: () -> Unit,
    onToggleSleep: () -> Unit,
    onOpenSaves: () -> Unit,
    onOpenCheatMenu: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val art = LocalArtBank.current
    val cobble = art.uiSprite("cobble_tile")
    val gearIcon = art.uiSprite("icon_gear")

    var sealTapCount by remember { mutableIntStateOf(0) }
    var sealUnlocked by remember { mutableStateOf(activeCheatCount > 0) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = tokens.modalCard,
            border = BorderStroke(2.dp, tokens.bronzeTrim),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (gearIcon != null) {
                            Image(
                                bitmap = gearIcon,
                                contentDescription = "Settings",
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = "SETTINGS & EXPEDITION",
                            color = tokens.accentPrimary,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = tokens.textMuted, fontSize = 12.sp)
                    }
                }

                // Incorporated Top Utilities as Ancient Cobblestone Tiles (2x2)
                Text(
                    text = "DUNGEON UTILITIES",
                    color = tokens.textMuted,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CobbleUtilityTile(
                        title = "AUTOMAP",
                        subtitle = "Explored halls",
                        cobble = cobble,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onDismiss()
                            onOpenAutomap()
                        }
                    )
                    CobbleUtilityTile(
                        title = if (isMuted) "SFX MUTED" else "SOUND & SFX",
                        subtitle = if (isMuted) "Tap to unmute" else "Audio active",
                        cobble = cobble,
                        modifier = Modifier.weight(1f),
                        onClick = onToggleMute
                    )

                // Quick-Heal Party + Independent Audio Volume Sliders (v3.0.0)
                Button(
                    onClick = onQuickHeal,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.surfaceBg,
                        contentColor = tokens.accentPrimary
                    ),
                    border = BorderStroke(1.dp, tokens.bronzeTrim),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Quick-Heal Most Injured Champion",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(tokens.surfaceBg)
                        .border(1.dp, tokens.borderColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "SFX Volume: ${(sfxVolume * 100).toInt()}%",
                        color = tokens.textPrimary,
                        fontSize = 11.sp
                    )
                    Slider(
                        value = sfxVolume,
                        onValueChange = onSfxVolumeChange,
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
                        valueRange = 0f..1f
                    )
                }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        title = "SAVE / LOAD",
                        subtitle = "3 expedition slots",
                        cobble = cobble,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onDismiss()
                            onOpenSaves()
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        title = if (showCornerMinimap) "RADAR: ON" else "RADAR: OFF",
                        subtitle = "5x5 corner minimap",
                        cobble = cobble,
                        modifier = Modifier.weight(1f),
                        onClick = onToggleMinimap
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CobbleUtilityTile(
                        title = if (swipeToTurnEnabled) "SWIPE TURN: ON" else "SWIPE TURN: OFF",
                        subtitle = "Viewport drag turn · Gamepad ready",
                        cobble = cobble,
                        modifier = Modifier.weight(1f),
                        onClick = onToggleSwipeToTurn
                    )
                }

                // Semi-hidden Arcane Cheat Seal (tap 5x to reveal Forbidden Echoes button)
                if (sealUnlocked) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenCheatMenu()
                        },
                        border = BorderStroke(1.dp, tokens.accentSecondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        val badge = if (activeCheatCount > 0) " ($activeCheatCount active)" else ""
                        Text(
                            text = "Forbidden Echoes — Arcane Cheat Menu$badge",
                            color = tokens.accentSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    val remaining = (5 - sealTapCount).coerceAtLeast(1)
                    val sealHint = if (sealTapCount == 0) {
                        "Hall of Echoes v3.1.0 · Arcane Seal"
                    } else {
                        "Arcane Seal stirs… ($remaining more)"
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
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
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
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
            .height(60.dp)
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
                .background(tokens.shellBg.copy(alpha = 0.42f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                color = tokens.accentPrimary,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1
            )
            Text(
                text = subtitle,
                color = tokens.textPrimary,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}
