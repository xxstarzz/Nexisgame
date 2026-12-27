package com.example

import com.example.audio.NoOpPcmAudioSinkFactory
import com.example.audio.SoundEngine
import com.example.game.Difficulty
import com.example.game.DraftCardKind
import com.example.game.Enemy
import com.example.game.GameCatalog
import com.example.game.GameEngine
import com.example.game.GameScreen
import com.example.game.HeroType
import com.example.game.PickupKind
import com.example.game.PlayerStats
import com.example.game.Rarity
import com.example.game.WeaponInstance
import com.example.game.WeaponType
import com.example.game.WorldPickup
import com.example.game.hitEnemy
import com.example.game.updateGemsAndPickups
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

class BalanceSimulationTest {

    private fun makeEngine(
        onRunEnded: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    ): GameEngine {
        val sfx = SoundEngine(NoOpPcmAudioSinkFactory).apply {
            enabled = false
            musicEnabled = false
        }
        return GameEngine(
            soundEngine = sfx,
            onRunEnded = onRunEnded,
            onCrateBroken = {},
            onTrophyUnlocked = { _, _ -> },
        )
    }

    @Test
    fun xpCurveIsSmoothStrictlyIncreasingAndPreventsWave2Spike() {
        assertEquals(28f, GameCatalog.xpRequiredForLevel(1), 0.01f)
        var prev = 0f
        for (lv in 1..30) {
            val req = GameCatalog.xpRequiredForLevel(lv)
            assertTrue("XP req at Lv $lv ($req) should exceed Lv ${lv - 1} ($prev)", req > prev)
            prev = req
        }

        // Simulate realistic Wave 1 & Wave 2 XP income (~80% gem pickup)
        val wave1AvgXp = 5.6f
        val wave1Income = GameCatalog.waveSpawnCount(1) * wave1AvgXp * 0.80f
        val wave2AvgXp = 8.5f
        val wave2Income = GameCatalog.waveSpawnCount(2) * wave2AvgXp * 0.80f

        fun levelAfterXp(totalXp: Float): Int {
            var rem = totalXp
            var lv = 1
            while (rem >= GameCatalog.xpRequiredForLevel(lv)) {
                rem -= GameCatalog.xpRequiredForLevel(lv)
                lv++
            }
            return lv
        }

        val lvAfterW1 = levelAfterXp(wave1Income)
        val lvAfterW2 = levelAfterXp(wave1Income + wave2Income)
        assertTrue("Wave 1 should end around Lv 3-5, got Lv $lvAfterW1", lvAfterW1 in 3..5)
        assertTrue("Wave 2 should stay well under Lv 10 (no Lv 20 spike!), got Lv $lvAfterW2", lvAfterW2 in 6..9)

        // Lv 2 should take ~5 Wave 1 blob kills (6 XP each = 30 >= 28)
        assertTrue(5 * 6f >= GameCatalog.xpRequiredForLevel(1))
        assertTrue(4 * 6f < GameCatalog.xpRequiredForLevel(1))
    }

    @Test
    fun weaponLevelsScaleMonotonicallyAcrossAll8Weapons() {
        for (wt in WeaponType.entries) {
            var prevDps = 0f
            var prevCd = Float.MAX_VALUE
            for (lv in 1..GameCatalog.EVOLVED_WEAPON_LEVEL) {
                val spec = GameCatalog.weaponLevelSpec(wt, lv)
                assertTrue("${wt.name} Lv $lv damage > 0", spec.damage > 0f)
                assertTrue("${wt.name} Lv $lv cooldown <= prev", spec.cooldown <= prevCd + 0.001f)
                assertTrue("${wt.name} Lv $lv cooldown >= 0.14s", spec.cooldown >= 0.14f)
                val dps = GameCatalog.weaponBaseDps(wt, lv)
                assertTrue("${wt.name} Lv $lv DPS ($dps) should increase over Lv ${lv - 1} ($prevDps)", dps > prevDps)
                prevDps = dps
                prevCd = spec.cooldown
            }
            val lv5Dps = GameCatalog.weaponBaseDps(wt, 5)
            val evoDps = GameCatalog.weaponBaseDps(wt, 6)
            assertTrue(
                "${wt.name} EVO DPS ($evoDps) should jump meaningfully over Lv 5 ($lv5Dps)",
                evoDps >= lv5Dps * 1.35f,
            )
        }
    }

    @Test
    fun weaponDpsParityAtLv1Lv5AndEvo() {
        val lv1Map = WeaponType.entries.associateWith { GameCatalog.weaponBaseDps(it, 1) }
        val lv5Map = WeaponType.entries.associateWith { GameCatalog.weaponBaseDps(it, 5) }
        val evoMap = WeaponType.entries.associateWith { GameCatalog.weaponBaseDps(it, 6) }

        val minLv1 = lv1Map.values.minOrNull()!!
        val maxLv1 = lv1Map.values.maxOrNull()!!
        assertTrue("Lv 1 min DPS ($minLv1) in balanced range", minLv1 >= 9.0f)
        assertTrue("Lv 1 max DPS ($maxLv1) not instant god-mode", maxLv1 <= 15.0f)
        assertTrue("Lv 1 parity ratio (${maxLv1 / minLv1}) <= 1.6x", maxLv1 / minLv1 <= 1.6f)

        val minLv5 = lv5Map.values.minOrNull()!!
        val maxLv5 = lv5Map.values.maxOrNull()!!
        assertTrue("Lv 5 min DPS ($minLv5) >= 20", minLv5 >= 20f)
        assertTrue("Lv 5 max DPS ($maxLv5) <= 46", maxLv5 <= 46f)
        assertTrue("Lv 5 parity ratio (${maxLv5 / minLv5}) <= 2.2x", maxLv5 / minLv5 <= 2.2f)

        val minEvo = evoMap.values.minOrNull()!!
        val maxEvo = evoMap.values.maxOrNull()!!
        assertTrue("EVO min DPS ($minEvo) >= 35", minEvo >= 35f)
        assertTrue("EVO max DPS ($maxEvo) <= 82", maxEvo <= 82f)
    }

    @Test
    fun all8WeaponsHaveBijectivePassiveSynergiesAndEvolutionRules() {
        assertEquals(8, WeaponType.entries.size)
        assertEquals(8, GameCatalog.allPassives.size)
        assertEquals(8, GameCatalog.weaponEvolutions.size)

        val pairedWeapons = GameCatalog.allPassives.map { it.pairedWeapon }.toSet()
        assertEquals(WeaponType.entries.toSet(), pairedWeapons)

        val evoPassiveIds = GameCatalog.weaponEvolutions.map { it.passiveId }.toSet()
        assertEquals(GameCatalog.allPassives.map { it.id }.toSet(), evoPassiveIds)

        // Check unlock requirements
        val batLv4 = WeaponInstance(1, WeaponType.BAT, Rarity.EPIC, level = 4)
        val batLv5 = WeaponInstance(1, WeaponType.BAT, Rarity.EPIC, level = 5)
        val batEvo = WeaponInstance(1, WeaponType.BAT, Rarity.AWAKENED, level = 6, isEvolved = true)

        assertFalse("Lv 4 cannot evolve", GameCatalog.canEvolve(batLv4, mapOf("might" to 5), emptySet()))
        assertFalse("Lv 5 without passive or relic cannot evolve", GameCatalog.canEvolve(batLv5, emptyMap(), emptySet()))
        assertTrue("Lv 5 with paired passive CAN evolve", GameCatalog.canEvolve(batLv5, mapOf("might" to 1), emptySet()))
        assertTrue("Lv 5 with alt relic CAN evolve", GameCatalog.canEvolve(batLv5, emptyMap(), setOf("titan_knuckle")))
        assertFalse("Already evolved cannot evolve again", GameCatalog.canEvolve(batEvo, mapOf("might" to 5), setOf("titan_knuckle")))
    }

    @Test
    fun levelUpDraftPrioritizesEvolutionRespectsSlotCapsAndRerolls() {
        val rng = Random(42)
        val weapons = listOf(
            WeaponInstance(1, WeaponType.BAT, Rarity.EPIC, level = 5),
            WeaponInstance(2, WeaponType.SLINGSHOT, Rarity.UNCOMMON, level = 2),
        )
        val draftWithEvo = GameCatalog.buildLevelUpDraft(
            weapons = weapons,
            ownedPassives = mapOf("might" to 1),
            ownedRelicIds = emptySet(),
            rng = rng,
        )
        assertEquals(3, draftWithEvo.size)
        assertEquals(DraftCardKind.EVOLUTION, draftWithEvo.first().kind)
        assertEquals("Titan Smasher", draftWithEvo.first().title)

        // Maxed 6 weapons + 6 maxed passives -> only stat boon fallbacks, no NEW_WEAPON / PASSIVE_NEW
        val maxedWeapons = WeaponType.entries.take(GameCatalog.MAX_WEAPONS).mapIndexed { i, wt ->
            WeaponInstance(i + 1, wt, Rarity.AWAKENED, level = 6, isEvolved = true)
        }
        val maxedPassives = GameCatalog.allPassives.take(GameCatalog.MAX_PASSIVES).associate { it.id to 5 }
        val fallbackDraft = GameCatalog.buildLevelUpDraft(
            weapons = maxedWeapons,
            ownedPassives = maxedPassives,
            ownedRelicIds = emptySet(),
            rng = rng,
        )
        assertEquals(3, fallbackDraft.size)
        assertTrue(fallbackDraft.all { it.kind == DraftCardKind.STAT_BOON })

        // Reroll integration on engine
        val engine = makeEngine()
        engine.startNewRun(HeroType.SPUD)
        assertEquals(2, engine.rerollsLeft)
        engine.pendingLevels = 1
        engine.openLevelUp()
        assertEquals(GameScreen.LEVEL_UP, engine.screen)
        engine.rerollDraft()
        assertEquals(1, engine.rerollsLeft)
        engine.rerollDraft()
        assertEquals(0, engine.rerollsLeft)
        val lastChoices = engine.draftChoices.map { it.id }
        engine.rerollDraft() // no rerolls left -> unchanged
        assertEquals(lastChoices, engine.draftChoices.map { it.id })
    }

    @Test
    fun statCapsAndLifestealHealBudgetAreStrictlyEnforced() {
        val extreme = GameCatalog.clampStats(
            PlayerStats(
                maxHp = 9999f,
                speed = 99f,
                dmgMult = 50f,
                atkSpd = 99f,
                critChance = 0.99f,
                critDmg = 99f,
                knockbackMult = 99f,
                aoe = 99f,
                hpRegen = 99f,
                lifeSteal = 0.99f,
                armor = 0.95f,
                magnet = 99f,
                slamCdMult = 0.05f,
                dashCdMult = 0.05f,
                maxShield = 20,
            )
        )
        assertEquals(GameCatalog.MAX_ARMOR, extreme.armor, 0.0001f)
        assertEquals(GameCatalog.MAX_LIFESTEAL, extreme.lifeSteal, 0.0001f)
        assertEquals(GameCatalog.MAX_CRIT_CHANCE, extreme.critChance, 0.0001f)
        assertEquals(GameCatalog.MAX_CRIT_DMG, extreme.critDmg, 0.0001f)
        assertEquals(GameCatalog.MAX_ATK_SPD, extreme.atkSpd, 0.0001f)
        assertEquals(GameCatalog.MAX_AOE, extreme.aoe, 0.0001f)
        assertEquals(GameCatalog.MAX_KNOCKBACK, extreme.knockbackMult, 0.0001f)
        assertEquals(GameCatalog.MAX_MOVE_SPEED, extreme.speed, 0.0001f)
        assertEquals(GameCatalog.MAX_REGEN, extreme.hpRegen, 0.0001f)
        assertEquals(GameCatalog.MIN_COOLDOWN_MULT, extreme.slamCdMult, 0.0001f)
        assertEquals(GameCatalog.MIN_COOLDOWN_MULT, extreme.dashCdMult, 0.0001f)
        assertEquals(GameCatalog.MAX_SHIELD, extreme.maxShield)

        // Verify engine effective getters respect caps even with relics + Frenzy/Giant buffs
        val engine = makeEngine()
        engine.startNewRun(HeroType.AMOG)
        engine.stats = extreme
        engine.frenzyTimer = 4f
        engine.giantTimer = 4f
        GameCatalog.allRelics.forEach { engine.grantRelic(it) }

        assertTrue(engine.effectiveArmor() <= GameCatalog.MAX_ARMOR)
        assertTrue(engine.effectiveCritChance() <= GameCatalog.MAX_CRIT_CHANCE)
        assertTrue(engine.effectiveAtkSpd() <= GameCatalog.MAX_ATK_SPD)
        assertTrue(engine.effectiveAoe() <= GameCatalog.MAX_AOE)
        assertTrue(engine.effectiveKnockback() <= GameCatalog.MAX_KNOCKBACK)
        assertTrue(engine.effectiveMoveSpeed() <= GameCatalog.MAX_MOVE_SPEED)
        assertTrue(engine.effectiveSlamCd() >= engine.hero.abilityCd * GameCatalog.MIN_COOLDOWN_MULT - 0.001f)
        assertTrue(engine.effectiveDashCd() >= engine.dashBaseCd * GameCatalog.MIN_COOLDOWN_MULT - 0.001f)

        // Verify lifesteal per-second heal budget prevents massive facetank healing
        engine.playerHp = 50f
        engine.lifeStealHealBudget = engine.stats.maxHp * GameCatalog.MAX_LIFESTEAL_HEAL_PER_SEC_RATIO
        val maxAllowedHeal = engine.lifeStealHealBudget
        val blobDef = GameCatalog.allMonsters.first { it.id == "blob" }
        val dummy = Enemy(999, blobDef, 1f, 1f, 50000f, 50000f, 1f, 0f)
        engine.hitEnemy(dummy, 20000f, 0f, 0f, WeaponType.BAT)
        assertEquals(50f + maxAllowedHeal, engine.playerHp, 0.5f)
    }

    @Test
    fun wave1To10EnemyTtkAndBossScalingAreTight() {
        val blob = GameCatalog.allMonsters.first { it.id == "blob" }
        val batLv1 = GameCatalog.weaponLevelSpec(WeaponType.BAT, 1)
        val hitsToKillBlob = kotlin.math.ceil(blob.hp / batLv1.damage.toDouble()).toInt()
        assertTrue("Wave 1 Blob should take 2-3 hits with Lv 1 Bat (not 1-shot!), got $hitsToKillBlob", hitsToKillBlob in 2..3)

        var prevMult = 0f
        for (w in 1..10) {
            val m = GameCatalog.enemyHpMultiplier(w, Difficulty.NORMAL)
            assertTrue("Wave $w HP mult ($m) > Wave ${w - 1} ($prevMult)", m > prevMult)
            prevMult = m
        }
        val w10Mult = GameCatalog.enemyHpMultiplier(10, Difficulty.NORMAL)
        assertTrue("Wave 10 HP mult ($w10Mult) should be 6x-10x Wave 1", w10Mult in 6.0f..10.5f)

        val boss5 = GameCatalog.bossHp(5, Difficulty.NORMAL)
        val boss10 = GameCatalog.bossHp(10, Difficulty.NORMAL)
        assertTrue("Wave 5 Boss HP ($boss5) fair mid-game fight", boss5 in 400f..700f)
        assertTrue("Wave 10 Boss HP ($boss10) earned climax", boss10 in 1500f..2400f)
    }

    @Test
    fun powerupsRelicEvolutionAndTelemetryAndPcInputsWorkCleanly() {
        var silverRecordedTotal = 0
        val engine = makeEngine(onRunEnded = { _, _, _, deltaSilver -> silverRecordedTotal += deltaSilver })
        engine.startNewRun(HeroType.FOX)
        assertEquals(3, engine.rerollsLeft) // Fox +1 luck reroll bonus

        // Safe PC move & aim helpers
        engine.setMoveInput(1f, 1f)
        assertEquals(1f, hypot(engine.moveInputX, engine.moveInputZ), 0.001f)
        engine.setMoveInput(Float.NaN, 5f)
        assertEquals(0f, engine.moveInputX, 0.001f)

        engine.setAimDirection(3f, 4f)
        assertTrue(engine.aimOverrideActive)
        assertEquals(0.6f, engine.aimDirX, 0.001f)
        assertEquals(0.8f, engine.aimDirZ, 0.001f)
        engine.clearAimOverride()
        assertFalse(engine.aimOverrideActive)

        // Frenzy/Giant tuned durations
        engine.pickups.add(WorldPickup(engine.playerX, engine.playerZ, PickupKind.FRENZY))
        engine.pickups.add(WorldPickup(engine.playerX, engine.playerZ, PickupKind.GIANT))
        engine.updateGemsAndPickups(0.016f)
        assertTrue("Frenzy duration tuned to ~4.0s", engine.frenzyTimer in 3.8f..4.05f)
        assertTrue("Giant duration tuned to ~4.0s", engine.giantTimer in 3.8f..4.05f)

        // Weapon damage telemetry feeds breakdown
        val blobDef = GameCatalog.allMonsters.first { it.id == "blob" }
        val target = Enemy(500, blobDef, 1f, 0f, 500f, 500f, 5f, 0f)
        engine.runElapsedTime = 10f
        engine.hitEnemy(target, 40f, 0f, 0f, WeaponType.BOOMERANG)
        engine.upgradeOrAddWeapon(WeaponType.BAT)
        engine.hitEnemy(target, 60f, 0f, 0f, WeaponType.BAT)
        engine.pushHudSnapshot()

        val breakdown = engine.hudState.value.weaponDamageBreakdown
        assertEquals(2, breakdown.size)
        val totalShare = breakdown.sumOf { it.shareRatio.toDouble() }.toFloat()
        assertTrue("Share ratios should sum to ~1.0, got $totalShare", abs(totalShare - 1f) < 0.01f)
        assertTrue(breakdown.first().damageDealt >= breakdown.last().damageDealt)

        // Evolution via Relic/Chest pickup
        repeat(4) { engine.upgradeOrAddWeapon(WeaponType.BOOMERANG) }
        engine.upgradeOrAddPassive("agility")
        assertTrue(GameCatalog.canEvolve(engine.weapons.first { it.type == WeaponType.BOOMERANG }, engine.ownedPassives, emptySet()))
        engine.pickups.add(WorldPickup(engine.playerX, engine.playerZ, PickupKind.RELIC))
        engine.updateGemsAndPickups(0.016f)
        val boom = engine.weapons.first { it.type == WeaponType.BOOMERANG }
        assertTrue("Chest pickup should evolve ready weapon!", boom.isEvolved)
        assertEquals(6, boom.level)
        assertEquals("Cyclone Chakram", boom.displayName)
        assertEquals(Rarity.AWAKENED, boom.rarity)

        // Pause toggle & Victory -> Endless without double-awarding silver
        engine.togglePause()
        assertEquals(GameScreen.PAUSED, engine.screen)
        engine.togglePause()
        assertEquals(GameScreen.PLAYING, engine.screen)

        engine.wave = GameCatalog.VICTORY_WAVE
        engine.wavePendingSpawns = 0
        engine.enemies.clear()
        engine.bossSpawned = true
        engine.update(0.016f) // clears Wave 10 -> VICTORY
        assertEquals(GameScreen.VICTORY, engine.screen)
        val victorySilver = silverRecordedTotal
        assertTrue(victorySilver > 0)

        engine.continueEndless()
        assertTrue(engine.isEndless)
        assertEquals(11, engine.wave)
        assertEquals(GameScreen.PLAYING, engine.screen)

        engine.endRun()
        assertEquals(GameScreen.GAME_OVER, engine.screen)
        assertTrue("Endless silver should only add delta, not double-pay", silverRecordedTotal >= victorySilver && silverRecordedTotal < victorySilver * 2)
    }
}
