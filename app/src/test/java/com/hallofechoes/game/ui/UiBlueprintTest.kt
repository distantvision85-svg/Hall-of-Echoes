package com.hallofechoes.game.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UiBlueprintTest {
    @Test
    fun declarativeBlueprintAssetLoadsAndEnforcesErgonomicBudgets() {
        val assetFile = File("src/main/assets/blueprints/hall_of_echoes_blueprint.json")
        assertTrue("Expected blueprint asset at ${assetFile.absolutePath}", assetFile.exists())

        val spec = UiBlueprintLoader.parseSpec(assetFile.readText())
        val resolved = UiBlueprintLoader.resolve(spec)

        assertEquals(5, resolved.biomes.size)
        assertEquals(BiomeStyle.ASHLAR, resolved.biomeForLevel(0).style)
        assertEquals(BiomeStyle.CRYPT, resolved.biomeForLevel(1).style)
        assertEquals(BiomeStyle.AQUEDUCT, resolved.biomeForLevel(2).style)
        assertEquals(BiomeStyle.CLOCKWORK, resolved.biomeForLevel(3).style)
        assertEquals(BiomeStyle.SANCTUM, resolved.biomeForLevel(4).style)

        assertTrue("Touch target must be >= 48dp", resolved.layout.minTouchTargetDp >= 48)
        assertTrue("Control gap must be >= 6dp", resolved.layout.minControlGapDp >= 6)
        assertTrue("Max controls per row must be <= 5", resolved.layout.maxControlsPerRow <= 5)
        assertTrue("Particle budget must be <= 32", resolved.layout.maxParticles <= 32)
    }
}
