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
    FOUNTAIN
}

@Serializable
enum class SoundEvent { STEP, DOOR, SWITCH, ATTACK, SPELL, HURT, PICKUP }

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
    val hasTorchSconce: Boolean = false
) {
    fun isPassable(): Boolean = when (type) {
        TileType.WALL, TileType.MIRROR, TileType.FOUNTAIN -> false
        TileType.FLOOR, TileType.STAIRS_UP, TileType.STAIRS_DOWN, TileType.TELEPORTER, TileType.ILLUSORY_WALL -> true
        TileType.PIT -> true
        TileType.DOOR -> doorState == DoorState.OPEN || doorProgress >= 3
    }
}

@Serializable
enum class SkillClass { FIGHTER, NINJA, PRIEST, WIZARD }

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
    val preferredSlot: EquipmentSlot? = null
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
    val skillXp: Map<SkillClass, Long> = mapOf(
        SkillClass.FIGHTER to 0L,
        SkillClass.NINJA to 0L,
        SkillClass.PRIEST to 0L,
        SkillClass.WIZARD to 0L
    ),
    val wounds: Set<BodyPart> = emptySet(),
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

    fun skillLevel(skill: SkillClass): Int {
        val xp = skillXp[skill] ?: 0L
        var level = 0
        var threshold = 500L
        while (xp >= threshold && level < 15) {
            level++
            threshold *= 2
        }
        return level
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

    fun maxCarryKg(): Float = (strength * 0.85f).coerceAtLeast(25f)

    fun totalLoadKg(): Float {
        val worn = listOfNotNull(headArmor, torsoArmor, legsArmor, feetArmor, leftHand, rightHand)
            .sumOf { it.weightKg.toDouble() }
        val pack = backpack.sumOf { it.weightKg.toDouble() }
        return (worn + pack).toFloat()
    }

    fun isOverburdened(): Boolean = totalLoadKg() > maxCarryKg()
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
    val baseMoveInterval: Int = 8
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
    val fromParty: Boolean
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
data class GameState(
    val schemaVersion: Int = 7,
    val tick: Long = 0L,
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
    val messageLog: List<String> = listOf("You awaken in the Hall of Echoes.")
) {
    val currentLevel: DungeonLevel get() = levels[currentLevelIndex]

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
