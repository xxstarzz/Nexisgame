package com.example

import com.example.audio.NoOpPcmAudioSinkFactory
import com.example.audio.SoundEngine
import com.example.data.PlayerRecords
import com.example.game.GameCatalog
import com.example.game.GameEngine
import com.example.game.GameScreen
import com.example.game.HeroAction
import com.example.game.HeroType
import com.example.game.WeaponType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceSimulationTest {

    private fun makeEngine(): GameEngine {
        val sfx = SoundEngine(NoOpPcmAudioSinkFactory).apply {
            enabled = false
            musicEnabled = false
        }
        return GameEngine(
            soundEngine = sfx,
            onRunEnded = { _, _, _, _ -> },
            onCrateBroken = {},
            onTrophyUnlocked = { _, _ -> },
        )
    }

    @Test
    fun nexiIsFirstFreeStarterHeroAndRosterCountsMatch() {
        assertEquals(HeroType.NEXI, HeroType.entries.first())
        assertEquals(0, HeroType.NEXI.unlockCost)
        assertEquals(setOf("NEXI"), PlayerRecords.DEFAULT_HEROES)
        assertEquals(26, HeroType.entries.size)
        assertEquals(28, WeaponType.entries.size)
        assertEquals(24, GameCatalog.allRelics.size)
        assertTrue(HeroType.SPUD.unlockCost > 0)
    }

    @Test
    fun floorOneSpawnsFiftyAndWaveScalingIsContinuousAcrossFloors() {
        assertEquals(50, GameCatalog.stageSubWaveSpawnCount(floor = 1, subWave = 1))
        val floor1Last = GameCatalog.cumulativeWaveNumber(floor = 1, subWave = 5)
        val floor2First = GameCatalog.cumulativeWaveNumber(floor = 2, subWave = 1)
        assertEquals(floor1Last + 1, floor2First)
        assertTrue(
            GameCatalog.stageSubWaveSpawnCount(floor = 2, subWave = 1) >
                GameCatalog.stageSubWaveSpawnCount(floor = 1, subWave = 5),
        )
    }

    @Test
    fun heroUpgradeLevelsScaleBaseStatsMonotonically() {
        val lv0 = GameCatalog.heroUpgradedStats(HeroType.NEXI, 0)
        val lv3 = GameCatalog.heroUpgradedStats(HeroType.NEXI, 3)
        val lvMax = GameCatalog.heroUpgradedStats(HeroType.NEXI, GameCatalog.MAX_HERO_STAT_LEVEL)
        assertTrue(lv3.maxHp > lv0.maxHp && lvMax.maxHp > lv3.maxHp)
        assertTrue(lv3.dmgMult > lv0.dmgMult && lvMax.dmgMult > lv3.dmgMult)
        assertTrue(lv3.speed > lv0.speed && lvMax.speed > lv3.speed)
        assertTrue(lv3.atkSpd > lv0.atkSpd && lvMax.atkSpd > lv3.atkSpd)
        assertTrue(lvMax.critChance > lv0.critChance)
    }

    @Test
    fun engineStartsWithNexiAndTracksCombatAndAbilityAnimations() {
        val engine = makeEngine()
        engine.startNewRun(HeroType.NEXI)
        assertEquals(GameScreen.PLAYING, engine.screen)
        assertEquals(HeroType.NEXI, engine.hero)
        assertEquals(HeroAction.NONE, engine.heroAction)

        val initialSign = engine.heroSwingSign
        engine.triggerHeroAction(HeroAction.MELEE, 0.5f, 0.8f, 0xFF2CE8F5L)
        assertEquals(HeroAction.MELEE, engine.heroAction)
        assertNotEquals(initialSign, engine.heroSwingSign)

        engine.triggerHeroAction(HeroAction.SHOOT, 1.0f, 0.7f, 0xFFFDE047L)
        assertEquals(HeroAction.SHOOT, engine.heroAction)
        assertEquals(1f, engine.heroRecoilAnim, 0.001f)

        engine.triggerHeroAction(HeroAction.CAST, 1.2f, 0.75f, 0xFF38BDF8L)
        assertEquals(HeroAction.CAST, engine.heroAction)
        assertEquals(1f, engine.heroCastAnim, 0.001f)

        engine.triggerDash()
        assertTrue(engine.dashTimer > 0f)

        engine.slamCd = 0f
        engine.triggerSlam()
        assertEquals(HeroAction.ABILITY, engine.heroAction)
        assertTrue(engine.playerSlamAnim > 0f)
    }
}
