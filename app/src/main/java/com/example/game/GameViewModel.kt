package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.data.GamePrefsRepository
import com.example.data.PlayerRecords
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = GamePrefsRepository(application)
    val soundEngine = SoundEngine()

    private val _records = MutableStateFlow(PlayerRecords())
    val records: StateFlow<PlayerRecords> = _records.asStateFlow()

    val engine: GameEngine = GameEngine(
        soundEngine = soundEngine,
        onRunEnded = { wave, kills, maxCombo, silverEarned ->
            viewModelScope.launch {
                prefs.recordRun(wave, kills, maxCombo, silverEarned)
            }
        },
        onCrateBroken = { newTotal ->
            viewModelScope.launch {
                prefs.incrementCrates(newTotal)
            }
        },
        onTrophyUnlocked = { id, rewardSilver ->
            viewModelScope.launch {
                prefs.unlockTrophy(id, rewardSilver)
            }
        },
    )

    val hudState: StateFlow<HudSnapshot> = engine.hudState

    init {
        viewModelScope.launch {
            prefs.records.collect { rec ->
                _records.value = rec
                engine.applyRecords(rec)
            }
        }
    }

    fun toggleSound() {
        val next = engine.toggleSound()
        viewModelScope.launch { prefs.setSoundEnabled(next) }
    }

    fun toggleMusic() {
        val next = engine.toggleMusic()
        viewModelScope.launch { prefs.setMusicEnabled(next) }
    }

    fun selectDifficulty(difficulty: Difficulty) {
        engine.selectDifficulty(difficulty)
        viewModelScope.launch { prefs.setDifficulty(difficulty.id) }
    }

    fun buyMetaUpgrade(id: String) {
        val def = GameCatalog.metaUpgrades.firstOrNull { it.id == id } ?: return
        val rec = _records.value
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

        viewModelScope.launch {
            val bought = prefs.buyMetaUpgrade(id, cost)
            if (bought) {
                soundEngine.play(SoundEngine.Sfx.BUY, 0.65f)
                engine.showToast("${def.name} Lv ${level + 1}!")
            }
        }
    }

    fun unlockHero(hero: HeroType) {
        val rec = _records.value
        if (hero.name in rec.unlockedHeroes || rec.silver < hero.unlockCost) return
        viewModelScope.launch {
            if (prefs.unlockHero(hero.name, hero.unlockCost)) {
                soundEngine.play(SoundEngine.Sfx.BUY, 0.72f)
                engine.selectHero(hero)
                engine.showToast("UNLOCKED ${hero.displayName.uppercase()}!")
            }
        }
    }

    fun unlockWeapon(weapon: WeaponType) {
        val rec = _records.value
        if (weapon.name in rec.unlockedWeapons || rec.silver < weapon.unlockCost) return
        viewModelScope.launch {
            if (prefs.unlockWeapon(weapon.name, weapon.unlockCost)) {
                soundEngine.play(SoundEngine.Sfx.BUY, 0.68f)
                engine.showToast("UNLOCKED ${weapon.displayName.uppercase()}!")
            }
        }
    }

    fun unlockRelic(relic: RelicDef) {
        val rec = _records.value
        if (relic.id in rec.unlockedRelics || rec.silver < relic.unlockCost) return
        viewModelScope.launch {
            if (prefs.unlockRelic(relic.id, relic.unlockCost)) {
                soundEngine.play(SoundEngine.Sfx.BUY, 0.68f)
                engine.showToast("UNLOCKED ${relic.name.uppercase()}!")
            }
        }
    }

    fun setControlMode(mode: String) {
        engine.controlMode = mode
        engine.pushHudSnapshot()
        viewModelScope.launch { prefs.setControlMode(mode) }
    }

    fun setScreenShakeEnabled(enabled: Boolean) {
        engine.screenShakeEnabled = enabled
        engine.pushHudSnapshot()
        viewModelScope.launch { prefs.setScreenShakeEnabled(enabled) }
    }

    fun setShowKeyHints(enabled: Boolean) {
        engine.showKeyHints = enabled
        engine.pushHudSnapshot()
        viewModelScope.launch { prefs.setShowKeyHints(enabled) }
    }

    fun setJoystickFixed(fixed: Boolean) {
        engine.joystickFixed = fixed
        engine.pushHudSnapshot()
        viewModelScope.launch { prefs.setJoystickFixed(fixed) }
    }

    fun setAutoAim(enabled: Boolean) {
        engine.autoAim = enabled
        engine.pushHudSnapshot()
        viewModelScope.launch { prefs.setAutoAim(enabled) }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }
}
