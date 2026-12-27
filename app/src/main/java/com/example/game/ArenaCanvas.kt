package com.example.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private sealed class RenderItem(val sortZ: Float) {
    class Wall(val wall: RoomWall) : RenderItem(wall.z + wall.d / 2f)
    class CrateItem(val crate: Crate) : RenderItem(crate.z + 0.45f)
    class CampfireItem(val cf: Campfire) : RenderItem(cf.z)
    class ShrineItem(val shrine: Shrine) : RenderItem(shrine.z + 0.35f)
    class GemItem(val gem: Gem) : RenderItem(gem.z)
    class PickupItem(val pk: WorldPickup) : RenderItem(pk.z)
    class EnemyItem(val enemy: Enemy) : RenderItem(enemy.z)
    class HeroItem(val z: Float) : RenderItem(z)
    class WeaponItem(val w: WeaponInstance, val wx: Float, val wy: Float, z: Float) : RenderItem(z)
    class ProjectileItem(val p: Projectile) : RenderItem(p.z)
    class GateItem(val wall: BarrierWall, sortZ: Float) : RenderItem(sortZ)
}

/**
 * Splits locked corner barriers around the solid ±58 room walls so glowing gates
 * sit cleanly inside the open doorway gaps instead of z-fighting across stone walls.
 */
private fun openGapSegments(g: BarrierWall): List<BarrierWall> {
    if (g.unlockWave != PlaygroundWorld.CORNER_UNLOCK_WAVE) return listOf(g)
    return if (g.w < g.d) {
        val sign = if (g.z >= 0f) 1f else -1f
        listOf(
            BarrierWall(g.x, sign * 36f, g.w, 12f, g.unlockWave, g.colorHex),
            BarrierWall(g.x, sign * 82f, g.w, 16f, g.unlockWave, g.colorHex),
        )
    } else {
        val sign = if (g.x >= 0f) 1f else -1f
        listOf(
            BarrierWall(sign * 36f, g.z, 12f, g.d, g.unlockWave, g.colorHex),
            BarrierWall(sign * 82f, g.z, 16f, g.d, g.unlockWave, g.colorHex),
        )
    }
}

@Composable
fun ArenaCanvas(
    engine: GameEngine,
    frameTick: Long,
    modifier: Modifier = Modifier,
    mouseAimScreenPos: Offset? = null,
) {
    val textMeasurer = rememberTextMeasurer(cacheSize = 256)
    val density = LocalDensity.current

    Canvas(modifier = modifier.fillMaxSize()) {
        @Suppress("UNUSED_EXPRESSION") frameTick

        val minU = 10.dp.toPx()
        val maxU = 16.dp.toPx()
        val u = (size.minDimension / 24.5f).coerceIn(minU, maxU)
        val uz = u * Z_SCALE
        val ps = (u / 26f).coerceIn(0.85f, 2.2f)
        val halfW = size.width / 2f
        val halfH = size.height / 2f

        val shakeX = if (engine.screenShakeEnabled && engine.shakeMag > 0f) (sin(engine.worldTime * 90f) * engine.shakeMag * u * 0.45f) else 0f
        val shakeZ = if (engine.screenShakeEnabled && engine.shakeMag > 0f) (cos(engine.worldTime * 110f) * engine.shakeMag * uz * 0.45f) else 0f

        val camOffX = halfW - engine.camX * u + shakeX
        val camOffY = halfH - engine.camZ * uz + shakeZ

        fun sx(wx: Float) = camOffX + wx * u
        fun sy(wz: Float) = camOffY + wz * uz

        // Soft twilight indigo backdrop + multi-layer parallax starfield for genuine 3D depth
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0A0F24), Color(0xFF172042), Color(0xFF0B1024)),
            ),
        )
        for (s in 0 until 28) {
            val depth = if (s % 3 == 0) 0.14f else if (s % 3 == 1) 0.08f else 0.04f
            val baseFx = ((s * 173 + 41) % 97) / 97f
            val baseFy = ((s * 251 + 19) % 89) / 89f
            val starX = (((baseFx * size.width - engine.camX * u * depth) % size.width) + size.width) % size.width
            val starY = (((baseFy * size.height - engine.camZ * uz * depth) % size.height) + size.height) % size.height
            val twinkle = 0.16f + 0.36f * (0.5f + 0.5f * sin(engine.worldTime * (1.2f + (s % 4) * 0.4f) + s))
            drawCircle(
                color = if (s % 3 == 0) Color(0xFF7DD3FC).copy(alpha = twinkle) else Color(0xFFE2E8F0).copy(alpha = twinkle * 0.85f),
                radius = (0.9f + depth * 9f) * ps,
                center = Offset(starX, starY),
            )
        }

        val arenaHalf = PlaygroundWorld.currentArenaHalf(engine.wave)
        val tier = PlaygroundWorld.expansionTier(engine.wave)
        val nextGate = PlaygroundWorld.nextGateWave(engine.wave)
        val hasOuterGates = tier >= 1 && nextGate != null
        val unlockedRings = PlaygroundWorld.unlockedRingCount(engine.wave)
        val viewPad = 14f
        val viewMinX = engine.camX - halfW / u - viewPad
        val viewMaxX = engine.camX + halfW / u + viewPad
        val viewMinZ = engine.camZ - halfH / uz - viewPad
        val viewMaxZ = engine.camZ + halfH / uz + viewPad
        val borderWallH = WALL_HEIGHT_U * 1.15f * u
        val tierAccent = Color(PlaygroundWorld.gateColorForTier(tier)).blendToward(Color(0xFFE2E8F0), 0.18f)

        val floorMinX = viewMinX.coerceAtLeast(-arenaHalf)
        val floorMaxX = viewMaxX.coerceAtMost(arenaHalf)
        val floorMinZ = viewMinZ.coerceAtLeast(-arenaHalf)
        val floorMaxZ = viewMaxZ.coerceAtMost(arenaHalf)

        // Outer North perimeter: low-profile recessed emitter rail when outer gates open, full 3D fortress wall otherwise
        if (viewMinZ <= -arenaHalf + borderWallH / uz + 8f && floorMaxX > floorMinX) {
            val nl = sx(floorMinX)
            val nw = (floorMaxX - floorMinX) * u
            val arenaTop = sy(-arenaHalf)
            if (hasOuterGates) {
                val railH = u * 0.30f
                drawRect(Color(0xFF1F294D), Offset(nl, arenaTop - railH), Size(nw, railH))
                drawRect(tierAccent.copy(alpha = 0.50f), Offset(nl, arenaTop - railH * 0.38f), Size(nw, railH * 0.38f))
            } else {
                val extL = if (floorMinX <= -arenaHalf + 0.01f) u * 0.55f else 0f
                val extR = if (floorMaxX >= arenaHalf - 0.01f) u * 0.55f else 0f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF3E4C82), Color(0xFF232C52), Color(0xFF181F3D)),
                        startY = arenaTop - borderWallH,
                        endY = arenaTop,
                    ),
                    topLeft = Offset(nl - extL, arenaTop - borderWallH),
                    size = Size(nw + extL + extR, borderWallH),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF6374B2), Color(0xFF43528A)),
                        startY = arenaTop - borderWallH - u * 0.42f,
                        endY = arenaTop - borderWallH,
                    ),
                    topLeft = Offset(nl - extL, arenaTop - borderWallH - u * 0.42f),
                    size = Size(nw + extL + extR, u * 0.42f),
                )
                drawLine(WarmBrass.copy(alpha = 0.55f), Offset(nl - extL, arenaTop - borderWallH), Offset(nl + nw + extR, arenaTop - borderWallH), 1.8f * ps)
                var nx = floor((floorMinX + arenaHalf) / 4f) * 4f - arenaHalf + 4f
                if (nx < -arenaHalf + 4f) nx = -arenaHalf + 4f
                while (nx < floorMaxX - 0.5f) {
                    drawLine(Color(0xFF141B36).copy(alpha = 0.65f), Offset(sx(nx), arenaTop - borderWallH + u * 0.06f), Offset(sx(nx), arenaTop), 1.5f * ps)
                    drawLine(Color(0xFF6E82BD).copy(alpha = 0.22f), Offset(sx(nx) + 1.4f * ps, arenaTop - borderWallH + u * 0.08f), Offset(sx(nx) + 1.4f * ps, arenaTop - u * 0.08f), 1.1f * ps)
                    nx += 4f
                }
            }
        }

        // Courtyard 2.5D base floor (viewport-clipped for fast rendering at Wave 1000)
        if (floorMaxX > floorMinX && floorMaxZ > floorMinZ) {
            drawRect(
                color = Color(0xFF1B223E),
                topLeft = Offset(sx(floorMinX), sy(floorMinZ)),
                size = Size((floorMaxX - floorMinX) * u, (floorMaxZ - floorMinZ) * uz),
            )
        }

        // Subtle checkered stone deck tiles (strictly snapped & clamped inside ±arenaHalf)
        val tileStep = 4f
        val startTileX = floor(floorMinX / tileStep).toInt()
        val endTileX = floor(floorMaxX / tileStep).toInt()
        val startTileZ = floor(floorMinZ / tileStep).toInt()
        val endTileZ = floor(floorMaxZ / tileStep).toInt()
        for (ix in startTileX..endTileX) {
            val x0 = (ix * tileStep).coerceAtLeast(-arenaHalf)
            val x1 = ((ix + 1) * tileStep).coerceAtMost(arenaHalf)
            if (x1 <= x0) continue
            for (iz in startTileZ..endTileZ) {
                if (((ix + iz) and 1) != 0) continue
                val z0 = (iz * tileStep).coerceAtLeast(-arenaHalf)
                val z1 = ((iz + 1) * tileStep).coerceAtMost(arenaHalf)
                if (z1 <= z0) continue
                drawRect(
                    color = Color(0xFF222A4B),
                    topLeft = Offset(sx(x0), sy(z0)),
                    size = Size((x1 - x0) * u, (z1 - z0) * uz),
                )
            }
        }

        // Inner Ambient Occlusion gradients hugging North & West perimeter walls
        if (floorMaxX > floorMinX && floorMaxZ > floorMinZ) {
            if (viewMinZ <= -arenaHalf + 3f) {
                val topY = sy(-arenaHalf)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF060A1B).copy(alpha = 0.36f), Color.Transparent),
                        startY = topY,
                        endY = topY + u * 1.4f,
                    ),
                    topLeft = Offset(sx(floorMinX), topY),
                    size = Size((floorMaxX - floorMinX) * u, u * 1.4f),
                )
            }
            if (viewMinX <= -arenaHalf + 3f) {
                val leftX = sx(-arenaHalf)
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF060A1B).copy(alpha = 0.30f), Color.Transparent),
                        startX = leftX,
                        endX = leftX + u * 1.2f,
                    ),
                    topLeft = Offset(leftX, sy(floorMinZ)),
                    size = Size(u * 1.2f, (floorMaxZ - floorMinZ) * uz),
                )
            }
        }

        // Cardinal inlaid energy walkways (soft recessed teal-slate runners)
        val roadFill = Color(0xFF38BDF8).copy(alpha = 0.055f)
        val roadEdge = Color(0xFF7DD3FC).copy(alpha = 0.16f)
        if (floorMaxZ > floorMinZ) {
            drawRect(roadFill, Offset(sx(-2.6f), sy(floorMinZ)), Size(5.2f * u, (floorMaxZ - floorMinZ) * uz))
            drawLine(roadEdge, Offset(sx(-2.6f), sy(floorMinZ)), Offset(sx(-2.6f), sy(floorMaxZ)), strokeWidth = 1.2f * ps)
            drawLine(roadEdge, Offset(sx(2.6f), sy(floorMinZ)), Offset(sx(2.6f), sy(floorMaxZ)), strokeWidth = 1.2f * ps)
            drawLine(roadEdge.copy(alpha = 0.10f), Offset(sx(0f), sy(floorMinZ)), Offset(sx(0f), sy(floorMaxZ)), strokeWidth = 1.6f * ps)
        }
        if (floorMaxX > floorMinX) {
            drawRect(roadFill, Offset(sx(floorMinX), sy(-2.6f)), Size((floorMaxX - floorMinX) * u, 5.2f * uz))
            drawLine(roadEdge, Offset(sx(floorMinX), sy(-2.6f)), Offset(sx(floorMaxX), sy(-2.6f)), strokeWidth = 1.2f * ps)
            drawLine(roadEdge, Offset(sx(floorMinX), sy(2.6f)), Offset(sx(floorMaxX), sy(2.6f)), strokeWidth = 1.2f * ps)
            drawLine(roadEdge.copy(alpha = 0.10f), Offset(sx(floorMinX), sy(0f)), Offset(sx(floorMaxX), sy(0f)), strokeWidth = 1.6f * ps)
        }

        // Inner 8 Biome Pads (raised 3D beveled stone terraces + south lip thickness)
        val slabLip = u * 0.22f
        for (b in PlaygroundWorld.biomePads) {
            if (b.x + b.w / 2f < viewMinX || b.x - b.w / 2f > viewMaxX || b.z + b.d / 2f < viewMinZ || b.z - b.d / 2f > viewMaxZ) continue
            val bl = sx(b.x - b.w / 2f)
            val bt = sy(b.z - b.d / 2f)
            val bw = b.w * u
            val bd = b.d * uz
            val bcx = sx(b.x)
            val bcy = sy(b.z)
            val borderCol = Color(b.borderHex).blendToward(Color(0xFFE2E8F0), 0.14f)
            val floorCol = Color(b.floorHex).blendToward(DeepTwilight, 0.26f)
            val unlocked = PlaygroundWorld.isBiomeUnlocked(b, engine.wave)

            // 3D terrace south cliff thickness + drop shadow
            drawRoundRect(
                color = Color(0xFF060A1B).copy(alpha = 0.36f),
                topLeft = Offset(bl + u * 0.10f, bt + slabLip + u * 0.08f),
                size = Size(bw, bd),
                cornerRadius = CornerRadius(u * 0.95f, uz * 0.95f),
            )
            drawRoundRect(
                color = floorCol.mulShade(0.55f),
                topLeft = Offset(bl, bt + slabLip),
                size = Size(bw, bd),
                cornerRadius = CornerRadius(u * 0.90f, uz * 0.90f),
            )
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        floorCol.blendToward(borderCol, 0.16f),
                        floorCol,
                        floorCol.blendToward(DeepTwilight, 0.36f),
                    ),
                    center = Offset(bcx - bw * 0.12f, bcy - bd * 0.12f),
                    radius = (bw.coerceAtLeast(bd) * 0.68f).coerceAtLeast(10f),
                ),
                topLeft = Offset(bl, bt),
                size = Size(bw, bd),
                cornerRadius = CornerRadius(u * 0.9f, uz * 0.9f),
            )
            val inset = 4.5f * ps
            drawRoundRect(
                color = borderCol.copy(alpha = if (unlocked) 0.16f else 0.08f),
                topLeft = Offset(bl + inset, bt + inset),
                size = Size((bw - inset * 2f).coerceAtLeast(1f), (bd - inset * 2f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(u * 0.72f, uz * 0.72f),
                style = Stroke(width = 1.2f * ps),
            )
            drawRoundRect(
                color = borderCol.copy(alpha = if (unlocked) 0.58f else 0.34f),
                topLeft = Offset(bl, bt),
                size = Size(bw, bd),
                cornerRadius = CornerRadius(u * 0.9f, uz * 0.9f),
                style = Stroke(width = 2.4f * ps),
            )
            drawBiomeLandmarks25D(b, bcx, bcy, u, uz, ps, engine.worldTime)

            if (!unlocked) {
                drawRoundRect(
                    color = Color(0xFF0A0F24).copy(alpha = 0.62f),
                    topLeft = Offset(bl, bt),
                    size = Size(bw, bd),
                    cornerRadius = CornerRadius(u * 0.9f, uz * 0.9f),
                )
                val pulse = 0.78f + sin(engine.worldTime * 2.6f) * 0.18f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(borderCol.copy(alpha = 0.22f * pulse), Color.Transparent),
                        center = Offset(bcx, bcy),
                        radius = 3.2f * u,
                    ),
                    radius = 3.2f * u,
                    center = Offset(bcx, bcy),
                )
                drawRoundRect(borderCol.mulShade(0.65f), Offset(bcx - u * 0.72f, bcy - u * 0.34f), Size(u * 1.52f, u * 1.18f), CornerRadius(u * 0.24f))
                drawRoundRect(borderCol.copy(alpha = 0.90f * pulse), Offset(bcx - u * 0.76f, bcy - u * 0.42f), Size(u * 1.52f, u * 1.18f), CornerRadius(u * 0.24f))
                drawArc(
                    color = borderCol.copy(alpha = 0.92f * pulse),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(bcx - u * 0.45f, bcy - u * 0.98f),
                    size = Size(u * 0.90f, u * 1.08f),
                    style = Stroke(width = u * 0.20f, cap = StrokeCap.Round),
                )
                drawCircle(SoftInk, radius = u * 0.18f, center = Offset(bcx, bcy + u * 0.14f))

                val pillW = u * 2.2f
                val pillH = u * 0.76f
                val pillY = bcy + u * 1.05f
                drawRoundRect(SoftInk.copy(alpha = 0.85f), Offset(bcx - pillW / 2f, pillY), Size(pillW, pillH), CornerRadius(pillH * 0.5f))
                drawRoundRect(borderCol.copy(alpha = 0.65f), Offset(bcx - pillW / 2f, pillY), Size(pillW, pillH), CornerRadius(pillH * 0.5f), style = Stroke(1.3f * ps))
                val badgeFontSp = with(density) { (u * 0.42f).toSp() }
                val badgeStyle = TextStyle(
                    color = borderCol.copy(alpha = 0.96f),
                    fontSize = badgeFontSp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif,
                )
                val badgeLayout = textMeasurer.measure("W${b.unlockWave}", style = badgeStyle)
                drawText(
                    textLayoutResult = badgeLayout,
                    topLeft = Offset(
                        bcx - badgeLayout.size.width * 0.5f,
                        pillY + (pillH - badgeLayout.size.height) * 0.5f,
                    ),
                )
            }
        }

        // Visible Frontier Biome Pads (3D raised terraces + 1-ring peek-ahead behind outer gates!)
        val frontierMaxRing = if (tier >= 1) {
            (unlockedRings + 1).coerceAtMost(PlaygroundWorld.MAX_TIER - 1)
        } else 0
        val visibleFrontier = PlaygroundWorld.visibleFrontierCells(viewMinX, viewMaxX, viewMinZ, viewMaxZ, frontierMaxRing)
        val frontierPillarsVisible = ArrayList<RoomWall>(visibleFrontier.size * 2)
        for ((bx, bz) in visibleFrontier) {
            val b = PlaygroundWorld.frontierBiomePad(bx, bz) ?: continue
            val isUnlocked = engine.wave >= b.unlockWave
            if (isUnlocked) frontierPillarsVisible.addAll(PlaygroundWorld.frontierPillars(bx, bz))
            val bl = sx(b.x - b.w / 2f)
            val bt = sy(b.z - b.d / 2f)
            val bw = b.w * u
            val bd = b.d * uz
            val bcx = sx(b.x)
            val bcy = sy(b.z)
            val borderCol = Color(b.borderHex).blendToward(Color(0xFFE2E8F0), 0.14f)
            val floorCol = Color(b.floorHex).blendToward(DeepTwilight, 0.30f)

            if (isUnlocked) {
                drawRoundRect(
                    color = floorCol.mulShade(0.55f),
                    topLeft = Offset(bl, bt + slabLip * 0.85f),
                    size = Size(bw, bd),
                    cornerRadius = CornerRadius(u * 0.85f, uz * 0.85f),
                )
            }
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        floorCol.blendToward(borderCol, 0.12f).copy(alpha = if (isUnlocked) 1f else 0.42f),
                        floorCol.copy(alpha = if (isUnlocked) 1f else 0.36f),
                        floorCol.blendToward(DeepTwilight, 0.38f).copy(alpha = if (isUnlocked) 1f else 0.30f),
                    ),
                    center = Offset(bcx, bcy),
                    radius = (bw.coerceAtLeast(bd) * 0.65f).coerceAtLeast(10f),
                ),
                topLeft = Offset(bl, bt),
                size = Size(bw, bd),
                cornerRadius = CornerRadius(u * 0.85f, uz * 0.85f),
            )
            drawRoundRect(
                color = borderCol.copy(alpha = if (isUnlocked) 0.52f else 0.24f),
                topLeft = Offset(bl, bt),
                size = Size(bw, bd),
                cornerRadius = CornerRadius(u * 0.85f, uz * 0.85f),
                style = Stroke(width = (if (isUnlocked) 2.2f else 1.4f) * ps),
            )
            if (isUnlocked) {
                drawBiomeLandmarks25D(b, bcx, bcy, u, uz, ps, engine.worldTime)
            } else {
                drawRoundRect(Color(0xFF0A0F24).copy(alpha = 0.54f), Offset(bl, bt), Size(bw, bd), CornerRadius(u * 0.85f, uz * 0.85f))
            }
        }

        // Center Courtyard Nexus Hub (soft inlaid brass & teal compass rings)
        val hubX = sx(0f)
        val hubY = sy(0f)
        if (abs(engine.camX) < halfW / u + 16f && abs(engine.camZ) < halfH / uz + 16f) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(hubX, hubY),
                    radius = 11f * u,
                ),
                topLeft = Offset(hubX - 10.6f * u, hubY - 10.6f * uz),
                size = Size(21.2f * u, 21.2f * uz),
            )
            drawOval(Color(0xFF7DD3FC).copy(alpha = 0.30f), Offset(hubX - 9.6f * u, hubY - 9.6f * uz), Size(19.2f * u, 19.2f * uz), style = Stroke(2.2f * ps))
            withTransform({
                scale(1f, Z_SCALE, Offset(hubX, hubY))
                rotate(engine.worldTime * 16f, Offset(hubX, hubY))
            }) {
                for (k in 0 until 4) {
                    drawArc(
                        color = WarmBrass.copy(alpha = 0.54f),
                        startAngle = k * 90f + 14f,
                        sweepAngle = 52f,
                        useCenter = false,
                        topLeft = Offset(hubX - 6.8f * u, hubY - 6.8f * u),
                        size = Size(13.6f * u, 13.6f * u),
                        style = Stroke(width = 2.8f * ps, cap = StrokeCap.Round),
                    )
                }
            }
            drawOval(WarmBrass.copy(alpha = 0.38f), Offset(hubX - 3.8f * u, hubY - 3.8f * uz), Size(7.6f * u, 7.6f * uz), style = Stroke(1.8f * ps))
        }

        // Viewport-clipped Side & South 3D diorama cliff slab borders
        if (floorMaxZ > floorMinZ) {
            val topSy = sy(floorMinZ)
            val spanH = (floorMaxZ - floorMinZ) * uz
            val railW = if (hasOuterGates) u * 0.26f else u * 0.55f
            val sideCol = if (hasOuterGates) Color(0xFF1F294D) else Color(0xFF28325C)
            val trimCol = if (hasOuterGates) tierAccent.copy(alpha = 0.50f) else WarmBrass.copy(alpha = 0.54f)
            if (viewMinX <= -arenaHalf + 1f) {
                val lx = sx(-arenaHalf)
                drawRect(sideCol, Offset(lx - railW, topSy), Size(railW, spanH))
                drawRect(trimCol, Offset(lx - railW * 0.36f, topSy), Size(railW * 0.36f, spanH))
            }
            if (viewMaxX >= arenaHalf - 1f) {
                val rx = sx(arenaHalf)
                drawRect(sideCol.mulShade(0.76f), Offset(rx, topSy), Size(railW, spanH))
                drawRect(trimCol, Offset(rx, topSy), Size(railW * 0.36f, spanH))
            }
        }
        if (viewMaxZ >= arenaHalf - 1f && floorMaxX > floorMinX) {
            val sl = sx(floorMinX)
            val sw = (floorMaxX - floorMinX) * u
            val by = sy(arenaHalf)
            val railH = if (hasOuterGates) u * 0.30f else u * 1.45f
            val extL = if (floorMinX <= -arenaHalf + 0.01f) u * (if (hasOuterGates) 0.26f else 0.55f) else 0f
            val extR = if (floorMaxX >= arenaHalf - 0.01f) u * (if (hasOuterGates) 0.26f else 0.55f) else 0f
            // Sculpted floating island underside rock cliff when arena boundary is closed!
            drawRect(
                brush = Brush.verticalGradient(
                    colors = if (hasOuterGates) {
                        listOf(Color(0xFF1F294D), Color(0xFF151C38))
                    } else {
                        listOf(Color(0xFF2A345C), Color(0xFF171E3B), Color(0xFF0C1124))
                    },
                    startY = by,
                    endY = by + railH,
                ),
                topLeft = Offset(sl - extL, by),
                size = Size(sw + extL + extR, railH),
            )
            drawRect(
                color = if (hasOuterGates) tierAccent.copy(alpha = 0.50f) else WarmBrass.copy(alpha = 0.60f),
                topLeft = Offset(sl - extL, by),
                size = Size(sw + extL + extR, u * 0.14f),
            )
        }

        // 3D Sculpted Jump Pads
        for (jp in PlaygroundWorld.jumpPads) {
            if (jp.x < viewMinX || jp.x > viewMaxX || jp.z < viewMinZ || jp.z > viewMaxZ) continue
            drawJumpPad3D(sx(jp.x), sy(jp.z), u, uz, ps, engine.worldTime, jp.x)
        }

        // 3D Stepped Linked Teleporters
        for (tp in PlaygroundWorld.teleporters) {
            if (tp.fromX < viewMinX || tp.fromX > viewMaxX || tp.fromZ < viewMinZ || tp.fromZ > viewMaxZ) continue
            drawTeleporter3D(
                sx(tp.fromX),
                sy(tp.fromZ),
                u,
                uz,
                ps,
                Color(tp.colorHex).blendToward(Color(0xFFE2E8F0), 0.12f),
                engine.worldTime,
            )
        }

        // Campfire & Shrine ground aura rings (skip locked corner campfires!)
        for (cf in PlaygroundWorld.campfires) {
            if (engine.wave < cf.unlockWave) continue
            if (cf.x + cf.r < viewMinX || cf.x - cf.r > viewMaxX || cf.z + cf.r < viewMinZ || cf.z - cf.r > viewMaxZ) continue
            val px = sx(cf.x)
            val py = sy(cf.z)
            val pulse = 0.95f + sin(engine.worldTime * 4.5f) * 0.05f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFDBA74).copy(alpha = 0.24f), Color(0xFF4ADE80).copy(alpha = 0.09f), Color.Transparent),
                    center = Offset(px, py),
                    radius = cf.r * u * 1.18f,
                ),
                topLeft = Offset(px - cf.r * u * pulse, py - cf.r * uz * pulse),
                size = Size(cf.r * 2f * u * pulse, cf.r * 2f * uz * pulse),
            )
            drawOval(Color(0xFF4ADE80).copy(alpha = 0.45f), Offset(px - cf.r * u, py - cf.r * uz), Size(cf.r * 2f * u, cf.r * 2f * uz), style = Stroke(2.0f * ps))
        }
        engine.shrine?.let { sh ->
            if (sh.x + sh.r >= viewMinX && sh.x - sh.r <= viewMaxX && sh.z + sh.r >= viewMinZ && sh.z - sh.r <= viewMaxZ) {
                val px = sx(sh.x)
                val py = sy(sh.z)
                val ringColor = if (sh.done) Color(0xFF4ADE80) else Color(0xFF38BDF8)
                if (!sh.done) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, ringColor.copy(alpha = 0.16f)),
                            startY = py - u * 4.8f,
                            endY = py,
                        ),
                        topLeft = Offset(px - u * 0.85f, py - u * 4.8f),
                        size = Size(u * 1.7f, u * 4.8f),
                    )
                }
                drawOval(ringColor.copy(alpha = 0.14f), Offset(px - sh.r * u, py - sh.r * uz), Size(sh.r * 2f * u, sh.r * 2f * uz))
                drawOval(ringColor.copy(alpha = 0.54f), Offset(px - sh.r * u, py - sh.r * uz), Size(sh.r * 2f * u, sh.r * 2f * uz), style = Stroke(2.2f * ps))
                if (!sh.done && sh.progress > 0f) {
                    withTransform({ scale(1f, Z_SCALE, Offset(px, py)) }) {
                        drawArc(
                            color = Color(0xFFFDE047),
                            startAngle = -90f,
                            sweepAngle = sh.progress * 360f,
                            useCenter = false,
                            topLeft = Offset(px - sh.r * u, py - sh.r * u),
                            size = Size(sh.r * 2f * u, sh.r * 2f * u),
                            style = Stroke(4.8f * ps, cap = StrokeCap.Round),
                        )
                    }
                }
            }
        }

        // Ground Shock Rings
        for (rg in engine.rings) {
            val ratio = (1f - rg.life / rg.maxLife).coerceIn(0f, 1f)
            val rx = rg.maxR * u * (0.25f + ratio * 0.75f)
            val ry = rx * Z_SCALE
            drawOval(
                color = Color(rg.colorHex).copy(alpha = (1f - ratio) * 0.72f),
                topLeft = Offset(sx(rg.x) - rx, sy(rg.z) - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = ((1f - ratio) * 5.2f + 1.4f) * ps),
            )
        }

        // Telegraphed Boss Danger Zones
        for (dz in engine.dangerZones) {
            val prog = (1f - (dz.life / dz.maxLife).coerceAtLeast(0f)).coerceIn(0f, 1f)
            val rx = dz.radius * u
            val ry = dz.radius * uz
            val cx = sx(dz.x)
            val cy = sy(dz.z)
            val zCol = Color(dz.colorHex)
            drawOval(zCol.copy(alpha = 0.12f + prog * 0.12f), Offset(cx - rx, cy - ry), Size(rx * 2f, ry * 2f))
            drawOval(Color(0xFFFB7185).copy(alpha = 0.22f + prog * 0.24f), Offset(cx - rx * prog, cy - ry * prog), Size(rx * 2f * prog, ry * 2f * prog))
            drawOval(Color(0xFFFB7185).copy(alpha = 0.80f), Offset(cx - rx, cy - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 2.2f * ps))
        }

        // Directional 3D wall cast shadow polygons stretching SE
        val wallShadowH = WALL_HEIGHT_U * u * 1.1f
        for (w in PlaygroundWorld.roomWalls) {
            if (w.x + w.w / 2f < viewMinX || w.x - w.w / 2f > viewMaxX || w.z + w.d / 2f < viewMinZ || w.z - w.d / 2f > viewMaxZ) continue
            drawBoxCastShadow(sx(w.x - w.w / 2f), sy(w.z - w.d / 2f), w.w * u, w.d * uz, wallShadowH, alpha = 0.28f)
        }
        for (w in frontierPillarsVisible) {
            drawBoxCastShadow(sx(w.x - w.w / 2f), sy(w.z - w.d / 2f), w.w * u, w.d * uz, wallShadowH, alpha = 0.25f)
        }

        // Soft weapon nexus tethers + 3D ground shadows underneath orbiting weapons
        val hx = sx(engine.playerX)
        val hy = sy(engine.playerZ)
        val heroDrawY = hy - engine.jumpY * u * 0.72f
        val weaponCount = engine.weapons.size.coerceAtLeast(1)
        val weaponPositions = engine.weapons.mapIndexed { i, w ->
            val orbAngle = (i.toFloat() / weaponCount) * (PI * 2.0).toFloat() + engine.worldTime * 0.55f
            val ox = cos(orbAngle) * 1.48f
            val oz = sin(orbAngle) * 1.48f
            val wx = sx(engine.playerX + ox)
            val groundY = sy(engine.playerZ + oz)
            val wy = heroDrawY + oz * uz - u * 0.16f
            // Weapon ground contact shadow tracking its actual height
            drawOval(
                color = Color(0xFF060A1B).copy(alpha = 0.24f),
                topLeft = Offset(wx - u * 0.24f, groundY + u * 0.04f),
                size = Size(u * 0.48f, u * 0.18f),
            )
            Triple(w, wx to wy, engine.playerZ + oz)
        }
        weaponPositions.forEach { (w, pos, _) ->
            drawWeaponTether(hx, heroDrawY - u * 0.2f, pos.first, pos.second, w.type.accentHex, u)
        }

        // ---- Unified 2.5D Painter's Algorithm Depth Sort (including 3D Energy Gates!) ----
        val renderQueue = ArrayList<RenderItem>(
            PlaygroundWorld.roomWalls.size + frontierPillarsVisible.size + engine.crates.size + engine.enemies.size +
                engine.gems.size + engine.pickups.size + engine.projectiles.size + 32
        )
        PlaygroundWorld.roomWalls.forEach { w ->
            if (w.x + w.w / 2f >= viewMinX && w.x - w.w / 2f <= viewMaxX && w.z + w.d / 2f >= viewMinZ && w.z - w.d / 2f <= viewMaxZ) {
                renderQueue.add(RenderItem.Wall(w))
            }
        }
        frontierPillarsVisible.forEach { renderQueue.add(RenderItem.Wall(it)) }
        engine.crates.forEach { renderQueue.add(RenderItem.CrateItem(it)) }
        PlaygroundWorld.campfires.forEach { cf ->
            if (engine.wave >= cf.unlockWave) renderQueue.add(RenderItem.CampfireItem(cf))
        }
        engine.shrine?.let { renderQueue.add(RenderItem.ShrineItem(it)) }
        engine.gems.forEach { renderQueue.add(RenderItem.GemItem(it)) }
        engine.pickups.forEach { renderQueue.add(RenderItem.PickupItem(it)) }
        engine.enemies.forEach { if (!it.dead) renderQueue.add(RenderItem.EnemyItem(it)) }
        renderQueue.add(RenderItem.HeroItem(engine.playerZ))
        weaponPositions.forEach { (w, pos, wz) ->
            renderQueue.add(RenderItem.WeaponItem(w, pos.first, pos.second, wz))
        }
        engine.projectiles.forEach { renderQueue.add(RenderItem.ProjectileItem(it)) }

        val gatePulse = 0.78f + sin(engine.worldTime * 3.8f) * 0.22f
        for (g in PlaygroundWorld.sealedBarriers) {
            if (engine.wave < g.unlockWave) {
                for (seg in openGapSegments(g)) {
                    if (seg.x + seg.w / 2f >= viewMinX && seg.x - seg.w / 2f <= viewMaxX &&
                        seg.z + seg.d / 2f >= viewMinZ && seg.z - seg.d / 2f <= viewMaxZ
                    ) {
                        renderQueue.add(RenderItem.GateItem(seg, seg.z + seg.d * 0.5f))
                    }
                }
            }
        }
        for (g in PlaygroundWorld.outerFrontierGates(engine.wave)) {
            val gxMin = (g.x - g.w / 2f).coerceAtLeast(viewMinX - 2f)
            val gxMax = (g.x + g.w / 2f).coerceAtMost(viewMaxX + 2f)
            val gzMin = (g.z - g.d / 2f).coerceAtLeast(viewMinZ - 2f)
            val gzMax = (g.z + g.d / 2f).coerceAtMost(viewMaxZ + 2f)
            if (gxMax <= gxMin || gzMax <= gzMin) continue
            val clipped = BarrierWall(
                (gxMin + gxMax) * 0.5f,
                (gzMin + gzMax) * 0.5f,
                gxMax - gxMin,
                gzMax - gzMin,
                g.unlockWave,
                g.colorHex,
            )
            val sortZ = if (clipped.w > clipped.d) clipped.z else clipped.z + clipped.d * 0.5f
            renderQueue.add(RenderItem.GateItem(clipped, sortZ))
        }

        renderQueue.sortBy { it.sortZ }

        for (item in renderQueue) {
            when (item) {
                is RenderItem.Wall -> drawExtrudedWall25D(item.wall, sx(item.wall.x - item.wall.w / 2f), sy(item.wall.z - item.wall.d / 2f), u, uz, ps)
                is RenderItem.CrateItem -> drawExtrudedCrate25D(item.crate, sx(item.crate.x), sy(item.crate.z), u, uz, ps)
                is RenderItem.CampfireItem -> drawCampfire25D(sx(item.cf.x), sy(item.cf.z), u, ps, engine.worldTime)
                is RenderItem.ShrineItem -> drawShrine25D(item.shrine, sx(item.shrine.x), sy(item.shrine.z), u, ps, engine.worldTime)
                is RenderItem.GemItem -> drawGem25D(item.gem, sx(item.gem.x), sy(item.gem.z), u, ps, engine.worldTime)
                is RenderItem.PickupItem -> drawPickup25D(item.pk, sx(item.pk.x), sy(item.pk.z), u, ps, engine.worldTime)
                is RenderItem.EnemyItem -> drawEnemyEntity(item.enemy, sx(item.enemy.x), sy(item.enemy.z), u, engine.worldTime)
                is RenderItem.HeroItem -> drawHero(engine, hx, hy, u)
                is RenderItem.WeaponItem -> drawWeaponIconWorld(item.w, item.wx, item.wy, u, engine.worldTime)
                is RenderItem.ProjectileItem -> drawProjectile25D(item.p, sx(item.p.x), sy(item.p.z), u, ps)
                is RenderItem.GateItem -> {
                    val g = item.wall
                    drawEnergyGate25D(
                        sx(g.x - g.w / 2f),
                        sy(g.z - g.d / 2f),
                        g.w * u,
                        g.d * uz,
                        u,
                        ps,
                        Color(g.colorHex).blendToward(Color(0xFFE2E8F0), 0.14f),
                        gatePulse,
                        engine.worldTime,
                    )
                }
            }
        }

        // 3-Stage Animated Dropping Gates (overload flare -> slam collapse -> ground shockwave)
        for (dg in engine.droppingGates) {
            val g = dg.wall
            for (seg in openGapSegments(g)) {
                val gxMin = (seg.x - seg.w / 2f).coerceAtLeast(viewMinX - 2f)
                val gxMax = (seg.x + seg.w / 2f).coerceAtMost(viewMaxX + 2f)
                val gzMin = (seg.z - seg.d / 2f).coerceAtLeast(viewMinZ - 2f)
                val gzMax = (seg.z + seg.d / 2f).coerceAtMost(viewMaxZ + 2f)
                if (gxMax <= gxMin || gzMax <= gzMin) continue
                val p = (1f - (dg.life / dg.maxLife)).coerceIn(0f, 1f)
                val baseCol = Color(seg.colorHex).blendToward(Color(0xFFE2E8F0), 0.15f)
                val gx = sx(gxMin)
                val gy = sy(gzMin)
                val gw = (gxMax - gxMin) * u
                val gd = (gzMax - gzMin) * uz
                val baseBarH = u * 1.15f

                if (p < 0.72f) {
                    val hMult: Float
                    val flareAlpha: Float
                    val jitter: Float
                    if (p < 0.20f) {
                        val t = p / 0.20f
                        hMult = 1.0f + 0.28f * t
                        flareAlpha = 0.5f + 0.5f * t
                        jitter = sin(p * 140f) * 3.0f * ps * t
                    } else {
                        val t = ((p - 0.20f) / 0.52f).coerceIn(0f, 1f)
                        hMult = (1f - t * t * t) * 1.28f
                        flareAlpha = 1f - t * 0.35f
                        jitter = sin(p * 90f) * 1.6f * ps * (1f - t)
                    }
                    val barH = baseBarH * hMult.coerceAtLeast(0.02f)
                    val topY = gy - barH
                    val drawX = gx + jitter

                    drawRect(baseCol.copy(alpha = 0.24f * flareAlpha), Offset(drawX - 4f * ps, gy - 4f * ps), Size(gw + 8f * ps, gd + 8f * ps))
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.78f * flareAlpha), baseCol.copy(alpha = 0.66f * flareAlpha), baseCol.copy(alpha = 0.26f * flareAlpha)),
                            startY = topY,
                            endY = gy + gd,
                        ),
                        topLeft = Offset(drawX, topY),
                        size = Size(gw, gd + barH),
                    )
                    if (p >= 0.20f) {
                        val t = ((p - 0.20f) / 0.52f).coerceIn(0f, 1f)
                        val streakCount = ((gw.coerceAtLeast(gd) / (32f * ps)).toInt()).coerceIn(3, 18)
                        val horiz = gw >= gd
                        for (k in 0 until streakCount) {
                            val frac = (k + 0.5f) / streakCount
                            val sxk = if (horiz) drawX + gw * frac else drawX + gw * 0.5f
                            val syk = if (horiz) gy + gd * 0.5f else gy + gd * frac
                            val rise = (t * baseBarH * 1.85f) + (k % 3) * 8f * ps * t
                            drawLine(
                                color = (if (k % 2 == 0) Color.White else baseCol).copy(alpha = 0.78f * (1f - t)),
                                start = Offset(sxk, syk - rise * 0.45f),
                                end = Offset(sxk, syk - rise - 8f * ps),
                                strokeWidth = 2.0f * ps,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                    drawLine(Color(0xFFFEF08A).copy(alpha = flareAlpha), Offset(drawX - 2f * ps, topY), Offset(drawX + gw + 2f * ps, topY), 3.0f * ps, StrokeCap.Round)
                } else {
                    val t = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
                    val fade = (1f - t) * (1f - t)
                    val spread = t * u * 2.8f
                    drawRoundRect(baseCol.copy(alpha = 0.40f * fade), Offset(gx - spread, gy - spread), Size(gw + spread * 2f, gd + spread * 2f), CornerRadius(spread * 0.35f + 4f))
                    drawRoundRect(Color(0xFFFEF08A).copy(alpha = 0.65f * fade), Offset(gx - spread, gy - spread), Size(gw + spread * 2f, gd + spread * 2f), CornerRadius(spread * 0.35f + 4f), style = Stroke(2.2f * ps * (1f - t * 0.45f)))
                }
            }
        }

        // Gentle radial edge pulse when a gate drops
        if (engine.gateFlashTimer > 0f) {
            val f = (engine.gateFlashTimer / 1.40f).coerceIn(0f, 1f)
            val flashCol = Color(engine.gateFlashColorHex)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, flashCol.copy(alpha = 0.20f * f * f)),
                    center = Offset(halfW, halfH),
                    radius = size.maxDimension * 0.72f,
                ),
            )
        }

        // Jagged Lightning Bolts
        for (b in engine.bolts) {
            val alpha = (b.life / b.maxLife).coerceIn(0f, 1f)
            val x1 = sx(b.x1)
            val y1 = sy(b.z1) - u * 0.45f
            val x2 = sx(b.x2)
            val y2 = sy(b.z2) - u * 0.45f
            val jitter = 8.5f * ps
            val bp = Path().apply {
                moveTo(x1, y1)
                lineTo(x1 + (x2 - x1) * 0.33f + sin(engine.worldTime * 80f + b.x1) * jitter, y1 + (y2 - y1) * 0.33f + cos(engine.worldTime * 80f + b.z1) * jitter)
                lineTo(x1 + (x2 - x1) * 0.66f - sin(engine.worldTime * 70f + b.x2) * jitter, y1 + (y2 - y1) * 0.66f - cos(engine.worldTime * 70f + b.z2) * jitter)
                lineTo(x2, y2)
            }
            drawPath(bp, Color(b.colorHex).copy(alpha = alpha * 0.85f), style = Stroke(width = 3.8f * ps, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(bp, Color.White.copy(alpha = alpha * 0.92f), style = Stroke(width = 1.5f * ps, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        // Elevated 3D Particles with faint sphere gleam
        for (pt in engine.particles) {
            val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = Color(pt.colorHex).copy(alpha = alpha * 0.92f),
                radius = (2.8f * alpha + 0.9f) * ps,
                center = Offset(sx(pt.x), sy(pt.z) - pt.y * u * 0.7f),
            )
        }

        // Foreground parallax atmospheric dust motes
        for (m in 0 until 12) {
            val mx = ((m * 137f + engine.worldTime * (12f + (m % 3) * 6f) - engine.camX * u * 0.20f) % size.width + size.width) % size.width
            val my = ((m * 211f - engine.worldTime * (9f + (m % 4) * 4f) - engine.camZ * uz * 0.20f) % size.height + size.height) % size.height
            val a = 0.08f + 0.10f * (0.5f + 0.5f * sin(engine.worldTime * 2.0f + m))
            drawCircle(
                color = if (m % 2 == 0) Color(0xFF7DD3FC).copy(alpha = a) else Color(0xFFFEF08A).copy(alpha = a),
                radius = (if (m % 3 == 0) 2.2f else 1.4f) * ps,
                center = Offset(mx, my),
            )
        }

        // Gentle radial edge vignette for natural diorama focus
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.58f to Color.Transparent,
                    1.0f to Color(0xFF070B1A).copy(alpha = 0.34f),
                ),
                center = Offset(halfW, halfH),
                radius = size.maxDimension * 0.68f,
            ),
        )

        // Optional subtle PC mouse aim indicator & reticle
        if (mouseAimScreenPos != null) {
            val heroTopY = heroDrawY - u * 0.45f
            val adx = mouseAimScreenPos.x - hx
            val ady = mouseAimScreenPos.y - heroTopY
            val adist = hypot(adx, ady)
            if (adist > u * 1.4f) {
                val ux = adx / adist
                val uy = ady / adist
                val startR = u * 1.15f
                val endR = (adist - u * 0.55f).coerceAtMost(u * 3.1f)
                if (endR > startR) {
                    drawLine(
                        color = Color(0xFF38BDF8).copy(alpha = 0.16f),
                        start = Offset(hx + ux * startR, heroTopY + uy * startR),
                        end = Offset(hx + ux * endR, heroTopY + uy * endR),
                        strokeWidth = 1.4f * ps,
                        cap = StrokeCap.Round,
                    )
                }
            }
            val mx = mouseAimScreenPos.x
            val my = mouseAimScreenPos.y
            val cr = 8.5f * ps
            drawCircle(
                color = Color(0xFF38BDF8).copy(alpha = 0.50f),
                radius = cr,
                center = mouseAimScreenPos,
                style = Stroke(width = 1.3f * ps),
            )
            drawCircle(
                color = Color(0xFFE0F2FE).copy(alpha = 0.85f),
                radius = 1.8f * ps,
                center = mouseAimScreenPos,
            )
            val tick = 3.2f * ps
            drawLine(Color(0xFF7DD3FC).copy(alpha = 0.55f), Offset(mx - cr - tick, my), Offset(mx - cr + tick * 0.45f, my), 1.2f * ps, StrokeCap.Round)
            drawLine(Color(0xFF7DD3FC).copy(alpha = 0.55f), Offset(mx + cr - tick * 0.45f, my), Offset(mx + cr + tick, my), 1.2f * ps, StrokeCap.Round)
            drawLine(Color(0xFF7DD3FC).copy(alpha = 0.55f), Offset(mx, my - cr - tick), Offset(mx, my - cr + tick * 0.45f), 1.2f * ps, StrokeCap.Round)
            drawLine(Color(0xFF7DD3FC).copy(alpha = 0.55f), Offset(mx, my + cr - tick * 0.45f), Offset(mx, my + cr + tick), 1.2f * ps, StrokeCap.Round)
        }

        // Elite Champion Nameplates (aligned above crown & HP bar with pill backdrop)
        val eliteFontSp = with(density) { (u * 0.31f).toSp() }
        for (e in engine.enemies) {
            if (e.dead || !e.isElite || e.isBoss) continue
            val trait = e.eliteTrait ?: continue
            val r = e.def.radius * u * 1.24f
            val atkWave = sin(e.attackAnim * PI.toFloat())
            val moveHop = abs(sin(e.walkPhase)) * u * 0.13f * e.moveRatio.coerceAtMost(1.2f)
            val lungeX = sin(e.facing) * atkWave * r * 0.45f
            val lungeY = cos(e.facing) * atkWave * r * 0.28f
            val drawSx = sx(e.x) + lungeX
            val drawSy = sy(e.z) + lungeY
            val bodyY = drawSy - r * 0.58f - moveHop
            val bh = 5.8f * ps
            val hpBarTop = bodyY - r * 1.48f - bh - 4f * ps
            val pillH = u * 0.50f
            val pillBottom = hpBarTop - 4.5f * ps
            val label = "★ ${trait.title}"
            val c = Color(trait.colorHex).blendToward(Color(0xFFFFFFFF), 0.16f)
            val layout = textMeasurer.measure(
                text = label,
                style = TextStyle(
                    color = c.copy(alpha = 0.96f),
                    fontSize = eliteFontSp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif,
                ),
            )
            val pillW = layout.size.width + u * 0.42f
            val pillTop = pillBottom - pillH

            drawRoundRect(SoftInk.copy(alpha = 0.78f), Offset(drawSx - pillW / 2f, pillTop), Size(pillW, pillH), CornerRadius(pillH * 0.5f))
            drawRoundRect(c.copy(alpha = 0.45f), Offset(drawSx - pillW / 2f, pillTop), Size(pillW, pillH), CornerRadius(pillH * 0.5f), style = Stroke(1.0f * ps))
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    drawSx - layout.size.width * 0.5f,
                    pillTop + (pillH - layout.size.height) * 0.5f,
                ),
            )
        }

        // Floating Damage & Ability Callouts (toned down, crisp dark shadow, cached TextMeasurer layout)
        val texts = engine.texts
        val startIdx = (texts.size - 42).coerceAtLeast(0)
        val textShadowColor = Color(0xFF060A1B)
        for (i in startIdx until texts.size) {
            val ft = texts[i]
            val ratio = (ft.life / ft.maxLife).coerceIn(0f, 1f)
            if (ratio <= 0.02f) continue
            val alpha = (ratio * 1.15f).coerceIn(0f, 1f)
            val popScale = if (ratio > 0.84f) 1f + (ratio - 0.84f) * 1.15f else 1f
            val basePx = (ft.sizePx * ps * 0.72f).coerceIn(u * 0.30f, u * 0.64f)
            val quantizedSp = (with(density) { basePx.toSp().value } * 2f).roundToInt() * 0.5f
            val c = Color(ft.colorHex).copy(alpha = alpha)
            val layout = textMeasurer.measure(
                text = ft.text,
                style = TextStyle(
                    color = c,
                    fontSize = quantizedSp.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.SansSerif,
                    shadow = Shadow(
                        color = textShadowColor.copy(alpha = alpha * 0.90f),
                        offset = Offset(1.1f * ps, 1.5f * ps),
                        blurRadius = 2.0f * ps,
                    ),
                ),
            )
            val txPos = sx(ft.x)
            val tyPos = sy(ft.z) - ft.y * u * 0.72f
            val topLeft = Offset(
                txPos - layout.size.width * 0.5f,
                tyPos - layout.size.height * 0.5f,
            )
            if (popScale > 1.01f) {
                withTransform({ scale(popScale, popScale, pivot = Offset(txPos, tyPos)) }) {
                    drawText(textLayoutResult = layout, topLeft = topLeft)
                }
            } else {
                drawText(textLayoutResult = layout, topLeft = topLeft)
            }
        }
    }
}

@Composable
fun PlaygroundMinimap(
    engine: GameEngine,
    frameTick: Long,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        @Suppress("UNUSED_EXPRESSION") frameTick
        val mapSize = size.minDimension
        val ms = (mapSize / 88f).coerceIn(0.85f, 3.0f)
        val unlockedHalf = PlaygroundWorld.currentArenaHalf(engine.wave)
        val tier = PlaygroundWorld.expansionTier(engine.wave)
        val unlockedRings = PlaygroundWorld.unlockedRingCount(engine.wave)
        val nextGate = PlaygroundWorld.nextGateWave(engine.wave)
        val viewHalf = if (nextGate != null && tier >= 1) (unlockedHalf + (unlockedHalf * 0.08f).coerceAtLeast(18f)) else unlockedHalf
        val worldSpan = viewHalf * 2f
        val s = mapSize / worldSpan
        val cr = CornerRadius(8f * ms)

        fun mapX(wx: Float) = (wx + viewHalf) * s
        fun mapY(wz: Float) = (wz + viewHalf) * s

        drawRoundRect(Color(0xFF0E1328).copy(alpha = 0.88f), Offset.Zero, Size(mapSize, mapSize), cr)

        if (unlockedRings in 1..3) {
            val maxB = unlockedRings + 1
            for (bx in -maxB..maxB) {
                for (bz in -maxB..maxB) {
                    val r = PlaygroundWorld.ringOfBand(bx, bz)
                    if (r !in 1..unlockedRings) continue
                    val b = PlaygroundWorld.frontierBiomePad(bx, bz) ?: continue
                    drawRect(Color(b.floorHex).blendToward(DeepTwilight, 0.2f).copy(alpha = 0.78f), Offset(mapX(b.x - b.w / 2f), mapY(b.z - b.d / 2f)), Size((b.w * s).coerceAtLeast(1f), (b.d * s).coerceAtLeast(1f)))
                    drawRect(Color(b.borderHex).copy(alpha = 0.30f), Offset(mapX(b.x - b.w / 2f), mapY(b.z - b.d / 2f)), Size((b.w * s).coerceAtLeast(1f), (b.d * s).coerceAtLeast(1f)), style = Stroke(0.6f * ms))
                }
            }
        } else if (unlockedRings > 3) {
            val bandStep = (unlockedRings / 10).coerceAtLeast(1)
            var r = unlockedRings
            while (r >= 1) {
                val rh = PlaygroundWorld.BASE_HALF + r * PlaygroundWorld.RING_STEP
                val rc = Color(PlaygroundWorld.frontierRingColor(r))
                drawRect(rc.copy(alpha = 0.14f), Offset(mapX(-rh), mapY(-rh)), Size(rh * 2f * s, rh * 2f * s))
                drawRect(rc.copy(alpha = 0.42f), Offset(mapX(-rh), mapY(-rh)), Size(rh * 2f * s, rh * 2f * s), style = Stroke(0.8f * ms))
                r -= bandStep
            }
        }

        for (b in PlaygroundWorld.biomePads) {
            val unlocked = PlaygroundWorld.isBiomeUnlocked(b, engine.wave)
            drawRect(Color(b.floorHex).blendToward(DeepTwilight, 0.2f).copy(alpha = if (unlocked) 0.90f else 0.34f), Offset(mapX(b.x - b.w / 2f), mapY(b.z - b.d / 2f)), Size((b.w * s).coerceAtLeast(1f), (b.d * s).coerceAtLeast(1f)))
            drawRect(Color(b.borderHex).copy(alpha = if (unlocked) 0.42f else 0.20f), Offset(mapX(b.x - b.w / 2f), mapY(b.z - b.d / 2f)), Size((b.w * s).coerceAtLeast(1f), (b.d * s).coerceAtLeast(1f)), style = Stroke(0.7f * ms))
            if (!unlocked) {
                drawCircle(Color(0xFFFDE047).copy(alpha = 0.80f), radius = 1.6f * ms, center = Offset(mapX(b.x), mapY(b.z)))
            }
        }

        for (w in PlaygroundWorld.roomWalls) {
            drawRect(Color(0xFF94A3B8).copy(alpha = 0.78f), Offset(mapX(w.x - w.w / 2f), mapY(w.z - w.d / 2f)), Size((w.w * s).coerceAtLeast(0.8f * ms), (w.d * s).coerceAtLeast(0.8f * ms)))
        }
        for (g in PlaygroundWorld.sealedBarriers) {
            if (engine.wave < g.unlockWave) {
                for (seg in openGapSegments(g)) {
                    drawRect(Color(seg.colorHex).copy(alpha = 0.88f), Offset(mapX(seg.x - seg.w / 2f), mapY(seg.z - seg.d / 2f)), Size((seg.w * s).coerceAtLeast(1.1f * ms), (seg.d * s).coerceAtLeast(1.1f * ms)))
                }
            }
        }
        if (nextGate != null && tier >= 1) {
            val gCol = Color(PlaygroundWorld.gateColorForTier(tier))
            drawRect(gCol.copy(alpha = 0.86f), Offset(mapX(-unlockedHalf), mapY(-unlockedHalf)), Size(unlockedHalf * 2f * s, unlockedHalf * 2f * s), style = Stroke(1.4f * ms))
        }
        for (dg in engine.droppingGates) {
            val g = dg.wall
            val p = (1f - (dg.life / dg.maxLife)).coerceIn(0f, 1f)
            val fade = 1f - p
            val pulse = 0.55f + 0.45f * sin(p * 28f)
            val flash = if (pulse > 0.72f) Color.White else Color(g.colorHex)
            drawRect(flash.copy(alpha = 0.92f * fade), Offset(mapX(g.x - g.w / 2f) - p * 2.2f * ms, mapY(g.z - g.d / 2f) - p * 2.2f * ms), Size((g.w * s).coerceAtLeast(1.6f * ms) + p * 4.4f * ms, (g.d * s).coerceAtLeast(1.6f * ms) + p * 4.4f * ms))
        }

        for (cf in PlaygroundWorld.campfires) {
            if (engine.wave >= cf.unlockWave) drawCircle(Color(0xFF4ADE80), radius = 1.6f * ms, center = Offset(mapX(cf.x), mapY(cf.z)))
        }
        for (tp in PlaygroundWorld.teleporters) {
            drawCircle(Color(tp.colorHex), radius = 1.6f * ms, center = Offset(mapX(tp.fromX), mapY(tp.fromZ)))
        }
        engine.shrine?.let { sh ->
            if (!sh.done) drawCircle(Color(0xFFFDE047), radius = 2.1f * ms, center = Offset(mapX(sh.x), mapY(sh.z)))
        }
        for (pk in engine.pickups) {
            if (pk.kind == PickupKind.RELIC) {
                val rx = mapX(pk.x); val ry = mapY(pk.z)
                drawCircle(Color(0xFFFBBF24).copy(alpha = 0.42f), radius = 3.1f * ms, center = Offset(rx, ry))
                drawCircle(Color(0xFFFEF08A), radius = 1.7f * ms, center = Offset(rx, ry))
            }
        }

        for (e in engine.enemies) {
            if (e.dead) continue
            when {
                e.isBoss -> drawCircle(Color(0xFFFB7185), radius = 2.8f * ms, center = Offset(mapX(e.x), mapY(e.z)))
                e.isGoblin -> {
                    drawCircle(Color(0xFFFACC15), radius = 2.1f * ms, center = Offset(mapX(e.x), mapY(e.z)))
                    drawCircle(Color.White, radius = 0.9f * ms, center = Offset(mapX(e.x), mapY(e.z)))
                }
                e.isElite -> drawCircle(Color(0xFFFBBF24), radius = 1.6f * ms, center = Offset(mapX(e.x), mapY(e.z)))
                else -> drawCircle(Color(0xFFF43F5E).copy(alpha = 0.72f), radius = 1.0f * ms, center = Offset(mapX(e.x), mapY(e.z)))
            }
        }

        val px = mapX(engine.playerX)
        val py = mapY(engine.playerZ)
        drawCircle(Color(0xFF38BDF8).copy(alpha = 0.34f), radius = 3.8f * ms, center = Offset(px, py))
        drawCircle(Color(0xFF38BDF8), radius = 2.1f * ms, center = Offset(px, py))
        drawCircle(Color.White, radius = 0.95f * ms, center = Offset(px, py))

        drawRoundRect(Color(0xFF7DD3FC).copy(alpha = 0.56f), Offset.Zero, Size(mapSize, mapSize), cr, style = Stroke(1.3f * ms))
    }
}
