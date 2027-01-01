package com.hallofechoes.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.RunRecords

@Composable
fun FeatsDialog(
    runRecords: RunRecords,
    onDismiss: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val catalog = GameEngine.expeditionFeatCatalog
    val unlockedCount = catalog.count { it.id in runRecords.unlockedFeats }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = tokens.modalCard,
            border = BorderStroke(2.dp, tokens.bronzeTrim),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "EXPEDITION FEATS",
                            color = tokens.accentPrimary,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "$unlockedCount / ${catalog.size} Feats Unlocked · Offline Hall of Records",
                            color = tokens.textMuted,
                            fontSize = 11.sp
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = tokens.accentPrimary, fontSize = 12.sp)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    catalog.forEach { feat ->
                        val unlocked = feat.id in runRecords.unlockedFeats
                        val borderColor = if (unlocked) tokens.accentPrimary else tokens.borderColor.copy(alpha = 0.55f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (unlocked) tokens.elevatedSurfaceBg else tokens.shellBg,
                                    RoundedCornerShape(8.dp)
                                )
                                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = feat.title,
                                    color = if (unlocked) tokens.accentPrimary else tokens.textPrimary,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = if (unlocked) "UNLOCKED" else "LOCKED",
                                    color = if (unlocked) tokens.accentSecondary else tokens.textMuted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            }
                            Text(
                                text = feat.description,
                                color = if (unlocked) tokens.textPrimary else tokens.textMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
