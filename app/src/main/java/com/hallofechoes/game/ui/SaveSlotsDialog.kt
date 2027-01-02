package com.hallofechoes.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class SaveSlotSummary(
    val slotNumber: Int,
    val exists: Boolean,
    val floorName: String = "Empty Slot",
    val partySize: Int = 0,
    val tick: Long = 0L
)

/**
 * Standalone 3-slot offline save/load scroll used from the Title Screen and quick-load flows.
 */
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
    val tokens = LocalUiBlueprint.current.tokens
    var confirmDeleteSlot by remember { mutableStateOf<Int?>(null) }
    var confirmNewRun by remember { mutableStateOf(false) }

    AncientScrollDialog(
        title = "Expedition Ledger & Saves",
        subtitle = "${slots.count { it.exists }} of ${slots.size} chronicle slots occupied",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            slots.forEach { slot ->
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
                            if (allowSave) {
                                WaxSealButton(
                                    label = "Save",
                                    primary = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onSaveSlot(slot.slotNumber)
                                        onDismiss()
                                    }
                                )
                            }
                            WaxSealButton(
                                label = "Load",
                                primary = !allowSave,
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

            if (confirmNewRun) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WaxSealButton(
                        label = "Cancel",
                        primary = false,
                        modifier = Modifier.weight(1f),
                        onClick = { confirmNewRun = false }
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
                    onClick = { confirmNewRun = true }
                )
            }

            if (onReturnToTitle != null) {
                WaxSealButton(
                    label = "Return to Title Screen",
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onDismiss()
                        onReturnToTitle()
                    }
                )
            }
        }
    }
}
