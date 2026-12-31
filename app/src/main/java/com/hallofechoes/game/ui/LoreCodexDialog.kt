package com.hallofechoes.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.GameState

@Composable
fun LoreCodexDialog(
    state: GameState,
    onDismiss: () -> Unit
) {
    val bp = LocalUiBlueprint.current
    val tokens = bp.tokens
    val touchH = bp.layout.minTouchTargetDp.dp

    val plaques = GameEngine.allLorePlaques(state)
    val discoveredCount = plaques.count { it.discovered }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = tokens.modalCard,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(2.dp, tokens.bronzeTrim),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ECHOES CODEX",
                            color = tokens.accentPrimary,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = "$discoveredCount/${plaques.size} carved stone plaques discovered",
                            color = tokens.textMuted,
                            fontSize = 12.sp
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = touchH)
                    ) {
                        Text("Close", color = tokens.textPrimary, fontSize = 12.sp)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (plaques.isEmpty()) {
                        Text(
                            text = "No stone inscriptions recorded in this realm.",
                            color = tokens.textMuted,
                            fontSize = 12.sp
                        )
                    } else {
                        plaques.forEach { entry ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (entry.discovered) tokens.elevatedSurfaceBg else tokens.surfaceBg)
                                    .border(
                                        1.dp,
                                        if (entry.discovered) tokens.accentPrimary.copy(alpha = 0.7f) else tokens.borderColor.copy(alpha = 0.45f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${entry.levelName.uppercase()} · (${entry.x}, ${entry.y})",
                                    color = if (entry.discovered) tokens.bronzeTrim else tokens.textMuted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = if (entry.discovered) entry.text else "Undiscovered stone plaque — inspect walls on this floor.",
                                    color = if (entry.discovered) tokens.textPrimary else tokens.textMuted,
                                    fontFamily = if (entry.discovered) FontFamily.Serif else FontFamily.Default,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.buttonFill,
                        contentColor = tokens.textPrimary
                    ),
                    border = BorderStroke(1.dp, tokens.bronzeTrim),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(touchH)
                ) {
                    Text("Return to Expedition", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
