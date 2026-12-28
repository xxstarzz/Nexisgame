package com.example.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Live 60fps battle showcase backing the Start Menu (and fullscreen Live Arena view).
 * Delegates simulation to [MenuBattleSim] and rich 2.5D drawing to [MenuBattleRenderer].
 */
@Composable
fun EpicBattleVideoLoop(
    modifier: Modifier = Modifier,
    isFullScreen: Boolean = false,
    onToggleFullScreen: (() -> Unit)? = null,
    showControlsOverlay: Boolean = true,
) {
    val sim = remember { MenuBattleSim() }
    val frameTick = remember { mutableLongStateOf(0L) }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val inf = rememberInfiniteTransition(label = "live_battle_ui")
    val recPulse by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "rec_pulse",
    )

    // 60fps simulation loop — writes frameTick read ONLY inside Canvas draw block (zero menu recomposition!)
    LaunchedEffect(sim) {
        var lastNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now
                sim.step(dt)
                frameTick.longValue++
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color(0xFF060914))
            .testTag("epic_battle_video_loop"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick.longValue

            val w = size.width
            val h = size.height
            val baseUnit = (size.minDimension / 11.2f).coerceIn(28f, 68f)
            val unit = baseUnit * sim.camZoom
            val ySquash = 0.74f

            val shakeX = if (sim.shakeMag > 0.01f) sin(sim.worldTime * 88f) * unit * 0.16f * sim.shakeMag else 0f
            val shakeY = if (sim.shakeMag > 0.01f) cos(sim.worldTime * 76f) * unit * 0.12f * sim.shakeMag else 0f

            val originX = w * 0.50f + shakeX
            val originY = (if (isFullScreen) h * 0.52f else h * 0.40f) + shakeY

            fun sx(wx: Float): Float = originX + (wx - sim.camX) * unit
            fun sy(wz: Float): Float = originY + (wz - sim.camZ) * unit * ySquash

            // 1. Deep obsidian sky-deck backdrop
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF16244A), Color(0xFF0B1126), Color(0xFF050711)),
                    center = Offset(w * 0.5f, originY),
                    radius = size.maxDimension * 0.85f,
                ),
                size = size,
            )

            // 2. Sweeping diagonal nexus light shafts
            val shaftFrac = ((sim.worldTime * 0.11f) % 1.5f) - 0.25f
            val shaftX = shaftFrac * w
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF2CE8F5).copy(alpha = 0.08f),
                        Color(0xFFFFC247).copy(alpha = 0.05f),
                        Color.Transparent,
                    ),
                    start = Offset(shaftX - w * 0.22f, 0f),
                    end = Offset(shaftX + w * 0.14f, h),
                ),
                size = size,
            )

            // 3. Reactive 2.5D Hex-Grid Arena Floor + Scorch Decals + Center Portal
            drawHexArenaFloor(sim, unit, ySquash, originX, originY)
            drawGroundDecals(sim, unit, ySquash, ::sx, ::sy)
            drawCenterNexusPortal(sx(0f), sy(0f), unit, ySquash, sim.worldTime)

            // 4. Distant parallax floating crystal shards
            drawAmbientShards(sim, unit, ySquash, ::sx, ::sy)

            // 5. Shockwave & Anticipation Target Rings
            for (r in sim.rings) {
                val p = (1f - (r.life / r.maxLife)).coerceIn(0f, 1f)
                val rad = if (r.shrinking) r.maxR * unit * (1f - p * 0.82f) else r.maxR * unit * p
                val alpha = if (r.shrinking) (0.28f + p * 0.65f) else (1f - p) * (1f - p) * 0.82f
                drawOval(
                    color = Color(r.colorHex).copy(alpha = alpha),
                    topLeft = Offset(sx(r.x) - rad, sy(r.z) - rad * ySquash),
                    size = Size(rad * 2f, rad * 2f * ySquash),
                    style = Stroke(width = if (r.shrinking) 4.0f else (7.5f * (1f - p) + 1.5f).coerceAtLeast(1.5f)),
                )
            }

            // 6. Footstep Dust Puffs
            for (d in sim.dust) {
                val ratio = (d.life / d.maxLife).coerceIn(0f, 1f)
                val rad = d.radius * unit * (1.25f - ratio * 0.4f)
                drawOval(
                    color = Color(0xFF94A3B8).copy(alpha = ratio * 0.34f),
                    topLeft = Offset(sx(d.x) - rad, sy(d.z) - rad * ySquash),
                    size = Size(rad * 2f, rad * 2f * ySquash),
                )
            }

            // 7. Floating XP / Gold Gems
            for (g in sim.gems) {
                val gx = sx(g.x)
                val bob = sin(sim.worldTime * 5.2f + g.x * 1.4f) * unit * 0.08f
                val gy = sy(g.z) - unit * 0.18f + bob
                val col = Color(g.colorHex)
                drawCircle(col.copy(alpha = 0.25f), unit * 0.24f, Offset(gx, gy))
                val gemPath = Path().apply {
                    val gr = unit * 0.14f
                    moveTo(gx, gy - gr * 1.2f)
                    lineTo(gx + gr * 0.85f, gy)
                    lineTo(gx, gy + gr * 1.2f)
                    lineTo(gx - gr * 0.85f, gy)
                    close()
                }
                drawPath(gemPath, col)
                drawPath(gemPath, Color.White.copy(alpha = 0.78f), style = Stroke(1.3f))
            }

            // 8. Dash Afterimage Ghosts
            for (gh in sim.ghosts) {
                val ratio = (gh.life / gh.maxLife).coerceIn(0f, 1f)
                drawNexiGhost(sx(gh.x), sy(gh.z), unit, gh.facing, ratio * 0.44f, Color(gh.colorHex))
            }

            // 9. Depth-sorted Nexi & Enemies (+ sword-tip ribbon behind/over Nexi)
            drawBladeTrailRibbon(sim, unit, ::sx, ::sy)
            val heroZKey = sim.heroZ
            val sortedEnemies = sim.enemies.sortedBy { it.z }
            var heroDrawn = false
            for (e in sortedEnemies) {
                if (!heroDrawn && e.z >= heroZKey) {
                    drawLiveNexi(sim, sx(sim.heroX), sy(sim.heroZ), unit, ySquash, ::sx, ::sy)
                    heroDrawn = true
                }
                drawMenuEnemy(e, sx(e.x), sy(e.z), unit)
            }
            if (!heroDrawn) {
                drawLiveNexi(sim, sx(sim.heroX), sy(sim.heroZ), unit, ySquash, ::sx, ::sy)
            }

            // 10. Thunder Slam Vertical Sky-Bolt Pillar
            if (sim.slamPillarLife > 0f) {
                val pRatio = (sim.slamPillarLife / 0.42f).coerceIn(0f, 1f)
                val px = sx(sim.slamPillarX)
                val py = sy(sim.slamPillarZ)
                val beamW = unit * (1.8f * pRatio + 0.3f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(0xFF2CE8F5).copy(alpha = pRatio * 0.72f), Color.White.copy(alpha = pRatio * 0.95f), Color(0xFF2CE8F5).copy(alpha = pRatio * 0.72f), Color.Transparent),
                        startX = px - beamW,
                        endX = px + beamW,
                    ),
                    topLeft = Offset(px - beamW, 0f),
                    size = Size(beamW * 2f, py + unit * 0.2f),
                )
            }

            // 11. Curved Plasma Slash Crescents & 360° Whirlwind Finisher Ring
            for (sl in sim.slashes) {
                val p = (1f - (sl.life / sl.maxLife)).coerceIn(0f, 1f)
                val alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f)
                val cx = sx(sl.x)
                val cy = sy(sl.z) - unit * 0.35f
                val rad = sl.radius * unit
                val deg = sl.angle * 180f / PI.toFloat()
                val col = Color(sl.colorHex)

                if (sl.isFullRing) {
                    drawOval(
                        color = col.copy(alpha = alpha * 0.48f),
                        topLeft = Offset(cx - rad, cy - rad * ySquash),
                        size = Size(rad * 2f, rad * 2f * ySquash),
                        style = Stroke(width = 24f * (1f - p * 0.35f)),
                    )
                    drawOval(
                        color = Color.White.copy(alpha = alpha * 0.92f),
                        topLeft = Offset(cx - rad * 0.97f, cy - rad * 0.97f * ySquash),
                        size = Size(rad * 1.94f, rad * 1.94f * ySquash),
                        style = Stroke(width = 7f * (1f - p * 0.4f)),
                    )
                } else {
                    val startDeg = deg - 76f * sl.sweepDir
                    val sweepDeg = 152f * sl.sweepDir
                    drawArc(
                        color = col.copy(alpha = alpha * 0.46f),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(cx - rad, cy - rad * ySquash),
                        size = Size(rad * 2f, rad * 2f * ySquash),
                        style = Stroke(width = (if (sl.isHeavy) 26f else 18f) * (1f - p * 0.4f), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = Color.White.copy(alpha = alpha * 0.94f),
                        startAngle = startDeg + 8f * sl.sweepDir,
                        sweepAngle = sweepDeg * 0.85f,
                        useCenter = false,
                        topLeft = Offset(cx - rad * 0.98f, cy - rad * 0.98f * ySquash),
                        size = Size(rad * 1.96f, rad * 1.96f * ySquash),
                        style = Stroke(width = (if (sl.isHeavy) 8.5f else 6f) * (1f - p * 0.45f), cap = StrokeCap.Round),
                    )
                }
            }

            // 12. Branching Chain Lightning Bolts
            for (b in sim.bolts) {
                val alpha = (b.life / b.maxLife).coerceIn(0f, 1f)
                val p1 = Offset(sx(b.x1), sy(b.z1) - unit * 0.4f)
                val p2 = Offset(sx(b.x2), sy(b.z2) - unit * 0.4f)
                val boltPath = Path().apply {
                    moveTo(p1.x, p1.y)
                    val steps = 5
                    for (k in 1 until steps) {
                        val frac = k.toFloat() / steps
                        val jx = sin((b.seed + k * 13 + sim.worldTime * 42f).toDouble()).toFloat() * unit * 0.44f
                        val jy = cos((b.seed + k * 9 + sim.worldTime * 38f).toDouble()).toFloat() * unit * 0.30f
                        lineTo(p1.x + (p2.x - p1.x) * frac + jx, p1.y + (p2.y - p1.y) * frac + jy)
                    }
                    lineTo(p2.x, p2.y)
                }
                drawPath(boltPath, Color(b.colorHex).copy(alpha = alpha * 0.86f), style = Stroke(9.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(boltPath, Color.White.copy(alpha = alpha), style = Stroke(3.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            // 13. Enemy Plasma Projectiles with Comet Tails
            for (pr in sim.projectiles) {
                val px = sx(pr.x)
                val py = sy(pr.z) - unit * 0.32f
                val col = Color(pr.colorHex)
                drawLine(col.copy(alpha = 0.45f), Offset(px - pr.vx * unit * 0.08f, py - pr.vz * unit * 0.06f), Offset(px, py), unit * 0.22f, StrokeCap.Round)
                drawCircle(col.copy(alpha = 0.28f), unit * 0.34f, Offset(px, py))
                drawCircle(col, unit * 0.16f, Offset(px, py))
                drawCircle(Color.White, unit * 0.08f, Offset(px, py))
            }

            // 14. Spark Velocity Streaks & Impact Particles
            for (pt in sim.particles) {
                val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
                val px = sx(pt.x)
                val py = sy(pt.z) - unit * 0.25f * alpha
                val col = Color(pt.colorHex).copy(alpha = alpha)
                if (pt.isStreak) {
                    drawLine(
                        color = col,
                        start = Offset(px - pt.vx * unit * 0.055f, py - pt.vz * unit * 0.042f),
                        end = Offset(px, py),
                        strokeWidth = pt.size * 0.72f,
                        cap = StrokeCap.Round,
                    )
                } else {
                    drawCircle(col, pt.size * (0.4f + alpha * 0.6f), Offset(px, py))
                }
            }

            // 15. White Diamond Impact Starbursts on Crits
            for (sp in sim.sparks) {
                val ratio = (sp.life / sp.maxLife).coerceIn(0f, 1f)
                drawImpactStarburst(sx(sp.x), sy(sp.z) - unit * 0.4f, unit * (0.95f - ratio * 0.3f), Color(sp.colorHex), ratio)
            }

            // 16. Floating Combat Damage & Ability Callouts with Crisp Drop Shadow
            val textShadow = Shadow(color = Color(0xCC04060F), offset = Offset(1.5f, 2f), blurRadius = 4f)
            for (pop in sim.pops) {
                val ratio = (pop.life / pop.maxLife).coerceIn(0f, 1f)
                val progress = 1f - ratio
                val alpha = (when {
                    progress < 0.14f -> progress / 0.14f
                    ratio < 0.32f -> ratio / 0.32f
                    else -> 1f
                }) * (if (isFullScreen) 0.98f else 0.84f)
                val popScale = when {
                    progress < 0.12f -> 0.65f + (progress / 0.12f) * 0.52f
                    progress < 0.24f -> 1.17f - ((progress - 0.12f) / 0.12f) * 0.17f
                    else -> 1f
                }
                val basePx = (if (pop.isCrit) unit * 0.31f else unit * 0.24f).coerceIn(13f, 24f)
                val fontSp = with(density) { basePx.toSp() }
                val layout = textMeasurer.measure(
                    text = pop.text,
                    style = TextStyle(
                        color = Color(pop.colorHex),
                        fontSize = fontSp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.SansSerif,
                        shadow = textShadow,
                    ),
                )
                val px = sx(pop.x)
                val py = sy(pop.z) - unit * (0.95f + progress * 1.18f)
                withTransform({ scale(popScale, popScale, pivot = Offset(px, py)) }) {
                    drawText(layout, topLeft = Offset(px - layout.size.width / 2f, py - layout.size.height / 2f), alpha = alpha)
                }
            }

            // 17. Radial Anime Speed Lines on Dashes, Whirlwinds & Thunder Slams
            drawSpeedLines(sim.speedLineAlpha, sim.worldTime)

            // 18. Impact Screen Flash Pulse
            if (sim.flashAlpha > 0.01f) {
                drawRect(Color(0xFF9DF2FF).copy(alpha = sim.flashAlpha), size = size)
            }

            // 19. Soft vignette keeping foreground UI crisp
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.40f to Color.Transparent,
                        1.0f to Color(0xFF04060F).copy(alpha = if (isFullScreen) 0.42f else 0.54f),
                    ),
                    center = Offset(w * 0.5f, originY),
                    radius = size.maxDimension * 0.78f,
                ),
                size = size,
            )
        }

        // Fullscreen Cinematic Controls Overlay
        if (showControlsOverlay) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 18.dp, start = 16.dp)
                    .background(Color(0xFF070A16).copy(alpha = 0.72f), RoundedCornerShape(20.dp))
                    .border(1.dp, Color(0xFF2CE8F5).copy(alpha = 0.48f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .graphicsLayer { alpha = recPulse }
                        .background(Color(0xFFFF1744), CircleShape),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "LIVE ARENA // NEXI",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        color = Color.White,
                    ),
                )
                Spacer(Modifier.width(5.dp))
                Icon(Icons.Default.ElectricBolt, null, tint = Color(0xFF2CE8F5), modifier = Modifier.size(13.dp))
            }

            if (onToggleFullScreen != null) {
                IconButton(
                    onClick = onToggleFullScreen,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 12.dp)
                        .testTag("toggle_video_fullscreen"),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF070A16).copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color(0xFF2CE8F5).copy(alpha = 0.55f)),
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFullScreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = if (isFullScreen) "Exit Fullscreen Battle" else "Fullscreen Battle Video",
                                tint = Color(0xFF2CE8F5),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            if (isFullScreen) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 32.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "NEXI // THE THUNDERBLADE",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.4.sp,
                            color = Color(0xFF2CE8F5),
                        ),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "3-HIT COMBOS • THUNDER SLAMS • ENDLESS SWARM",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                            color = Color.White.copy(alpha = 0.82f),
                        ),
                    )
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        onClick = { onToggleFullScreen?.invoke() },
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF2CE8F5).copy(alpha = 0.20f),
                        border = BorderStroke(1.2.dp, Color(0xFF2CE8F5)),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 24.dp)) {
                            Text(
                                text = "TAP TO RETURN TO MENU",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    letterSpacing = 1.2.sp,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
