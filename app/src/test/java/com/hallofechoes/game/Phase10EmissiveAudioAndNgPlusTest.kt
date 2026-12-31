package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class Phase10EmissiveAudioAndNgPlusTest {

    private fun testChampion(): Champion = Champion(
        id = "c1",
        name = "Aldric",
        title = "Paladin",
        hp = 40,
        maxHp = 120,
        stamina = 20,
        maxStamina = 100,
        mana = 10,
        maxMana = 60,
        food = 150,
        water = 200,
        poisonTicks = 30,
        wounds = setOf(BodyPart.FEET),
        skillXp = mapOf(
            SkillClass.FIGHTER to 1600L,
            SkillClass.NINJA to 0L,
            SkillClass.PRIEST to 500L,
            SkillClass.WIZARD to 0L
        )
    )

    private fun sampleLevels(): List<DungeonLevel> = listOf(
        DungeonLevel(
            levelIndex = 0,
            name = "Level 1: Hall of Echoes",
            width = 3,
            height = 1,
            tiles = listOf(
                DungeonTile(0, 0, TileType.FLOOR),
                DungeonTile(1, 0, TileType.FLOOR),
                DungeonTile(2, 0, TileType.FLOOR)
            ),
            monsters = listOf(
                Monster(
                    id = "mob_1",
                    kind = "sentinel",
                    name = "Stone Sentinel",
                    x = 2,
                    y = 0,
                    hp = 100,
                    maxHp = 100,
                    attackDamage = 15
                )
            )
        )
    )

    @Test
    fun startNewGamePlusCarriesChampionsRestoresVitalsAndScalesMonsters() {
        val state = GameState(
            currentLevelIndex = 0,
            partyX = 2,
            partyY = 0,
            hasWon = true,
            newGamePlusCycle = 0,
            champions = listOf(testChampion()),
            levels = sampleLevels(),
            discoveredInscriptions = setOf("0:1,0"),
            monstersSlain = 9
        )

        val ng1 = GameEngine.startNewGamePlus(state, sampleLevels())
        assertEquals(1, ng1.newGamePlusCycle)
        assertFalse(ng1.hasWon)
        assertEquals(1, ng1.partyX)
        assertEquals(1, ng1.partyY)
        assertTrue(ng1.discoveredInscriptions.isEmpty())
        assertEquals(0, ng1.monstersSlain)

        val carriedChamp = ng1.champions.first()
        assertEquals(120, carriedChamp.hp)
        assertEquals(100, carriedChamp.stamina)
        assertEquals(60, carriedChamp.mana)
        assertEquals(1000, carriedChamp.food)
        assertEquals(1000, carriedChamp.water)
        assertEquals(0, carriedChamp.poisonTicks)
        assertTrue(carriedChamp.wounds.isEmpty())
        assertEquals(1600L, carriedChamp.skillXp[SkillClass.FIGHTER])

        val scaledMob = ng1.currentLevel.monsters.first()
        assertEquals(135, scaledMob.maxHp)
        assertEquals(135, scaledMob.hp)
        assertEquals(18, scaledMob.attackDamage)

        // Second NG+ cycle scales further (+70% HP, +40% ATK)
        val ng2 = GameEngine.startNewGamePlus(ng1, sampleLevels())
        assertEquals(2, ng2.newGamePlusCycle)
        assertEquals(170, ng2.currentLevel.monsters.first().maxHp)
        assertEquals(21, ng2.currentLevel.monsters.first().attackDamage)
    }

    @Test
    fun claimingCrownEmitsVictorySoundEvent() {
        val crown = Item(
            id = "relic_echo_crown",
            name = "Crown of Echoes",
            category = ItemCategory.MISC,
            weightKg = 1.2f
        )
        val level = DungeonLevel(
            levelIndex = 0,
            name = "Echo Sanctum",
            width = 2,
            height = 1,
            tiles = listOf(DungeonTile(0, 0, TileType.FLOOR), DungeonTile(1, 0, TileType.FLOOR)),
            floorItems = listOf(FloorItem(crown, x = 0, y = 0))
        )
        val state = GameState(
            currentLevelIndex = 0,
            partyX = 0,
            partyY = 0,
            champions = listOf(testChampion()),
            levels = listOf(level)
        )

        val afterPickup = GameEngine.pickupFloorItem(state)
        assertTrue(afterPickup.hasWon)
        assertEquals(SoundEvent.VICTORY, afterPickup.lastSoundEvent)
    }

    @Test
    fun bossPhaseTransitionEmitsBossPhaseSoundEvent() {
        val warden = Monster(
            id = "mob_l5_warden_boss",
            kind = "warden",
            name = "The Echo Warden",
            x = 1,
            y = 0,
            hp = 100,
            maxHp = 180,
            attackDamage = 22,
            bossPhase = 1
        )
        val champ = testChampion().copy(
            strength = 70,
            rightHand = Item("w1", "Sunblade", ItemCategory.WEAPON, 2.5f, attackPower = 30)
        )
        val level = DungeonLevel(
            levelIndex = 0,
            name = "Echo Sanctum",
            width = 2,
            height = 1,
            tiles = listOf(DungeonTile(0, 0, TileType.FLOOR), DungeonTile(1, 0, TileType.FLOOR)),
            monsters = listOf(warden)
        )
        val state = GameState(
            currentLevelIndex = 0,
            partyX = 0,
            partyY = 0,
            partyFacing = Direction.EAST,
            champions = listOf(champ),
            levels = listOf(level)
        )

        val afterHit = GameEngine.performCombatAction(state, 0, CombatAction.SWING)
        assertEquals(2, afterHit.currentLevel.monsters.first().bossPhase)
        assertEquals(SoundEvent.BOSS_PHASE, afterHit.lastSoundEvent)
    }
}
