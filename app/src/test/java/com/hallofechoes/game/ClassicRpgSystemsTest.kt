package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class ClassicRpgSystemsTest {

    private fun testLevel(monsters: List<Monster> = emptyList()): DungeonLevel {
        val tiles = (0 until 5).flatMap { y ->
            (0 until 5).map { x ->
                val isWall = x == 0 || y == 0 || x == 4 || y == 4
                DungeonTile(x, y, if (isWall) TileType.WALL else TileType.FLOOR)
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
    fun rosterContains24UniqueChampions() {
        assertEquals(24, ChampionRoster.ALL_CHAMPIONS.size)
        val uniqueIds = ChampionRoster.ALL_CHAMPIONS.map { it.id }.toSet()
        val uniqueNames = ChampionRoster.ALL_CHAMPIONS.map { it.name.lowercase() }.toSet()
        assertEquals(24, uniqueIds.size)
        assertEquals(24, uniqueNames.size)
    }

    @Test
    fun reincarnateResetsSkillsAndBoostsAttributes() {
        val torin = ChampionRoster.byId("echo_torin")!!
        val reincarnated = ChampionRoster.applyReincarnation(torin)

        assertTrue(reincarnated.reincarnated)
        assertEquals(torin.maxHp + 10, reincarnated.maxHp)
        assertEquals(torin.maxStamina + 8, reincarnated.maxStamina)
        assertEquals(torin.strength + 4, reincarnated.strength)
        assertEquals(torin.antiMagic + 4, reincarnated.antiMagic)
        assertEquals(torin.antiFire + 4, reincarnated.antiFire)
        assertEquals(0L, reincarnated.skillXp.values.sum())
        assertTrue(reincarnated.hiddenSkillXp.isEmpty())
    }

    @Test
    fun combatXpWindowDoublesHiddenSkillXp() {
        val champ = ChampionRoster.byId("echo_torin")!!.copy(hiddenSkillXp = emptyMap(), skillXp = emptyMap())
        val peaceful = champ.awardSkillXp(HiddenSkill.SWING, baseXp = 50L, inCombat = false, boostedCheat = false)
        val combat = champ.awardSkillXp(HiddenSkill.SWING, baseXp = 50L, inCombat = true, boostedCheat = false)

        assertEquals(50L, peaceful.hiddenSkillXp[HiddenSkill.SWING])
        assertEquals(100L, combat.hiddenSkillXp[HiddenSkill.SWING])
        assertEquals(100L, combat.skillXp[SkillClass.FIGHTER])
    }

    @Test
    fun staminaLinkedCarryLimitDropsBelowHalfStamina() {
        val fresh = ChampionRoster.byId("echo_dorn")!!
        val exhausted = fresh.copy(stamina = fresh.maxStamina / 4)

        assertTrue(exhausted.maxCarryKg() < fresh.maxCarryKg())
    }

    @Test
    fun weaponBoundActionPaletteChangesByEquippedWeapon() {
        val unarmed = ChampionRoster.byId("echo_torin")!!.copy(rightHand = null)
        assertEquals(listOf(CombatAction.PUNCH, CombatAction.KICK, CombatAction.WAR_CRY), GameEngine.availableActions(unarmed))

        val maceChamp = ChampionRoster.byId("echo_torin")!!
        assertEquals(listOf(CombatAction.SWING, CombatAction.CHOP, CombatAction.PARRY), GameEngine.availableActions(maceChamp))

        val daggerChamp = ChampionRoster.byId("echo_kael")!!
        assertEquals(listOf(CombatAction.STAB, CombatAction.THROW, CombatAction.PARRY), GameEngine.availableActions(daggerChamp))

        val staffChamp = ChampionRoster.byId("echo_lyra")!!
        assertEquals(listOf(CombatAction.LIGHT, CombatAction.HEAL, CombatAction.FREEZE_LIFE), GameEngine.availableActions(staffChamp))
    }

    @Test
    fun recruitRosterChampionAddsToPartyWithReincarnationOption() {
        val torin = ChampionRoster.byId("echo_torin")!!
        val state = GameState(
            partyX = 1,
            partyY = 1,
            partyFacing = Direction.EAST,
            champions = listOf(torin),
            levels = listOf(testLevel())
        )
        val afterRecruit = GameEngine.recruitRosterChampion(state, "echo_vespera", reincarnate = true)
        assertEquals(2, afterRecruit.champions.size)
        val vespera = afterRecruit.champions.last()
        assertEquals("Vespera", vespera.name)
        assertTrue(vespera.reincarnated)
        assertEquals(0L, vespera.skillXp.values.sum())
    }
}
