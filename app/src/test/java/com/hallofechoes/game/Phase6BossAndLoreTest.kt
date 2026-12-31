package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class Phase6BossAndLoreTest {

    private fun testChampion(attackPower: Int = 50): Champion = Champion(
        id = "champ_test",
        name = "Aldric",
        title = "Paladin",
        hp = 120,
        maxHp = 120,
        stamina = 100,
        maxStamina = 100,
        mana = 60,
        maxMana = 60,
        strength = 70,
        dexterity = 60,
        rightHand = Item(
            id = "wpn_sunblade",
            name = "Sunblade",
            category = ItemCategory.WEAPON,
            weightKg = 2.5f,
            attackPower = attackPower,
            preferredSlot = EquipmentSlot.RIGHT_HAND
        )
    )

    private fun corridorLevel(
        monsters: List<Monster> = emptyList(),
        inscriptionAt: Pair<Int, Int>? = null,
        inscriptionText: String? = null
    ): DungeonLevel {
        val tiles = mutableListOf<DungeonTile>()
        for (y in 0 until 5) {
            for (x in 0 until 7) {
                val isFloor = y == 2 && x in 1..5
                val text = if (inscriptionAt != null && x == inscriptionAt.first && y == inscriptionAt.second) {
                    inscriptionText
                } else null
                tiles.add(
                    DungeonTile(
                        x = x,
                        y = y,
                        type = if (isFloor) TileType.FLOOR else TileType.WALL,
                        wallInscription = text
                    )
                )
            }
        }
        return DungeonLevel(
            levelIndex = 4,
            name = "Test Echo Sanctum",
            width = 7,
            height = 5,
            tiles = tiles,
            monsters = monsters
        )
    }

    @Test
    fun echoWardenEntersPhaseTwoAtHalfHealthAndEnrages() {
        val warden = Monster(
            id = "mob_l5_warden_boss",
            kind = "warden",
            name = "The Echo Warden",
            x = 2,
            y = 2,
            hp = 100,
            maxHp = 180,
            attackDamage = 22,
            baseMoveInterval = 8,
            bossPhase = 1
        )
        val state = GameState(
            currentLevelIndex = 0,
            partyX = 1,
            partyY = 2,
            partyFacing = Direction.EAST,
            champions = listOf(testChampion(attackPower = 30)),
            levels = listOf(corridorLevel(monsters = listOf(warden)))
        )

        val afterHit = GameEngine.performCombatAction(state, 0, CombatAction.SWING)
        val updatedWarden = afterHit.currentLevel.monsters.firstOrNull { it.id == "mob_l5_warden_boss" }
        assertNotNull("Warden should still be alive after first hit", updatedWarden)
        assertEquals("Warden should transition to Phase 2 at <=50% HP", 2, updatedWarden!!.bossPhase)
        assertEquals("Phase 2 Warden should gain +5 attackDamage", 27, updatedWarden.attackDamage)
        assertEquals("Phase 2 Warden should move faster (-2 interval)", 6, updatedWarden.baseMoveInterval)
        assertTrue(
            "Message log should announce Phase II transition",
            afterHit.messageLog.any { it.contains("Phase II") }
        )
    }

    @Test
    fun phaseTwoWardenFiresVenomousResonanceVolley() {
        val warden = Monster(
            id = "mob_l5_warden_boss",
            kind = "warden",
            name = "The Echo Warden",
            x = 4,
            y = 2,
            hp = 70,
            maxHp = 180,
            attackDamage = 27,
            moveCooldownTicks = 0,
            baseMoveInterval = 6,
            rangedAttackCooldownTicks = 0,
            bossPhase = 2
        )
        val state = GameState(
            currentLevelIndex = 0,
            partyX = 1,
            partyY = 2,
            partyFacing = Direction.EAST,
            champions = listOf(testChampion()),
            levels = listOf(corridorLevel(monsters = listOf(warden)))
        )

        val next = GameEngine.stepTick(state)
        val volley = next.projectiles.firstOrNull { !it.fromParty }
        assertNotNull("Phase 2 Warden should fire a ranged projectile", volley)
        assertEquals("Resonance Volley", volley!!.name)
        assertTrue("Phase 2 Resonance Volley should be poisonous", volley.isPoisonous)
        assertEquals(33, volley.power)
    }

    @Test
    fun monstersSlainIncrementsOnMeleeAndProjectileKills() {
        val weakMob1 = Monster(
            id = "mob_1",
            kind = "crawler",
            name = "Crypt Crawler",
            x = 2,
            y = 2,
            hp = 5,
            maxHp = 20,
            attackDamage = 6
        )
        val weakMob2 = Monster(
            id = "mob_2",
            kind = "wraith",
            name = "Echo Wraith",
            x = 4,
            y = 2,
            hp = 10,
            maxHp = 40,
            attackDamage = 10
        )
        val state = GameState(
            currentLevelIndex = 0,
            partyX = 1,
            partyY = 2,
            partyFacing = Direction.EAST,
            champions = listOf(testChampion(attackPower = 30)),
            levels = listOf(corridorLevel(monsters = listOf(weakMob1, weakMob2))),
            projectiles = listOf(
                Projectile(
                    id = "proj_fire",
                    name = "Fireball",
                    x = 3,
                    y = 2,
                    subTile = SubTile.NE,
                    direction = Direction.EAST,
                    power = 40,
                    rangeRemaining = 3,
                    fromParty = true
                )
            )
        )

        val afterMelee = GameEngine.performCombatAction(state, 0, CombatAction.SWING)
        assertEquals(1, afterMelee.monstersSlain)

        val afterTick = GameEngine.stepTick(afterMelee)
        assertEquals(2, afterTick.monstersSlain)
    }

    @Test
    fun facingAndReadingCarvedStoneLorePlaqueRecordsDiscovery() {
        val plaqueText = "THE ECHO SANCTUM — SHATTER THE WARDEN TO CLAIM THE CROWN"
        val state = GameState(
            currentLevelIndex = 0,
            partyX = 2,
            partyY = 2,
            partyFacing = Direction.NORTH,
            champions = listOf(testChampion()),
            levels = listOf(corridorLevel(inscriptionAt = 2 to 1, inscriptionText = plaqueText))
        )

        assertEquals(plaqueText, GameEngine.facingInscription(state))
        val afterRead = GameEngine.interactAhead(state)
        assertTrue(afterRead.discoveredInscriptions.contains("0:2,1"))
        assertTrue(afterRead.messageLog.last().contains(plaqueText))

        // Reading again should not duplicate the set entry
        val afterReadAgain = GameEngine.interactAhead(afterRead)
        assertEquals(1, afterReadAgain.discoveredInscriptions.size)

        // Save/load round-trip preserves Phase 6 fields
        val encoded = SaveSerializer.serialize(afterReadAgain)
        val decoded = SaveSerializer.deserialize(encoded).getOrThrow()
        assertEquals(afterReadAgain.discoveredInscriptions, decoded.discoveredInscriptions)
        assertEquals(plaqueText, decoded.currentLevel.tileAt(2, 1).wallInscription)
    }
}
