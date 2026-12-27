package com.example.game

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

data class RoomWall(val x: Float, val z: Float, val w: Float, val d: Float)

data class BiomePad(
    val name: String,
    val x: Float,
    val z: Float,
    val w: Float,
    val d: Float,
    val floorHex: Long,
    val borderHex: Long,
    val perkDesc: String,
    val unlockWave: Int = 1,
)

data class BarrierWall(
    val x: Float,
    val z: Float,
    val w: Float,
    val d: Float,
    val unlockWave: Int,
    val colorHex: Long,
)

data class RoomCenter(val x: Float, val z: Float, val unlockWave: Int = 1)
data class JumpPad(val x: Float, val z: Float)
data class Campfire(val x: Float, val z: Float, val r: Float = 3.5f, val unlockWave: Int = 1)
data class Teleporter(
    val fromX: Float,
    val fromZ: Float,
    val toX: Float,
    val toZ: Float,
    val colorHex: Long,
)

private data class BiomeTheme(
    val name: String,
    val floorHex: Long,
    val borderHex: Long,
    val perkDesc: String,
)

/**
 * Multi-room, multi-biome world that keeps dropping gates and expanding every 5 waves
 * from Wave 1 all the way up to Wave 1000 (200 tiers, 19,284 x 19,284 world units).
 *
 * Outer frontier rings are computed deterministically on demand in O(1) so collision,
 * rendering, and minimap stay fast even at Wave 1000.
 */
object PlaygroundWorld {
    const val BASE_HALF = 90f
    const val RING_STEP = 48f
    const val CORNER_UNLOCK_WAVE = 6
    const val MAX_EXPANSION_WAVE = 1000
    const val MAX_TIER = 200
    const val UNIT = 26f // Render scale: 1 world unit -> 26 canvas px

    /**
     * Tier 0 (W1–5): Courtyard + 4 cardinal wings (4 corners sealed until W6).
     * Tier 1 (W6–10): Corners open (±90). Outer gates at ±90 drop at W11.
     * Tier 2..199 (W11–999): Adds +48 units per side every 5 waves.
     * Tier 200 (W1000+): Final outer ring opens (±9642, full 19,284x19,284 arena).
     */
    fun expansionTier(wave: Int): Int = when {
        wave < CORNER_UNLOCK_WAVE -> 0
        wave >= MAX_EXPANSION_WAVE -> MAX_TIER
        else -> (1 + (wave - CORNER_UNLOCK_WAVE) / 5).coerceAtMost(MAX_TIER - 1)
    }

    fun nextGateWave(wave: Int): Int? = when {
        wave < CORNER_UNLOCK_WAVE -> CORNER_UNLOCK_WAVE
        wave >= MAX_EXPANSION_WAVE -> null
        else -> (CORNER_UNLOCK_WAVE + expansionTier(wave) * 5).coerceAtMost(MAX_EXPANSION_WAVE)
    }

    fun currentArenaHalf(wave: Int): Float {
        val t = expansionTier(wave)
        return if (t <= 1) BASE_HALF else BASE_HALF + (t - 1) * RING_STEP
    }

    fun unlockedRingCount(wave: Int): Int = (expansionTier(wave) - 1).coerceAtLeast(0)

    fun ringUnlockWave(ring: Int): Int = when {
        ring <= 0 -> 1
        ring >= MAX_TIER - 1 -> MAX_EXPANSION_WAVE
        else -> CORNER_UNLOCK_WAVE + ring * 5
    }

    private val gatePalette = longArrayOf(
        0xFF38BDF8L,
        0xFFFF6B35L,
        0xFFC084FCL,
        0xFF2ED573L,
        0xFFFACC15L,
        0xFFF472B6L,
    )

    fun gateColorForTier(tier: Int): Long = gatePalette[tier.coerceAtLeast(0) % gatePalette.size]

    val roomWalls = listOf(
        // Inner Courtyard walls (±24) with wide N/S/E/W gateways
        RoomWall(-20f, -24f, 24f, 1.8f),
        RoomWall(20f, -24f, 24f, 1.8f),
        RoomWall(-20f, 24f, 24f, 1.8f),
        RoomWall(20f, 24f, 24f, 1.8f),
        RoomWall(-24f, -16f, 1.8f, 14f),
        RoomWall(-24f, 16f, 1.8f, 14f),
        RoomWall(24f, -16f, 1.8f, 14f),
        RoomWall(24f, 16f, 1.8f, 14f),
        // Outer Biome divider walls (±30)
        RoomWall(-30f, -58f, 1.8f, 32f),
        RoomWall(30f, -58f, 1.8f, 32f),
        RoomWall(-30f, 58f, 1.8f, 32f),
        RoomWall(30f, 58f, 1.8f, 32f),
        RoomWall(-58f, -30f, 32f, 1.8f),
        RoomWall(-58f, 30f, 32f, 1.8f),
        RoomWall(58f, -30f, 32f, 1.8f),
        RoomWall(58f, 30f, 32f, 1.8f),
    )

    // Energy gates sealing the 4 corner biomes until Wave 6 (after Wave 5)
    val sealedBarriers = listOf(
        BarrierWall(-30f, -60f, 1.4f, 60f, CORNER_UNLOCK_WAVE, 0xFFFF6B35L),
        BarrierWall(-60f, -30f, 60f, 1.4f, CORNER_UNLOCK_WAVE, 0xFFFF6B35L),
        BarrierWall(30f, -60f, 1.4f, 60f, CORNER_UNLOCK_WAVE, 0xFF38BDF8L),
        BarrierWall(60f, -30f, 60f, 1.4f, CORNER_UNLOCK_WAVE, 0xFF38BDF8L),
        BarrierWall(-30f, 60f, 1.4f, 60f, CORNER_UNLOCK_WAVE, 0xFFC084FCL),
        BarrierWall(-60f, 30f, 60f, 1.4f, CORNER_UNLOCK_WAVE, 0xFFC084FCL),
        BarrierWall(30f, 60f, 1.4f, 60f, CORNER_UNLOCK_WAVE, 0xFF2ED573L),
        BarrierWall(60f, 30f, 60f, 1.4f, CORNER_UNLOCK_WAVE, 0xFF2ED573L),
    )

    /**
     * Glowing outer perimeter energy gates around ±currentArenaHalf(wave) that drop every 5 waves
     * until Wave 1000. Empty during Waves 1–5 (corner gates active) and at Wave 1000+ (world maxed).
     */
    fun outerFrontierGates(wave: Int): List<BarrierWall> {
        val nextW = nextGateWave(wave) ?: return emptyList()
        val tier = expansionTier(wave)
        if (tier < 1) return emptyList()
        val h = currentArenaHalf(wave)
        val col = gateColorForTier(tier)
        val span = h * 2f
        val thick = 1.6f
        return listOf(
            BarrierWall(0f, -h, span, thick, nextW, col),
            BarrierWall(0f, h, span, thick, nextW, col),
            BarrierWall(-h, 0f, thick, span, nextW, col),
            BarrierWall(h, 0f, thick, span, nextW, col),
        )
    }

    val biomePads = listOf(
        BiomePad("Lava Foundry", -58f, -58f, 52f, 52f, 0xFF4B1D1D, 0xFFFF6B35, "+10% DMG • Burns Foes", unlockWave = CORNER_UNLOCK_WAVE),
        BiomePad("Frost Garden", 58f, -58f, 52f, 52f, 0xFF163349, 0xFF38BDF8, "Chills Foes -26% SPD", unlockWave = CORNER_UNLOCK_WAVE),
        BiomePad("Neon Arcade", -58f, 58f, 52f, 52f, 0xFF2E1A47, 0xFFC084FC, "+10% ATK SPD • -8% CD", unlockWave = CORNER_UNLOCK_WAVE),
        BiomePad("Mossy Ruins", 58f, 58f, 52f, 52f, 0xFF16382B, 0xFF2ED573, "+1.0 HP/s Regen", unlockWave = CORNER_UNLOCK_WAVE),
        BiomePad("Crystal Cavern", -58f, 0f, 52f, 56f, 0xFF241C42, 0xFFEB59D9, "+8% Crit Chance"),
        BiomePad("Desert Oasis", 58f, 0f, 52f, 56f, 0xFF5C4526, 0xFFFAC740, "+15% Gold & XP"),
        BiomePad("North Citadel", 0f, -58f, 56f, 52f, 0xFF2E364D, 0xFFFAD152, "+8% Armor & +12% KB"),
        BiomePad("Campfire Vault", 0f, 58f, 56f, 52f, 0xFF332921, 0xFFF59438, "+8% Speed & +10% Magnet"),
    )

    private val frontierThemes = listOf(
        BiomeTheme("Lava Foundry", 0xFF4B1D1D, 0xFFFF6B35, "+10% DMG • Burns Foes"),
        BiomeTheme("Frost Garden", 0xFF163349, 0xFF38BDF8, "Chills Foes -26% SPD"),
        BiomeTheme("Neon Arcade", 0xFF2E1A47, 0xFFC084FC, "+10% ATK SPD • -8% CD"),
        BiomeTheme("Mossy Ruins", 0xFF16382B, 0xFF2ED573, "+1.0 HP/s Regen"),
        BiomeTheme("Crystal Cavern", 0xFF241C42, 0xFFEB59D9, "+8% Crit Chance"),
        BiomeTheme("Desert Oasis", 0xFF5C4526, 0xFFFAC740, "+15% Gold & XP"),
        BiomeTheme("North Citadel", 0xFF2E364D, 0xFFFAD152, "+8% Armor & +12% KB"),
        BiomeTheme("Campfire Vault", 0xFF332921, 0xFFF59438, "+8% Speed & +10% Magnet"),
        BiomeTheme("Void Rift", 0xFF1B1033, 0xFFA855F7, "+12% DMG • +6% Crit"),
        BiomeTheme("Solar Dunes", 0xFF543310, 0xFFFBBF24, "+20% Gold • +8% Speed"),
        BiomeTheme("Emerald Sanctum", 0xFF0E3A2F, 0xFF34D399, "+1.4 HP/s Regen • +6% Armor"),
        BiomeTheme("Starlight Spire", 0xFF11264D, 0xFF60A5FA, "+20% XP • -10% CDs"),
    )

    val roomCenters = listOf(
        RoomCenter(-58f, -58f, CORNER_UNLOCK_WAVE), RoomCenter(58f, -58f, CORNER_UNLOCK_WAVE),
        RoomCenter(-58f, 58f, CORNER_UNLOCK_WAVE), RoomCenter(58f, 58f, CORNER_UNLOCK_WAVE),
        RoomCenter(-58f, 0f), RoomCenter(58f, 0f),
        RoomCenter(0f, -58f), RoomCenter(0f, 58f),
    )

    fun unlockedRoomCenters(wave: Int): List<RoomCenter> {
        val base = roomCenters.filter { wave >= it.unlockWave }
        val rings = unlockedRingCount(wave)
        if (rings <= 0) return base
        val extra = ArrayList<RoomCenter>(8)
        // Include cardinal centers in the newest unlocked ring (and mid ring) so crates/shrines expand outward
        val outerRing = rings
        val outerDist = BASE_HALF + (outerRing - 0.5f) * RING_STEP
        val w = ringUnlockWave(outerRing)
        extra.add(RoomCenter(0f, -outerDist, w))
        extra.add(RoomCenter(0f, outerDist, w))
        extra.add(RoomCenter(-outerDist, 0f, w))
        extra.add(RoomCenter(outerDist, 0f, w))
        if (outerRing >= 2) {
            val midRing = (outerRing + 1) / 2
            val midDist = BASE_HALF + (midRing - 0.5f) * RING_STEP
            val mw = ringUnlockWave(midRing)
            extra.add(RoomCenter(midDist, -midDist, mw))
            extra.add(RoomCenter(-midDist, midDist, mw))
        }
        return base + extra
    }

    fun isBiomeUnlocked(b: BiomePad, wave: Int): Boolean =
        wave >= b.unlockWave

    /**
     * Exact non-overlapping grid band index:
     *   -1 = [-90, -30), 0 = [-30, 30], +1 = (30, 90]
     *   +k (k>=2) = (90 + (k-2)*48, 90 + (k-1)*48]
     *   -k (k>=2) = [-(90 + (k-1)*48), -(90 + (k-2)*48))
     */
    fun bandIndex(coord: Float): Int = when {
        coord < -BASE_HALF -> -(2 + ((-coord - BASE_HALF) / RING_STEP).toInt())
        coord < -30f -> -1
        coord <= 30f -> 0
        coord <= BASE_HALF -> 1
        else -> 2 + ((coord - BASE_HALF) / RING_STEP).toInt()
    }

    fun bandBounds(b: Int): Pair<Float, Float> = when {
        b == 0 -> -30f to 30f
        b == 1 -> 30f to BASE_HALF
        b == -1 -> -BASE_HALF to -30f
        b >= 2 -> (BASE_HALF + (b - 2) * RING_STEP) to (BASE_HALF + (b - 1) * RING_STEP)
        else -> -(BASE_HALF + (-b - 1) * RING_STEP) to -(BASE_HALF + (-b - 2) * RING_STEP)
    }

    fun ringOfBand(bx: Int, bz: Int): Int {
        val m = maxOf(abs(bx), abs(bz))
        return if (m <= 1) 0 else m - 1
    }

    private fun hashCell(bx: Int, bz: Int): Int {
        var h = bx * 374761393 + bz * 668265263
        h = (h xor (h shr 13)) * 1274126177
        return (h xor (h shr 16)) and 0x7FFFFFFF
    }

    fun frontierBiomePad(bx: Int, bz: Int): BiomePad? {
        val ring = ringOfBand(bx, bz)
        if (ring <= 0 || ring >= MAX_TIER) return null
        val (x0, x1) = bandBounds(bx)
        val (z0, z1) = bandBounds(bz)
        val pad = 4f
        val theme = frontierThemes[hashCell(bx, bz) % frontierThemes.size]
        return BiomePad(
            name = theme.name,
            x = (x0 + x1) * 0.5f,
            z = (z0 + z1) * 0.5f,
            w = (x1 - x0) - pad,
            d = (z1 - z0) - pad,
            floorHex = theme.floorHex,
            borderHex = theme.borderHex,
            perkDesc = "R$ring • ${theme.perkDesc}",
            unlockWave = ringUnlockWave(ring),
        )
    }

    /**
     * Two compact diagonal pillars well inside each frontier cell so every corridor and
     * center chest spot remains wide open, while keeping collision strictly O(1).
     */
    fun frontierPillars(bx: Int, bz: Int): List<RoomWall> {
        val ring = ringOfBand(bx, bz)
        if (ring <= 0 || ring >= MAX_TIER) return emptyList()
        val (x0, x1) = bandBounds(bx)
        val (z0, z1) = bandBounds(bz)
        val cx = (x0 + x1) * 0.5f
        val cz = (z0 + z1) * 0.5f
        val ox = (x1 - x0) * 0.27f
        val oz = (z1 - z0) * 0.27f
        val flip = (hashCell(bx, bz) and 1) == 0
        return if (flip) {
            listOf(
                RoomWall(cx - ox, cz - oz, 2.8f, 2.8f),
                RoomWall(cx + ox, cz + oz, 2.8f, 2.8f),
            )
        } else {
            listOf(
                RoomWall(cx + ox, cz - oz, 2.8f, 2.8f),
                RoomWall(cx - ox, cz + oz, 2.8f, 2.8f),
            )
        }
    }

    fun visibleFrontierCells(
        minX: Float,
        maxX: Float,
        minZ: Float,
        maxZ: Float,
        maxRing: Int,
    ): List<Pair<Int, Int>> {
        if (maxRing <= 0) return emptyList()
        val bx0 = bandIndex(minX).coerceAtLeast(-(maxRing + 1))
        val bx1 = bandIndex(maxX).coerceAtMost(maxRing + 1)
        val bz0 = bandIndex(minZ).coerceAtLeast(-(maxRing + 1))
        val bz1 = bandIndex(maxZ).coerceAtMost(maxRing + 1)
        val out = ArrayList<Pair<Int, Int>>(((bx1 - bx0 + 1) * (bz1 - bz0 + 1)).coerceAtMost(64))
        for (bx in bx0..bx1) {
            for (bz in bz0..bz1) {
                val r = ringOfBand(bx, bz)
                if (r in 1..maxRing) out.add(bx to bz)
            }
        }
        return out
    }

    fun frontierRingColor(ring: Int): Long = gateColorForTier(ring)

    val jumpPads = listOf(
        JumpPad(0f, -24f), JumpPad(0f, 24f),
        JumpPad(-24f, 0f), JumpPad(24f, 0f),
        JumpPad(-30f, -58f), JumpPad(30f, -58f),
        JumpPad(-30f, 58f), JumpPad(30f, 58f),
        JumpPad(-58f, -30f), JumpPad(58f, -30f),
        JumpPad(-58f, 30f), JumpPad(58f, 30f),
    )

    val campfires = listOf(
        Campfire(0f, 58f, 4.2f),
        Campfire(58f, 0f, 4.2f),
        Campfire(58f, 58f, 3.8f, unlockWave = CORNER_UNLOCK_WAVE),
    )

    val teleporters = listOf(
        Teleporter(-76f, 0f, 76f, 0f, 0xFFF259E6),
        Teleporter(76f, 0f, -76f, 0f, 0xFF40EBE0),
        Teleporter(0f, -76f, 0f, 76f, 0xFFFACC15),
        Teleporter(0f, 76f, 0f, -76f, 0xFF34D399),
    )

    fun currentBiomePad(x: Float, z: Float): BiomePad? {
        if (abs(x) <= BASE_HALF && abs(z) <= BASE_HALF) {
            for (b in biomePads) {
                if (abs(x - b.x) < b.w / 2f && abs(z - b.z) < b.d / 2f) return b
            }
            return null
        }
        return frontierBiomePad(bandIndex(x), bandIndex(z))
    }

    fun currentBiomeName(x: Float, z: Float): String {
        currentBiomePad(x, z)?.let { return it.name }
        return when {
            z < -18f -> "North Hall"
            z > 18f -> "South Plaza"
            else -> "Center Courtyard"
        }
    }

    fun currentBiomePerk(x: Float, z: Float): String =
        currentBiomePad(x, z)?.perkDesc ?: "Open Hub"

    private fun pushOutOfBox(
        nx: Float,
        nz: Float,
        r: Float,
        bx: Float,
        bz: Float,
        bw: Float,
        bd: Float,
    ): Pair<Float, Float> {
        val hw = bw / 2f
        val hd = bd / 2f
        val cx = nx.coerceIn(bx - hw, bx + hw)
        val cz = nz.coerceIn(bz - hd, bz + hd)
        val dx = nx - cx
        val dz = nz - cz
        val dSq = dx * dx + dz * dz
        if (dSq >= r * r) return nx to nz
        val d = sqrt(dSq)
        return if (d > 0.0001f) {
            val push = r - d
            (nx + (dx / d) * push) to (nz + (dz / d) * push)
        } else {
            val px = hw + r - abs(nx - bx)
            val pz = hd + r - abs(nz - bz)
            if (px < pz) (nx + if (nx < bx) -px else px) to nz
            else nx to (nz + if (nz < bz) -pz else pz)
        }
    }

    private fun hitsBox(x: Float, z: Float, r: Float, bx: Float, bz: Float, bw: Float, bd: Float): Boolean {
        val hw = bw / 2f
        val hd = bd / 2f
        val cx = x.coerceIn(bx - hw, bx + hw)
        val cz = z.coerceIn(bz - hd, bz + hd)
        val dx = x - cx
        val dz = z - cz
        return dx * dx + dz * dz < r * r
    }

    fun resolveWalls(x: Float, z: Float, r: Float, unlockedWave: Int = MAX_EXPANSION_WAVE): Pair<Float, Float> {
        val half = currentArenaHalf(unlockedWave)
        var nx = x.coerceIn(-half + r, half - r)
        var nz = z.coerceIn(-half + r, half - r)
        if (abs(nx) <= BASE_HALF + r + 2f && abs(nz) <= BASE_HALF + r + 2f) {
            for (w in roomWalls) {
                val res = pushOutOfBox(nx, nz, r, w.x, w.z, w.w, w.d)
                nx = res.first
                nz = res.second
            }
            for (g in sealedBarriers) {
                if (unlockedWave < g.unlockWave) {
                    val res = pushOutOfBox(nx, nz, r, g.x, g.z, g.w, g.d)
                    nx = res.first
                    nz = res.second
                }
            }
        }
        val bx = bandIndex(nx)
        val bz = bandIndex(nz)
        if (ringOfBand(bx, bz) >= 1) {
            for (p in frontierPillars(bx, bz)) {
                val res = pushOutOfBox(nx, nz, r, p.x, p.z, p.w, p.d)
                nx = res.first
                nz = res.second
            }
        }
        return nx to nz
    }

    fun hitsWall(x: Float, z: Float, r: Float, unlockedWave: Int = MAX_EXPANSION_WAVE): Boolean {
        val half = currentArenaHalf(unlockedWave)
        if (abs(x) > half - r || abs(z) > half - r) return true
        if (abs(x) <= BASE_HALF + r + 2f && abs(z) <= BASE_HALF + r + 2f) {
            for (w in roomWalls) {
                if (hitsBox(x, z, r, w.x, w.z, w.w, w.d)) return true
            }
            for (g in sealedBarriers) {
                if (unlockedWave < g.unlockWave && hitsBox(x, z, r, g.x, g.z, g.w, g.d)) return true
            }
        }
        val bx = bandIndex(x)
        val bz = bandIndex(z)
        if (ringOfBand(bx, bz) >= 1) {
            for (p in frontierPillars(bx, bz)) {
                if (hitsBox(x, z, r, p.x, p.z, p.w, p.d)) return true
            }
        }
        return false
    }

    fun sampleOpenPointNearRing(ring: Int, rng: Random): Pair<Float, Float> {
        val clamped = ring.coerceIn(1, MAX_TIER - 1)
        val dist = BASE_HALF + (clamped - 0.5f) * RING_STEP
        val offset = (rng.nextFloat() * 2f - 1f) * (dist - 12f)
        return when (rng.nextInt(4)) {
            0 -> offset to -dist
            1 -> offset to dist
            2 -> -dist to offset
            else -> dist to offset
        }
    }
}
