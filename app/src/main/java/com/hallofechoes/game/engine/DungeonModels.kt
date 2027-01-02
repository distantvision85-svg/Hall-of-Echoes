package com.hallofechoes.game.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
enum class Direction(val dx: Int, val dy: Int) {
    NORTH(0, -1),
    EAST(1, 0),
    SOUTH(0, 1),
    WEST(-1, 0);

    fun turnLeft(): Direction = when (this) {
        NORTH -> WEST
        WEST -> SOUTH
        SOUTH -> EAST
        EAST -> NORTH
    }

    fun turnRight(): Direction = when (this) {
        NORTH -> EAST
        EAST -> SOUTH
        SOUTH -> WEST
        WEST -> NORTH
    }

    fun opposite(): Direction = turnLeft().turnLeft()
}

@Serializable
enum class SubTile { NW, NE, SE, SW }

@Serializable
enum class TileType {
    WALL,
    FLOOR,
    DOOR,
    PIT,
    STAIRS_UP,
    STAIRS_DOWN,
    TELEPORTER,
    ILLUSORY_WALL,
    MIRROR,
    FOUNTAIN,
    ALTAR
}

@Serializable
enum class SoundEvent { STEP, DOOR, SWITCH, ATTACK, SPELL, HURT, PICKUP, BOSS_PHASE, VICTORY }

@Serializable
enum class DoorState { CLOSED, OPENING, OPEN, CLOSING }

@Serializable
enum class ActuatorTrigger {
    PARTY_STEP,
    ITEM_WEIGHT,
    WALL_SWITCH,
    KEYHOLE
}

@Serializable
enum class ActuatorAction {
    TOGGLE_DOOR,
    OPEN_DOOR,
    CLOSE_DOOR,
    TOGGLE_PIT,
    TELEPORT_PARTY
}

@Serializable
data class Actuator(
    val id: String,
    val x: Int,
    val y: Int,
    val wallFacing: Direction? = null,
    val trigger: ActuatorTrigger,
    val action: ActuatorAction,
    val targetX: Int,
    val targetY: Int,
    val requiredItemId: String? = null,
    val delayTicks: Int = 0
)

@Serializable
data class DungeonTile(
    val x: Int,
    val y: Int,
    val type: TileType = TileType.WALL,
    val doorState: DoorState = DoorState.CLOSED,
    val doorProgress: Int = 0,
    val pitOpen: Boolean = true,
    val illusoryVisible: Boolean = true,
    val teleportDestX: Int? = null,
    val teleportDestY: Int? = null,
    val teleportDestLevel: Int? = null,
    val hasTorchSconce: Boolean = false,
    val wallInscription: String? = null
) {
    fun isPassable(): Boolean = when (type) {
        TileType.WALL, TileType.MIRROR, TileType.FOUNTAIN, TileType.ALTAR -> false
        TileType.FLOOR, TileType.STAIRS_UP, TileType.STAIRS_DOWN, TileType.TELEPORTER, TileType.ILLUSORY_WALL -> true
        TileType.PIT -> true
        TileType.DOOR -> doorState == DoorState.OPEN || doorProgress >= 3
    }
}

@Serializable
enum class SkillClass { FIGHTER, NINJA, PRIEST, WIZARD }

@Serializable
enum class HiddenSkill(val parent: SkillClass) {
    // Fighter (04-07)
    SWING(SkillClass.FIGHTER),
    THRUST(SkillClass.FIGHTER),
    CLUB(SkillClass.FIGHTER),
    PARRY(SkillClass.FIGHTER),
    // Ninja (08-11)
    STEAL(SkillClass.NINJA),
    FIGHT(SkillClass.NINJA),
    THROW(SkillClass.NINJA),
    SHOOT(SkillClass.NINJA),
    // Priest (12-15)
    IDENTIFY(SkillClass.PRIEST),
    HEAL(SkillClass.PRIEST),
    INFLUENCE(SkillClass.PRIEST),
    DEFEND(SkillClass.PRIEST),
    // Wizard (16-19)
    FIRE(SkillClass.WIZARD),
    AIR(SkillClass.WIZARD),
    EARTH(SkillClass.WIZARD),
    WATER(SkillClass.WIZARD)
}

@Serializable
enum class CombatAction(
    val label: String,
    val hiddenSkill: HiddenSkill,
    val damageMultiplier: Float,
    val staminaCost: Int,
    val cooldownTicks: Int,
    val baseXp: Long
) {
    SWING("Swing", HiddenSkill.SWING, 1.0f, 7, 6, 42L),
    THRUST("Thrust", HiddenSkill.THRUST, 1.18f, 9, 7, 48L),
    CHOP("Chop", HiddenSkill.CLUB, 1.32f, 11, 8, 52L),
    PARRY("Parry", HiddenSkill.PARRY, 0.45f, 4, 5, 36L),
    PUNCH("Punch", HiddenSkill.FIGHT, 0.75f, 5, 4, 34L),
    KICK("Kick", HiddenSkill.FIGHT, 1.05f, 8, 6, 44L),
    WAR_CRY("War Cry", HiddenSkill.INFLUENCE, 0.0f, 4, 7, 38L),
    STAB("Stab", HiddenSkill.THRUST, 1.12f, 6, 5, 44L),
    THROW("Throw", HiddenSkill.THROW, 0.95f, 7, 6, 46L),
    SHOOT("Shoot", HiddenSkill.SHOOT, 1.15f, 8, 7, 50L),
    DISRUPT("Disrupt", HiddenSkill.AIR, 1.25f, 8, 7, 54L),
    HEAL("Mend", HiddenSkill.HEAL, 0.0f, 6, 8, 45L),
    LIGHT("Light", HiddenSkill.FIRE, 0.0f, 4, 6, 36L),
    FREEZE_LIFE("Stasis", HiddenSkill.WATER, 0.0f, 8, 9, 50L)
}

@Serializable
enum class BodyPart { HEAD, TORSO, HANDS, LEGS, FEET }

@Serializable
enum class EquipmentSlot { HEAD, TORSO, LEGS, FEET, LEFT_HAND, RIGHT_HAND }

@Serializable
enum class ItemCategory { WEAPON, ARMOR, POTION, FOOD, WATER, TORCH, KEY, FLASK, MISC }

@Serializable
data class Item(
    val id: String,
    val name: String,
    val category: ItemCategory,
    val weightKg: Float,
    val attackPower: Int = 0,
    val defensePower: Int = 0,
    val nutrition: Int = 0,
    val hydration: Int = 0,
    val lightCharge: Int = 0,
    val healAmount: Int = 0,
    val staminaRestore: Int = 0,
    val manaRestore: Int = 0,
    val luckBonus: Int = 0,
    val preferredSlot: EquipmentSlot? = null,
    val upgradeLevel: Int = 0
)

@Serializable
data class FloorItem(
    val item: Item,
    val x: Int,
    val y: Int,
    val subTile: SubTile = SubTile.NW
)

@Serializable
data class ChampionMirror(
    val id: String,
    val x: Int,
    val y: Int,
    val wallFacing: Direction,
    val champion: Champion,
    val recruited: Boolean = false
)

@Serializable
data class Champion(
    val id: String,
    val name: String,
    val title: String,
    val hp: Int,
    val maxHp: Int,
    val stamina: Int,
    val maxStamina: Int,
    val mana: Int,
    val maxMana: Int,
    val food: Int = 1000,
    val water: Int = 1000,
    val strength: Int = 45,
    val dexterity: Int = 45,
    val wisdom: Int = 40,
    val vitality: Int = 45,
    val antiMagic: Int = 40,
    val antiFire: Int = 40,
    val luck: Int = 40,
    val reincarnated: Boolean = false,
    val skillXp: Map<SkillClass, Long> = mapOf(
        SkillClass.FIGHTER to 0L,
        SkillClass.NINJA to 0L,
        SkillClass.PRIEST to 0L,
        SkillClass.WIZARD to 0L
    ),
    val hiddenSkillXp: Map<HiddenSkill, Long> = emptyMap(),
    val wounds: Set<BodyPart> = emptySet(),
    val poisonTicks: Int = 0,
    val headArmor: Item? = null,
    val torsoArmor: Item? = null,
    val legsArmor: Item? = null,
    val feetArmor: Item? = null,
    val leftHand: Item? = null,
    val rightHand: Item? = null,
    val backpack: List<Item> = emptyList(),
    val actionCooldownTicks: Int = 0
) {
    val isAlive: Boolean get() = hp > 0

    fun skillLevel(skill: SkillClass): Int = xpToLevel(skillXp[skill] ?: 0L)

    fun hiddenSkillLevel(hidden: HiddenSkill): Int {
        val hXp = hiddenSkillXp[hidden] ?: 0L
        val pXp = skillXp[hidden.parent] ?: 0L
        return xpToLevel((hXp + pXp) / 2L)
    }

    fun skillRankLabel(level: Int): String = when (level.coerceIn(0, 15)) {
        0 -> "None"
        1 -> "Neophyte"
        2 -> "Novice"
        3 -> "Apprentice"
        4 -> "Journeyman"
        5 -> "Craftsman"
        6 -> "Artisan"
        7 -> "Adept"
        8 -> "Expert"
        9 -> "Lo Master"
        10 -> "Um Master"
        11 -> "On Master"
        12 -> "Ee Master"
        13 -> "Pal Master"
        14 -> "Mon Master"
        else -> "Archmaster"
    }

    fun equippedItem(slot: EquipmentSlot): Item? = when (slot) {
        EquipmentSlot.HEAD -> headArmor
        EquipmentSlot.TORSO -> torsoArmor
        EquipmentSlot.LEGS -> legsArmor
        EquipmentSlot.FEET -> feetArmor
        EquipmentSlot.LEFT_HAND -> leftHand
        EquipmentSlot.RIGHT_HAND -> rightHand
    }

    fun hasEmptyFlask(): Boolean =
        leftHand?.category == ItemCategory.FLASK ||
            rightHand?.category == ItemCategory.FLASK ||
            backpack.any { it.category == ItemCategory.FLASK }

    fun totalDefense(): Int =
        listOfNotNull(headArmor, torsoArmor, legsArmor, feetArmor, leftHand, rightHand)
            .sumOf { it.defensePower }

    fun effectiveLuck(): Int {
        val itemLuck = (listOfNotNull(headArmor, torsoArmor, legsArmor, feetArmor, leftHand, rightHand) + backpack)
            .sumOf { it.luckBonus }
        return (luck + itemLuck).coerceIn(5, 99)
    }

    fun baseMaxCarryKg(): Float = (strength * 0.85f).coerceAtLeast(25f)

    /** Authentic DM stamina-linked load: below 50% stamina, carry limit drops proportionally. */
    fun maxCarryKg(): Float {
        val base = baseMaxCarryKg()
        val halfStam = (maxStamina / 2f).coerceAtLeast(1f)
        return if (stamina >= halfStam) {
            base
        } else {
            val halfBase = base * 0.5f
            halfBase + halfBase * (stamina.coerceAtLeast(0) / halfStam)
        }
    }

    fun totalLoadKg(): Float {
        val worn = listOfNotNull(headArmor, torsoArmor, legsArmor, feetArmor, leftHand, rightHand)
            .sumOf { it.weightKg.toDouble() }
        val pack = backpack.sumOf { it.weightKg.toDouble() }
        return (worn + pack).toFloat()
    }

    fun isOverburdened(): Boolean = totalLoadKg() > maxCarryKg()

    fun awardSkillXp(hidden: HiddenSkill, baseXp: Long, inCombat: Boolean, boostedCheat: Boolean): Champion {
        val mult = (if (inCombat) 2L else 1L) * (if (boostedCheat) 5L else 1L)
        val delta = (baseXp * mult).coerceAtLeast(1L)
        val parent = hidden.parent
        val oldParentLvl = skillLevel(parent)
        val newHiddenXp = (hiddenSkillXp[hidden] ?: 0L) + delta
        val newParentXp = (skillXp[parent] ?: 0L) + delta
        val newParentLvl = xpToLevel(newParentXp)

        var updated = copy(
            skillXp = skillXp + (parent to newParentXp),
            hiddenSkillXp = hiddenSkillXp + (hidden to newHiddenXp)
        )

        if (newParentLvl > oldParentLvl) {
            for (lvl in (oldParentLvl + 1)..newParentLvl) {
                updated = updated.applyLevelUpStatGrowth(parent, lvl)
            }
        }
        return updated
    }

    private fun applyLevelUpStatGrowth(skill: SkillClass, newLevel: Int): Champion {
        val hpGain = when (skill) {
            SkillClass.FIGHTER -> newLevel * 3
            SkillClass.NINJA -> newLevel * 2
            SkillClass.PRIEST -> (newLevel * 3) / 2
            SkillClass.WIZARD -> newLevel
        }.coerceAtLeast(1)
        val stamGain = when (skill) {
            SkillClass.FIGHTER -> (maxStamina / 16).coerceAtLeast(2)
            SkillClass.NINJA -> (maxStamina / 21).coerceAtLeast(2)
            SkillClass.PRIEST -> (maxStamina / 25).coerceAtLeast(1)
            SkillClass.WIZARD -> (maxStamina / 32).coerceAtLeast(1)
        }
        val manaGain = when (skill) {
            SkillClass.PRIEST -> newLevel + 1
            SkillClass.WIZARD -> (newLevel * 3) / 2 + 1
            else -> 0
        }
        val strGain = if (skill == SkillClass.FIGHTER) 2 else if (skill == SkillClass.NINJA && newLevel % 2 == 0) 1 else 0
        val dexGain = if (skill == SkillClass.NINJA) 2 else if (skill == SkillClass.FIGHTER && newLevel % 2 == 0) 1 else 0
        val wisGain = if (skill == SkillClass.WIZARD) 2 else if (skill == SkillClass.PRIEST) 1 else 0
        val vitGain = if (newLevel % 2 == 1 || skill == SkillClass.PRIEST) 1 else 0
        val amGain = if (skill == SkillClass.WIZARD || skill == SkillClass.PRIEST) 2 else 0
        val afGain = if (newLevel % 2 == 0) 1 else 0

        return copy(
            maxHp = maxHp + hpGain,
            hp = (hp + hpGain).coerceAtMost(maxHp + hpGain),
            maxStamina = maxStamina + stamGain,
            stamina = (stamina + stamGain).coerceAtMost(maxStamina + stamGain),
            maxMana = maxMana + manaGain,
            mana = (mana + manaGain).coerceAtMost(maxMana + manaGain),
            strength = (strength + strGain).coerceAtMost(99),
            dexterity = (dexterity + dexGain).coerceAtMost(99),
            wisdom = (wisdom + wisGain).coerceAtMost(99),
            vitality = (vitality + vitGain).coerceAtMost(99),
            antiMagic = (antiMagic + amGain).coerceAtMost(99),
            antiFire = (antiFire + afGain).coerceAtMost(99)
        )
    }

    companion object {
        fun xpToLevel(xp: Long): Int {
            var level = 0
            var threshold = 500L
            while (xp >= threshold && level < 15) {
                level++
                threshold *= 2
            }
            return level
        }
    }
}

@Serializable
data class Monster(
    val id: String,
    val kind: String,
    val name: String,
    val x: Int,
    val y: Int,
    val subTile: SubTile = SubTile.NE,
    val facing: Direction = Direction.SOUTH,
    val hp: Int,
    val maxHp: Int,
    val attackDamage: Int,
    val moveCooldownTicks: Int = 0,
    val baseMoveInterval: Int = 8,
    val rangedAttackCooldownTicks: Int = 0,
    val bossPhase: Int = 1
)

@Serializable
data class Projectile(
    val id: String,
    val name: String,
    val x: Int,
    val y: Int,
    val subTile: SubTile,
    val direction: Direction,
    val power: Int,
    val rangeRemaining: Int,
    val fromParty: Boolean,
    val isPoisonous: Boolean = false,
    val carriedItem: Item? = null
)

@Serializable
data class PendingEvent(
    val executeAtTick: Long,
    val action: ActuatorAction,
    val targetX: Int,
    val targetY: Int
)

@Serializable
data class CheatConfig(
    val godMode: Boolean = false,
    val infiniteMana: Boolean = false,
    val infiniteStamina: Boolean = false,
    val noSurvivalDecay: Boolean = false,
    val fullBright: Boolean = false,
    val rapidAttack: Boolean = false,
    val boostedXp: Boolean = false,
    val skeletonKey: Boolean = false,
    val revealSecrets: Boolean = false
) {
    val activeCount: Int
        get() = listOf(
            godMode, infiniteMana, infiniteStamina, noSurvivalDecay,
            fullBright, rapidAttack, boostedXp, skeletonKey, revealSecrets
        ).count { it }
}

@Serializable
data class DungeonLevel(
    val levelIndex: Int,
    val name: String,
    val width: Int,
    val height: Int,
    val tiles: List<DungeonTile>,
    val actuators: List<Actuator> = emptyList(),
    val floorItems: List<FloorItem> = emptyList(),
    val monsters: List<Monster> = emptyList(),
    val mirrors: List<ChampionMirror> = emptyList()
) {
    @Transient
    private val tileLookup: Map<Int, DungeonTile> = tiles.associateBy { it.y * width + it.x }

    fun tileAt(x: Int, y: Int): DungeonTile {
        if (x !in 0 until width || y !in 0 until height) {
            return DungeonTile(x, y, TileType.WALL)
        }
        return tileLookup[y * width + x] ?: DungeonTile(x, y, TileType.WALL)
    }
}

@Serializable
enum class DamageElement {
    PHYSICAL,
    FIRE,
    FROST,
    POISON,
    ARCANE
}

@Serializable
enum class ImpactVfxKind {
    FIRE,
    ARCANE,
    LIGHT,
    HEAL,
    SHIELD,
    FOUNTAIN
}

@Serializable
enum class DifficultyMode(
    val label: String,
    val hpMultiplier: Double,
    val atkMultiplier: Double,
    val survivalDecayTicks: Long
) {
    STANDARD("Standard", 1.0, 1.0, 60L),
    VETERAN("Veteran", 1.30, 1.20, 45L),
    IRONMAN("Ironman", 1.30, 1.20, 45L)
}

@Serializable
data class RunRecords(
    val totalVictories: Int = 0,
    val highestNgPlusCycle: Int = 0,
    val bestClearTick: Long? = null,
    val totalMonstersSlain: Int = 0,
    val unlockedFeats: Set<String> = emptySet(),
    val highestDifficultyCleared: String = "",
    val deepestAbyssFloor: Int = 0
)

@Serializable
data class GameState(
    val schemaVersion: Int = 8,
    val tick: Long = 0L,
    val lastMonsterAttackTick: Long = -100L,
    val currentLevelIndex: Int = 0,
    val partyX: Int = 1,
    val partyY: Int = 1,
    val partyFacing: Direction = Direction.EAST,
    val champions: List<Champion> = emptyList(),
    val activeCasterIndex: Int = 0,
    val queuedRunes: List<String> = emptyList(),
    val magicalLightLevel: Int = 0,
    val partyShieldTicks: Int = 0,
    val partyShieldBonus: Int = 0,
    val trueSightTicks: Int = 0,
    val isSleeping: Boolean = false,
    val hasWon: Boolean = false,
    val visitedTiles: Map<Int, Set<String>> = emptyMap(),
    val cheats: CheatConfig = CheatConfig(),
    val levels: List<DungeonLevel> = emptyList(),
    val projectiles: List<Projectile> = emptyList(),
    val pendingEvents: List<PendingEvent> = emptyList(),
    val lastSoundEvent: SoundEvent? = null,
    val soundSeq: Long = 0L,
    val lastDamageText: String = "",
    val lastDamageTick: Long = -100L,
    val lastDamageHostile: Boolean = false,
    val monstersSlain: Int = 0,
    val monstersDefeatedByKind: Map<String, Int> = emptyMap(),
    val discoveredInscriptions: Set<String> = emptySet(),
    val newGamePlusCycle: Int = 0,
    val lastVfxKind: ImpactVfxKind? = null,
    val lastVfxTick: Long = -100L,
    val quickCastSpells: List<String> = listOf("Arcane Torch", "Cinder Orb", "Stone Ward"),
    val difficulty: DifficultyMode = DifficultyMode.STANDARD,
    val mapPins: Map<Int, Map<String, String>> = emptyMap(),
    val ironmanDefeated: Boolean = false,
    val messageLog: List<String> = listOf("You awaken in the Hall of Echoes.")
) {
    val currentLevel: DungeonLevel get() = levels[currentLevelIndex]

    fun isInCombatXpWindow(): Boolean = (tick - lastMonsterAttackTick) in 0L..25L

    fun effectiveLightLevel(): Int {
        if (cheats.fullBright) return 6
        val torchLight = champions.filter { it.isAlive }.maxOfOrNull { champ ->
            maxOf(champ.leftHand?.lightCharge ?: 0, champ.rightHand?.lightCharge ?: 0)
        } ?: 0
        val torchTier = when {
            torchLight > 80 -> 4
            torchLight > 40 -> 3
            torchLight > 10 -> 2
            torchLight > 0 -> 1
            else -> 0
        }
        return (magicalLightLevel + torchTier).coerceIn(0, 6)
    }
}
