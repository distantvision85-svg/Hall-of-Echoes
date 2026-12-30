package com.hallofechoes.game.engine

import kotlin.math.abs

/**
 * Pure, deterministic 6 Hz simulation engine for Hall of Echoes.
 * Zero Android framework imports so all rules and cheats can be unit-tested on JVM.
 */
object GameEngine {

    const val TICKS_PER_SECOND = 6

    fun updateCheats(state: GameState, transform: (CheatConfig) -> CheatConfig): GameState =
        state.copy(cheats = transform(state.cheats))

    fun restorePartyFull(state: GameState): GameState {
        val restored = state.champions.map { c ->
            c.copy(
                hp = c.maxHp,
                stamina = c.maxStamina,
                mana = c.maxMana,
                food = 1024,
                water = 1024,
                wounds = emptySet(),
                actionCooldownTicks = 0
            )
        }
        return appendLog(state.copy(champions = restored), "Cheat: Party fully restored.")
    }

    fun stepTick(state: GameState): GameState {
        val nextTick = state.tick + 1
        var updated = state.copy(tick = nextTick)

        val (dueEvents, remainingEvents) = updated.pendingEvents.partition { it.executeAtTick <= nextTick }
        updated = updated.copy(pendingEvents = remainingEvents)
        for (evt in dueEvents) {
            updated = applyActuatorAction(updated, evt.action, evt.targetX, evt.targetY)
        }

        updated = advanceDoors(updated)
        updated = advanceProjectiles(updated)
        updated = advanceMonsters(updated)
        updated = advanceChampions(updated, nextTick)

        return updated
    }

    fun turnPartyLeft(state: GameState): GameState =
        state.copy(partyFacing = state.partyFacing.turnLeft(), isSleeping = false)

    fun turnPartyRight(state: GameState): GameState =
        state.copy(partyFacing = state.partyFacing.turnRight(), isSleeping = false)

    fun moveParty(state: GameState, moveDir: Direction): GameState {
        if (state.champions.none { it.isAlive }) return state
        val targetX = state.partyX + moveDir.dx
        val targetY = state.partyY + moveDir.dy
        val level = state.currentLevel
        val targetTile = level.tileAt(targetX, targetY)

        if (!targetTile.isPassable()) {
            return appendLog(state, "Blocked.")
        }

        if (level.monsters.any { it.x == targetX && it.y == targetY && it.hp > 0 }) {
            return appendLog(state, "A creature blocks your path.")
        }

        var next = state.copy(partyX = targetX, partyY = targetY, isSleeping = false)

        val plates = level.actuators.filter {
            it.x == targetX && it.y == targetY && it.trigger == ActuatorTrigger.PARTY_STEP
        }
        for (plate in plates) {
            next = triggerActuator(next, plate)
        }

        if (targetTile.type == TileType.TELEPORTER && targetTile.teleportDestX != null && targetTile.teleportDestY != null) {
            next = next.copy(
                partyX = targetTile.teleportDestX,
                partyY = targetTile.teleportDestY,
                currentLevelIndex = targetTile.teleportDestLevel ?: next.currentLevelIndex
            )
            next = appendLog(next, "You shimmer through a teleporter.")
        }

        if (targetTile.type == TileType.PIT && targetTile.pitOpen) {
            if (next.cheats.godMode) {
                next = appendLog(next, "God Mode shields you from the pit trap!")
            } else {
                val damaged = next.champions.map { c ->
                    if (c.isAlive) c.copy(hp = (c.hp - 12).coerceAtLeast(0)) else c
                }
                next = next.copy(champions = damaged)
                next = appendLog(next, "The party tumbles into a pit!")
            }
        }

        return next
    }

    fun interactAhead(state: GameState): GameState {
        val frontX = state.partyX + state.partyFacing.dx
        val frontY = state.partyY + state.partyFacing.dy
        val level = state.currentLevel

        // 0. Skeleton Key cheat: tapping any closed door opens it immediately
        val frontTile = level.tileAt(frontX, frontY)
        if (state.cheats.skeletonKey && frontTile.type == TileType.DOOR && frontTile.doorState != DoorState.OPEN) {
            return appendLog(applyActuatorAction(state, ActuatorAction.OPEN_DOOR, frontX, frontY), "Skeleton Key unseals the gate.")
        }

        // 1. Check wall switch or keyhole on the tile ahead facing the party
        val switch = level.actuators.firstOrNull { act ->
            act.x == frontX && act.y == frontY &&
                (act.trigger == ActuatorTrigger.WALL_SWITCH || act.trigger == ActuatorTrigger.KEYHOLE) &&
                (act.wallFacing == null || act.wallFacing == state.partyFacing.opposite())
        }
        if (switch != null) {
            if (switch.trigger == ActuatorTrigger.KEYHOLE && switch.requiredItemId != null && !state.cheats.skeletonKey) {
                val hasKey = state.champions.any { c ->
                    c.leftHand?.id == switch.requiredItemId ||
                        c.rightHand?.id == switch.requiredItemId ||
                        c.backpack.any { it.id == switch.requiredItemId }
                }
                if (!hasKey) {
                    return appendLog(state, "It is locked. You need the right key.")
                }
            }
            return appendLog(triggerActuator(state, switch), "Click! Mechanism activated.")
        }

        // 2. Pick up first floor item at party tile
        val itemIdx = level.floorItems.indexOfFirst { it.x == state.partyX && it.y == state.partyY }
        if (itemIdx >= 0 && state.champions.isNotEmpty()) {
            val floorItem = level.floorItems[itemIdx]
            val champIdx = state.activeCasterIndex.coerceIn(0, state.champions.lastIndex)
            val champ = state.champions[champIdx]
            val updatedChamp = when {
                champ.rightHand == null -> champ.copy(rightHand = floorItem.item)
                champ.leftHand == null -> champ.copy(leftHand = floorItem.item)
                else -> champ.copy(backpack = champ.backpack + floorItem.item)
            }
            val newLevels = state.levels.toMutableList()
            newLevels[state.currentLevelIndex] = level.copy(
                floorItems = level.floorItems.filterIndexed { i, _ -> i != itemIdx }
            )
            val newChamps = state.champions.toMutableList().apply { this[champIdx] = updatedChamp }
            return appendLog(
                state.copy(levels = newLevels, champions = newChamps),
                "${champ.name} picked up ${floorItem.item.name}."
            )
        }

        return state
    }

    fun selectRune(state: GameState, rune: String): GameState {
        val nextRow = RuneMagic.nextRowFor(state.queuedRunes) ?: return state
        if (rune !in nextRow.runes) return state
        return state.copy(queuedRunes = state.queuedRunes + rune)
    }

    fun clearRunes(state: GameState): GameState = state.copy(queuedRunes = emptyList())

    fun castQueuedSpell(state: GameState): GameState {
        val casterIdx = state.activeCasterIndex.coerceIn(0, state.champions.lastIndex.coerceAtLeast(0))
        val caster = state.champions.getOrNull(casterIdx) ?: return state
        if (!caster.isAlive) return appendLog(state, "${caster.name} cannot cast.")

        val resolved = RuneMagic.resolveSpell(state.queuedRunes)
            ?: return appendLog(state.copy(queuedRunes = emptyList()), "The runes fizzle harmlessly.")

        val (power, spell) = resolved
        val cost = if (state.cheats.infiniteMana) 0 else RuneMagic.manaCost(state.queuedRunes[0], spell)
        if (caster.mana < cost) {
            return appendLog(state.copy(queuedRunes = emptyList()), "${caster.name} needs more mana.")
        }

        val xpMult = if (state.cheats.boostedXp) 5L else 1L
        val updatedCaster = caster.copy(
            mana = (caster.mana - cost).coerceAtLeast(0),
            skillXp = caster.skillXp + (spell.school to ((caster.skillXp[spell.school] ?: 0L) + 60L * power * xpMult))
        )
        val champs = state.champions.toMutableList().apply { this[casterIdx] = updatedCaster }
        var next = state.copy(champions = champs, queuedRunes = emptyList())

        next = when (spell.effect) {
            SpellEffect.LIGHT -> next.copy(
                magicalLightLevel = (next.magicalLightLevel + power).coerceAtMost(6)
            ).let { appendLog(it, "${caster.name} casts ${spell.name}.") }

            SpellEffect.FIREBALL, SpellEffect.POISON_BOLT -> {
                val proj = Projectile(
                    id = "proj_${next.tick}_${casterIdx}",
                    name = spell.name,
                    x = next.partyX,
                    y = next.partyY,
                    subTile = SubTile.NE,
                    direction = next.partyFacing,
                    power = 12 * power,
                    rangeRemaining = 6 + power,
                    fromParty = true
                )
                appendLog(next.copy(projectiles = next.projectiles + proj), "${caster.name} launches ${spell.name}!")
            }

            SpellEffect.HEAL_POTION -> {
                val healed = next.champions.map { c ->
                    if (c.isAlive) c.copy(hp = (c.hp + 15 * power).coerceAtMost(c.maxHp)) else c
                }
                appendLog(next.copy(champions = healed), "${caster.name} invokes ${spell.name}.")
            }

            SpellEffect.PARTY_SHIELD -> {
                val boosted = next.champions.map { c ->
                    if (c.isAlive) c.copy(stamina = (c.stamina + 20 * power).coerceAtMost(c.maxStamina)) else c
                }
                appendLog(next.copy(champions = boosted), "${caster.name} casts ${spell.name}.")
            }

            SpellEffect.OPEN_DOOR -> {
                val fx = next.partyX + next.partyFacing.dx
                val fy = next.partyY + next.partyFacing.dy
                appendLog(applyActuatorAction(next, ActuatorAction.TOGGLE_DOOR, fx, fy), "${caster.name} casts Unseal Gate.")
            }
        }

        return next
    }

    fun meleeAttack(state: GameState, championIndex: Int): GameState {
        val champ = state.champions.getOrNull(championIndex) ?: return state
        if (!champ.isAlive || (!state.cheats.rapidAttack && champ.actionCooldownTicks > 0)) return state

        val fx = state.partyX + state.partyFacing.dx
        val fy = state.partyY + state.partyFacing.dy
        val level = state.currentLevel
        val targetIdx = level.monsters.indexOfFirst { it.x == fx && it.y == fy && it.hp > 0 }

        val xpMult = if (state.cheats.boostedXp) 5L else 1L
        val staminaCost = if (state.cheats.infiniteStamina) 0 else 8
        val cooldown = if (state.cheats.rapidAttack) 0 else 6

        val updatedChamp = champ.copy(
            actionCooldownTicks = cooldown,
            stamina = (champ.stamina - staminaCost).coerceAtLeast(0),
            skillXp = champ.skillXp + (SkillClass.FIGHTER to ((champ.skillXp[SkillClass.FIGHTER] ?: 0L) + 45L * xpMult))
        )
        val champs = state.champions.toMutableList().apply { this[championIndex] = updatedChamp }

        if (targetIdx < 0) {
            return appendLog(state.copy(champions = champs), "${champ.name} swings at the air.")
        }

        val weaponBonus = champ.rightHand?.attackPower ?: 4
        val damage = (weaponBonus + champ.strength / 6 + champ.skillLevel(SkillClass.FIGHTER) * 3).coerceAtLeast(3)
        val monster = level.monsters[targetIdx]
        val newHp = (monster.hp - damage).coerceAtLeast(0)
        val updatedMonsters = level.monsters.toMutableList()
        if (newHp == 0) {
            updatedMonsters.removeAt(targetIdx)
        } else {
            updatedMonsters[targetIdx] = monster.copy(hp = newHp)
        }
        val newLevels = state.levels.toMutableList().apply {
            this[state.currentLevelIndex] = level.copy(monsters = updatedMonsters)
        }
        val msg = if (newHp == 0) "${champ.name} slays ${monster.name} ($damage dmg)!" else "${champ.name} hits ${monster.name} for $damage."
        return appendLog(state.copy(champions = champs, levels = newLevels), msg)
    }

    private fun triggerActuator(state: GameState, actuator: Actuator): GameState {
        if (actuator.delayTicks > 0) {
            val evt = PendingEvent(
                executeAtTick = state.tick + actuator.delayTicks,
                action = actuator.action,
                targetX = actuator.targetX,
                targetY = actuator.targetY
            )
            return state.copy(pendingEvents = state.pendingEvents + evt)
        }
        return applyActuatorAction(state, actuator.action, actuator.targetX, actuator.targetY)
    }

    private fun applyActuatorAction(state: GameState, action: ActuatorAction, tx: Int, ty: Int): GameState {
        val level = state.currentLevel
        val newTiles = level.tiles.map { tile ->
            if (tile.x != tx || tile.y != ty) {
                tile
            } else {
                when (action) {
                    ActuatorAction.TOGGLE_DOOR -> if (tile.type == TileType.DOOR) {
                        val nextDoor = if (tile.doorState == DoorState.OPEN || tile.doorState == DoorState.OPENING) {
                            DoorState.CLOSING
                        } else {
                            DoorState.OPENING
                        }
                        tile.copy(doorState = nextDoor)
                    } else tile
                    ActuatorAction.OPEN_DOOR -> if (tile.type == TileType.DOOR) tile.copy(doorState = DoorState.OPENING) else tile
                    ActuatorAction.CLOSE_DOOR -> if (tile.type == TileType.DOOR) tile.copy(doorState = DoorState.CLOSING) else tile
                    ActuatorAction.TOGGLE_PIT -> if (tile.type == TileType.PIT) tile.copy(pitOpen = !tile.pitOpen) else tile
                    ActuatorAction.TELEPORT_PARTY -> tile
                }
            }
        }
        val newLevels = state.levels.toMutableList().apply {
            this[state.currentLevelIndex] = level.copy(tiles = newTiles)
        }
        return state.copy(levels = newLevels)
    }

    private fun advanceDoors(state: GameState): GameState {
        val level = state.currentLevel
        val newTiles = level.tiles.map { tile ->
            if (tile.type != TileType.DOOR) tile else when (tile.doorState) {
                DoorState.OPENING -> {
                    val p = (tile.doorProgress + 1).coerceAtMost(4)
                    tile.copy(doorProgress = p, doorState = if (p == 4) DoorState.OPEN else DoorState.OPENING)
                }
                DoorState.CLOSING -> {
                    val p = (tile.doorProgress - 1).coerceAtLeast(0)
                    tile.copy(doorProgress = p, doorState = if (p == 0) DoorState.CLOSED else DoorState.CLOSING)
                }
                else -> tile
            }
        }
        val newLevels = state.levels.toMutableList().apply {
            this[state.currentLevelIndex] = level.copy(tiles = newTiles)
        }
        return state.copy(levels = newLevels)
    }

    private fun advanceProjectiles(state: GameState): GameState {
        if (state.projectiles.isEmpty()) return state
        val level = state.currentLevel
        val monsters = level.monsters.toMutableList()
        val surviving = mutableListOf<Projectile>()
        var logState = state

        for (p in state.projectiles) {
            val nx = p.x + p.direction.dx
            val ny = p.y + p.direction.dy
            val tile = level.tileAt(nx, ny)
            if (!tile.isPassable() || p.rangeRemaining <= 0) {
                continue
            }
            val hitIdx = monsters.indexOfFirst { it.x == nx && it.y == ny && it.hp > 0 }
            if (p.fromParty && hitIdx >= 0) {
                val m = monsters[hitIdx]
                val remHp = (m.hp - p.power).coerceAtLeast(0)
                if (remHp == 0) {
                    monsters.removeAt(hitIdx)
                    logState = appendLog(logState, "${p.name} destroys ${m.name}!")
                } else {
                    monsters[hitIdx] = m.copy(hp = remHp)
                    logState = appendLog(logState, "${p.name} blasts ${m.name} for ${p.power}.")
                }
            } else {
                surviving.add(p.copy(x = nx, y = ny, rangeRemaining = p.rangeRemaining - 1))
            }
        }

        val newLevels = logState.levels.toMutableList().apply {
            this[logState.currentLevelIndex] = level.copy(monsters = monsters)
        }
        return logState.copy(levels = newLevels, projectiles = surviving)
    }

    private fun advanceMonsters(state: GameState): GameState {
        val level = state.currentLevel
        if (level.monsters.isEmpty()) return state
        var champs = state.champions
        var logState = state

        val updatedMonsters = level.monsters.map { m ->
            if (m.moveCooldownTicks > 0) {
                m.copy(moveCooldownTicks = m.moveCooldownTicks - 1)
            } else {
                val dist = abs(m.x - state.partyX) + abs(m.y - state.partyY)
                if (dist == 1) {
                    val targetIdx = champs.indexOfFirst { it.isAlive }
                    if (targetIdx >= 0) {
                        val c = champs[targetIdx]
                        if (state.cheats.godMode) {
                            logState = appendLog(logState, "${m.name} strikes ${c.name}, blocked by God Mode!")
                        } else {
                            val updatedC = c.copy(hp = (c.hp - m.attackDamage).coerceAtLeast(0))
                            champs = champs.toMutableList().apply { this[targetIdx] = updatedC }
                            logState = appendLog(logState, "${m.name} strikes ${c.name} for ${m.attackDamage}!")
                        }
                    }
                    m.copy(moveCooldownTicks = m.baseMoveInterval)
                } else if (dist in 2..5) {
                    val stepX = m.x + (state.partyX - m.x).coerceIn(-1, 1)
                    val stepY = m.y + (state.partyY - m.y).coerceIn(-1, 1)
                    val tryTile = if (abs(state.partyX - m.x) >= abs(state.partyY - m.y)) {
                        level.tileAt(stepX, m.y)
                    } else {
                        level.tileAt(m.x, stepY)
                    }
                    if (tryTile.isPassable() && !(tryTile.x == state.partyX && tryTile.y == state.partyY)) {
                        m.copy(x = tryTile.x, y = tryTile.y, moveCooldownTicks = m.baseMoveInterval)
                    } else {
                        m.copy(moveCooldownTicks = m.baseMoveInterval)
                    }
                } else {
                    m.copy(moveCooldownTicks = m.baseMoveInterval)
                }
            }
        }

        val newLevels = logState.levels.toMutableList().apply {
            this[logState.currentLevelIndex] = level.copy(monsters = updatedMonsters)
        }
        return logState.copy(champions = champs, levels = newLevels)
    }

    private fun advanceChampions(state: GameState, tick: Long): GameState {
        val decaySurvival = !state.cheats.noSurvivalDecay && tick % 60L == 0L
        val regenMana = tick % 18L == 0L
        val decayLight = !state.cheats.fullBright && tick % 120L == 0L && state.magicalLightLevel > 0

        val updatedChamps = state.champions.map { c ->
            if (!c.isAlive) c else {
                val cd = if (state.cheats.rapidAttack) 0 else (c.actionCooldownTicks - 1).coerceAtLeast(0)
                val nextFood = if (decaySurvival) (c.food - 1).coerceAtLeast(0) else c.food
                val nextWater = if (decaySurvival) (c.water - 1).coerceAtLeast(0) else c.water
                val nextMana = if (state.cheats.infiniteMana) c.maxMana
                    else if (regenMana) (c.mana + if (state.isSleeping) 3 else 1).coerceAtMost(c.maxMana) else c.mana
                val nextStam = if (state.cheats.infiniteStamina) c.maxStamina
                    else if (regenMana) (c.stamina + if (state.isSleeping) 6 else 2).coerceAtMost(c.maxStamina) else c.stamina
                val nextHp = if (regenMana && state.isSleeping) (c.hp + 2).coerceAtMost(c.maxHp) else c.hp
                c.copy(
                    actionCooldownTicks = cd,
                    food = nextFood,
                    water = nextWater,
                    mana = nextMana,
                    stamina = nextStam,
                    hp = nextHp
                )
            }
        }
        return state.copy(
            champions = updatedChamps,
            magicalLightLevel = if (decayLight) state.magicalLightLevel - 1 else state.magicalLightLevel
        )
    }

    private fun appendLog(state: GameState, message: String): GameState =
        state.copy(messageLog = (state.messageLog + message).takeLast(6))
}
