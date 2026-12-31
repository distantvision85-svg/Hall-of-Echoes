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
            .background(Color(0xFF0E1015))
    ) {
        // Torchlit Stone Archway Backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF141822), Color(0xFF0A0C10))
                )
            )
            // Stone pillars
            drawRect(Color(0xFF232732), Offset(w * 0.08f, h * 0.14f), Size(w * 0.14f, h * 0.72f))
            drawRect(Color(0xFF232732), Offset(w * 0.78f, h * 0.14f), Size(w * 0.14f, h * 0.72f))
            drawRect(Color(0xFF2A2F3D), Offset(w * 0.06f, h * 0.10f), Size(w * 0.88f, h * 0.07f))

            // Twin torch sconces & warm radial glow
            val leftTorch = Offset(w * 0.15f, h * 0.34f)
            val rightTorch = Offset(w * 0.85f, h * 0.34f)
            listOf(leftTorch, rightTorch).forEach { pos ->
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x66FF9E2C), Color.Transparent),
                        center = pos,
                        radius = w * 0.32f
                    ),
                    radius = w * 0.32f,
                    center = pos
                )
                drawCircle(Color(0xFFFFB703), radius = 10f, center = pos)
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
                    color = Color(0xFFFFD166),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "A 5-Floor Real-Time Grid Dungeon Crawler",
                    color = Color(0xFFB5C0D0),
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Continue Expedition", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
                FilledTonalButton(
                    onClick = onNewExpedition,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("New Expedition", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                OutlinedButton(
                    onClick = { showLoadDialog = true },
                    enabled = hasAnySave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text("Load Save Slot", fontSize = 14.sp)
                }
                TextButton(
                    onClick = { showQuickGuide = !showQuickGuide },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        if (showQuickGuide) "Hide Quick Guide" else "How to Play",
                        color = Color(0xFFFFD166),
                        fontSize = 13.sp
                    )
                }

                if (showQuickGuide) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xDD1A1E28)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("• Tap viewport to flip switches, pick up loot, awaken Mirrors, or drink from Fountains.", color = Color(0xFFDCE2EC), fontSize = 11.sp)
                            Text("• Tap Tome to browse all 16 24-Rune spells and brew potions into Empty Flasks.", color = Color(0xFFDCE2EC), fontSize = 11.sp)
                            Text("• Tap Map for the fog-of-war automap and Cheats for the Arcane Cheat Menu.", color = Color(0xFFDCE2EC), fontSize = 11.sp)
                            Text("• Descend 5 floors to defeat the Warden of Echoes and claim the Crown of Echoes.", color = Color(0xFFDCE2EC), fontSize = 11.sp)
                        }
                    }
                }
            }

            Text(
                text = "v1.0.0 · 100% Offline · Zero Network Permissions",
                color = Color(0xFF6F7C91),
                fontSize = 11.sp
            )
        }
    }
}
