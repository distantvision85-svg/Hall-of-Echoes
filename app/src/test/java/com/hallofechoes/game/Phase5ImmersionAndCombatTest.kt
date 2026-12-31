package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class Phase5ImmersionAndCombatTest {

    private fun corridorLevel(monsters: List<Monster> = emptyList()): DungeonLevel {
        val tiles = (0 until 7).flatMap { y ->
            (0 until 7).map { x ->
                val wall = x == 0 || y == 0 || x == 6 || y == 6
                DungeonTile(x, y, if (wall) TileType.WALL else TileType.FLOOR)
            }
        }
        return DungeonLevel(
            levelIndex = 0,
            name = "Throwing Gallery",
            width = 7,
            height = 7,
            tiles = tiles,
            monsters = monsters
        )
    }

    @Test
    fun thrownBackpackItemDamagesMonsterAndLandsOnFloor() {
        val dagger = Item("iron_dirk", "Iron Dirk", ItemCategory.WEAPON, weightKg = 0.8f, attackPower = 9)
        val champ = Champion(
            id = "c1",
            name = "Vex",
            title = "Rogue",
            hp = 70,
            maxHp = 70,
            stamina = 70,
            maxStamina = 70,
            mana = 10,
            maxMana = 10,
            strength = 45,
            backpack = listOf(dagger)
        )
        val foe = Monster(
            id = "m1",
            kind = "sentinel",
            name = "Stone Sentinel",
            x = 3,
            y = 3,
            hp = 50,
            maxHp = 50,
            attackDamage = 8,
            moveCooldownTicks = 5
        )
        var state = GameState(
            levels = listOf(corridorLevel(listOf(foe))),
            currentLevelIndex = 0,
            partyX = 1,
            partyY = 3,
            partyFacing = Direction.EAST,
            champions = listOf(champ)
        )

        state = GameEngine.throwBackpackItem(state, 0, 0)
        assertTrue(state.champions[0].backpack.isEmpty())
        assertEquals(1, state.projectiles.size)
        assertTrue((state.champions[0].hiddenSkillXp[HiddenSkill.THROW] ?: 0L) > 0L)

        // Advance 2 ticks: x=1 -> x=2 -> x=3 (hits sentinel)
        state = GameEngine.stepTick(state)
        state = GameEngine.stepTick(state)

        assertTrue(state.projectiles.isEmpty())
        val survivingFoe = state.currentLevel.monsters.first()
        assertTrue(survivingFoe.hp < 50)
        assertTrue(state.currentLevel.floorItems.any { it.item.id == "iron_dirk" && it.x == 3 && it.y == 3 })
        assertTrue(state.lastDamageText.startsWith("-"))
        assertFalse(state.lastDamageHostile)
    }

    @Test
    fun thrownItemDoesNotTunnelThroughApproachingMonster() {
        val dagger = Item("iron_dirk", "Iron Dirk", ItemCategory.WEAPON, weightKg = 0.8f, attackPower = 9)
        val champ = Champion("c1", "Vex", "Rogue", hp = 70, maxHp = 70, stamina = 70, maxStamina = 70, mana = 10, maxMana = 10, backpack = listOf(dagger))
        val foe = Monster(id = "m1", kind = "sentinel", name = "Stone Sentinel", x = 3, y = 3, hp = 50, maxHp = 50, attackDamage = 8, moveCooldownTicks = 0)
        var state = GameState(
            levels = listOf(corridorLevel(listOf(foe))),
            currentLevelIndex = 0,
            partyX = 1,
            partyY = 3,
            partyFacing = Direction.EAST,
            champions = listOf(champ)
        )

        state = GameEngine.throwBackpackItem(state, 0, 0)
        // Tick 1: projectile moves to (2,3), monster steps head-on onto (2,3)
        state = GameEngine.stepTick(state)
        // Tick 2: anti-tunneling check catches the collision at (2,3)
        state = GameEngine.stepTick(state)

        assertTrue(state.projectiles.isEmpty())
        assertTrue(state.currentLevel.monsters.first().hp < 50)
        assertTrue(state.currentLevel.floorItems.any { it.item.id == "iron_dirk" && it.x == 2 && it.y == 3 })
    }

    @Test
    fun thrownItemDropsAtWallWithoutVanishing() {
        val rock = Item("stone_chunk", "Heavy Stone", ItemCategory.MISC, weightKg = 1.2f, attackPower = 4)
        val champ = Champion("c1", "Torin", "Vanguard", hp = 80, maxHp = 80, stamina = 80, maxStamina = 80, mana = 10, maxMana = 10, backpack = listOf(rock))
        var state = GameState(
            levels = listOf(corridorLevel()),
            currentLevelIndex = 0,
            partyX = 4,
            partyY = 3,
            partyFacing = Direction.EAST,
            champions = listOf(champ)
        )

        state = GameEngine.throwBackpackItem(state, 0, 0)
        // x=4 -> x=5 (floor) -> x=6 (wall, drops at x=5)
        state = GameEngine.stepTick(state)
        state = GameEngine.stepTick(state)

        assertTrue(state.projectiles.isEmpty())
        assertTrue(state.currentLevel.floorItems.any { it.item.id == "stone_chunk" && it.x == 5 && it.y == 3 })
    }

    @Test
    fun meleeStrikePopulatesCombatDamagePopupTelemetry() {
        val sword = Item("iron_blade", "Iron Blade", ItemCategory.WEAPON, weightKg = 2.0f, attackPower = 12)
        val champ = Champion("c1", "Torin", "Vanguard", hp = 80, maxHp = 80, stamina = 80, maxStamina = 80, mana = 10, maxMana = 10, rightHand = sword)
        val foe = Monster(id = "m1", kind = "crawler", name = "Crypt Crawler", x = 3, y = 2, hp = 40, maxHp = 40, attackDamage = 7)
        val state = GameState(
            tick = 12L,
            levels = listOf(corridorLevel(listOf(foe))),
            currentLevelIndex = 0,
            partyX = 3,
            partyY = 3,
            partyFacing = Direction.NORTH,
            champions = listOf(champ)
        )

        val after = GameEngine.performCombatAction(state, 0, CombatAction.SWING)
        assertTrue(after.lastDamageText.startsWith("-"))
        assertEquals(12L, after.lastDamageTick)
        assertFalse(after.lastDamageHostile)
    }
}
