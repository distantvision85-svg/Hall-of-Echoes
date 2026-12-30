package com.hallofechoes.game.engine

import org.junit.Assert.*
import org.junit.Test

class GameEngineTest {

    private fun testState(): GameState {
        val tiles = listOf(
            DungeonTile(1, 1, TileType.FLOOR),
            DungeonTile(2, 1, TileType.FLOOR),
            DungeonTile(3, 1, TileType.DOOR, doorState = DoorState.CLOSED, doorProgress = 0),
            DungeonTile(4, 1, TileType.FLOOR),
            DungeonTile(1, 2, TileType.PIT, pitOpen = true)
        )
        val level = DungeonLevel(
            levelIndex = 0,
            name = "Test Hall",
            width = 6,
            height = 4,
            tiles = tiles,
            actuators = listOf(
                Actuator(
                    id = "plate_1",
                    x = 2,
                    y = 1,
                    trigger = ActuatorTrigger.PARTY_STEP,
                    action = ActuatorAction.OPEN_DOOR,
                    targetX = 3,
                    targetY = 1
                )
            ),
            monsters = listOf(
                Monster("m1", "sentinel", "Hollow Sentinel", x = 4, y = 1, hp = 30, maxHp = 30, attackDamage = 10)
            )
        )
        val champ = Champion(
            id = "c1", name = "Torin", title = "Iron Vanguard",
            hp = 80, maxHp = 80, stamina = 80, maxStamina = 80, mana = 30, maxMana = 30
        )
        return GameState(partyX = 1, partyY = 1, partyFacing = Direction.EAST, champions = listOf(champ), levels = listOf(level))
    }

    @Test
    fun directionTurnsAreInvertible() {
        for (d in Direction.entries) {
            assertEquals(d, d.turnLeft().turnRight())
            assertEquals(d, d.turnRight().turnLeft())
            assertEquals(d, d.opposite().opposite())
        }
    }

    @Test
    fun pressurePlateOpensDoorOverFourTicks() {
        var s = GameEngine.moveParty(testState(), Direction.EAST)
        assertEquals(2, s.partyX)
        assertEquals(DoorState.OPENING, s.currentLevel.tileAt(3, 1).doorState)
        repeat(4) { s = GameEngine.stepTick(s) }
        assertEquals(DoorState.OPEN, s.currentLevel.tileAt(3, 1).doorState)
        assertTrue(s.currentLevel.tileAt(3, 1).isPassable())
    }

    @Test
    fun runeSpellCastsLightAndGrantsWizardXp() {
        var s = testState()
        s = GameEngine.selectRune(s, "SOL")
        s = GameEngine.selectRune(s, "IGN")
        s = GameEngine.castQueuedSpell(s)
        assertEquals(1, s.magicalLightLevel)
        assertTrue(s.champions[0].mana < 30)
        assertTrue((s.champions[0].skillXp[SkillClass.WIZARD] ?: 0L) > 0L)
    }

    @Test
    fun godModePreventsPitDamageAndInfiniteManaCostsZero() {
        var s = GameEngine.updateCheats(testState()) {
            it.copy(godMode = true, infiniteMana = true, boostedXp = true, fullBright = true)
        }
        assertEquals(6, s.effectiveLightLevel())
        s = GameEngine.moveParty(s, Direction.SOUTH) // Step into open pit
        assertEquals(80, s.champions[0].hp)

        s = GameEngine.selectRune(s, "SOL")
        s = GameEngine.selectRune(s, "IGN")
        s = GameEngine.castQueuedSpell(s)
        assertEquals(30, s.champions[0].mana)
        assertEquals(300L, s.champions[0].skillXp[SkillClass.WIZARD])
    }

    @Test
    fun skeletonKeyOpensClosedDoorOnInteract() {
        var s = GameEngine.moveParty(testState(), Direction.EAST)
        // Reset door closed to test direct skeletonKey tap
        s = s.copy(
            cheats = CheatConfig(skeletonKey = true),
            levels = listOf(s.currentLevel.copy(
                tiles = s.currentLevel.tiles.map {
                    if (it.x == 3 && it.y == 1) it.copy(doorState = DoorState.CLOSED, doorProgress = 0) else it
                }
            ))
        )
        s = GameEngine.interactAhead(s)
        assertEquals(DoorState.OPENING, s.currentLevel.tileAt(3, 1).doorState)
    }

    @Test
    fun saveSerializerRoundTripPreservesCheatsAndState() {
        val original = GameEngine.updateCheats(testState()) { it.copy(godMode = true, revealSecrets = true) }
        val raw = SaveSerializer.serialize(original)
        val restored = SaveSerializer.deserialize(raw).getOrThrow()
        assertEquals(original, restored)
    }
}
