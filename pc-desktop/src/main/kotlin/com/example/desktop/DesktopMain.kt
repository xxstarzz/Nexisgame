package com.example.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.example.audio.DesktopPcmAudioSinkFactory
import com.example.audio.SoundEngine
import com.example.data.DesktopRecordsStore
import com.example.game.ArenaCanvas
import com.example.game.Difficulty
import com.example.game.GameCatalog
import com.example.game.GameEngine
import com.example.game.GameScreen
import com.example.game.PlaygroundMinimap
import com.example.ui.DraftOverlay
import com.example.ui.EndRunOverlay
import com.example.ui.GameHud
import com.example.ui.PauseOverlay
import com.example.ui.ShopScreen
import com.example.ui.TitleScreen
import com.example.ui.theme.AmberGold
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NexiCyan
import com.example.ui.theme.NightPlum
import java.awt.Dimension
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import kotlin.math.hypot

private const val ARENA_Z_SCALE = 0.72f

/**
 * Shared desktop runtime container holding audio, records persistence, and the game engine.
 */
class DesktopGameController {
    val recordsStore = DesktopRecordsStore()
    val audioFactory = DesktopPcmAudioSinkFactory()
    val soundEngine = SoundEngine(sinkFactory = audioFactory)

    val engine: GameEngine = GameEngine(
        soundEngine = soundEngine,
        onRunEnded = { wave, kills, maxCombo, silverEarned ->
            recordsStore.recordRun(wave, kills, maxCombo, silverEarned)
        },
        onCrateBroken = { newTotal ->
            recordsStore.incrementCrates(newTotal)
        },
        onTrophyUnlocked = { id, rewardSilver ->
            recordsStore.unlockTrophy(id, rewardSilver)
        },
    )

    init {
        SoundEngine.defaultSinkFactory = audioFactory
        engine.applyRecords(recordsStore.records.value)
    }

    fun toggleSound() {
        val next = engine.toggleSound()
        recordsStore.setSoundEnabled(next)
    }

    fun toggleMusic() {
        val next = engine.toggleMusic()
        recordsStore.setMusicEnabled(next)
    }

    fun selectDifficulty(difficulty: Difficulty) {
        engine.selectDifficulty(difficulty)
        recordsStore.setDifficulty(difficulty.id)
    }

    fun buyMetaUpgrade(id: String) {
        val def = GameCatalog.metaUpgrades.firstOrNull { it.id == id } ?: return
        val rec = recordsStore.records.value
        val level = when (id) {
            "hp" -> rec.metaHp
            "dmg" -> rec.metaDmg
            "spd" -> rec.metaSpd
            "gold" -> rec.metaGold
            else -> return
        }
        if (level >= def.maxLevel) return
        val cost = def.baseCost * (level + 1)
        if (rec.silver < cost) return

        val bought = recordsStore.buyMetaUpgrade(id, cost)
        if (bought) {
            soundEngine.play(SoundEngine.Sfx.BUY, 0.65f)
            engine.showToast("${def.name} Lv ${level + 1}!")
        }
    }

    fun release() {
        soundEngine.release()
    }
}

fun main(args: Array<String>) {
    val autoCloseSeconds = args.firstOrNull { it.startsWith("--smoke-seconds=") }
        ?.substringAfter('=')
        ?.toLongOrNull()

    application {
        val controller = remember { DesktopGameController() }
        val displayFont = remember { DesktopResources.loadDisplayFont() }
        val bodyFont = remember { DesktopResources.loadBodyFont() }
        val bannerPainter = remember { DesktopResources.loadPainter("images/img_nexi_banner.jpg") }
        val windowIcon = remember { DesktopResources.loadPainter("images/ic_nexi_fg.jpg") }

        val windowState = rememberWindowState(
            width = 1280.dp,
            height = 720.dp,
            position = WindowPosition(Alignment.Center),
        )

        var showMinimap by remember { mutableStateOf(true) }
        var mouseAimPos by remember { mutableStateOf<Offset?>(null) }
        val pressedMoveKeys = remember { mutableSetOf<Key>() }
        val heldActionKeys = remember { mutableSetOf<Key>() }

        fun pushMoveVector() {
            var mx = 0f
            var mz = 0f
            if (Key.W in pressedMoveKeys || Key.DirectionUp in pressedMoveKeys) mz -= 1f
            if (Key.S in pressedMoveKeys || Key.DirectionDown in pressedMoveKeys) mz += 1f
            if (Key.A in pressedMoveKeys || Key.DirectionLeft in pressedMoveKeys) mx -= 1f
            if (Key.D in pressedMoveKeys || Key.DirectionRight in pressedMoveKeys) mx += 1f
            val len = hypot(mx, mz)
            if (len > 1f) {
                mx /= len
                mz /= len
            }
            controller.engine.setMoveInput(mx, mz)
        }

        fun clearAllInputs() {
            pressedMoveKeys.clear()
            heldActionKeys.clear()
            mouseAimPos = null
            controller.engine.setMoveInput(0f, 0f)
            controller.engine.clearAimOverride()
        }

        fun toggleFullscreen() {
            windowState.placement = if (windowState.placement == WindowPlacement.Fullscreen) {
                WindowPlacement.Floating
            } else {
                WindowPlacement.Fullscreen
            }
        }

        fun handlePreviewKey(event: KeyEvent): Boolean {
            val hud = controller.engine.hudState.value
            val key = event.key

            if (event.type == KeyEventType.KeyUp) {
                heldActionKeys.remove(key)
                if (pressedMoveKeys.remove(key)) {
                    pushMoveVector()
                    return true
                }
                return false
            }

            if (event.type != KeyEventType.KeyDown) return false

            val isMoveKey = key == Key.W || key == Key.A || key == Key.S || key == Key.D ||
                key == Key.DirectionUp || key == Key.DirectionDown ||
                key == Key.DirectionLeft || key == Key.DirectionRight

            if (isMoveKey) {
                if (hud.screen == GameScreen.PLAYING) {
                    if (pressedMoveKeys.add(key)) {
                        pushMoveVector()
                    }
                    return true
                }
                return false
            }

            // Suppress OS key-repeat so discrete actions fire exactly once per physical key press.
            if (!heldActionKeys.add(key)) {
                return key == Key.Tab || key == Key.F11
            }

            return when (key) {
                Key.F11 -> {
                    toggleFullscreen()
                    true
                }
                Key.M -> {
                    controller.toggleMusic()
                    true
                }
                Key.N -> {
                    controller.engine.skipMusicTrack()
                    true
                }
                Key.Tab -> {
                    if (hud.screen != GameScreen.TITLE) {
                        showMinimap = !showMinimap
                        true
                    } else {
                        false
                    }
                }
                Key.Escape, Key.P -> {
                    if (hud.screen == GameScreen.PLAYING || hud.screen == GameScreen.PAUSED) {
                        controller.engine.togglePause()
                        true
                    } else {
                        false
                    }
                }
                Key.Spacebar, Key.ShiftLeft -> {
                    if (hud.screen == GameScreen.PLAYING) {
                        controller.engine.triggerDash()
                        true
                    } else {
                        false
                    }
                }
                Key.E, Key.Q -> {
                    if (hud.screen == GameScreen.PLAYING) {
                        controller.engine.triggerAbility()
                        true
                    } else {
                        false
                    }
                }
                Key.One, Key.NumPad1 -> {
                    if (hud.screen == GameScreen.LEVEL_UP || hud.screen == GameScreen.SHRINE_BLESSING) {
                        controller.engine.chooseDraftCard(0)
                        true
                    } else {
                        false
                    }
                }
                Key.Two, Key.NumPad2 -> {
                    if (hud.screen == GameScreen.LEVEL_UP || hud.screen == GameScreen.SHRINE_BLESSING) {
                        controller.engine.chooseDraftCard(1)
                        true
                    } else {
                        false
                    }
                }
                Key.Three, Key.NumPad3 -> {
                    if (hud.screen == GameScreen.LEVEL_UP || hud.screen == GameScreen.SHRINE_BLESSING) {
                        controller.engine.chooseDraftCard(2)
                        true
                    } else {
                        false
                    }
                }
                Key.R -> when (hud.screen) {
                    GameScreen.LEVEL_UP, GameScreen.SHRINE_BLESSING -> {
                        controller.engine.rerollDraft()
                        true
                    }
                    GameScreen.SHOP -> {
                        controller.engine.rerollShop()
                        true
                    }
                    else -> false
                }
                Key.Enter, Key.NumPadEnter -> when (hud.screen) {
                    GameScreen.TITLE -> {
                        controller.engine.startNewRun(hud.hero)
                        true
                    }
                    GameScreen.SHOP -> {
                        controller.engine.nextWaveFromShop()
                        true
                    }
                    else -> false
                }
                else -> false
            }
        }

        if (autoCloseSeconds != null && autoCloseSeconds > 0L) {
            LaunchedEffect(autoCloseSeconds) {
                kotlinx.coroutines.delay(autoCloseSeconds * 1000L)
                println("NEXI_DESKTOP_SMOKE_OK savePath=${controller.recordsStore.savePath} track=${controller.soundEngine.currentTrackName}")
                controller.release()
                exitApplication()
            }
        }

        DisposableEffect(Unit) {
            onDispose { controller.release() }
        }

        Window(
            onCloseRequest = {
                controller.release()
                exitApplication()
            },
            state = windowState,
            title = "Nexi's Playground",
            icon = windowIcon,
            resizable = true,
            onPreviewKeyEvent = ::handlePreviewKey,
        ) {
            // Enforce comfortable minimum window size and reset all inputs on focus loss.
            DisposableEffect(window) {
                window.minimumSize = Dimension(960, 540)
                val focusListener = object : WindowFocusListener {
                    override fun windowGainedFocus(e: WindowEvent?) = Unit
                    override fun windowLostFocus(e: WindowEvent?) {
                        clearAllInputs()
                    }
                }
                window.addWindowFocusListener(focusListener)
                onDispose { window.removeWindowFocusListener(focusListener) }
            }

            MyApplicationTheme(
                displayFont = displayFont,
                bodyFont = bodyFont,
            ) {
                NexisDesktopContent(
                    controller = controller,
                    bannerPainter = bannerPainter,
                    showMinimap = showMinimap,
                    mouseAimPos = mouseAimPos,
                    onMouseAimChanged = { mouseAimPos = it },
                    onClearMoveKeys = {
                        pressedMoveKeys.clear()
                        controller.engine.setMoveInput(0f, 0f)
                        mouseAimPos = null
                        controller.engine.clearAimOverride()
                    },
                )
            }
        }
    }
}

@Composable
fun NexisDesktopContent(
    controller: DesktopGameController,
    bannerPainter: androidx.compose.ui.graphics.painter.Painter?,
    showMinimap: Boolean,
    mouseAimPos: Offset?,
    onMouseAimChanged: (Offset?) -> Unit,
    onClearMoveKeys: () -> Unit,
) {
    val engine = controller.engine
    val hud by engine.hudState.collectAsState()
    val records by controller.recordsStore.records.collectAsState()
    val density = LocalDensity.current

    var frameTick by remember { mutableLongStateOf(0L) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(records) {
        engine.applyRecords(records)
    }

    LaunchedEffect(engine) {
        var lastNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now
                engine.update(dt)
                frameTick++
            }
        }
    }

    LaunchedEffect(hud.screen) {
        if (hud.screen != GameScreen.PLAYING) {
            onClearMoveKeys()
        }
    }

    fun updateAimFromPointer(pos: Offset) {
        onMouseAimChanged(pos)
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return
        val minDim = minOf(canvasSize.width, canvasSize.height).toFloat()
        val u = (minDim / 24.5f).coerceIn(
            with(density) { 10.dp.toPx() },
            with(density) { 16.dp.toPx() },
        )
        val uz = u * ARENA_Z_SCALE
        val hx = canvasSize.width * 0.5f + (engine.playerX - engine.camX) * u
        val hy = canvasSize.height * 0.5f + (engine.playerZ - engine.camZ) * uz - engine.jumpY * u * 0.72f
        val dx = (pos.x - hx) / u
        val dz = (pos.y - hy) / uz
        if (hypot(dx, dz) > 0.25f) {
            engine.setAimDirection(dx, dz)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NightPlum),
    ) {
        if (hud.screen != GameScreen.TITLE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(hud.screen) {
                        if (hud.screen != GameScreen.PLAYING) return@pointerInput
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val pos = event.changes.firstOrNull()?.position
                                when (event.type) {
                                    PointerEventType.Move, PointerEventType.Enter -> {
                                        if (pos != null) updateAimFromPointer(pos)
                                    }
                                    PointerEventType.Exit -> {
                                        onMouseAimChanged(null)
                                        engine.clearAimOverride()
                                    }
                                    PointerEventType.Press -> {
                                        if (event.buttons.isSecondaryPressed) {
                                            if (pos != null) updateAimFromPointer(pos)
                                            engine.triggerAbility()
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    },
            ) {
                ArenaCanvas(
                    engine = engine,
                    frameTick = frameTick,
                    mouseAimScreenPos = if (hud.screen == GameScreen.PLAYING) mouseAimPos else null,
                )
            }

            GameHud(
                hud = hud,
                joyOrigin = null,
                joyKnob = null,
                minimapContent = { mod -> PlaygroundMinimap(engine = engine, frameTick = frameTick, modifier = mod) },
                onPause = { engine.pauseGame() },
                onToggleSound = { controller.toggleSound() },
                onToggleMusic = { controller.toggleMusic() },
                onNextTrack = { engine.skipMusicTrack() },
                onDash = { engine.triggerDash() },
                onSlam = { engine.triggerAbility() },
                isDesktopMode = true,
                showMinimap = showMinimap,
            )
        }

        when (hud.screen) {
            GameScreen.TITLE -> {
                TitleScreen(
                    selectedHero = hud.hero,
                    difficulty = hud.difficulty,
                    records = records,
                    soundEnabled = hud.soundEnabled,
                    musicEnabled = hud.musicEnabled,
                    onSelectHero = { engine.selectHero(it) },
                    onSelectDifficulty = { controller.selectDifficulty(it) },
                    onBuyMetaUpgrade = { controller.buyMetaUpgrade(it) },
                    onPlay = { engine.startNewRun(hud.hero) },
                    onToggleSound = { controller.toggleSound() },
                    onToggleMusic = { controller.toggleMusic() },
                    bannerPainter = bannerPainter,
                    isDesktopMode = true,
                )
            }

            GameScreen.LEVEL_UP -> {
                DraftOverlay(
                    title = hud.draftTitle,
                    subtitle = hud.draftSubtitle,
                    choices = hud.draftChoices,
                    accent = AmberGold,
                    onPick = { engine.selectDraftCard(it) },
                    rerollsLeft = hud.rerollsLeft,
                    onReroll = { engine.rerollDraft() },
                    isDesktopMode = true,
                )
            }

            GameScreen.SHRINE_BLESSING -> {
                DraftOverlay(
                    title = hud.draftTitle,
                    subtitle = hud.draftSubtitle,
                    choices = hud.draftChoices,
                    accent = NexiCyan,
                    onPick = { engine.selectDraftCard(it) },
                    rerollsLeft = hud.rerollsLeft,
                    onReroll = { engine.rerollDraft() },
                    isDesktopMode = true,
                )
            }

            GameScreen.SHOP -> {
                ShopScreen(
                    hud = hud,
                    onBuy = { engine.buyShopOffer(it) },
                    onReroll = { engine.rerollShop() },
                    onSellWeapon = { engine.sellWeapon(it) },
                    onNextWave = { engine.nextWaveFromShop() },
                    isDesktopMode = true,
                )
            }

            GameScreen.PAUSED -> {
                PauseOverlay(
                    hud = hud,
                    onResume = { engine.resumeGame() },
                    onRestart = { engine.startNewRun(hud.hero) },
                    onHome = { engine.returnToTitle() },
                    onToggleSound = { controller.toggleSound() },
                    onToggleMusic = { controller.toggleMusic() },
                    onNextTrack = { engine.skipMusicTrack() },
                    isDesktopMode = true,
                )
            }

            GameScreen.GAME_OVER, GameScreen.VICTORY -> {
                EndRunOverlay(
                    hud = hud,
                    onRetry = { engine.startNewRun(hud.hero) },
                    onHome = { engine.returnToTitle() },
                    onEndless = if (hud.screen == GameScreen.VICTORY) ({ engine.continueEndless() }) else null,
                    isDesktopMode = true,
                )
            }

            GameScreen.PLAYING -> Unit
        }
    }
}
