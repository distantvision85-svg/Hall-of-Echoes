package com.hallofechoes.game.engine

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Deterministic JSON serializer for offline [GameState] save slots.
 *
 * Uses `ignoreUnknownKeys = true` and `encodeDefaults = true` so saves written by earlier
 * schema versions remain forward-compatible when new fields are introduced.
 */
object SaveSerializer {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun serialize(state: GameState): String = json.encodeToString(state)

    fun deserialize(raw: String): Result<GameState> = runCatching {
        val parsed = json.decodeFromString<GameState>(raw)
        require(parsed.levels.isNotEmpty()) { "Save file contains no dungeon levels." }
        require(parsed.currentLevelIndex in parsed.levels.indices) { "Invalid level index." }
        parsed
    }
}
