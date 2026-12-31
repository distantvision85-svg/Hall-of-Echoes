package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class Phase9ExpeditionMilestoneTest {

    private fun testChamp(id: String, name: String, hp: Int = 60): Champion = Champion(
        id = id,
        name = name,
        title = "Explorer",
        hp = hp,
        maxHp = 60,
        stamina = 80,
        maxStamina = 80,
        mana = 30,
        maxMana = 30
    )

    @Test
    fun expeditionStatsAggregatesKillsPlaquesFloorsAndSurvivors() {
        val level0 = DungeonLevel(
            levelIndex = 0,
            name = "Hall of Echoes",
            width = 2,
            height = 1,
            tiles = listOf(
                DungeonTile(0, 0, TileType.WALL, wallInscription = "LORE 1"),
                DungeonTile(1, 0, TileType.FLOOR)
            )
        )
        val level1 = DungeonLevel(
            levelIndex = 1,
            name = "Whispering Crypts",
            width = 2,
            height = 1,
            tiles = listOf(
                DungeonTile(0, 0, TileType.WALL, wallInscription = "LORE 2"),
                DungeonTile(1, 0, TileType.FLOOR)
            )
        )
        val state = GameState(
            tick = 420L,
            monstersSlain = 14,
            hasWon = true,
            champions = listOf(
                testChamp("c1", "Aldric", hp = 50),
                testChamp("c2", "Mira", hp = 0),
                testChamp("c3", "Corvus", hp = 32)
            ),
            levels = listOf(level0, level1),
            discoveredInscriptions = setOf("0:0,0"),
            visitedTiles = mapOf(0 to setOf("1,0"), 1 to setOf("1,0"))
        )

        val stats = GameEngine.expeditionStats(state)
        assertEquals(14, stats.monstersSlain)
        assertEquals(1, stats.plaquesDiscovered)
        assertEquals(2, stats.plaquesTotal)
        assertEquals(2, stats.levelsVisited)
        assertEquals(2, stats.totalLevels)
        assertEquals(2, stats.survivors)
        assertEquals(3, stats.partySize)
        assertEquals(420L, stats.tick)
        assertTrue(stats.hasWon)
    }

    @Test
    fun promoteChampionToFrontSafelyHandlesEdgeIndices() {
        val state = GameState(
            champions = listOf(
                testChamp("c1", "Aldric"),
                testChamp("c2", "Mira")
            ),
            activeCasterIndex = 1
        )

        assertSame(state, GameEngine.promoteChampionToFront(state, 0))
        assertSame(state, GameEngine.promoteChampionToFront(state, -1))
        assertSame(state, GameEngine.promoteChampionToFront(state, 9))
    }
}
