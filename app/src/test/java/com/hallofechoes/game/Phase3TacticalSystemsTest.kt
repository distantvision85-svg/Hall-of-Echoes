package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class Phase3TacticalSystemsTest {

    private fun openCorridorLevel(monsters: List<Monster>): DungeonLevel {
        val tiles = (0 until 7).flatMap { y ->
            (0 until 7).map { x ->
                val wall = x == 0 || y == 0 || x == 6 || y == 6
                DungeonTile(x, y, if (wall) TileType.WALL else TileType.FLOOR)
            }
        }
        return DungeonLevel(
            levelIndex = 0,
            name = "Tactical Arena",
            width = 7,
            height = 7,
            tiles = tiles,
            monsters = monsters
        )
    }

    @Test
    fun monstersTargetFrontRowBeforeBackRow() {
        val front1 = Champion("c1", "Torin", "Vanguard", hp = 80, maxHp = 80, stamina = 80, maxStamina = 80, mana = 10, maxMana = 10)
        val front2 = Champion("c2", "Garrick", "Knight", hp = 80, maxHp = 80, stamina = 80, maxStamina = 80, mana = 10, maxMana = 10)
        val back1 = Champion("c3", "Lyra", "Seer", hp = 60, maxHp = 60, stamina = 60, maxStamina = 60, mana = 50, maxMana = 50)
        val back2 = Champion("c4", "Mira", "Cleric", hp = 60, maxHp = 60, stamina = 60, maxStamina = 60, mana = 50, maxMana = 50)
        val mob = Monster("m1", "sentinel", "Hollow Sentinel", x = 2, y = 1, hp = 40, maxHp = 40, attackDamage = 12, moveCooldownTicks = 0)
        var s = GameState(
            partyX = 1, partyY = 1, partyFacing = Direction.EAST,
            champions = listOf(front1, front2, back1, back2),
            levels = listOf(openCorridorLevel(listOf(mob)))
        )

        s = GameEngine.stepTick(s)
        // Front row took the hit; back row untouched
        assertTrue(s.champions[0].hp < 80 || s.champions[1].hp < 80)
        assertEquals(60, s.champions[2].hp)
        assertEquals(60, s.champions[3].hp)
    }

    @Test
    fun wraithFiresHostilePoisonBoltAndImpactsParty() {
        val hero = Champion("c1", "Torin", "Vanguard", hp = 80, maxHp = 80, stamina = 80, maxStamina = 80, mana = 10, maxMana = 10)
        val wraith = Monster("m_wraith", "wraith", "Mire Wraith", x = 4, y = 1, hp = 50, maxHp = 50, attackDamage = 12, moveCooldownTicks = 0, rangedAttackCooldownTicks = 0)
        var s = GameState(
            partyX = 1, partyY = 1, partyFacing = Direction.EAST,
            champions = listOf(hero),
            levels = listOf(openCorridorLevel(listOf(wraith)))
        )

        // Tick 1: Wraith fires Shadow Venom projectile toward (1,1)
        s = GameEngine.stepTick(s)
        assertEquals(1, s.projectiles.size)
        assertFalse(s.projectiles.first().fromParty)
        assertTrue(s.projectiles.first().isPoisonous)

        // Advance ticks so projectile travels (4,1)->(3,1)->(2,1)->(1,1) and hits hero
        repeat(4) { s = GameEngine.stepTick(s) }
        assertTrue(s.champions[0].hp < 80)
        assertTrue(s.champions[0].poisonTicks > 0)
    }

    @Test
    fun poisonDealsPeriodicDamageAndPurifyDraughtCuresIt() {
        val purify = Item("pot_purify", "Purify Draught", ItemCategory.POTION, 0.4f, healAmount = 15)
        val hero = Champion(
            "c1", "Torin", "Vanguard",
            hp = 60, maxHp = 80, stamina = 80, maxStamina = 80, mana = 10, maxMana = 10,
            poisonTicks = 60,
            wounds = setOf(BodyPart.HANDS),
            backpack = listOf(purify)
        )
        var s = GameState(
            tick = 29L, partyX = 1, partyY = 1,
            champions = listOf(hero),
            levels = listOf(openCorridorLevel(emptyList()))
        )

        // Tick 30 applies poison damage (-2 HP)
        s = GameEngine.stepTick(s)
        assertEquals(58, s.champions[0].hp)
        assertEquals(59, s.champions[0].poisonTicks)

        // Quaffing Purify Draught clears both poison and wounds
        s = GameEngine.consumeBackpackItem(s, 0, 0)
        assertEquals(0, s.champions[0].poisonTicks)
        assertTrue(s.champions[0].wounds.isEmpty())
    }

    @Test
    fun slayingMonsterDropsLootOntoFloor() {
        val sword = Item("wpn_1", "Runeblade", ItemCategory.WEAPON, 2.5f, attackPower = 30, preferredSlot = EquipmentSlot.RIGHT_HAND)
        val hero = Champion("c1", "Torin", "Vanguard", hp = 80, maxHp = 80, stamina = 80, maxStamina = 80, mana = 10, maxMana = 10, rightHand = sword)
        val mob = Monster("m_crawl", "crawler", "Crypt Crawler", x = 2, y = 1, hp = 5, maxHp = 30, attackDamage = 6)
        var s = GameState(
            partyX = 1, partyY = 1, partyFacing = Direction.EAST,
            champions = listOf(hero),
            levels = listOf(openCorridorLevel(listOf(mob)))
        )

        s = GameEngine.performCombatAction(s, 0, CombatAction.SWING)
        assertTrue(s.currentLevel.monsters.isEmpty())
        assertEquals(1, s.currentLevel.floorItems.size)
        assertEquals(2, s.currentLevel.floorItems.first().x)
        assertEquals(1, s.currentLevel.floorItems.first().y)
    }

    @Test
    fun monsterNavigatesAroundCornerWithoutGettingStuck() {
        val tiles = (0 until 5).flatMap { y ->
            (0 until 5).map { x ->
                val wall = x == 0 || y == 0 || x == 4 || y == 4 || (x == 2 && y == 1)
                DungeonTile(x, y, if (wall) TileType.WALL else TileType.FLOOR)
            }
        }
        val level = DungeonLevel(
            levelIndex = 0, name = "Corner Test", width = 5, height = 5, tiles = tiles,
            monsters = listOf(Monster("m1", "sentinel", "Sentinel", x = 3, y = 1, hp = 30, maxHp = 30, attackDamage = 8, moveCooldownTicks = 0))
        )
        val hero = Champion("c1", "Torin", "Vanguard", hp = 80, maxHp = 80, stamina = 80, maxStamina = 80, mana = 10, maxMana = 10)
        var s = GameState(partyX = 1, partyY = 2, partyFacing = Direction.EAST, champions = listOf(hero), levels = listOf(level))

        // Direct west tile (2,1) is WALL; monster should fall back to moving south to (3,2)
        s = GameEngine.stepTick(s)
        assertEquals(3, s.currentLevel.monsters[0].x)
        assertEquals(2, s.currentLevel.monsters[0].y)
    }
}
