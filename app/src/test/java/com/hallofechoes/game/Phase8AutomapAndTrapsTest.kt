package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class Phase8AutomapAndTrapsTest {

    private fun testChamp(id: String, name: String): Champion = Champion(
        id = id,
        name = name,
        title = "Explorer",
        hp = 60,
        maxHp = 60,
        stamina = 80,
        maxStamina = 80,
        mana = 30,
        maxMana = 30
    )

    @Test
    fun pitfallTriggersFloatingPitDamagePopup() {
        val level0 = DungeonLevel(
            levelIndex = 0,
            name = "Upper Hall",
            width = 3,
            height = 1,
            tiles = listOf(
                DungeonTile(0, 0, TileType.FLOOR),
                DungeonTile(1, 0, TileType.PIT, pitOpen = true),
                DungeonTile(2, 0, TileType.FLOOR)
            )
        )
        val level1 = DungeonLevel(
            levelIndex = 1,
            name = "Lower Crypt",
            width = 3,
            height = 1,
            tiles = listOf(
                DungeonTile(0, 0, TileType.FLOOR),
                DungeonTile(1, 0, TileType.FLOOR),
                DungeonTile(2, 0, TileType.FLOOR)
            )
        )
        assertTrue(GameEngine.hasOpenPitAt(level0, 1, 0))
        assertFalse(GameEngine.hasOpenPitAt(level0, 0, 0))

        val state = GameState(
            currentLevelIndex = 0,
            partyX = 0,
            partyY = 0,
            partyFacing = Direction.EAST,
            champions = listOf(testChamp("c1", "Aldric")),
            levels = listOf(level0, level1)
        )

        val afterDrop = GameEngine.moveParty(state, Direction.EAST)
        assertEquals(48, afterDrop.champions.first().hp)
        assertEquals("-12 PIT", afterDrop.lastDamageText)
        assertTrue(afterDrop.lastDamageHostile)
        assertEquals(1, afterDrop.currentLevelIndex)
    }

    @Test
    fun isLorePlaqueAtDetectsInscribedWallsOnly() {
        val level = DungeonLevel(
            levelIndex = 0,
            name = "Hall",
            width = 2,
            height = 1,
            tiles = listOf(
                DungeonTile(0, 0, TileType.WALL, wallInscription = "Ancient Rune"),
                DungeonTile(1, 0, TileType.WALL, wallInscription = null)
            )
        )
        assertTrue(GameEngine.isLorePlaqueAt(level, 0, 0))
        assertFalse(GameEngine.isLorePlaqueAt(level, 1, 0))
    }

    @Test
    fun promoteChampionToFrontMovesTargetAndTracksActiveCaster() {
        val state = GameState(
            champions = listOf(
                testChamp("c1", "Aldric"),
                testChamp("c2", "Mira"),
                testChamp("c3", "Corvus")
            ),
            activeCasterIndex = 2
        )

        val promoted = GameEngine.promoteChampionToFront(state, 2)
        assertEquals(listOf("Corvus", "Aldric", "Mira"), promoted.champions.map { it.name })
        assertEquals("Active caster should follow Corvus to index 0", 0, promoted.activeCasterIndex)

        val promotedSecond = GameEngine.promoteChampionToFront(promoted, 1)
        assertEquals(listOf("Aldric", "Corvus", "Mira"), promotedSecond.champions.map { it.name })
        assertEquals("Active caster Corvus should shift to index 1", 1, promotedSecond.activeCasterIndex)
    }
}
