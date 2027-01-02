package com.hallofechoes.game

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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

/**
 * Single-activity Compose host for Hall of Echoes.
 *
 * Enforces edge-to-edge immersive fullscreen with transient swipe-to-reveal system bars so
 * bottom directional controls are never clipped by Android navigation bars, re-applies
 * immersive flags on window focus changes, loads bitmap assets asynchronously on
 * `Dispatchers.IO`, and pauses the 6 Hz game loop whenever the activity backgrounds or the
 * Title Screen is visible.
 */
class MainActivity : ComponentActivity() {
    private fun applyImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveMode()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        applyImmersiveMode()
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
                    val updateStatus by vm.updateStatus.collectAsState()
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
                            updateStatus = updateStatus,
                            onDownloadUpdate = { vm.downloadAndInstallUpdate() },
                            onOpenReleases = { vm.openReleasesPage() },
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
