package com.hallofechoes.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hallofechoes.game.ui.ArtAssetBank
import com.hallofechoes.game.ui.DungeonHudScreen
import com.hallofechoes.game.ui.GameViewModel
import com.hallofechoes.game.ui.HallOfEchoesTheme
import com.hallofechoes.game.ui.LocalArtBank
import com.hallofechoes.game.ui.TitleScreen
import com.hallofechoes.game.ui.UiBlueprintLoader

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val blueprint = UiBlueprintLoader.loadFromAssets(applicationContext)
        setContent {
            val artBank by produceState(initialValue = ArtAssetBank.EMPTY) {
                value = withContext(Dispatchers.IO) {
                    ArtAssetBank.loadFromAssets(applicationContext)
                }
            }
            CompositionLocalProvider(LocalArtBank provides artBank) {
                HallOfEchoesTheme(blueprint = blueprint) {
                    val vm: GameViewModel = viewModel()
                    val saveSlots by vm.saveSlots.collectAsState()
                    val runRecords by vm.runRecords.collectAsState()
                    var inTitleScreen by remember { mutableStateOf(true) }

                    LaunchedEffect(inTitleScreen) {
                        vm.setPaused(inTitleScreen)
                    }

                    DisposableEffect(this@MainActivity, inTitleScreen) {
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_PAUSE -> vm.setPaused(true)
                                Lifecycle.Event.ON_RESUME -> vm.setPaused(inTitleScreen)
                                else -> Unit
                            }
                        }
                        this@MainActivity.lifecycle.addObserver(observer)
                        onDispose {
                            this@MainActivity.lifecycle.removeObserver(observer)
                        }
                    }

                    if (inTitleScreen) {
                        TitleScreen(
                            saveSlots = saveSlots,
                            runRecords = runRecords,
                            onContinue = {
                                vm.continueLatestSave()
                                inTitleScreen = false
                            },
                            onNewExpedition = { difficulty ->
                                vm.startNewExpedition(difficulty)
                                inTitleScreen = false
                            },
                            onLoadSlot = { slot ->
                                vm.loadFromSlot(slot)
                                inTitleScreen = false
                            },
                            onDeleteSlot = { slot -> vm.deleteSlot(slot) }
                        )
                    } else {
                        DungeonHudScreen(
                            viewModel = vm,
                            onReturnToTitle = { inTitleScreen = true }
                        )
                    }
                }
            }
        }
    }
}
