package com.hallofechoes.game.engine

import kotlin.math.abs

object GameEngine {

    const val TICKS_PER_SECOND = 6
    const val MAX_PARTY_SIZE = 4

    fun updateCheats(state: GameState, transform: (CheatConfig) -> CheatConfig): GameState =
        state.copy(cheats = transform(state.cheats))

    fun toggleSleep(state: GameState): GameState {
        val nextSleep = !state.isSleeping
        val msg = if (nextSleep) "The party makes camp to recover." else "The party breaks camp."
        return appendLog(state.copy(isSleeping = nextSleep), msg)
    }

    fun restorePartyFull(state: GameState): GameState {
        val restored = state.champions.map { c ->
            c.copy(
                hp = c.maxHp,
                stamina = c.maxStamina,
                mana = c.maxMana,
                food = 1024,
                water = 1024,
                wounds = emptySet(),
                poisonTicks = 0,
                actionCooldownTicks = 0
            )
        }
        return appendLog(state.copy(champions = restored), "Cheat: Party fully restored.")
    }

    fun isEquippable(item: Item): Boolean =
        item.preferredSlot != null ||
            item.category in setOf(ItemCategory.WEAPON, ItemCategory.ARMOR, ItemCategory.TORCH)

    /** Classic Dungeon Master weapon-bound action palette (up to 3 contextual actions per weapon). */
    fun availableActions(champion: Champion): List<CombatAction> {
        val wpn = champion.rightHand ?: return listOf(CombatAction.PUNCH, CombatAction.KICK, CombatAction.WAR_CRY)
        val id = wpn.id.lowercase()
        val name = wpn.name.lowercase()
        return when {
            id.contains("blade") || id.contains("falchion") || name.contains("runeblade") || name.contains("vorpal") ->
                listOf(CombatAction.SWING, CombatAction.THRUST, CombatAction.DISRUPT)
            id.contains("dirk") || id.contains("dagger") || name.contains("dagger") || name.contains("stiletto") ->
                listOf(CombatAction.STAB, CombatAction.THROW, CombatAction.PARRY)
            id.contains("bow") || name.contains("bow") || name.contains("sling") ->
                listOf(CombatAction.SHOOT, CombatAction.THROW, CombatAction.PARRY)
            id.contains("staff") || id.contains("sceptre") || id.contains("wand") || name.contains("staff") || name.contains("wand") ->
                listOf(CombatAction.LIGHT, CombatAction.HEAL, CombatAction.FREEZE_LIFE)
            id.contains("axe") || id.contains("hammer") || id.contains("cleaver") || id.contains("mace") ->
                listOf(CombatAction.SWING, CombatAction.CHOP, CombatAction.PARRY)
            id.contains("spear") || id.contains("halberd") ->
                listOf(CombatAction.THRUST, CombatAction.SWING, CombatAction.PARRY)
            wpn.category == ItemCategory.TORCH ->
                listOf(CombatAction.SWING, CombatAction.LIGHT, CombatAction.PARRY)
            else ->
                listOf(CombatAction.SWING, CombatAction.THRUST, CombatAction.PARRY)
        }
    }

    fun equipFromBackpack(state: GameState, champIndex: Int, backpackIndex: Int): GameState {
        val champ = state.champions.getOrNull(champIndex) ?: return state
        val item = champ.backpack.getOrNull(backpackIndex) ?: return state
        if (!isEquippable(item)) return state
        val slot = item.preferredSlot ?: when (item.category) {
            ItemCategory.WEAPON -> EquipmentSlot.RIGHT_HAND
            ItemCategory.TORCH -> EquipmentSlot.LEFT_HAND
            ItemCategory.ARMOR -> EquipmentSlot.TORSO
            else -> return state
        }
        val previous = champ.equippedItem(slot)
        val newPack = champ.backpack.toMutableList().apply {
            removeAt(backpackIndex)
            if (previous != null) add(previous)
        }
        val updated = setSlot(champ, slot, item).copy(backpack = newPack)
        val champs = state.champions.toMutableList().apply { this[champIndex] = updated }
        return appendLog(state.copy(champions = champs), "${champ.name} equips ${item.name}.")
    }

    fun unequipToBackpack(state: GameState, champIndex: Int, slot: EquipmentSlot): GameState {
        val champ = state.champions.getOrNull(champIndex) ?: return state
        val item = champ.equippedItem(slot) ?: return state
        val updated = setSlot(champ, slot, null).copy(backpack = champ.backpack + item)
        val champs = state.champions.toMutableList().apply { this[champIndex] = updated }
        return appendLog(state.copy(champions = champs), "${champ.name} stows ${item.name}.")
    }

    fun transferBackpackItem(state: GameState, fromChampIndex: Int, backpackIndex: Int, toChampIndex: Int): GameState {
        if (fromChampIndex == toChampIndex) return state
        val from = state.champions.getOrNull(fromChampIndex) ?: return state
        val to = state.champions.getOrNull(toChampIndex) ?: return state
        val item = from.backpack.getOrNull(backpackIndex) ?: return state
        val updatedFrom = from.copy(backpack = from.backpack.toMutableList().apply { removeAt(backpackIndex) })
        val updatedTo = to.copy(backpack = to.backpack + item)
        val champs = state.champions.toMutableList().apply {
            this[fromChampIndex] = updatedFrom
            this[toChampIndex] = updatedTo
        }
        return appendLog(state.copy(champions = champs), "${from.name} passes ${item.name} to ${to.name}.")
    }

    fun equipDeltaSummary(champion: Champion, item: Item): String? {
        if (!isEquippable(item)) return null
        val slot = item.preferredSlot ?: when (item.category) {
            ItemCategory.WEAPON -> EquipmentSlot.RIGHT_HAND
            ItemCategory.TORCH -> EquipmentSlot.LEFT_HAND
            ItemCategory.ARMOR -> EquipmentSlot.TORSO
            else -> return null
        }
        val equipped = champion.equippedItem(slot)
        val dAtk = item.attackPower - (equipped?.attackPower ?: 0)
        val dDef = item.defensePower - (equipped?.defensePower ?: 0)
        val parts = mutableListOf<String>()
        if (dAtk != 0) parts.add("${if (dAtk > 0) "+" else ""}$dAtk ATK")
        if (dDef != 0) parts.add("${if (dDef > 0) "+" else ""}$dDef DEF")
        return if (parts.isEmpty()) "Same" else parts.joinToString(", ")
    }

    fun dropBackpackItem(state: GameState, champIndex: Int, backpackIndex: Int): GameState {
        val champ = state.champions.getOrNull(champIndex) ?: return state
        val item = champ.backpack.getOrNull(backpackIndex) ?: return state
        val updatedChamp = champ.copy(backpack = champ.backpack.filterIndexed { i, _ -> i != backpackIndex })
        val champs = state.champions.toMutableList().apply { this[champIndex] = updatedChamp }
        val level = state.currentLevel
        val newFloor = level.floorItems + FloorItem(item, state.partyX, state.partyY, SubTile.SW)
        val newLevels = state.levels.toMutableList().apply {
            this[state.currentLevelIndex] = level.copy(floorItems = newFloor)
        }
        return appendLog(
            state.copy(champions = champs, levels = newLevels),
            "${champ.name} drops ${item.name}."
        )
    }

    fun throwBackpackItem(state: GameState, champIndex: Int, backpackIndex: Int): GameState {
        val champ = state.champions.getOrNull(champIndex) ?: return state
        if (!champ.isAlive) return state
        val item = champ.backpack.getOrNull(backpackIndex) ?: return state
        val remaining = champ.backpack.filterIndexed { i, _ -> i != backpackIndex }
        val updatedChamp = champ
            .copy(
                backpack = remaining,
                stamina = (champ.stamina - 4).coerceAtLeast(0),
                actionCooldownTicks = 6
            )
            .awardSkillXp(HiddenSkill.THROW, 18L, state.isInCombatXpWindow(), state.cheats.boostedXp)
        val champs = state.champions.toMutableList().apply { this[champIndex] = updatedChamp }
        val throwPower = (item.attackPower + champ.strength / 5 + updatedChamp.hiddenSkillLevel(HiddenSkill.THROW) * 2 + 4).coerceAtLeast(5)
        val proj = Projectile(
            id = "throw_${state.tick}_${champIndex}",
            name = item.name,
            x = state.partyX,
            y = state.partyY,
            subTile = SubTile.NE,
            direction = state.partyFacing,
            power = throwPower,
            rangeRemaining = 4,
            fromParty = true,
            carriedItem = item
        )
        return appendLog(
            emitSound(
                state.copy(champions = champs, projectiles = state.projectiles + proj, isSleeping = false),
                SoundEvent.ATTACK
            ),
            "${champ.name} hurls ${item.name} down the corridor!"
        )
    }

    fun consumeBackpackItem(state: GameState, champIndex: Int, backpackIndex: Int): GameState {
        val champ = state.champions.getOrNull(champIndex) ?: return state
        val item = champ.backpack.getOrNull(backpackIndex) ?: return state
        if (item.category !in setOf(ItemCategory.FOOD, ItemCategory.WATER, ItemCategory.POTION)) {
            return state
        }
        val nextFood = (champ.food + item.nutrition).coerceAtMost(1024)
        val nextWater = (champ.water + item.hydration).coerceAtMost(1024)
        val nextHp = (champ.hp + item.healAmount).coerceAtMost(champ.maxHp)
        val nextStamina = (champ.stamina + item.staminaRestore).coerceAtMost(champ.maxStamina)
        val nextMana = (champ.mana + item.manaRestore).coerceAtMost(champ.maxMana)
        val curesAilments = item.healAmount >= 12 ||
            item.id.contains("cure", ignoreCase = true) ||
            item.name.contains("Purify", ignoreCase = true)
        val nextWounds = if (curesAilments) emptySet() else champ.wounds
        val nextPoison = if (curesAilments) 0 else champ.poisonTicks

        val remainingPack = champ.backpack.filterIndexed { i, _ -> i != backpackIndex }.toMutableList()
        if (item.category == ItemCategory.POTION) {
            remainingPack.add(Item("flask_empty_${state.tick}_${remainingPack.size}", "Empty Flask", ItemCategory.FLASK, 0.2f))
        }

        val updated = champ.copy(
            food = nextFood,
            water = nextWater,
            hp = nextHp,
            stamina = nextStamina,
            mana = nextMana,
            wounds = nextWounds,
            poisonTicks = nextPoison,
            backpack = remainingPack
        )
        val champs = state.champions.toMutableList().apply { this[champIndex] = updated }
        val verb = when (item.category) {
            ItemCategory.FOOD -> "eats"
            ItemCategory.WATER -> "drinks"
            else -> "quaffs"
        }
        return appendLog(
            emitSound(state.copy(champions = champs), SoundEvent.PICKUP),
            "${champ.name} $verb ${item.name}."
        )
    }

    fun recruitMirrorChampion(state: GameState, mirrorId: String, reincarnate: Boolean = false): GameState {
        if (state.champions.size >= MAX_PARTY_SIZE) {
            return appendLog(state, "Your party is already full (4 champions).")
        }
        val level = state.currentLevel
        val mirror = level.mirrors.firstOrNull { it.id == mirrorId && !it.recruited } ?: return state
        val recruit = if (reincarnate) ChampionRoster.applyReincarnation(mirror.champion) else mirror.champion
        val updatedMirrors = level.mirrors.map { if (it.id == mirrorId) it.copy(recruited = true) else it }
        val newLevels = state.levels.toMutableList().apply {
            this[state.currentLevelIndex] = level.copy(mirrors = updatedMirrors)
        }
        val modeLabel = if (reincarnate) "reincarnated" else "resurrected"
        return appendLog(
            emitSound(state.copy(champions = state.champions + recruit, levels = newLevels), SoundEvent.SPELL),
            "${recruit.name} (${recruit.title}) is $modeLabel into the party!"
        )
    }

    fun recruitRosterChampion(state: GameState, championId: String, reincarnate: Boolean = false): GameState {
        if (state.champions.size >= MAX_PARTY_SIZE) {
            return appendLog(state, "Your party is already full (4 champions).")
        }
        val base = ChampionRoster.byId(championId) ?: return state
        if (state.champions.any { it.name.equals(base.name, ignoreCase = true) }) {
            return appendLog(state, "${base.name} is already in your party.")
        }
        val recruit = if (reincarnate) ChampionRoster.applyReincarnation(base) else base
        val modeLabel = if (reincarnate) "reincarnated" else "resurrected"
        return appendLog(
            emitSound(state.copy(champions = state.champions + recruit), SoundEvent.SPELL),
            "${recruit.name} (${recruit.title}) is $modeLabel from the Hall of Champions!"
        )
    }

    fun facingMirror(state: GameState): ChampionMirror? {
        val fx = state.partyX + state.partyFacing.dx
        val fy = state.partyY + state.partyFacing.dy
        return state.currentLevel.mirrors.firstOrNull {
            !it.recruited && it.x == fx && it.y == fy && it.wallFacing == state.partyFacing.opposite()
        }
    }

    fun facingFountain(state: GameState): Boolean {
        val fx = state.partyX + state.partyFacing.dx
        val fy = state.partyY + state.partyFacing.dy
        return state.currentLevel.tileAt(fx, fy).type == TileType.FOUNTAIN
    }

    fun facingAltar(state: GameState): Boolean {
        val fx = state.partyX + state.partyFacing.dx
        val fy = state.partyY + state.partyFacing.dy
        return state.currentLevel.tileAt(fx, fy).type == TileType.ALTAR
    }

    fun facingInscription(state: GameState): String? {
        val fx = state.partyX + state.partyFacing.dx
        val fy = state.partyY + state.partyFacing.dy
        val tile = state.currentLevel.tileAt(fx, fy)
        return if (tile.type == TileType.WALL && !tile.wallInscription.isNullOrBlank()) tile.wallInscription else null
    }

    data class BestiaryEntry(
        val kind: String,
        val name: String,
        val habitat: String,
        val baseHp: Int,
        val baseAtk: Int,
        val tactic: String,
        val defeatedCount: Int,
        val discovered: Boolean
    )

    data class QuickCastSlot(
        val id: String,
        val spellName: String,
        val label: String,
        val powerRune: String,
        val sequence: List<String>,
        val manaCost: Int,
        val requiresEmptyFlask: Boolean = false
    )

    data class FeatDefinition(
        val id: String,
        val title: String,
        val description: String
    )

    data class RadarCell(
        val dx: Int,
        val dy: Int,
        val tileType: TileType?,
        val explored: Boolean,
        val hasMonster: Boolean,
        val isParty: Boolean,
        val hasPin: Boolean = false
    )

    val mapPinLabels: List<String> = listOf("Stash", "Gate", "Altar", "Danger")

    val defaultQuickCastSlots: List<QuickCastSlot> = listOf(
        QuickCastSlot(
            id = "quick_torch",
            spellName = "Arcane Torch",
            label = "Torch",
            powerRune = "SOL",
            sequence = listOf("IGN"),
            manaCost = 3
        ),
        QuickCastSlot(
            id = "quick_cinder",
            spellName = "Cinder Orb",
            label = "Cinder",
            powerRune = "SOL",
            sequence = listOf("IGN", "FLX"),
            manaCost = 7
        ),
        QuickCastSlot(
            id = "quick_ward",
            spellName = "Stone Ward",
            label = "Ward",
            powerRune = "SOL",
            sequence = listOf("TER"),
            manaCost = 4
        )
    )

    val expeditionFeatCatalog: List<FeatDefinition> = listOf(
        FeatDefinition("first_blood", "First Blood", "Slay your first dungeon monster."),
        FeatDefinition("cartographer", "Cartographer", "Set foot on every floor of the Hall of Echoes."),
        FeatDefinition("lorekeeper", "Lorekeeper", "Read every carved stone lore plaque in the dungeon."),
        FeatDefinition("monster_hunter", "Monster Hunter", "Defeat at least one of all 5 dungeon monster species."),
        FeatDefinition("wardens_bane", "Warden's Bane", "Defeat The Echo Warden and claim victory."),
        FeatDefinition("echoes_eternal", "Echoes Eternal", "Complete a New Game+ expedition."),
        FeatDefinition("iron_party", "Iron Party", "Achieve victory with every champion still standing."),
        FeatDefinition("speed_delver", "Speed Delver", "Claim victory in under 600 dungeon ticks."),
        FeatDefinition("abyss_delver", "Abyss Delver", "Descend to Floor 10 of the Echoing Abyss."),
        FeatDefinition("abyss_conqueror", "Abyss Conqueror", "Descend to Floor 20 of the Echoing Abyss.")
    )

    private fun shortSpellLabel(spellName: String): String = when (spellName) {
        "Arcane Torch" -> "Torch"
        "Cinder Orb" -> "Cinder"
        "Stone Ward" -> "Ward"
        "Venom Bolt" -> "Venom"
        "Arc Lightning" -> "Bolt"
        "Phantom Mist" -> "Mist"
        "Unseal Gate" -> "Unseal"
        "Zephyr Push" -> "Zephyr"
        "Veil of Sight" -> "Sight"
        "Freeze Time" -> "Freeze"
        "Vitality Draught" -> "Heal"
        "Stamina Tonic" -> "Vigor"
        "Aether Elixir" -> "Aether"
        "Purify Draught" -> "Purify"
        "Sanctuary Mend" -> "Mend"
        "Flame Ward" -> "Flame"
        "Vi Revival" -> "Vi Rev"
        else -> spellName.take(7)
    }

    fun resolvedQuickCastSlots(state: GameState): List<QuickCastSlot> {
        val names = state.quickCastSpells
        return (0 until 3).map { idx ->
            val fallback = defaultQuickCastSlots[idx]
            val targetName = names.getOrNull(idx) ?: fallback.spellName
            val spell = RuneMagic.spellBook.firstOrNull { it.name == targetName }
            if (spell == null) {
                fallback
            } else {
                QuickCastSlot(
                    id = "quick_slot_$idx",
                    spellName = spell.name,
                    label = shortSpellLabel(spell.name),
                    powerRune = "SOL",
                    sequence = spell.sequence,
                    manaCost = RuneMagic.manaCost("SOL", spell),
                    requiresEmptyFlask = spell.requiresEmptyFlask
                )
            }
        }
    }

    fun pinQuickCastSpell(state: GameState, slotIndex: Int, spellName: String): GameState {
        val spell = RuneMagic.spellBook.firstOrNull { it.name == spellName } ?: return state
        val idx = slotIndex.coerceIn(0, 2)
        val current = resolvedQuickCastSlots(state).map { it.spellName }.toMutableList()
        current[idx] = spell.name
        return appendLog(
            state.copy(quickCastSpells = current),
            "Pinned ${spell.name} to Quick-Cast Slot ${idx + 1}."
        )
    }

    fun evaluateFeats(records: RunRecords, state: GameState): Pair<RunRecords, List<FeatDefinition>> {
        val stats = expeditionStats(state)
        val bestiary = bestiaryEntries(state)
        val earnedIds = mutableSetOf<String>()

        if (state.monstersSlain >= 1 || records.totalMonstersSlain >= 1) earnedIds.add("first_blood")
        if (state.levels.isNotEmpty() && stats.levelsVisited >= state.levels.size) earnedIds.add("cartographer")
        if (stats.plaquesTotal > 0 && stats.plaquesDiscovered >= stats.plaquesTotal) earnedIds.add("lorekeeper")
        if (bestiary.isNotEmpty() && bestiary.all { it.defeatedCount > 0 }) earnedIds.add("monster_hunter")
        if (state.hasWon || records.totalVictories >= 1) earnedIds.add("wardens_bane")
        if ((state.hasWon && state.newGamePlusCycle >= 1) || records.highestNgPlusCycle >= 1) earnedIds.add("echoes_eternal")
        if (state.hasWon && state.champions.isNotEmpty() && state.champions.all { it.isAlive }) earnedIds.add("iron_party")
        if ((state.hasWon && state.tick < 600L) || (records.bestClearTick != null && records.bestClearTick < 600L)) earnedIds.add("speed_delver")

        val currentFloor = state.currentLevelIndex + 1
        val deepestAbyss = if (currentFloor >= 6) maxOf(records.deepestAbyssFloor, currentFloor) else records.deepestAbyssFloor
        if (deepestAbyss >= 10) earnedIds.add("abyss_delver")
        if (deepestAbyss >= 20) earnedIds.add("abyss_conqueror")

        val newlyUnlocked = expeditionFeatCatalog.filter { it.id in earnedIds && it.id !in records.unlockedFeats }
        if (newlyUnlocked.isEmpty() && deepestAbyss == records.deepestAbyssFloor) return records to emptyList()
        val updated = records.copy(
            unlockedFeats = records.unlockedFeats + newlyUnlocked.map { it.id },
            deepestAbyssFloor = deepestAbyss
        )
        return updated to newlyUnlocked
    }

    fun toggleMapPin(state: GameState, levelIndex: Int, x: Int, y: Int, label: String): GameState {
        val level = state.levels.getOrNull(levelIndex) ?: return state
        if (x !in 0 until level.width || y !in 0 until level.height) return state
        val key = "$x,$y"
        val visited = state.visitedTiles[levelIndex].orEmpty()
        val revealAll = state.cheats.revealSecrets || state.trueSightTicks > 0
        val isExplored = revealAll || key in visited || (levelIndex == state.currentLevelIndex && x == state.partyX && y == state.partyY)
        if (!isExplored) return state
        val levelPins = state.mapPins[levelIndex].orEmpty().toMutableMap()
        val removed = levelPins.containsKey(key)
        if (removed) {
            levelPins.remove(key)
        } else {
            levelPins[key] = label.ifBlank { "Pin" }
        }
        val allPins = state.mapPins.toMutableMap()
        if (levelPins.isEmpty()) allPins.remove(levelIndex) else allPins[levelIndex] = levelPins.toMap()
        val msg = if (removed) "Cleared automap pin at ($x, $y)." else "Pinned '$label' at ($x, $y)."
        return appendLog(state.copy(mapPins = allPins.toMap()), msg)
    }

    fun applyDifficulty(state: GameState, difficulty: DifficultyMode): GameState {
        if (difficulty == DifficultyMode.STANDARD) {
            return state.copy(difficulty = DifficultyMode.STANDARD)
        }
        val scaledLevels = state.levels.map { lvl ->
            lvl.copy(
                monsters = lvl.monsters.map { m ->
                    val scaledHp = (m.maxHp * difficulty.hpMultiplier).toInt().coerceAtLeast(m.maxHp + 5)
                    val scaledAtk = (m.attackDamage * difficulty.atkMultiplier).toInt().coerceAtLeast(m.attackDamage + 1)
                    m.copy(hp = scaledHp, maxHp = scaledHp, attackDamage = scaledAtk)
                }
            )
        }
        return appendLog(
            state.copy(difficulty = difficulty, levels = scaledLevels),
            "${difficulty.label} difficulty active — foes strike harder and supplies fade faster."
        )
    }

    fun radarGrid(state: GameState, radius: Int = 2): List<RadarCell> {
        val r = radius.coerceIn(1, 3)
        val level = state.currentLevel
        val visited = state.visitedTiles[level.levelIndex].orEmpty()
        val pins = state.mapPins[level.levelIndex].orEmpty()
        val liveMonsters = level.monsters.filter { it.hp > 0 }.map { it.x to it.y }.toSet()
        val cells = ArrayList<RadarCell>((2 * r + 1) * (2 * r + 1))
        for (dy in -r..r) {
            for (dx in -r..r) {
                val tx = state.partyX + dx
                val ty = state.partyY + dy
                val key = "$tx,$ty"
                val isParty = dx == 0 && dy == 0
                val explored = isParty || key in visited
                val tileType = if (explored) level.tileAt(tx, ty).type else null
                val hasMonster = explored && (tx to ty) in liveMonsters
                val hasPin = explored && key in pins
                cells.add(RadarCell(dx, dy, tileType, explored, hasMonster, isParty, hasPin))
            }
        }
        return cells
    }

    fun bestiaryEntries(state: GameState): List<BestiaryEntry> {
        val visitedFloorKinds = state.levels
            .filter { level -> state.visitedTiles[level.levelIndex].orEmpty().isNotEmpty() || level.levelIndex == state.currentLevelIndex }
            .flatMap { level -> level.monsters.map { it.kind.lowercase() } }
            .toSet()
        val ngScaleHp = 1.0 + 0.35 * state.newGamePlusCycle
        val ngScaleAtk = 1.0 + 0.20 * state.newGamePlusCycle
        val catalog = listOf(
            BestiaryEntry("crawler", "Crypt Crawler", "Hall of Echoes & Crypts", (32 * ngScaleHp).toInt(), (7 * ngScaleAtk).toInt(), "Swarms narrow corridors; keep armored vanguard in front.", 0, false),
            BestiaryEntry("sentinel", "Stone Sentinel", "Clockwork Vault & Halls", (52 * ngScaleHp).toInt(), (10 * ngScaleAtk).toInt(), "Heavy stone plating; vulnerable to Cinder Orb and heavy strikes.", 0, false),
            BestiaryEntry("wraith", "Hollow Wraith", "Whispering Crypts & Aqueduct", (44 * ngScaleHp).toInt(), (11 * ngScaleAtk).toInt(), "Strikes from range with shadow bolts; Phantom Mist and Fire cleanse it.", 0, false),
            BestiaryEntry("golem", "Iron Golem", "Clockwork Vault", (76 * ngScaleHp).toInt(), (14 * ngScaleAtk).toInt(), "Slow but crushing blows; sidestep and kite with thrown weapons.", 0, false),
            BestiaryEntry("warden", "The Echo Warden", "Echo Sanctum (Floor 5)", (140 * ngScaleHp).toInt(), (18 * ngScaleAtk).toInt(), "Enters Phase II Echo Resonance at <=50% HP with venomous volleys.", 0, false)
        )
        return catalog.map { entry ->
            val defeated = state.monstersDefeatedByKind[entry.kind] ?: 0
            entry.copy(
                defeatedCount = defeated,
                discovered = defeated > 0 || entry.kind in visitedFloorKinds
            )
        }
    }

    data class ExpeditionStats(
        val monstersSlain: Int,
        val plaquesDiscovered: Int,
        val plaquesTotal: Int,
        val levelsVisited: Int,
        val totalLevels: Int,
        val survivors: Int,
        val partySize: Int,
        val tick: Long,
        val hasWon: Boolean
    )

    fun expeditionStats(state: GameState): ExpeditionStats {
        val plaques = allLorePlaques(state)
        val visitedFloorCount = state.visitedTiles.count { it.value.isNotEmpty() }.coerceAtLeast(1)
        return ExpeditionStats(
            monstersSlain = state.monstersSlain,
            plaquesDiscovered = plaques.count { it.discovered },
            plaquesTotal = plaques.size,
            levelsVisited = visitedFloorCount.coerceAtMost(state.levels.size.coerceAtLeast(1)),
            totalLevels = state.levels.size,
            survivors = state.champions.count { it.isAlive },
            partySize = state.champions.size,
            tick = state.tick,
            hasWon = state.hasWon
        )
    }

    data class LorePlaqueEntry(
        val levelIndex: Int,
        val levelName: String,
        val x: Int,
        val y: Int,
        val text: String,
        val discovered: Boolean
    )

    fun allLorePlaques(state: GameState): List<LorePlaqueEntry> =
        state.levels.flatMap { level ->
            level.tiles.mapNotNull { tile ->
                val text = tile.wallInscription?.takeIf { tile.type == TileType.WALL && it.isNotBlank() }
                    ?: return@mapNotNull null
                val key = "${level.levelIndex}:${tile.x},${tile.y}"
                LorePlaqueEntry(
                    levelIndex = level.levelIndex,
                    levelName = level.name,
                    x = tile.x,
                    y = tile.y,
                    text = text,
                    discovered = key in state.discoveredInscriptions
                )
            }
        }

    fun hasPressurePlateAt(level: DungeonLevel, x: Int, y: Int): Boolean =
        level.actuators.any {
            it.x == x && it.y == y &&
                (it.trigger == ActuatorTrigger.PARTY_STEP || it.trigger == ActuatorTrigger.ITEM_WEIGHT)
        }

    fun isLorePlaqueAt(level: DungeonLevel, x: Int, y: Int): Boolean {
        val tile = level.tileAt(x, y)
        return tile.type == TileType.WALL && !tile.wallInscription.isNullOrBlank()
    }

    fun hasOpenPitAt(level: DungeonLevel, x: Int, y: Int): Boolean {
        val tile = level.tileAt(x, y)
        return tile.type == TileType.PIT && tile.pitOpen
    }

    fun startNewGamePlus(state: GameState, freshLevels: List<DungeonLevel>): GameState {
        val nextCycle = state.newGamePlusCycle + 1
        val hpMult = 1.0 + nextCycle * 0.35
        val atkMult = 1.0 + nextCycle * 0.20
        val scaledLevels = freshLevels.map { lvl ->
            lvl.copy(
                monsters = lvl.monsters.map { m ->
                    val scaledMaxHp = (m.maxHp * hpMult).toInt().coerceAtLeast(m.maxHp + 10)
                    val scaledAtk = (m.attackDamage * atkMult).toInt().coerceAtLeast(m.attackDamage + 2)
                    m.copy(hp = scaledMaxHp, maxHp = scaledMaxHp, attackDamage = scaledAtk, bossPhase = 1)
                }
            )
        }
        val restoredChamps = state.champions.map { c ->
            c.copy(
                hp = c.maxHp,
                stamina = c.maxStamina,
                mana = c.maxMana,
                food = 1000,
                water = 1000,
                poisonTicks = 0,
                wounds = emptySet(),
                actionCooldownTicks = 0
            )
        }
        return revealAroundParty(
            GameState(
                tick = 0L,
                currentLevelIndex = 0,
                partyX = 1,
                partyY = 1,
                partyFacing = Direction.EAST,
                champions = restoredChamps,
                activeCasterIndex = 0,
                cheats = state.cheats,
                levels = scaledLevels,
                newGamePlusCycle = nextCycle,
                quickCastSpells = state.quickCastSpells,
                difficulty = state.difficulty,
                messageLog = listOf("New Game+ Cycle $nextCycle begins! The labyrinth grows deadlier.")
            )
        )
    }

    fun promoteChampionToFront(state: GameState, champIndex: Int): GameState {
        if (champIndex !in state.champions.indices || champIndex == 0) return state
        val mutable = state.champions.toMutableList()
        val target = mutable.removeAt(champIndex)
        mutable.add(0, target)
        val nextActive = when {
            state.activeCasterIndex == champIndex -> 0
            state.activeCasterIndex < champIndex -> state.activeCasterIndex + 1
            else -> state.activeCasterIndex
        }
        return state.copy(champions = mutable, activeCasterIndex = nextActive)
    }

    fun activeBossNearParty(state: GameState): Monster? =
        state.currentLevel.monsters.firstOrNull { m ->
            m.kind == "warden" && m.hp > 0 &&
                (abs(m.x - state.partyX) + abs(m.y - state.partyY)) <= 5
        }

    fun revealAroundParty(state: GameState): GameState {
        val lvlIdx = state.currentLevelIndex
        val currentSet = state.visitedTiles[lvlIdx].orEmpty().toMutableSet()
        val px = state.partyX
        val py = state.partyY
        currentSet.add("$px,$py")
        for (dir in Direction.entries) {
            currentSet.add("${px + dir.dx},${py + dir.dy}")
        }
        return state.copy(visitedTiles = state.visitedTiles + (lvlIdx to currentSet))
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

        val movedChamps = if (state.cheats.infiniteStamina) state.champions else state.champions.map { c ->
            if (c.isAlive && c.isOverburdened()) c.copy(stamina = (c.stamina - 3).coerceAtLeast(0)) else c
        }

        var next = emitSound(state.copy(partyX = targetX, partyY = targetY, champions = movedChamps, isSleeping = false), SoundEvent.STEP)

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

        if (targetTile.type == TileType.STAIRS_DOWN) {
            val nextIdx = next.currentLevelIndex + 1
            if (nextIdx < next.levels.size) {
                val destLevel = next.levels[nextIdx]
                val landing = destLevel.tiles.firstOrNull { it.type == TileType.STAIRS_UP }
                    ?: destLevel.tiles.firstOrNull { it.isPassable() }
                if (landing != null) {
                    next = next.copy(
                        currentLevelIndex = nextIdx,
                        partyX = landing.x,
                        partyY = landing.y,
                        projectiles = emptyList()
                    )
                    next = appendLog(next, "You descend into ${destLevel.name}.")
                }
            } else if (next.currentLevelIndex >= 5 || next.hasWon) {
                val nextDepth = (nextIdx - 4).coerceAtLeast(1)
                val seed = (next.tick * 31L + nextIdx * 997L + 17L).coerceAtLeast(1L)
                val destLevel = createAbyssLevel(seed = seed, depth = nextDepth)
                val landing = destLevel.tiles.firstOrNull { it.type == TileType.STAIRS_UP }
                    ?: destLevel.tiles.firstOrNull { it.isPassable() }
                if (landing != null) {
                    next = next.copy(
                        levels = next.levels + destLevel,
                        currentLevelIndex = nextIdx,
                        partyX = landing.x,
                        partyY = landing.y,
                        hasWon = false,
                        projectiles = emptyList()
                    )
                    next = appendLog(next, "You descend deeper into ${destLevel.name}.")
                }
            } else {
                next = appendLog(next, "The stairs descending further are sealed.")
            }
        } else if (targetTile.type == TileType.STAIRS_UP) {
            val prevIdx = next.currentLevelIndex - 1
            if (prevIdx >= 0) {
                val destLevel = next.levels[prevIdx]
                val landing = destLevel.tiles.firstOrNull { it.type == TileType.STAIRS_DOWN }
                    ?: destLevel.tiles.firstOrNull { it.isPassable() }
                if (landing != null) {
                    next = next.copy(
                        currentLevelIndex = prevIdx,
                        partyX = landing.x,
                        partyY = landing.y,
                        projectiles = emptyList()
                    )
                    next = appendLog(next, "You ascend to ${destLevel.name}.")
                }
            }
        }

        if (targetTile.type == TileType.PIT && targetTile.pitOpen) {
            if (next.cheats.godMode) {
                next = appendLog(next, "God Mode shields you from the pit trap!")
            } else {
                val damaged = next.champions.map { c ->
                    if (c.isAlive) c.copy(
                        hp = (c.hp - 12).coerceAtLeast(0),
                        wounds = c.wounds + BodyPart.FEET
                    ) else c
                }
                next = emitSound(
                    next.copy(
                        champions = damaged,
                        lastDamageText = "-12 PIT",
                        lastDamageTick = next.tick,
                        lastDamageHostile = true
                    ),
                    SoundEvent.HURT
                )
            }
            val lowerIdx = next.currentLevelIndex + 1
            if (lowerIdx < next.levels.size) {
                val lowerLevel = next.levels[lowerIdx]
                val dropTile = lowerLevel.tileAt(targetX, targetY).takeIf { it.isPassable() }
                    ?: lowerLevel.tiles.firstOrNull { it.type == TileType.FLOOR }
                if (dropTile != null) {
                    next = next.copy(
                        currentLevelIndex = lowerIdx,
                        partyX = dropTile.x,
                        partyY = dropTile.y,
                        projectiles = emptyList()
                    )
                    next = appendLog(next, "The party plunges through the pit into ${lowerLevel.name}!")
                }
            } else if (!next.cheats.godMode) {
                next = appendLog(next, "The party tumbles into a pit!")
            }
        }

        return revealAroundParty(next)
    }

    fun interactAhead(state: GameState): GameState {
        val frontX = state.partyX + state.partyFacing.dx
        val frontY = state.partyY + state.partyFacing.dy
        val level = state.currentLevel

        val frontTile = level.tileAt(frontX, frontY)
        if (state.cheats.skeletonKey && frontTile.type == TileType.DOOR && frontTile.doorState != DoorState.OPEN) {
            return appendLog(emitSound(applyActuatorAction(state, ActuatorAction.OPEN_DOOR, frontX, frontY), SoundEvent.DOOR), "Skeleton Key unseals the gate.")
        }

        val mirror = facingMirror(state)
        if (mirror != null) {
            return recruitMirrorChampion(state, mirror.id, reincarnate = false)
        }

        if (facingFountain(state)) {
            val refreshed = state.champions.map { c ->
                if (c.isAlive) c.copy(
                    water = 1024,
                    hp = (c.hp + 10).coerceAtMost(c.maxHp)
                ) else c
            }
            return appendLog(
                emitVfx(emitSound(state.copy(champions = refreshed), SoundEvent.PICKUP), ImpactVfxKind.FOUNTAIN),
                "The party drinks deeply from the crystal fountain."
            )
        }

        if (facingAltar(state)) {
            val fallenNames = state.champions.filter { !it.isAlive }.map { it.name }
            val blessed = state.champions.map { c ->
                if (!c.isAlive) {
                    c.copy(
                        hp = (c.maxHp / 2).coerceAtLeast(1),
                        stamina = (c.maxStamina * 6 / 10).coerceAtLeast(1),
                        wounds = emptySet(),
                        poisonTicks = 0
                    )
                } else {
                    c.copy(
                        hp = (c.hp + 15).coerceAtMost(c.maxHp),
                        wounds = emptySet(),
                        poisonTicks = 0
                    )
                }
            }
            val msg = if (fallenNames.isNotEmpty()) {
                "The Altar of Vi flares with emerald light, reviving ${fallenNames.joinToString(", ")}!"
            } else {
                "The Altar of Vi cleanses poison and mends the party's wounds."
            }
            return appendLog(emitVfx(emitSound(state.copy(champions = blessed), SoundEvent.SPELL), ImpactVfxKind.HEAL), msg)
        }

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
            return appendLog(emitSound(triggerActuator(state, switch), SoundEvent.SWITCH), "Click! Mechanism activated.")
        }

        val inscription = facingInscription(state)
        if (inscription != null) {
            val plaqueKey = "${state.currentLevelIndex}:$frontX,$frontY"
            val nextState = state.copy(discoveredInscriptions = state.discoveredInscriptions + plaqueKey)
            return appendLog(emitSound(nextState, SoundEvent.SWITCH), "Carved Stone: \"$inscription\"")
        }

        return pickupFloorItem(state)
    }

    fun floorItemsAtParty(state: GameState): List<FloorItem> =
        state.currentLevel.floorItems.filter { it.x == state.partyX && it.y == state.partyY }

    fun pickupFloorItem(state: GameState): GameState {
        val level = state.currentLevel
        val itemIdx = level.floorItems.indexOfFirst { it.x == state.partyX && it.y == state.partyY }
        if (itemIdx < 0 || state.champions.isEmpty()) return state

        val preferredIdx = state.activeCasterIndex.coerceIn(0, state.champions.lastIndex)
        val champIdx = if (state.champions[preferredIdx].isAlive) {
            preferredIdx
        } else {
            state.champions.indexOfFirst { it.isAlive }
        }
        if (champIdx < 0) return state

        val floorItem = level.floorItems[itemIdx]
        val champ = state.champions[champIdx]
        val updatedChamp = when {
            champ.rightHand == null && floorItem.item.category == ItemCategory.WEAPON -> champ.copy(rightHand = floorItem.item)
            champ.leftHand == null && floorItem.item.category == ItemCategory.TORCH -> champ.copy(leftHand = floorItem.item)
            else -> champ.copy(backpack = champ.backpack + floorItem.item)
        }
        val newLevels = state.levels.toMutableList()
        newLevels[state.currentLevelIndex] = level.copy(
            floorItems = level.floorItems.filterIndexed { i, _ -> i != itemIdx }
        )
        val newChamps = state.champions.toMutableList().apply { this[champIdx] = updatedChamp }
        val won = state.hasWon || floorItem.item.id == "relic_echo_crown"
        val isCrown = floorItem.item.id == "relic_echo_crown"
        val pickupMsg = if (isCrown) {
            "${champ.name} claims the Crown of Echoes! The labyrinth's curse is broken!"
        } else {
            "${champ.name} picked up ${floorItem.item.name}."
        }
        return appendLog(
            emitSound(
                state.copy(levels = newLevels, champions = newChamps, hasWon = won),
                if (isCrown) SoundEvent.VICTORY else SoundEvent.PICKUP
            ),
            pickupMsg
        )
    }

    fun selectRune(state: GameState, rune: String): GameState {
        val nextRow = RuneMagic.nextRowFor(state.queuedRunes) ?: return state
        if (rune !in nextRow.runes) return state
        return state.copy(queuedRunes = state.queuedRunes + rune)
    }

    fun clearRunes(state: GameState): GameState = state.copy(queuedRunes = emptyList())

    fun queueSpellRunes(state: GameState, powerRune: String, sequence: List<String>): GameState {
        if (powerRune !in RuneRow.POWER.runes) return state
        return state.copy(queuedRunes = listOf(powerRune) + sequence)
    }

    fun queueAndCastSpell(state: GameState, powerRune: String, sequence: List<String>): GameState =
        castQueuedSpell(queueSpellRunes(state, powerRune, sequence))

    private fun hiddenSkillForSpell(spell: SpellDefinition): HiddenSkill = when (spell.effect) {
        SpellEffect.LIGHT, SpellEffect.FIREBALL, SpellEffect.FIRE_SHIELD -> HiddenSkill.FIRE
        SpellEffect.LIGHTNING_BOLT, SpellEffect.DISPEL_SHADOW, SpellEffect.TRUE_SIGHT -> HiddenSkill.AIR
        SpellEffect.OPEN_DOOR, SpellEffect.TELEKINESIS -> HiddenSkill.EARTH
        SpellEffect.POISON_BOLT, SpellEffect.FREEZE_FOES -> HiddenSkill.WATER
        SpellEffect.BREW_HEALTH_POTION, SpellEffect.BREW_CURE_POTION, SpellEffect.PARTY_HEAL, SpellEffect.REVIVE_ALLY -> HiddenSkill.HEAL
        SpellEffect.BREW_STAMINA_POTION, SpellEffect.BREW_MANA_POTION -> HiddenSkill.IDENTIFY
        SpellEffect.PARTY_SHIELD -> HiddenSkill.DEFEND
    }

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

        if (spell.requiresEmptyFlask && !caster.hasEmptyFlask()) {
            return appendLog(
                state.copy(queuedRunes = emptyList()),
                "${caster.name} needs an Empty Flask to brew ${spell.name}."
            )
        }

        var updatedCaster = caster
            .copy(mana = (caster.mana - cost).coerceAtLeast(0))
            .awardSkillXp(
                hidden = hiddenSkillForSpell(spell),
                baseXp = 60L * power,
                inCombat = state.isInCombatXpWindow(),
                boostedCheat = state.cheats.boostedXp
            )

        if (spell.requiresEmptyFlask) {
            updatedCaster = consumeOneEmptyFlask(updatedCaster)
        }

        val champs = state.champions.toMutableList().apply { this[casterIdx] = updatedCaster }
        val spellVfx = when (spell.effect) {
            SpellEffect.FIREBALL, SpellEffect.FIRE_SHIELD -> ImpactVfxKind.FIRE
            SpellEffect.LIGHT, SpellEffect.TRUE_SIGHT -> ImpactVfxKind.LIGHT
            SpellEffect.PARTY_SHIELD -> ImpactVfxKind.SHIELD
            SpellEffect.PARTY_HEAL, SpellEffect.REVIVE_ALLY,
            SpellEffect.BREW_HEALTH_POTION, SpellEffect.BREW_STAMINA_POTION,
            SpellEffect.BREW_MANA_POTION, SpellEffect.BREW_CURE_POTION -> ImpactVfxKind.HEAL
            else -> ImpactVfxKind.ARCANE
        }
        var next = emitVfx(
            emitSound(state.copy(champions = champs, queuedRunes = emptyList(), isSleeping = false), SoundEvent.SPELL),
            spellVfx
        )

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

            SpellEffect.LIGHTNING_BOLT -> {
                val proj = Projectile(
                    id = "proj_${next.tick}_${casterIdx}",
                    name = spell.name,
                    x = next.partyX,
                    y = next.partyY,
                    subTile = SubTile.NE,
                    direction = next.partyFacing,
                    power = 16 * power,
                    rangeRemaining = 8 + power,
                    fromParty = true
                )
                appendLog(next.copy(projectiles = next.projectiles + proj), "${caster.name} hurls ${spell.name}!")
            }

            SpellEffect.DISPEL_SHADOW -> {
                val proj = Projectile(
                    id = "proj_${next.tick}_${casterIdx}",
                    name = spell.name,
                    x = next.partyX,
                    y = next.partyY,
                    subTile = SubTile.NE,
                    direction = next.partyFacing,
                    power = 14 * power,
                    rangeRemaining = 5 + power,
                    fromParty = true
                )
                appendLog(next.copy(projectiles = next.projectiles + proj), "${caster.name} unleashes ${spell.name}!")
            }

            SpellEffect.OPEN_DOOR -> {
                val fx = next.partyX + next.partyFacing.dx
                val fy = next.partyY + next.partyFacing.dy
                appendLog(applyActuatorAction(next, ActuatorAction.TOGGLE_DOOR, fx, fy), "${caster.name} casts Unseal Gate.")
            }

            SpellEffect.TELEKINESIS -> {
                val fx = next.partyX + next.partyFacing.dx
                val fy = next.partyY + next.partyFacing.dy
                val pushX = fx + next.partyFacing.dx
                val pushY = fy + next.partyFacing.dy
                val level = next.currentLevel
                val mIdx = level.monsters.indexOfFirst { it.x == fx && it.y == fy && it.hp > 0 }
                if (mIdx >= 0 && level.tileAt(pushX, pushY).isPassable() && level.monsters.none { it.x == pushX && it.y == pushY }) {
                    val m = level.monsters[mIdx]
                    val updatedMonsters = level.monsters.toMutableList().apply {
                        this[mIdx] = m.copy(x = pushX, y = pushY, moveCooldownTicks = m.moveCooldownTicks + 4 * power)
                    }
                    val newLevels = next.levels.toMutableList().apply {
                        this[next.currentLevelIndex] = level.copy(monsters = updatedMonsters)
                    }
                    appendLog(next.copy(levels = newLevels), "${caster.name} shoves ${m.name} back!")
                } else {
                    appendLog(next, "${caster.name} sends a gust of force down the hall.")
                }
            }

            SpellEffect.TRUE_SIGHT -> {
                val ticks = (next.trueSightTicks + 60 * power).coerceAtMost(600)
                appendLog(next.copy(trueSightTicks = ticks), "${caster.name} casts Veil of Sight.")
            }

            SpellEffect.FREEZE_FOES -> {
                val level = next.currentLevel
                val frozen = level.monsters.map { m ->
                    val dist = abs(m.x - next.partyX) + abs(m.y - next.partyY)
                    if (dist <= 4 + power) m.copy(moveCooldownTicks = m.moveCooldownTicks + 12 * power) else m
                }
                val newLevels = next.levels.toMutableList().apply {
                    this[next.currentLevelIndex] = level.copy(monsters = frozen)
                }
                appendLog(next.copy(levels = newLevels), "${caster.name} freezes nearby foes in stasis!")
            }

            SpellEffect.BREW_HEALTH_POTION -> {
                val potion = Item(
                    id = "pot_vit_${next.tick}_${casterIdx}",
                    name = "Vitality Potion (T$power)",
                    category = ItemCategory.POTION,
                    weightKg = 0.5f,
                    healAmount = 18 * power
                )
                giveBrewedPotion(next, casterIdx, potion, "${caster.name} brews ${potion.name}.")
            }

            SpellEffect.BREW_STAMINA_POTION -> {
                val potion = Item(
                    id = "pot_stam_${next.tick}_${casterIdx}",
                    name = "Stamina Tonic (T$power)",
                    category = ItemCategory.POTION,
                    weightKg = 0.5f,
                    staminaRestore = 25 * power
                )
                giveBrewedPotion(next, casterIdx, potion, "${caster.name} brews ${potion.name}.")
            }

            SpellEffect.BREW_MANA_POTION -> {
                val potion = Item(
                    id = "pot_mana_${next.tick}_${casterIdx}",
                    name = "Aether Elixir (T$power)",
                    category = ItemCategory.POTION,
                    weightKg = 0.5f,
                    manaRestore = 20 * power
                )
                giveBrewedPotion(next, casterIdx, potion, "${caster.name} brews ${potion.name}.")
            }

            SpellEffect.BREW_CURE_POTION -> {
                val potion = Item(
                    id = "pot_cure_${next.tick}_${casterIdx}",
                    name = "Purify Draught (T$power)",
                    category = ItemCategory.POTION,
                    weightKg = 0.5f,
                    healAmount = 12 * power,
                    staminaRestore = 10 * power
                )
                giveBrewedPotion(next, casterIdx, potion, "${caster.name} brews ${potion.name}.")
            }

            SpellEffect.PARTY_SHIELD -> {
                val boosted = next.champions.map { c ->
                    if (c.isAlive) c.copy(stamina = (c.stamina + 15 * power).coerceAtMost(c.maxStamina)) else c
                }
                val shieldBonus = maxOf(next.partyShieldBonus, power * 3)
                val shieldTicks = (next.partyShieldTicks + 90 * power).coerceAtMost(600)
                appendLog(
                    next.copy(champions = boosted, partyShieldBonus = shieldBonus, partyShieldTicks = shieldTicks),
                    "${caster.name} raises Stone Ward (+$shieldBonus armor)."
                )
            }

            SpellEffect.PARTY_HEAL -> {
                val healed = next.champions.map { c ->
                    if (c.isAlive) c.copy(
                        hp = (c.hp + 14 * power).coerceAtMost(c.maxHp),
                        wounds = if (power >= 2) emptySet() else c.wounds,
                        poisonTicks = if (power >= 2) 0 else c.poisonTicks
                    ) else c
                }
                appendLog(next.copy(champions = healed), "${caster.name} invokes Sanctuary Mend.")
            }

            SpellEffect.FIRE_SHIELD -> {
                val shieldBonus = maxOf(next.partyShieldBonus, power * 2 + 2)
                val shieldTicks = (next.partyShieldTicks + 75 * power).coerceAtMost(600)
                val light = (next.magicalLightLevel + 1).coerceAtMost(6)
                appendLog(
                    next.copy(partyShieldBonus = shieldBonus, partyShieldTicks = shieldTicks, magicalLightLevel = light),
                    "${caster.name} invokes Flame Ward (+$shieldBonus armor)."
                )
            }

            SpellEffect.REVIVE_ALLY -> {
                val fallenIdx = next.champions.indexOfFirst { !it.isAlive }
                if (fallenIdx >= 0) {
                    val fallen = next.champions[fallenIdx]
                    val pct = (25 + power * 10).coerceAtMost(85)
                    val revived = fallen.copy(
                        hp = (fallen.maxHp * pct / 100).coerceAtLeast(1),
                        stamina = (fallen.maxStamina / 2).coerceAtLeast(1),
                        wounds = emptySet(),
                        poisonTicks = 0
                    )
                    val updated = next.champions.toMutableList().apply { this[fallenIdx] = revived }
                    appendLog(next.copy(champions = updated), "${caster.name} invokes Vi Revival! ${fallen.name} rises again.")
                } else {
                    val mended = next.champions.map { c ->
                        c.copy(
                            hp = (c.hp + 10 * power).coerceAtMost(c.maxHp),
                            poisonTicks = 0
                        )
                    }
                    appendLog(next.copy(champions = mended), "${caster.name} channels Vi Revival, cleansing and mending the party.")
                }
            }
        }

        return next
    }

    private fun consumeOneEmptyFlask(champ: Champion): Champion {
        val packIdx = champ.backpack.indexOfFirst { it.category == ItemCategory.FLASK }
        if (packIdx >= 0) {
            return champ.copy(backpack = champ.backpack.filterIndexed { i, _ -> i != packIdx })
        }
        if (champ.leftHand?.category == ItemCategory.FLASK) {
            return champ.copy(leftHand = null)
        }
        if (champ.rightHand?.category == ItemCategory.FLASK) {
            return champ.copy(rightHand = null)
        }
        return champ
    }

    private fun giveBrewedPotion(state: GameState, champIndex: Int, potion: Item, logMsg: String): GameState {
        val champ = state.champions.getOrNull(champIndex) ?: return state
        val updated = champ.copy(backpack = champ.backpack + potion)
        val champs = state.champions.toMutableList().apply { this[champIndex] = updated }
        return appendLog(state.copy(champions = champs), logMsg)
    }

    fun meleeAttack(state: GameState, championIndex: Int): GameState {
        val champ = state.champions.getOrNull(championIndex) ?: return state
        val defaultAction = availableActions(champ).firstOrNull() ?: CombatAction.SWING
        return performCombatAction(state, championIndex, defaultAction)
    }

    fun performCombatAction(state: GameState, championIndex: Int, action: CombatAction): GameState {
        val champ = state.champions.getOrNull(championIndex) ?: return state
        if (!champ.isAlive || (!state.cheats.rapidAttack && champ.actionCooldownTicks > 0)) return state

        val staminaCost = if (state.cheats.infiniteStamina) 0 else action.staminaCost
        val cooldown = if (state.cheats.rapidAttack) 0 else action.cooldownTicks
        val baseUpdated = champ
            .copy(
                actionCooldownTicks = cooldown,
                stamina = (champ.stamina - staminaCost).coerceAtLeast(0)
            )
            .awardSkillXp(
                hidden = action.hiddenSkill,
                baseXp = action.baseXp,
                inCombat = state.isInCombatXpWindow(),
                boostedCheat = state.cheats.boostedXp
            )
        val champs = state.champions.toMutableList().apply { this[championIndex] = baseUpdated }
        var next = state.copy(champions = champs, isSleeping = false)

        // Utility & ranged weapon actions
        when (action) {
            CombatAction.LIGHT -> {
                next = next.copy(magicalLightLevel = (next.magicalLightLevel + 2).coerceAtMost(6))
                return appendLog(emitSound(next, SoundEvent.SPELL), "${champ.name} channels Light from their gear.")
            }
            CombatAction.HEAL -> {
                val healed = next.champions.map { c ->
                    if (c.isAlive) c.copy(hp = (c.hp + 10 + baseUpdated.skillLevel(SkillClass.PRIEST) * 2).coerceAtMost(c.maxHp)) else c
                }
                return appendLog(emitSound(next.copy(champions = healed), SoundEvent.SPELL), "${champ.name} mends the party.")
            }
            CombatAction.FREEZE_LIFE -> {
                val level = next.currentLevel
                val frozen = level.monsters.map { m ->
                    if (abs(m.x - next.partyX) + abs(m.y - next.partyY) <= 4) m.copy(moveCooldownTicks = m.moveCooldownTicks + 14) else m
                }
                val newLevels = next.levels.toMutableList().apply { this[next.currentLevelIndex] = level.copy(monsters = frozen) }
                return appendLog(emitSound(next.copy(levels = newLevels), SoundEvent.SPELL), "${champ.name} halts nearby foes in stasis!")
            }
            CombatAction.WAR_CRY -> {
                val level = next.currentLevel
                val stunned = level.monsters.map { m ->
                    if (abs(m.x - next.partyX) + abs(m.y - next.partyY) <= 2) m.copy(moveCooldownTicks = m.moveCooldownTicks + 10) else m
                }
                val newLevels = next.levels.toMutableList().apply { this[next.currentLevelIndex] = level.copy(monsters = stunned) }
                return appendLog(emitSound(next.copy(levels = newLevels), SoundEvent.ATTACK), "${champ.name} unleashes a fierce War Cry!")
            }
            CombatAction.THROW, CombatAction.SHOOT -> {
                val weaponPower = champ.rightHand?.attackPower ?: 8
                val power = ((weaponPower + champ.dexterity / 5 + baseUpdated.hiddenSkillLevel(action.hiddenSkill) * 3) * action.damageMultiplier).toInt().coerceAtLeast(5)
                val proj = Projectile(
                    id = "ranged_${next.tick}_$championIndex",
                    name = "${champ.name}'s ${action.label}",
                    x = next.partyX,
                    y = next.partyY,
                    subTile = SubTile.NE,
                    direction = next.partyFacing,
                    power = power,
                    rangeRemaining = 6,
                    fromParty = true
                )
                return appendLog(emitSound(next.copy(projectiles = next.projectiles + proj), SoundEvent.ATTACK), "${champ.name} uses ${action.label}!")
            }
            CombatAction.PARRY -> {
                next = next.copy(
                    partyShieldBonus = maxOf(next.partyShieldBonus, 4 + baseUpdated.hiddenSkillLevel(HiddenSkill.PARRY)),
                    partyShieldTicks = maxOf(next.partyShieldTicks, 24)
                )
            }
            else -> Unit
        }

        val fx = next.partyX + next.partyFacing.dx
        val fy = next.partyY + next.partyFacing.dy
        val level = next.currentLevel
        val targetIdx = level.monsters.indexOfFirst { it.x == fx && it.y == fy && it.hp > 0 }
        if (targetIdx < 0) {
            val parryNote = if (action == CombatAction.PARRY) " and raises guard." else " at the air."
            return appendLog(next, "${champ.name} uses ${action.label}$parryNote")
        }

        val weaponBonus = champ.rightHand?.attackPower ?: 4
        val woundPenalty = if (BodyPart.HANDS in champ.wounds) 3 else 0
        val subLvl = baseUpdated.hiddenSkillLevel(action.hiddenSkill)
        val statFactor = if (action.hiddenSkill.parent == SkillClass.NINJA) champ.dexterity / 6 else champ.strength / 6
        val monster = level.monsters[targetIdx]

        // Hidden Luck nudge: high effectiveLuck triggers a +25% fortunate strike and decrements luck by 1
        val luckyStrike = ((next.tick + championIndex * 7L) % 100L) < baseUpdated.effectiveLuck()
        val luckMult = if (luckyStrike) 1.25f else 1.0f
        val spectralBonus = if (action == CombatAction.DISRUPT && monster.kind == "wraith") 1.5f else 1.0f
        val rawDamage = ((weaponBonus + statFactor + subLvl * 3 - woundPenalty) * action.damageMultiplier * luckMult * spectralBonus).toInt().coerceAtLeast(2)

        val luckAdjustedChamp = baseUpdated.copy(
            luck = (baseUpdated.luck + if (luckyStrike) -1 else 1).coerceIn(10, 90)
        )
        val finalChamps = next.champions.toMutableList().apply { this[championIndex] = luckAdjustedChamp }

        val (damagedMonster, triggeredPhase2) = applyDamageToMonster(monster, rawDamage)
        val updatedMonsters = level.monsters.toMutableList()
        val updatedFloorItems = level.floorItems.toMutableList()
        var lootNote = ""
        var slainInc = 0
        var updatedByKind = next.monstersDefeatedByKind
        if (damagedMonster == null) {
            updatedMonsters.removeAt(targetIdx)
            slainInc = 1
            val kindKey = monster.kind.lowercase()
            updatedByKind = updatedByKind + (kindKey to ((updatedByKind[kindKey] ?: 0) + 1))
            val dropped = lootForDefeatedMonster(monster, next.tick)
            if (dropped != null) {
                updatedFloorItems.add(FloorItem(dropped, x = monster.x, y = monster.y, subTile = monster.subTile))
                lootNote = " Drops ${dropped.name}."
            }
        } else {
            updatedMonsters[targetIdx] = damagedMonster
        }
        val newLevels = next.levels.toMutableList().apply {
            this[next.currentLevelIndex] = level.copy(monsters = updatedMonsters, floorItems = updatedFloorItems)
        }
        val critTag = if (luckyStrike) " [Lucky]" else ""
        val msg = if (damagedMonster == null) {
            "${champ.name} slays ${monster.name} with ${action.label} ($rawDamage dmg)$critTag!$lootNote"
        } else {
            "${champ.name}'s ${action.label} hits ${monster.name} for $rawDamage$critTag."
        }
        val popupText = if (luckyStrike) "-$rawDamage CRIT!" else "-$rawDamage"
        var outState = appendLog(
            emitSound(
                next.copy(
                    champions = finalChamps,
                    levels = newLevels,
                    lastDamageText = popupText,
                    lastDamageTick = next.tick,
                    lastDamageHostile = false,
                    monstersSlain = next.monstersSlain + slainInc,
                    monstersDefeatedByKind = updatedByKind
                ),
                SoundEvent.ATTACK
            ),
            msg
        )
        if (triggeredPhase2) {
            outState = appendLog(
                emitSound(outState, SoundEvent.BOSS_PHASE),
                "${monster.name} shatters its seal — Phase II: Echo Resonance!"
            )
        }
        return outState
    }

    private fun setSlot(champ: Champion, slot: EquipmentSlot, item: Item?): Champion = when (slot) {
        EquipmentSlot.HEAD -> champ.copy(headArmor = item)
        EquipmentSlot.TORSO -> champ.copy(torsoArmor = item)
        EquipmentSlot.LEGS -> champ.copy(legsArmor = item)
        EquipmentSlot.FEET -> champ.copy(feetArmor = item)
        EquipmentSlot.LEFT_HAND -> champ.copy(leftHand = item)
        EquipmentSlot.RIGHT_HAND -> champ.copy(rightHand = item)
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

    private fun pickFrontlineTargetIndex(champions: List<Champion>, seed: Long): Int {
        val frontLiving = champions.indices.filter { it < 2 && champions[it].isAlive }
        if (frontLiving.isNotEmpty()) {
            return frontLiving[(abs(seed) % frontLiving.size.toLong()).toInt()]
        }
        val backLiving = champions.indices.filter { it >= 2 && champions[it].isAlive }
        if (backLiving.isNotEmpty()) {
            return backLiving[(abs(seed) % backLiving.size.toLong()).toInt()]
        }
        return -1
    }

    private fun hasClearLineOfSight(level: DungeonLevel, x0: Int, y0: Int, x1: Int, y1: Int): Boolean {
        if (x0 != x1 && y0 != y1) return false
        val dx = (x1 - x0).coerceIn(-1, 1)
        val dy = (y1 - y0).coerceIn(-1, 1)
        var cx = x0 + dx
        var cy = y0 + dy
        while (cx != x1 || cy != y1) {
            if (!level.tileAt(cx, cy).isPassable()) return false
            cx += dx
            cy += dy
        }
        return true
    }

    private fun directionToward(x0: Int, y0: Int, x1: Int, y1: Int): Direction = when {
        abs(x1 - x0) >= abs(y1 - y0) -> if (x1 >= x0) Direction.EAST else Direction.WEST
        else -> if (y1 >= y0) Direction.SOUTH else Direction.NORTH
    }

    private fun applyDamageToMonster(monster: Monster, damage: Int): Pair<Monster?, Boolean> {
        val newHp = (monster.hp - damage).coerceAtLeast(0)
        if (newHp == 0) return null to false
        if (monster.kind == "warden" && monster.bossPhase < 2 && newHp * 2 <= monster.maxHp) {
            return monster.copy(
                hp = newHp,
                bossPhase = 2,
                attackDamage = monster.attackDamage + 5,
                baseMoveInterval = (monster.baseMoveInterval - 2).coerceAtLeast(4),
                rangedAttackCooldownTicks = 0
            ) to true
        }
        return monster.copy(hp = newHp) to false
    }

    private fun lootForDefeatedMonster(monster: Monster, tick: Long): Item? = when (monster.kind) {
        "sentinel" -> Item("food_ration_${monster.id}_$tick", "Iron Rations", ItemCategory.FOOD, 0.5f, nutrition = 240)
        "crawler" -> Item("flask_drop_${monster.id}_$tick", "Empty Flask", ItemCategory.FLASK, 0.2f)
        "wraith" -> Item("pot_aether_${monster.id}_$tick", "Aether Vial", ItemCategory.POTION, 0.4f, manaRestore = 24)
        "golem" -> Item("arm_plate_${monster.id}_$tick", "Golem Greaves", ItemCategory.ARMOR, 3.2f, defensePower = 11, preferredSlot = EquipmentSlot.LEGS)
        "warden" -> Item("pot_elixir_${monster.id}_$tick", "Warden's Elixir", ItemCategory.POTION, 0.5f, healAmount = 45, manaRestore = 30)
        else -> Item("torch_drop_${monster.id}_$tick", "Echo Torch", ItemCategory.TORCH, 1.0f, lightCharge = 60, preferredSlot = EquipmentSlot.LEFT_HAND)
    }

    private fun advanceProjectiles(state: GameState): GameState {
        if (state.projectiles.isEmpty()) return state
        val level = state.currentLevel
        val monsters = level.monsters.toMutableList()
        val floorItems = level.floorItems.toMutableList()
        var champs = state.champions
        val surviving = mutableListOf<Projectile>()
        var logState = state
        var wokeUp = false
        var slainCount = 0
        val slainByKind = logState.monstersDefeatedByKind.toMutableMap()

        for (p in state.projectiles) {
            if (p.fromParty) {
                val sameTileHitIdx = monsters.indexOfFirst { it.x == p.x && it.y == p.y && it.hp > 0 }
                if (sameTileHitIdx >= 0) {
                    val m = monsters[sameTileHitIdx]
                    val (damagedM, triggeredPhase2) = applyDamageToMonster(m, p.power)
                    p.carriedItem?.let { item ->
                        floorItems.add(FloorItem(item, x = p.x, y = p.y, subTile = m.subTile))
                    }
                    logState = logState.copy(
                        lastDamageText = "-${p.power}",
                        lastDamageTick = state.tick,
                        lastDamageHostile = false
                    )
                    if (damagedM == null) {
                        monsters.removeAt(sameTileHitIdx)
                        slainCount++
                        val k = m.kind.lowercase()
                        slainByKind[k] = (slainByKind[k] ?: 0) + 1
                        val dropped = lootForDefeatedMonster(m, state.tick)
                        val dropMsg = if (dropped != null) {
                            floorItems.add(FloorItem(dropped, x = m.x, y = m.y, subTile = m.subTile))
                            " Drops ${dropped.name}."
                        } else ""
                        logState = appendLog(logState, "${p.name} destroys ${m.name}!$dropMsg")
                    } else {
                        monsters[sameTileHitIdx] = damagedM
                        logState = appendLog(logState, "${p.name} hits ${m.name} for ${p.power}.")
                        if (triggeredPhase2) {
                            logState = appendLog(
                                emitSound(logState, SoundEvent.BOSS_PHASE),
                                "${m.name} shatters its seal — Phase II: Echo Resonance!"
                            )
                        }
                    }
                    continue
                }
            }
            val nx = p.x + p.direction.dx
            val ny = p.y + p.direction.dy
            val tile = level.tileAt(nx, ny)
            if (!tile.isPassable() || p.rangeRemaining <= 0) {
                p.carriedItem?.let { item ->
                    floorItems.add(FloorItem(item, x = p.x, y = p.y, subTile = p.subTile))
                }
                continue
            }
            if (p.fromParty) {
                val hitIdx = monsters.indexOfFirst { it.x == nx && it.y == ny && it.hp > 0 }
                if (hitIdx >= 0) {
                    val m = monsters[hitIdx]
                    val (damagedM, triggeredPhase2) = applyDamageToMonster(m, p.power)
                    p.carriedItem?.let { item ->
                        floorItems.add(FloorItem(item, x = nx, y = ny, subTile = m.subTile))
                    }
                    logState = logState.copy(
                        lastDamageText = "-${p.power}",
                        lastDamageTick = state.tick,
                        lastDamageHostile = false
                    )
                    if (damagedM == null) {
                        monsters.removeAt(hitIdx)
                        slainCount++
                        val k = m.kind.lowercase()
                        slainByKind[k] = (slainByKind[k] ?: 0) + 1
                        val dropped = lootForDefeatedMonster(m, state.tick)
                        val dropMsg = if (dropped != null) {
                            floorItems.add(FloorItem(dropped, x = m.x, y = m.y, subTile = m.subTile))
                            " Drops ${dropped.name}."
                        } else ""
                        logState = appendLog(logState, "${p.name} destroys ${m.name}!$dropMsg")
                    } else {
                        monsters[hitIdx] = damagedM
                        logState = appendLog(logState, "${p.name} hits ${m.name} for ${p.power}.")
                        if (triggeredPhase2) {
                            logState = appendLog(
                                emitSound(logState, SoundEvent.BOSS_PHASE),
                                "${m.name} shatters its seal — Phase II: Echo Resonance!"
                            )
                        }
                    }
                } else {
                    surviving.add(p.copy(x = nx, y = ny, rangeRemaining = p.rangeRemaining - 1))
                }
            } else if (nx == state.partyX && ny == state.partyY) {
                val targetIdx = pickFrontlineTargetIndex(champs, state.tick + nx + ny)
                if (targetIdx >= 0) {
                    val c = champs[targetIdx]
                    wokeUp = true
                    if (state.cheats.godMode) {
                        logState = appendLog(logState, "${p.name} strikes ${c.name}, blocked by God Mode!")
                    } else {
                        val wardBonus = if (state.partyShieldTicks > 0) state.partyShieldBonus else 0
                        val resist = (c.antiMagic / 10) + wardBonus / 2
                        val dmg = (p.power - resist).coerceAtLeast(2)
                        val nextPoison = if (p.isPoisonous) maxOf(c.poisonTicks, 60) else c.poisonTicks
                        val updatedC = c.copy(hp = (c.hp - dmg).coerceAtLeast(0), poisonTicks = nextPoison)
                        champs = champs.toMutableList().apply { this[targetIdx] = updatedC }
                        val poisonNote = if (p.isPoisonous) " (Poisoned!)" else ""
                        logState = appendLog(
                            emitSound(
                                logState.copy(
                                    lastDamageText = if (p.isPoisonous) "-$dmg PSN" else "-$dmg",
                                    lastDamageTick = state.tick,
                                    lastDamageHostile = true
                                ),
                                SoundEvent.HURT
                            ),
                            "${p.name} hits ${c.name} for $dmg!$poisonNote"
                        )
                    }
                }
            } else {
                surviving.add(p.copy(x = nx, y = ny, rangeRemaining = p.rangeRemaining - 1))
            }
        }

        val newLevels = logState.levels.toMutableList().apply {
            this[logState.currentLevelIndex] = level.copy(monsters = monsters, floorItems = floorItems)
        }
        return logState.copy(
            champions = champs,
            levels = newLevels,
            projectiles = surviving,
            monstersSlain = logState.monstersSlain + slainCount,
            monstersDefeatedByKind = slainByKind.toMap(),
            isSleeping = if (wokeUp) false else logState.isSleeping
        )
    }

    private fun advanceMonsters(state: GameState): GameState {
        val level = state.currentLevel
        if (level.monsters.isEmpty()) return state
        var champs = state.champions
        var logState = state
        var wokeUp = false
        var monsterAttacked = false
        val spawnedProjectiles = mutableListOf<Projectile>()
        val wardBonus = if (state.partyShieldTicks > 0) state.partyShieldBonus else 0
        val occupied = level.monsters.map { it.x to it.y }.toMutableSet()

        val updatedMonsters = level.monsters.map { m ->
            val nextRangedCd = (m.rangedAttackCooldownTicks - 1).coerceAtLeast(0)
            if (m.moveCooldownTicks > 0) {
                m.copy(moveCooldownTicks = m.moveCooldownTicks - 1, rangedAttackCooldownTicks = nextRangedCd)
            } else {
                val dist = abs(m.x - state.partyX) + abs(m.y - state.partyY)
                if (dist == 1) {
                    val targetIdx = pickFrontlineTargetIndex(champs, state.tick + m.x * 3L + m.y)
                    if (targetIdx >= 0) {
                        val c = champs[targetIdx]
                        wokeUp = true
                        monsterAttacked = true
                        if (state.cheats.godMode) {
                            logState = appendLog(logState, "${m.name} strikes ${c.name}, blocked by God Mode!")
                        } else {
                            val resistBonus = if (m.kind == "wraith" || m.kind == "warden") c.antiMagic / 14 else 0
                            val totalArmor = c.totalDefense() + wardBonus + resistBonus
                            val mitigated = (m.attackDamage - totalArmor / 3).coerceAtLeast(1)
                            val inflictedPoison = m.kind == "crawler" && ((state.tick + m.x + m.y) % 2L == 0L)
                            val nextPoison = if (inflictedPoison) maxOf(c.poisonTicks, 60) else c.poisonTicks
                            val woundPart = if (mitigated >= 8 && ((state.tick + targetIdx) % 3L == 0L)) {
                                BodyPart.entries[(abs(state.tick + m.x) % BodyPart.entries.size.toLong()).toInt()]
                            } else null
                            val nextWounds = if (woundPart != null) c.wounds + woundPart else c.wounds
                            val updatedC = c.copy(
                                hp = (c.hp - mitigated).coerceAtLeast(0),
                                poisonTicks = nextPoison,
                                wounds = nextWounds
                            )
                            champs = champs.toMutableList().apply { this[targetIdx] = updatedC }
                            val statusNote = buildString {
                                if (inflictedPoison) append(" [Poisoned]")
                                if (woundPart != null && woundPart !in c.wounds) append(" [Wound: ${woundPart.name}]")
                            }
                            logState = appendLog(
                                emitSound(
                                    logState.copy(
                                        lastDamageText = if (inflictedPoison) "-$mitigated PSN" else "-$mitigated",
                                        lastDamageTick = state.tick,
                                        lastDamageHostile = true
                                    ),
                                    SoundEvent.HURT
                                ),
                                "${m.name} strikes ${c.name} for $mitigated!$statusNote"
                            )
                        }
                    }
                    m.copy(
                        facing = directionToward(m.x, m.y, state.partyX, state.partyY),
                        moveCooldownTicks = m.baseMoveInterval,
                        rangedAttackCooldownTicks = nextRangedCd
                    )
                } else if (dist in 2..4 &&
                    (m.kind == "wraith" || m.kind == "warden") &&
                    nextRangedCd == 0 &&
                    hasClearLineOfSight(level, m.x, m.y, state.partyX, state.partyY)
                ) {
                    val dir = directionToward(m.x, m.y, state.partyX, state.partyY)
                    val enragedWarden = m.kind == "warden" && m.bossPhase >= 2
                    val isPoison = m.kind == "wraith" || enragedWarden
                    val boltName = when {
                        enragedWarden -> "Resonance Volley"
                        m.kind == "warden" -> "Echo Bolt"
                        else -> "Shadow Venom"
                    }
                    val boltPower = when {
                        enragedWarden -> m.attackDamage + 6
                        m.kind == "warden" -> m.attackDamage + 4
                        else -> m.attackDamage
                    }
                    val nextRangedInterval = if (enragedWarden) m.baseMoveInterval else m.baseMoveInterval * 2
                    spawnedProjectiles.add(
                        Projectile(
                            id = "eproj_${m.id}_${state.tick}",
                            name = boltName,
                            x = m.x,
                            y = m.y,
                            subTile = m.subTile,
                            direction = dir,
                            power = boltPower,
                            rangeRemaining = 5,
                            fromParty = false,
                            isPoisonous = isPoison
                        )
                    )
                    logState = appendLog(emitSound(logState, SoundEvent.SPELL), "${m.name} fires $boltName!")
                    m.copy(
                        facing = dir,
                        moveCooldownTicks = m.baseMoveInterval,
                        rangedAttackCooldownTicks = nextRangedInterval
                    )
                } else if (dist in 2..6) {
                    val dx = (state.partyX - m.x).coerceIn(-1, 1)
                    val dy = (state.partyY - m.y).coerceIn(-1, 1)
                    val candidates = mutableListOf<Pair<Int, Int>>()
                    if (abs(state.partyX - m.x) >= abs(state.partyY - m.y)) {
                        if (dx != 0) candidates.add(m.x + dx to m.y)
                        if (dy != 0) candidates.add(m.x to m.y + dy)
                    } else {
                        if (dy != 0) candidates.add(m.x to m.y + dy)
                        if (dx != 0) candidates.add(m.x + dx to m.y)
                    }
                    val chosen = candidates.firstOrNull { (cx, cy) ->
                        val t = level.tileAt(cx, cy)
                        t.isPassable() &&
                            !(cx == state.partyX && cy == state.partyY) &&
                            (cx to cy) !in occupied
                    }
                    if (chosen != null) {
                        occupied.remove(m.x to m.y)
                        occupied.add(chosen)
                        m.copy(
                            x = chosen.first,
                            y = chosen.second,
                            facing = directionToward(m.x, m.y, chosen.first, chosen.second),
                            moveCooldownTicks = m.baseMoveInterval,
                            rangedAttackCooldownTicks = nextRangedCd
                        )
                    } else {
                        m.copy(moveCooldownTicks = m.baseMoveInterval, rangedAttackCooldownTicks = nextRangedCd)
                    }
                } else {
                    m.copy(moveCooldownTicks = m.baseMoveInterval, rangedAttackCooldownTicks = nextRangedCd)
                }
            }
        }

        val newLevels = logState.levels.toMutableList().apply {
            this[logState.currentLevelIndex] = level.copy(monsters = updatedMonsters)
        }
        return logState.copy(
            champions = champs,
            levels = newLevels,
            projectiles = logState.projectiles + spawnedProjectiles,
            lastMonsterAttackTick = if (monsterAttacked) state.tick else logState.lastMonsterAttackTick,
            isSleeping = if (wokeUp) false else logState.isSleeping
        )
    }

    private fun advanceChampions(state: GameState, tick: Long): GameState {
        val decayPeriod = state.difficulty.survivalDecayTicks.coerceAtLeast(30L)
        val decaySurvival = !state.cheats.noSurvivalDecay && tick % decayPeriod == 0L
        val starvationTick = !state.cheats.noSurvivalDecay && tick > 0L && tick % 180L == 0L
        val burnTorch = !state.cheats.fullBright && tick > 0L && tick % 90L == 0L
        val regenMana = tick % 18L == 0L
        val decayLight = !state.cheats.fullBright && tick % 120L == 0L && state.magicalLightLevel > 0

        val updatedChamps = state.champions.map { c ->
            if (!c.isAlive) c else {
                val cd = if (state.cheats.rapidAttack) 0 else (c.actionCooldownTicks - 1).coerceAtLeast(0)
                val nextFood = if (decaySurvival) (c.food - 1).coerceAtLeast(0) else c.food
                val nextWater = if (decaySurvival) (c.water - 1).coerceAtLeast(0) else c.water
                val starving = nextFood == 0 || nextWater == 0
                val nextMana = if (state.cheats.infiniteMana) c.maxMana
                    else if (regenMana) (c.mana + if (state.isSleeping) 4 else 1).coerceAtMost(c.maxMana) else c.mana
                val baseStam = if (state.cheats.infiniteStamina) c.maxStamina
                    else if (regenMana) (c.stamina + if (state.isSleeping) 8 else 2).coerceAtMost(c.maxStamina) else c.stamina
                val nextStam = if (starving && starvationTick && !state.cheats.infiniteStamina) {
                    (baseStam - 2).coerceAtLeast(0)
                } else baseStam
                val baseHp = if (regenMana && state.isSleeping && !starving) (c.hp + 3).coerceAtMost(c.maxHp) else c.hp
                val starveHp = if (starving && starvationTick && nextStam == 0 && !state.cheats.godMode) {
                    (baseHp - 1).coerceAtLeast(0)
                } else baseHp
                val poisonDmg = if (c.poisonTicks > 0 && tick > 0L && tick % 30L == 0L && !state.cheats.godMode) 2 else 0
                val nextHp = (starveHp - poisonDmg).coerceAtLeast(0)
                val nextPoison = (c.poisonTicks - 1).coerceAtLeast(0)
                val nextLeft = if (burnTorch && c.leftHand?.category == ItemCategory.TORCH && c.leftHand.lightCharge > 0) {
                    c.leftHand.copy(lightCharge = (c.leftHand.lightCharge - 1).coerceAtLeast(0))
                } else c.leftHand
                val nextRight = if (burnTorch && c.rightHand?.category == ItemCategory.TORCH && c.rightHand.lightCharge > 0) {
                    c.rightHand.copy(lightCharge = (c.rightHand.lightCharge - 1).coerceAtLeast(0))
                } else c.rightHand
                c.copy(
                    actionCooldownTicks = cd,
                    food = nextFood,
                    water = nextWater,
                    mana = nextMana,
                    stamina = nextStam,
                    hp = nextHp,
                    poisonTicks = nextPoison,
                    leftHand = nextLeft,
                    rightHand = nextRight
                )
            }
        }
        val nextShieldTicks = (state.partyShieldTicks - 1).coerceAtLeast(0)
        val nextShieldBonus = if (nextShieldTicks == 0) 0 else state.partyShieldBonus
        val nextTrueSight = (state.trueSightTicks - 1).coerceAtLeast(0)

        return state.copy(
            champions = updatedChamps,
            magicalLightLevel = if (decayLight) state.magicalLightLevel - 1 else state.magicalLightLevel,
            partyShieldTicks = nextShieldTicks,
            partyShieldBonus = nextShieldBonus,
            trueSightTicks = nextTrueSight
        )
    }

    private fun emitSound(state: GameState, event: SoundEvent): GameState =
        state.copy(lastSoundEvent = event, soundSeq = state.soundSeq + 1L)

    private fun emitVfx(state: GameState, kind: ImpactVfxKind): GameState =
        state.copy(lastVfxKind = kind, lastVfxTick = state.tick)

    private fun difficultyRank(label: String): Int = when (label.lowercase()) {
        "ironman" -> 3
        "veteran" -> 2
        "standard" -> 1
        else -> 0
    }

    fun recordVictory(records: RunRecords, state: GameState): RunRecords {
        val nextBest = records.bestClearTick?.let { minOf(it, state.tick) } ?: state.tick
        val bestDiff = if (difficultyRank(state.difficulty.label) >= difficultyRank(records.highestDifficultyCleared)) {
            state.difficulty.label
        } else {
            records.highestDifficultyCleared
        }
        val currentFloor = state.currentLevelIndex + 1
        val updated = records.copy(
            totalVictories = records.totalVictories + 1,
            highestNgPlusCycle = maxOf(records.highestNgPlusCycle, state.newGamePlusCycle),
            bestClearTick = nextBest,
            totalMonstersSlain = records.totalMonstersSlain + state.monstersSlain,
            highestDifficultyCleared = bestDiff,
            deepestAbyssFloor = if (currentFloor >= 6) maxOf(records.deepestAbyssFloor, currentFloor) else records.deepestAbyssFloor
        )
        return evaluateFeats(updated, state).first
    }

    private fun appendLog(state: GameState, message: String): GameState =
        state.copy(messageLog = (state.messageLog + message).takeLast(6))

    fun elementalMultiplier(monsterKind: String, element: DamageElement): Double =
        when (monsterKind.lowercase()) {
            "crawler" -> when (element) {
                DamageElement.FIRE -> 1.35
                DamageElement.POISON -> 0.65
                else -> 1.0
            }
            "sentinel" -> when (element) {
                DamageElement.ARCANE -> 1.25
                DamageElement.PHYSICAL -> 0.85
                else -> 1.0
            }
            "wraith" -> when (element) {
                DamageElement.ARCANE, DamageElement.FIRE -> 1.35
                DamageElement.PHYSICAL -> 0.70
                else -> 1.0
            }
            "golem" -> when (element) {
                DamageElement.FROST, DamageElement.ARCANE -> 1.30
                DamageElement.PHYSICAL, DamageElement.POISON -> 0.70
                else -> 1.0
            }
            "warden" -> when (element) {
                DamageElement.ARCANE -> 1.25
                DamageElement.POISON -> 0.65
                else -> 1.0
            }
            else -> 1.0
        }

    fun elementalProfileText(monsterKind: String): String = when (monsterKind.lowercase()) {
        "crawler" -> "Weak: Fire (+35%) · Resists: Poison"
        "sentinel" -> "Weak: Arcane (+25%) · Resists: Physical"
        "wraith" -> "Weak: Arcane, Fire (+35%) · Resists: Physical"
        "golem" -> "Weak: Frost, Arcane (+30%) · Resists: Physical, Poison"
        "warden" -> "Weak: Arcane (+25%) · Resists: Poison"
        else -> "Balanced resistances"
    }

    fun biomeSetBonus(champion: Champion): Pair<Int, Int> {
        val equippedNames = listOfNotNull(
            champion.rightHand?.name,
            champion.leftHand?.name,
            champion.torsoArmor?.name,
            champion.headArmor?.name,
            champion.legsArmor?.name,
            champion.feetArmor?.name
        ).map { it.lowercase() }
        val themes = listOf(
            listOf("ashlar", "echo"),
            listOf("crypt"),
            listOf("tide", "aqueduct"),
            listOf("clockwork", "brass"),
            listOf("sanctum", "obsidian")
        )
        val hasSet = themes.any { keys ->
            equippedNames.count { name -> keys.any { k -> name.contains(k) } } >= 2
        }
        return if (hasSet) 2 to 2 else 0 to 0
    }

    fun enforceIronmanPermadeath(state: GameState): GameState {
        if (state.difficulty != DifficultyMode.IRONMAN || state.ironmanDefeated) return state
        if (state.champions.isNotEmpty() && state.champions.none { it.isAlive }) {
            return appendLog(
                state.copy(ironmanDefeated = true),
                "IRONMAN FALLEN: All champions perished — save slot sealed."
            )
        }
        return state
    }

    fun quickHealParty(state: GameState): GameState {
        val injuredIdx = state.champions.withIndex()
            .filter { it.value.isAlive && it.value.hp < it.value.maxHp }
            .minByOrNull { it.value.hp.toFloat() / it.value.maxHp.coerceAtLeast(1) }
            ?.index ?: return appendLog(state, "All living champions are already at full health.")

        // 1. Try consuming a healing potion/flask from any living champion's backpack
        for ((holderIdx, holder) in state.champions.withIndex()) {
            if (!holder.isAlive) continue
            val potIdx = holder.backpack.indexOfFirst {
                (it.category == ItemCategory.POTION || it.category == ItemCategory.FLASK) && it.healAmount > 0
            }
            if (potIdx >= 0) {
                val potion = holder.backpack[potIdx]
                val updatedChamps = state.champions.mapIndexed { idx, c ->
                    var nextC = c
                    if (idx == holderIdx) {
                        nextC = nextC.copy(backpack = nextC.backpack.filterIndexed { bi, _ -> bi != potIdx })
                    }
                    if (idx == injuredIdx) {
                        nextC = nextC.copy(hp = (nextC.hp + potion.healAmount).coerceAtMost(nextC.maxHp))
                    }
                    nextC
                }
                return emitSound(
                    appendLog(
                        state.copy(
                            champions = updatedChamps,
                            lastVfxKind = ImpactVfxKind.HEAL,
                            lastVfxTick = state.tick
                        ),
                        "Quick-Heal: ${holder.name} used ${potion.name} on ${state.champions[injuredIdx].name} (+${potion.healAmount} HP)."
                    ),
                    SoundEvent.SPELL
                )
            }
        }

        // 2. Otherwise cast a basic Vi heal from any living caster with >= 8 mana
        val casterIdx = state.champions.indexOfFirst { it.isAlive && it.mana >= 8 }
        if (casterIdx >= 0) {
            val healAmt = 18
            val updatedChamps = state.champions.mapIndexed { idx, c ->
                var nextC = c
                if (idx == casterIdx && !state.cheats.infiniteMana) {
                    nextC = nextC.copy(mana = (nextC.mana - 8).coerceAtLeast(0))
                }
                if (idx == injuredIdx) {
                    nextC = nextC.copy(hp = (nextC.hp + healAmt).coerceAtMost(nextC.maxHp))
                }
                nextC
            }
            return emitSound(
                appendLog(
                    state.copy(
                        champions = updatedChamps,
                        lastVfxKind = ImpactVfxKind.HEAL,
                        lastVfxTick = state.tick
                    ),
                    "Quick-Heal: ${state.champions[casterIdx].name} channeled Vi on ${state.champions[injuredIdx].name} (+$healAmt HP)."
                ),
                SoundEvent.SPELL
            )
        }
        return appendLog(state, "Quick-Heal unavailable: no healing flasks or Mana (>= 8) left.")
    }

    fun createAbyssLevel(seed: Long, depth: Int): DungeonLevel {
        val safeDepth = depth.coerceAtLeast(1)
        val rng = kotlin.random.Random(seed xor (safeDepth.toLong() * 0x9E3779B9L))
        val w = 12
        val h = 10
        val grid = Array(h) { y -> Array(w) { x -> DungeonTile(x, y, TileType.WALL) } }
        // Carve guaranteed connected main winding corridor + side chambers
        val path = mutableListOf<Pair<Int, Int>>()
        var cx = 1
        var cy = 1
        grid[cy][cx] = DungeonTile(cx, cy, TileType.STAIRS_UP)
        path.add(cx to cy)
        while (cx < w - 2 || cy < h - 2) {
            val moveRight = when {
                cx >= w - 2 -> false
                cy >= h - 2 -> true
                else -> rng.nextBoolean()
            }
            if (moveRight) cx++ else cy++
            grid[cy][cx] = DungeonTile(cx, cy, TileType.FLOOR)
            path.add(cx to cy)
        }
        grid[h - 2][w - 2] = DungeonTile(w - 2, h - 2, TileType.STAIRS_DOWN)
        // Carve 2 side alcoves off the main corridor
        var relicSpot: Pair<Int, Int>? = null
        for (k in 0 until 2) {
            val anchor = path[rng.nextInt(1, (path.size - 1).coerceAtLeast(2))]
            for ((dx, dy) in listOf(0 to -1, 0 to 1, -1 to 0, 1 to 0)) {
                val nx = anchor.first + dx
                val ny = anchor.second + dy
                if (nx in 1 until (w - 1) && ny in 1 until (h - 1) && grid[ny][nx].type == TileType.WALL) {
                    grid[ny][nx] = DungeonTile(nx, ny, if (k == 0) TileType.FOUNTAIN else TileType.FLOOR)
                    if (k == 1) relicSpot = nx to ny
                    break
                }
            }
        }
        val kinds = listOf("crawler", "sentinel", "wraith", "golem")
        val monsters = (0 until 3).mapNotNull { idx ->
            val spot = path.getOrNull(((idx + 1) * path.size) / 4) ?: return@mapNotNull null
            val kind = kinds[(safeDepth + idx) % kinds.size]
            val hp = 48 + safeDepth * 14 + idx * 6
            val atk = 10 + safeDepth * 3
            Monster(
                id = "abyss_${safeDepth}_m$idx",
                kind = kind,
                name = "Abyssal ${kind.replaceFirstChar { it.uppercase() }}",
                x = spot.first,
                y = spot.second,
                hp = hp,
                maxHp = hp,
                attackDamage = atk,
                baseMoveInterval = (8 - (safeDepth / 3)).coerceAtLeast(4)
            )
        }.toMutableList()

        val floorItems = mutableListOf<FloorItem>()
        if (safeDepth % 5 == 0) {
            val bossSpot = path.getOrNull((path.size - 2).coerceAtLeast(1)) ?: (w - 3 to h - 2)
            val bossHp = 120 + safeDepth * 22
            val bossAtk = 18 + safeDepth * 4
            monsters.add(
                Monster(
                    id = "abyss_${safeDepth}_warden",
                    kind = "warden",
                    name = "Abyss Warden (Depth $safeDepth)",
                    x = bossSpot.first,
                    y = bossSpot.second,
                    hp = bossHp,
                    maxHp = bossHp,
                    attackDamage = bossAtk,
                    baseMoveInterval = 4
                )
            )
            val tier = (safeDepth / 5).coerceIn(1, 3)
            val dropPos = relicSpot ?: bossSpot
            val relic = if (tier % 2 == 1) {
                Item(
                    id = "abyss_runeblade_$safeDepth",
                    name = "Abyssal Runeblade +$tier",
                    category = ItemCategory.WEAPON,
                    weightKg = 2.6f,
                    attackPower = 18 + tier * 3,
                    preferredSlot = EquipmentSlot.RIGHT_HAND,
                    upgradeLevel = tier
                )
            } else {
                Item(
                    id = "abyss_aegis_$safeDepth",
                    name = "Abyssal Plate +$tier",
                    category = ItemCategory.ARMOR,
                    weightKg = 5.5f,
                    defensePower = 10 + tier * 2,
                    preferredSlot = EquipmentSlot.TORSO,
                    upgradeLevel = tier
                )
            }
            floorItems.add(FloorItem(item = relic, x = dropPos.first, y = dropPos.second))
        }

        return DungeonLevel(
            levelIndex = 4 + safeDepth,
            name = "Echoing Abyss — Depth $safeDepth",
            width = w,
            height = h,
            tiles = grid.flatMap { it.toList() },
            monsters = monsters,
            floorItems = floorItems
        )
    }

    fun canForgeUpgrade(champion: Champion, slot: EquipmentSlot): Boolean {
        val equipped = champion.equippedItem(slot) ?: return false
        if (equipped.category != ItemCategory.WEAPON && equipped.category != ItemCategory.ARMOR) return false
        if (equipped.upgradeLevel >= 3) return false
        return champion.backpack.any { it.category == ItemCategory.WEAPON || it.category == ItemCategory.ARMOR }
    }

    fun forgeUpgradeEquipped(state: GameState, champIndex: Int, slot: EquipmentSlot): GameState {
        val champ = state.champions.getOrNull(champIndex) ?: return state
        val equipped = champ.equippedItem(slot) ?: return state
        if (equipped.category != ItemCategory.WEAPON && equipped.category != ItemCategory.ARMOR) {
            return appendLog(state, "Only weapons and armor can be forged.")
        }
        if (equipped.upgradeLevel >= 3) {
            return appendLog(state, "${equipped.name} is already at maximum forge rank (+3).")
        }
        val matIdx = champ.backpack.indexOfFirst { it.category == ItemCategory.WEAPON || it.category == ItemCategory.ARMOR }
        if (matIdx < 0) {
            return appendLog(state, "${champ.name} needs a spare weapon or armor piece in the backpack to forge.")
        }
        val material = champ.backpack[matIdx]
        val nextRank = equipped.upgradeLevel + 1
        val baseName = equipped.name.replace(Regex("""\s+\+\d+$"""), "")
        val upgraded = equipped.copy(
            name = "$baseName +$nextRank",
            attackPower = if (equipped.category == ItemCategory.WEAPON) equipped.attackPower + 2 else equipped.attackPower,
            defensePower = if (equipped.category == ItemCategory.ARMOR) equipped.defensePower + 2 else equipped.defensePower,
            upgradeLevel = nextRank
        )
        val nextBackpack = champ.backpack.toMutableList().apply { removeAt(matIdx) }
        val updatedChamp = when (slot) {
            EquipmentSlot.HEAD -> champ.copy(headArmor = upgraded, backpack = nextBackpack)
            EquipmentSlot.TORSO -> champ.copy(torsoArmor = upgraded, backpack = nextBackpack)
            EquipmentSlot.LEGS -> champ.copy(legsArmor = upgraded, backpack = nextBackpack)
            EquipmentSlot.FEET -> champ.copy(feetArmor = upgraded, backpack = nextBackpack)
            EquipmentSlot.LEFT_HAND -> champ.copy(leftHand = upgraded, backpack = nextBackpack)
            EquipmentSlot.RIGHT_HAND -> champ.copy(rightHand = upgraded, backpack = nextBackpack)
        }
        val nextChamps = state.champions.toMutableList()
        nextChamps[champIndex] = updatedChamp
        return appendLog(
            state.copy(
                champions = nextChamps,
                lastSoundEvent = SoundEvent.SPELL,
                soundSeq = state.soundSeq + 1
            ),
            "${champ.name} forged ${upgraded.name} by fusing ${material.name}!"
        )
    }
}
