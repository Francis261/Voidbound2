package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.room.Room
import com.example.ui.theme.MyApplicationTheme
import com.example.voidbound.data.GameSaveRepository
import com.example.voidbound.data.VoidDatabase
import com.example.voidbound.engine.audio.VoidAudioEngine
import com.example.voidbound.engine.core.GameEngine
import com.example.voidbound.engine.core.VoidRenderer
import com.example.voidbound.engine.world.ScreenMode
import com.example.voidbound.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var audioEngine: VoidAudioEngine
    private lateinit var gameEngine: GameEngine
    private lateinit var saveRepo: GameSaveRepository
    private var glSurfaceView: GLSurfaceView? = null
    private var renderer: VoidRenderer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.decorView.post {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }

        val db = Room.databaseBuilder(applicationContext, VoidDatabase::class.java, "voidbound_save.db")
            .fallbackToDestructiveMigration(true)
            .build()
        saveRepo = GameSaveRepository(db.saveDao())

        audioEngine = VoidAudioEngine()
        gameEngine = GameEngine(
            audio = audioEngine,
            onAutoSave = { snapshot ->
                lifecycleScope.launch(Dispatchers.IO) {
                    saveRepo.saveGame(snapshot)
                }
            },
        )

        lifecycleScope.launch(Dispatchers.IO) {
            val saved = saveRepo.loadLatest()
            gameEngine.applyLoadedMeta(saved)
        }

        setContent {
            MyApplicationTheme {
                val hud by gameEngine.hudState.collectAsStateWithLifecycle()

                BackHandler(enabled = hud.screen != ScreenMode.TITLE) {
                    when (hud.screen) {
                        ScreenMode.PLAYING -> gameEngine.setScreen(ScreenMode.PAUSED)
                        ScreenMode.PAUSED -> gameEngine.setScreen(ScreenMode.PLAYING)
                        ScreenMode.INVENTORY,
                        ScreenMode.ARSENAL,
                        ScreenMode.STORE,
                        ScreenMode.CODEX,
                        ScreenMode.PORTAL_SELECT,
                        ScreenMode.SETTINGS,
                        -> gameEngine.closeSubpage()
                        ScreenMode.GAME_OVER -> gameEngine.setScreen(ScreenMode.TITLE)
                        ScreenMode.TITLE -> {}
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Genuine native OpenGL ES 2.0 First-Person 3D Viewport in Landscape
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                holder.setFormat(android.graphics.PixelFormat.OPAQUE)
                                setZOrderOnTop(false)
                                setEGLContextClientVersion(2)
                                setEGLConfigChooser(8, 8, 8, 0, 16, 0)
                                val r = VoidRenderer(gameEngine)
                                renderer = r
                                setRenderer(r)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                preserveEGLContextOnPause = true
                                glSurfaceView = this
                            }
                        },
                    )

                    if (hud.screen == ScreenMode.PLAYING) {
                        VirtualControlsLayer(
                            hud = hud,
                            onMoveInput = { x, y ->
                                gameEngine.moveInputX = x
                                gameEngine.moveInputY = y
                            },
                            onCameraDrag = { dx, dy -> gameEngine.rotateCamera(dx, dy) },
                            onSprintToggle = { sprint -> gameEngine.sprintPressed = sprint },
                            onJump = { gameEngine.triggerJump() },
                            onInteract = { gameEngine.triggerInteract() },
                            onAttack = { glSurfaceView?.queueEvent { gameEngine.triggerWeaponAttack() } },
                            onPulse = { gameEngine.triggerLightPulse() },
                            onCycleLamp = { gameEngine.cycleLampMode() },
                        )
                        HudOverlay(
                            hud = hud,
                            onPause = { gameEngine.setScreen(ScreenMode.PAUSED) },
                            onOpenInventory = { gameEngine.openSubpage(ScreenMode.INVENTORY) },
                            onOpenArsenal = { gameEngine.openSubpage(ScreenMode.ARSENAL) },
                            onOpenStore = { gameEngine.openSubpage(ScreenMode.STORE) },
                            onInteractPromptClick = { gameEngine.triggerInteract() },
                        )
                    }

                    when (hud.screen) {
                        ScreenMode.TITLE -> TitleMenuOverlay(
                            hud = hud,
                            onContinue = {
                                lifecycleScope.launch(Dispatchers.IO) {
                                    val snap = saveRepo.loadLatest()
                                    glSurfaceView?.queueEvent {
                                        if (snap != null) gameEngine.continueFromSave(snap) else gameEngine.startNewGame()
                                    }
                                }
                            },
                            onNewGame = { glSurfaceView?.queueEvent { gameEngine.startNewGame() } },
                            onOpenPage = { page -> gameEngine.openSubpage(page) },
                        )

                        ScreenMode.PAUSED -> PauseOverlay(
                            hud = hud,
                            onResume = { gameEngine.setScreen(ScreenMode.PLAYING) },
                            onOpenPage = { page -> gameEngine.openSubpage(page) },
                            onQuitToTitle = { gameEngine.setScreen(ScreenMode.TITLE) },
                        )

                        ScreenMode.INVENTORY -> InventoryPage(
                            hud = hud,
                            onUseMedCell = { gameEngine.useMedCell() },
                            onUpgradeLamp = { gameEngine.upgradeLamp() },
                            onUpgradeVitality = { gameEngine.upgradeVitality() },
                            onUpgradeShield = { gameEngine.upgradeShield() },
                            onUpgradeStamina = { gameEngine.upgradeStamina() },
                            onClose = { gameEngine.closeSubpage() },
                        )

                        ScreenMode.ARSENAL -> ArsenalPage(
                            hud = hud,
                            onSelectOrBuy = { w -> glSurfaceView?.queueEvent { gameEngine.selectOrBuyWeapon(w) } },
                            onClose = { gameEngine.closeSubpage() },
                        )

                        ScreenMode.STORE -> StorePage(
                            hud = hud,
                            onBuyOffer = { offer -> gameEngine.purchaseStoreOffer(offer) },
                            onClose = { gameEngine.closeSubpage() },
                        )

                        ScreenMode.CODEX -> CodexPage(
                            hud = hud,
                            onClose = { gameEngine.closeSubpage() },
                        )

                        ScreenMode.PORTAL_SELECT -> StarmapPage(
                            hud = hud,
                            onTravel = { target -> glSurfaceView?.queueEvent { gameEngine.travelToPlanet(target) } },
                            onClose = { gameEngine.closeSubpage() },
                        )

                        ScreenMode.SETTINGS -> SettingsPage(
                            hud = hud,
                            onQualityChange = { gameEngine.updateSettings(quality = it) },
                            onShadowsToggle = { gameEngine.updateSettings(shadows = it) },
                            onSensitivityChange = { gameEngine.updateSettings(sensitivity = it) },
                            onFovChange = { gameEngine.updateSettings(fov = it) },
                            onInvertYToggle = { gameEngine.updateSettings(invY = it) },
                            onOpacityChange = { gameEngine.updateSettings(opacity = it) },
                            onVolumeChange = { gameEngine.updateSettings(volume = it) },
                            onMuteToggle = { gameEngine.updateSettings(muted = it) },
                            onClose = { gameEngine.closeSubpage() },
                        )

                        ScreenMode.GAME_OVER -> GameOverOverlay(
                            onRespawn = { glSurfaceView?.queueEvent { gameEngine.respawnAfterDeath() } },
                            onTitle = { gameEngine.setScreen(ScreenMode.TITLE) },
                        )

                        ScreenMode.PLAYING -> {}
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView?.onResume()
        audioEngine.start()
    }

    override fun onPause() {
        if (::gameEngine.isInitialized && gameEngine.screenMode == ScreenMode.PLAYING) {
            gameEngine.triggerAutoSave()
        }
        audioEngine.stop()
        glSurfaceView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        audioEngine.stop()
        val r = renderer
        glSurfaceView?.queueEvent { r?.dispose() }
        super.onDestroy()
    }
}
