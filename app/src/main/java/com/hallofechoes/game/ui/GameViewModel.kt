package com.hallofechoes.game.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hallofechoes.game.BuildConfig
import com.hallofechoes.game.audio.SoundEngine
import com.hallofechoes.game.engine.*
import com.hallofechoes.game.update.AppUpdater
import com.hallofechoes.game.update.InstallLaunchResult
import com.hallofechoes.game.update.UpdateStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Central state holder connecting the pure immutable [GameEngine] to Jetpack Compose UI,
 * procedural [SoundEngine], local `filesDir` save slots, `SharedPreferences` settings, and
 * [AppUpdater].
 *
 * Simulation invariants:
 * - Drives a 6 Hz (~166 ms) tick coroutine while unpaused.
 * - Writes save slots and run records atomically (`.tmp` + rename) on `Dispatchers.IO`.
 * - Auto-saves to Slot 1 on floor transitions when `autoSaveEnabled` is active.
 * - Performs a quiet startup GitHub Releases check when `autoCheckUpdates` is enabled.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val json = Json { ignoreUnknownKeys = true }
    private val appContext = application

    private val prefs = appContext.getSharedPreferences("hall_of_echoes_prefs", Context.MODE_PRIVATE)
    private val soundEngine = SoundEngine()
    private var lastPlayedSoundSeq = 0L
    @Volatile
    private var ironmanSlotPurged = false
    private var lastAmbienceLevel = -1
    private var lastAmbienceActive = false
    private var lastFeatEvalTick = -1L
    private var lastFeatLevel = -1
    private var lastFeatKills = -1

    private val _isMuted = MutableStateFlow(prefs.getBoolean("is_muted", false))
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _sfxVolume = MutableStateFlow(prefs.getFloat("sfx_volume", 1.0f).coerceIn(0f, 1f))
    val sfxVolume: StateFlow<Float> = _sfxVolume.asStateFlow()

    private val _ambienceVolume = MutableStateFlow(prefs.getFloat("ambience_volume", 0.75f).coerceIn(0f, 1f))
    val ambienceVolume: StateFlow<Float> = _ambienceVolume.asStateFlow()

    @Volatile
    private var isPaused: Boolean = true

    private val _state = MutableStateFlow(loadInitialState(application))
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _saveSlots = MutableStateFlow(readSlotSummaries())
    val saveSlots: StateFlow<List<SaveSlotSummary>> = _saveSlots.asStateFlow()

    private val _runRecords = MutableStateFlow(readRunRecords())
    val runRecords: StateFlow<RunRecords> = _runRecords.asStateFlow()

    private val _latestFeatToast = MutableStateFlow<String?>(null)
    val latestFeatToast: StateFlow<String?> = _latestFeatToast.asStateFlow()

    private val _showCornerMinimap = MutableStateFlow(prefs.getBoolean("show_corner_minimap", true))
    val showCornerMinimap: StateFlow<Boolean> = _showCornerMinimap.asStateFlow()

    private val _swipeToTurnEnabled = MutableStateFlow(prefs.getBoolean("swipe_to_turn", true))
    val swipeToTurnEnabled: StateFlow<Boolean> = _swipeToTurnEnabled.asStateFlow()

    private val _invertSwipeTurn = MutableStateFlow(prefs.getBoolean("invert_swipe_turn", false))
    val invertSwipeTurn: StateFlow<Boolean> = _invertSwipeTurn.asStateFlow()

    private val _hapticsEnabled = MutableStateFlow(prefs.getBoolean("haptics_enabled", true))
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _keepScreenOn = MutableStateFlow(prefs.getBoolean("keep_screen_on", true))
    val keepScreenOn: StateFlow<Boolean> = _keepScreenOn.asStateFlow()

    private val _autoSaveEnabled = MutableStateFlow(prefs.getBoolean("auto_save_enabled", true))
    val autoSaveEnabled: StateFlow<Boolean> = _autoSaveEnabled.asStateFlow()

    private val _autoCheckUpdates = MutableStateFlow(prefs.getBoolean("auto_check_updates", true))
    val autoCheckUpdates: StateFlow<Boolean> = _autoCheckUpdates.asStateFlow()

    private val _updateStatus = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val updateStatus: StateFlow<UpdateStatus> = _updateStatus.asStateFlow()

    private var lastAutoSavedFloor = _state.value.currentLevelIndex

    @Volatile
    private var recordedVictoryForCurrentRun: Boolean = _state.value.hasWon

    init {
        soundEngine.isMuted = _isMuted.value
        soundEngine.sfxVolume = _sfxVolume.value
        soundEngine.ambienceVolume = _ambienceVolume.value
        if (_autoCheckUpdates.value) {
            checkForUpdates(silentIfOffline = true)
        }
        viewModelScope.launch {
            while (isActive) {
                delay(166L)
                if (!isPaused) {
                    _state.update { GameEngine.enforceIronmanPermadeath(GameEngine.stepTick(it)) }
                }
            }
        }
        viewModelScope.launch {
            _state.collect { s ->
                if (s.soundSeq > lastPlayedSoundSeq) {
                    lastPlayedSoundSeq = s.soundSeq
                    s.lastSoundEvent?.let { soundEngine.play(it) }
                }
                if (s.ironmanDefeated && !ironmanSlotPurged) {
                    ironmanSlotPurged = true
                    viewModelScope.launch(Dispatchers.IO) {
                        runCatching {
                            val s1 = slotFile(1)
                            if (s1.exists()) {
                                s1.delete()
                                _saveSlots.value = readSlotSummaries()
                            }
                        }
                    }
                }
                if (_autoSaveEnabled.value && s.currentLevelIndex != lastAutoSavedFloor && s.champions.any { it.isAlive }) {
                    lastAutoSavedFloor = s.currentLevelIndex
                    saveToSlot(1)
                }
                val wantAmbience = !isPaused && !s.isSleeping
                if (s.currentLevelIndex != lastAmbienceLevel || wantAmbience != lastAmbienceActive) {
                    lastAmbienceLevel = s.currentLevelIndex
                    lastAmbienceActive = wantAmbience
                    soundEngine.updateBiomeAmbience(
                        levelIndex = s.currentLevelIndex,
                        active = wantAmbience
                    )
                }
                if (s.hasWon && !recordedVictoryForCurrentRun) {
                    recordedVictoryForCurrentRun = true
                    val prevFeats = _runRecords.value.unlockedFeats
                    val updated = GameEngine.recordVictory(_runRecords.value, s)
                    _runRecords.value = updated
                    writeRunRecordsAsync(updated)
                    val firstNew = GameEngine.expeditionFeatCatalog.firstOrNull {
                        it.id in updated.unlockedFeats && it.id !in prevFeats
                    }
                    if (firstNew != null) {
                        _latestFeatToast.value = "Feat Unlocked: ${firstNew.title}"
                    }
                } else if (
                    s.tick != lastFeatEvalTick &&
                    (s.tick % 6L == 0L || s.currentLevelIndex != lastFeatLevel || s.monstersSlain != lastFeatKills)
                ) {
                    lastFeatEvalTick = s.tick
                    lastFeatLevel = s.currentLevelIndex
                    lastFeatKills = s.monstersSlain
                    val (featUpdated, newlyUnlocked) = GameEngine.evaluateFeats(_runRecords.value, s)
                    if (featUpdated != _runRecords.value) {
                        _runRecords.value = featUpdated
                        writeRunRecordsAsync(featUpdated)
                    }
                    if (newlyUnlocked.isNotEmpty()) {
                        _latestFeatToast.value = "Feat Unlocked: ${newlyUnlocked.first().title}"
                    }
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

    private fun recordsFile(): File =
        File(appContext.filesDir, "hall_of_echoes_records.json")

    private fun readRunRecords(): RunRecords = runCatching {
        val f = recordsFile()
        if (f.exists()) json.decodeFromString<RunRecords>(f.readText()) else RunRecords()
    }.getOrDefault(RunRecords())

    private fun atomicWriteText(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content)
        if (!tmp.renameTo(target)) {
            target.writeText(content)
            tmp.delete()
        }
    }

    private fun writeRunRecordsAsync(records: RunRecords) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                atomicWriteText(recordsFile(), json.encodeToString(RunRecords.serializer(), records))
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
    fun pickupFloorItem() = _state.update { GameEngine.pickupFloorItem(it) }
    fun attack(champIndex: Int) = _state.update { GameEngine.meleeAttack(it, champIndex) }
    fun performCombatAction(champIndex: Int, action: CombatAction) =
        _state.update { GameEngine.performCombatAction(it, champIndex, action) }
    fun recruitRosterChampion(championId: String, reincarnate: Boolean) =
        _state.update { GameEngine.recruitRosterChampion(it, championId, reincarnate) }
    fun recruitMirrorChampion(mirrorId: String, reincarnate: Boolean) =
        _state.update { GameEngine.recruitMirrorChampion(it, mirrorId, reincarnate) }
    fun tapRune(rune: String) = _state.update { GameEngine.selectRune(it, rune) }
    fun clearRunes() = _state.update { GameEngine.clearRunes(it) }
    fun castSpell() = _state.update { GameEngine.castQueuedSpell(it) }
    fun queueSpellRunes(powerRune: String, sequence: List<String>) =
        _state.update { GameEngine.queueSpellRunes(it, powerRune, sequence) }
    fun queueAndCastSpell(powerRune: String, sequence: List<String>) =
        _state.update { GameEngine.queueAndCastSpell(it, powerRune, sequence) }
    fun selectCaster(index: Int) = _state.update { it.copy(activeCasterIndex = index) }

    fun promoteChampionToFront(index: Int) = _state.update { GameEngine.promoteChampionToFront(it, index) }

    fun swapChampions(fromIndex: Int, toIndex: Int) = _state.update { s ->
        if (fromIndex !in s.champions.indices || toIndex !in s.champions.indices || fromIndex == toIndex) {
            s
        } else {
            val reordered = s.champions.toMutableList()
            val tmp = reordered[fromIndex]
            reordered[fromIndex] = reordered[toIndex]
            reordered[toIndex] = tmp
            val nextActive = when (s.activeCasterIndex) {
                fromIndex -> toIndex
                toIndex -> fromIndex
                else -> s.activeCasterIndex
            }
            s.copy(champions = reordered, activeCasterIndex = nextActive)
        }
    }
    fun toggleSleep() = _state.update { GameEngine.toggleSleep(it) }
    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        soundEngine.isMuted = next
        prefs.edit().putBoolean("is_muted", next).apply()
    }

    fun toggleCornerMinimap() {
        val next = !_showCornerMinimap.value
        _showCornerMinimap.value = next
        prefs.edit().putBoolean("show_corner_minimap", next).apply()
    }

    fun toggleSwipeToTurn() {
        val next = !_swipeToTurnEnabled.value
        _swipeToTurnEnabled.value = next
        prefs.edit().putBoolean("swipe_to_turn", next).apply()
    }

    fun toggleInvertSwipeTurn() {
        val next = !_invertSwipeTurn.value
        _invertSwipeTurn.value = next
        prefs.edit().putBoolean("invert_swipe_turn", next).apply()
    }

    fun toggleHapticsEnabled() {
        val next = !_hapticsEnabled.value
        _hapticsEnabled.value = next
        prefs.edit().putBoolean("haptics_enabled", next).apply()
    }

    fun toggleKeepScreenOn() {
        val next = !_keepScreenOn.value
        _keepScreenOn.value = next
        prefs.edit().putBoolean("keep_screen_on", next).apply()
    }

    fun toggleAutoSaveEnabled() {
        val next = !_autoSaveEnabled.value
        _autoSaveEnabled.value = next
        prefs.edit().putBoolean("auto_save_enabled", next).apply()
    }

    /** Persists whether the app performs a quiet GitHub Releases check on startup. */
    fun toggleAutoCheckUpdates() {
        val next = !_autoCheckUpdates.value
        _autoCheckUpdates.value = next
        prefs.edit().putBoolean("auto_check_updates", next).apply()
    }

    /**
     * Checks GitHub Releases for a newer Hall of Echoes APK.
     *
     * @param silentIfOffline When true (startup checks), network errors revert cleanly to
     *   [UpdateStatus.Idle] so offline play is never interrupted.
     */
    fun checkForUpdates(silentIfOffline: Boolean = false) {
        if (_updateStatus.value is UpdateStatus.Checking || _updateStatus.value is UpdateStatus.Downloading) {
            return
        }
        if (!silentIfOffline) {
            _updateStatus.value = UpdateStatus.Checking
        }
        viewModelScope.launch {
            val result = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
            _updateStatus.value = if (silentIfOffline && result is UpdateStatus.Error) {
                UpdateStatus.Idle
            } else {
                result
            }
        }
    }

    /**
     * Downloads the discovered release APK (or re-launches the installer if already cached)
     * and hands it off to the Android package installer via `FileProvider`.
     */
    fun downloadAndInstallUpdate() {
        when (val current = _updateStatus.value) {
            is UpdateStatus.ReadyToInstall -> {
                val launch = AppUpdater.launchApkInstall(appContext, File(current.apkPath))
                _updateStatus.value = when (launch) {
                    InstallLaunchResult.INSTALLER_LAUNCHED -> current.copy(needsPermissionPrompt = false)
                    InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION -> current.copy(needsPermissionPrompt = true)
                    InstallLaunchResult.FAILED -> UpdateStatus.Error(
                        message = "Could not open installer. Try downloading from GitHub Releases.",
                        releasesPageUrl = current.release.htmlUrl
                    )
                }
            }
            is UpdateStatus.UpdateAvailable -> {
                val release = current.release
                _updateStatus.value = UpdateStatus.Downloading(release, progressPercent = 0)
                viewModelScope.launch {
                    val download = AppUpdater.downloadApk(appContext, release) { pct ->
                        _updateStatus.value = UpdateStatus.Downloading(release, progressPercent = pct)
                    }
                    download.fold(
                        onSuccess = { apkFile ->
                            val launch = AppUpdater.launchApkInstall(appContext, apkFile)
                            _updateStatus.value = when (launch) {
                                InstallLaunchResult.INSTALLER_LAUNCHED -> UpdateStatus.ReadyToInstall(
                                    release = release,
                                    apkPath = apkFile.absolutePath,
                                    needsPermissionPrompt = false
                                )
                                InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION -> UpdateStatus.ReadyToInstall(
                                    release = release,
                                    apkPath = apkFile.absolutePath,
                                    needsPermissionPrompt = true
                                )
                                InstallLaunchResult.FAILED -> UpdateStatus.Error(
                                    message = "APK downloaded, but installer could not start. Open Releases instead.",
                                    releasesPageUrl = release.htmlUrl
                                )
                            }
                        },
                        onFailure = { err ->
                            _updateStatus.value = UpdateStatus.Error(
                                message = err.message ?: "Download failed. Try GitHub Releases.",
                                releasesPageUrl = release.htmlUrl
                            )
                        }
                    )
                }
            }
            else -> checkForUpdates(silentIfOffline = false)
        }
    }

    /** Opens the Hall of Echoes GitHub Releases page in the device browser. */
    fun openReleasesPage() {
        val url = when (val s = _updateStatus.value) {
            is UpdateStatus.UpdateAvailable -> s.release.htmlUrl
            is UpdateStatus.Downloading -> s.release.htmlUrl
            is UpdateStatus.ReadyToInstall -> s.release.htmlUrl
            is UpdateStatus.Error -> s.releasesPageUrl
            else -> AppUpdater.RELEASES_PAGE_URL
        }
        AppUpdater.openReleasesPage(appContext, url)
    }

    fun forgeUpgradeEquipped(champIndex: Int, slot: EquipmentSlot) =
        _state.update { GameEngine.forgeUpgradeEquipped(it, champIndex, slot) }

    fun dismissFeatToast() {
        _latestFeatToast.value = null
    }

    fun pinQuickCastSpell(slotIndex: Int, spellName: String) {
        _state.update { GameEngine.pinQuickCastSpell(it, slotIndex, spellName) }
    }

    fun equipFromBackpack(champIndex: Int, backpackIndex: Int) =
        _state.update { GameEngine.equipFromBackpack(it, champIndex, backpackIndex) }

    fun unequipToBackpack(champIndex: Int, slot: EquipmentSlot) =
        _state.update { GameEngine.unequipToBackpack(it, champIndex, slot) }

    fun consumeBackpackItem(champIndex: Int, backpackIndex: Int) =
        _state.update { GameEngine.consumeBackpackItem(it, champIndex, backpackIndex) }

    fun dropBackpackItem(champIndex: Int, backpackIndex: Int) =
        _state.update { GameEngine.dropBackpackItem(it, champIndex, backpackIndex) }

    fun throwBackpackItem(champIndex: Int, backpackIndex: Int) =
        _state.update { GameEngine.throwBackpackItem(it, champIndex, backpackIndex) }

    fun updateCheats(transform: (CheatConfig) -> CheatConfig) =
        _state.update { GameEngine.updateCheats(it, transform) }

    fun restorePartyFull() = _state.update { GameEngine.restorePartyFull(it) }

    fun saveToSlot(slotNumber: Int = 1) {
        val snapshot = _state.value
        if (snapshot.ironmanDefeated) {
            _state.update { it.copy(messageLog = (it.messageLog + "Ironman slot sealed after party defeat.").takeLast(6)) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                atomicWriteText(slotFile(slotNumber), SaveSerializer.serialize(snapshot))
                _saveSlots.value = readSlotSummaries()
                _state.update { it.copy(messageLog = (it.messageLog + "Saved to Slot $slotNumber.").takeLast(6)) }
            }
        }
    }

    fun quickHealParty() {
        _state.update { GameEngine.quickHealParty(it) }
    }

    fun setSfxVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        _sfxVolume.value = v
        soundEngine.sfxVolume = v
        prefs.edit().putFloat("sfx_volume", v).apply()
    }

    fun setAmbienceVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        _ambienceVolume.value = v
        soundEngine.ambienceVolume = v
        prefs.edit().putFloat("ambience_volume", v).apply()
    }

    fun enterEchoingAbyss(seed: Long = (System.currentTimeMillis() and 0xFFFFFL).coerceAtLeast(1L)) {
        _state.update { current ->
            val nextDepth = (current.levels.size - 4).coerceAtLeast(1)
            val abyssLevel = GameEngine.createAbyssLevel(seed = seed, depth = nextDepth)
            val newLevels = current.levels + abyssLevel
            val targetIdx = newLevels.lastIndex
            GameEngine.revealAroundParty(
                current.copy(
                    levels = newLevels,
                    currentLevelIndex = targetIdx,
                    partyX = 1,
                    partyY = 1,
                    partyFacing = Direction.EAST,
                    hasWon = false,
                    messageLog = (current.messageLog + "Entered Echoing Abyss Depth $nextDepth (Seed #$seed).").takeLast(6)
                )
            )
        }
    }

    fun loadFromSlot(slotNumber: Int = 1) {
        ironmanSlotPurged = false
        viewModelScope.launch(Dispatchers.IO) {
            val file = slotFile(slotNumber)
            if (!file.exists()) return@launch
            SaveSerializer.deserialize(file.readText()).getOrNull()?.let { loaded ->
                recordedVictoryForCurrentRun = loaded.hasWon
                _state.value = GameEngine.revealAroundParty(loaded)
            }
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
        soundEngine.updateBiomeAmbience(
            levelIndex = _state.value.currentLevelIndex,
            active = !paused && !_state.value.isSleeping
        )
    }

    fun continueLatestSave() {
        val latest = _saveSlots.value.filter { it.exists }.maxByOrNull { it.tick }
        if (latest != null) {
            loadFromSlot(latest.slotNumber)
        }
    }

    fun startNewExpedition(difficulty: DifficultyMode = DifficultyMode.STANDARD) {
        recordedVictoryForCurrentRun = false
        ironmanSlotPurged = false
        _state.value = GameEngine.applyDifficulty(createFreshExpedition(appContext), difficulty)
    }

    fun transferBackpackItem(fromChampIndex: Int, backpackIndex: Int, toChampIndex: Int) {
        _state.update { GameEngine.transferBackpackItem(it, fromChampIndex, backpackIndex, toChampIndex) }
    }

    fun toggleMapPin(levelIndex: Int, x: Int, y: Int, label: String) {
        _state.update { GameEngine.toggleMapPin(it, levelIndex, x, y, label) }
    }

    fun startNewGamePlus() {
        recordedVictoryForCurrentRun = false
        val fresh = createFreshExpedition(appContext)
        _state.update { current ->
            GameEngine.startNewGamePlus(current, fresh.levels)
        }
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
        val starterParty = listOfNotNull(
            ChampionRoster.byId("echo_torin"),
            ChampionRoster.byId("echo_lyra")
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
