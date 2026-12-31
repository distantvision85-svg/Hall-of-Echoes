package com.hallofechoes.game.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    val bp = LocalUiBlueprint.current
    val tokens = bp.tokens
    val touchH = bp.layout.minTouchTargetDp.dp

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.modalCard,
        title = {
            Text(
                "Expedition Menu & Saves",
                color = tokens.accentPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                slots.forEach { slot ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = tokens.elevatedSurfaceBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "Slot ${slot.slotNumber}: ${slot.floorName}",
                                color = tokens.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            if (slot.exists) {
                                Text(
                                    "Party: ${slot.partySize} · Tick ${slot.tick}",
                                    color = tokens.textMuted,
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
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier.weight(1f).height(touchH)
                                    ) {
                                        Text("Save", fontSize = 12.sp)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onLoadSlot(slot.slotNumber)
                                        onDismiss()
                                    },
                                    enabled = slot.exists,
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.weight(1f).height(touchH)
                                ) {
                                    Text("Load", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { onDeleteSlot(slot.slotNumber) },
                                    enabled = slot.exists,
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.height(touchH)
                                ) {
                                    Text("Del", fontSize = 12.sp, color = tokens.danger)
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
                    modifier = Modifier.fillMaxWidth().height(touchH)
                ) {
                    Text("Start New Expedition", color = tokens.accentPrimary, fontSize = 13.sp)
                }

                if (onReturnToTitle != null) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onReturnToTitle()
                        },
                        modifier = Modifier.fillMaxWidth().height(touchH)
                    ) {
                        Text("Return to Title Screen", color = tokens.textMuted, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = tokens.accentPrimary)
            }
        }
    )
}
