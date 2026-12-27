package com.example.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Epic looping cinematic battle video backdrop featuring Nexi fighting mob swarms.
 * Combines high-resolution cinematic key art with real-time dynamic camera zoom/pan,
 * looping energy slash arcs, electrical lightning discharges, spark/ember particles,
 * and combat HUD accents.
 */
@Composable
fun EpicBattleVideoLoop(
    modifier: Modifier = Modifier,
    isFullScreen: Boolean = false,
    onToggleFullScreen: (() -> Unit)? = null,
    showControlsOverlay: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "battle_video_loop")

    // Cinematic camera motion (Ken Burns pan & dynamic zoom)
    val cameraScale by infiniteTransition.animateFloat(
        initialValue = 1.05f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "camera_zoom"
    )

    val cameraPanX by infiniteTransition.animateFloat(
        initialValue = -16f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "camera_pan_x"
    )

    val cameraPanY by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "camera_pan_y"
    )

    // Lightning pulse / strike flash
    val lightningFlash by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lightning_cycle"
    )

    // Continuous blade slash arc cycle
    val slashPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slash_cycle"
    )

    // Particle drift phase
    val particlePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )

    // Shockwave ripple expansion
    val shockwaveProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shockwave"
    )

    // Dynamic combat damage text pops
    val damageNumbers = remember { mutableStateListOf<CombatPop>() }
    LaunchedEffect(Unit) {
        val samplePops = listOf(
            "CRIT! 4,850",
            "THUNDER SLICE",
            "980",
            "1,640",
            "OVERCHARGE!",
            "ELECTROCUTED",
            "2,120",
            "PARRY!"
        )
        var idx = 0
        while (true) {
            delay(1200)
            if (damageNumbers.size > 4) {
                damageNumbers.removeAt(0)
            }
            val text = samplePops[idx % samplePops.size]
            idx++
            damageNumbers.add(
                CombatPop(
                    id = Random.nextInt(),
                    text = text,
                    xRatio = Random.nextFloat() * 0.6f + 0.2f,
                    yRatio = Random.nextFloat() * 0.45f + 0.25f,
                    isCrit = text.contains("CRIT") || text.contains("THUNDER")
                )
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color(0xFF070913))
            .testTag("epic_battle_video_loop")
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()

        // 1. High-Resolution Epic Keyframe Layer with smooth Ken Burns video effect
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = cameraScale
                    scaleY = cameraScale
                    translationX = cameraPanX
                    translationY = cameraPanY
                }
        ) {
            AsyncImage(
                model = R.drawable.img_nexi_battle_loop,
                contentDescription = "Epic battle video: Nexi slicing mob swarms",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Real-time Animated VFX Canvas (Lightning branches, slashing plasma arcs, sparks, shockwaves)
        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {
            val w = size.width
            val h = size.height

            // (a) Shockwave expanding from Nexi's strike center
            if (shockwaveProgress in 0.05f..0.95f) {
                val center = Offset(w * 0.52f, h * 0.44f)
                val maxRadius = w * 0.85f
                val radius = shockwaveProgress * maxRadius
                val alpha = (1f - shockwaveProgress) * 0.75f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x0000E5FF),
                            Color(0x8000E5FF).copy(alpha = alpha),
                            Color(0xFF80D8FF).copy(alpha = alpha * 0.5f),
                            Color(0x0080D8FF)
                        ),
                        center = center,
                        radius = radius + 20f
                    ),
                    center = center,
                    radius = radius,
                    style = Stroke(width = 6f * (1f - shockwaveProgress))
                )
            }

            // (b) Lightning strike arcs along Nexi's blades
            val flashAlpha = when {
                lightningFlash in 0.88f..0.92f -> 0.9f
                lightningFlash in 0.94f..0.98f -> 0.7f
                lightningFlash in 0.45f..0.48f -> 0.6f
                else -> 0.15f
            }

            if (flashAlpha > 0.2f) {
                // Full ambient flash tint
                drawRect(
                    color = Color(0xFF64FFDA).copy(alpha = flashAlpha * 0.18f),
                    size = size
                )

                // Lightning branch 1: Top blade to upper right mob
                val path1 = Path().apply {
                    moveTo(w * 0.46f, h * 0.22f)
                    lineTo(w * 0.54f, h * 0.20f)
                    lineTo(w * 0.51f, h * 0.16f)
                    lineTo(w * 0.62f, h * 0.13f)
                    lineTo(w * 0.68f, h * 0.15f)
                    lineTo(w * 0.76f, h * 0.10f)
                }
                drawPath(
                    path = path1,
                    color = Color(0xFFE0F7FA).copy(alpha = flashAlpha),
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = path1,
                    color = Color(0xFF00E5FF).copy(alpha = flashAlpha * 0.8f),
                    style = Stroke(width = 9f, cap = StrokeCap.Round)
                )

                // Lightning branch 2: Lower blade into ground mobs
                val path2 = Path().apply {
                    moveTo(w * 0.60f, h * 0.54f)
                    lineTo(w * 0.52f, h * 0.64f)
                    lineTo(w * 0.57f, h * 0.69f)
                    lineTo(w * 0.45f, h * 0.76f)
                    lineTo(w * 0.38f, h * 0.83f)
                }
                drawPath(
                    path = path2,
                    color = Color(0xFFE0F7FA).copy(alpha = flashAlpha),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = path2,
                    color = Color(0xFF00E5FF).copy(alpha = flashAlpha * 0.7f),
                    style = Stroke(width = 8f, cap = StrokeCap.Round)
                )
            }

            // (c) Sweeping energy slash arcs across enemies
            if (slashPhase in 0.15f..0.85f) {
                val t = (slashPhase - 0.15f) / 0.7f
                val arcStart = Offset(w * (0.20f + t * 0.55f), h * (0.68f - t * 0.32f))
                val arcEnd = Offset(w * (0.35f + t * 0.55f), h * (0.50f - t * 0.28f))
                val slashAlpha = (sin(t * PI.toFloat()) * 0.85f)

                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0x0000E5FF),
                            Color(0xFF00E5FF).copy(alpha = slashAlpha),
                            Color(0xFFFFFFFF).copy(alpha = slashAlpha),
                            Color(0xFFE040FB).copy(alpha = slashAlpha * 0.7f),
                            Color(0x00E040FB)
                        ),
                        start = arcStart,
                        end = arcEnd
                    ),
                    start = arcStart,
                    end = arcEnd,
                    strokeWidth = 14f * (1f - t * 0.5f),
                    cap = StrokeCap.Round
                )
            }

            // (d) Rising glowing combat embers and sparks (deterministic loop)
            val sparkCount = 36
            for (i in 0 until sparkCount) {
                val seed = i * 137.5f
                val baseX = (seed % 100) / 100f * w
                val driftX = sin(particlePhase + i) * 24f
                val x = (baseX + driftX).coerceIn(0f, w)

                val speed = 0.4f + (i % 5) * 0.15f
                val loopY = (h - ((particlePhase * 180f * speed + i * 45f) % h))
                val sparkAlpha = (sin((loopY / h) * PI.toFloat())).coerceIn(0f, 1f) * 0.8f

                val isElectric = (i % 3 == 0)
                val color = if (isElectric) {
                    Color(0xFF00E5FF).copy(alpha = sparkAlpha)
                } else {
                    Color(0xFFFFAB40).copy(alpha = sparkAlpha)
                }

                drawCircle(
                    color = color,
                    radius = if (isElectric) 3.5f else 2.5f,
                    center = Offset(x, loopY)
                )
            }

            // (e) Cinematic letterboxing gradients (vignette top and bottom)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xD9060814),
                        Color(0x66080A1A),
                        Color(0x00000000),
                        Color(0x00000000),
                        Color(0x66080A1A),
                        Color(0xF0050711)
                    )
                ),
                size = size
            )
        }

        // 3. Floating Combat Damage Numbers popping over mob battles
        damageNumbers.forEach { pop ->
            val popAlpha = 0.95f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = (widthPx * pop.xRatio).dp / 2.7f,
                        top = (heightPx * pop.yRatio).dp / 2.7f
                    )
            ) {
                Text(
                    text = pop.text,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (pop.isCrit) 13.sp else 11.sp,
                        color = if (pop.isCrit) Color(0xFFFFD54F) else Color(0xFF00E5FF)
                    ),
                    modifier = Modifier
                        .background(
                            Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(4.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (pop.isCrit) Color(0xFFFFC107).copy(alpha = 0.7f) else Color(0xFF00E5FF).copy(alpha = 0.5f),
                            shape = RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // 4. Sleek Cinematic Video Live Badge Overlay
        if (showControlsOverlay) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 16.dp, start = 16.dp)
                    .background(
                        Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = Color(0xFF00E5FF).copy(alpha = 0.4f),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Pulsing red recording dot
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(Color(0xFFFF1744), shape = CircleShape)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "BATTLE CINEMATIC // LOOP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        color = Color.White
                    )
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.ElectricBolt,
                    contentDescription = null,
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(13.dp)
                )
            }

            // Fullscreen toggle button in top right
            if (onToggleFullScreen != null) {
                IconButton(
                    onClick = onToggleFullScreen,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 12.dp)
                        .size(48.dp)
                        .testTag("toggle_video_fullscreen")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.5f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFullScreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = if (isFullScreen) "Exit Fullscreen Battle" else "Fullscreen Battle Video",
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Subtitle bar in Fullscreen mode
            if (isFullScreen) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 32.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "NEXI // THE THUNDERBLADE",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp,
                            color = Color(0xFF00E5FF)
                        )
                    )
                    Text(
                        text = "HOLDING THE COLOSSEUM GATES AGAINST THE VOID SWARM",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF00E5FF).copy(alpha = 0.2f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E5FF)),
                        modifier = Modifier
                            .clickable { onToggleFullScreen?.invoke() }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "TAP TO RETURN TO MENU",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class CombatPop(
    val id: Int,
    val text: String,
    val xRatio: Float,
    val yRatio: Float,
    val isCrit: Boolean
)
