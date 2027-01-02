package com.hallofechoes.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.*

private sealed interface SelectedGearTarget {
    data class Equipped(val slot: EquipmentSlot) : SelectedGearTarget
    data class Backpack(val index: Int) : SelectedGearTarget
}

/**
 * Classic Diablo / Icewind Dale Illustrated Equipment Paper-Doll + Grid Backpack
 * wrapped inside an Ancient Scroll dialog frame.
 */
@Composable
fun ChampionInventoryDialog(
    champion: Champion,
    partyMembers: List<Pair<Int, String>> = emptyList(),
    onEquip: (Int) -> Unit,
    onUnequip: (EquipmentSlot) -> Unit,
    onConsume: (Int) -> Unit,
    onThrow: (Int) -> Unit,
    onDrop: (Int) -> Unit,
    onTransfer: (backpackIndex: Int, targetChampIndex: Int) -> Unit = { _, _ -> },
    onForgeUpgrade: (EquipmentSlot) -> Unit = {},
    onDismiss: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val art = LocalArtBank.current
    val portraitBmp = art.portrait(champion.name)
    val deadFilter = if (champion.isAlive) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

    var selectedTarget by remember(champion.id) {
        mutableStateOf<SelectedGearTarget?>(
            when {
                champion.rightHand != null -> SelectedGearTarget.Equipped(EquipmentSlot.RIGHT_HAND)
                champion.backpack.isNotEmpty() -> SelectedGearTarget.Backpack(0)
                else -> null
            }
        )
    }

    // Keep selection valid after equip/stow/drop/transfer
    LaunchedEffect(champion.backpack.size, champion.rightHand, champion.torsoArmor, champion.headArmor, champion.legsArmor, champion.feetArmor, champion.leftHand) {
        val current = selectedTarget
        if (current is SelectedGearTarget.Backpack && current.index >= champion.backpack.size) {
            selectedTarget = if (champion.backpack.isNotEmpty()) SelectedGearTarget.Backpack(0) else null
        } else if (current is SelectedGearTarget.Equipped && champion.equippedItem(current.slot) == null) {
            selectedTarget = null
        }
    }

    val badge = if (champion.reincarnated) " [Reincarnated]" else ""
    val loadText = String.format("%.1f / %.1f kg%s", champion.totalLoadKg(), champion.maxCarryKg(), if (champion.isOverburdened()) " (HEAVY)" else "")

    AncientScrollDialog(
        title = "${champion.name} — ${champion.title}$badge",
        subtitle = "DEF ${champion.totalDefense()}  •  Load $loadText",
        onDismiss = onDismiss,
        warmParchment = false,
        headerContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(tokens.slotRecess)
                        .border(1.5.dp, tokens.bronzeTrim, RoundedCornerShape(6.dp))
                ) {
                    if (portraitBmp != null) {
                        Image(
                            bitmap = portraitBmp,
                            contentDescription = champion.name,
                            contentScale = ContentScale.Crop,
                            colorFilter = deadFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${champion.name} — ${champion.title}$badge",
                        color = tokens.accentPrimary,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "DEF ${champion.totalDefense()}  •  Load $loadText",
                        color = tokens.textMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "HP ${champion.hp}/${champion.maxHp} · STA ${champion.stamina}/${champion.maxStamina} · MP ${champion.mana}/${champion.maxMana}",
                        color = tokens.textPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 470.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact RPG Attribute & Skill Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(tokens.slotRecess)
                    .border(1.dp, tokens.slotIronBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "STR ${champion.strength} · DEX ${champion.dexterity} · WIS ${champion.wisdom} · VIT ${champion.vitality} · Anti-M ${champion.antiMagic} · Anti-F ${champion.antiFire}",
                        color = tokens.textPrimary,
                        fontSize = 10.sp
                    )
                    val needsSustenance = champion.isAlive && (champion.food < 200 || champion.water < 200)
                    Text(
                        text = "FTR ${champion.skillLevel(SkillClass.FIGHTER)} · NIN ${champion.skillLevel(SkillClass.NINJA)} · PRI ${champion.skillLevel(SkillClass.PRIEST)} · WIZ ${champion.skillLevel(SkillClass.WIZARD)}  |  Food ${champion.food} · Water ${champion.water}",
                        color = if (needsSustenance) tokens.runeSol else tokens.accentSecondary,
                        fontSize = 10.sp
                    )
                    if (champion.isAlive && champion.poisonTicks > 0) {
                        Text("Status: Poisoned", color = tokens.runeKai, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    if (champion.wounds.isNotEmpty()) {
                        Text("Wounds: ${champion.wounds.joinToString(", ") { it.name }}", color = tokens.danger, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // DIABLO / ICEWIND DALE ILLUSTRATED PAPER-DOLL EQUIPMENT PANEL
            Text(
                text = "EQUIPPED GEAR",
                color = tokens.accentPrimary,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(tokens.tomeSpine, tokens.slotRecess, tokens.tomeSpine)
                        )
                    )
                    .border(1.5.dp, tokens.bronzeTrim.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                // Heroic humanoid paper-doll silhouette etched behind the equipment sockets
                Canvas(modifier = Modifier.matchParentSize()) {
                    val cx = size.width * 0.5f
                    val silColor = tokens.bronzeTrim.copy(alpha = 0.14f)
                    val lineColor = tokens.bronzeTrim.copy(alpha = 0.24f)
                    // Head silhouette
                    drawCircle(silColor, radius = 16.dp.toPx(), center = Offset(cx, 26.dp.toPx()))
                    // Shoulders & armored torso
                    val torso = Path().apply {
                        moveTo(cx - 32.dp.toPx(), 54.dp.toPx())
                        lineTo(cx + 32.dp.toPx(), 54.dp.toPx())
                        lineTo(cx + 22.dp.toPx(), 124.dp.toPx())
                        lineTo(cx - 22.dp.toPx(), 124.dp.toPx())
                        close()
                    }
                    drawPath(torso, color = silColor)
                    // Arms reaching to Left/Right hand sockets
                    drawLine(lineColor, Offset(cx - 32.dp.toPx(), 64.dp.toPx()), Offset(cx - 64.dp.toPx(), 94.dp.toPx()), strokeWidth = 10.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(lineColor, Offset(cx + 32.dp.toPx(), 64.dp.toPx()), Offset(cx + 64.dp.toPx(), 94.dp.toPx()), strokeWidth = 10.dp.toPx(), cap = StrokeCap.Round)
                    // Legs down to Greaves & Boots
                    drawLine(lineColor, Offset(cx - 14.dp.toPx(), 124.dp.toPx()), Offset(cx - 22.dp.toPx(), 182.dp.toPx()), strokeWidth = 12.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(lineColor, Offset(cx + 14.dp.toPx(), 124.dp.toPx()), Offset(cx + 22.dp.toPx(), 182.dp.toPx()), strokeWidth = 12.dp.toPx(), cap = StrokeCap.Round)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Row 1: HEAD
                    PaperDollSlotTile(
                        slot = EquipmentSlot.HEAD,
                        label = "HEAD",
                        item = champion.headArmor,
                        selected = selectedTarget == SelectedGearTarget.Equipped(EquipmentSlot.HEAD),
                        modifier = Modifier.size(62.dp, 56.dp),
                        onClick = { selectedTarget = SelectedGearTarget.Equipped(EquipmentSlot.HEAD) }
                    )

                    // Row 2: RIGHT HAND | TORSO | LEFT HAND
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PaperDollSlotTile(
                            slot = EquipmentSlot.RIGHT_HAND,
                            label = "WEAPON",
                            item = champion.rightHand,
                            selected = selectedTarget == SelectedGearTarget.Equipped(EquipmentSlot.RIGHT_HAND),
                            modifier = Modifier.size(72.dp, 68.dp),
                            onClick = { selectedTarget = SelectedGearTarget.Equipped(EquipmentSlot.RIGHT_HAND) }
                        )
                        PaperDollSlotTile(
                            slot = EquipmentSlot.TORSO,
                            label = "ARMOR",
                            item = champion.torsoArmor,
                            selected = selectedTarget == SelectedGearTarget.Equipped(EquipmentSlot.TORSO),
                            modifier = Modifier.size(74.dp, 74.dp),
                            onClick = { selectedTarget = SelectedGearTarget.Equipped(EquipmentSlot.TORSO) }
                        )
                        PaperDollSlotTile(
                            slot = EquipmentSlot.LEFT_HAND,
                            label = "OFFHAND",
                            item = champion.leftHand,
                            selected = selectedTarget == SelectedGearTarget.Equipped(EquipmentSlot.LEFT_HAND),
                            modifier = Modifier.size(72.dp, 68.dp),
                            onClick = { selectedTarget = SelectedGearTarget.Equipped(EquipmentSlot.LEFT_HAND) }
                        )
                    }

                    // Row 3: LEGS | FEET
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PaperDollSlotTile(
                            slot = EquipmentSlot.LEGS,
                            label = "LEGS",
                            item = champion.legsArmor,
                            selected = selectedTarget == SelectedGearTarget.Equipped(EquipmentSlot.LEGS),
                            modifier = Modifier.size(68.dp, 56.dp),
                            onClick = { selectedTarget = SelectedGearTarget.Equipped(EquipmentSlot.LEGS) }
                        )
                        PaperDollSlotTile(
                            slot = EquipmentSlot.FEET,
                            label = "BOOTS",
                            item = champion.feetArmor,
                            selected = selectedTarget == SelectedGearTarget.Equipped(EquipmentSlot.FEET),
                            modifier = Modifier.size(68.dp, 56.dp),
                            onClick = { selectedTarget = SelectedGearTarget.Equipped(EquipmentSlot.FEET) }
                        )
                    }
                }
            }

            // DIABLO / ICEWIND DALE 4-COLUMN ILLUSTRATED BACKPACK GRID
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BACKPACK SATCHEL (${champion.backpack.size})",
                    color = tokens.accentPrimary,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Text(
                    text = "Tap any slot to inspect",
                    color = tokens.textMuted,
                    fontSize = 10.sp
                )
            }

            val gridSlots = ((champion.backpack.size + 3) / 4 * 4).coerceAtLeast(12)
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(tokens.tomeSpine)
                    .border(1.5.dp, tokens.slotIronBorder, RoundedCornerShape(8.dp))
                    .padding(6.dp)
            ) {
                for (rowStart in 0 until gridSlots step 4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (col in 0 until 4) {
                            val idx = rowStart + col
                            val item = champion.backpack.getOrNull(idx)
                            val isSelected = selectedTarget == SelectedGearTarget.Backpack(idx)
                            BackpackGridCell(
                                item = item,
                                selected = isSelected,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                                onClick = {
                                    if (item != null) {
                                        selectedTarget = SelectedGearTarget.Backpack(idx)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // SELECTED ITEM INSPECTOR & ACTION PLAQUE
            when (val target = selectedTarget) {
                is SelectedGearTarget.Equipped -> {
                    val item = champion.equippedItem(target.slot)
                    if (item != null) {
                        ItemInspectorPlaque(
                            item = item,
                            subtitle = "${target.slot.name.replace('_', ' ')} • ${item.weightKg} kg • ${itemStatSummary(item)}",
                            actions = {
                                if (GameEngine.canForgeUpgrade(champion, target.slot)) {
                                    WaxSealButton(
                                        label = "Forge +${item.upgradeLevel + 1}",
                                        primary = true,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onForgeUpgrade(target.slot) }
                                    )
                                }
                                WaxSealButton(
                                    label = "Stow to Bag",
                                    primary = false,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onUnequip(target.slot) }
                                )
                            }
                        )
                    }
                }
                is SelectedGearTarget.Backpack -> {
                    val item = champion.backpack.getOrNull(target.index)
                    if (item != null) {
                        val delta = GameEngine.equipDeltaSummary(champion, item)
                        val deltaSuffix = if (delta != null) " • $delta" else ""
                        ItemInspectorPlaque(
                            item = item,
                            subtitle = "${item.category.name} • ${item.weightKg} kg • ${itemStatSummary(item)}$deltaSuffix",
                            actions = {
                                if (item.category in setOf(ItemCategory.FOOD, ItemCategory.WATER, ItemCategory.POTION)) {
                                    WaxSealButton(
                                        label = "Use",
                                        primary = true,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onConsume(target.index) }
                                    )
                                } else if (GameEngine.isEquippable(item)) {
                                    WaxSealButton(
                                        label = "Equip",
                                        primary = true,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onEquip(target.index) }
                                    )
                                }
                                WaxSealButton(
                                    label = "Throw",
                                    primary = false,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onThrow(target.index) }
                                )
                                WaxSealButton(
                                    label = "Drop",
                                    primary = false,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onDrop(target.index) }
                                )
                            },
                            transferRow = if (partyMembers.isNotEmpty()) {
                                {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Pass:", color = tokens.textMuted, fontSize = 10.sp)
                                        partyMembers.forEach { (allyIdx, allyName) ->
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(tokens.buttonFill)
                                                    .border(1.dp, tokens.bronzeTrim.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                                    .clickable { onTransfer(target.index, allyIdx) }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(allyName, color = tokens.accentPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            } else null
                        )
                    }
                }
                null -> Unit
            }
        }
    }
}

@Composable
private fun PaperDollSlotTile(
    slot: EquipmentSlot,
    label: String,
    item: Item?,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val shape = RoundedCornerShape(6.dp)
    val borderColor = when {
        selected -> tokens.accentPrimary
        item != null && item.upgradeLevel > 0 -> tokens.runeSol
        item != null -> tokens.bronzeTrim
        else -> tokens.slotIronBorder.copy(alpha = 0.75f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(tokens.slotRecess, tokens.surfaceBg)
                )
            )
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .clickable(enabled = item != null, onClick = onClick)
            .padding(3.dp)
    ) {
        if (item != null) {
            IllustratedItemIcon(item = item, modifier = Modifier.size(34.dp).align(Alignment.TopCenter).padding(top = 2.dp))
            Text(
                text = item.name,
                color = tokens.textPrimary,
                fontSize = 7.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(tokens.shellBg.copy(alpha = 0.8f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 2.dp)
            )
            if (item.upgradeLevel > 0) {
                Text(
                    text = "+${item.upgradeLevel}",
                    color = tokens.accentPrimary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(tokens.waxSeal, RoundedCornerShape(3.dp))
                        .padding(horizontal = 3.dp)
                )
            }
        } else {
            // Subtle empty-slot icon silhouette
            EmptySlotWatermark(slot = slot, modifier = Modifier.size(24.dp).align(Alignment.Center))
            Text(
                text = label,
                color = tokens.textMuted.copy(alpha = 0.55f),
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun BackpackGridCell(
    item: Item?,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalUiBlueprint.current.tokens
    val shape = RoundedCornerShape(5.dp)
    val borderColor = when {
        selected -> tokens.accentPrimary
        item != null && item.upgradeLevel > 0 -> tokens.runeSol
        item != null -> tokens.bronzeTrim.copy(alpha = 0.75f)
        else -> tokens.slotIronBorder.copy(alpha = 0.45f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(if (item != null) tokens.surfaceBg else tokens.slotRecess)
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .clickable(enabled = item != null, onClick = onClick)
            .padding(3.dp)
    ) {
        if (item != null) {
            IllustratedItemIcon(item = item, modifier = Modifier.size(34.dp).align(Alignment.Center))
            Text(
                text = item.name,
                color = tokens.textPrimary,
                fontSize = 7.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(tokens.shellBg.copy(alpha = 0.78f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 2.dp)
            )
            if (item.upgradeLevel > 0) {
                Text(
                    text = "+${item.upgradeLevel}",
                    color = tokens.accentPrimary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(tokens.waxSeal, RoundedCornerShape(3.dp))
                        .padding(horizontal = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun ItemInspectorPlaque(
    item: Item,
    subtitle: String,
    actions: @Composable RowScope.() -> Unit,
    transferRow: (@Composable () -> Unit)? = null
) {
    val tokens = LocalUiBlueprint.current.tokens
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(tokens.elevatedSurfaceBg)
            .border(1.2.dp, tokens.bronzeTrim, RoundedCornerShape(7.dp))
            .padding(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(tokens.slotRecess)
                    .border(1.dp, tokens.bronzeTrim, RoundedCornerShape(5.dp))
            ) {
                IllustratedItemIcon(item = item, modifier = Modifier.size(30.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    color = tokens.accentPrimary,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = tokens.textMuted,
                    fontSize = 10.sp
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = actions
        )
        transferRow?.invoke()
    }
}

/**
 * Renders either the bundled ArtAssetBank WebP sprite (weapons, potions, torches, keys, crown)
 * or a bespoke Diablo/Icewind Dale-style Canvas RPG illustration for armor, helms, shields, boots,
 * food rations, water flasks, and relics.
 */
@Composable
private fun IllustratedItemIcon(
    item: Item,
    modifier: Modifier = Modifier
) {
    val tokens = LocalUiBlueprint.current.tokens
    val art = LocalArtBank.current
    val sprite = art.itemSprite(item)

    if (sprite != null && item.category != ItemCategory.ARMOR && item.category != ItemCategory.FOOD && item.category != ItemCategory.WATER) {
        Image(
            bitmap = sprite.bitmap,
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    } else {
        Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            val lower = item.name.lowercase()

            when {
                item.preferredSlot == EquipmentSlot.HEAD || "helm" in lower || "crown" in lower || "hood" in lower -> {
                    // Medieval knight helm / crown
                    val dome = Path().apply {
                        moveTo(w * 0.22f, h * 0.78f)
                        lineTo(w * 0.22f, h * 0.42f)
                        quadraticTo(cx, h * 0.1f, w * 0.78f, h * 0.42f)
                        lineTo(w * 0.78f, h * 0.78f)
                        lineTo(w * 0.62f, h * 0.84f)
                        lineTo(w * 0.62f, h * 0.56f)
                        lineTo(w * 0.38f, h * 0.56f)
                        lineTo(w * 0.38f, h * 0.84f)
                        close()
                    }
                    drawPath(dome, color = tokens.bronzeTrim.copy(alpha = 0.85f))
                    drawPath(dome, color = tokens.accentPrimary, style = stroke)
                }
                item.preferredSlot == EquipmentSlot.TORSO || item.category == ItemCategory.ARMOR && item.preferredSlot != EquipmentSlot.LEGS && item.preferredSlot != EquipmentSlot.FEET -> {
                    // Cuirass / leather jerkin chestplate
                    val chest = Path().apply {
                        moveTo(w * 0.22f, h * 0.18f)
                        lineTo(w * 0.38f, h * 0.18f)
                        lineTo(cx, h * 0.30f)
                        lineTo(w * 0.62f, h * 0.18f)
                        lineTo(w * 0.78f, h * 0.18f)
                        lineTo(w * 0.86f, h * 0.42f)
                        lineTo(w * 0.72f, h * 0.46f)
                        lineTo(w * 0.70f, h * 0.86f)
                        lineTo(w * 0.30f, h * 0.86f)
                        lineTo(w * 0.28f, h * 0.46f)
                        lineTo(w * 0.14f, h * 0.42f)
                        close()
                    }
                    drawPath(chest, color = tokens.scrollRollerHighlight)
                    drawPath(chest, color = tokens.bronzeTrim, style = stroke)
                    drawLine(tokens.accentPrimary, Offset(cx, h * 0.32f), Offset(cx, h * 0.84f), strokeWidth = 1.4.dp.toPx())
                }
                item.preferredSlot == EquipmentSlot.LEGS -> {
                    // Armored greaves / leggings
                    val legs = Path().apply {
                        moveTo(w * 0.26f, h * 0.16f)
                        lineTo(w * 0.74f, h * 0.16f)
                        lineTo(w * 0.78f, h * 0.86f)
                        lineTo(w * 0.56f, h * 0.86f)
                        lineTo(cx, h * 0.48f)
                        lineTo(w * 0.44f, h * 0.86f)
                        lineTo(w * 0.22f, h * 0.86f)
                        close()
                    }
                    drawPath(legs, color = tokens.scrollRoller)
                    drawPath(legs, color = tokens.bronzeTrim, style = stroke)
                }
                item.preferredSlot == EquipmentSlot.FEET -> {
                    // Leather / steel boots
                    val boot = Path().apply {
                        moveTo(w * 0.28f, h * 0.18f)
                        lineTo(w * 0.56f, h * 0.18f)
                        lineTo(w * 0.58f, h * 0.62f)
                        lineTo(w * 0.82f, h * 0.68f)
                        lineTo(w * 0.82f, h * 0.84f)
                        lineTo(w * 0.26f, h * 0.84f)
                        close()
                    }
                    drawPath(boot, color = tokens.scrollRollerHighlight)
                    drawPath(boot, color = tokens.bronzeTrim, style = stroke)
                }
                item.preferredSlot == EquipmentSlot.LEFT_HAND || "shield" in lower || "buckler" in lower -> {
                    val shield = Path().apply {
                        moveTo(w * 0.2f, h * 0.16f)
                        lineTo(w * 0.8f, h * 0.16f)
                        lineTo(w * 0.76f, h * 0.58f)
                        lineTo(cx, h * 0.88f)
                        lineTo(w * 0.24f, h * 0.58f)
                        close()
                    }
                    drawPath(shield, color = tokens.bronzeTrim.copy(alpha = 0.75f))
                    drawPath(shield, color = tokens.accentPrimary, style = stroke)
                }
                item.category == ItemCategory.FOOD -> {
                    // Bread loaf / travel ration
                    drawRoundRect(
                        color = tokens.scrollRollerHighlight,
                        topLeft = Offset(w * 0.14f, h * 0.34f),
                        size = Size(w * 0.72f, h * 0.42f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                    drawRoundRect(
                        color = tokens.accentPrimary,
                        topLeft = Offset(w * 0.14f, h * 0.34f),
                        size = Size(w * 0.72f, h * 0.42f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = stroke
                    )
                    drawLine(tokens.parchmentInk, Offset(w * 0.34f, h * 0.42f), Offset(w * 0.42f, h * 0.64f), strokeWidth = 1.4.dp.toPx())
                    drawLine(tokens.parchmentInk, Offset(w * 0.56f, h * 0.42f), Offset(w * 0.64f, h * 0.64f), strokeWidth = 1.4.dp.toPx())
                }
                item.category == ItemCategory.WATER -> {
                    // Leather waterskin / canteen
                    drawCircle(tokens.gemSapphire.copy(alpha = 0.85f), radius = w * 0.30f, center = Offset(cx, cy + h * 0.10f))
                    drawCircle(tokens.accentSecondary, radius = w * 0.30f, center = Offset(cx, cy + h * 0.10f), style = stroke)
                    drawRect(tokens.bronzeTrim, Offset(cx - w * 0.10f, h * 0.14f), Size(w * 0.20f, h * 0.18f))
                }
                else -> {
                    // Default gleaming relic diamond
                    val dia = Path().apply {
                        moveTo(cx, h * 0.14f)
                        lineTo(w * 0.82f, cy)
                        lineTo(cx, h * 0.86f)
                        lineTo(w * 0.18f, cy)
                        close()
                    }
                    drawPath(dia, color = tokens.accentPrimary.copy(alpha = 0.35f))
                    drawPath(dia, color = tokens.accentPrimary, style = stroke)
                }
            }
        }
    }
}

@Composable
private fun EmptySlotWatermark(slot: EquipmentSlot, modifier: Modifier = Modifier) {
    val tokens = LocalUiBlueprint.current.tokens
    Canvas(modifier = modifier) {
        val c = tokens.textMuted.copy(alpha = 0.26f)
        val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        when (slot) {
            EquipmentSlot.HEAD -> drawCircle(c, radius = w * 0.34f, center = Offset(cx, cy), style = stroke)
            EquipmentSlot.TORSO -> drawRect(c, Offset(w * 0.22f, h * 0.18f), Size(w * 0.56f, h * 0.64f), style = stroke)
            EquipmentSlot.RIGHT_HAND -> {
                drawLine(c, Offset(w * 0.2f, h * 0.8f), Offset(w * 0.8f, h * 0.2f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.22f, h * 0.62f), Offset(w * 0.38f, h * 0.78f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
            EquipmentSlot.LEFT_HAND -> {
                val p = Path().apply {
                    moveTo(w * 0.24f, h * 0.2f)
                    lineTo(w * 0.76f, h * 0.2f)
                    lineTo(w * 0.72f, h * 0.58f)
                    lineTo(cx, h * 0.84f)
                    lineTo(w * 0.28f, h * 0.58f)
                    close()
                }
                drawPath(p, color = c, style = stroke)
            }
            EquipmentSlot.LEGS -> {
                drawLine(c, Offset(w * 0.36f, h * 0.2f), Offset(w * 0.32f, h * 0.84f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.64f, h * 0.2f), Offset(w * 0.68f, h * 0.84f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
            EquipmentSlot.FEET -> {
                drawLine(c, Offset(w * 0.34f, h * 0.25f), Offset(w * 0.34f, h * 0.78f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.34f, h * 0.78f), Offset(w * 0.74f, h * 0.78f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

private fun itemStatSummary(item: Item): String = buildList {
    if (item.attackPower > 0) add("+${item.attackPower} ATK")
    if (item.defensePower > 0) add("+${item.defensePower} DEF")
    if (item.healAmount > 0) add("+${item.healAmount} HP")
    if (item.manaRestore > 0) add("+${item.manaRestore} MP")
    if (item.staminaRestore > 0) add("+${item.staminaRestore} STA")
    if (item.nutrition > 0) add("+${item.nutrition} Food")
    if (item.hydration > 0) add("+${item.hydration} Water")
}.joinToString(" · ").ifEmpty { "Dungeon Gear" }
