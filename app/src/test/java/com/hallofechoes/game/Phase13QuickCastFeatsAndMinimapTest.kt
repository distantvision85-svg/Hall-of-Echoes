package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class Phase13QuickCastFeatsAndMinimapTest {

    private fun sampleLevel(): DungeonLevel {
        val tiles = mutableListOf<DungeonTile>()
        for (y in 0 until 7) {
            for (x in 0 until 7) {
                val type = when {
                    x == 0 || y == 0 || x == 6 || y == 6 -> TileType.WALL
                    x == 4 && y == 3 -> TileType.DOOR
                    x == 3 && y == 2 -> TileType.STAIRS_DOWN
                    else -> TileType.FLOOR
                }
                tiles.add(
                    DungeonTile(
                        x = x,
                        y = y,
                        type = type,
                        wallInscription = if (x == 0 && y == 3) "Carved Lore" else null
                    )
                )
            }
        }
        return DungeonLevel(
            levelIndex = 0,
            name = "Test Crypt",
            width = 7,
            height = 7,
            tiles = tiles,
            monsters = listOf(
                Monster(
                    id = "m1",
                    name = "Crypt Crawler",
                    kind = "crawler",
                    x = 3,
                    y = 4,
                    hp = 20,
                    maxHp = 20,
                    attackDamage = 5
                )
            )
        )
    }

    private fun sampleState(): GameState {
        val champ = Champion(
            id = "c1",
            name = "Aelric",
            title = "Echo Knight",
            hp = 80,
            maxHp = 80,
            stamina = 70,
            maxStamina = 70,
            mana = 50,
            maxMana = 50
        )
        return GameState(
            partyX = 3,
            partyY = 3,
            partyFacing = Direction.NORTH,
            champions = listOf(champ),
            levels = listOf(sampleLevel()),
            visitedTiles = mapOf(0 to setOf("3,3", "3,2", "4,3", "3,4"))
        )
    }

    @Test
    fun quickCastSlotsCanBeCustomizedAndPersisted() {
        val initial = sampleState()
        val defaults = GameEngine.resolvedQuickCastSlots(initial)
        assertEquals(3, defaults.size)
        assertEquals("Arcane Torch", defaults[0].spellName)
        assertEquals("Cinder Orb", defaults[1].spellName)
        assertEquals("Stone Ward", defaults[2].spellName)

        val pinned = GameEngine.pinQuickCastSpell(initial, 1, "Vi Revival")
        val resolved = GameEngine.resolvedQuickCastSlots(pinned)
        assertEquals("Vi Revival", resolved[1].spellName)
        assertEquals(listOf("VIT", "FLX", "VITL"), resolved[1].sequence)
        assertEquals(12, resolved[1].manaCost)

        val serialized = SaveSerializer.serialize(pinned)
        val restored = SaveSerializer.deserialize(serialized).getOrThrow()
        assertEquals("Vi Revival", restored.quickCastSpells[1])
    }

    @Test
    fun expeditionFeatsUnlockAccuratelyWithoutDuplicates() {
        val base = sampleState().copy(
            tick = 420L,
            hasWon = true,
            newGamePlusCycle = 1,
            monstersSlain = 5,
            monstersDefeatedByKind = mapOf(
                "crawler" to 1,
                "sentinel" to 1,
                "wraith" to 1,
                "golem" to 1,
                "warden" to 1
            ),
            discoveredInscriptions = setOf("0:0,3")
        )
        val (updated, newlyUnlocked) = GameEngine.evaluateFeats(RunRecords(deepestAbyssFloor = 20), base)
        assertEquals(GameEngine.expeditionFeatCatalog.size, newlyUnlocked.size)
        assertEquals(10, updated.unlockedFeats.size)
        assertTrue("first_blood" in updated.unlockedFeats)
        assertTrue("cartographer" in updated.unlockedFeats)
        assertTrue("lorekeeper" in updated.unlockedFeats)
        assertTrue("monster_hunter" in updated.unlockedFeats)
        assertTrue("wardens_bane" in updated.unlockedFeats)
        assertTrue("echoes_eternal" in updated.unlockedFeats)
        assertTrue("iron_party" in updated.unlockedFeats)
        assertTrue("speed_delver" in updated.unlockedFeats)
        assertTrue("abyss_delver" in updated.unlockedFeats)
        assertTrue("abyss_conqueror" in updated.unlockedFeats)

        val (secondRun, secondUnlocked) = GameEngine.evaluateFeats(updated, base)
        assertTrue(secondUnlocked.isEmpty())
        assertEquals(updated.unlockedFeats, secondRun.unlockedFeats)
    }

    @Test
    fun cornerRadarGridRespectsFogOfWarAndMonsterPings() {
        val state = sampleState()
        val cells = GameEngine.radarGrid(state, radius = 2)
        assertEquals(25, cells.size)

        val center = cells.first { it.dx == 0 && it.dy == 0 }
        assertTrue(center.isParty)
        assertTrue(center.explored)
        assertEquals(TileType.FLOOR, center.tileType)

        val monsterCell = cells.first { it.dx == 0 && it.dy == 1 }
        assertTrue(monsterCell.explored)
        assertTrue(monsterCell.hasMonster)

        val unexploredCell = cells.first { it.dx == -2 && it.dy == -2 }
        assertFalse(unexploredCell.explored)
        assertNull(unexploredCell.tileType)
        assertFalse(unexploredCell.hasMonster)
    }
}
