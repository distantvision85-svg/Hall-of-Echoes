package com.hallofechoes.game.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hallofechoes.game.audio.SoundEngine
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
    private val appContext = application

    private val soundEngine = SoundEngine()
    private var lastPlayedSoundSeq = 0L

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    @Volatile
    private var isPaused: Boolean = true

    private val _state = MutableStateFlow(loadInitialState(application))
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _saveSlots = MutableStateFlow(readSlotSummaries())
    val saveSlots: StateFlow<List<SaveSlotSummary>> = _saveSlots.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(166L)
                if (!isPaused) {
                    _state.update { GameEngine.stepTick(it) }
                }
            }
        }
        viewModelScope.launch {
            _state.collect { s ->
                if (s.soundSeq > lastPlayedSoundSeq) {
                    lastPlayedSoundSeq = s.soundSeq
                    s.lastSoundEvent?.let { soundEngine.play(it) }
                }
            }
        }
    }

    override fun onCleared() {
        soundEngine.release()
        super.onCleared()
    }

    private fun slotFile(slotNumber: Int): File =
        File(appContext.filesDir, "hall_of_echoes_slot_0${slotNumber.coerceIn(1, 3)}.json")

    fun moveForward() = _state.update { GameEngine.moveParty(it, it.partyFacing) }
    fun moveBackward() = _state.update { GameEngine.moveParty(it, it.partyFacing.opposite()) }
    fun strafeLeft() = _state.update { GameEngine.moveParty(it, it.partyFacing.turnLeft()) }
    fun strafeRight() = _state.update { GameEngine.moveParty(it, it.partyFacing.turnRight()) }
    fun turnLeft() = _state.update { GameEngine.turnPartyLeft(it) }
    fun turnRight() = _state.update { GameEngine.turnPartyRight(it) }
    fun interact() = _state.update { GameEngine.interactAhead(it) }
    fun pickupFloorItem() = _state.update { GameEngine.pickupFloorItem(it) }
    fun attack(champIndex: Int) = _state.update { GameEngine.meleeAttack(it, champIndex) }
    fun tapRune(rune: String) = _state.update { GameEngine.selectRune(it, rune) }
    fun clearRunes() = _state.update { GameEngine.clearRunes(it) }
    fun castSpell() = _state.update { GameEngine.castQueuedSpell(it) }
    fun queueSpellRunes(powerRune: String, sequence: List<String>) =
        _state.update { GameEngine.queueSpellRunes(it, powerRune, sequence) }
    fun queueAndCastSpell(powerRune: String, sequence: List<String>) =
        _state.update { GameEngine.queueAndCastSpell(it, powerRune, sequence) }
    fun selectCaster(index: Int) = _state.update { it.copy(activeCasterIndex = index) }
    fun toggleSleep() = _state.update { GameEngine.toggleSleep(it) }
    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        soundEngine.isMuted = next
    }

    fun equipFromBackpack(champIndex: Int, backpackIndex: Int) =
        _state.update { GameEngine.equipFromBackpack(it, champIndex, backpackIndex) }

    fun unequipToBackpack(champIndex: Int, slot: EquipmentSlot) =
        _state.update { GameEngine.unequipToBackpack(it, champIndex, slot) }

    fun consumeBackpackItem(champIndex: Int, backpackIndex: Int) =
        _state.update { GameEngine.consumeBackpackItem(it, champIndex, backpackIndex) }

    fun dropBackpackItem(champIndex: Int, backpackIndex: Int) =
        _state.update { GameEngine.dropBackpackItem(it, champIndex, backpackIndex) }

    fun updateCheats(transform: (CheatConfig) -> CheatConfig) =
        _state.update { GameEngine.updateCheats(it, transform) }

    fun restorePartyFull() = _state.update { GameEngine.restorePartyFull(it) }

    fun saveToSlot(slotNumber: Int = 1) {
        runCatching {
            slotFile(slotNumber).writeText(SaveSerializer.serialize(_state.value))
            _saveSlots.value = readSlotSummaries()
            _state.update { it.copy(messageLog = (it.messageLog + "Saved to Slot $slotNumber.").takeLast(6)) }
        }
    }

    fun loadFromSlot(slotNumber: Int = 1) {
        val file = slotFile(slotNumber)
        if (!file.exists()) return
        SaveSerializer.deserialize(file.readText()).getOrNull()?.let { loaded ->
            _state.value = GameEngine.revealAroundParty(loaded)
        }
    }

    fun deleteSlot(slotNumber: Int) {
        runCatching {
            slotFile(slotNumber).delete()
            _saveSlots.value = readSlotSummaries()
        }
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
    }

    fun continueLatestSave() {
        val latest = _saveSlots.value.filter { it.exists }.maxByOrNull { it.tick }
        if (latest != null) {
            loadFromSlot(latest.slotNumber)
        }
    }

    fun startNewExpedition() {
        _state.value = createFreshExpedition(appContext)
    }

    private fun readSlotSummaries(): List<SaveSlotSummary> = (1..3).map { num ->
        val file = slotFile(num)
        if (!file.exists()) {
            SaveSlotSummary(slotNumber = num, exists = false)
        } else {
            val parsed = runCatching { SaveSerializer.deserialize(file.readText()).getOrNull() }.getOrNull()
            if (parsed != null) {
                SaveSlotSummary(
                    slotNumber = num,
                    exists = true,
                    floorName = parsed.currentLevel.name,
                    partySize = parsed.champions.size,
                    tick = parsed.tick
                )
            } else {
                SaveSlotSummary(slotNumber = num, exists = false)
            }
        }
    }

    private fun loadInitialState(app: Application): GameState {
        val slot1 = slotFile(1)
        if (slot1.exists()) {
            SaveSerializer.deserialize(slot1.readText()).getOrNull()?.let {
                return GameEngine.revealAroundParty(it)
            }
        }
        return createFreshExpedition(app)
    }

    private fun createFreshExpedition(app: Application): GameState {
        val levelFiles = listOf(
            "dungeons/level_01_hall_of_echoes.json",
            "dungeons/level_02_whispering_crypts.json",
            "dungeons/level_03_sunken_aqueduct.json",
            "dungeons/level_04_clockwork_vault.json",
            "dungeons/level_05_echo_sanctum.json"
        )
        val loadedLevels = levelFiles.map { assetPath ->
            val raw = app.assets.open(assetPath).bufferedReader().use { it.readText() }
            json.decodeFromString<DungeonLevel>(raw)
        }
        val starterParty = listOf(
            Champion(
                id = "echo_1",
                name = "Torin",
                title = "Iron Vanguard",
                hp = 90, maxHp = 90, stamina = 80, maxStamina = 80, mana = 12, maxMana = 12,
                torsoArmor = Item("arm_leather", "Worn Jerkin", ItemCategory.ARMOR, 3.0f, defensePower = 6, preferredSlot = EquipmentSlot.TORSO),
                rightHand = Item("wpn_mace", "Runed Mace", ItemCategory.WEAPON, 2.5f, attackPower = 13, preferredSlot = EquipmentSlot.RIGHT_HAND),
                backpack = listOf(
                    Item("food_bread", "Waybread", ItemCategory.FOOD, 0.4f, nutrition = 240),
                    Item("water_skin", "Waterskin", ItemCategory.WATER, 0.6f, hydration = 300)
                )
            ),
            Champion(
                id = "echo_2",
                name = "Lyra",
                title = "Arcane Seer",
                hp = 58, maxHp = 58, stamina = 65, maxStamina = 65, mana = 48, maxMana = 48,
                leftHand = Item("torch_1", "Echo Torch", ItemCategory.TORCH, 1.0f, lightCharge = 100, preferredSlot = EquipmentSlot.LEFT_HAND),
                backpack = listOf(
                    Item("pot_heal", "Vitality Flask", ItemCategory.POTION, 0.5f, healAmount = 35),
                    Item("flask_empty_1", "Empty Flask", ItemCategory.FLASK, 0.2f),
                    Item("flask_empty_2", "Empty Flask", ItemCategory.FLASK, 0.2f)
                )
            )
        )
        return GameEngine.revealAroundParty(
            GameState(
                partyX = 1,
                partyY = 1,
                partyFacing = Direction.EAST,
                champions = starterParty,
                levels = loadedLevels
            )
        )
    }
}
