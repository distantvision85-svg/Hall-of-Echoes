package com.hallofechoes.game.engine

import org.junit.Assert.*
import org.junit.Test

class GameEngineTest {

    private fun testState(): GameState {
        val tiles = listOf(
            DungeonTile(1, 0, TileType.MIRROR),
            DungeonTile(1, 1, TileType.FLOOR),
            DungeonTile(2, 1, TileType.FLOOR),
            DungeonTile(3, 1, TileType.DOOR, doorState = DoorState.CLOSED, doorProgress = 0),
            DungeonTile(4, 1, TileType.FLOOR),
            DungeonTile(1, 2, TileType.PIT, pitOpen = true)
        )
        val mirror = ChampionMirror(
            id = "m_kael",
            x = 1,
            y = 0,
            wallFacing = Direction.SOUTH,
            champion = Champion("c2", "Kael", "Shadowblade", 70, 70, 80, 80, 15, 15)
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
            ),
            mirrors = listOf(mirror)
        )
        val champ = Champion(
            id = "c1", name = "Torin", title = "Iron Vanguard",
            hp = 60, maxHp = 80, stamina = 60, maxStamina = 80, mana = 30, maxMana = 30,
            food = 500, water = 500,
            wounds = setOf(BodyPart.FEET),
            backpack = listOf(
                Item("arm_helm", "Iron Helm", ItemCategory.ARMOR, 2.0f, defensePower = 9, preferredSlot = EquipmentSlot.HEAD),
                Item("food_1", "Waybread", ItemCategory.FOOD, 0.4f, nutrition = 200),
                Item("pot_1", "Vitality Flask", ItemCategory.POTION, 0.5f, healAmount = 25)
            )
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
    fun grimoireContainsSixteenUniqueResolvableSpells() {
        assertEquals(17, RuneMagic.spellBook.size)
        val sequences = RuneMagic.spellBook.map { it.sequence }.toSet()
        assertEquals(17, sequences.size)
        for (spell in RuneMagic.spellBook) {
            val resolved = RuneMagic.resolveSpell(listOf("KAI") + spell.sequence)
            assertNotNull("Spell ${spell.name} must resolve", resolved)
            assertEquals(3, resolved!!.first)
            assertEquals(spell.name, resolved.second.name)
        }
    }

    @Test
    fun potionBrewingRequiresEmptyFlaskAndDrinkingRecyclesFlask() {
        // Without an empty flask, brewing Vitality Draught fails without spending mana
        var s = GameEngine.queueAndCastSpell(testState(), "SOL", listOf("VIT"))
        assertEquals(30, s.champions[0].mana)
        assertTrue(s.messageLog.last().contains("Empty Flask"))

        // Drinking existing Vitality Flask (index 2) heals HP, cures wounds, and leaves an Empty Flask
        s = GameEngine.consumeBackpackItem(s, 0, 2)
        assertEquals(80, s.champions[0].hp)
        assertTrue(s.champions[0].wounds.isEmpty())
        assertTrue(s.champions[0].hasEmptyFlask())

        // Now brew Vitality Draught (VEL = tier 2) -> consumes Empty Flask and produces Potion
        s = GameEngine.queueAndCastSpell(s, "VEL", listOf("VIT"))
        assertFalse(s.champions[0].hasEmptyFlask())
        val brewed = s.champions[0].backpack.last()
        assertEquals(ItemCategory.POTION, brewed.category)
        assertEquals(36, brewed.healAmount)
    }

    @Test
    fun stoneWardVeilOfSightAndFreezeTimeApplyEffectsAndDecay() {
        var s = GameEngine.queueAndCastSpell(testState(), "VEL", listOf("TER"))
        assertEquals(6, s.partyShieldBonus)
        assertEquals(180, s.partyShieldTicks)

        s = GameEngine.queueAndCastSpell(s, "SOL", listOf("UMB", "SIG", "LUX"))
        assertEquals(60, s.trueSightTicks)

        s = GameEngine.queueAndCastSpell(s, "SOL", listOf("TER", "FOR"))
        assertTrue(s.currentLevel.monsters[0].moveCooldownTicks >= 12)

        s = GameEngine.stepTick(s)
        assertEquals(179, s.partyShieldTicks)
        assertEquals(59, s.trueSightTicks)
    }

    @Test
    fun godModePreventsPitDamageAndInfiniteManaCostsZero() {
        var s = GameEngine.updateCheats(testState()) {
            it.copy(godMode = true, infiniteMana = true, boostedXp = true, fullBright = true)
        }
        assertEquals(6, s.effectiveLightLevel())
        s = GameEngine.moveParty(s, Direction.SOUTH)
        assertEquals(60, s.champions[0].hp)

        s = GameEngine.selectRune(s, "SOL")
        s = GameEngine.selectRune(s, "IGN")
        s = GameEngine.castQueuedSpell(s)
        assertEquals(30, s.champions[0].mana)
        assertEquals(300L, s.champions[0].skillXp[SkillClass.WIZARD])
    }

    @Test
    fun equipUnequipConsumeAndDropRoundTrip() {
        var s = GameEngine.equipFromBackpack(testState(), 0, 0)
        assertEquals("Iron Helm", s.champions[0].headArmor?.name)
        assertEquals(9, s.champions[0].totalDefense())

        // Consume Waybread (now at index 0)
        s = GameEngine.consumeBackpackItem(s, 0, 0)
        assertEquals(700, s.champions[0].food)

        // Consume Vitality Flask (now at index 0) -> heals HP, cures wounds, recycles Empty Flask
        s = GameEngine.consumeBackpackItem(s, 0, 0)
        assertEquals(80, s.champions[0].hp)
        assertTrue(s.champions[0].wounds.isEmpty())
        assertEquals(1, s.champions[0].backpack.size)
        assertEquals(ItemCategory.FLASK, s.champions[0].backpack[0].category)

        // Unequip Helm (appended at index 1) and drop onto dungeon floor
        s = GameEngine.unequipToBackpack(s, 0, EquipmentSlot.HEAD)
        assertNull(s.champions[0].headArmor)
        s = GameEngine.dropBackpackItem(s, 0, 1)
        assertEquals(1, s.currentLevel.floorItems.size)
        assertEquals("Iron Helm", s.currentLevel.floorItems[0].item.name)
    }

    @Test
    fun recruitChampionFromMirrorAddsToParty() {
        var s = GameEngine.turnPartyLeft(testState()) // Facing NORTH toward mirror at (1,0)
        assertNotNull(GameEngine.facingMirror(s))
        s = GameEngine.interactAhead(s)
        assertEquals(2, s.champions.size)
        assertEquals("Kael", s.champions[1].name)
        assertNull(GameEngine.facingMirror(s))
    }

    @Test
    fun actionsEmitDeterministicSoundEvents() {
        var s = GameEngine.moveParty(testState(), Direction.EAST)
        assertEquals(SoundEvent.STEP, s.lastSoundEvent)
        assertEquals(1L, s.soundSeq)

        s = GameEngine.selectRune(s, "SOL")
        s = GameEngine.selectRune(s, "IGN")
        s = GameEngine.castQueuedSpell(s)
        assertEquals(SoundEvent.SPELL, s.lastSoundEvent)
        assertEquals(2L, s.soundSeq)
    }

    @Test
    fun saveSerializerRoundTripPreservesCheatsAndEquipment() {
        val original = GameEngine.equipFromBackpack(
            GameEngine.updateCheats(testState()) { it.copy(godMode = true, revealSecrets = true) },
            0, 0
        )
        val raw = SaveSerializer.serialize(original)
        val restored = SaveSerializer.deserialize(raw).getOrThrow()
        assertEquals(original, restored)
    }

    @Test
    fun stairsAndPitDropTransitionBetweenFloorsAndFountainRefreshesParty() {
        val level1 = DungeonLevel(
            levelIndex = 0, name = "Floor 1", width = 4, height = 4,
            tiles = listOf(
                DungeonTile(1, 0, TileType.FOUNTAIN),
                DungeonTile(1, 1, TileType.FLOOR),
                DungeonTile(2, 1, TileType.STAIRS_DOWN),
                DungeonTile(1, 2, TileType.PIT, pitOpen = true)
            )
        )
        val level2 = DungeonLevel(
            levelIndex = 1, name = "Floor 2", width = 4, height = 4,
            tiles = listOf(
                DungeonTile(2, 1, TileType.STAIRS_UP),
                DungeonTile(1, 1, TileType.FLOOR),
                DungeonTile(1, 2, TileType.FLOOR)
            ),
            floorItems = listOf(
                FloorItem(Item("relic_echo_crown", "Crown of Echoes", ItemCategory.MISC, 1.0f), x = 1, y = 2)
            )
        )
        val champ = Champion("c1", "Torin", "Vanguard", hp = 50, maxHp = 80, stamina = 80, maxStamina = 80, mana = 20, maxMana = 20, water = 200)
        var s = GameState(partyX = 1, partyY = 1, partyFacing = Direction.NORTH, champions = listOf(champ), levels = listOf(level1, level2))

        // Drink from Fountain at (1,0)
        assertTrue(GameEngine.facingFountain(s))
        s = GameEngine.interactAhead(s)
        assertEquals(1024, s.champions[0].water)
        assertEquals(60, s.champions[0].hp)

        // Descend STAIRS_DOWN at (2,1) -> Floor 2 STAIRS_UP (2,1)
        s = GameEngine.moveParty(s, Direction.EAST)
        assertEquals(1, s.currentLevelIndex)
        assertEquals(2, s.partyX)

        // Step off stairs, then ascend back to Floor 1
        s = GameEngine.moveParty(s, Direction.WEST)
        s = GameEngine.moveParty(s, Direction.EAST)
        assertEquals(0, s.currentLevelIndex)

        // Drop through PIT at (1,2) -> lands on Floor 2 at (1,2), then claim Crown of Echoes
        s = GameEngine.moveParty(s, Direction.WEST)
        s = GameEngine.moveParty(s, Direction.SOUTH)
        assertEquals(1, s.currentLevelIndex)
        assertEquals(1, s.partyX)
        assertEquals(2, s.partyY)
        assertFalse(s.hasWon)

        s = GameEngine.interactAhead(s)
        assertTrue(s.hasWon)
    }

    @Test
    fun automapRevealsVisitedTilesAndPersistsThroughSerialization() {
        var s = GameEngine.revealAroundParty(testState())
        assertTrue("1,1" in s.visitedTiles[0].orEmpty())
        assertTrue("2,1" in s.visitedTiles[0].orEmpty())

        s = GameEngine.moveParty(s, Direction.EAST)
        assertTrue("3,1" in s.visitedTiles[0].orEmpty())

        val restored = SaveSerializer.deserialize(SaveSerializer.serialize(s)).getOrThrow()
        assertEquals(s.visitedTiles, restored.visitedTiles)
    }

    @Test
    fun nonGearCannotBeEquippedAndDeadCasterFallsBackOnPickup() {
        val keyItem = Item("key_iron_crypt", "Iron Crypt Key", ItemCategory.KEY, 0.2f)
        val sword = Item("wpn_sword", "Echo Blade", ItemCategory.WEAPON, 2.0f, attackPower = 12, preferredSlot = EquipmentSlot.RIGHT_HAND)
        val deadChamp = Champion("c1", "Torin", "Vanguard", hp = 0, maxHp = 80, stamina = 80, maxStamina = 80, mana = 10, maxMana = 10, rightHand = sword, backpack = listOf(keyItem))
        val liveChamp = Champion("c2", "Lyra", "Seer", hp = 50, maxHp = 60, stamina = 60, maxStamina = 60, mana = 40, maxMana = 40)
        val level = DungeonLevel(
            levelIndex = 0, name = "Test", width = 3, height = 3,
            tiles = listOf(DungeonTile(1, 1, TileType.FLOOR)),
            floorItems = listOf(FloorItem(Item("pot_test", "Vitality Flask", ItemCategory.POTION, 0.4f, healAmount = 20), x = 1, y = 1))
        )
        var s = GameState(partyX = 1, partyY = 1, activeCasterIndex = 0, champions = listOf(deadChamp, liveChamp), levels = listOf(level))

        // Attempting to equip a KEY must not overwrite RIGHT_HAND weapon
        assertFalse(GameEngine.isEquippable(keyItem))
        s = GameEngine.equipFromBackpack(s, 0, 0)
        assertEquals("wpn_sword", s.champions[0].rightHand?.id)
        assertEquals(1, s.champions[0].backpack.size)

        // Picking up floor loot while activeCasterIndex (0) is dead routes loot to living champion (1)
        s = GameEngine.pickupFloorItem(s)
        assertTrue(s.currentLevel.floorItems.isEmpty())
        assertEquals(1, s.champions[1].backpack.size)
        assertEquals("pot_test", s.champions[1].backpack.first().id)
    }

    @Test
    fun starvationAndTorchBurnWorkAndRespectCheats() {
        val torch = Item("torch_1", "Echo Torch", ItemCategory.TORCH, 1.0f, lightCharge = 50, preferredSlot = EquipmentSlot.LEFT_HAND)
        val champ = Champion("c1", "Torin", "Vanguard", hp = 40, maxHp = 80, stamina = 0, maxStamina = 80, mana = 10, maxMana = 10, food = 0, water = 0, leftHand = torch)
        val level = DungeonLevel(levelIndex = 0, name = "Test", width = 3, height = 3, tiles = listOf(DungeonTile(1, 1, TileType.FLOOR)))

        // Normal tick 180 drains HP when starving & stamina == 0, and burns torch charge
        var s = GameState(tick = 179L, partyX = 1, partyY = 1, champions = listOf(champ), levels = listOf(level))
        s = GameEngine.stepTick(s)
        assertEquals(39, s.champions[0].hp)
        assertEquals(49, s.champions[0].leftHand?.lightCharge)

        // With noSurvivalDecay + fullBright cheats active, neither HP nor torch drains
        var cheated = GameState(
            tick = 179L, partyX = 1, partyY = 1,
            cheats = CheatConfig(noSurvivalDecay = true, fullBright = true),
            champions = listOf(champ), levels = listOf(level)
        )
        cheated = GameEngine.stepTick(cheated)
        assertEquals(40, cheated.champions[0].hp)
        assertEquals(50, cheated.champions[0].leftHand?.lightCharge)
    }

    @Test
    fun elementalAffinitiesAndBiomeSetBonusWork() {
        assertTrue(GameEngine.elementalMultiplier("crawler", DamageElement.FIRE) > 1.2)
        assertTrue(GameEngine.elementalMultiplier("wraith", DamageElement.PHYSICAL) < 0.8)
        assertTrue(GameEngine.elementalProfileText("warden").contains("Arcane"))

        val wpn = Item("wpn_echo", "Echo Falchion", ItemCategory.WEAPON, 2.0f, attackPower = 6, preferredSlot = EquipmentSlot.RIGHT_HAND)
        val arm = Item("arm_ashlar", "Ashlar Jerkin", ItemCategory.ARMOR, 3.0f, defensePower = 4, preferredSlot = EquipmentSlot.TORSO)
        val champ = Champion("c1", "Torin", "Vanguard", hp = 80, maxHp = 80, stamina = 80, maxStamina = 80, mana = 20, maxMana = 20, rightHand = wpn, torsoArmor = arm)
        assertEquals(2 to 2, GameEngine.biomeSetBonus(champ))
    }

    @Test
    fun ironmanPermadeathQuickHealAndSeededAbyssWork() {
        val fallen = Champion("c1", "Torin", "Vanguard", hp = 0, maxHp = 80, stamina = 0, maxStamina = 80, mana = 0, maxMana = 20)
        val lvl = DungeonLevel(0, "Test", 3, 3, listOf(DungeonTile(1, 1, TileType.FLOOR)))
        val iron = GameState(difficulty = DifficultyMode.IRONMAN, champions = listOf(fallen), levels = listOf(lvl))
        val sealed = GameEngine.enforceIronmanPermadeath(iron)
        assertTrue(sealed.ironmanDefeated)

        val pot = Item("pot_heal", "Vitality Flask", ItemCategory.POTION, 0.5f, healAmount = 25)
        val hurt = Champion("c2", "Lyra", "Mystic", hp = 30, maxHp = 80, stamina = 60, maxStamina = 60, mana = 20, maxMana = 20, backpack = listOf(pot))
        val healed = GameEngine.quickHealParty(GameState(champions = listOf(hurt), levels = listOf(lvl)))
        assertEquals(55, healed.champions[0].hp)
        assertTrue(healed.champions[0].backpack.isEmpty())

        val abyssA = GameEngine.createAbyssLevel(seed = 4242L, depth = 1)
        val abyssB = GameEngine.createAbyssLevel(seed = 4242L, depth = 1)
        assertEquals(abyssA.tiles, abyssB.tiles)
        assertEquals(abyssA.monsters.size, 3)
        assertEquals(TileType.STAIRS_UP, abyssA.tileAt(1, 1).type)
        assertEquals(TileType.STAIRS_DOWN, abyssA.tileAt(10, 8).type)
    }

    @Test
    fun saveMigrationAndMultiFloorSoakTest() {
        val lvl = GameEngine.createAbyssLevel(seed = 9001L, depth = 1)
        val hero = Champion("c1", "Torin", "Vanguard", hp = 85, maxHp = 85, stamina = 80, maxStamina = 80, mana = 30, maxMana = 30)
        var state = GameState(partyX = 1, partyY = 1, champions = listOf(hero), levels = listOf(lvl))
        val serialized = SaveSerializer.serialize(state)
        val restored = SaveSerializer.deserialize(serialized).getOrThrow()
        assertEquals(state.partyX, restored.partyX)
        assertFalse(restored.ironmanDefeated)

        // 100-tick simulation soak test + Abyss depths 1..3 verification
        for (i in 0 until 100) {
            state = GameEngine.enforceIronmanPermadeath(GameEngine.stepTick(state))
        }
        assertEquals(100L, state.tick)
        for (d in 1..3) {
            val abyss = GameEngine.createAbyssLevel(seed = 777L, depth = d)
            assertEquals("Echoing Abyss — Depth $d", abyss.name)
            assertEquals(120, abyss.tiles.size)
        }
    }

    @Test
    fun abyssStairsDownAutoGeneratesNextDepthAndDroneCycles() {
        val abyss1 = GameEngine.createAbyssLevel(seed = 1234L, depth = 1)
        val fillerLevels = List(5) { idx ->
            DungeonLevel(idx, "Floor ${idx + 1}", 12, 10, abyss1.tiles)
        } + abyss1
        val hero = Champion("c1", "Torin", "Vanguard", hp = 85, maxHp = 85, stamina = 80, maxStamina = 80, mana = 30, maxMana = 30)
        // Place party on whichever passable neighbor leads onto STAIRS_DOWN at (10, 8)
        val fromWest = abyss1.tileAt(9, 8).isPassable()
        val startX = if (fromWest) 9 else 10
        val startY = if (fromWest) 8 else 7
        val moveDir = if (fromWest) Direction.EAST else Direction.SOUTH
        val stateAtStairs = GameState(
            partyX = startX,
            partyY = startY,
            partyFacing = moveDir,
            currentLevelIndex = 5,
            champions = listOf(hero),
            levels = fillerLevels
        )
        val descended = GameEngine.moveParty(stateAtStairs, moveDir)
        assertEquals(6, descended.currentLevelIndex)
        assertEquals(7, descended.levels.size)
        assertEquals("Echoing Abyss — Depth 2", descended.currentLevel.name)
        assertEquals(1, descended.partyX)
        assertEquals(1, descended.partyY)
        assertEquals(
            com.hallofechoes.game.audio.SoundEngine.biomeDroneFrequencyHz(0),
            com.hallofechoes.game.audio.SoundEngine.biomeDroneFrequencyHz(5),
            0.001
        )
    }
}
