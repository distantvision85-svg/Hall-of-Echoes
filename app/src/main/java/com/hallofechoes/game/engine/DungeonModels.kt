package com.hallofechoes.game.engine

import kotlinx.serialization.Serializable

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
    ILLUSORY_WALL
}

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
    val doorProgress: Int = 0, // 0 = closed, 4 = fully open
    val pitOpen: Boolean = true,
    val illusoryVisible: Boolean = true,
    val teleportDestX: Int? = null,
    val teleportDestY: Int? = null,
    val teleportDestLevel: Int? = null,
    val hasTorchSconce: Boolean = false
) {
    fun isPassable(): Boolean = when (type) {
        TileType.WALL -> false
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
    val healAmount: Int = 0
)

@Serializable
data class FloorItem(
    val item: Item,
    val x: Int,
    val y: Int,
    val subTile: SubTile = SubTile.NW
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
    val food: Int = 1000,   // 0..1024
    val water: Int = 1000,  // 0..1024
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

    fun totalLoadKg(): Float =
        (leftHand?.weightKg ?: 0f) + (rightHand?.weightKg ?: 0f) + backpack.sumOf { it.weightKg.toDouble() }.toFloat()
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

/**
 * Classic retro cheat / enhancement toggles, persisted with the save state.
 * Every flag is actively enforced by GameEngine and DungeonViewport.
 */
@Serializable
data class CheatConfig(
    val godMode: Boolean = false,           // Zero damage from monsters and pit traps
    val infiniteMana: Boolean = false,      // Spells cost 0 mana
    val infiniteStamina: Boolean = false,   // Actions cost 0 stamina
    val noSurvivalDecay: Boolean = false,   // Food and water never drain
    val fullBright: Boolean = false,        // Eternal maximum torchlight
    val rapidAttack: Boolean = false,       // Zero weapon swing cooldown
    val boostedXp: Boolean = false,         // 5x skill-by-use XP multiplier
    val skeletonKey: Boolean = false,       // Bypass keyholes and open closed doors on tap
    val revealSecrets: Boolean = false      // Highlight illusory walls and hidden traps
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
    val monsters: List<Monster> = emptyList()
) {
    fun tileAt(x: Int, y: Int): DungeonTile {
        if (x !in 0 until width || y !in 0 until height) {
            return DungeonTile(x, y, TileType.WALL)
        }
        return tiles.firstOrNull { it.x == x && it.y == y } ?: DungeonTile(x, y, TileType.WALL)
    }
}

@Serializable
data class GameState(
    val schemaVersion: Int = 2,
    val tick: Long = 0L,
    val currentLevelIndex: Int = 0,
    val partyX: Int = 1,
    val partyY: Int = 1,
    val partyFacing: Direction = Direction.EAST,
    val champions: List<Champion> = emptyList(),
    val activeCasterIndex: Int = 0,
    val queuedRunes: List<String> = emptyList(),
    val magicalLightLevel: Int = 0,
    val isSleeping: Boolean = false,
    val cheats: CheatConfig = CheatConfig(),
    val levels: List<DungeonLevel> = emptyList(),
    val projectiles: List<Projectile> = emptyList(),
    val pendingEvents: List<PendingEvent> = emptyList(),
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
