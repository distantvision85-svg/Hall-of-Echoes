package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class Phase7CodexAndPlatesTest {

    private fun twoFloorState(discovered: Set<String> = emptySet()): GameState {
        val level0Tiles = listOf(
            DungeonTile(0, 0, TileType.WALL, wallInscription = "FLOOR ONE LORE"),
            DungeonTile(1, 0, TileType.FLOOR),
            DungeonTile(0, 1, TileType.FLOOR),
            DungeonTile(1, 1, TileType.FLOOR)
        )
        val level1Tiles = listOf(
            DungeonTile(0, 0, TileType.WALL, wallInscription = "FLOOR TWO LORE"),
            DungeonTile(1, 0, TileType.FLOOR),
            DungeonTile(0, 1, TileType.FLOOR),
            DungeonTile(1, 1, TileType.FLOOR)
        )
        val level0 = DungeonLevel(
            levelIndex = 0,
            name = "Hall of Echoes",
            width = 2,
            height = 2,
            tiles = level0Tiles,
            actuators = listOf(
                Actuator(
                    id = "plate_1",
                    x = 1,
                    y = 0,
                    trigger = ActuatorTrigger.PARTY_STEP,
                    action = ActuatorAction.OPEN_DOOR,
                    targetX = 1,
                    targetY = 1
                ),
                Actuator(
                    id = "switch_1",
                    x = 0,
                    y = 0,
                    trigger = ActuatorTrigger.WALL_SWITCH,
                    action = ActuatorAction.TOGGLE_DOOR,
                    targetX = 1,
                    targetY = 1
                )
            )
        )
        val level1 = DungeonLevel(
            levelIndex = 1,
            name = "Whispering Crypts",
            width = 2,
            height = 2,
            tiles = level1Tiles,
            actuators = listOf(
                Actuator(
                    id = "weight_1",
                    x = 0,
                    y = 1,
                    trigger = ActuatorTrigger.ITEM_WEIGHT,
                    action = ActuatorAction.OPEN_DOOR,
                    targetX = 1,
                    targetY = 1
                )
            )
        )
        return GameState(
            currentLevelIndex = 0,
            levels = listOf(level0, level1),
            discoveredInscriptions = discovered
        )
    }

    @Test
    fun allLorePlaquesListsAllFloorsAndTracksDiscoveredState() {
        val state = twoFloorState(discovered = setOf("0:0,0"))
        val plaques = GameEngine.allLorePlaques(state)

        assertEquals(2, plaques.size)
        assertTrue("First floor plaque should be discovered", plaques[0].discovered)
        assertEquals("FLOOR ONE LORE", plaques[0].text)
        assertEquals("Hall of Echoes", plaques[0].levelName)

        assertFalse("Second floor plaque should be undiscovered", plaques[1].discovered)
        assertEquals("FLOOR TWO LORE", plaques[1].text)
        assertEquals("Whispering Crypts", plaques[1].levelName)
    }

    @Test
    fun hasPressurePlateAtDetectsStepAndWeightTriggersOnly() {
        val state = twoFloorState()
        val l0 = state.levels[0]
        val l1 = state.levels[1]

        assertTrue("PARTY_STEP actuator should render as pressure plate", GameEngine.hasPressurePlateAt(l0, 1, 0))
        assertFalse("WALL_SWITCH should not render as floor pressure plate", GameEngine.hasPressurePlateAt(l0, 0, 0))
        assertFalse("Empty floor tile should have no pressure plate", GameEngine.hasPressurePlateAt(l0, 1, 1))
        assertTrue("ITEM_WEIGHT actuator should render as pressure plate", GameEngine.hasPressurePlateAt(l1, 0, 1))
    }
}
