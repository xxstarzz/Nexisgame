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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.example.audio.DesktopPcmAudioSinkFactory
import com.example.audio.SoundEngine
import com.example.data.DesktopRecordsStore
import com.example.data.PlayerRecords
import com.example.game.ArenaCanvas
import com.example.game.Difficulty
import com.example.game.GameCatalog
import com.example.game.GameEngine
import com.example.game.GameScreen
import com.example.game.HeroType
import com.example.game.LootBoxReward
import com.example.game.PlaygroundMinimap
import com.example.game.RelicDef
import com.example.game.WeaponType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random
import com.example.ui.DraftOverlay
import com.example.ui.EndRunOverlay
import com.example.ui.GameHud
import com.example.ui.PauseOverlay
import com.example.ui.SettingsDialog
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

/**
 * Shared desktop runtime container holding audio, records persistence, and the game engine.
 */
class DesktopGameController {
    val recordsStore = DesktopRecordsStore()
    val audioFactory = DesktopPcmAudioSinkFactory()
    val soundEngine = SoundEngine(sinkFactory = audioFactory)
    private val lootRng = Random(System.currentTimeMillis())

    private val _pendingLootReward = MutableStateFlow<LootBoxReward?>(null)
    val pendingLootReward: StateFlow<LootBoxReward?> = _pendingLootReward.asStateFlow()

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

    fun currentLootBoxCost(rec: PlayerRecords = recordsStore.records.value): Int {
        val allHeroesUnlocked = HeroType.entries.all { it.name in rec.unlockedHeroes }
        return if (allHeroesUnlocked) GameCatalog.UPGRADE_LOOT_BOX_COST else GameCatalog.LOOT_BOX_COST
    }

    fun openLootBox() {
        val rec = recordsStore.records.value
        val lockedHeroes = HeroType.entries.filter { it.name !in rec.unlockedHeroes }
        val lockedWeapons = WeaponType.entries.filter { it.name !in rec.unlockedWeapons }
        val upgradeableHeroes = HeroType.entries.filter {
            it.name in rec.unlockedHeroes && rec.heroUpgradeLevel(it.name) < GameCatalog.MAX_HERO_STAT_LEVEL
        }

        val cost = currentLootBoxCost(rec)
        if (rec.silver < cost) return

        val reward: LootBoxReward = when {
            lockedHeroes.isNotEmpty() -> {
                val rollHero = lockedWeapons.isEmpty() || lootRng.nextFloat() < 0.55f
                if (rollHero) LootBoxReward.HeroUnlock(lockedHeroes.random(lootRng))
                else LootBoxReward.WeaponUnlock(lockedWeapons.random(lootRng))
            }
            upgradeableHeroes.isNotEmpty() -> {
                val rollWeapon = lockedWeapons.isNotEmpty() && lootRng.nextFloat() < 0.25f
                if (rollWeapon) {
                    LootBoxReward.WeaponUnlock(lockedWeapons.random(lootRng))
                } else {
                    val chosen = upgradeableHeroes.random(lootRng)
                    val newLvl = rec.heroUpgradeLevel(chosen.name) + 1
                    LootBoxReward.HeroUpgrade(
                        hero = chosen,
                        newLevel = newLvl,
                        hpBonusPct = GameCatalog.HERO_UPGRADE_HP_PCT,
                        dmgBonusPct = GameCatalog.HERO_UPGRADE_DMG_PCT,
                        spdBonusPct = GameCatalog.HERO_UPGRADE_SPD_PCT,
                        atkSpdBonusPct = GameCatalog.HERO_UPGRADE_ATK_PCT,
                    )
                }
            }
            lockedWeapons.isNotEmpty() -> LootBoxReward.WeaponUnlock(lockedWeapons.random(lootRng))
            else -> return
        }

        val ok = when (reward) {
            is LootBoxReward.HeroUnlock -> recordsStore.openLootBox(cost = cost, unlockHeroId = reward.hero.name)
            is LootBoxReward.WeaponUnlock -> recordsStore.openLootBox(cost = cost, unlockWeaponId = reward.weapon.name)
            is LootBoxReward.HeroUpgrade -> recordsStore.openLootBox(
                cost = cost,
                upgradeHeroId = reward.hero.name,
                maxStatLevel = GameCatalog.MAX_HERO_STAT_LEVEL,
            )
        }
        if (ok) {
            soundEngine.play(SoundEngine.Sfx.SHRINE, 0.72f)
            _pendingLootReward.value = reward
        }
    }

    fun clearLootReward() {
        _pendingLootReward.value = null
    }

    fun equipHeroFromLoot(hero: HeroType) {
        engine.selectHero(hero)
        _pendingLootReward.value = null
    }

    fun unlockRelic(relic: RelicDef) {
        val rec = recordsStore.records.value
        if (relic.id in rec.unlockedRelics || rec.silver < relic.unlockCost) return
        if (recordsStore.unlockRelic(relic.id, relic.unlockCost)) {
            soundEngine.play(SoundEngine.Sfx.BUY, 0.68f)
            engine.showToast("UNLOCKED ${relic.name.uppercase()}!")
        }
    }

    fun setControlMode(mode: String) {
        engine.controlMode = mode
        engine.pushHudSnapshot()
        recordsStore.setControlMode(mode)
    }

    fun setScreenShakeEnabled(enabled: Boolean) {
        engine.screenShakeEnabled = enabled
        engine.pushHudSnapshot()
        recordsStore.setScreenShakeEnabled(enabled)
    }

    fun setShowKeyHints(enabled: Boolean) {
        engine.showKeyHints = enabled
        engine.pushHudSnapshot()
        recordsStore.setShowKeyHints(enabled)
    }

    fun setJoystickFixed(fixed: Boolean) {
        engine.joystickFixed = fixed
        engine.pushHudSnapshot()
        recordsStore.setJoystickFixed(fixed)
    }

    fun setAutoAim(enabled: Boolean) {
        engine.autoAim = enabled
        engine.pushHudSnapshot()
        recordsStore.setAutoAim(enabled)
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
            controller.engine.moveInputX = mx
            controller.engine.moveInputZ = mz
        }

        fun clearAllInputs() {
            pressedMoveKeys.clear()
            heldActionKeys.clear()
            mouseAimPos = null
            controller.engine.moveInputX = 0f
            controller.engine.moveInputZ = 0f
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
                Key.Escape, Key.P -> when (hud.screen) {
                    GameScreen.PLAYING -> {
                        controller.engine.pauseGame()
                        true
                    }
                    GameScreen.PAUSED -> {
                        controller.engine.resumeGame()
                        true
                    }
                    else -> false
                }
                Key.Spacebar, Key.ShiftLeft, Key.ShiftRight -> {
                    if (hud.screen == GameScreen.PLAYING) {
                        controller.engine.triggerDash()
                        true
                    } else {
                        false
                    }
                }
                Key.E, Key.Q, Key.F -> {
                    if (hud.screen == GameScreen.PLAYING) {
                        controller.engine.triggerSlam()
                        true
                    } else {
                        false
                    }
                }
                Key.One, Key.NumPad1 -> {
                    if (hud.screen == GameScreen.LEVEL_UP || hud.screen == GameScreen.SHRINE_BLESSING) {
                        hud.draftChoices.getOrNull(0)?.let { controller.engine.selectDraftCard(it) }
                        true
                    } else {
                        false
                    }
                }
                Key.Two, Key.NumPad2 -> {
                    if (hud.screen == GameScreen.LEVEL_UP || hud.screen == GameScreen.SHRINE_BLESSING) {
                        hud.draftChoices.getOrNull(1)?.let { controller.engine.selectDraftCard(it) }
                        true
                    } else {
                        false
                    }
                }
                Key.Three, Key.NumPad3 -> {
                    if (hud.screen == GameScreen.LEVEL_UP || hud.screen == GameScreen.SHRINE_BLESSING) {
                        hud.draftChoices.getOrNull(2)?.let { controller.engine.selectDraftCard(it) }
                        true
                    } else {
                        false
                    }
                }
                Key.R -> when (hud.screen) {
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
                        controller.engine.startNextWaveFromShop()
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
                    showMinimap = showMinimap,
                    mouseAimPos = mouseAimPos,
                    onMouseAimChanged = { mouseAimPos = it },
                    onClearMoveKeys = {
                        pressedMoveKeys.clear()
                        controller.engine.moveInputX = 0f
                        controller.engine.moveInputZ = 0f
                        mouseAimPos = null
                    },
                )
            }
        }
    }
}

@Composable
fun NexisDesktopContent(
    controller: DesktopGameController,
    showMinimap: Boolean,
    mouseAimPos: Offset?,
    onMouseAimChanged: (Offset?) -> Unit,
    onClearMoveKeys: () -> Unit,
) {
    val engine = controller.engine
    val hud by engine.hudState.collectAsState()
    val records by controller.recordsStore.records.collectAsState()
    val pendingLootReward by controller.pendingLootReward.collectAsState()

    val frameTickState = remember { mutableLongStateOf(0L) }
    var showPauseSettingsDialog by remember { mutableStateOf(false) }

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
                if (engine.screen == GameScreen.PLAYING) {
                    frameTickState.longValue++
                }
            }
        }
    }

    LaunchedEffect(hud.screen) {
        if (hud.screen != GameScreen.PLAYING) {
            onClearMoveKeys()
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
                    .pointerInput(hud.screen) {
                        if (hud.screen != GameScreen.PLAYING) return@pointerInput
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val pos = event.changes.firstOrNull()?.position
                                when (event.type) {
                                    PointerEventType.Move, PointerEventType.Enter -> {
                                        if (pos != null) onMouseAimChanged(pos)
                                    }
                                    PointerEventType.Exit -> {
                                        onMouseAimChanged(null)
                                    }
                                    PointerEventType.Press -> {
                                        if (event.buttons.isSecondaryPressed) {
                                            if (pos != null) onMouseAimChanged(pos)
                                            engine.triggerSlam()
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
                    frameTickProvider = { frameTickState.longValue },
                    mouseAimScreenPos = if (hud.screen == GameScreen.PLAYING) mouseAimPos else null,
                )
            }

            GameHud(
                hud = hud,
                joyOrigin = null,
                joyKnob = null,
                minimapContent = { mod ->
                    if (showMinimap) {
                        PlaygroundMinimap(engine = engine, frameTickProvider = { frameTickState.longValue }, modifier = mod)
                    }
                },
                onPause = { engine.pauseGame() },
                onToggleSound = { controller.toggleSound() },
                onToggleMusic = { controller.toggleMusic() },
                onNextTrack = { engine.skipMusicTrack() },
                onDash = { engine.triggerDash() },
                onSlam = { engine.triggerSlam() },
            )
        }

        when (hud.screen) {
            GameScreen.TITLE -> {
                TitleScreen(
                    selectedHero = hud.hero,
                    difficulty = hud.difficulty,
                    records = records,
                    lootBoxCost = controller.currentLootBoxCost(records),
                    pendingLootReward = pendingLootReward,
                    soundEnabled = hud.soundEnabled,
                    musicEnabled = hud.musicEnabled,
                    onSelectHero = { engine.selectHero(it) },
                    onOpenLootBox = { controller.openLootBox() },
                    onEquipHeroFromLoot = { controller.equipHeroFromLoot(it) },
                    onClearLootReward = { controller.clearLootReward() },
                    onUnlockRelic = { controller.unlockRelic(it) },
                    onSelectDifficulty = { controller.selectDifficulty(it) },
                    onBuyMetaUpgrade = { controller.buyMetaUpgrade(it) },
                    onPlay = { engine.startNewRun(hud.hero) },
                    onToggleSound = { controller.toggleSound() },
                    onToggleMusic = { controller.toggleMusic() },
                    onSetControlMode = { controller.setControlMode(it) },
                    onSetScreenShake = { controller.setScreenShakeEnabled(it) },
                    onSetShowKeyHints = { controller.setShowKeyHints(it) },
                    onSetJoystickFixed = { controller.setJoystickFixed(it) },
                    onSetAutoAim = { controller.setAutoAim(it) },
                )
            }

            GameScreen.LEVEL_UP -> {
                DraftOverlay(
                    title = hud.draftTitle,
                    subtitle = hud.draftSubtitle,
                    choices = hud.draftChoices,
                    accent = AmberGold,
                    onPick = { engine.selectDraftCard(it) },
                )
            }

            GameScreen.SHRINE_BLESSING -> {
                DraftOverlay(
                    title = hud.draftTitle,
                    subtitle = hud.draftSubtitle,
                    choices = hud.draftChoices,
                    accent = NexiCyan,
                    onPick = { engine.selectDraftCard(it) },
                )
            }

            GameScreen.SHOP -> {
                ShopScreen(
                    hud = hud,
                    onBuy = { engine.buyShopOffer(it) },
                    onReroll = { engine.rerollShop() },
                    onSellWeapon = { engine.sellWeapon(it) },
                    onNextWave = { engine.startNextWaveFromShop() },
                )
            }

            GameScreen.PAUSED -> {
                PauseOverlay(
                    hud = hud,
                    onResume = { engine.resumeGame() },
                    onRestart = { engine.startNewRun(hud.hero) },
                    onHome = { engine.returnToTitle() },
                    onOpenSettings = { showPauseSettingsDialog = true },
                )
            }

            GameScreen.GAME_OVER, GameScreen.VICTORY -> {
                EndRunOverlay(
                    hud = hud,
                    onRetry = { engine.startNewRun(hud.hero) },
                    onHome = { engine.returnToTitle() },
                )
            }

            GameScreen.PLAYING -> Unit
        }

        if (showPauseSettingsDialog) {
            SettingsDialog(
                controlMode = records.controlMode,
                screenShakeEnabled = records.screenShakeEnabled,
                showKeyHints = records.showKeyHints,
                joystickFixed = records.joystickFixed,
                autoAim = records.autoAim,
                soundEnabled = hud.soundEnabled,
                musicEnabled = hud.musicEnabled,
                difficulty = hud.difficulty,
                onSetControlMode = { controller.setControlMode(it) },
                onSetScreenShake = { controller.setScreenShakeEnabled(it) },
                onSetShowKeyHints = { controller.setShowKeyHints(it) },
                onSetJoystickFixed = { controller.setJoystickFixed(it) },
                onSetAutoAim = { controller.setAutoAim(it) },
                onToggleSound = { controller.toggleSound() },
                onToggleMusic = { controller.toggleMusic() },
                onSelectDifficulty = { controller.selectDifficulty(it) },
                onDismiss = { showPauseSettingsDialog = false },
            )
        }
    }
}
