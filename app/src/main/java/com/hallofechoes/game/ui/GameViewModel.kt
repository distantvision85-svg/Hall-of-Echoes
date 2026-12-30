package com.hallofechoes.game.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hallofechoes.game.engine.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val json = Json { ignoreUnknownKeys = true }
    private val saveFile = File(application.filesDir, "hall_of_echoes_slot_01.json")

    private val _state = MutableStateFlow(loadInitialState(application))
    val state: StateFlow<GameState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(166L)
                _state.update { GameEngine.stepTick(it) }
            }
        }
    }

    fun moveForward() = _state.update { GameEngine.moveParty(it, it.partyFacing) }
    fun moveBackward() = _state.update { GameEngine.moveParty(it, it.partyFacing.opposite()) }
    fun strafeLeft() = _state.update { GameEngine.moveParty(it, it.partyFacing.turnLeft()) }
    fun strafeRight() = _state.update { GameEngine.moveParty(it, it.partyFacing.turnRight()) }
    fun turnLeft() = _state.update { GameEngine.turnPartyLeft(it) }
    fun turnRight() = _state.update { GameEngine.turnPartyRight(it) }
    fun interact() = _state.update { GameEngine.interactAhead(it) }
    fun attack(champIndex: Int) = _state.update { GameEngine.meleeAttack(it, champIndex) }
    fun tapRune(rune: String) = _state.update { GameEngine.selectRune(it, rune) }
    fun clearRunes() = _state.update { GameEngine.clearRunes(it) }
    fun castSpell() = _state.update { GameEngine.castQueuedSpell(it) }
    fun selectCaster(index: Int) = _state.update { it.copy(activeCasterIndex = index) }

    fun updateCheats(transform: (CheatConfig) -> CheatConfig) =
        _state.update { GameEngine.updateCheats(it, transform) }

    fun restorePartyFull() = _state.update { GameEngine.restorePartyFull(it) }

    fun saveGame() {
        runCatching {
            saveFile.writeText(SaveSerializer.serialize(_state.value))
            _state.update { it.copy(messageLog = (it.messageLog + "Game saved offline.").takeLast(6)) }
        }
    }

    private fun loadInitialState(app: Application): GameState {
        if (saveFile.exists()) {
            SaveSerializer.deserialize(saveFile.readText()).getOrNull()?.let { return it }
        }
        val levelJson = app.assets.open("dungeons/level_01_hall_of_echoes.json")
            .bufferedReader().use { it.readText() }
        val level = json.decodeFromString<DungeonLevel>(levelJson)
        val starterParty = listOf(
            Champion(
                id = "echo_1",
                name = "Torin",
                title = "Iron Vanguard",
                hp = 90, maxHp = 90, stamina = 80, maxStamina = 80, mana = 12, maxMana = 12,
                rightHand = Item("wpn_mace", "Runed Mace", ItemCategory.WEAPON, 2.5f, attackPower = 13)
            ),
            Champion(
                id = "echo_2",
                name = "Lyra",
                title = "Arcane Seer",
                hp = 58, maxHp = 58, stamina = 65, maxStamina = 65, mana = 48, maxMana = 48,
                leftHand = Item("torch_1", "Echo Torch", ItemCategory.TORCH, 1.0f, lightCharge = 100)
            )
        )
        return GameState(
            partyX = 1,
            partyY = 1,
            partyFacing = Direction.EAST,
            champions = starterParty,
            levels = listOf(level)
        )
    }
}
