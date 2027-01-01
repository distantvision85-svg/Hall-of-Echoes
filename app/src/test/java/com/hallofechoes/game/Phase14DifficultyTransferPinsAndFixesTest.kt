package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class Phase14DifficultyTransferPinsAndFixesTest {

    private fun sampleLevel(): DungeonLevel {
        val tiles = mutableListOf<DungeonTile>()
        for (y in 0 until 6) {
            for (x in 0 until 6) {
                val type = if (x == 0 || y == 0 || x == 5 || y == 5) TileType.WALL else TileType.FLOOR
                tiles.add(DungeonTile(x = x, y = y, type = type))
            }
        }
        return DungeonLevel(
            levelIndex = 0,
            name = "Test Hall",
            width = 6,
            height = 6,
            tiles = tiles,
            monsters = listOf(
                Monster(
                    id = "m1",
                    kind = "sentinel",
                    name = "Stone Sentinel",
                    x = 3,
                    y = 2,
                    hp = 50,
                    maxHp = 50,
                    attackDamage = 10
                )
            )
        )
    }

    private fun sampleState(): GameState {
        val sword = Item("w1", "Iron Sword", ItemCategory.WEAPON, 2.0f, attackPower = 10)
        val betterBlade = Item("w2", "Runeblade", ItemCategory.WEAPON, 2.2f, attackPower = 16, defensePower = 2)
        val potion = Item("p1", "Vitality Potion", ItemCategory.POTION, 0.3f, healAmount = 25)
        val c1 = Champion(
            id = "c1",
            name = "Aelric",
            title = "Knight",
            hp = 80,
            maxHp = 80,
            stamina = 80,
            maxStamina = 80,
            mana = 40,
            maxMana = 40,
            rightHand = sword,
            backpack = listOf(betterBlade, potion)
        )
        val c2 = Champion(
            id = "c2",
            name = "Lyra",
            title = "Mage",
            hp = 60,
            maxHp = 60,
            stamina = 60,
            maxStamina = 60,
            mana = 70,
            maxMana = 70
        )
        return GameState(
            partyX = 2,
            partyY = 2,
            partyFacing = Direction.EAST,
            champions = listOf(c1, c2),
            levels = listOf(sampleLevel()),
            visitedTiles = mapOf(0 to setOf("2,2", "3,2", "2,3"))
        )
    }

    @Test
    fun difficultyScalingAndVictoryRecordWorkCorrectly() {
        val base = sampleState()
        val vet = GameEngine.applyDifficulty(base, DifficultyMode.VETERAN)
        assertEquals(DifficultyMode.VETERAN, vet.difficulty)
        val scaledMonster = vet.currentLevel.monsters.first()
        assertEquals(65, scaledMonster.maxHp)
        assertEquals(12, scaledMonster.attackDamage)

        val recordsAfterVet = GameEngine.recordVictory(RunRecords(), vet.copy(hasWon = true, tick = 300L))
        assertEquals("Veteran", recordsAfterVet.highestDifficultyCleared)

        val iron = GameEngine.applyDifficulty(base, DifficultyMode.IRONMAN)
        val recordsAfterIron = GameEngine.recordVictory(recordsAfterVet, iron.copy(hasWon = true, tick = 350L))
        assertEquals("Ironman", recordsAfterIron.highestDifficultyCleared)
    }

    @Test
    fun newGamePlusPreservesCustomQuickCastAndDifficulty() {
        val custom = GameEngine.pinQuickCastSpell(
            GameEngine.applyDifficulty(sampleState(), DifficultyMode.VETERAN),
            0,
            "Vi Revival"
        )
        val ngPlus = GameEngine.startNewGamePlus(custom, listOf(sampleLevel()))
        assertEquals(1, ngPlus.newGamePlusCycle)
        assertEquals("Vi Revival", ngPlus.quickCastSpells[0])
        assertEquals(DifficultyMode.VETERAN, ngPlus.difficulty)
    }

    @Test
    fun backpackTransferAndEquipDeltaSummaryWork() {
        val state = sampleState()
        val delta = GameEngine.equipDeltaSummary(state.champions[0], state.champions[0].backpack[0])
        assertEquals("+6 ATK, +2 DEF", delta)

        val transferred = GameEngine.transferBackpackItem(state, fromChampIndex = 0, backpackIndex = 1, toChampIndex = 1)
        assertEquals(1, transferred.champions[0].backpack.size)
        assertEquals(1, transferred.champions[1].backpack.size)
        assertEquals("Vitality Potion", transferred.champions[1].backpack[0].name)
    }

    @Test
    fun automapPinsToggleSerializeAndAppearOnRadar() {
        val state = sampleState()
        // Unexplored tile (4,4) should not be pinned
        val ignored = GameEngine.toggleMapPin(state, 0, 4, 4, "Stash")
        assertTrue(ignored.mapPins.isEmpty())

        // Explored tile (2,3) should pin cleanly
        val pinned = GameEngine.toggleMapPin(state, 0, 2, 3, "Stash")
        assertEquals("Stash", pinned.mapPins[0]?.get("2,3"))

        val radar = GameEngine.radarGrid(pinned, radius = 2)
        val pinnedCell = radar.first { it.dx == 0 && it.dy == 1 }
        assertTrue(pinnedCell.hasPin)

        // Serialization round-trip
        val restored = SaveSerializer.deserialize(SaveSerializer.serialize(pinned)).getOrThrow()
        assertEquals("Stash", restored.mapPins[0]?.get("2,3"))

        // Tapping same tile clears the pin
        val cleared = GameEngine.toggleMapPin(pinned, 0, 2, 3, "Stash")
        assertTrue(cleared.mapPins[0].orEmpty().isEmpty())
    }
}
