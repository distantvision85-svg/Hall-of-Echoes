package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class Phase4PolishSystemsTest {

    private fun altarRoomLevel(): DungeonLevel {
        val tiles = (0 until 5).flatMap { y ->
            (0 until 5).map { x ->
                val type = when {
                    x == 2 && y == 0 -> TileType.ALTAR
                    x == 0 || y == 0 || x == 4 || y == 4 -> TileType.WALL
                    else -> TileType.FLOOR
                }
                DungeonTile(x, y, type)
            }
        }
        return DungeonLevel(
            levelIndex = 0,
            name = "Shrine of Vi",
            width = 5,
            height = 5,
            tiles = tiles
        )
    }

    @Test
    fun altarOfViRevivesFallenChampionAndClearsAilments() {
        val alive = Champion("c1", "Torin", "Vanguard", hp = 40, maxHp = 80, stamina = 60, maxStamina = 80, mana = 20, maxMana = 20, poisonTicks = 30)
        val fallen = Champion("c2", "Lyra", "Seer", hp = 0, maxHp = 60, stamina = 10, maxStamina = 60, mana = 40, maxMana = 40, wounds = setOf(BodyPart.TORSO), poisonTicks = 20)
        val state = GameState(
            levels = listOf(altarRoomLevel()),
            currentLevelIndex = 0,
            partyX = 2,
            partyY = 1,
            partyFacing = Direction.NORTH,
            champions = listOf(alive, fallen)
        )

        assertTrue(GameEngine.facingAltar(state))
        val after = GameEngine.interactAhead(state)

        val revived = after.champions[1]
        assertTrue(revived.isAlive)
        assertEquals(30, revived.hp)
        assertTrue(revived.wounds.isEmpty())
        assertEquals(0, revived.poisonTicks)
        assertEquals(0, after.champions[0].poisonTicks)
        assertTrue(after.champions[0].hp > 40)
    }

    @Test
    fun viRevivalSpellResolvesAndRevivesFallenAlly() {
        val resolved = RuneMagic.resolveSpell(listOf("SOL", "VIT", "FLX", "VITL"))
        assertNotNull(resolved)
        assertEquals(SpellEffect.REVIVE_ALLY, resolved!!.second.effect)

        val priest = Champion("c1", "Seraphina", "Cleric", hp = 70, maxHp = 70, stamina = 70, maxStamina = 70, mana = 50, maxMana = 50)
        val fallen = Champion("c2", "Kael", "Blade", hp = 0, maxHp = 100, stamina = 0, maxStamina = 80, mana = 10, maxMana = 10, wounds = setOf(BodyPart.HEAD), poisonTicks = 40)
        val state = GameState(
            levels = listOf(altarRoomLevel()),
            currentLevelIndex = 0,
            partyX = 2,
            partyY = 2,
            partyFacing = Direction.NORTH,
            champions = listOf(priest, fallen),
            activeCasterIndex = 0
        )

        val after = GameEngine.queueAndCastSpell(state, "VEL", listOf("VIT", "FLX", "VITL"))
        val revived = after.champions[1]
        assertTrue(revived.isAlive)
        assertEquals(45, revived.hp)
        assertTrue(revived.wounds.isEmpty())
        assertEquals(0, revived.poisonTicks)
        assertTrue(after.champions[0].mana < 50)
    }

    @Test
    fun altarOfViCleansesLivingPartyWhenNobodyIsFallen() {
        val champ = Champion("c1", "Torin", "Vanguard", hp = 50, maxHp = 80, stamina = 60, maxStamina = 80, mana = 20, maxMana = 20, wounds = setOf(BodyPart.HANDS), poisonTicks = 45)
        val state = GameState(
            levels = listOf(altarRoomLevel()),
            currentLevelIndex = 0,
            partyX = 2,
            partyY = 1,
            partyFacing = Direction.NORTH,
            champions = listOf(champ)
        )

        val after = GameEngine.interactAhead(state)
        assertEquals(65, after.champions[0].hp)
        assertTrue(after.champions[0].wounds.isEmpty())
        assertEquals(0, after.champions[0].poisonTicks)
    }
}
