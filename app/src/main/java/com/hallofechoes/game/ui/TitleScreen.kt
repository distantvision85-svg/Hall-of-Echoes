package com.hallofechoes.game.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TitleScreen(
    saveSlots: List<SaveSlotSummary>,
    onContinue: () -> Unit,
    onNewExpedition: () -> Unit,
    onLoadSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit
) {
    val bp = LocalUiBlueprint.current
    val tokens = bp.tokens
    val biome = bp.biomeForLevel(0)
    val touchH = bp.layout.minTouchTargetDp.dp

    val hasAnySave = saveSlots.any { it.exists }
    var showLoadDialog by remember { mutableStateOf(false) }
    var showQuickGuide by remember { mutableStateOf(false) }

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
                onNewExpedition()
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
                        colors = listOf(biome.torchGlow.copy(alpha = 0.42f), Color.Transparent),
                        center = pos,
                        radius = w * 0.34f
                    ),
                    radius = w * 0.34f,
                    center = pos
                )
                drawCircle(tokens.accentPrimary, radius = 10f, center = pos)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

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
                    color = tokens.textMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasAnySave) {
                    Button(
                        onClick = onContinue,
                        modifier = Modifier.fillMaxWidth().height(touchH)
                    ) {
                        Text("Continue Expedition", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
                FilledTonalButton(
                    onClick = onNewExpedition,
                    modifier = Modifier.fillMaxWidth().height(touchH)
                ) {
                    Text("New Expedition", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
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
                text = "v${bp.version} · 100% Offline · Zero Network Permissions",
                color = tokens.textMuted,
                fontSize = 11.sp
            )
        }
    }
}
