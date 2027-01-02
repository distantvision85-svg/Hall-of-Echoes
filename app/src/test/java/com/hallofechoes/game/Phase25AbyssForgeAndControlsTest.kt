package com.hallofechoes.game

import com.hallofechoes.game.engine.*
import org.junit.Assert.*
import org.junit.Test

class Phase25AbyssForgeAndControlsTest {

    private fun sampleState(): GameState {
        val level = GameEngine.createAbyssLevel(seed = 1L, depth = 1)
        val hero = Champion(
            id = "c1",
            name = "Aric",
            title = "Vanguard",
            hp = 100,
            maxHp = 100,
            stamina = 100,
            maxStamina = 100,
            mana = 40,
            maxMana = 40
        )
        return GameState(
            levels = listOf(level),
            currentLevelIndex = 0,
            partyX = 1,
            partyY = 1,
            partyFacing = Direction.EAST,
            champions = listOf(hero)
        )
    }

    @Test
    fun abyssEveryFifthDepthSpawnsAbyssWardenAndRelicDrop() {
        val depth5 = GameEngine.createAbyssLevel(seed = 77L, depth = 5)
        assertEquals(9, depth5.levelIndex)
        assertTrue(depth5.monsters.any { it.kind == "warden" && it.name.contains("Abyss Warden") })
        assertTrue(depth5.floorItems.any { it.item.upgradeLevel == 1 && it.item.name.contains("+1") })

        val depth10 = GameEngine.createAbyssLevel(seed = 77L, depth = 10)
        assertTrue(depth10.monsters.any { it.kind == "warden" })
        assertTrue(depth10.floorItems.any { it.item.upgradeLevel == 2 && it.item.category == ItemCategory.ARMOR })
    }

    @Test
    fun deepestAbyssFloorAndAbyssFeatsTrackAndUnlock() {
        val base = sampleState()
        val floor10State = base.copy(currentLevelIndex = 9)
        val (rec10, feats10) = GameEngine.evaluateFeats(RunRecords(), floor10State)
        assertEquals(10, rec10.deepestAbyssFloor)
        assertTrue(feats10.any { it.id == "abyss_delver" })
        assertFalse("abyss_conqueror" in rec10.unlockedFeats)

        val floor20State = base.copy(currentLevelIndex = 19)
        val (rec20, feats20) = GameEngine.evaluateFeats(rec10, floor20State)
        assertEquals(20, rec20.deepestAbyssFloor)
        assertTrue(feats20.any { it.id == "abyss_conqueror" })
    }

    @Test
    fun forgeUpgradeEquippedFusesSpareGearUpToPlusThree() {
        val base = sampleState()
        val sword = Item(
            id = "test_sword",
            name = "Iron Blade",
            category = ItemCategory.WEAPON,
            weightKg = 2.0f,
            attackPower = 10,
            preferredSlot = EquipmentSlot.RIGHT_HAND
        )
        val spares = (1..4).map { idx ->
            Item(
                id = "spare_$idx",
                name = "Spare Dagger $idx",
                category = ItemCategory.WEAPON,
                weightKg = 1.0f,
                attackPower = 4,
                preferredSlot = EquipmentSlot.RIGHT_HAND
            )
        }
        val champ = base.champions.first().copy(
            rightHand = sword,
            backpack = spares
        )
        var state = base.copy(champions = listOf(champ) + base.champions.drop(1))
        assertTrue(GameEngine.canForgeUpgrade(state.champions.first(), EquipmentSlot.RIGHT_HAND))

        state = GameEngine.forgeUpgradeEquipped(state, 0, EquipmentSlot.RIGHT_HAND)
        val plus1 = state.champions.first().equippedItem(EquipmentSlot.RIGHT_HAND)!!
        assertEquals(1, plus1.upgradeLevel)
        assertEquals(12, plus1.attackPower)
        assertEquals("Iron Blade +1", plus1.name)
        assertEquals(3, state.champions.first().backpack.size)

        state = GameEngine.forgeUpgradeEquipped(state, 0, EquipmentSlot.RIGHT_HAND)
        state = GameEngine.forgeUpgradeEquipped(state, 0, EquipmentSlot.RIGHT_HAND)
        val plus3 = state.champions.first().equippedItem(EquipmentSlot.RIGHT_HAND)!!
        assertEquals(3, plus3.upgradeLevel)
        assertEquals(16, plus3.attackPower)
        assertEquals("Iron Blade +3", plus3.name)
        assertFalse(GameEngine.canForgeUpgrade(state.champions.first(), EquipmentSlot.RIGHT_HAND))
    }
}
