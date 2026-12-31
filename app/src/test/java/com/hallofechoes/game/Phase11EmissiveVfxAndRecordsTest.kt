package com.hallofechoes.game

import com.hallofechoes.game.engine.Champion
import com.hallofechoes.game.engine.Direction
import com.hallofechoes.game.engine.DungeonLevel
import com.hallofechoes.game.engine.DungeonTile
import com.hallofechoes.game.engine.GameEngine
import com.hallofechoes.game.engine.GameState
import com.hallofechoes.game.engine.ImpactVfxKind
import com.hallofechoes.game.engine.RunRecords
import com.hallofechoes.game.engine.SaveSerializer
import com.hallofechoes.game.engine.TileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase11EmissiveVfxAndRecordsTest {

    private fun smallLevel(frontTileType: TileType): DungeonLevel {
        val tiles = mutableListOf<DungeonTile>()
        for (y in 0 until 5) {
            for (x in 0 until 5) {
                val type = when {
                    x == 0 || y == 0 || x == 4 || y == 4 -> TileType.WALL
                    x == 2 && y == 1 -> frontTileType
                    else -> TileType.FLOOR
                }
                tiles.add(DungeonTile(x = x, y = y, type = type))
            }
        }
        return DungeonLevel(
            levelIndex = 0,
            name = "Test Hall",
            width = 5,
            height = 5,
            tiles = tiles
        )
    }

    @Test
    fun itemEmissiveAssetsAreRegisteredAndPresent() {
        val manifestFile = listOf(
            File("src/main/assets/art/asset_manifest.json"),
            File("app/src/main/assets/art/asset_manifest.json")
        ).first { it.exists() }
        val manifestText = manifestFile.readText()
        val assetsRoot = manifestFile.parentFile.parentFile

        listOf(
            "art/items/item_crown_emissive.webp",
            "art/items/item_runeblade_emissive.webp",
            "art/items/item_key_emissive.webp"
        ).forEach { relPath ->
            assertTrue("Missing manifest entry for $relPath", manifestText.contains(relPath))
            val assetFile = File(assetsRoot, relPath)
            assertTrue("Missing emissive file $relPath", assetFile.exists() && assetFile.length() > 100L)
        }
    }

    @Test
    fun fountainAndAltarEmitImpactVfx() {
        val champ = Champion(
            id = "c1",
            name = "Aldric",
            title = "Knight",
            hp = 40,
            maxHp = 80,
            stamina = 50,
            maxStamina = 80,
            mana = 40,
            maxMana = 40
        )
        val fallen = Champion(
            id = "c2",
            name = "Lyra",
            title = "Mage",
            hp = 0,
            maxHp = 60,
            stamina = 0,
            maxStamina = 60,
            mana = 20,
            maxMana = 50
        )

        val fountainState = GameState(
            tick = 15L,
            partyX = 1,
            partyY = 1,
            partyFacing = Direction.EAST,
            champions = listOf(champ),
            levels = listOf(smallLevel(TileType.FOUNTAIN))
        )
        val afterFountain = GameEngine.interactAhead(fountainState)
        assertEquals(ImpactVfxKind.FOUNTAIN, afterFountain.lastVfxKind)
        assertEquals(15L, afterFountain.lastVfxTick)

        val altarState = GameState(
            tick = 22L,
            partyX = 1,
            partyY = 1,
            partyFacing = Direction.EAST,
            champions = listOf(champ, fallen),
            levels = listOf(smallLevel(TileType.ALTAR))
        )
        val afterAltar = GameEngine.interactAhead(altarState)
        assertEquals(ImpactVfxKind.HEAL, afterAltar.lastVfxKind)
        assertEquals(22L, afterAltar.lastVfxTick)
        assertTrue(afterAltar.champions[1].isAlive)
    }

    @Test
    fun runeSpellsEmitExpectedImpactVfxKinds() {
        val caster = Champion(
            id = "c1",
            name = "Lyra",
            title = "Archmage",
            hp = 70,
            maxHp = 70,
            stamina = 70,
            maxStamina = 70,
            mana = 80,
            maxMana = 80
        )
        val base = GameState(
            tick = 40L,
            partyX = 1,
            partyY = 1,
            partyFacing = Direction.EAST,
            champions = listOf(caster),
            levels = listOf(smallLevel(TileType.FLOOR))
        )

        val afterLight = GameEngine.queueAndCastSpell(base, "SOL", listOf("IGN"))
        assertEquals(ImpactVfxKind.LIGHT, afterLight.lastVfxKind)
        assertEquals(40L, afterLight.lastVfxTick)

        val afterFire = GameEngine.queueAndCastSpell(base.copy(tick = 45L), "SOL", listOf("IGN", "FLX"))
        assertEquals(ImpactVfxKind.FIRE, afterFire.lastVfxKind)
        assertEquals(45L, afterFire.lastVfxTick)

        val afterShield = GameEngine.queueAndCastSpell(base.copy(tick = 50L), "SOL", listOf("TER"))
        assertEquals(ImpactVfxKind.SHIELD, afterShield.lastVfxKind)
        assertEquals(50L, afterShield.lastVfxTick)
    }

    @Test
    fun recordVictoryTracksBestExpeditionAndAccumulatesStats() {
        val level = smallLevel(TileType.FLOOR)
        val run1 = GameState(
            tick = 920L,
            hasWon = true,
            monstersSlain = 24,
            newGamePlusCycle = 0,
            levels = listOf(level)
        )
        val rec1 = GameEngine.recordVictory(RunRecords(), run1)
        assertEquals(1, rec1.totalVictories)
        assertEquals(0, rec1.highestNgPlusCycle)
        assertEquals(920L, rec1.bestClearTick)
        assertEquals(24, rec1.totalMonstersSlain)

        val run2 = GameState(
            tick = 640L,
            hasWon = true,
            monstersSlain = 31,
            newGamePlusCycle = 1,
            levels = listOf(level)
        )
        val rec2 = GameEngine.recordVictory(rec1, run2)
        assertEquals(2, rec2.totalVictories)
        assertEquals(1, rec2.highestNgPlusCycle)
        assertEquals(640L, rec2.bestClearTick)
        assertEquals(55, rec2.totalMonstersSlain)
    }

    @Test
    fun saveSerializerPreservesVfxTelemetry() {
        val state = GameState(
            tick = 77L,
            lastVfxKind = ImpactVfxKind.ARCANE,
            lastVfxTick = 76L,
            levels = listOf(smallLevel(TileType.FLOOR))
        )
        val raw = SaveSerializer.serialize(state)
        val restored = SaveSerializer.deserialize(raw).getOrNull()
        assertNotNull(restored)
        assertEquals(ImpactVfxKind.ARCANE, restored!!.lastVfxKind)
        assertEquals(76L, restored.lastVfxTick)
    }
}
