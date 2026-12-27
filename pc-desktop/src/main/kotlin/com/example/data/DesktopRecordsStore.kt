package com.example.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Properties

/**
 * Shared records model mirroring Android GamePrefs.kt so GameEngine and TitleScreen
 * share the exact same type on Desktop PC.
 */
data class PlayerRecords(
    val bestWave: Int = 0,
    val bestKills: Int = 0,
    val bestCombo: Int = 0,
    val silver: Int = 0,
    val cratesBroken: Int = 0,
    val metaHp: Int = 0,
    val metaDmg: Int = 0,
    val metaSpd: Int = 0,
    val metaGold: Int = 0,
    val trophies: Set<String> = emptySet(),
    val unlockedHeroes: Set<String> = setOf("SPUD"),
    val unlockedWeapons: Set<String> = setOf("BAT"),
    val unlockedRelics: Set<String> = setOf("thorns", "idol", "clover"),
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val difficultyId: String = "normal",
)

/**
 * Persists [PlayerRecords] cleanly to %USERPROFILE%\.nexisplayground\records.properties
 * (or $HOME/.nexisplayground/records.properties on Linux/macOS).
 */
class DesktopRecordsStore(
    private val file: File = defaultSaveFile(),
) {
    private val lock = Any()
    private val _records = MutableStateFlow(loadFromDisk())
    val records: StateFlow<PlayerRecords> = _records.asStateFlow()

    val savePath: String get() = file.absolutePath

    private fun loadFromDisk(): PlayerRecords {
        if (!file.exists()) return PlayerRecords()
        return runCatching {
            val props = Properties()
            FileInputStream(file).use { props.load(it) }
            val trophiesRaw = props.getProperty("trophies", "").trim()
            val trophies = if (trophiesRaw.isEmpty()) {
                emptySet()
            } else {
                trophiesRaw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            }
            PlayerRecords(
                bestWave = props.getProperty("best_wave")?.toIntOrNull() ?: 0,
                bestKills = props.getProperty("best_kills")?.toIntOrNull() ?: 0,
                bestCombo = props.getProperty("best_combo")?.toIntOrNull() ?: 0,
                silver = props.getProperty("silver")?.toIntOrNull() ?: 0,
                cratesBroken = props.getProperty("crates_broken")?.toIntOrNull() ?: 0,
                metaHp = props.getProperty("meta_hp")?.toIntOrNull()?.coerceIn(0, 5) ?: 0,
                metaDmg = props.getProperty("meta_dmg")?.toIntOrNull()?.coerceIn(0, 5) ?: 0,
                metaSpd = props.getProperty("meta_spd")?.toIntOrNull()?.coerceIn(0, 5) ?: 0,
                metaGold = props.getProperty("meta_gold")?.toIntOrNull()?.coerceIn(0, 5) ?: 0,
                trophies = trophies,
                soundEnabled = props.getProperty("sound_enabled")?.toBooleanStrictOrNull() ?: true,
                musicEnabled = props.getProperty("music_enabled")?.toBooleanStrictOrNull() ?: true,
                difficultyId = props.getProperty("difficulty")?.takeIf { it.isNotBlank() } ?: "normal",
            )
        }.getOrDefault(PlayerRecords())
    }

    private fun saveToDisk(rec: PlayerRecords) {
        runCatching {
            file.parentFile?.mkdirs()
            val props = Properties().apply {
                setProperty("best_wave", rec.bestWave.toString())
                setProperty("best_kills", rec.bestKills.toString())
                setProperty("best_combo", rec.bestCombo.toString())
                setProperty("silver", rec.silver.toString())
                setProperty("crates_broken", rec.cratesBroken.toString())
                setProperty("meta_hp", rec.metaHp.toString())
                setProperty("meta_dmg", rec.metaDmg.toString())
                setProperty("meta_spd", rec.metaSpd.toString())
                setProperty("meta_gold", rec.metaGold.toString())
                setProperty("trophies", rec.trophies.sorted().joinToString(","))
                setProperty("sound_enabled", rec.soundEnabled.toString())
                setProperty("music_enabled", rec.musicEnabled.toString())
                setProperty("difficulty", rec.difficultyId)
            }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            FileOutputStream(tmp).use { props.store(it, "Nexi's Playground Desktop Save") }
            if (!tmp.renameTo(file)) {
                FileOutputStream(file).use { props.store(it, "Nexi's Playground Desktop Save") }
                tmp.delete()
            }
        }
    }

    private inline fun update(transform: (PlayerRecords) -> PlayerRecords): PlayerRecords {
        synchronized(lock) {
            val next = transform(_records.value)
            _records.value = next
            saveToDisk(next)
            return next
        }
    }

    fun recordRun(wave: Int, kills: Int, maxCombo: Int, silverEarned: Int) {
        update { rec ->
            rec.copy(
                bestWave = maxOf(rec.bestWave, wave),
                bestKills = maxOf(rec.bestKills, kills),
                bestCombo = maxOf(rec.bestCombo, maxCombo),
                silver = rec.silver + silverEarned.coerceAtLeast(0),
            )
        }
    }

    fun incrementCrates(newTotal: Int) {
        update { rec ->
            rec.copy(cratesBroken = maxOf(rec.cratesBroken, newTotal))
        }
    }

    fun unlockTrophy(id: String, rewardSilver: Int) {
        update { rec ->
            if (id in rec.trophies) rec else rec.copy(
                trophies = rec.trophies + id,
                silver = rec.silver + rewardSilver.coerceAtLeast(0),
            )
        }
    }

    fun buyMetaUpgrade(id: String, cost: Int): Boolean {
        var bought = false
        update { rec ->
            if (rec.silver < cost) return@update rec
            when (id) {
                "hp" -> if (rec.metaHp < 5) {
                    bought = true; rec.copy(silver = rec.silver - cost, metaHp = rec.metaHp + 1)
                } else rec
                "dmg" -> if (rec.metaDmg < 5) {
                    bought = true; rec.copy(silver = rec.silver - cost, metaDmg = rec.metaDmg + 1)
                } else rec
                "spd" -> if (rec.metaSpd < 5) {
                    bought = true; rec.copy(silver = rec.silver - cost, metaSpd = rec.metaSpd + 1)
                } else rec
                "gold" -> if (rec.metaGold < 5) {
                    bought = true; rec.copy(silver = rec.silver - cost, metaGold = rec.metaGold + 1)
                } else rec
                else -> rec
            }
        }
        return bought
    }

    fun setSoundEnabled(enabled: Boolean) {
        update { it.copy(soundEnabled = enabled) }
    }

    fun setMusicEnabled(enabled: Boolean) {
        update { it.copy(musicEnabled = enabled) }
    }

    fun setDifficulty(diffId: String) {
        update { it.copy(difficultyId = diffId) }
    }

    companion object {
        fun defaultSaveFile(): File {
            val home = System.getenv("USERPROFILE")?.takeIf { it.isNotBlank() }
                ?: System.getProperty("user.home")
                ?: "."
            return File(File(home, ".nexisplayground"), "records.properties")
        }
    }
}
