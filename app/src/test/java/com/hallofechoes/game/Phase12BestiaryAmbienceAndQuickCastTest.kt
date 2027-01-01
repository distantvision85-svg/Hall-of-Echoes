package com.hallofechoes.game

import com.hallofechoes.game.audio.SoundEngine
import com.hallofechoes.game.engine.Champion
import com.hallofechoes.game.engine.Direction
import com.hallofechoes.game.engine.DungeonLevel
import com.hallofechoes.game.engine.DungeonTile
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.GameState
import com.hallofechoes.game.engine.Item
import com.hallofechoes.game.engine.ItemCategory
import com.hallofechoes.game.engine.Monster
import com.hallofechoes.game.engine.RuneMagic
import com.hallofechoes.game.engine.SaveSerializer
import com.hallofechoes.game.engine.TileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase12BestiaryAmbienceAndQuickCastTest {

    private fun testLevel(monsters: List<Monster> = emptyList()): DungeonLevel {
        val tiles = mutableListOf<DungeonTile>()
        for (y in 0 until 5) {
            for (x in 0 until 5) {
                val type = if (x == 0 || y == 0 || x == 4 || y == 4) TileType.WALL else TileType.FLOOR
                tiles.add(DungeonTile(x = x, y = y, type = type))
            }
        }
        return DungeonLevel(
            levelIndex = 0,
            name = "Test Hall",
            width = 5,
            height = 5,
            tiles = tiles,
            monsters = monsters
        )
    }

    @Test
    fun bestiaryTracksDefeatedSpeciesAndSerialization() {
        val sword = Item("sword", "Iron Sword", ItemCategory.WEAPON, weightKg = 2.0f, attackPower = 50)
        val champ = Champion(
            id = "c1",
            name = "Aldric",
            title = "Knight",
            hp = 80,
            maxHp = 80,
            stamina = 80,
            maxStamina = 80,
            mana = 30,
            maxMana = 30,
            strength = 60,
            rightHand = sword
        )
        val crawler = Monster(
            id = "m1",
            kind = "crawler",
            name = "Crypt Crawler",
            x = 2,
            y = 1,
            hp = 10,
            maxHp = 32,
            attackDamage = 7
        )
        val initial = GameState(
            partyX = 1,
            partyY = 1,
            partyFacing = Direction.EAST,
            champions = listOf(champ),
            levels = listOf(testLevel(listOf(crawler)))
        )

        val afterKill = GameEngine.meleeAttack(initial, 0)
        assertEquals(1, afterKill.monstersSlain)
        assertEquals(1, afterKill.monstersDefeatedByKind["crawler"])

        val entries = GameEngine.bestiaryEntries(afterKill)
        assertEquals(5, entries.size)
        val crawlerEntry = entries.first { it.kind == "crawler" }
        assertTrue(crawlerEntry.discovered)
        assertEquals(1, crawlerEntry.defeatedCount)

        val raw = SaveSerializer.serialize(afterKill)
        val restored = SaveSerializer.deserialize(raw).getOrNull()
        assertNotNull(restored)
        assertEquals(1, restored!!.monstersDefeatedByKind["crawler"])
    }

    @Test
    fun biomeDroneFrequenciesCoverAllFiveFloorsUniquely() {
        val freqs = (0..4).map { SoundEngine.biomeDroneFrequencyHz(it) }
        assertEquals(5, freqs.toSet().size)
        assertTrue(freqs.all { it in 40.0..90.0 })
    }

    @Test
    fun defaultQuickCastSlotsResolveAndCastCleanly() {
        val caster = Champion(
            id = "c1",
            name = "Lyra",
            title = "Archmage",
            hp = 70,
            maxHp = 70,
            stamina = 70,
            maxStamina = 70,
            mana = 80,
            maxMana = 80
        )
        var state = GameState(
            partyX = 1,
            partyY = 1,
            partyFacing = Direction.EAST,
            champions = listOf(caster),
            levels = listOf(testLevel())
        )

        assertEquals(3, GameEngine.defaultQuickCastSlots.size)
        GameEngine.defaultQuickCastSlots.forEach { slot ->
            val resolved = RuneMagic.resolveSpell(listOf(slot.powerRune) + slot.sequence)
            assertNotNull("Quick-cast slot ${slot.label} must resolve", resolved)
            val beforeMana = state.champions[0].mana
            state = GameEngine.queueAndCastSpell(state, slot.powerRune, slot.sequence)
            assertTrue(
                "Quick-cast slot ${slot.label} should consume mana",
                state.champions[0].mana < beforeMana
            )
        }
        assertTrue(state.magicalLightLevel > 0)
        assertTrue(state.partyShieldTicks > 0)
        assertTrue(state.projectiles.isNotEmpty())
    }
}
