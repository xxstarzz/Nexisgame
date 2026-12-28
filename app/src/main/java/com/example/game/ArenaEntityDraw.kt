package com.example.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val Ink = Color(0xFF0C0F21)
private val EyeDark = Color(0xFF0A0D1C)
private val ShieldCyan = Color(0xFF38BDF8)

private fun Color.shade(factor: Float): Color = Color(
    red = (red * factor).coerceIn(0f, 1f),
    green = (green * factor).coerceIn(0f, 1f),
    blue = (blue * factor).coerceIn(0f, 1f),
    alpha = alpha,
)

private fun Color.tint(amount: Float): Color = Color(
    red = (red + (1f - red) * amount).coerceIn(0f, 1f),
    green = (green + (1f - green) * amount).coerceIn(0f, 1f),
    blue = (blue + (1f - blue) * amount).coerceIn(0f, 1f),
    alpha = alpha,
)

internal fun DrawScope.drawHero(
    engine: GameEngine,
    cx: Float,
    cy: Float,
    baseU: Float,
) {
    val u = if (engine.giantTimer > 0f) baseU * 1.24f else baseU
    val h = engine.hero
    val moveBlend = engine.playerMoveBlend.coerceIn(0f, 1f)
    val atk = engine.playerAttackTimer.coerceIn(0f, 1f)
    val atkWave = sin(atk * PI.toFloat())
    val slam = engine.playerSlamAnim.coerceIn(0f, 1f)
    val slamLift = sin(slam * PI.toFloat()) * u * 0.34f

    val jumpOffset = engine.jumpY * baseU * 0.72f
    val runHop = if (engine.jumpY <= 0.01f) abs(sin(engine.walkPhase)) * u * 0.14f * moveBlend else 0f
    val idleBreath = sin(engine.worldTime * 3.8f) * u * 0.035f * (1f - moveBlend)
    val atkLungeX = sin(engine.playerAttackAngle) * atkWave * u * 0.28f
    val atkLungeY = cos(engine.playerAttackAngle) * atkWave * u * 0.16f

    // 2.5D Teleportation animation: smooth vertical lift, shimmer wobble & beam stretch for longer warp-out / warp-in
    val tpPhase = engine.tpAnimPhase
    val tpRatio = if (tpPhase != 0 && engine.tpAnimDuration > 0.001f) {
        (1f - (engine.tpAnimTimer / engine.tpAnimDuration).coerceIn(0f, 1f))
    } else 0f
    val tpEaseOut = tpRatio * tpRatio * (3f - 2f * tpRatio)
    val tpLift = when (tpPhase) {
        1 -> (tpRatio * tpRatio * tpRatio) * u * 3.1f + sin(tpRatio * PI.toFloat()) * u * 0.35f
        2 -> (1f - tpEaseOut) * (1f - tpEaseOut) * u * 2.7f
        else -> 0f
    }
    val tpScaleX = when (tpPhase) {
        1 -> (1f - tpRatio * tpRatio * 0.84f).coerceAtLeast(0.14f)
        2 -> (0.18f + tpEaseOut * 0.82f).coerceAtMost(1f)
        else -> 1f
    }
    val tpScaleY = when (tpPhase) {
        1 -> 1f + tpRatio * tpRatio * 1.55f
        2 -> 1f + (1f - tpEaseOut) * 1.25f
        else -> 1f
    }
    val tpWobbleDeg = when (tpPhase) {
        1 -> sin(tpRatio * PI.toFloat() * 5f) * 10f * tpRatio
        2 -> sin((1f - tpRatio) * PI.toFloat() * 4f) * 8f * (1f - tpRatio)
        else -> 0f
    }

    val drawX = cx + atkLungeX
    val drawY = cy - u * 0.40f - jumpOffset - runHop - slamLift - tpLift + idleBreath + atkLungeY

    // 2.5D directional SE ground contact shadow (shrinks & offsets gently with jump/slam/teleport elevation)
    val elev = (engine.jumpY + slam * 0.5f + tpLift / u).coerceAtLeast(0f)
    val shadowScale = (1f - elev * 0.18f).coerceIn(0.32f, 1f)
    val shadowShiftX = u * (0.08f + elev * 0.14f)
    val shadowShiftY = u * (0.06f + elev * 0.08f)
    drawOval(
        color = Color(0xFF060A1B).copy(alpha = 0.42f * shadowScale),
        topLeft = Offset(cx - u * 0.80f * shadowScale + shadowShiftX, cy - u * 0.06f + shadowShiftY),
        size = Size(u * 1.64f * shadowScale, u * 0.44f * shadowScale),
    )

    if (engine.frenzyTimer > 0f) {
        val pulse = 1.0f + sin(engine.worldTime * 12f) * 0.10f
        drawOval(
            color = Color(0xFFF59E0B).copy(alpha = 0.65f),
            topLeft = Offset(cx - u * 1.12f * pulse, cy - u * 0.24f * pulse),
            size = Size(u * 2.24f * pulse, u * 0.64f * pulse),
            style = Stroke(3.2f),
        )
    }
    if (engine.giantTimer > 0f) {
        drawCircle(
            color = Color(0xFFC084FC).copy(alpha = 0.22f),
            radius = u * 1.18f,
            center = Offset(drawX, drawY - u * 0.15f),
        )
    }

    val hurting = engine.hurtTimer > 0f && engine.dashTimer <= 0f && tpPhase == 0
    val tpGlowFlash = tpPhase != 0 && ((tpPhase == 1 && tpRatio > 0.38f) || (tpPhase == 2 && tpRatio < 0.52f))
    val flashWhite = tpGlowFlash || (hurting && ((engine.worldTime * 18f).toInt() % 2 == 0))

    val facingX = sin(engine.playerFacing)
    val tpTint = Color(engine.tpAnimColorHex)
    val bodyColor = if (tpGlowFlash) tpTint.tint(0.55f) else if (flashWhite) Color.White else Color(h.bodyColor)
    val shadeColor = if (tpGlowFlash) tpTint else if (flashWhite) Color(0xFFE2E8F0) else Color(h.shadeColor)
    val highlightColor = if (flashWhite) Color.White else bodyColor.tint(0.38f)
    val accentColor = Color(h.accentColor)

    // Ground-projected rotating magic rune circle during casting / ability
    drawHeroGroundAbilityCircle(
        cx = drawX,
        groundY = cy,
        u = u,
        worldTime = engine.worldTime,
        slam = slam,
        cast = engine.heroCastAnim.coerceIn(0f, 1f),
        color = Color(h.abilityColorHex),
    )

    // Full-silhouette 3-ghost dash trail & wind streaks
    if (tpScaleX > 0.25f) {
        drawHeroDashTrail(engine, cx, drawY - u * 0.42f, u)
    }

    val torsoY = drawY - u * 0.30f
    val pose = computeHeroRigPose(engine, drawX, torsoY, u, facingX)
    val pantColor = shadeColor.shade(0.86f)
    val bootColor = shadeColor.shade(0.55f)
    val gloveColor = if (flashWhite) Color.White else bodyColor.tint(0.18f)
    val actionGlow = engine.heroAction != HeroAction.NONE && (atk > 0.25f || engine.heroCastAnim > 0.25f || slam > 0.15f)
    val actionGlowColor = if (engine.heroAction == HeroAction.ABILITY) Color(h.abilityColorHex) else Color(engine.heroActionAccentHex)

    // Back-layer arms (behind torso & head for crisp 2.5D depth)
    if (tpScaleX > 0.25f) {
        if (!pose.leftArmInFront) {
            drawArticulatedArm(pose.leftShoulder, pose.leftElbow, pose.leftHand, u, bodyColor, gloveColor, accentColor, actionGlow, actionGlowColor)
        }
        if (!pose.rightArmInFront) {
            drawArticulatedArm(pose.rightShoulder, pose.rightElbow, pose.rightHand, u, bodyColor, gloveColor, accentColor, actionGlow, actionGlowColor)
        }

        // Articulated 2-segment legs & angled boots
        drawArticulatedLeg(pose.leftHip, pose.leftKnee, pose.leftFoot, pose.footPitchLeft, u, pantColor, bootColor, accentColor)
        drawArticulatedLeg(pose.rightHip, pose.rightKnee, pose.rightFoot, pose.footPitchRight, u, pantColor, bootColor, accentColor)
    }

    // Dynamic body lean + squash-and-stretch during sprint, attack, shoot recoil, slam, and teleportation
    val leanDeg = pose.torsoLeanDeg + tpWobbleDeg
    val stretchY = (1f + moveBlend * sin(engine.walkPhase * 2f) * 0.05f + slam * 0.12f - atkWave * 0.05f) * tpScaleY
    val stretchX = ((1f / (1f + moveBlend * sin(engine.walkPhase * 2f) * 0.05f + slam * 0.12f - atkWave * 0.05f)).coerceIn(0.88f, 1.14f)) * tpScaleX

    withTransform({
        rotate(leanDeg, Offset(drawX, torsoY))
        scale(stretchX, stretchY, Offset(drawX, torsoY))
    }) {
        // Stylized armored / robed torso & belt shared seamlessly across all 26 heroes
        if (tpScaleX > 0.25f) {
            drawHeroTorso(h, drawX, torsoY, u, bodyColor, shadeColor, accentColor)
        }

        // Position bespoke hero head cleanly atop torso shoulders
        withTransform({ translate(pose.headShiftX, -u * 0.56f + pose.headShiftY) }) {
            val cx = drawX
            when (h.avatarStyle) {
        "nexi" -> {
            val tailDir = if (facingX >= 0f) -1f else 1f
            val scarfFlutter = sin(engine.worldTime * (10f + moveBlend * 11f)) * u * (0.08f + moveBlend * 0.09f)
            val scarfPath = Path().apply {
                moveTo(cx + tailDir * u * 0.25f, drawY + u * 0.02f)
                quadraticTo(
                    cx + tailDir * u * 0.85f,
                    drawY - u * 0.08f + scarfFlutter,
                    cx + tailDir * u * 1.18f,
                    drawY + u * 0.14f - scarfFlutter * 0.7f,
                )
            }
            drawPath(scarfPath, accentColor.copy(alpha = 0.86f), style = Stroke(u * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(scarfPath, Color(0xFFFFD166).copy(alpha = 0.90f), style = Stroke(u * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))

            val cloak = Path().apply {
                moveTo(cx - u * 0.56f, drawY - u * 0.42f)
                lineTo(cx + u * 0.56f, drawY - u * 0.42f)
                lineTo(cx + u * 0.68f, drawY + u * 0.36f)
                lineTo(cx - u * 0.68f, drawY + u * 0.36f)
                close()
            }
            drawPath(cloak, Color(0xFF111B36))
            drawPath(cloak, accentColor.copy(alpha = 0.75f), style = Stroke(2.2f))

            val hoodBrush = Brush.verticalGradient(
                listOf(Color(0xFF334982), Color(0xFF111A36)),
                drawY - u * 0.80f,
                drawY + u * 0.18f,
            )
            drawRoundRect(hoodBrush, Offset(cx - u * 0.54f, drawY - u * 0.76f), Size(u * 1.08f, u * 0.94f), CornerRadius(u * 0.38f))
            drawRoundRect(accentColor, Offset(cx - u * 0.54f, drawY - u * 0.76f), Size(u * 1.08f, u * 0.94f), CornerRadius(u * 0.38f), style = Stroke(2.4f))

            val finL = Path().apply {
                moveTo(cx - u * 0.42f, drawY - u * 0.66f)
                lineTo(cx - u * 0.70f, drawY - u * 1.16f)
                lineTo(cx - u * 0.12f, drawY - u * 0.74f)
                close()
            }
            val finR = Path().apply {
                moveTo(cx + u * 0.42f, drawY - u * 0.66f)
                lineTo(cx + u * 0.70f, drawY - u * 1.16f)
                lineTo(cx + u * 0.12f, drawY - u * 0.74f)
                close()
            }
            drawPath(finL, Color(0xFFFFC247)); drawPath(finL, Ink, style = Stroke(1.9f))
            drawPath(finR, Color(0xFFFFC247)); drawPath(finR, Ink, style = Stroke(1.9f))

            // Dark cyber visor behind luminous cyan eyes
            drawRoundRect(Color(0xFF070C1A), Offset(cx - u * 0.42f, drawY - u * 0.42f), Size(u * 0.84f, u * 0.34f), CornerRadius(u * 0.12f))
        }

        "spud" -> {
            val tailFlutter = sin(engine.worldTime * (10f + moveBlend * 10f)) * u * (0.06f + moveBlend * 0.07f)
            val tailDir = if (facingX >= 0f) -1f else 1f
            // Fluttering bandana tails
            val tail1 = Path().apply {
                moveTo(cx + tailDir * u * 0.56f, drawY - u * 0.34f)
                lineTo(cx + tailDir * u * 0.98f, drawY - u * 0.44f + tailFlutter)
                lineTo(cx + tailDir * u * 0.88f, drawY - u * 0.22f + tailFlutter)
                close()
            }
            drawPath(tail1, accentColor.shade(0.82f))
            drawPath(tail1, Ink, style = Stroke(2f))

            // 3D radial shaded potato torso/head
            val bodyBrush = Brush.radialGradient(
                colors = listOf(highlightColor, bodyColor, shadeColor),
                center = Offset(cx - u * 0.22f, drawY - u * 0.36f),
                radius = u * 0.95f,
            )
            drawOval(bodyBrush, Offset(cx - u * 0.64f, drawY - u * 0.74f), Size(u * 1.28f, u * 1.18f))
            // Potato speckles
            drawCircle(shadeColor.shade(0.75f), radius = u * 0.05f, center = Offset(cx - u * 0.38f, drawY + u * 0.14f))
            drawCircle(shadeColor.shade(0.75f), radius = u * 0.04f, center = Offset(cx + u * 0.34f, drawY + u * 0.20f))
            drawOval(Ink, Offset(cx - u * 0.64f, drawY - u * 0.74f), Size(u * 1.28f, u * 1.18f), style = Stroke(3f))

            // Bandana + knot
            drawRoundRect(accentColor, Offset(cx - u * 0.61f, drawY - u * 0.44f), Size(u * 1.22f, u * 0.23f), CornerRadius(u * 0.1f))
            drawRoundRect(Ink, Offset(cx - u * 0.61f, drawY - u * 0.44f), Size(u * 1.22f, u * 0.23f), CornerRadius(u * 0.1f), style = Stroke(2.2f))
            // Specular gleam
            drawOval(Color.White.copy(alpha = 0.28f), Offset(cx - u * 0.40f, drawY - u * 0.64f), Size(u * 0.36f, u * 0.14f))

            // Sprout stem & two-tone leaf
            drawLine(Color(0xFF15803D), Offset(cx, drawY - u * 0.72f), Offset(cx + u * 0.04f, drawY - u * 0.92f), 4f, StrokeCap.Round)
            val leafPath = Path().apply {
                moveTo(cx + u * 0.02f, drawY - u * 0.88f)
                quadraticTo(cx + u * 0.46f, drawY - u * 1.26f, cx + u * 0.16f, drawY - u * 1.34f)
                quadraticTo(cx - u * 0.18f, drawY - u * 1.16f, cx + u * 0.02f, drawY - u * 0.88f)
            }
            drawPath(leafPath, Color(0xFF4ADE80))
            drawPath(leafPath, Ink, style = Stroke(2.2f))
            drawLine(Color(0xFF166534), Offset(cx + u * 0.03f, drawY - u * 0.92f), Offset(cx + u * 0.16f, drawY - u * 1.22f), 2f)
        }

        "skull" -> {
            // Ribcage chest plate under skull
            drawRoundRect(shadeColor.shade(0.75f), Offset(cx - u * 0.42f, drawY + u * 0.08f), Size(u * 0.84f, u * 0.34f), CornerRadius(u * 0.12f))
            drawLine(bodyColor, Offset(cx - u * 0.26f, drawY + u * 0.18f), Offset(cx + u * 0.26f, drawY + u * 0.18f), 3.2f, StrokeCap.Round)
            drawLine(bodyColor, Offset(cx - u * 0.22f, drawY + u * 0.29f), Offset(cx + u * 0.22f, drawY + u * 0.29f), 3.2f, StrokeCap.Round)

            // Trailing headband ribbon
            val ribbonFlutter = sin(engine.worldTime * (12f + moveBlend * 12f)) * u * (0.07f + moveBlend * 0.08f)
            val tailDir = if (facingX >= 0f) -1f else 1f
            val rib = Path().apply {
                moveTo(cx + tailDir * u * 0.56f, drawY - u * 0.42f)
                lineTo(cx + tailDir * u * 1.05f, drawY - u * 0.52f + ribbonFlutter)
                lineTo(cx + tailDir * u * 0.92f, drawY - u * 0.26f + ribbonFlutter)
                close()
            }
            drawPath(rib, accentColor)
            drawPath(rib, Ink, style = Stroke(2f))

            // 3D Skull cranium + jaw
            val skullBrush = Brush.radialGradient(
                colors = listOf(highlightColor, bodyColor, shadeColor),
                center = Offset(cx - u * 0.18f, drawY - u * 0.36f),
                radius = u * 0.85f,
            )
            drawRoundRect(shadeColor, Offset(cx - u * 0.34f, drawY - u * 0.02f), Size(u * 0.68f, u * 0.32f), CornerRadius(u * 0.12f))
            drawRoundRect(Ink, Offset(cx - u * 0.34f, drawY - u * 0.02f), Size(u * 0.68f, u * 0.32f), CornerRadius(u * 0.12f), style = Stroke(2.4f))
            drawCircle(skullBrush, radius = u * 0.58f, center = Offset(cx, drawY - u * 0.24f))
            drawCircle(Ink, radius = u * 0.58f, center = Offset(cx, drawY - u * 0.24f), style = Stroke(3f))

            // Teeth seams
            for (t in -1..1) {
                drawLine(Ink, Offset(cx + t * u * 0.12f, drawY + u * 0.12f), Offset(cx + t * u * 0.12f, drawY + u * 0.28f), 2f)
            }
            // Headband
            drawRoundRect(accentColor, Offset(cx - u * 0.58f, drawY - u * 0.52f), Size(u * 1.16f, u * 0.21f), CornerRadius(u * 0.08f))
            drawRoundRect(Ink, Offset(cx - u * 0.58f, drawY - u * 0.52f), Size(u * 1.16f, u * 0.21f), CornerRadius(u * 0.08f), style = Stroke(2.2f))
        }

        "knight" -> {
            // Heavy armored pauldrons
            drawRoundRect(shadeColor, Offset(cx - u * 0.86f, drawY - u * 0.24f), Size(u * 0.34f, u * 0.44f), CornerRadius(u * 0.12f))
            drawRoundRect(Ink, Offset(cx - u * 0.86f, drawY - u * 0.24f), Size(u * 0.34f, u * 0.44f), CornerRadius(u * 0.12f), style = Stroke(2.4f))
            drawRoundRect(shadeColor, Offset(cx + u * 0.52f, drawY - u * 0.24f), Size(u * 0.34f, u * 0.44f), CornerRadius(u * 0.12f))
            drawRoundRect(Ink, Offset(cx + u * 0.52f, drawY - u * 0.24f), Size(u * 0.34f, u * 0.44f), CornerRadius(u * 0.12f), style = Stroke(2.4f))

            // Chiseled 2.5D monolith body
            val chadBrush = Brush.verticalGradient(
                colors = listOf(highlightColor, bodyColor, shadeColor),
                startY = drawY - u * 0.84f,
                endY = drawY + u * 0.44f,
            )
            drawRoundRect(chadBrush, Offset(cx - u * 0.66f, drawY - u * 0.84f), Size(u * 1.32f, u * 1.26f), CornerRadius(u * 0.20f))
            // Chiseled chin shadow + chest reactor core
            drawRoundRect(shadeColor.shade(0.75f), Offset(cx - u * 0.52f, drawY + u * 0.06f), Size(u * 1.04f, u * 0.34f), CornerRadius(u * 0.12f))
            drawCircle(accentColor, radius = u * 0.13f, center = Offset(cx, drawY + u * 0.24f))
            drawRoundRect(Ink, Offset(cx - u * 0.66f, drawY - u * 0.84f), Size(u * 1.32f, u * 1.26f), CornerRadius(u * 0.20f), style = Stroke(3.2f))

            // Glowing cybernetic brow band
            drawRoundRect(accentColor, Offset(cx - u * 0.62f, drawY - u * 0.58f), Size(u * 1.24f, u * 0.22f), CornerRadius(u * 0.07f))
            drawRoundRect(Ink, Offset(cx - u * 0.62f, drawY - u * 0.58f), Size(u * 1.24f, u * 0.22f), CornerRadius(u * 0.07f), style = Stroke(2f))
        }

        "fox" -> {
            val tailDir = if (facingX >= 0f) -1f else 1f
            val tailWag = sin(engine.worldTime * (8f + moveBlend * 10f)) * u * (0.08f + moveBlend * 0.08f)
            // Fluffy kitsune tail with cream tip
            val tail = Path().apply {
                moveTo(cx + tailDir * u * 0.35f, drawY + u * 0.14f)
                quadraticTo(cx + tailDir * u * 1.10f, drawY - u * 0.38f + tailWag, cx + tailDir * u * 0.96f, drawY + u * 0.18f + tailWag)
                quadraticTo(cx + tailDir * u * 0.65f, drawY + u * 0.38f, cx + tailDir * u * 0.35f, drawY + u * 0.14f)
                close()
            }
            drawPath(tail, bodyColor)
            drawPath(tail, Ink, style = Stroke(2.4f))
            drawOval(accentColor, Offset(cx + tailDir * u * 0.90f - u * 0.14f, drawY - u * 0.08f + tailWag), Size(u * 0.28f, u * 0.24f))

            // Pointy ears with dark inner triangles
            val leftEar = Path().apply {
                moveTo(cx - u * 0.54f, drawY - u * 0.42f)
                lineTo(cx - u * 0.40f, drawY - u * 1.14f)
                lineTo(cx - u * 0.06f, drawY - u * 0.64f)
                close()
            }
            val rightEar = Path().apply {
                moveTo(cx + u * 0.54f, drawY - u * 0.42f)
                lineTo(cx + u * 0.40f, drawY - u * 1.14f)
                lineTo(cx + u * 0.06f, drawY - u * 0.64f)
                close()
            }
            drawPath(leftEar, bodyColor); drawPath(leftEar, Ink, style = Stroke(2.6f))
            drawPath(rightEar, bodyColor); drawPath(rightEar, Ink, style = Stroke(2.6f))
            drawCircle(Color(0xFF431407), radius = u * 0.10f, center = Offset(cx - u * 0.34f, drawY - u * 0.78f))
            drawCircle(Color(0xFF431407), radius = u * 0.10f, center = Offset(cx + u * 0.34f, drawY - u * 0.78f))

            // Shaded fox head + cheek tufts
            val foxBrush = Brush.radialGradient(
                colors = listOf(highlightColor, bodyColor, shadeColor),
                center = Offset(cx - u * 0.18f, drawY - u * 0.38f),
                radius = u * 0.85f,
            )
            drawOval(foxBrush, Offset(cx - u * 0.62f, drawY - u * 0.70f), Size(u * 1.24f, u * 1.06f))
            drawOval(Ink, Offset(cx - u * 0.62f, drawY - u * 0.70f), Size(u * 1.24f, u * 1.06f), style = Stroke(3f))

            // Cream muzzle + cute nose + ninja scarf
            val shift = facingX * u * 0.10f
            drawOval(accentColor, Offset(cx - u * 0.36f + shift, drawY - u * 0.04f), Size(u * 0.72f, u * 0.36f))
            drawCircle(Ink, radius = u * 0.08f, center = Offset(cx + shift, drawY + u * 0.06f))
            drawRoundRect(Color(0xFFEF4444), Offset(cx - u * 0.48f, drawY + u * 0.24f), Size(u * 0.96f, u * 0.16f), CornerRadius(u * 0.08f))
            drawRoundRect(Ink, Offset(cx - u * 0.48f, drawY + u * 0.24f), Size(u * 0.96f, u * 0.16f), CornerRadius(u * 0.08f), style = Stroke(2f))
        }

        "hood" -> {
            val capeWave = sin(engine.worldTime * (7f + moveBlend * 9f)) * u * (0.05f + moveBlend * 0.07f)
            // Billowing jagged vampire cape
            val cape = Path().apply {
                moveTo(cx - u * 0.78f, drawY - u * 0.82f)
                lineTo(cx, drawY - u * 0.40f)
                lineTo(cx + u * 0.78f, drawY - u * 0.82f)
                lineTo(cx + u * 0.68f, drawY + u * 0.44f + capeWave)
                lineTo(cx + u * 0.22f, drawY + u * 0.32f - capeWave)
                lineTo(cx, drawY + u * 0.48f + capeWave)
                lineTo(cx - u * 0.22f, drawY + u * 0.32f - capeWave)
                lineTo(cx - u * 0.68f, drawY + u * 0.44f + capeWave)
                close()
            }
            drawPath(cape, shadeColor)
            drawPath(cape, accentColor, style = Stroke(2.6f, join = StrokeJoin.Round))

            // 3D Violet cowl hood
            val hoodBrush = Brush.radialGradient(
                colors = listOf(highlightColor, bodyColor, shadeColor),
                center = Offset(cx - u * 0.18f, drawY - u * 0.36f),
                radius = u * 0.88f,
            )
            drawRoundRect(hoodBrush, Offset(cx - u * 0.56f, drawY - u * 0.70f), Size(u * 1.12f, u * 1.08f), CornerRadius(u * 0.46f))
            drawRoundRect(Ink, Offset(cx - u * 0.56f, drawY - u * 0.70f), Size(u * 1.12f, u * 1.08f), CornerRadius(u * 0.46f), style = Stroke(3f))

            // Dark visor cowl + vampire fangs
            val visorShift = facingX * u * 0.08f
            drawRoundRect(Color(0xFF170F29), Offset(cx - u * 0.38f + visorShift, drawY - u * 0.36f), Size(u * 0.76f, u * 0.26f), CornerRadius(u * 0.12f))
            drawRoundRect(accentColor.copy(alpha = 0.75f), Offset(cx - u * 0.38f + visorShift, drawY - u * 0.36f), Size(u * 0.76f, u * 0.26f), CornerRadius(u * 0.12f), style = Stroke(1.8f))
            // Tiny white fangs
            val fangL = Path().apply {
                moveTo(cx - u * 0.14f + visorShift, drawY + u * 0.06f)
                lineTo(cx - u * 0.10f + visorShift, drawY + u * 0.20f)
                lineTo(cx - u * 0.04f + visorShift, drawY + u * 0.06f)
                close()
            }
            val fangR = Path().apply {
                moveTo(cx + u * 0.04f + visorShift, drawY + u * 0.06f)
                lineTo(cx + u * 0.10f + visorShift, drawY + u * 0.20f)
                lineTo(cx + u * 0.14f + visorShift, drawY + u * 0.06f)
                close()
            }
            drawPath(fangL, Color.White)
            drawPath(fangR, Color.White)
        }

        "winged" -> {
            val wingFlap = sin(engine.worldTime * (8f + moveBlend * 10f)) * u * 0.12f
            val leftWing = Path().apply {
                moveTo(cx - u * 0.45f, drawY - u * 0.18f)
                lineTo(cx - u * 1.18f, drawY - u * 0.72f + wingFlap)
                lineTo(cx - u * 1.02f, drawY - u * 0.08f + wingFlap)
                close()
            }
            val rightWing = Path().apply {
                moveTo(cx + u * 0.45f, drawY - u * 0.18f)
                lineTo(cx + u * 1.18f, drawY - u * 0.72f + wingFlap)
                lineTo(cx + u * 1.02f, drawY - u * 0.08f + wingFlap)
                close()
            }
            drawPath(leftWing, accentColor); drawPath(leftWing, Ink, style = Stroke(2.2f))
            drawPath(rightWing, accentColor); drawPath(rightWing, Ink, style = Stroke(2.2f))
            val b = Brush.radialGradient(listOf(highlightColor, bodyColor, shadeColor), Offset(cx - u * 0.2f, drawY - u * 0.35f), u * 0.9f)
            drawCircle(b, radius = u * 0.58f, center = Offset(cx, drawY - u * 0.20f))
            drawCircle(Ink, radius = u * 0.58f, center = Offset(cx, drawY - u * 0.20f), style = Stroke(3f))
            drawOval(accentColor, Offset(cx - u * 0.40f, drawY - u * 1.04f), Size(u * 0.80f, u * 0.18f), style = Stroke(3.2f))
        }

        "mage" -> {
            val cloak = Brush.verticalGradient(listOf(highlightColor, bodyColor, shadeColor), drawY - u * 0.65f, drawY + u * 0.46f)
            drawRoundRect(cloak, Offset(cx - u * 0.58f, drawY - u * 0.64f), Size(u * 1.16f, u * 1.08f), CornerRadius(u * 0.38f))
            drawRoundRect(Ink, Offset(cx - u * 0.58f, drawY - u * 0.64f), Size(u * 1.16f, u * 1.08f), CornerRadius(u * 0.38f), style = Stroke(3f))
            val hat = Path().apply {
                moveTo(cx - u * 0.78f, drawY - u * 0.56f)
                lineTo(cx, drawY - u * 1.38f)
                lineTo(cx + u * 0.78f, drawY - u * 0.56f)
                close()
            }
            drawPath(hat, shadeColor); drawPath(hat, Ink, style = Stroke(2.4f))
            drawOval(accentColor, Offset(cx - u * 0.76f, drawY - u * 0.64f), Size(u * 1.52f, u * 0.22f))
            drawOval(Ink, Offset(cx - u * 0.76f, drawY - u * 0.64f), Size(u * 1.52f, u * 0.22f), style = Stroke(2f))
        }

        "crown" -> {
            val b = Brush.radialGradient(listOf(highlightColor, bodyColor, shadeColor), Offset(cx - u * 0.2f, drawY - u * 0.32f), u * 0.92f)
            drawRoundRect(b, Offset(cx - u * 0.60f, drawY - u * 0.68f), Size(u * 1.20f, u * 1.12f), CornerRadius(u * 0.34f))
            drawRoundRect(Ink, Offset(cx - u * 0.60f, drawY - u * 0.68f), Size(u * 1.20f, u * 1.12f), CornerRadius(u * 0.34f), style = Stroke(3f))
            val crown = Path().apply {
                moveTo(cx - u * 0.52f, drawY - u * 0.64f)
                lineTo(cx - u * 0.44f, drawY - u * 1.12f)
                lineTo(cx - u * 0.16f, drawY - u * 0.84f)
                lineTo(cx, drawY - u * 1.20f)
                lineTo(cx + u * 0.16f, drawY - u * 0.84f)
                lineTo(cx + u * 0.44f, drawY - u * 1.12f)
                lineTo(cx + u * 0.52f, drawY - u * 0.64f)
                close()
            }
            drawPath(crown, accentColor); drawPath(crown, Ink, style = Stroke(2.4f))
        }

        "crystal" -> {
            val gem = Path().apply {
                moveTo(cx, drawY - u * 1.06f)
                lineTo(cx + u * 0.64f, drawY - u * 0.26f)
                lineTo(cx + u * 0.44f, drawY + u * 0.42f)
                lineTo(cx - u * 0.44f, drawY + u * 0.42f)
                lineTo(cx - u * 0.64f, drawY - u * 0.26f)
                close()
            }
            val cb = Brush.linearGradient(listOf(highlightColor, bodyColor, shadeColor), Offset(cx - u * 0.4f, drawY - u * 1.0f), Offset(cx + u * 0.4f, drawY + u * 0.4f))
            drawPath(gem, cb); drawPath(gem, Ink, style = Stroke(3f))
            drawCircle(accentColor, radius = u * 0.16f, center = Offset(cx, drawY - u * 0.62f))
        }

        else -> { // "horned"
            val lHorn = Path().apply {
                moveTo(cx - u * 0.46f, drawY - u * 0.54f)
                lineTo(cx - u * 0.86f, drawY - u * 1.16f)
                lineTo(cx - u * 0.18f, drawY - u * 0.68f)
                close()
            }
            val rHorn = Path().apply {
                moveTo(cx + u * 0.46f, drawY - u * 0.54f)
                lineTo(cx + u * 0.86f, drawY - u * 1.16f)
                lineTo(cx + u * 0.18f, drawY - u * 0.68f)
                close()
            }
            drawPath(lHorn, accentColor); drawPath(lHorn, Ink, style = Stroke(2.4f))
            drawPath(rHorn, accentColor); drawPath(rHorn, Ink, style = Stroke(2.4f))
            val b = Brush.radialGradient(listOf(highlightColor, bodyColor, shadeColor), Offset(cx - u * 0.18f, drawY - u * 0.34f), u * 0.90f)
            drawRoundRect(b, Offset(cx - u * 0.60f, drawY - u * 0.68f), Size(u * 1.20f, u * 1.10f), CornerRadius(u * 0.32f))
            drawRoundRect(Ink, Offset(cx - u * 0.60f, drawY - u * 0.68f), Size(u * 1.20f, u * 1.10f), CornerRadius(u * 0.32f), style = Stroke(3f))
        }
    }

    // Expressive hero eyes & determined brows
    val eyeShift = facingX * u * 0.13f
    val eyeY = drawY - u * 0.22f
    when (h.avatarStyle) {
        "hood", "horned", "nexi" -> {
            val ec = Color(h.accentColor)
            drawCircle(ec.copy(alpha = 0.38f), radius = u * 0.16f, center = Offset(cx - u * 0.18f + eyeShift, eyeY))
            drawCircle(ec.copy(alpha = 0.38f), radius = u * 0.16f, center = Offset(cx + u * 0.18f + eyeShift, eyeY))
            drawCircle(ec, radius = u * 0.09f, center = Offset(cx - u * 0.18f + eyeShift, eyeY))
            drawCircle(ec, radius = u * 0.09f, center = Offset(cx + u * 0.18f + eyeShift, eyeY))
        }
        "skull" -> {
            drawCircle(EyeDark, radius = u * 0.13f, center = Offset(cx - u * 0.19f + eyeShift, eyeY))
            drawCircle(EyeDark, radius = u * 0.13f, center = Offset(cx + u * 0.19f + eyeShift, eyeY))
            drawCircle(Color(0xFFEF4444), radius = u * 0.055f, center = Offset(cx - u * 0.19f + eyeShift, eyeY))
            drawCircle(Color(0xFFEF4444), radius = u * 0.055f, center = Offset(cx + u * 0.19f + eyeShift, eyeY))
        }
        else -> {
            drawCircle(EyeDark, radius = u * 0.11f, center = Offset(cx - u * 0.19f + eyeShift, eyeY))
            drawCircle(EyeDark, radius = u * 0.11f, center = Offset(cx + u * 0.19f + eyeShift, eyeY))
            drawCircle(Color.White, radius = u * 0.045f, center = Offset(cx - u * 0.22f + eyeShift, eyeY - u * 0.03f))
            drawCircle(Color.White, radius = u * 0.045f, center = Offset(cx + u * 0.16f + eyeShift, eyeY - u * 0.03f))
        }
    }
        } // end head translate transform
    } // end torso squash/lean transform

    // Front-layer articulated arms & gloved hands (punching, swinging, aiming, casting!)
    if (tpScaleX > 0.25f) {
        if (pose.leftArmInFront) {
            drawArticulatedArm(pose.leftShoulder, pose.leftElbow, pose.leftHand, u, bodyColor, gloveColor, accentColor, actionGlow, actionGlowColor)
        }
        if (pose.rightArmInFront) {
            drawArticulatedArm(pose.rightShoulder, pose.rightElbow, pose.rightHand, u, bodyColor, gloveColor, accentColor, actionGlow, actionGlowColor)
        }
    }

    // Action VFX: tapered melee slash, shooting muzzle flash, cast hand orbs, ability sky-pillar
    drawHeroActionVfx(engine, pose, drawX, drawY - u * 0.34f, cy, u)

    // Glowing Bubble Shield
    if (engine.shield > 0) {
        val pulse = 1f + sin(engine.worldTime * 5f) * 0.06f
        val r = u * 1.18f * pulse
        val shieldCenter = Offset(drawX, drawY - u * 0.42f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, ShieldCyan.copy(alpha = 0.18f), ShieldCyan.copy(alpha = 0.58f)),
                center = shieldCenter,
                radius = r,
            ),
            radius = r,
            center = shieldCenter,
        )
        drawCircle(
            color = ShieldCyan.copy(alpha = 0.88f),
            radius = r,
            center = shieldCenter,
            style = Stroke(width = 2.8f),
        )
    }
}

internal fun DrawScope.drawWeaponTether(
    hx: Float,
    hy: Float,
    wx: Float,
    wy: Float,
    colorHex: Long,
    u: Float = 26f,
) {
    val c = Color(colorHex)
    val ps = (u / 26f).coerceIn(0.85f, 2.2f)
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(c.copy(alpha = 0.08f), c.copy(alpha = 0.28f)),
            start = Offset(hx, hy),
            end = Offset(wx, wy),
        ),
        start = Offset(hx, hy),
        end = Offset(wx, wy),
        strokeWidth = 2.0f * ps,
        cap = StrokeCap.Round,
    )
}

internal fun DrawScope.drawWeaponIconWorld(
    w: WeaponInstance,
    wx: Float,
    wy: Float,
    u: Float,
    worldTime: Float,
) {
    val deg = (w.aimAngle * 180f / PI.toFloat()) - 90f
    val accent = Color(w.type.accentHex)
    val punch = if (w.swingProgress > 0f) sin(w.swingProgress * PI.toFloat()) else 0f
    val thrustSign = when (w.type) {
        WeaponType.SHOTGUN, WeaponType.SLINGSHOT, WeaponType.CROSSBOW, WeaponType.CANNON -> -0.24f
        else -> 0.42f
    }
    val awx = wx + sin(w.aimAngle) * punch * u * thrustSign
    val awy = wy + cos(w.aimAngle) * punch * u * thrustSign * 0.72f
    val swingBoost = if (w.swingProgress > 0f) punch * 110f - 45f else 0f

    // Subtle rarity aura behind T2/T3/T4/EVO weapons
    if (w.rarity != Rarity.COMMON) {
        val glowAlpha = 0.18f + w.rarity.tier * 0.07f
        drawCircle(w.rarity.color.copy(alpha = glowAlpha), radius = u * 0.65f, center = Offset(awx, awy))
        if (w.rarity == Rarity.AWAKENED) {
            drawCircle(w.rarity.color.copy(alpha = 0.75f), radius = u * 0.74f, center = Offset(awx, awy), style = Stroke(2.4f))
        }
    }
    if (w.swingProgress > 0.25f) {
        drawCircle(accent.copy(alpha = w.swingProgress * 0.35f), radius = u * (0.72f + punch * 0.25f), center = Offset(awx, awy), style = Stroke(3.2f))
    }

    when (w.type) {
        WeaponType.BAT -> {
            withTransform({ rotate(deg + swingBoost, Offset(awx, awy)) }) {
                if (punch > 0.15f) {
                    drawArc(
                        color = accent.copy(alpha = punch * 0.55f),
                        startAngle = -140f,
                        sweepAngle = 95f,
                        useCenter = false,
                        topLeft = Offset(awx - u * 0.9f, awy - u * 0.9f),
                        size = Size(u * 1.8f, u * 1.8f),
                        style = Stroke(width = 5f, cap = StrokeCap.Round),
                    )
                }
                val batBrush = Brush.horizontalGradient(
                    colors = listOf(accent.tint(0.35f), accent, accent.shade(0.65f)),
                    startX = awx - u * 0.16f,
                    endX = awx + u * 0.16f,
                )
                drawRoundRect(batBrush, Offset(awx - u * 0.16f, awy - u * 0.78f), Size(u * 0.32f, u * 1.18f), CornerRadius(u * 0.15f))
                drawRoundRect(Ink, Offset(awx - u * 0.16f, awy - u * 0.78f), Size(u * 0.32f, u * 1.18f), CornerRadius(u * 0.15f), style = Stroke(2.2f))
                drawRect(Color(0xFFE2E8F0), Offset(awx - u * 0.16f, awy - u * 0.48f), Size(u * 0.32f, u * 0.12f))
                drawRoundRect(Color(0xFF78350F), Offset(awx - u * 0.09f, awy + u * 0.12f), Size(u * 0.18f, u * 0.36f), CornerRadius(u * 0.06f))
            }
        }

        WeaponType.SLINGSHOT -> {
            withTransform({ rotate(deg, Offset(awx, awy)) }) {
                val drawPull = u * (0.22f - punch * 0.16f)
                drawLine(Color(0xFF78350F), Offset(awx, awy + u * 0.30f), Offset(awx, awy - u * 0.06f), 6f, StrokeCap.Round)
                drawLine(Color(0xFF92400E), Offset(awx, awy - u * 0.06f), Offset(awx - u * 0.28f, awy - u * 0.40f), 4.5f, StrokeCap.Round)
                drawLine(Color(0xFF92400E), Offset(awx, awy - u * 0.06f), Offset(awx + u * 0.28f, awy - u * 0.40f), 4.5f, StrokeCap.Round)
                drawLine(accent, Offset(awx - u * 0.28f, awy - u * 0.38f), Offset(awx, awy - drawPull), 2.8f)
                drawLine(accent, Offset(awx + u * 0.28f, awy - u * 0.38f), Offset(awx, awy - drawPull), 2.8f)
                drawCircle(Color(0xFFFEF08A), radius = u * (0.10f + punch * 0.06f), center = Offset(awx, awy - drawPull))
            }
        }

        WeaponType.AURA -> {
            val pulse = 0.88f + sin(worldTime * 8f) * 0.12f + punch * 0.35f
            drawCircle(accent.copy(alpha = 0.25f + punch * 0.25f), radius = u * 0.48f * pulse, center = Offset(wx, wy))
            withTransform({ rotate(worldTime * (120f + punch * 240f), Offset(wx, wy)) }) {
                drawCircle(accent, radius = u * 0.34f * pulse, center = Offset(wx, wy), style = Stroke(3f))
                for (k in 0 until 4) {
                    val a = k * (PI.toFloat() / 2f)
                    drawCircle(Color.White, radius = u * 0.07f, center = Offset(wx + cos(a) * u * 0.34f * pulse, wy + sin(a) * u * 0.34f * pulse))
                }
            }
        }

        WeaponType.BOOMERANG -> {
            withTransform({ rotate(worldTime * 420f + punch * 220f, Offset(awx, awy)) }) {
                val p = Path().apply {
                    moveTo(awx - u * 0.40f, awy + u * 0.16f)
                    quadraticTo(awx, awy - u * 0.40f, awx + u * 0.42f, awy + u * 0.16f)
                    quadraticTo(awx, awy - u * 0.10f, awx - u * 0.40f, awy + u * 0.16f)
                    close()
                }
                drawPath(p, accent)
                drawPath(p, Ink, style = Stroke(2.2f))
                drawCircle(Color.White, radius = u * 0.07f, center = Offset(awx, awy - u * 0.18f))
            }
        }

        WeaponType.SHOTGUN -> {
            withTransform({ rotate(deg, Offset(awx, awy)) }) {
                if (punch > 0.25f) {
                    drawCircle(Color(0xFFFDE047).copy(alpha = punch * 0.75f), radius = u * 0.24f * punch, center = Offset(awx, awy - u * 0.74f))
                }
                drawRoundRect(Color(0xFF334155), Offset(awx - u * 0.15f, awy - u * 0.62f), Size(u * 0.30f, u * 0.94f), CornerRadius(u * 0.06f))
                drawLine(Color(0xFF94A3B8), Offset(awx - u * 0.05f, awy - u * 0.58f), Offset(awx - u * 0.05f, awy - u * 0.10f), 2.5f)
                drawRoundRect(accent, Offset(awx - u * 0.17f, awy - u * 0.08f), Size(u * 0.34f, u * 0.24f), CornerRadius(u * 0.04f))
                drawRoundRect(Color(0xFF78350F), Offset(awx - u * 0.11f, awy + u * 0.14f), Size(u * 0.22f, u * 0.26f), CornerRadius(u * 0.05f))
                drawRoundRect(Ink, Offset(awx - u * 0.15f, awy - u * 0.62f), Size(u * 0.30f, u * 0.94f), CornerRadius(u * 0.06f), style = Stroke(2.2f))
            }
        }

        WeaponType.LIGHTNING -> {
            withTransform({ rotate(deg, Offset(awx, awy)) }) {
                drawLine(Color(0xFF334155), Offset(awx, awy + u * 0.40f), Offset(awx, awy - u * 0.34f), 5f, StrokeCap.Round)
                drawCircle(Color(0xFFF59E0B), radius = u * 0.16f, center = Offset(awx, awy - u * 0.22f))
                drawCircle(accent.copy(alpha = 0.45f + punch * 0.35f), radius = u * (0.28f + punch * 0.14f), center = Offset(awx, awy - u * 0.44f))
                drawCircle(accent, radius = u * 0.19f, center = Offset(awx, awy - u * 0.44f))
                drawCircle(Color.White, radius = u * 0.09f, center = Offset(awx, awy - u * 0.44f))
            }
        }

        WeaponType.FIREWAND -> {
            withTransform({ rotate(deg, Offset(awx, awy)) }) {
                drawLine(Color(0xFF78350F), Offset(awx, awy + u * 0.40f), Offset(awx, awy - u * 0.30f), 5f, StrokeCap.Round)
                drawCircle(accent.copy(alpha = 0.42f + punch * 0.35f), radius = u * (0.30f + punch * 0.14f), center = Offset(awx, awy - u * 0.40f))
                drawCircle(accent, radius = u * 0.21f, center = Offset(awx, awy - u * 0.40f))
                drawCircle(Color(0xFFFDE047), radius = u * 0.11f, center = Offset(awx, awy - u * 0.40f))
            }
        }

        WeaponType.SAW -> {
            withTransform({ rotate(worldTime * (560f + punch * 380f), Offset(wx, wy)) }) {
                val r = u * (0.38f + punch * 0.09f)
                for (t in 0 until 8) {
                    val a = t * (PI.toFloat() / 4f)
                    drawLine(
                        Color(0xFFCBD5E1),
                        Offset(wx + cos(a) * r * 0.72f, wy + sin(a) * r * 0.72f),
                        Offset(wx + cos(a) * r * 1.32f, wy + sin(a) * r * 1.32f),
                        4.5f,
                    )
                }
                drawCircle(accent, radius = r, center = Offset(wx, wy))
                drawCircle(Color(0xFFEF4444), radius = r * 0.38f, center = Offset(wx, wy))
                drawCircle(Color(0xFF1E293B), radius = r * 0.16f, center = Offset(wx, wy))
                drawCircle(Ink, radius = r, center = Offset(wx, wy), style = Stroke(2.2f))
            }
        }

        WeaponType.SPEAR, WeaponType.ICE_LANCE -> {
            withTransform({ rotate(deg, Offset(awx, awy)) }) {
                drawLine(Color(0xFF64748B), Offset(awx, awy + u * 0.50f), Offset(awx, awy - u * 0.36f), 4.5f, StrokeCap.Round)
                val tip = Path().apply {
                    moveTo(awx, awy - u * 0.88f)
                    lineTo(awx + u * 0.18f, awy - u * 0.32f)
                    lineTo(awx - u * 0.18f, awy - u * 0.32f)
                    close()
                }
                drawPath(tip, accent); drawPath(tip, Ink, style = Stroke(2f))
            }
        }

        WeaponType.FROST_STAFF, WeaponType.METEOR_ROD, WeaponType.SOLAR_ORB -> {
            withTransform({ rotate(deg, Offset(awx, awy)) }) {
                drawLine(Color(0xFF475569), Offset(awx, awy + u * 0.44f), Offset(awx, awy - u * 0.28f), 5f, StrokeCap.Round)
                drawCircle(accent.copy(alpha = 0.40f + punch * 0.3f), radius = u * 0.30f, center = Offset(awx, awy - u * 0.44f))
                drawCircle(accent, radius = u * 0.20f, center = Offset(awx, awy - u * 0.44f))
                drawCircle(Color.White, radius = u * 0.09f, center = Offset(awx, awy - u * 0.44f))
            }
        }

        WeaponType.SCYTHE -> {
            withTransform({ rotate(deg + swingBoost, Offset(awx, awy)) }) {
                drawLine(Color(0xFF475569), Offset(awx, awy + u * 0.50f), Offset(awx, awy - u * 0.55f), 4.5f, StrokeCap.Round)
                val blade = Path().apply {
                    moveTo(awx, awy - u * 0.55f)
                    quadraticTo(awx + u * 0.72f, awy - u * 0.66f, awx + u * 0.68f, awy - u * 0.08f)
                    quadraticTo(awx + u * 0.36f, awy - u * 0.40f, awx, awy - u * 0.38f)
                    close()
                }
                drawPath(blade, accent); drawPath(blade, Ink, style = Stroke(2f))
            }
        }

        WeaponType.CHAKRAM, WeaponType.SHURIKEN -> {
            withTransform({ rotate(worldTime * 520f + punch * 220f, Offset(awx, awy)) }) {
                val r = u * 0.36f
                if (w.type == WeaponType.CHAKRAM) {
                    drawCircle(accent, radius = r, center = Offset(awx, awy), style = Stroke(5f))
                    drawCircle(Color.White, radius = r * 0.55f, center = Offset(awx, awy), style = Stroke(2f))
                } else {
                    for (k in 0 until 4) {
                        val a = k * (PI.toFloat() / 2f)
                        val star = Path().apply {
                            moveTo(awx, awy)
                            lineTo(awx + cos(a - 0.3f) * r * 0.45f, awy + sin(a - 0.3f) * r * 0.45f)
                            lineTo(awx + cos(a) * r * 1.2f, awy + sin(a) * r * 1.2f)
                            lineTo(awx + cos(a + 0.3f) * r * 0.45f, awy + sin(a + 0.3f) * r * 0.45f)
                            close()
                        }
                        drawPath(star, accent); drawPath(star, Ink, style = Stroke(1.6f))
                    }
                }
            }
        }

        WeaponType.CROSSBOW -> {
            withTransform({ rotate(deg, Offset(awx, awy)) }) {
                drawLine(Color(0xFF78350F), Offset(awx, awy + u * 0.40f), Offset(awx, awy - u * 0.45f), 5f, StrokeCap.Round)
                drawLine(accent, Offset(awx - u * 0.46f, awy - u * 0.22f), Offset(awx + u * 0.46f, awy - u * 0.22f), 4.5f, StrokeCap.Round)
                drawLine(Color.White, Offset(awx - u * 0.44f, awy - u * 0.22f), Offset(awx, awy + u * 0.04f), 2f)
                drawLine(Color.White, Offset(awx + u * 0.44f, awy - u * 0.22f), Offset(awx, awy + u * 0.04f), 2f)
            }
        }

        WeaponType.HAMMER, WeaponType.THUNDER_AXE -> {
            withTransform({ rotate(deg + swingBoost, Offset(awx, awy)) }) {
                drawLine(Color(0xFF78350F), Offset(awx, awy + u * 0.48f), Offset(awx, awy - u * 0.45f), 5f, StrokeCap.Round)
                drawRoundRect(accent, Offset(awx - u * 0.34f, awy - u * 0.66f), Size(u * 0.68f, u * 0.34f), CornerRadius(u * 0.08f))
                drawRoundRect(Ink, Offset(awx - u * 0.34f, awy - u * 0.66f), Size(u * 0.68f, u * 0.34f), CornerRadius(u * 0.08f), style = Stroke(2f))
            }
        }

        WeaponType.POISON_FLASK -> {
            drawCircle(accent, radius = u * 0.26f, center = Offset(awx, awy))
            drawCircle(Ink, radius = u * 0.26f, center = Offset(awx, awy), style = Stroke(2f))
            drawRect(Color(0xFF92400E), Offset(awx - u * 0.10f, awy - u * 0.38f), Size(u * 0.20f, u * 0.16f))
        }

        WeaponType.DAGGER, WeaponType.KATANA -> {
            withTransform({ rotate(deg + swingBoost, Offset(awx, awy)) }) {
                val len = if (w.type == WeaponType.KATANA) u * 0.92f else u * 0.62f
                val blade = Path().apply {
                    moveTo(awx, awy - len)
                    lineTo(awx + u * 0.12f, awy + u * 0.10f)
                    lineTo(awx - u * 0.12f, awy + u * 0.10f)
                    close()
                }
                drawPath(blade, accent); drawPath(blade, Ink, style = Stroke(2f))
                drawLine(Color(0xFF78350F), Offset(awx - u * 0.22f, awy + u * 0.12f), Offset(awx + u * 0.22f, awy + u * 0.12f), 4f)
            }
        }

        WeaponType.LASER_BEAM, WeaponType.CANNON -> {
            withTransform({ rotate(deg, Offset(awx, awy)) }) {
                drawRoundRect(Color(0xFF334155), Offset(awx - u * 0.20f, awy - u * 0.62f), Size(u * 0.40f, u * 0.92f), CornerRadius(u * 0.10f))
                drawRoundRect(Ink, Offset(awx - u * 0.20f, awy - u * 0.62f), Size(u * 0.40f, u * 0.92f), CornerRadius(u * 0.10f), style = Stroke(2.2f))
                drawCircle(accent, radius = u * 0.16f, center = Offset(awx, awy - u * 0.56f))
            }
        }

        WeaponType.WHIP -> {
            withTransform({ rotate(deg + swingBoost * 0.7f, Offset(awx, awy)) }) {
                val p = Path().apply {
                    moveTo(awx, awy + u * 0.40f)
                    quadraticTo(awx + u * 0.42f, awy - u * 0.08f, awx - u * 0.18f, awy - u * 0.58f)
                }
                drawPath(p, accent, style = Stroke(5f, cap = StrokeCap.Round))
                drawCircle(Color(0xFFFDE047), radius = u * 0.10f, center = Offset(awx - u * 0.18f, awy - u * 0.58f))
            }
        }

        WeaponType.SHIELD_BASH -> {
            drawRoundRect(accent, Offset(awx - u * 0.28f, awy - u * 0.34f), Size(u * 0.56f, u * 0.68f), CornerRadius(u * 0.22f))
            drawRoundRect(Ink, Offset(awx - u * 0.28f, awy - u * 0.34f), Size(u * 0.56f, u * 0.68f), CornerRadius(u * 0.22f), style = Stroke(2.2f))
            drawCircle(Color.White.copy(alpha = 0.75f), radius = u * 0.12f, center = Offset(awx, awy))
        }

        WeaponType.VOID_TOME -> {
            drawRoundRect(accent.shade(0.7f), Offset(awx - u * 0.28f, awy - u * 0.36f), Size(u * 0.56f, u * 0.72f), CornerRadius(u * 0.08f))
            drawRoundRect(Ink, Offset(awx - u * 0.28f, awy - u * 0.36f), Size(u * 0.56f, u * 0.72f), CornerRadius(u * 0.08f), style = Stroke(2.2f))
            drawCircle(Color(0xFFF0ABFC), radius = u * 0.12f, center = Offset(awx, awy))
        }

        WeaponType.DRILL -> {
            withTransform({ rotate(deg, Offset(awx, awy)) }) {
                val cone = Path().apply {
                    moveTo(awx, awy - u * 0.76f)
                    lineTo(awx + u * 0.26f, awy + u * 0.12f)
                    lineTo(awx - u * 0.26f, awy + u * 0.12f)
                    close()
                }
                drawPath(cone, accent); drawPath(cone, Ink, style = Stroke(2f))
                drawRoundRect(Color(0xFF334155), Offset(awx - u * 0.20f, awy + u * 0.12f), Size(u * 0.40f, u * 0.28f), CornerRadius(u * 0.06f))
            }
        }
    }

    if (w.rarity != Rarity.COMMON) {
        drawCircle(w.rarity.color, radius = 4f, center = Offset(awx, awy + u * 0.52f))
        drawCircle(Ink, radius = 4f, center = Offset(awx, awy + u * 0.52f), style = Stroke(1.2f))
    }
}

internal fun DrawScope.drawEnemyEntity(
    e: Enemy,
    sx: Float,
    sy: Float,
    u: Float,
    worldTime: Float,
) {
    val scaleMul = if (e.isElite && !e.isBoss) 1.24f else 1f
    val r = e.def.radius * u * scaleMul
    val atkWave = sin(e.attackAnim * PI.toFloat())
    val climbLiftPx = e.climbY * u * 0.94f
    val moveHop = abs(sin(e.walkPhase)) * u * 0.13f * e.moveRatio.coerceAtMost(1.2f)
    val lungeX = sin(e.facing) * atkWave * r * 0.45f
    val lungeY = cos(e.facing) * atkWave * r * 0.28f
    val drawSx = sx + lungeX
    val drawSy = sy + lungeY - climbLiftPx
    val y = drawSy - r * 0.58f - moveHop
    val base = if (e.flash > 0f) Color.White else Color(e.def.bodyHex)
    val dark = if (e.flash > 0f) Color(0xFFE2E8F0) else base.shade(0.62f)
    val light = if (e.flash > 0f) Color.White else base.tint(0.35f)

    // Elite danger aura ring + back-half of 3D orbiting runic nodes
    if (e.isElite && !e.isBoss) {
        val eliteCol = e.eliteTrait?.colorHex?.let { Color(it) } ?: Color(0xFFFF4D6D)
        val pulse = 1.0f + sin(worldTime * 5.5f + e.id) * 0.06f
        val ps = (u / 26f).coerceIn(0.85f, 2.2f)
        drawOval(
            color = eliteCol.copy(alpha = 0.16f),
            topLeft = Offset(drawSx - r * 1.32f * pulse, drawSy - r * 0.36f * pulse),
            size = Size(r * 2.64f * pulse, r * 0.72f * pulse),
        )
        drawOval(
            color = eliteCol.copy(alpha = 0.78f),
            topLeft = Offset(drawSx - r * 1.22f * pulse, drawSy - r * 0.32f * pulse),
            size = Size(r * 2.44f * pulse, r * 0.64f * pulse),
            style = Stroke(width = 2.6f * ps),
        )
        for (k in 0 until 3) {
            val oa = worldTime * 3.0f + k * (2f * PI.toFloat() / 3f) + e.id
            if (sin(oa) >= 0f) continue
            val ox = drawSx + cos(oa) * r * 1.18f
            val oy = y + r * 0.10f + sin(oa) * r * 0.30f
            drawCircle(eliteCol.shade(0.72f), radius = (r * 0.11f).coerceAtLeast(3.0f * ps), center = Offset(ox, oy))
            drawCircle(Ink, radius = (r * 0.11f).coerceAtLeast(3.0f * ps), center = Offset(ox, oy), style = Stroke(1.0f * ps))
        }
    }

    // Windup telegraph glow ring when mob is about to fire or slam
    if (e.windupAnim > 0.08f) {
        val warnCol = if (e.def.ranged) Color(0xFFFDE047) else Color(0xFFFF4D6D)
        drawCircle(
            color = warnCol.copy(alpha = e.windupAnim * 0.45f),
            radius = r * (1.05f + (1f - e.windupAnim) * 0.35f),
            center = Offset(drawSx, y),
            style = Stroke(width = 3.2f),
        )
    }

    // Foreshortened directional SE 2.5D contact shadow (sits on ground or on top of climbed wall)
    val hopShrink = (1f - moveHop / (u * 0.9f)).coerceIn(0.72f, 1f)
    drawOval(
        color = Color(0xFF060A1B).copy(alpha = if (e.isClimbing) 0.46f else 0.36f * hopShrink),
        topLeft = Offset(drawSx - r * 0.94f * hopShrink + r * 0.14f, drawSy - r * 0.14f + r * 0.06f),
        size = Size(r * 1.92f * hopShrink, r * 0.48f * hopShrink),
    )

    // Dynamic lean, climbing scramble wobble, & squash-stretch for running, climbing, and attacking
    val moveLean = sin(e.facing) * 7f * e.moveRatio.coerceAtMost(1.1f)
    val climbWobble = if (e.isClimbing) sin(e.walkPhase * 1.4f) * 9.5f else 0f
    val atkLean = sin(e.facing) * atkWave * 14f
    val stretchY = 1f - e.windupAnim * 0.14f + atkWave * 0.12f + e.moveRatio * sin(e.walkPhase * 2f) * 0.05f + if (e.isClimbing) 0.06f else 0f
    val stretchX = (1f / stretchY).coerceIn(0.86f, 1.18f)

    withTransform({
        rotate(moveLean + atkLean + climbWobble, Offset(drawSx, y))
        scale(stretchX, stretchY, Offset(drawSx, y))
    }) {
        drawDetailedMobBody(e, drawSx, drawSy, y, r, base, dark, light, worldTime)
    }

    // Front-half of 3D orbiting elite runic nodes (passing cleanly IN FRONT of enemy!)
    if (e.isElite && !e.isBoss) {
        val eliteCol = e.eliteTrait?.colorHex?.let { Color(it) } ?: Color(0xFFFF4D6D)
        val ps = (u / 26f).coerceIn(0.85f, 2.2f)
        for (k in 0 until 3) {
            val oa = worldTime * 3.0f + k * (2f * PI.toFloat() / 3f) + e.id
            if (sin(oa) < 0f) continue
            val ox = drawSx + cos(oa) * r * 1.18f
            val oy = y + r * 0.10f + sin(oa) * r * 0.30f
            drawCircle(eliteCol.tint(0.28f), radius = (r * 0.125f).coerceAtLeast(3.4f * ps), center = Offset(ox, oy))
            drawCircle(Ink, radius = (r * 0.125f).coerceAtLeast(3.4f * ps), center = Offset(ox, oy), style = Stroke(1.1f * ps))
        }
    }

    // Attack strike / cast flash arc in front of mob
    if (e.attackAnim > 0.12f) {
        val atkDeg = (e.facing * 180f / PI.toFloat()) - 90f
        if (e.def.ranged || e.isBoss) {
            drawCircle(
                color = (e.eliteTrait?.colorHex?.let { Color(it) } ?: Color(e.def.bodyHex)).copy(alpha = atkWave * 0.65f),
                radius = r * (0.9f + (1f - e.attackAnim) * 0.6f),
                center = Offset(drawSx + sin(e.facing) * r * 0.7f, y + cos(e.facing) * r * 0.4f),
                style = Stroke(width = 3.5f),
            )
        } else {
            withTransform({ rotate(atkDeg, Offset(drawSx, y)) }) {
                drawArc(
                    color = Color(0xFFFFE066).copy(alpha = e.attackAnim * 0.85f),
                    startAngle = -135f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(drawSx - r * 1.45f, y - r * 1.45f),
                    size = Size(r * 2.90f, r * 2.90f),
                    style = Stroke(width = (r * 0.18f * e.attackAnim).coerceAtLeast(3.5f), cap = StrokeCap.Round),
                )
            }
        }
    }

    // Elite glowing crown above head
    if (e.isElite && !e.isBoss) {
        val traitCol = e.eliteTrait?.colorHex?.let { Color(it) } ?: Color(0xFFFFD43B)
        val crownY = y - r * 1.08f
        val crown = Path().apply {
            moveTo(drawSx - r * 0.40f, crownY + r * 0.14f)
            lineTo(drawSx - r * 0.48f, crownY - r * 0.22f)
            lineTo(drawSx - r * 0.18f, crownY - r * 0.02f)
            lineTo(drawSx, crownY - r * 0.32f)
            lineTo(drawSx + r * 0.18f, crownY - r * 0.02f)
            lineTo(drawSx + r * 0.48f, crownY - r * 0.22f)
            lineTo(drawSx + r * 0.40f, crownY + r * 0.14f)
            close()
        }
        drawPath(crown, traitCol)
        drawPath(crown, Ink, style = Stroke(2f, join = StrokeJoin.Round))
    }

    // Ice block tint when monster is frozen
    if (e.freezeTimer > 0f) {
        drawRoundRect(
            color = Color(0xFF38BDF8).copy(alpha = 0.42f),
            topLeft = Offset(drawSx - r * 1.02f, y - r * 0.98f),
            size = Size(r * 2.04f, r * 1.92f),
            cornerRadius = CornerRadius(r * 0.28f),
        )
        drawRoundRect(
            color = Color(0xFFE0F2FE).copy(alpha = 0.85f),
            topLeft = Offset(drawSx - r * 1.02f, y - r * 0.98f),
            size = Size(r * 2.04f, r * 1.92f),
            cornerRadius = CornerRadius(r * 0.28f),
            style = Stroke(width = 2.4f),
        )
    }

    if (!e.isBoss && ((e.hp < e.maxHp && e.maxHp >= 35f) || e.isElite || e.isGoblin)) {
        val ps = (u / 26f).coerceIn(0.85f, 2.2f)
        val bw = r * 1.95f
        val bh = (if (e.isElite || e.isGoblin) 5.8f else 4.2f) * ps
        val bx = drawSx - bw / 2f
        val by = if (e.isElite) {
            y - r * 1.48f - bh - 4f * ps
        } else {
            y - r - bh - 6f * ps
        }
        val ratio = (e.hp / e.maxHp).coerceIn(0f, 1f)
        drawRoundRect(
            Color(0xFF0A0F24).copy(alpha = 0.86f),
            Offset(bx - 1.5f * ps, by - 1.5f * ps),
            Size(bw + 3f * ps, bh + 3f * ps),
            CornerRadius(bh * 0.65f),
        )
        val barColor = when {
            e.isGoblin -> Color(0xFFFACC15)
            e.isElite -> e.eliteTrait?.colorHex?.let { Color(it) } ?: Color(0xFFFBBF24)
            else -> Color(0xFFF43F5E)
        }
        if (ratio > 0.01f) {
            drawRoundRect(
                barColor,
                Offset(bx, by),
                Size(bw * ratio, bh),
                CornerRadius(bh * 0.5f),
            )
            // Soft top sheen for crisp, soothing readability
            drawRoundRect(
                Color.White.copy(alpha = 0.28f),
                Offset(bx, by),
                Size(bw * ratio, bh * 0.42f),
                CornerRadius(bh * 0.5f),
            )
        }
    }
}
