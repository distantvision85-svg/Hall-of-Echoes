package com.hallofechoes.game.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hallofechoes.game.engine.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Leather-Bound Illuminated Arcane Grimoire Tome:
 * - One spell per folio page on warm aged parchment with sepia ink & crimson rubrication
 * - Custom Canvas-illustrated arcane spell circle & motif diagram for all 17 spells
 * - Dedicated ancient lore inscription per spell
 * - Animated 3D-feel page flip transition (tap Prev/Next or swipe left/right)
 */
@Composable
fun SpellbookDialog(
    caster: Champion,
    infiniteMana: Boolean,
    quickCastSpells: List<String> = emptyList(),
    onQueueSpell: (powerRune: String, sequence: List<String>) -> Unit,
    onCastSpell: (powerRune: String, sequence: List<String>) -> Unit,
    onPinQuickCast: (slotIndex: Int, spellName: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens

    var selectedPower by remember { mutableStateOf("SOL") }
    var selectedSchool by remember { mutableStateOf<SkillClass?>(null) }
    var pageIndex by remember { mutableStateOf(0) }
    var flipForward by remember { mutableStateOf(true) }

    val hasFlask = caster.hasEmptyFlask()
    val filteredSpells = remember(selectedSchool) {
        if (selectedSchool == null) RuneMagic.spellBook
        else RuneMagic.spellBook.filter { it.school == selectedSchool }
    }
    val safeIndex = pageIndex.coerceIn(0, (filteredSpells.size - 1).coerceAtLeast(0))
    val currentSpell = filteredSpells.getOrNull(safeIndex)

    fun turnPage(delta: Int) {
        if (filteredSpells.isEmpty()) return
        flipForward = delta >= 0
        pageIndex = (safeIndex + delta + filteredSpells.size) % filteredSpells.size
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 16.dp)
        ) {
            // Outer Stitched Dark-Leather Grimoire Cover with Brass Corner Clasps
            val coverShape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 14.dp, bottomEnd = 14.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(coverShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(tokens.tomeSpine, tokens.tomeLeather, tokens.tomeLeather, tokens.tomeSpine)
                        )
                    )
                    .border(2.dp, tokens.bronzeTrim, coverShape)
                    .padding(start = 10.dp, top = 8.dp, end = 8.dp, bottom = 10.dp)
            ) {
                // Stacked parchment page edges along the right & bottom of the tome
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 8.dp, bottomEnd = 8.dp))
                        .background(tokens.parchmentEdge)
                        .padding(end = 3.dp, bottom = 3.dp)
                ) {
                    // Main Illuminated Parchment Folio Sheet
                    val pageShape = RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 6.dp, bottomEnd = 6.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(pageShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        tokens.parchmentEdge,
                                        tokens.parchmentLight,
                                        tokens.parchmentMid,
                                        tokens.parchmentLight,
                                        tokens.parchmentEdge
                                    )
                                )
                            )
                            .border(1.dp, tokens.scrollRoller.copy(alpha = 0.65f), pageShape)
                    ) {
                        // Spine gutter shadow & crimson bookmark ribbon
                        Canvas(modifier = Modifier.matchParentSize()) {
                            // Left spine gutter shadow
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(tokens.tomeSpine.copy(alpha = 0.42f), Color.Transparent),
                                    startX = 0f,
                                    endX = 18.dp.toPx()
                                ),
                                topLeft = Offset.Zero,
                                size = Size(18.dp.toPx(), size.height)
                            )
                            // Crimson silk bookmark ribbon peeking from top-right
                            val rx = size.width - 24.dp.toPx()
                            val rw = 12.dp.toPx()
                            val rh = 26.dp.toPx()
                            val ribbon = Path().apply {
                                moveTo(rx, 0f)
                                lineTo(rx + rw, 0f)
                                lineTo(rx + rw, rh)
                                lineTo(rx + rw * 0.5f, rh - 7.dp.toPx())
                                lineTo(rx, rh)
                                close()
                            }
                            drawPath(ribbon, color = tokens.waxSeal)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Tome Header: Title + Caster MP / Flask status
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Arcane Grimoire",
                                        color = tokens.waxSeal,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )
                                    Text(
                                        text = "${caster.name} · MP ${caster.mana}/${caster.maxMana} · ${if (hasFlask) "Flask Ready" else "No Flask"}",
                                        color = tokens.parchmentInkMuted,
                                        fontFamily = FontFamily.Serif,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "Folio ${safeIndex + 1}/${filteredSpells.size}",
                                    color = tokens.parchmentInk,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(end = 18.dp)
                                )
                            }

                            // Compact Power Tier Strip (6 runes in one sleek inked row)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                RuneRow.POWER.runes.forEach { rune ->
                                    val active = rune == selectedPower
                                    val chipShape = RoundedCornerShape(4.dp)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(26.dp)
                                            .clip(chipShape)
                                            .background(if (active) tokens.waxSeal else tokens.parchmentEdge.copy(alpha = 0.45f))
                                            .border(
                                                1.dp,
                                                if (active) tokens.accentPrimary else tokens.parchmentInk.copy(alpha = 0.35f),
                                                chipShape
                                            )
                                            .clickable { selectedPower = rune }
                                    ) {
                                        Text(
                                            text = rune,
                                            color = if (active) tokens.parchmentLight else tokens.parchmentInk,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // School Filter Ribbon Tabs
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TomeSchoolTab("All (${RuneMagic.spellBook.size})", selectedSchool == null, Modifier.weight(1f)) {
                                    selectedSchool = null
                                    pageIndex = 0
                                }
                                TomeSchoolTab("Wizard", selectedSchool == SkillClass.WIZARD, Modifier.weight(1f)) {
                                    selectedSchool = SkillClass.WIZARD
                                    pageIndex = 0
                                }
                                TomeSchoolTab("Priest", selectedSchool == SkillClass.PRIEST, Modifier.weight(1f)) {
                                    selectedSchool = SkillClass.PRIEST
                                    pageIndex = 0
                                }
                            }

                            ScrollOrnamentDivider(warmParchment = true)

                            // ONE SPELL PER PAGE with Animated Page-Flip Transition + Horizontal Swipe
                            var dragAccum by remember { mutableStateOf(0f) }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(filteredSpells.size, safeIndex) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { dragAccum = 0f },
                                            onDragEnd = {
                                                if (dragAccum < -42f) turnPage(1)
                                                else if (dragAccum > 42f) turnPage(-1)
                                                dragAccum = 0f
                                            },
                                            onHorizontalDrag = { _, dragAmount ->
                                                dragAccum += dragAmount
                                            }
                                        )
                                    }
                            ) {
                                if (currentSpell != null) {
                                    AnimatedContent(
                                        targetState = currentSpell,
                                        transitionSpec = {
                                            val dir = if (flipForward) 1 else -1
                                            (slideInHorizontally(animationSpec = tween(260)) { w -> dir * (w / 2) } +
                                                fadeIn(animationSpec = tween(240))) togetherWith
                                                (slideOutHorizontally(animationSpec = tween(220)) { w -> -dir * (w / 2) } +
                                                    fadeOut(animationSpec = tween(180)))
                                        },
                                        label = "tome_page_flip"
                                    ) { spell ->
                                        val cost = if (infiniteMana) 0 else RuneMagic.manaCost(selectedPower, spell)
                                        val canAfford = caster.isAlive && caster.mana >= cost && (!spell.requiresEmptyFlask || hasFlask)
                                        val fullRunes = listOf(selectedPower) + spell.sequence

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer { cameraDistance = 14f * density }
                                        ) {
                                            // Spell Title + School & Mana Cost Seal
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = spell.name,
                                                        color = tokens.parchmentInk,
                                                        fontFamily = FontFamily.Serif,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 18.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = buildString {
                                                            append(spell.school.name.lowercase().replaceFirstChar { it.uppercase() })
                                                            append(" Circle")
                                                            if (spell.requiresEmptyFlask) append(" · Requires Flask")
                                                        },
                                                        color = tokens.waxSeal,
                                                        fontFamily = FontFamily.Serif,
                                                        fontStyle = FontStyle.Italic,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(if (caster.mana >= cost) tokens.scrollRoller else tokens.waxSeal)
                                                        .border(1.dp, tokens.accentPrimary, RoundedCornerShape(14.dp))
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = "$cost MP",
                                                        color = tokens.parchmentLight,
                                                        fontFamily = FontFamily.Serif,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.sp
                                                    )
                                                }
                                            }

                                            // ILLUSTRATED ARCANE SPELL DIAGRAM (Unique per spell!)
                                            ArcaneSpellDiagramCanvas(
                                                spell = spell,
                                                fullRunes = fullRunes,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(142.dp)
                                            )

                                            // Rune Incantation Banner
                                            Text(
                                                text = fullRunes.joinToString("  ✦  "),
                                                color = tokens.waxSeal,
                                                fontFamily = FontFamily.Serif,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                textAlign = TextAlign.Center
                                            )

                                            // Effect Description
                                            Text(
                                                text = spell.description,
                                                color = tokens.parchmentInk,
                                                fontFamily = FontFamily.Serif,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(horizontal = 6.dp)
                                            )

                                            // Ancient Illuminated Lore Inscription
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(tokens.parchmentEdge.copy(alpha = 0.28f))
                                                    .border(1.dp, tokens.parchmentInk.copy(alpha = 0.22f), RoundedCornerShape(5.dp))
                                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                            ) {
                                                Text(
                                                    text = "\"${spellLoreFor(spell.effect)}\"",
                                                    color = tokens.parchmentInkMuted,
                                                    fontFamily = FontFamily.Serif,
                                                    fontStyle = FontStyle.Italic,
                                                    fontSize = 11.sp,
                                                    lineHeight = 15.sp,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }

                                            // Cast & Queue Actions
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                WaxSealButton(
                                                    label = "Queue Runes",
                                                    primary = false,
                                                    warmParchment = true,
                                                    modifier = Modifier.weight(1f),
                                                    onClick = {
                                                        onQueueSpell(selectedPower, spell.sequence)
                                                        onDismiss()
                                                    }
                                                )
                                                WaxSealButton(
                                                    label = if (spell.requiresEmptyFlask && !hasFlask) "Need Flask" else "Cast Spell",
                                                    primary = true,
                                                    warmParchment = true,
                                                    enabled = canAfford,
                                                    modifier = Modifier.weight(1f),
                                                    onClick = {
                                                        onCastSpell(selectedPower, spell.sequence)
                                                        onDismiss()
                                                    }
                                                )
                                            }

                                            // Quick-Cast Pin Strip
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                (0 until 3).forEach { slotIdx ->
                                                    val pinnedHere = quickCastSpells.getOrNull(slotIdx) == spell.name
                                                    val pinShape = RoundedCornerShape(4.dp)
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(28.dp)
                                                            .clip(pinShape)
                                                            .background(
                                                                if (pinnedHere) tokens.scrollRoller
                                                                else tokens.parchmentEdge.copy(alpha = 0.35f)
                                                            )
                                                            .border(
                                                                1.dp,
                                                                if (pinnedHere) tokens.accentPrimary else tokens.parchmentInk.copy(alpha = 0.3f),
                                                                pinShape
                                                            )
                                                            .clickable { onPinQuickCast(slotIdx, spell.name) }
                                                    ) {
                                                        Text(
                                                            text = if (pinnedHere) "Slot ${slotIdx + 1} ★" else "Pin ${slotIdx + 1}",
                                                            color = if (pinnedHere) tokens.parchmentLight else tokens.parchmentInk,
                                                            fontFamily = FontFamily.Serif,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 10.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            ScrollOrnamentDivider(warmParchment = true)

                            // Page-Flip Controls + Close Tome Button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WaxSealButton(
                                    label = "◀ Prev",
                                    primary = false,
                                    warmParchment = true,
                                    onClick = { turnPage(-1) }
                                )
                                WaxSealButton(
                                    label = "Close Tome",
                                    primary = true,
                                    warmParchment = true,
                                    onClick = onDismiss
                                )
                                WaxSealButton(
                                    label = "Next ▶",
                                    primary = false,
                                    warmParchment = true,
                                    onClick = { turnPage(1) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TomeSchoolTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val shape = RoundedCornerShape(4.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(28.dp)
            .clip(shape)
            .background(if (selected) tokens.scrollRoller else tokens.parchmentEdge.copy(alpha = 0.32f))
            .border(1.dp, if (selected) tokens.accentPrimary else tokens.parchmentInk.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) tokens.parchmentLight else tokens.parchmentInk,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

/**
 * Custom Canvas-drawn illuminated arcane diagram tailored to each spell's SpellEffect & Rune Sequence.
 */
@Composable
private fun ArcaneSpellDiagramCanvas(
    spell: SpellDefinition,
    fullRunes: List<String>,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUiBlueprint.current.tokens
    val primaryPigment = when (spell.effect) {
        SpellEffect.LIGHT, SpellEffect.FIREBALL, SpellEffect.FIRE_SHIELD -> tokens.waxSeal
        SpellEffect.POISON_BOLT, SpellEffect.BREW_STAMINA_POTION, SpellEffect.BREW_CURE_POTION -> tokens.gemEmerald
        SpellEffect.LIGHTNING_BOLT, SpellEffect.TRUE_SIGHT, SpellEffect.FREEZE_FOES, SpellEffect.BREW_MANA_POTION -> tokens.gemSapphire
        SpellEffect.DISPEL_SHADOW, SpellEffect.OPEN_DOOR -> tokens.runeVex
        SpellEffect.BREW_HEALTH_POTION, SpellEffect.PARTY_HEAL, SpellEffect.REVIVE_ALLY -> tokens.waxSeal
        else -> tokens.scrollRoller
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tokens.parchmentLight.copy(alpha = 0.65f))
            .border(1.dp, tokens.parchmentInk.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val outerR = size.minDimension * 0.44f
            val innerR = outerR * 0.74f
            val ink = tokens.parchmentInk
            val inkSoft = tokens.parchmentInk.copy(alpha = 0.38f)

            // Soft alchemical pigment wash behind the magic circle
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryPigment.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = outerR * 1.15f
                ),
                radius = outerR * 1.15f,
                center = Offset(cx, cy)
            )

            // Outer double astrolabe rings & 12 degree ticks
            drawCircle(ink, radius = outerR, center = Offset(cx, cy), style = Stroke(width = 1.8.dp.toPx()))
            drawCircle(inkSoft, radius = outerR * 0.90f, center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))
            drawCircle(inkSoft, radius = innerR, center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))

            for (deg in 0 until 360 step 30) {
                val rad = deg * PI.toFloat() / 180f
                val p1 = Offset(cx + cos(rad) * (outerR * 0.90f), cy + sin(rad) * (outerR * 0.90f))
                val p2 = Offset(cx + cos(rad) * outerR, cy + sin(rad) * outerR)
                drawLine(ink, p1, p2, strokeWidth = 1.3.dp.toPx())
            }

            // Inscribed Rune Constellation Polygon connecting the spell's runes
            val nodeCount = fullRunes.size.coerceAtLeast(3)
            val nodePts = (0 until nodeCount).map { i ->
                val angle = (-90f + i * (360f / nodeCount)) * PI.toFloat() / 180f
                Offset(cx + cos(angle) * innerR, cy + sin(angle) * innerR)
            }
            if (nodePts.size >= 3) {
                val poly = Path().apply {
                    moveTo(nodePts.first().x, nodePts.first().y)
                    nodePts.drop(1).forEach { lineTo(it.x, it.y) }
                    close()
                }
                drawPath(poly, color = primaryPigment.copy(alpha = 0.55f), style = Stroke(width = 1.4.dp.toPx()))
            }
            nodePts.forEachIndexed { idx, pt ->
                val nodeColor = tokens.runeElementColor(fullRunes.getOrElse(idx) { "SOL" }, idx)
                drawCircle(tokens.parchmentLight, radius = 5.5.dp.toPx(), center = pt)
                drawCircle(nodeColor, radius = 4.dp.toPx(), center = pt)
                drawCircle(ink, radius = 5.5.dp.toPx(), center = pt, style = Stroke(width = 1.dp.toPx()))
            }

            // Center Spell-Specific Illuminated Motif
            val m = innerR * 0.62f
            val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            when (spell.effect) {
                SpellEffect.LIGHT -> {
                    // Radiant 12-ray sun & torch flame
                    drawCircle(primaryPigment, radius = m * 0.42f, center = Offset(cx, cy), style = stroke)
                    for (deg in 0 until 360 step 30) {
                        val r = deg * PI.toFloat() / 180f
                        val len = if (deg % 60 == 0) m else m * 0.72f
                        drawLine(
                            primaryPigment,
                            Offset(cx + cos(r) * m * 0.52f, cy + sin(r) * m * 0.52f),
                            Offset(cx + cos(r) * len, cy + sin(r) * len),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
                SpellEffect.FIREBALL, SpellEffect.FIRE_SHIELD -> {
                    // Blazing flame crest & ember halo
                    val flame = Path().apply {
                        moveTo(cx, cy - m)
                        quadraticTo(cx + m * 0.9f, cy - m * 0.1f, cx + m * 0.5f, cy + m * 0.75f)
                        quadraticTo(cx, cy + m * 1.0f, cx - m * 0.5f, cy + m * 0.75f)
                        quadraticTo(cx - m * 0.9f, cy - m * 0.1f, cx, cy - m)
                        close()
                    }
                    drawPath(flame, color = primaryPigment.copy(alpha = 0.28f))
                    drawPath(flame, color = primaryPigment, style = stroke)
                    drawCircle(tokens.accentPrimary, radius = m * 0.26f, center = Offset(cx, cy + m * 0.18f))
                }
                SpellEffect.POISON_BOLT -> {
                    // Barbed venom dart + spiral droplets
                    drawLine(primaryPigment, Offset(cx - m * 0.8f, cy + m * 0.7f), Offset(cx + m * 0.8f, cy - m * 0.7f), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    val tip = Path().apply {
                        moveTo(cx + m * 0.9f, cy - m * 0.8f)
                        lineTo(cx + m * 0.25f, cy - m * 0.65f)
                        lineTo(cx + m * 0.65f, cy - m * 0.25f)
                        close()
                    }
                    drawPath(tip, color = primaryPigment)
                    drawCircle(primaryPigment, radius = 3.5.dp.toPx(), center = Offset(cx - m * 0.3f, cy - m * 0.35f))
                    drawCircle(primaryPigment, radius = 3.dp.toPx(), center = Offset(cx + m * 0.35f, cy + m * 0.4f))
                }
                SpellEffect.LIGHTNING_BOLT -> {
                    // Jagged storm bolt
                    val bolt = Path().apply {
                        moveTo(cx + m * 0.2f, cy - m)
                        lineTo(cx - m * 0.45f, cy - m * 0.05f)
                        lineTo(cx + m * 0.1f, cy - m * 0.05f)
                        lineTo(cx - m * 0.25f, cy + m)
                        lineTo(cx + m * 0.5f, cy + m * 0.05f)
                        lineTo(cx - m * 0.05f, cy + m * 0.05f)
                        close()
                    }
                    drawPath(bolt, color = primaryPigment.copy(alpha = 0.28f))
                    drawPath(bolt, color = primaryPigment, style = stroke)
                }
                SpellEffect.TRUE_SIGHT -> {
                    // All-seeing arcane eye
                    val eye = Path().apply {
                        moveTo(cx - m, cy)
                        quadraticTo(cx, cy - m * 0.85f, cx + m, cy)
                        quadraticTo(cx, cy + m * 0.85f, cx - m, cy)
                        close()
                    }
                    drawPath(eye, color = primaryPigment.copy(alpha = 0.2f))
                    drawPath(eye, color = primaryPigment, style = stroke)
                    drawCircle(primaryPigment, radius = m * 0.34f, center = Offset(cx, cy), style = stroke)
                    drawCircle(ink, radius = m * 0.14f, center = Offset(cx, cy))
                }
                SpellEffect.FREEZE_FOES -> {
                    // Temporal hourglass + frost star
                    val hg = Path().apply {
                        moveTo(cx - m * 0.6f, cy - m * 0.85f)
                        lineTo(cx + m * 0.6f, cy - m * 0.85f)
                        lineTo(cx - m * 0.6f, cy + m * 0.85f)
                        lineTo(cx + m * 0.6f, cy + m * 0.85f)
                        close()
                    }
                    drawPath(hg, color = primaryPigment.copy(alpha = 0.22f))
                    drawPath(hg, color = primaryPigment, style = stroke)
                    drawLine(ink, Offset(cx - m * 0.8f, cy), Offset(cx + m * 0.8f, cy), strokeWidth = 1.4.dp.toPx())
                }
                SpellEffect.BREW_HEALTH_POTION,
                SpellEffect.BREW_STAMINA_POTION,
                SpellEffect.BREW_MANA_POTION,
                SpellEffect.BREW_CURE_POTION -> {
                    // Illustrated alchemical potion flask
                    drawRect(ink, Offset(cx - m * 0.18f, cy - m * 0.85f), Size(m * 0.36f, m * 0.42f), style = stroke)
                    drawCircle(primaryPigment.copy(alpha = 0.38f), radius = m * 0.56f, center = Offset(cx, cy + m * 0.22f))
                    drawCircle(ink, radius = m * 0.56f, center = Offset(cx, cy + m * 0.22f), style = stroke)
                    drawCircle(tokens.parchmentLight, radius = m * 0.14f, center = Offset(cx - m * 0.18f, cy + m * 0.08f))
                }
                SpellEffect.PARTY_SHIELD -> {
                    // Heraldic kite shield
                    val shield = Path().apply {
                        moveTo(cx - m * 0.7f, cy - m * 0.75f)
                        lineTo(cx + m * 0.7f, cy - m * 0.75f)
                        lineTo(cx + m * 0.62f, cy + m * 0.1f)
                        lineTo(cx, cy + m * 0.92f)
                        lineTo(cx - m * 0.62f, cy + m * 0.1f)
                        close()
                    }
                    drawPath(shield, color = primaryPigment.copy(alpha = 0.26f))
                    drawPath(shield, color = ink, style = stroke)
                    drawLine(primaryPigment, Offset(cx, cy - m * 0.7f), Offset(cx, cy + m * 0.85f), strokeWidth = 2.dp.toPx())
                    drawLine(primaryPigment, Offset(cx - m * 0.6f, cy - m * 0.1f), Offset(cx + m * 0.6f, cy - m * 0.1f), strokeWidth = 2.dp.toPx())
                }
                SpellEffect.PARTY_HEAL, SpellEffect.REVIVE_ALLY -> {
                    // Radiant sanctuary ankh / cross
                    drawCircle(primaryPigment, radius = m * 0.32f, center = Offset(cx, cy - m * 0.42f), style = stroke)
                    drawLine(primaryPigment, Offset(cx, cy - m * 0.1f), Offset(cx, cy + m * 0.88f), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(primaryPigment, Offset(cx - m * 0.6f, cy + m * 0.18f), Offset(cx + m * 0.6f, cy + m * 0.18f), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                }
                SpellEffect.OPEN_DOOR -> {
                    // Arcane skeleton key sigil
                    drawCircle(primaryPigment, radius = m * 0.35f, center = Offset(cx - m * 0.42f, cy), style = stroke)
                    drawLine(primaryPigment, Offset(cx - m * 0.08f, cy), Offset(cx + m * 0.82f, cy), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(primaryPigment, Offset(cx + m * 0.52f, cy), Offset(cx + m * 0.52f, cy + m * 0.35f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(primaryPigment, Offset(cx + m * 0.78f, cy), Offset(cx + m * 0.78f, cy + m * 0.42f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
                }
                SpellEffect.TELEKINESIS -> {
                    // Triple gale force chevrons
                    listOf(-0.42f, 0f, 0.42f).forEach { shift ->
                        val p = Path().apply {
                            moveTo(cx - m * 0.5f, cy + m * (shift - 0.25f))
                            lineTo(cx + m * 0.45f, cy + m * shift)
                            lineTo(cx - m * 0.5f, cy + m * (shift + 0.25f))
                        }
                        drawPath(p, color = primaryPigment, style = stroke)
                    }
                }
                else -> {
                    // Spectral vortex / crescent dispel sigil
                    drawCircle(primaryPigment, radius = m * 0.65f, center = Offset(cx, cy), style = stroke)
                    drawCircle(ink, radius = m * 0.3f, center = Offset(cx, cy), style = stroke)
                    drawLine(primaryPigment, Offset(cx - m * 0.85f, cy - m * 0.85f), Offset(cx + m * 0.85f, cy + m * 0.85f), strokeWidth = 1.8.dp.toPx())
                }
            }
        }
    }
}

private fun spellLoreFor(effect: SpellEffect): String = when (effect) {
    SpellEffect.LIGHT -> "Inscribed by Archmage Solen on the first descent; its ember-light refuses to yield even to the deepest Abyssal dark."
    SpellEffect.FIREBALL -> "Born in the forge-fires of the Clockwork Vault, this compressed cinder detonates upon impact with thunderous heat."
    SpellEffect.POISON_BOLT -> "Distilled from the whispering spores of the lower crypts, a single venomous dart corrodes armor and bone alike."
    SpellEffect.LIGHTNING_BOLT -> "Captures the captive static of the Echo Sanctum's copper spires and unleashes it down straight stone corridors."
    SpellEffect.DISPEL_SHADOW -> "Woven to unravel bound spirits and echo-wraiths; where its violet mist passes, phantom forms dissolve."
    SpellEffect.OPEN_DOOR -> "The locksmiths of old carved this resonance key so watchmen might unbar iron portcullises from afar."
    SpellEffect.TELEKINESIS -> "A sharp pulse of compressed corridor air that hurls lunging beasts back onto flagstones and waiting traps."
    SpellEffect.TRUE_SIGHT -> "Anoints the caster's gaze with silver resonance, laying bare false masonry and veiled subterranean pitfalls."
    SpellEffect.FREEZE_FOES -> "Briefly binds local echoes into amber stillness, halting nearby foes mid-stride while the party regroups."
    SpellEffect.BREW_HEALTH_POTION -> "Channeled into a clean glass flask, vital runes condense into crimson nectar that knits torn flesh."
    SpellEffect.BREW_STAMINA_POTION -> "Earth-bound vigor steeped in emerald resonance, restoring weary limbs during long marches through the dark."
    SpellEffect.BREW_MANA_POTION -> "Draws stray aether from the dungeon's ley-lines into a glowing sapphire draught of pure arcane reserve."
    SpellEffect.BREW_CURE_POTION -> "Neutralizes crypt toxins and mends jagged battle wounds through the ancient priestly art of purification."
    SpellEffect.PARTY_SHIELD -> "Calls an invisible mantle of carved granite around all four champions, blunting blades and renewing breath."
    SpellEffect.PARTY_HEAL -> "A hymn of the Sanctuary order that washes over every standing companion with warm restorative grace."
    SpellEffect.FIRE_SHIELD -> "Kindles a golden corona around the party that simultaneously wards off searing flame and brightens the hall."
    SpellEffect.REVIVE_ALLY -> "The highest rite of the Altar of Vi—reaching beyond the silence to summon a fallen champion back to the light."
}
