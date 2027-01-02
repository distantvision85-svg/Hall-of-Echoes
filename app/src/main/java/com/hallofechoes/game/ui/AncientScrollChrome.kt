package com.hallofechoes.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Shared Ancient Scroll dialog chrome: carved wooden scroll rollers with brass finial end-caps,
 * coiled parchment shadow, double-ruled manuscript border, and Gothic corner flourishes.
 *
 * Set [warmParchment] = true for sunlit aged parchment with dark sepia ink (Echo Mirror, Fallen, etc.)
 * or false for charred dark-vellum scroll (Settings, Automap, Codex, Bestiary, Saves, etc.) so
 * existing light-on-dark content stays high-contrast while wrapped in an unmistakable ancient scroll.
 */
@Composable
fun AncientScrollDialog(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    warmParchment: Boolean = false,
    closeLabel: String = "Close",
    headerContent: (@Composable () -> Unit)? = null,
    footerActions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Top carved wooden scroll roller with brass finials
                AncientScrollRollerBar(isTop = true)

                // Parchment / Vellum scroll sheet body
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .background(
                            brush = if (warmParchment) {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        tokens.parchmentEdge,
                                        tokens.parchmentLight,
                                        tokens.parchmentMid,
                                        tokens.parchmentLight,
                                        tokens.parchmentEdge
                                    )
                                )
                            } else {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        tokens.tomeSpine,
                                        tokens.scrollVellumDark,
                                        tokens.modalCard,
                                        tokens.scrollVellumDark,
                                        tokens.tomeSpine
                                    )
                                )
                            }
                        )
                        .border(
                            width = 2.dp,
                            color = if (warmParchment) tokens.scrollRoller else tokens.bronzeTrim
                        )
                ) {
                    // Subtle parchment fiber grain, roller shadow, & ornamental double-rule corner flourishes
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val ruleColor = if (warmParchment) {
                            tokens.parchmentInk.copy(alpha = 0.32f)
                        } else {
                            tokens.bronzeTrim.copy(alpha = 0.35f)
                        }
                        val grainColor = if (warmParchment) {
                            tokens.parchmentInk.copy(alpha = 0.045f)
                        } else {
                            tokens.parchmentEdge.copy(alpha = 0.045f)
                        }

                        // Subtle horizontal laid-paper parchment grain
                        val step = 18.dp.toPx()
                        var y = step
                        while (y < size.height) {
                            drawLine(grainColor, Offset(8f, y), Offset(size.width - 8f, y), strokeWidth = 1f)
                            y += step
                        }

                        // Top & bottom curled scroll cast shadow
                        val shadowH = 12.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(tokens.shellBg.copy(alpha = 0.42f), Color.Transparent),
                                startY = 0f,
                                endY = shadowH
                            ),
                            topLeft = Offset.Zero,
                            size = Size(size.width, shadowH)
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, tokens.shellBg.copy(alpha = 0.42f)),
                                startY = size.height - shadowH,
                                endY = size.height
                            ),
                            topLeft = Offset(0f, size.height - shadowH),
                            size = Size(size.width, shadowH)
                        )

                        // Inner double-ruled ornamental ink frame
                        val pad = 7.dp.toPx()
                        drawRect(
                            color = ruleColor,
                            topLeft = Offset(pad, pad),
                            size = Size((size.width - pad * 2f).coerceAtLeast(1f), (size.height - pad * 2f).coerceAtLeast(1f)),
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Corner ink diamonds
                        val c = pad + 4.dp.toPx()
                        val d = 3.dp.toPx()
                        listOf(
                            Offset(c, c),
                            Offset(size.width - c, c),
                            Offset(c, size.height - c),
                            Offset(size.width - c, size.height - c)
                        ).forEach { pt ->
                            drawCircle(color = ruleColor, radius = d, center = pt)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Illuminated Scroll Header
                        if (headerContent != null) {
                            headerContent()
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = title,
                                    color = if (warmParchment) tokens.waxSeal else tokens.accentPrimary,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        color = if (warmParchment) tokens.parchmentInkMuted else tokens.textMuted,
                                        fontFamily = FontFamily.Serif,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Ornamental divider rule with center diamond
                        ScrollOrnamentDivider(warmParchment = warmParchment)

                        // Scroll Body Content
                        content()

                        // Footer Action Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (footerActions != null) {
                                footerActions()
                            } else {
                                WaxSealButton(
                                    label = closeLabel,
                                    primary = true,
                                    warmParchment = warmParchment,
                                    onClick = onDismiss
                                )
                            }
                        }
                    }
                }

                // Bottom carved wooden scroll roller with brass finials
                AncientScrollRollerBar(isTop = false)
            }
        }
    }
}

@Composable
fun AncientScrollRollerBar(
    isTop: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUiBlueprint.current.tokens
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(18.dp)
    ) {
        val capW = 14.dp.toPx()
        val rodTop = 2.dp.toPx()
        val rodH = size.height - 4.dp.toPx()

        // Left & right turned brass finial knobs
        val knobGrad = Brush.verticalGradient(
            colors = listOf(tokens.accentPrimary, tokens.bronzeTrim, tokens.scrollRoller)
        )
        drawRoundRect(
            brush = knobGrad,
            topLeft = Offset(0f, 0f),
            size = Size(capW, size.height),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        drawRoundRect(
            brush = knobGrad,
            topLeft = Offset(size.width - capW, 0f),
            size = Size(capW, size.height),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )

        // Main cylindrical carved wood dowel
        val woodColors = if (isTop) {
            listOf(tokens.tomeSpine, tokens.scrollRollerHighlight, tokens.scrollRoller, tokens.tomeSpine)
        } else {
            listOf(tokens.tomeSpine, tokens.scrollRoller, tokens.scrollRollerHighlight, tokens.tomeSpine)
        }
        drawRoundRect(
            brush = Brush.verticalGradient(colors = woodColors),
            topLeft = Offset(capW - 2f, rodTop),
            size = Size((size.width - capW * 2f + 4f).coerceAtLeast(1f), rodH),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )

        // Brass collar rings at both ends of the wooden dowel
        val ringW = 4.dp.toPx()
        drawRect(tokens.bronzeTrim, Offset(capW, rodTop), Size(ringW, rodH))
        drawRect(tokens.bronzeTrim, Offset(size.width - capW - ringW, rodTop), Size(ringW, rodH))
    }
}

@Composable
fun ScrollOrnamentDivider(
    warmParchment: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUiBlueprint.current.tokens
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val lineColor = if (warmParchment) {
            tokens.parchmentInk.copy(alpha = 0.45f)
        } else {
            tokens.bronzeTrim.copy(alpha = 0.6f)
        }
        val gemColor = if (warmParchment) tokens.waxSeal else tokens.accentPrimary
        val cy = size.height * 0.5f
        val cx = size.width * 0.5f
        drawLine(lineColor, Offset(4f, cy), Offset(cx - 10.dp.toPx(), cy), strokeWidth = 1.dp.toPx())
        drawLine(lineColor, Offset(cx + 10.dp.toPx(), cy), Offset(size.width - 4f, cy), strokeWidth = 1.dp.toPx())
        drawCircle(gemColor, radius = 3.2.dp.toPx(), center = Offset(cx, cy))
        drawCircle(lineColor, radius = 1.6.dp.toPx(), center = Offset(cx - 8.dp.toPx(), cy))
        drawCircle(lineColor, radius = 1.6.dp.toPx(), center = Offset(cx + 8.dp.toPx(), cy))
    }
}

@Composable
fun WaxSealButton(
    label: String,
    primary: Boolean = true,
    warmParchment: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val shape = RoundedCornerShape(6.dp)
    val bg = when {
        primary -> tokens.waxSeal
        warmParchment -> tokens.parchmentMid
        else -> tokens.buttonFill
    }
    val border = when {
        primary -> tokens.accentPrimary.copy(alpha = 0.85f)
        warmParchment -> tokens.parchmentInk.copy(alpha = 0.65f)
        else -> tokens.bronzeTrim
    }
    val textColor = when {
        primary -> tokens.parchmentLight
        warmParchment -> tokens.parchmentInk
        else -> tokens.accentPrimary
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(bg)
            .border(1.2.dp, border, shape)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


/**
 * Drop-in Ancient Scroll container replacing generic Material Surface inside Dialogs
 * (Settings, Lore Codex, Bestiary, Feats, Victory) so every menu has carved wooden scroll rollers,
 * coiled parchment shadow, double-ruled ink border, and Gothic corner flourishes.
 */
@Composable
fun AncientScrollSurface(
    modifier: Modifier = Modifier,
    warmParchment: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        AncientScrollRollerBar(isTop = true)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .padding(horizontal = 10.dp)
                .background(
                    brush = if (warmParchment) {
                        Brush.verticalGradient(
                            colors = listOf(
                                tokens.parchmentEdge,
                                tokens.parchmentLight,
                                tokens.parchmentMid,
                                tokens.parchmentLight,
                                tokens.parchmentEdge
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                tokens.tomeSpine,
                                tokens.scrollVellumDark,
                                tokens.modalCard,
                                tokens.scrollVellumDark,
                                tokens.tomeSpine
                            )
                        )
                    }
                )
                .border(2.dp, if (warmParchment) tokens.scrollRoller else tokens.bronzeTrim)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val ruleColor = if (warmParchment) tokens.parchmentInk.copy(alpha = 0.32f) else tokens.bronzeTrim.copy(alpha = 0.35f)
                val grainColor = if (warmParchment) tokens.parchmentInk.copy(alpha = 0.045f) else tokens.parchmentEdge.copy(alpha = 0.045f)
                val step = 18.dp.toPx()
                var y = step
                while (y < size.height) {
                    drawLine(grainColor, Offset(8f, y), Offset(size.width - 8f, y), strokeWidth = 1f)
                    y += step
                }
                val pad = 6.dp.toPx()
                drawRect(
                    color = ruleColor,
                    topLeft = Offset(pad, pad),
                    size = Size((size.width - pad * 2f).coerceAtLeast(1f), (size.height - pad * 2f).coerceAtLeast(1f)),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            content()
        }
        AncientScrollRollerBar(isTop = false)
    }
}
