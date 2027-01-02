package com.hallofechoes.game.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallofechoes.game.engine.*
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.cos
import kotlin.math.sin

/**
 * First-person grid dungeon renderer combining biome-textured masonry, emissive wall sconces,
 * layered monster sprites, spell/combat VFX, optional 5x5 corner radar minimap, and tap/swipe
 * viewport interaction.
 */
@Composable
fun DungeonViewport(
    state: GameState,
    onInteract: () -> Unit,
    showMinimap: Boolean = true,
    onToggleMinimap: () -> Unit = {},
    swipeToTurnEnabled: Boolean = true,
    onSwipeTurnLeft: () -> Unit = {},
    onSwipeTurnRight: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val blueprint = LocalUiBlueprint.current
    val artBank = LocalArtBank.current
    val tokens = blueprint.tokens
    val biome = blueprint.biomeForLevel(state.currentLevelIndex)
    val maxParticles = blueprint.layout.maxParticles.coerceIn(0, 32)
    val latestInteract by rememberUpdatedState(onInteract)
    val latestSwipeLeft by rememberUpdatedState(onSwipeTurnLeft)
    val latestSwipeRight by rememberUpdatedState(onSwipeTurnRight)

    val stepBobY = remember { Animatable(0f) }
    val turnSwayX = remember { Animatable(0f) }
    val hurtFlash = remember { Animatable(0f) }

    var prevPos by remember { mutableStateOf(state.partyX to state.partyY) }
    var prevFacing by remember { mutableStateOf(state.partyFacing) }
    var prevTotalHp by remember { mutableStateOf(state.champions.sumOf { it.hp }) }

    LaunchedEffect(state.partyX, state.partyY, state.currentLevelIndex) {
        val curPos = state.partyX to state.partyY
        if (curPos != prevPos && !state.isSleeping) {
            prevPos = curPos
            stepBobY.snapTo(9f)
            stepBobY.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium)
            )
        } else {
            prevPos = curPos
        }
    }

    LaunchedEffect(state.partyFacing) {
        if (state.partyFacing != prevFacing && !state.isSleeping) {
            val dirSign = if (prevFacing.turnRight() == state.partyFacing) -1f else 1f
            prevFacing = state.partyFacing
            turnSwayX.snapTo(dirSign * 14f)
            turnSwayX.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
            )
        } else {
            prevFacing = state.partyFacing
        }
    }

    val totalHp = state.champions.sumOf { it.hp }
    LaunchedEffect(totalHp) {
        if (totalHp < prevTotalHp) {
            hurtFlash.snapTo(0.45f)
            hurtFlash.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow)
            )
        }
        prevTotalHp = totalHp
    }

    val frameShape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(frameShape)
            .background(tokens.screenBg)
            .border(1.5.dp, tokens.borderColor, frameShape)
    ) {
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationY = stepBobY.value
                    translationX = turnSwayX.value
                    val pulse = 1f + (stepBobY.value / 420f)
                    scaleX = pulse
                    scaleY = pulse
                }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { latestInteract() })
                }
                .pointerInput(swipeToTurnEnabled) {
                    if (swipeToTurnEnabled) {
                        var totalDragX = 0f
                        var turnedInGesture = false
                        detectHorizontalDragGestures(
                            onDragStart = {
                                totalDragX = 0f
                                turnedInGesture = false
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                if (!turnedInGesture) {
                                    totalDragX += dragAmount
                                    if (totalDragX > 64f) {
                                        turnedInGesture = true
                                        latestSwipeRight()
                                    } else if (totalDragX < -64f) {
                                        turnedInGesture = true
                                        latestSwipeLeft()
                                    }
                                }
                            }
                        )
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val tickPhase = (state.tick % 24L).toFloat() / 24f * (2f * PI.toFloat())
            val flicker = if (state.isSleeping) 0f else (sin(tickPhase * 2f) * 0.025f + sin(tickPhase * 5f) * 0.015f)
            val baseLight = (0.30f + state.effectiveLightLevel() * 0.115f + flicker).coerceIn(0.20f, 1.0f)
            val lightFactor = if (state.isSleeping) baseLight * 0.30f else baseLight
            val biomeWallAsset = artBank.biomeWall(biome.style)
            val flagstoneBmp = artBank.biomeFloor(biome.style)
            val ceilingBmp = artBank.biomeCeiling(biome.style)
            val sconceBmp = artBank.uiSprite("torch_sconce")
            val flameBmp = artBank.uiSprite("torch_flame")

            // Underground dungeon corridor vanishing throat (lower ceiling, deeper stone floor)
            val vx1 = w * 0.365f
            val vy1 = h * 0.315f
            val vx2 = w * 0.635f
            val vy2 = h * 0.585f

            // 1. Projective Perspective Ceiling & Dungeon Master Flagstone Floor
            drawRect(color = biome.ceilingFar, topLeft = Offset.Zero, size = Size(w, h))
            if (flagstoneBmp != null) {
                drawPerspectiveQuad(
                    bitmap = ceilingBmp ?: flagstoneBmp,
                    dstQuad = floatArrayOf(0f, 0f, w, 0f, vx2, vy1, vx1, vy1),
                    shade = (lightFactor * 0.56f).coerceIn(0.12f, 0.72f)
                )
                drawPerspectiveQuad(
                    bitmap = flagstoneBmp,
                    dstQuad = floatArrayOf(vx1, vy2, vx2, vy2, w, h, 0f, h),
                    shade = (lightFactor * 0.88f).coerceIn(0.18f, 0.98f)
                )
                // Soft vertical depth shadows across ceiling & floor
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, biome.ceilingFar.copy(alpha = 0.88f)),
                        startY = 0f,
                        endY = vy1 + h * 0.06f
                    ),
                    topLeft = Offset.Zero,
                    size = Size(w, vy1 + h * 0.06f)
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(biome.floorFar.copy(alpha = 0.90f), Color.Transparent),
                        startY = vy2 - h * 0.04f,
                        endY = h * 0.86f
                    ),
                    topLeft = Offset(0f, vy2 - h * 0.04f),
                    size = Size(w, h - (vy2 - h * 0.04f))
                )
            } else {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(lerp(biome.fogTint, biome.ceilingNear, lightFactor), biome.ceilingFar),
                        startY = 0f,
                        endY = h * 0.52f
                    ),
                    topLeft = Offset.Zero,
                    size = Size(w, h * 0.52f)
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(biome.floorFar, lerp(biome.fogTint, biome.floorNear, lightFactor)),
                        startY = h * 0.48f,
                        endY = h
                    ),
                    topLeft = Offset(0f, h * 0.48f),
                    size = Size(w, h * 0.52f)
                )
            }

            val level = state.currentLevel
            val dir = state.partyFacing
            val leftDir = dir.turnLeft()
            val rightDir = dir.turnRight()

            // 3. Back-to-Front 3-Tile Perspective Corridor Rendering
            for (depth in 3 downTo 1) {
                val depthFog = (1f - depth * 0.22f).coerceIn(0.18f, 0.95f)
                val shade = (lightFactor * depthFog).coerceIn(0.14f, 0.98f)
                val insetX = w * (0.125f * depth)
                val insetY = h * (0.105f * depth)
                val nextInsetX = w * (0.125f * (depth - 1))
                val nextInsetY = h * (0.105f * (depth - 1))

                val cx = state.partyX + dir.dx * depth
                val cy = state.partyY + dir.dy * depth
                val centerTile = level.tileAt(cx, cy)
                val leftTile = level.tileAt(cx + leftDir.dx, cy + leftDir.dy)
                val rightTile = level.tileAt(cx + rightDir.dx, cy + rightDir.dy)

                if (leftTile.type == TileType.WALL || leftTile.type == TileType.MIRROR || leftTile.type == TileType.FOUNTAIN || leftTile.type == TileType.ALTAR) {
                    drawBeveledSideWall(
                        outerX = nextInsetX, outerTop = nextInsetY, outerBot = h - nextInsetY,
                        innerX = insetX, innerTop = insetY, innerBot = h - insetY,
                        biome = biome,
                        wallTexture = biomeWallAsset?.bitmap,
                        wallEmissive = biomeWallAsset?.emissive,
                        shade = shade,
                        flicker = flicker,
                        isLeft = true
                    )
                }

                if (rightTile.type == TileType.WALL || rightTile.type == TileType.MIRROR || rightTile.type == TileType.FOUNTAIN || rightTile.type == TileType.ALTAR) {
                    drawBeveledSideWall(
                        outerX = w - nextInsetX, outerTop = nextInsetY, outerBot = h - nextInsetY,
                        innerX = w - insetX, innerTop = insetY, innerBot = h - insetY,
                        biome = biome,
                        wallTexture = biomeWallAsset?.bitmap,
                        wallEmissive = biomeWallAsset?.emissive,
                        shade = shade * 0.88f,
                        flicker = flicker,
                        isLeft = false
                    )
                }

                // Realistic Wall Torch Sconces + Flickering Volumetric Flames at depth 1 & 2
                if (depth in 1..2 && state.effectiveLightLevel() > 0 && !state.isSleeping && sconceBmp != null && flameBmp != null) {
                    val torchScale = if (depth == 1) 1.0f else 0.52f
                    val wallMidY = (nextInsetY + insetY) * 0.5f + ((h - nextInsetY) + (h - insetY)) * 0.16f
                    val flamePulse = 1f + sin(tickPhase * 3.5f + depth * 1.7f) * 0.08f
                    if (leftTile.type == TileType.WALL) {
                        val tx = (nextInsetX + insetX) * 0.52f
                        drawWallTorch(
                            sconce = sconceBmp,
                            flame = flameBmp,
                            center = Offset(tx, wallMidY),
                            scale = torchScale,
                            flamePulse = flamePulse,
                            torchGlow = biome.torchGlow,
                            isLeft = true
                        )
                    }
                    if (rightTile.type == TileType.WALL) {
                        val tx = w - (nextInsetX + insetX) * 0.52f
                        drawWallTorch(
                            sconce = sconceBmp,
                            flame = flameBmp,
                            center = Offset(tx, wallMidY),
                            scale = torchScale,
                            flamePulse = flamePulse,
                            torchGlow = biome.torchGlow,
                            isLeft = false
                        )
                    }
                }

                val mirrorHere = level.mirrors.firstOrNull { it.x == cx && it.y == cy }
                val hasSwitch = level.actuators.any {
                    it.x == cx && it.y == cy &&
                        (it.trigger == ActuatorTrigger.WALL_SWITCH || it.trigger == ActuatorTrigger.KEYHOLE) &&
                        (it.wallFacing == null || it.wallFacing == dir.opposite())
                }
                val isKeyhole = level.actuators.any {
                    it.x == cx && it.y == cy &&
                        it.trigger == ActuatorTrigger.KEYHOLE &&
                        (it.wallFacing == null || it.wallFacing == dir.opposite())
                }
                drawCenterTile(
                    tile = centerTile,
                    left = insetX,
                    top = insetY,
                    width = w - insetX * 2f,
                    height = h - insetY * 2f,
                    biome = biome,
                    wallTexture = biomeWallAsset?.bitmap,
                    wallEmissive = biomeWallAsset?.emissive,
                    doorTexture = artBank.biomeDoor(biome.style),
                    artBank = artBank,
                    tokens = tokens,
                    shade = shade,
                    flicker = flicker,
                    revealSecrets = state.cheats.revealSecrets || state.trueSightTicks > 0,
                    mirrorRecruited = mirrorHere?.recruited ?: false,
                    hasWallSwitch = hasSwitch,
                    isKeyhole = isKeyhole
                )

                // Recessed stone pressure plates (PARTY_STEP / ITEM_WEIGHT triggers)
                if (centerTile.type == TileType.FLOOR && GameEngine.hasPressurePlateAt(level, cx, cy)) {
                    val plateSprite = artBank.propSprite("pressure_plate")
                    val plateW = (w - insetX * 2f) * 0.44f
                    val plateH = (plateW * 0.34f).coerceAtLeast(10f)
                    val plateX = (w - plateW) * 0.5f
                    val plateY = h - insetY - plateH * 0.95f
                    val revealGlow = state.cheats.revealSecrets || state.trueSightTicks > 0
                    if (plateSprite != null) {
                        drawImage(
                            image = plateSprite.bitmap,
                            dstOffset = IntOffset(plateX.roundToInt(), plateY.roundToInt()),
                            dstSize = IntSize(plateW.roundToInt().coerceAtLeast(1), plateH.roundToInt().coerceAtLeast(1)),
                            colorFilter = shadeTintFilter(shade),
                            filterQuality = FilterQuality.Medium
                        )
                        plateSprite.emissive?.let { em ->
                            drawImage(
                                image = em,
                                dstOffset = IntOffset(plateX.roundToInt(), plateY.roundToInt()),
                                dstSize = IntSize(plateW.roundToInt().coerceAtLeast(1), plateH.roundToInt().coerceAtLeast(1)),
                                alpha = (if (revealGlow) 0.95f else 0.55f * shade).coerceIn(0.1f, 1f),
                                blendMode = BlendMode.Screen,
                                filterQuality = FilterQuality.Medium
                            )
                        }
                    } else {
                        drawRoundRect(
                            color = biome.mortar.copy(alpha = 0.88f * shade),
                            topLeft = Offset(plateX - 2f, plateY - 1.5f),
                            size = Size(plateW + 4f, plateH + 3f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }

                // Floor items at depth 3..1 with painted WebP icons (or procedural fallback)
                val floorItemsHere = level.floorItems.filter { it.x == cx && it.y == cy }
                floorItemsHere.forEachIndexed { idx, fi ->
                    val laneX = if (fi.subTile == SubTile.NW || fi.subTile == SubTile.SW) w * 0.40f else w * 0.60f
                    val itemY = h - insetY - (12f + idx * 5f)
                    val itemScale = (1.15f - depth * 0.24f).coerceAtLeast(0.45f)
                    drawFloorItemSilhouette(
                        item = fi.item,
                        sprite = artBank.itemSprite(fi.item),
                        center = Offset(laneX, itemY),
                        scale = itemScale,
                        shade = shade,
                        flicker = flicker,
                        tokens = tokens,
                        biome = biome
                    )
                }

                // Painted alpha-matted monster sprite with emissive glow & subtle idle breathing
                val monster = level.monsters.firstOrNull { it.x == cx && it.y == cy && it.hp > 0 }
                if (monster != null) {
                    val breathe = if (state.isSleeping) 0f else sin(tickPhase * 1.5f + depth) * 3.5f
                    drawMonsterSprite(
                        monster = monster,
                        sprite = artBank.monsterSprite(monster.kind),
                        centerX = w * 0.5f,
                        bottomY = h - insetY,
                        maxWidth = (w - insetX * 2f) * 0.66f,
                        maxHeight = (h - insetY * 2f) * 0.84f,
                        breatheOffset = breathe,
                        shade = shade,
                        flicker = flicker,
                        tokens = tokens,
                        biome = biome
                    )
                }

                // Flying arcane projectiles (distinct hostile crimson/venom vs. party spells)
                val proj = state.projectiles.firstOrNull { it.x == cx && it.y == cy }
                if (proj != null) {
                    val isPoisonProj = proj.isPoisonous || proj.name.contains("Venom", ignoreCase = true)
                    val orbColor = when {
                        isPoisonProj -> tokens.runeKai
                        !proj.fromParty -> tokens.danger
                        else -> biome.torchGlow
                    }
                    val coreColor = if (!proj.fromParty) tokens.accentPrimary else tokens.textPrimary
                    val r = (24f - depth * 4.5f).coerceAtLeast(9f)
                    val center = Offset(w * 0.5f, h * 0.5f)
                    if (!proj.fromParty) {
                        val ringColor = if (isPoisonProj) tokens.runeKai else tokens.runeVex
                        drawCircle(
                            color = ringColor.copy(alpha = 0.72f),
                            radius = r * 1.25f,
                            center = center,
                            style = Stroke(width = 3f)
                        )
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(coreColor, orbColor.copy(alpha = 0.85f), Color.Transparent),
                            center = center,
                            radius = r * 1.75f
                        ),
                        radius = r * 1.75f,
                        center = center
                    )
                }
            }

            // 4. Floor items at the party's feet (depth 0 foreground)
            val feetItems = level.floorItems.filter { it.x == state.partyX && it.y == state.partyY }
            feetItems.forEachIndexed { idx, fi ->
                val laneX = w * (0.32f + (idx % 3) * 0.18f)
                val itemY = h - 22f - (idx / 3) * 12f
                drawFloorItemSilhouette(
                    item = fi.item,
                    sprite = artBank.itemSprite(fi.item),
                    center = Offset(laneX, itemY),
                    scale = 1.25f,
                    shade = lightFactor,
                    flicker = flicker,
                    tokens = tokens,
                    biome = biome
                )
            }

            // 5. Capped Atmospheric Biome Particle Field (paused automatically while sleeping)
            if (!state.isSleeping && maxParticles > 0 && state.effectiveLightLevel() > 0) {
                val activeCount = maxParticles.coerceAtMost(24)
                for (i in 0 until activeCount) {
                    val seed = i * 37.13f
                    val pxFrac = ((seed * 0.23f + sin(tickPhase * 0.6f + seed) * 0.04f) % 1f + 1f) % 1f
                    val speed = when (biome.particleKind) {
                        ParticleKind.DROPLETS -> 0.045f
                        ParticleKind.SPARKS -> 0.06f
                        else -> 0.025f
                    }
                    val dirY = if (biome.particleKind == ParticleKind.DROPLETS) 1f else -1f
                    val pyFrac = (((seed * 0.41f) + dirY * state.tick * speed) % 1f + 1f) % 1f
                    val alpha = (0.18f + 0.35f * sin(pyFrac * PI.toFloat()).coerceAtLeast(0f)) * lightFactor
                    val radius = if (biome.particleKind == ParticleKind.RUNES) 3.2f else 2.2f
                    drawCircle(
                        color = biome.particleColor.copy(alpha = alpha.coerceIn(0f, 0.7f)),
                        radius = radius,
                        center = Offset(w * pxFrac, h * pyFrac)
                    )
                }
            }

            // 5b. Smoothly Feathered Distance Abyssal Shadow (eliminates harsh far black square edges)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        biome.ceilingFar.copy(alpha = 0.86f),
                        biome.ceilingFar.copy(alpha = 0.48f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, (vy1 + vy2) * 0.5f),
                    radius = w * 0.34f
                ),
                radius = w * 0.34f,
                center = Offset(w * 0.5f, (vy1 + vy2) * 0.5f)
            )

            // 6. Warm/Biome Radial Torchlight Falloff & Corner Vignette
            if (state.effectiveLightLevel() > 0 && !state.isSleeping) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            biome.torchGlow.copy(alpha = (0.11f + flicker.coerceAtLeast(0f)).coerceIn(0f, 0.22f)),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.44f),
                        radius = w * 0.66f
                    ),
                    topLeft = Offset.Zero,
                    size = Size(w, h)
                )
            }

            // 7. Damage Flash Vignette
            if (hurtFlash.value > 0.01f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, tokens.danger.copy(alpha = hurtFlash.value)),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = w * 0.72f
                    ),
                    topLeft = Offset.Zero,
                    size = Size(w, h)
                )
            }

            // 8. Spell & Shrine Impact VFX
            val vfxAge = state.tick - state.lastVfxTick
            val vfxKind = state.lastVfxKind
            if (vfxKind != null && vfxAge in 0L..6L) {
                val progress = (vfxAge.toFloat() / 6f).coerceIn(0f, 1f)
                val alpha = (1f - progress) * 0.52f
                val vfxColor = when (vfxKind) {
                    ImpactVfxKind.FIRE -> tokens.danger
                    ImpactVfxKind.ARCANE -> tokens.accentSecondary
                    ImpactVfxKind.LIGHT -> tokens.accentPrimary
                    ImpactVfxKind.HEAL -> tokens.runeKai
                    ImpactVfxKind.SHIELD -> tokens.manaAccent
                    ImpactVfxKind.FOUNTAIN -> tokens.gemSapphire
                }
                val vfxCenter = Offset(w * 0.5f, h * 0.48f)
                val maxR = maxOf(w, h) * 0.55f
                val ringR = maxR * (0.18f + 0.78f * progress)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(vfxColor.copy(alpha = alpha), Color.Transparent),
                        center = vfxCenter,
                        radius = ringR.coerceAtLeast(12f)
                    ),
                    radius = ringR.coerceAtLeast(12f),
                    center = vfxCenter
                )
                drawCircle(
                    color = vfxColor.copy(alpha = (1f - progress) * 0.72f),
                    radius = (ringR * 0.76f).coerceAtLeast(8f),
                    center = vfxCenter,
                    style = Stroke(width = (3.5f * (1f - progress)).coerceAtLeast(1f))
                )
                for (i in 0 until 8) {
                    val ang = (i * (Math.PI / 4.0) + progress * 0.65).toFloat()
                    val dist = ringR * 0.68f
                    val px = vfxCenter.x + cos(ang) * dist
                    val py = vfxCenter.y + sin(ang) * dist
                    drawCircle(
                        color = vfxColor.copy(alpha = (1f - progress) * 0.85f),
                        radius = (4.5f * (1f - progress)).coerceAtLeast(1.2f),
                        center = Offset(px, py)
                    )
                }
            }
        }

        // Top-left floor & biome badge
        Text(
            text = "${state.currentLevel.name} · ${state.partyFacing.name}",
            color = tokens.accentPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .background(tokens.modalBackdrop, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )

        // Top-right torch / camp status badge
        Text(
            text = buildString {
                if (state.difficulty != DifficultyMode.STANDARD) append("${state.difficulty.label.take(4).uppercase()} · ")
                if (state.newGamePlusCycle > 0) append("NG+${state.newGamePlusCycle} · ")
                if (state.isSleeping) append("CAMPING") else append("Light ${state.effectiveLightLevel()}/6")
            },
            color = if (state.isSleeping) tokens.accentSecondary else tokens.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .background(tokens.modalBackdrop, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )

        // Bottom-right toggleable 5x5 Corner Radar Minimap
        if (showMinimap) {
            val radarCells = remember(state.currentLevelIndex, state.partyX, state.partyY, state.visitedTiles, state.currentLevel.monsters, state.mapPins) {
                GameEngine.radarGrid(state, radius = 2)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(tokens.modalBackdrop)
                    .border(1.dp, tokens.bronzeTrim.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleMinimap)
                    .padding(4.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cellW = size.width / 5f
                    val cellH = size.height / 5f
                    radarCells.forEach { cell ->
                        val gx = (cell.dx + 2) * cellW
                        val gy = (cell.dy + 2) * cellH
                        val fill = when {
                            !cell.explored -> tokens.shellBg.copy(alpha = 0.35f)
                            cell.tileType == TileType.WALL -> tokens.cobbleMortar
                            cell.tileType == TileType.DOOR -> tokens.bronzeTrim
                            cell.tileType == TileType.STAIRS_DOWN || cell.tileType == TileType.STAIRS_UP ||
                                cell.tileType == TileType.ALTAR || cell.tileType == TileType.FOUNTAIN -> tokens.accentPrimary
                            else -> tokens.elevatedSurfaceBg
                        }
                        drawRect(
                            color = fill,
                            topLeft = Offset(gx + 0.8f, gy + 0.8f),
                            size = Size((cellW - 1.6f).coerceAtLeast(1f), (cellH - 1.6f).coerceAtLeast(1f))
                        )
                        if (cell.hasPin && !cell.isParty) {
                            drawCircle(
                                color = tokens.accentPrimary,
                                radius = (minOf(cellW, cellH) * 0.22f).coerceAtLeast(1.8f),
                                center = Offset(gx + cellW / 2f, gy + cellH / 2f)
                            )
                        }
                        if (cell.hasMonster) {
                            drawCircle(
                                color = tokens.danger,
                                radius = (minOf(cellW, cellH) * 0.28f).coerceAtLeast(2f),
                                center = Offset(gx + cellW / 2f, gy + cellH / 2f)
                            )
                        }
                        if (cell.isParty) {
                            val cx = gx + cellW / 2f
                            val cy = gy + cellH / 2f
                            val r = minOf(cellW, cellH) * 0.36f
                            val arrow = Path().apply {
                                when (state.partyFacing) {
                                    Direction.NORTH -> {
                                        moveTo(cx, cy - r)
                                        lineTo(cx + r * 0.8f, cy + r * 0.8f)
                                        lineTo(cx - r * 0.8f, cy + r * 0.8f)
                                    }
                                    Direction.SOUTH -> {
                                        moveTo(cx, cy + r)
                                        lineTo(cx + r * 0.8f, cy - r * 0.8f)
                                        lineTo(cx - r * 0.8f, cy - r * 0.8f)
                                    }
                                    Direction.EAST -> {
                                        moveTo(cx + r, cy)
                                        lineTo(cx - r * 0.8f, cy - r * 0.8f)
                                        lineTo(cx - r * 0.8f, cy + r * 0.8f)
                                    }
                                    Direction.WEST -> {
                                        moveTo(cx - r, cy)
                                        lineTo(cx + r * 0.8f, cy - r * 0.8f)
                                        lineTo(cx + r * 0.8f, cy + r * 0.8f)
                                    }
                                }
                                close()
                            }
                            drawPath(arrow, color = tokens.accentSecondary)
                        }
                    }
                }
            }
        } else {
            Text(
                text = "RADAR",
                color = tokens.accentPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .background(tokens.modalBackdrop, RoundedCornerShape(6.dp))
                    .border(1.dp, tokens.bronzeTrim.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleMinimap)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Boss Health & Phase Bar when The Echo Warden is nearby
        val activeBoss = GameEngine.activeBossNearParty(state)
        if (activeBoss != null) {
            val isPhase2 = activeBoss.bossPhase >= 2
            val hpFrac = (activeBoss.hp.toFloat() / activeBoss.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
            val barAccent = if (isPhase2) tokens.danger else tokens.accentPrimary
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 34.dp, start = 20.dp, end = 20.dp)
                    .fillMaxWidth(0.76f)
                    .background(tokens.modalBackdrop, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${activeBoss.name.uppercase()} · ${if (isPhase2) "PHASE II" else "PHASE I"} (${activeBoss.hp}/${activeBoss.maxHp})",
                    color = barAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(tokens.surfaceBg, RoundedCornerShape(3.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(hpFrac)
                            .fillMaxHeight()
                            .background(barAccent, RoundedCornerShape(3.dp))
                    )
                }
            }
        }

        // Floating real-time combat hit / damage popup
        val dmgAge = state.tick - state.lastDamageTick
        if (state.lastDamageText.isNotBlank() && dmgAge in 0L..7L) {
            val badgeColor = if (state.lastDamageHostile) tokens.danger else tokens.accentPrimary
            Text(
                text = state.lastDamageText,
                color = badgeColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(tokens.modalBackdrop, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

private fun shadeTintFilter(shade: Float): ColorFilter {
    val s = shade.coerceIn(0.12f, 1.0f)
    return ColorFilter.tint(Color(s, s, s, 1f), BlendMode.Modulate)
}

private fun DrawScope.drawBeveledSideWall(
    outerX: Float,
    outerTop: Float,
    outerBot: Float,
    innerX: Float,
    innerTop: Float,
    innerBot: Float,
    biome: ResolvedBiome,
    wallTexture: ImageBitmap?,
    wallEmissive: ImageBitmap? = null,
    shade: Float,
    flicker: Float = 0f,
    isLeft: Boolean
) {
    val path = Path().apply {
        moveTo(outerX, outerTop)
        lineTo(innerX, innerTop)
        lineTo(innerX, innerBot)
        lineTo(outerX, outerBot)
        close()
    }
    if (wallTexture != null) {
        val dstQuad = if (isLeft) {
            floatArrayOf(outerX, outerTop, innerX, innerTop, innerX, innerBot, outerX, outerBot)
        } else {
            floatArrayOf(innerX, innerTop, outerX, outerTop, outerX, outerBot, innerX, innerBot)
        }
        val minX = minOf(outerX, innerX)
        val maxX = maxOf(outerX, innerX)
        val minY = minOf(outerTop, innerTop)
        val maxY = maxOf(outerBot, innerBot)
        clipPath(path) {
            drawPerspectiveQuad(
                bitmap = wallTexture,
                dstQuad = dstQuad,
                shade = (shade * 0.94f).coerceIn(0.14f, 0.98f)
            )
            if (wallEmissive != null) {
                drawPerspectiveQuad(
                    bitmap = wallEmissive,
                    dstQuad = dstQuad,
                    shade = (0.45f + shade * 0.45f + flicker * 2.5f).coerceIn(0.25f, 1.0f),
                    additive = true
                )
            }
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = if (isLeft) {
                        listOf(Color.Transparent, biome.fogTint.copy(alpha = 0.58f))
                    } else {
                        listOf(biome.fogTint.copy(alpha = 0.58f), Color.Transparent)
                    },
                    startX = minX,
                    endX = maxX
                ),
                topLeft = Offset(minX, minY),
                size = Size((maxX - minX).coerceAtLeast(1f), (maxY - minY).coerceAtLeast(1f))
            )
        }
        drawPath(path, color = biome.mortar.copy(alpha = 0.65f), style = Stroke(width = 1.2f))
        return
    }

    val wallColor = lerp(biome.fogTint, if (isLeft) biome.wallPrimary else biome.wallSecondary, shade)
    val shadowColor = lerp(biome.fogTint, biome.mortar, shade)
    drawPath(
        path = path,
        brush = Brush.horizontalGradient(
            colors = if (isLeft) listOf(wallColor, shadowColor) else listOf(shadowColor, wallColor),
            startX = minOf(outerX, innerX),
            endX = maxOf(outerX, innerX)
        )
    )
    drawPath(path, color = biome.mortar.copy(alpha = 0.85f), style = Stroke(width = 1.6f))

    for (row in 1..3) {
        val f = row / 4f
        val yOuter = outerTop + (outerBot - outerTop) * f
        val yInner = innerTop + (innerBot - innerTop) * f
        drawLine(biome.mortar.copy(alpha = 0.65f), Offset(outerX, yOuter), Offset(innerX, yInner), strokeWidth = 1.4f)
        drawLine(biome.torchGlow.copy(alpha = 0.08f * shade), Offset(outerX, yOuter + 1.5f), Offset(innerX, yInner + 1.5f), strokeWidth = 1f)
    }

    val trimOuterY = outerTop + (outerBot - outerTop) * 0.14f
    val trimInnerY = innerTop + (innerBot - innerTop) * 0.14f
    drawLine(biome.trimAccent.copy(alpha = 0.45f * shade), Offset(outerX, trimOuterY), Offset(innerX, trimInnerY), strokeWidth = 2f)
}

private fun DrawScope.drawBeveledMasonryRect(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    biome: ResolvedBiome,
    wallTexture: ImageBitmap?,
    wallEmissive: ImageBitmap? = null,
    shade: Float
) {
    if (wallTexture != null) {
        drawImage(
            image = wallTexture,
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1)),
            colorFilter = shadeTintFilter(shade),
            filterQuality = FilterQuality.Medium
        )
        if (wallEmissive != null) {
            drawImage(
                image = wallEmissive,
                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                dstSize = IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1)),
                alpha = (0.45f + shade * 0.45f).coerceIn(0.25f, 0.95f),
                blendMode = BlendMode.Screen,
                filterQuality = FilterQuality.Medium
            )
        }
        drawRect(
            color = biome.mortar.copy(alpha = 0.85f),
            topLeft = Offset(left, top),
            size = Size(width, height),
            style = Stroke(width = 2f)
        )
        return
    }

    val base = lerp(biome.fogTint, biome.wallPrimary, shade)
    val darker = lerp(biome.fogTint, biome.wallSecondary, shade)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(base, darker),
            startY = top,
            endY = top + height
        ),
        topLeft = Offset(left, top),
        size = Size(width, height)
    )

    val rows = 4
    val rowH = height / rows
    for (r in 0 until rows) {
        val y = top + r * rowH
        drawLine(biome.torchGlow.copy(alpha = 0.10f * shade), Offset(left, y + 1.5f), Offset(left + width, y + 1.5f), strokeWidth = 1.2f)
        drawLine(biome.mortar.copy(alpha = 0.78f), Offset(left, y), Offset(left + width, y), strokeWidth = 1.8f)

        val cols = 3
        val offset = if (r % 2 == 0) 0f else width / (cols * 2f)
        for (c in 1..cols) {
            val x = left + offset + (width / cols) * (c - 1)
            if (x > left + 2f && x < left + width - 2f) {
                drawLine(biome.mortar.copy(alpha = 0.65f), Offset(x, y), Offset(x, y + rowH), strokeWidth = 1.5f)
            }
        }
    }

    drawRect(
        color = biome.mortar.copy(alpha = 0.88f),
        topLeft = Offset(left, top),
        size = Size(width, height),
        style = Stroke(width = 2f)
    )
}

private fun DrawScope.drawCenterTile(
    tile: DungeonTile,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    biome: ResolvedBiome,
    wallTexture: ImageBitmap?,
    wallEmissive: ImageBitmap? = null,
    doorTexture: ImageBitmap?,
    artBank: ArtAssetBank = ArtAssetBank.EMPTY,
    tokens: ResolvedThemeTokens,
    shade: Float,
    flicker: Float,
    revealSecrets: Boolean,
    mirrorRecruited: Boolean,
    hasWallSwitch: Boolean,
    isKeyhole: Boolean
) {
    when (tile.type) {
        TileType.WALL -> {
            drawBeveledMasonryRect(left, top, width, height, biome, wallTexture, wallEmissive, shade)
            if (tile.hasTorchSconce) {
                val tx = left + width * 0.5f
                val ty = top + height * 0.36f
                drawRect(biome.mortar, Offset(tx - 3f, ty), Size(6f, height * 0.16f))
                val glowR = width * (0.24f + flicker.coerceAtLeast(0f))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(biome.torchGlow.copy(alpha = 0.58f * shade), Color.Transparent),
                        center = Offset(tx, ty - 4f),
                        radius = glowR
                    ),
                    radius = glowR,
                    center = Offset(tx, ty - 4f)
                )
                drawCircle(biome.torchGlow.copy(alpha = shade), radius = 6.5f, center = Offset(tx, ty - 4f))
                drawCircle(tokens.textPrimary.copy(alpha = shade), radius = 3f, center = Offset(tx, ty - 5f))
            }
            if (!tile.wallInscription.isNullOrBlank()) {
                val plaqueSprite = artBank.propSprite("lore_plaque")
                val pw = width * 0.52f
                val ph = height * 0.36f
                val px = left + (width - pw) * 0.5f
                val py = top + height * 0.28f
                if (plaqueSprite != null) {
                    drawImage(
                        image = plaqueSprite.bitmap,
                        dstOffset = IntOffset(px.roundToInt(), py.roundToInt()),
                        dstSize = IntSize(pw.roundToInt().coerceAtLeast(1), ph.roundToInt().coerceAtLeast(1)),
                        colorFilter = shadeTintFilter(shade),
                        filterQuality = FilterQuality.Medium
                    )
                    plaqueSprite.emissive?.let { em ->
                        drawImage(
                            image = em,
                            dstOffset = IntOffset(px.roundToInt(), py.roundToInt()),
                            dstSize = IntSize(pw.roundToInt().coerceAtLeast(1), ph.roundToInt().coerceAtLeast(1)),
                            alpha = (0.65f + flicker * 3f).coerceIn(0.35f, 1f),
                            blendMode = BlendMode.Screen,
                            filterQuality = FilterQuality.Medium
                        )
                    }
                } else {
                    drawRoundRect(
                        color = biome.mortar.copy(alpha = 0.92f * shade),
                        topLeft = Offset(px, py),
                        size = Size(pw, ph),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
            if (hasWallSwitch) {
                val sx = left + width * 0.72f
                val sy = top + height * 0.44f
                val sw = width * 0.14f
                val sh = height * 0.18f
                drawRoundRect(
                    color = biome.mortar,
                    topLeft = Offset(sx - 2f, sy - 2f),
                    size = Size(sw + 4f, sh + 4f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    color = biome.trimAccent.copy(alpha = shade),
                    topLeft = Offset(sx, sy),
                    size = Size(sw, sh),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                if (isKeyhole) {
                    drawCircle(biome.mortar, radius = sw * 0.22f, center = Offset(sx + sw * 0.5f, sy + sh * 0.38f))
                    drawRect(biome.mortar, Offset(sx + sw * 0.4f, sy + sh * 0.42f), Size(sw * 0.2f, sh * 0.36f))
                } else {
                    drawRect(tokens.accentPrimary.copy(alpha = shade), Offset(sx + sw * 0.25f, sy + sh * 0.25f), Size(sw * 0.5f, sh * 0.5f))
                }
            }
        }
        TileType.ILLUSORY_WALL -> {
            val wallShade = if (revealSecrets) shade * 0.42f else shade
            drawBeveledMasonryRect(left, top, width, height, biome, wallTexture, wallEmissive, wallShade)
            if (revealSecrets) {
                drawRect(
                    color = tokens.accentSecondary.copy(alpha = 0.75f),
                    topLeft = Offset(left + 3f, top + 3f),
                    size = Size(width - 6f, height - 6f),
                    style = Stroke(width = 2.5f)
                )
            }
        }
        TileType.DOOR -> {
            val closedFrac = (1f - tile.doorProgress / 4f).coerceIn(0.12f, 1f)
            val doorH = height * closedFrac
            drawRect(biome.mortar.copy(alpha = 0.9f), Offset(left, top), Size(width, height), style = Stroke(width = 4f))
            if (doorTexture != null) {
                val srcH = (doorTexture.height * closedFrac).roundToInt().coerceAtLeast(1)
                val srcTop = (doorTexture.height - srcH).coerceAtLeast(0)
                drawImage(
                    image = doorTexture,
                    srcOffset = IntOffset(0, srcTop),
                    srcSize = IntSize(doorTexture.width, srcH),
                    dstOffset = IntOffset((left + width * 0.06f).roundToInt(), top.roundToInt()),
                    dstSize = IntSize((width * 0.88f).roundToInt().coerceAtLeast(1), doorH.roundToInt().coerceAtLeast(1)),
                    colorFilter = shadeTintFilter(shade),
                    filterQuality = FilterQuality.Medium
                )
            } else {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lerp(biome.fogTint, biome.trimAccent, shade * 0.85f),
                            lerp(biome.fogTint, biome.mortar, shade)
                        ),
                        startY = top,
                        endY = top + doorH
                    ),
                    topLeft = Offset(left + width * 0.08f, top),
                    size = Size(width * 0.84f, doorH)
                )
                for (i in 1..4) {
                    val bx = left + width * (0.14f + i * 0.16f)
                    drawLine(biome.mortar.copy(alpha = 0.85f), Offset(bx, top), Offset(bx, top + doorH), strokeWidth = 2.4f)
                }
                drawLine(biome.mortar.copy(alpha = 0.85f), Offset(left + width * 0.08f, top + doorH * 0.5f), Offset(left + width * 0.92f, top + doorH * 0.5f), strokeWidth = 3f)
            }
        }
        TileType.MIRROR -> {
            drawBeveledMasonryRect(left, top, width, height, biome, wallTexture, wallEmissive, shade)
            val sprite = artBank.propSprite("mirror")
            val mW = width * 0.62f
            val mH = height * 0.78f
            val mLeft = left + (width - mW) * 0.5f
            val mTop = top + height * 0.14f
            if (sprite != null) {
                drawImage(
                    image = sprite.bitmap,
                    dstOffset = IntOffset(mLeft.roundToInt(), mTop.roundToInt()),
                    dstSize = IntSize(mW.roundToInt().coerceAtLeast(1), mH.roundToInt().coerceAtLeast(1)),
                    colorFilter = shadeTintFilter(if (mirrorRecruited) shade * 0.55f else shade),
                    filterQuality = FilterQuality.Medium
                )
                if (!mirrorRecruited) {
                    sprite.emissive?.let { em ->
                        drawImage(
                            image = em,
                            dstOffset = IntOffset(mLeft.roundToInt(), mTop.roundToInt()),
                            dstSize = IntSize(mW.roundToInt().coerceAtLeast(1), mH.roundToInt().coerceAtLeast(1)),
                            alpha = (0.78f + flicker * 3f).coerceIn(0.45f, 1f),
                            blendMode = BlendMode.Screen,
                            filterQuality = FilterQuality.Medium
                        )
                    }
                }
            } else {
                drawRoundRect(
                    color = biome.trimAccent.copy(alpha = shade),
                    topLeft = Offset(mLeft, mTop),
                    size = Size(mW, mH),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }
        TileType.FOUNTAIN -> {
            drawBeveledMasonryRect(left, top, width, height, biome, wallTexture, wallEmissive, shade)
            val sprite = artBank.propSprite("fountain")
            val fW = width * 0.68f
            val fH = height * 0.68f
            val fx = left + (width - fW) * 0.5f
            val fy = top + height * 0.28f
            if (sprite != null) {
                drawImage(
                    image = sprite.bitmap,
                    dstOffset = IntOffset(fx.roundToInt(), fy.roundToInt()),
                    dstSize = IntSize(fW.roundToInt().coerceAtLeast(1), fH.roundToInt().coerceAtLeast(1)),
                    colorFilter = shadeTintFilter(shade),
                    filterQuality = FilterQuality.Medium
                )
                sprite.emissive?.let { em ->
                    drawImage(
                        image = em,
                        dstOffset = IntOffset(fx.roundToInt(), fy.roundToInt()),
                        dstSize = IntSize(fW.roundToInt().coerceAtLeast(1), fH.roundToInt().coerceAtLeast(1)),
                        alpha = (0.75f + flicker * 3f).coerceIn(0.4f, 1f),
                        blendMode = BlendMode.Screen,
                        filterQuality = FilterQuality.Medium
                    )
                }
            } else {
                drawRoundRect(
                    color = lerp(biome.fogTint, biome.wallPrimary, shade),
                    topLeft = Offset(fx, fy + fH * 0.5f),
                    size = Size(fW, fH * 0.35f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
            }
        }
        TileType.ALTAR -> {
            drawBeveledMasonryRect(left, top, width, height, biome, wallTexture, wallEmissive, shade)
            val sprite = artBank.propSprite("altar")
            val aW = width * 0.64f
            val aH = height * 0.74f
            val ax = left + (width - aW) * 0.5f
            val ay = top + height * 0.22f
            if (sprite != null) {
                drawImage(
                    image = sprite.bitmap,
                    dstOffset = IntOffset(ax.roundToInt(), ay.roundToInt()),
                    dstSize = IntSize(aW.roundToInt().coerceAtLeast(1), aH.roundToInt().coerceAtLeast(1)),
                    colorFilter = shadeTintFilter(shade),
                    filterQuality = FilterQuality.Medium
                )
                sprite.emissive?.let { em ->
                    drawImage(
                        image = em,
                        dstOffset = IntOffset(ax.roundToInt(), ay.roundToInt()),
                        dstSize = IntSize(aW.roundToInt().coerceAtLeast(1), aH.roundToInt().coerceAtLeast(1)),
                        alpha = (0.82f + flicker * 4f).coerceIn(0.45f, 1f),
                        blendMode = BlendMode.Screen,
                        filterQuality = FilterQuality.Medium
                    )
                }
            } else {
                drawRoundRect(
                    color = tokens.accentPrimary.copy(alpha = 0.85f * shade),
                    topLeft = Offset(ax, ay),
                    size = Size(aW, aH),
                    cornerRadius = CornerRadius(12f, 12f),
                    style = Stroke(width = 3f)
                )
            }
        }
        TileType.STAIRS_DOWN, TileType.STAIRS_UP -> {
            val sprite = artBank.propSprite(if (tile.type == TileType.STAIRS_DOWN) "stairs_down" else "stairs_up")
            if (sprite != null) {
                val sW = width * 0.78f
                val sH = height * 0.86f
                val sx = left + (width - sW) * 0.5f
                val sy = top + height * 0.14f
                drawImage(
                    image = sprite.bitmap,
                    dstOffset = IntOffset(sx.roundToInt(), sy.roundToInt()),
                    dstSize = IntSize(sW.roundToInt().coerceAtLeast(1), sH.roundToInt().coerceAtLeast(1)),
                    colorFilter = shadeTintFilter(shade),
                    filterQuality = FilterQuality.Medium
                )
            } else {
                val steps = 5
                for (s in 0 until steps) {
                    val frac = s / steps.toFloat()
                    val sy = if (tile.type == TileType.STAIRS_DOWN) {
                        top + height * (0.58f + frac * 0.38f)
                    } else {
                        top + height * (0.48f - frac * 0.34f)
                    }
                    val stepColor = lerp(biome.fogTint, if (tile.type == TileType.STAIRS_DOWN) tokens.accentPrimary else tokens.manaAccent, shade * (0.85f - frac * 0.35f))
                    drawRect(stepColor, Offset(left + width * (0.10f + frac * 0.06f), sy), Size(width * (0.80f - frac * 0.12f), height * 0.08f))
                }
            }
        }
        TileType.PIT -> {
            if (tile.pitOpen) {
                val sprite = artBank.propSprite("pitfall")
                if (sprite != null) {
                    val pW = width * 0.78f
                    val pH = height * 0.34f
                    val px = left + (width - pW) * 0.5f
                    val py = top + height * 0.68f
                    drawImage(
                        image = sprite.bitmap,
                        dstOffset = IntOffset(px.roundToInt(), py.roundToInt()),
                        dstSize = IntSize(pW.roundToInt().coerceAtLeast(1), pH.roundToInt().coerceAtLeast(1)),
                        colorFilter = shadeTintFilter(shade),
                        filterQuality = FilterQuality.Medium
                    )
                } else {
                    drawOval(
                        color = tokens.screenBg,
                        topLeft = Offset(left + width * 0.14f, top + height * 0.74f),
                        size = Size(width * 0.72f, height * 0.22f)
                    )
                }
            }
        }
        TileType.TELEPORTER -> {
            val sprite = artBank.propSprite("teleporter")
            if (sprite != null) {
                val tW = width * 0.74f
                val tH = height * 0.80f
                val tx = left + (width - tW) * 0.5f
                val ty = top + height * 0.16f
                drawImage(
                    image = sprite.bitmap,
                    dstOffset = IntOffset(tx.roundToInt(), ty.roundToInt()),
                    dstSize = IntSize(tW.roundToInt().coerceAtLeast(1), tH.roundToInt().coerceAtLeast(1)),
                    colorFilter = shadeTintFilter((shade + 0.15f).coerceAtMost(1f)),
                    filterQuality = FilterQuality.Medium
                )
                sprite.emissive?.let { em ->
                    drawImage(
                        image = em,
                        dstOffset = IntOffset(tx.roundToInt(), ty.roundToInt()),
                        dstSize = IntSize(tW.roundToInt().coerceAtLeast(1), tH.roundToInt().coerceAtLeast(1)),
                        alpha = (0.85f + flicker * 4f).coerceIn(0.55f, 1f),
                        blendMode = BlendMode.Screen,
                        filterQuality = FilterQuality.Medium
                    )
                }
            } else {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(tokens.accentSecondary.copy(alpha = 0.10f), tokens.manaAccent.copy(alpha = 0.32f * shade), tokens.accentSecondary.copy(alpha = 0.10f)),
                        startY = top,
                        endY = top + height
                    ),
                    topLeft = Offset(left + width * 0.16f, top + height * 0.08f),
                    size = Size(width * 0.68f, height * 0.84f)
                )
            }
        }
        TileType.FLOOR -> Unit
    }
}

private fun DrawScope.drawFloorItemSilhouette(
    item: Item,
    sprite: SpriteAsset?,
    center: Offset,
    scale: Float,
    shade: Float,
    flicker: Float,
    tokens: ResolvedThemeTokens,
    biome: ResolvedBiome
) {
    val s = 10f * scale
    drawOval(
        color = tokens.screenBg.copy(alpha = 0.58f),
        topLeft = Offset(center.x - s * 1.2f, center.y + s * 0.25f),
        size = Size(s * 2.4f, s * 0.7f)
    )
    if (sprite != null) {
        val targetMax = (28f * scale).coerceAtLeast(14f)
        val bmp = sprite.bitmap
        val fit = targetMax / maxOf(bmp.width, bmp.height).coerceAtLeast(1).toFloat()
        val dw = (bmp.width * fit).roundToInt().coerceAtLeast(1)
        val dh = (bmp.height * fit).roundToInt().coerceAtLeast(1)
        val dx = (center.x - dw * sprite.anchorX).roundToInt()
        val dy = (center.y + s * 0.45f - dh * sprite.anchorY).roundToInt()
        drawImage(
            image = bmp,
            dstOffset = IntOffset(dx, dy),
            dstSize = IntSize(dw, dh),
            colorFilter = shadeTintFilter((shade + 0.12f).coerceAtMost(1f)),
            filterQuality = FilterQuality.Medium
        )
        sprite.emissive?.let { em ->
            val glowPulse = (0.76f + flicker * 2.4f).coerceIn(0.55f, 1.0f)
            val haloColor = if (item.id.contains("runeblade") || item.category == ItemCategory.POTION) {
                tokens.accentSecondary
            } else {
                tokens.accentPrimary
            }
            val haloCenter = Offset(dx + dw * 0.5f, dy + dh * 0.48f)
            val haloRadius = (maxOf(dw, dh) * 0.78f).coerceAtLeast(10f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(haloColor.copy(alpha = 0.28f * glowPulse), Color.Transparent),
                    center = haloCenter,
                    radius = haloRadius
                ),
                radius = haloRadius,
                center = haloCenter
            )
            drawImage(
                image = em,
                dstOffset = IntOffset(dx, dy),
                dstSize = IntSize(dw, dh),
                alpha = glowPulse,
                filterQuality = FilterQuality.Medium
            )
        }
        return
    }

    when {
        item.id == "relic_echo_crown" -> {
            val crownPath = Path().apply {
                moveTo(center.x - s, center.y + s * 0.3f)
                lineTo(center.x - s, center.y - s * 0.6f)
                lineTo(center.x - s * 0.4f, center.y - s * 0.1f)
                lineTo(center.x, center.y - s * 0.9f)
                lineTo(center.x + s * 0.4f, center.y - s * 0.1f)
                lineTo(center.x + s, center.y - s * 0.6f)
                lineTo(center.x + s, center.y + s * 0.3f)
                close()
            }
            drawPath(crownPath, color = tokens.accentPrimary.copy(alpha = shade))
        }
        item.category == ItemCategory.WEAPON -> {
            drawLine(tokens.textPrimary.copy(alpha = shade), Offset(center.x - s * 0.9f, center.y + s * 0.2f), Offset(center.x + s * 0.9f, center.y - s * 0.7f), strokeWidth = 3f * scale)
            drawLine(tokens.accentPrimary.copy(alpha = shade), Offset(center.x - s * 0.6f, center.y - s * 0.25f), Offset(center.x - s * 0.1f, center.y + s * 0.35f), strokeWidth = 2.5f * scale)
        }
        item.category == ItemCategory.KEY -> {
            drawCircle(tokens.accentPrimary.copy(alpha = shade), radius = s * 0.42f, center = Offset(center.x - s * 0.45f, center.y - s * 0.1f), style = Stroke(width = 2.2f * scale))
            drawLine(tokens.accentPrimary.copy(alpha = shade), Offset(center.x - s * 0.05f, center.y - s * 0.1f), Offset(center.x + s * 0.85f, center.y - s * 0.1f), strokeWidth = 2.4f * scale)
            drawLine(tokens.accentPrimary.copy(alpha = shade), Offset(center.x + s * 0.55f, center.y - s * 0.1f), Offset(center.x + s * 0.55f, center.y + s * 0.35f), strokeWidth = 2f * scale)
        }
        item.category == ItemCategory.POTION || item.category == ItemCategory.FLASK -> {
            val fill = if (item.category == ItemCategory.POTION) tokens.success else tokens.textMuted
            drawCircle(fill.copy(alpha = shade), radius = s * 0.55f, center = Offset(center.x, center.y))
            drawRect(tokens.textPrimary.copy(alpha = shade), Offset(center.x - s * 0.22f, center.y - s * 0.92f), Size(s * 0.44f, s * 0.42f))
        }
        item.category == ItemCategory.TORCH -> {
            drawLine(biome.trimAccent.copy(alpha = shade), Offset(center.x - s * 0.5f, center.y + s * 0.35f), Offset(center.x + s * 0.4f, center.y - s * 0.45f), strokeWidth = 3.2f * scale)
            drawCircle(biome.torchGlow.copy(alpha = shade), radius = s * 0.42f, center = Offset(center.x + s * 0.5f, center.y - s * 0.55f))
        }
        else -> {
            drawRoundRect(
                color = biome.trimAccent.copy(alpha = shade),
                topLeft = Offset(center.x - s * 0.65f, center.y - s * 0.45f),
                size = Size(s * 1.3f, s * 0.9f),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

private fun DrawScope.drawMonsterSprite(
    monster: Monster,
    sprite: SpriteAsset?,
    centerX: Float,
    bottomY: Float,
    maxWidth: Float,
    maxHeight: Float,
    breatheOffset: Float,
    shade: Float,
    flicker: Float,
    tokens: ResolvedThemeTokens,
    biome: ResolvedBiome
) {
    if (sprite != null) {
        val bmp = sprite.bitmap
        val targetH = maxHeight * sprite.scaleRatio
        val fit = minOf(maxWidth / bmp.width.coerceAtLeast(1).toFloat(), targetH / bmp.height.coerceAtLeast(1).toFloat())
        val dw = (bmp.width * fit).roundToInt().coerceAtLeast(1)
        val dh = (bmp.height * fit).roundToInt().coerceAtLeast(1)
        val dx = (centerX - dw * sprite.anchorX).roundToInt()
        val dy = (bottomY - 4f - dh * sprite.anchorY + breatheOffset).roundToInt()

        // Ground contact shadow
        drawOval(
            color = tokens.screenBg.copy(alpha = 0.62f),
            topLeft = Offset(centerX - dw * 0.44f, bottomY - 12f),
            size = Size(dw * 0.88f, 16f)
        )

        // Torchlit base sprite
        drawImage(
            image = bmp,
            dstOffset = IntOffset(dx, dy),
            dstSize = IntSize(dw, dh),
            colorFilter = shadeTintFilter((shade + 0.10f).coerceAtMost(1f)),
            filterQuality = FilterQuality.Medium
        )

        // Full-brightness emissive eyes / furnace core / arcane runes
        sprite.emissive?.let { em ->
            drawImage(
                image = em,
                dstOffset = IntOffset(dx, dy),
                dstSize = IntSize(dw, dh),
                alpha = (0.82f + flicker * 2.5f).coerceIn(0.65f, 1.0f),
                filterQuality = FilterQuality.Medium
            )
        }

        // Framed HP bar
        val hpFrac = (monster.hp.toFloat() / monster.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        val barW = (dw * 0.78f).coerceAtLeast(42f)
        val barLeft = centerX - barW * 0.5f
        val barTop = (dy - 10f).coerceAtLeast(4f)
        drawRoundRect(tokens.screenBg.copy(alpha = 0.85f), Offset(barLeft, barTop), Size(barW, 7f), CornerRadius(3f, 3f))
        drawRoundRect(tokens.danger, Offset(barLeft + 1f, barTop + 1f), Size((barW - 2f) * hpFrac, 5f), CornerRadius(2f, 2f))
        return
    }

    val bodyW = maxWidth * 0.72f
    val bodyH = maxHeight * 0.72f
    val topY = bottomY - bodyH - 8f + breatheOffset

    drawOval(
        color = tokens.screenBg.copy(alpha = 0.6f),
        topLeft = Offset(centerX - bodyW * 0.58f, bottomY - 12f),
        size = Size(bodyW * 1.16f, 16f)
    )

    val (primary, secondary, eyeColor) = when (monster.kind) {
        "crawler" -> Triple(tokens.success, biome.wallSecondary, tokens.accentPrimary)
        "wraith" -> Triple(tokens.accentSecondary, tokens.manaAccent, tokens.textPrimary)
        "golem" -> Triple(biome.wallPrimary, biome.trimAccent, tokens.danger)
        "warden" -> Triple(tokens.accentPrimary, tokens.danger, tokens.textPrimary)
        else -> Triple(biome.wallPrimary, biome.mortar, tokens.danger)
    }

    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(primary.copy(alpha = shade), secondary.copy(alpha = shade)),
            startY = topY + bodyH * 0.22f,
            endY = bottomY - 8f
        ),
        topLeft = Offset(centerX - bodyW * 0.46f, topY + bodyH * 0.24f),
        size = Size(bodyW * 0.92f, bodyH * 0.74f),
        cornerRadius = CornerRadius(14f, 14f)
    )

    val headR = bodyW * 0.27f
    val headCenter = Offset(centerX, topY + headR + 2f)
    drawCircle(primary.copy(alpha = shade), radius = headR, center = headCenter)
    drawCircle(eyeColor, radius = (headR * 0.20f).coerceAtLeast(2.5f), center = Offset(centerX - headR * 0.38f, headCenter.y))
    drawCircle(eyeColor, radius = (headR * 0.20f).coerceAtLeast(2.5f), center = Offset(centerX + headR * 0.38f, headCenter.y))

    val hpFrac = (monster.hp.toFloat() / monster.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val barW = bodyW * 0.95f
    val barLeft = centerX - barW * 0.5f
    val barTop = (topY - 12f).coerceAtLeast(4f)
    drawRoundRect(tokens.screenBg.copy(alpha = 0.85f), Offset(barLeft, barTop), Size(barW, 7f), CornerRadius(3f, 3f))
    drawRoundRect(tokens.danger, Offset(barLeft + 1f, barTop + 1f), Size((barW - 2f) * hpFrac, 5f), CornerRadius(2f, 2f))
}

private val scratchQuadMatrix = Matrix()
private val scratchQuadSrc = FloatArray(8)
private val scratchQuadPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
private val shadeFilterCache = arrayOfNulls<PorterDuffColorFilter>(256)
private val screenXfermode = android.graphics.PorterDuffXfermode(PorterDuff.Mode.SCREEN)

private fun cachedShadeFilter(c: Int): PorterDuffColorFilter {
    val idx = c.coerceIn(0, 255)
    return shadeFilterCache[idx] ?: PorterDuffColorFilter(
        android.graphics.Color.rgb(idx, idx, idx),
        PorterDuff.Mode.MULTIPLY
    ).also { shadeFilterCache[idx] = it }
}

private fun DrawScope.drawPerspectiveQuad(
    bitmap: ImageBitmap,
    dstQuad: FloatArray,
    shade: Float,
    additive: Boolean = false
) {
    val androidBmp = bitmap.asAndroidBitmap()
    val bw = androidBmp.width.toFloat()
    val bh = androidBmp.height.toFloat()
    scratchQuadSrc[0] = 0f; scratchQuadSrc[1] = 0f
    scratchQuadSrc[2] = bw; scratchQuadSrc[3] = 0f
    scratchQuadSrc[4] = bw; scratchQuadSrc[5] = bh
    scratchQuadSrc[6] = 0f; scratchQuadSrc[7] = bh
    scratchQuadMatrix.reset()
    if (!scratchQuadMatrix.setPolyToPoly(scratchQuadSrc, 0, dstQuad, 0, 4)) return
    val c = (shade.coerceIn(0.10f, 1.0f) * 255f).roundToInt().coerceIn(20, 255)
    if (additive) {
        scratchQuadPaint.colorFilter = null
        scratchQuadPaint.alpha = c
        scratchQuadPaint.xfermode = screenXfermode
    } else {
        scratchQuadPaint.xfermode = null
        scratchQuadPaint.alpha = 255
        scratchQuadPaint.colorFilter = cachedShadeFilter(c)
    }
    drawContext.canvas.nativeCanvas.drawBitmap(androidBmp, scratchQuadMatrix, scratchQuadPaint)
    scratchQuadPaint.xfermode = null
    scratchQuadPaint.alpha = 255
}

private fun DrawScope.drawWallTorch(
    sconce: ImageBitmap,
    flame: ImageBitmap,
    center: Offset,
    scale: Float,
    flamePulse: Float,
    torchGlow: Color,
    isLeft: Boolean
) {
    val scW = (46f * scale).roundToInt().coerceAtLeast(12)
    val scH = (scW * (sconce.height.toFloat() / sconce.width.coerceAtLeast(1))).roundToInt().coerceAtLeast(18)
    // Warm inverse-square torchlight halo on surrounding masonry
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(torchGlow.copy(alpha = 0.34f * scale), Color.Transparent),
            center = Offset(center.x, center.y - scH * 0.25f),
            radius = 96f * scale
        ),
        radius = 96f * scale,
        center = Offset(center.x, center.y - scH * 0.25f)
    )
    drawImage(
        image = sconce,
        dstOffset = IntOffset((center.x - scW * 0.5f).roundToInt(), (center.y - scH * 0.25f).roundToInt()),
        dstSize = IntSize(scW, scH),
        filterQuality = FilterQuality.Medium
    )
    val flW = (62f * scale * flamePulse).roundToInt().coerceAtLeast(16)
    val flH = (78f * scale * flamePulse).roundToInt().coerceAtLeast(20)
    val shiftX = if (isLeft) 5f * scale else -5f * scale
    drawImage(
        image = flame,
        dstOffset = IntOffset((center.x - flW * 0.5f + shiftX).roundToInt(), (center.y - flH * 0.84f).roundToInt()),
        dstSize = IntSize(flW, flH),
        blendMode = BlendMode.Screen,
        filterQuality = FilterQuality.Medium
    )
}
