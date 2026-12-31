package com.hallofechoes.game.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class SaveSlotSummary(
    val slotNumber: Int,
    val exists: Boolean,
    val floorName: String = "Empty Slot",
    val partySize: Int = 0,
    val tick: Long = 0L
)

@Composable
fun SaveSlotsDialog(
    slots: List<SaveSlotSummary>,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onNewGame: () -> Unit,
    onDismiss: () -> Unit,
    allowSave: Boolean = true,
    onReturnToTitle: (() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1D24),
        title = {
            Text(
                "Expedition Saves",
                color = Color(0xFFFFD166),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                slots.forEach { slot ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF222733)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Slot ${slot.slotNumber}: ${slot.floorName}",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            if (slot.exists) {
                                Text(
                                    "Party: ${slot.partySize} · Tick ${slot.tick}",
                                    color = Color(0xFF9FB0C7),
                                    fontSize = 11.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (allowSave) {
                                    Button(
                                        onClick = {
                                            onSaveSlot(slot.slotNumber)
                                            onDismiss()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp)
                                    ) {
                                        Text("Save", fontSize = 11.sp)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onLoadSlot(slot.slotNumber)
                                        onDismiss()
                                    },
                                    enabled = slot.exists,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(30.dp)
                                ) {
                                    Text("Load", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = { onDeleteSlot(slot.slotNumber) },
                                    enabled = slot.exists,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Del", fontSize = 11.sp, color = Color(0xFFFF6B6B))
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        onNewGame()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Start New Expedition", color = Color(0xFFFFD166), fontSize = 12.sp)
                }

                if (onReturnToTitle != null) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onReturnToTitle()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Return to Title Screen", color = Color(0xFF9FB0C7), fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Color(0xFFFFD166))
            }
        }
    )
}
