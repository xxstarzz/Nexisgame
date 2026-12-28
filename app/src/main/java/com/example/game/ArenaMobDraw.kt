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
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal val MobInk = Color(0xFF0C0F21)
internal val MobEyeDark = Color(0xFF0A0D1C)

internal fun Color.mobShade(factor: Float): Color = Color(
    red = (red * factor).coerceIn(0f, 1f),
    green = (green * factor).coerceIn(0f, 1f),
    blue = (blue * factor).coerceIn(0f, 1f),
    alpha = alpha,
)

internal fun Color.mobTint(amount: Float): Color = Color(
    red = (red + (1f - red) * amount).coerceIn(0f, 1f),
    green = (green + (1f - green) * amount).coerceIn(0f, 1f),
    blue = (blue + (1f - blue) * amount).coerceIn(0f, 1f),
    alpha = alpha,
)

internal fun DrawScope.drawDetailedMobBody(
    e: Enemy,
    sx: Float,
    sy: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val facingSign = if (sin(e.facing) >= 0f) 1f else -1f

    if (e.isBoss) {
        drawDetailedBoss(e, sx, y, r, base, dark, light, facingSign, worldTime)
        return
    }
    if (e.isGoblin) {
        drawGoldenGoblin(e, sx, sy, y, r, base, dark, light, facingSign, worldTime)
        return
    }

    when (e.def.id) {
        "blob" -> drawGelatinousSlime(e, sx, y, r, base, dark, light, worldTime)
        "lava_slime" -> drawLavaSlime(e, sx, y, r, base, dark, light, worldTime)
        "dasher" -> drawRazorPredator(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "spitter" -> drawVenomSpitter(e, sx, y, r, base, dark, light, worldTime)
        "toxic_shroom" -> drawToxicShroom(e, sx, y, r, base, dark, light, worldTime)
        "rattle_box" -> drawMimicChest(e, sx, y, r, base, dark, light, worldTime)
        "moss_crab" -> drawMossCrab(e, sx, y, r, base, dark, light, worldTime)
        "ember_mite" -> drawEmberMite(e, sx, y, r, base, dark, light, worldTime)
        "spark_bug" -> drawSparkBug(e, sx, y, r, base, dark, light, worldTime)
        "crystal_spider" -> drawCrystalSpider(e, sx, y, r, base, dark, light, worldTime)
        "frost_imp" -> drawFrostImp(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "violet_imp" -> drawVioletImp(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "shadow_bat" -> drawShadowBat(e, sx, y, r, base, dark, light, worldTime)
        "blood_bat" -> drawBloodBat(e, sx, y, r, base, dark, light, worldTime)
        "bomber" -> drawSapperBomber(e, sx, y, r, base, dark, light, worldTime)
        "sand_wyrm" -> drawSandWyrm(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "magma_hound" -> drawMagmaHound(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "dire_wolf" -> drawDireWolf(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "phantom" -> drawShadowPhantom(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "ghost_wisp" -> drawGhostWisp(e, sx, y, r, base, dark, light, worldTime)
        "neon_wisp" -> drawNeonWisp(e, sx, y, r, base, dark, light, worldTime)
        "plasma_orb" -> drawPlasmaOrb(e, sx, y, r, base, dark, light, worldTime)
        "storm_caller" -> drawStormCaller(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "thunder_drone" -> drawThunderDrone(e, sx, y, r, base, dark, light, worldTime)
        "ice_knight" -> drawIceKnight(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "bone_mage" -> drawBoneMage(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "brute" -> drawIronBrute(e, sx, y, r, base, dark, light, facingSign)
        "obsidian_brute" -> drawObsidianBrute(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "stone_golem" -> drawStoneGolem(e, sx, y, r, base, dark, light, worldTime)
        "frost_giant" -> drawFrostGiant(e, sx, y, r, base, dark, light, facingSign, worldTime)
        "verdant_treant" -> drawVerdantTreant(e, sx, y, r, base, dark, light, worldTime)
        else -> drawGelatinousSlime(e, sx, y, r, base, dark, light, worldTime)
    }
}

/** Articulated 2-segment biped legs (thigh -> knee -> shin -> boot/claw) with stance/swing arcs, ankle pitch rotation, and grounded knee bend. */
internal fun DrawScope.drawArticulatedBipedLegs(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    thighColor: Color,
    bootColor: Color,
    hipSpread: Float = 0.34f,
    legLen: Float = 0.78f,
    strideScale: Float = 1f,
    strokeScale: Float = 1f,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val phase = e.walkPhase
    val climbAmp = if (e.isClimbing) 1.35f else 1f
    val atk = sin(e.attackAnim.coerceIn(0f, 1f) * PI.toFloat())
    val w = (r * 0.20f * strokeScale).coerceAtLeast(3.2f)
    val hipBounce = sin(phase * 2f) * r * 0.045f * move
    val hipList = sin(phase) * r * 0.032f * move

    for (side in listOf(-1f, 1f)) {
        val p = phase + if (side < 0f) 0f else PI.toFloat()
        val swing = sin(p) * r * 0.30f * move * strideScale * climbAmp
        val swingUp = (-cos(p)).coerceAtLeast(0f)
        val lift = (swingUp * swingUp) * r * 0.26f * move * climbAmp
        val stanceCompress = cos(p).coerceAtLeast(0f) * r * 0.05f * move
        val hip = Offset(sx + side * r * hipSpread, y + r * 0.28f + hipBounce + side * hipList)
        val knee = Offset(
            hip.x + swing * 0.54f + side * r * 0.07f,
            hip.y + r * legLen * 0.46f - lift * 0.65f + stanceCompress * 0.5f,
        )
        val foot = Offset(
            hip.x + swing + side * r * (0.04f + atk * 0.06f),
            hip.y + r * legLen - lift + stanceCompress,
        )
        val anklePitch = sin(p) * 26f * move

        drawLine(MobInk, hip, knee, w + 3.2f, StrokeCap.Round)
        drawLine(thighColor, hip, knee, w, StrokeCap.Round)
        drawLine(MobInk, knee, foot, w * 0.90f + 3.0f, StrokeCap.Round)
        drawLine(thighColor.mobShade(0.88f), knee, foot, w * 0.90f, StrokeCap.Round)

        // Articulated boot/claw with ankle pitch rotation and ground contact sole
        withTransform({ rotate(anklePitch, foot) }) {
            drawOval(bootColor, Offset(foot.x - r * 0.17f, foot.y - r * 0.10f), Size(r * 0.36f, r * 0.22f))
            drawOval(MobInk, Offset(foot.x - r * 0.17f, foot.y - r * 0.10f), Size(r * 0.36f, r * 0.22f), style = Stroke(2.0f * strokeScale))
            drawLine(thighColor.mobTint(0.28f), Offset(foot.x - r * 0.12f, foot.y + r * 0.06f), Offset(foot.x + r * 0.14f, foot.y + r * 0.06f), 1.8f * strokeScale, StrokeCap.Round)
        }
    }
}

/** Articulated 4-legged quadruped rig with galloping spine flex, paw pitch & trot phase coordination. */
internal fun DrawScope.drawQuadrupedLegs(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    frontColor: Color,
    backColor: Color,
    bodyWidth: Float = 0.72f,
    legHeight: Float = 0.62f,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val w = (r * 0.17f).coerceAtLeast(3.0f)
    val spineFlex = sin(e.walkPhase) * r * 0.07f * move
    val specs = listOf(
        Triple(-bodyWidth * 0.82f, PI.toFloat() * 0.5f, false),
        Triple(bodyWidth * 0.64f, PI.toFloat() * 1.5f, false),
        Triple(-bodyWidth * 0.56f, 0f, true),
        Triple(bodyWidth * 0.84f, PI.toFloat(), true),
    )
    for ((hxOff, phaseOff, isFront) in specs) {
        val p = e.walkPhase + phaseOff
        val swing = sin(p) * r * 0.28f * move
        val swingUp = (-cos(p)).coerceAtLeast(0f)
        val lift = (swingUp * swingUp) * r * 0.20f * move
        val spineOffset = if (isFront) -spineFlex * 0.7f else spineFlex
        val hip = Offset(sx + r * hxOff, y + r * 0.22f + spineOffset)
        val knee = Offset(hip.x + swing * 0.52f, hip.y + r * legHeight * 0.48f - lift * 0.6f)
        val paw = Offset(hip.x + swing, hip.y + r * legHeight - lift)
        val col = if (isFront) frontColor else backColor
        val pawPitch = sin(p) * 24f * move

        drawLine(MobInk, hip, knee, w + 2.8f, StrokeCap.Round)
        drawLine(col, hip, knee, w, StrokeCap.Round)
        drawLine(MobInk, knee, paw, w * 0.85f + 2.6f, StrokeCap.Round)
        drawLine(col.mobShade(0.86f), knee, paw, w * 0.85f, StrokeCap.Round)

        withTransform({ rotate(pawPitch, paw) }) {
            drawCircle(col.mobShade(0.75f), radius = r * 0.11f, center = paw)
            drawCircle(MobInk, radius = r * 0.11f, center = paw, style = Stroke(1.8f))
            val clawDir = if (sin(e.facing) >= 0f) 1f else -1f
            drawLine(Color.White, paw, Offset(paw.x + clawDir * r * 0.08f, paw.y + r * 0.06f), 1.6f, StrokeCap.Round)
        }
    }
}

/** Articulated shoulder -> elbow -> hand arm with clean outline and joint cap. */
internal fun DrawScope.drawArticulatedArm(
    shoulder: Offset,
    elbow: Offset,
    hand: Offset,
    upperColor: Color,
    foreColor: Color,
    handColor: Color,
    thickness: Float,
    handRadius: Float,
) {
    val w = thickness.coerceAtLeast(3.0f)
    drawLine(MobInk, shoulder, elbow, w + 2.8f, StrokeCap.Round)
    drawLine(upperColor, shoulder, elbow, w, StrokeCap.Round)
    drawLine(MobInk, elbow, hand, w * 0.9f + 2.6f, StrokeCap.Round)
    drawLine(foreColor, elbow, hand, w * 0.9f, StrokeCap.Round)
    drawCircle(handColor, radius = handRadius, center = hand)
    drawCircle(MobInk, radius = handRadius, center = hand, style = Stroke(1.9f))
}

/** Directional tracking eyes that follow e.facing, narrow on windup, and wince on hit! */
internal fun DrawScope.drawTrackingEyes(
    e: Enemy,
    sx: Float,
    eyeY: Float,
    r: Float,
    eyeColor: Color,
    angry: Boolean = true,
    eyeSep: Float = 0.28f,
    glowPupil: Boolean = false,
) {
    val lookX = sin(e.facing) * r * 0.12f
    val lookY = cos(e.facing) * r * 0.05f
    val cx = sx + lookX
    val cy = eyeY + lookY
    val er = (r * 0.145f).coerceAtLeast(2.4f)
    val hurtWince = e.hurtAnim > 0.35f

    if (hurtWince) {
        val w = (r * 0.09f).coerceAtLeast(2f)
        for (side in listOf(-1f, 1f)) {
            val ex = cx + side * r * eyeSep
            drawLine(MobInk, Offset(ex - side * er * 0.8f, cy - er * 0.6f), Offset(ex + side * er * 0.4f, cy), w, StrokeCap.Round)
            drawLine(MobInk, Offset(ex + side * er * 0.4f, cy), Offset(ex - side * er * 0.8f, cy + er * 0.6f), w, StrokeCap.Round)
        }
        return
    }

    val squint = 1f - e.windupAnim.coerceIn(0f, 1f) * 0.35f
    for (side in listOf(-1f, 1f)) {
        val ex = cx + side * r * eyeSep
        drawOval(eyeColor, Offset(ex - er, cy - er * squint), Size(er * 2f, er * 2f * squint))
        if (glowPupil) {
            drawCircle(Color.White.copy(alpha = 0.90f), radius = er * 0.44f, center = Offset(ex + lookX * 0.15f, cy))
        } else {
            drawCircle(Color.White.copy(alpha = 0.78f), radius = er * 0.34f, center = Offset(ex - er * 0.25f, cy - er * 0.25f * squint))
        }
    }
    if (angry) {
        val browW = (r * 0.095f).coerceAtLeast(2f)
        drawLine(MobInk, Offset(cx - r * (eyeSep + 0.16f), cy - r * 0.22f), Offset(cx - r * (eyeSep - 0.14f), cy - r * 0.08f), browW, StrokeCap.Round)
        drawLine(MobInk, Offset(cx + r * (eyeSep + 0.16f), cy - r * 0.22f), Offset(cx + r * (eyeSep - 0.14f), cy - r * 0.08f), browW, StrokeCap.Round)
    }
}

private fun DrawScope.drawGelatinousSlime(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val hopCycle = e.walkPhase * 1.3f
    val squash = (-cos(hopCycle)).coerceAtLeast(0f) * 0.32f * move
    val stretch = (sin(hopCycle)).coerceAtLeast(0f) * 0.28f * move
    val breath = sin(worldTime * 4.5f + e.id) * 0.05f * (1f - move)
    val rx = r * (1.08f + squash - stretch * 0.42f + breath)
    val ry = r * (0.92f - squash * 0.55f + stretch + breath)
    val hopLift = (stretch * r * 0.30f - squash * r * 0.14f)
    val cy = y - hopLift

    val puddleScale = 1f + squash * 0.85f
    drawOval(dark.copy(alpha = 0.72f), Offset(sx - rx * 1.15f * puddleScale, y + ry * 0.42f), Size(rx * 2.3f * puddleScale, ry * 0.55f))
    val dome = Path().apply {
        moveTo(sx - rx, cy + ry * 0.62f)
        cubicTo(sx - rx * 1.05f, cy - ry * 0.75f, sx - rx * 0.35f, cy - ry * 1.10f, sx, cy - ry * 1.02f)
        cubicTo(sx + rx * 0.45f, cy - ry * 1.12f, sx + rx * 1.05f, cy - ry * 0.72f, sx + rx, cy + ry * 0.62f)
        quadraticTo(sx + rx * 0.45f, cy + ry * 0.88f, sx, cy + ry * 0.76f)
        quadraticTo(sx - rx * 0.45f, cy + ry * 0.88f, sx - rx, cy + ry * 0.62f)
        close()
    }
    drawPath(dome, Brush.radialGradient(listOf(light, base, dark), Offset(sx - rx * 0.25f, cy - ry * 0.35f), r * 1.35f))
    val bobOrb = (squash - stretch) * r * 0.22f + sin(worldTime * 4.5f + e.id) * r * 0.08f
    drawCircle(dark.mobShade(0.75f).copy(alpha = 0.52f), radius = r * 0.25f, center = Offset(sx + r * 0.14f, cy + r * 0.06f + bobOrb))
    drawCircle(light.copy(alpha = 0.65f), radius = r * 0.11f, center = Offset(sx - r * 0.42f, cy - r * 0.18f - bobOrb))
    drawOval(Color.White.copy(alpha = 0.38f), Offset(sx - rx * 0.52f, cy - ry * 0.76f), Size(rx * 0.56f, ry * 0.26f))
    drawPath(dome, MobInk, style = Stroke(2.6f, join = StrokeJoin.Round))
    val grin = Path().apply {
        moveTo(sx - r * 0.32f, cy + r * 0.18f)
        quadraticTo(sx, cy + r * 0.40f, sx + r * 0.32f, cy + r * 0.18f)
    }
    drawPath(grin, MobInk, style = Stroke(2.5f, cap = StrokeCap.Round))
    drawTrackingEyes(e, sx, cy - r * 0.18f, r, MobEyeDark, angry = true)
}

private fun DrawScope.drawLavaSlime(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val hopCycle = e.walkPhase * 1.3f
    val squash = (-cos(hopCycle)).coerceAtLeast(0f) * 0.30f * move
    val stretch = (sin(hopCycle)).coerceAtLeast(0f) * 0.26f * move
    val pulse = sin(worldTime * 8f + e.id) * 0.08f * (1f - move)
    val rx = r * (1.06f + squash - stretch * 0.35f + pulse)
    val ry = r * (0.94f - squash * 0.5f + stretch + pulse)
    val hopLift = (stretch * r * 0.28f - squash * r * 0.12f)
    val cy = y - hopLift

    drawOval(Color(0xFF7F1D1D).copy(alpha = 0.65f), Offset(sx - rx * 1.18f, y + ry * 0.38f), Size(rx * 2.36f, ry * 0.52f))
    drawOval(Brush.radialGradient(listOf(Color(0xFFFDE047), Color(0xFFFF6B35), dark), Offset(sx, cy), r * 1.15f), Offset(sx - rx, cy - ry * 0.85f), Size(rx * 2f, ry * 1.7f))
    drawOval(MobInk, Offset(sx - rx, cy - ry * 0.85f), Size(rx * 2f, ry * 1.7f), style = Stroke(2.8f))
    val plateLag = (squash - stretch) * r * 0.18f
    drawRoundRect(Color(0xFF334155), Offset(sx - rx * 0.86f, cy - ry * 0.56f + plateLag), Size(r * 0.66f, r * 0.42f), CornerRadius(6f))
    drawRoundRect(Color(0xFF334155), Offset(sx + rx * 0.20f, cy - ry * 0.50f + plateLag), Size(r * 0.64f, r * 0.40f), CornerRadius(6f))
    drawRoundRect(Color(0xFF1E293B), Offset(sx - r * 0.44f, cy + r * 0.22f - plateLag * 0.6f), Size(r * 0.88f, r * 0.34f), CornerRadius(6f))
    val sparkY = cy - ry * 1.16f - abs(sin(worldTime * 7f + e.id)) * r * 0.26f
    drawCircle(Color(0xFFFDE047), radius = r * 0.13f, center = Offset(sx - r * 0.2f, sparkY))
    drawTrackingEyes(e, sx, cy - r * 0.12f, r, Color(0xFFFEF08A), angry = true, glowPupil = true)
}

private fun DrawScope.drawRazorPredator(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    facingSign: Float,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val atk = sin(e.attackAnim.coerceIn(0f, 1f) * PI.toFloat())
    val tailSway = sin(e.walkPhase) * r * 0.32f * move + sin(worldTime * 12f + e.id) * r * 0.14f * (1f - move)
    val strideBob = sin(e.walkPhase * 2f) * r * 0.05f * move
    val cy = y + strideBob

    drawArticulatedBipedLegs(e, sx, cy, r, dark.mobShade(0.75f), Color(0xFF1E293B), hipSpread = 0.34f, legLen = 0.78f, strideScale = 1.3f)
    val tail = Path().apply {
        moveTo(sx - facingSign * r * 0.52f, cy + r * 0.14f)
        quadraticTo(sx - facingSign * r * 1.15f, cy - r * 0.10f + tailSway, sx - facingSign * r * 1.48f, cy - r * 0.32f + tailSway)
        lineTo(sx - facingSign * r * 0.96f, cy + r * 0.34f)
        close()
    }
    drawPath(tail, dark); drawPath(tail, MobInk, style = Stroke(2f))

    val hornL = Path().apply { moveTo(sx - r * 0.36f, cy - r * 0.48f); quadraticTo(sx - r * 0.92f, cy - r * 1.05f, sx - r * 0.50f, cy - r * 1.30f); lineTo(sx - r * 0.14f, cy - r * 0.70f); close() }
    val hornR = Path().apply { moveTo(sx + r * 0.36f, cy - r * 0.48f); quadraticTo(sx + r * 0.92f, cy - r * 1.05f, sx + r * 0.50f, cy - r * 1.30f); lineTo(sx + r * 0.14f, cy - r * 0.70f); close() }
    drawPath(hornL, Color(0xFFE2E8F0)); drawPath(hornL, MobInk, style = Stroke(2f))
    drawPath(hornR, Color(0xFFE2E8F0)); drawPath(hornR, MobInk, style = Stroke(2f))

    drawOval(Brush.radialGradient(listOf(light, base, dark), Offset(sx - r * 0.2f, cy - r * 0.25f), r * 1.15f), Offset(sx - r * 0.80f, cy - r * 0.72f), Size(r * 1.60f, r * 1.40f))
    drawOval(MobInk, Offset(sx - r * 0.80f, cy - r * 0.72f), Size(r * 1.60f, r * 1.40f), style = Stroke(2.6f))
    val armSwing = sin(e.walkPhase) * r * 0.26f * move
    for (side in listOf(-1f, 1f)) {
        val slash = atk * r * 0.36f
        val sh = Offset(sx + side * r * 0.64f, cy - r * 0.08f)
        val el = Offset(sh.x + side * r * 0.24f, sh.y + r * 0.14f + side * armSwing * 0.4f)
        val hd = Offset(el.x + side * r * 0.16f + sin(e.facing) * slash, el.y + r * 0.14f - slash * 0.4f + side * armSwing)
        drawArticulatedArm(sh, el, hd, base, dark, Color.White, r * 0.16f, r * 0.14f)
        drawLine(Color.White, hd, Offset(hd.x + side * r * 0.24f, hd.y + r * 0.24f), 2.8f, StrokeCap.Round)
    }
    drawTrackingEyes(e, sx, cy - r * 0.18f, r, Color(0xFFFDE047), angry = true)
}

private fun DrawScope.drawVenomSpitter(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val sacPulse = 1f + sin(worldTime * 7f + e.id) * 0.12f + e.windupAnim * 0.32f
    drawQuadrupedLegs(e, sx, y, r, base.mobShade(0.85f), dark, bodyWidth = 0.84f, legHeight = 0.56f)
    drawOval(Brush.radialGradient(listOf(light, base, dark), Offset(sx, y - r * 0.3f), r * 1.2f), Offset(sx - r * 0.90f, y - r * 0.70f), Size(r * 1.80f, r * 1.44f))
    drawOval(MobInk, Offset(sx - r * 0.90f, y - r * 0.70f), Size(r * 1.80f, r * 1.44f), style = Stroke(2.6f))
    // Swelling toxic throat sac
    drawOval(Color(0xFFA3E635), Offset(sx - r * 0.52f * sacPulse, y + r * 0.04f), Size(r * 1.04f * sacPulse, r * 0.56f * sacPulse))
    drawOval(MobInk, Offset(sx - r * 0.52f * sacPulse, y + r * 0.04f), Size(r * 1.04f * sacPulse, r * 0.56f * sacPulse), style = Stroke(2f))
    // Raised frog eye ridges
    for (side in listOf(-1f, 1f)) {
        drawCircle(base, radius = r * 0.30f, center = Offset(sx + side * r * 0.44f, y - r * 0.56f))
        drawCircle(MobInk, radius = r * 0.30f, center = Offset(sx + side * r * 0.44f, y - r * 0.56f), style = Stroke(2.2f))
    }
    drawTrackingEyes(e, sx, y - r * 0.56f, r * 0.9f, Color(0xFFFDE047), angry = false, eyeSep = 0.48f)
}

private fun DrawScope.drawToxicShroom(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val sway = sin(worldTime * 8f + e.id) * r * 0.07f
    drawArticulatedBipedLegs(e, sx, y, r, Color(0xFFE2E8F0), Color(0xFF94A3B8), hipSpread = 0.28f, legLen = 0.74f)
    drawRoundRect(Color(0xFFF1F5F9), Offset(sx - r * 0.46f, y - r * 0.24f), Size(r * 0.92f, r * 0.88f), CornerRadius(r * 0.24f))
    drawRoundRect(MobInk, Offset(sx - r * 0.46f, y - r * 0.24f), Size(r * 0.92f, r * 0.88f), CornerRadius(r * 0.24f), style = Stroke(2.4f))
    val cap = Path().apply {
        moveTo(sx - r * 1.15f + sway, y - r * 0.14f)
        cubicTo(sx - r * 1.18f + sway, y - r * 1.18f, sx + r * 1.18f + sway, y - r * 1.18f, sx + r * 1.15f + sway, y - r * 0.14f)
        quadraticTo(sx, y + r * 0.06f, sx - r * 1.15f + sway, y - r * 0.14f)
        close()
    }
    drawPath(cap, Brush.radialGradient(listOf(light, base, dark), Offset(sx - r * 0.2f, y - r * 0.7f), r * 1.25f))
    drawCircle(Color(0xFFECFCCB), radius = r * 0.22f, center = Offset(sx - r * 0.46f + sway, y - r * 0.60f))
    drawCircle(Color(0xFFECFCCB), radius = r * 0.16f, center = Offset(sx + r * 0.44f + sway, y - r * 0.48f))
    drawCircle(Color(0xFFECFCCB), radius = r * 0.14f, center = Offset(sx + r * 0.05f + sway, y - r * 0.84f))
    drawPath(cap, MobInk, style = Stroke(2.6f, join = StrokeJoin.Round))
    // Floating toxic spore motes
    val spY = y - r * 1.18f - ((worldTime * 0.9f + e.id * 0.2f) % 1f) * r * 0.35f
    drawCircle(Color(0xFFA3E635).copy(alpha = 0.8f), radius = r * 0.10f, center = Offset(sx + sway * 2f, spY))
    drawTrackingEyes(e, sx, y + r * 0.16f, r * 0.78f, MobEyeDark, angry = true)
}

private fun DrawScope.drawMimicChest(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val atk = sin(e.attackAnim.coerceIn(0f, 1f) * PI.toFloat())
    val chomp = (abs(sin(worldTime * 7.5f + e.id)) * 0.30f + atk * 0.44f) * r
    drawArticulatedBipedLegs(e, sx, y, r, Color(0xFF92400E), Color(0xFF451A03), hipSpread = 0.36f, legLen = 0.72f)
    drawRoundRect(dark, Offset(sx - r * 0.92f, y - r * 0.12f), Size(r * 1.84f, r * 0.78f), CornerRadius(r * 0.16f))
    drawRoundRect(MobInk, Offset(sx - r * 0.92f, y - r * 0.12f), Size(r * 1.84f, r * 0.78f), CornerRadius(r * 0.16f), style = Stroke(2.6f))
    drawRoundRect(Color(0xFFFDE047), Offset(sx - r * 0.18f, y + r * 0.08f), Size(r * 0.36f, r * 0.34f), CornerRadius(4f))

    drawRect(Color(0xFF450A0A), Offset(sx - r * 0.80f, y - r * 0.24f - chomp * 0.7f), Size(r * 1.60f, r * 0.26f + chomp))
    drawOval(Color(0xFFFF4D6D), Offset(sx - r * 0.24f, y - r * 0.08f), Size(r * 0.48f, r * 0.42f))
    for (t in -2..2) {
        val tx = sx + t * r * 0.30f
        val ty = y - r * 0.12f
        val tooth = Path().apply { moveTo(tx - r * 0.10f, ty); lineTo(tx, ty - r * 0.18f); lineTo(tx + r * 0.10f, ty); close() }
        drawPath(tooth, Color.White)
    }
    val lidTop = y - r * 0.84f - chomp
    drawRoundRect(Brush.verticalGradient(listOf(light, base, dark), lidTop, lidTop + r * 0.65f), Offset(sx - r * 0.95f, lidTop), Size(r * 1.90f, r * 0.64f), CornerRadius(r * 0.22f))
    drawRect(Color(0xFFFBBF24), Offset(sx - r * 0.68f, lidTop), Size(r * 0.18f, r * 0.64f))
    drawRect(Color(0xFFFBBF24), Offset(sx + r * 0.50f, lidTop), Size(r * 0.18f, r * 0.64f))
    drawRoundRect(MobInk, Offset(sx - r * 0.95f, lidTop), Size(r * 1.90f, r * 0.64f), CornerRadius(r * 0.22f), style = Stroke(2.6f))
    drawTrackingEyes(e, sx, lidTop + r * 0.36f, r * 0.9f, Color(0xFFFDE047), angry = true, glowPupil = true)
}

private fun DrawScope.drawMossCrab(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    for (side in listOf(-1f, 1f)) {
        for (j in -1..1) {
            val tripodGroup = if ((j + if (side > 0) 1 else 0) % 2 == 0) 0f else PI.toFloat()
            val p = e.walkPhase * 1.4f + tripodGroup
            val legReach = sin(p) * r * 0.22f * move + sin(worldTime * 6f + j) * r * 0.04f * (1f - move)
            val legLift = (-cos(p)).coerceAtLeast(0f) * r * 0.16f * move
            val hip = Offset(sx + side * r * 0.68f, y + j * r * 0.20f + r * 0.14f)
            val knee = Offset(hip.x + side * r * 0.32f + legReach * 0.5f, hip.y - r * 0.16f - legLift * 0.6f)
            val foot = Offset(hip.x + side * r * 0.58f + legReach, hip.y + r * 0.26f - legLift)
            drawLine(MobInk, hip, knee, 5.4f, StrokeCap.Round)
            drawLine(dark.mobShade(0.75f), hip, knee, 3.6f, StrokeCap.Round)
            drawLine(MobInk, knee, foot, 4.6f, StrokeCap.Round)
            drawLine(dark.mobShade(0.65f), knee, foot, 2.8f, StrokeCap.Round)
        }
    }
    val snap = abs(sin(worldTime * 6f + e.id)) * r * 0.18f + sin(e.attackAnim * PI.toFloat()) * r * 0.22f
    val pincerSway = sin(e.walkPhase) * r * 0.12f * move
    for (side in listOf(-1f, 1f)) {
        val px = sx + side * r * 0.98f + side * pincerSway
        val py = y - r * 0.24f - side * pincerSway * 0.5f
        drawCircle(base.mobTint(0.15f), radius = r * 0.34f, center = Offset(px, py))
        drawCircle(MobInk, radius = r * 0.34f, center = Offset(px, py), style = Stroke(2.2f))
        drawLine(MobInk, Offset(px, py), Offset(px + side * r * 0.24f, py - r * 0.26f - snap), 3.2f, StrokeCap.Round)
    }
    drawOval(Brush.radialGradient(listOf(light, base, dark), Offset(sx - r * 0.2f, y - r * 0.3f), r * 1.15f), Offset(sx - r * 0.96f, y - r * 0.70f), Size(r * 1.92f, r * 1.38f))
    drawOval(MobInk, Offset(sx - r * 0.96f, y - r * 0.70f), Size(r * 1.92f, r * 1.38f), style = Stroke(2.6f))
    drawCircle(Color(0xFF15803D), radius = r * 0.26f, center = Offset(sx - r * 0.25f, y - r * 0.52f))
    drawCircle(Color(0xFF86EFAC), radius = r * 0.14f, center = Offset(sx + r * 0.22f, y - r * 0.58f))
    drawLine(MobInk, Offset(sx - r * 0.28f, y - r * 0.26f), Offset(sx - r * 0.36f, y - r * 0.68f), 3f)
    drawLine(MobInk, Offset(sx + r * 0.28f, y - r * 0.26f), Offset(sx + r * 0.36f, y - r * 0.68f), 3f)
    drawTrackingEyes(e, sx, y - r * 0.72f, r * 0.95f, Color(0xFFFDE047), angry = false, eyeSep = 0.38f)
}

private fun DrawScope.drawEmberMite(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    for (side in listOf(-1f, 1f)) {
        for (j in -1..1) {
            val tripodGroup = if ((j + if (side > 0) 1 else 0) % 2 == 0) 0f else PI.toFloat()
            val p = e.walkPhase * 1.5f + tripodGroup
            val swing = sin(p) * r * 0.20f * move + sin(worldTime * 14f + j) * r * 0.05f * (1f - move)
            val lift = (-cos(p)).coerceAtLeast(0f) * r * 0.14f * move
            val ly = y + j * r * 0.24f
            val knee = Offset(sx + side * r * 0.96f + swing * 0.5f, ly - r * 0.16f - lift * 0.6f)
            val foot = Offset(sx + side * r * 1.24f + swing, ly + r * 0.24f - lift)
            drawLine(MobInk, Offset(sx + side * r * 0.54f, ly), knee, 4.4f, StrokeCap.Round)
            drawLine(Color(0xFFEA580C), Offset(sx + side * r * 0.54f, ly), knee, 2.6f, StrokeCap.Round)
            drawLine(MobInk, knee, foot, 3.6f, StrokeCap.Round)
        }
    }
    val flame = abs(sin(worldTime * 11f + e.id)) * r * 0.14f + move * r * 0.08f
    drawCircle(Color(0xFFFF6B35), radius = r * 0.44f + flame, center = Offset(sx, y - r * 0.66f))
    drawCircle(Color(0xFFFDE047), radius = r * 0.22f, center = Offset(sx, y - r * 0.66f))
    drawOval(Brush.radialGradient(listOf(light, base, dark), Offset(sx - r * 0.2f, y), r), Offset(sx - r * 0.82f, y - r * 0.52f), Size(r * 1.64f, r * 1.18f))
    drawOval(MobInk, Offset(sx - r * 0.82f, y - r * 0.52f), Size(r * 1.64f, r * 1.18f), style = Stroke(2.4f))
    drawLine(Color(0xFFFDE047), Offset(sx - r * 0.46f, y - r * 0.18f), Offset(sx - r * 0.22f, y - r * 0.04f), 3f, StrokeCap.Round)
    drawLine(Color(0xFFFDE047), Offset(sx + r * 0.46f, y - r * 0.18f), Offset(sx + r * 0.22f, y - r * 0.04f), 3f, StrokeCap.Round)
    drawLine(Color(0xFFE2E8F0), Offset(sx - r * 0.26f, y + r * 0.56f), Offset(sx - r * 0.10f, y + r * 0.86f), 3.4f, StrokeCap.Round)
    drawLine(Color(0xFFE2E8F0), Offset(sx + r * 0.26f, y + r * 0.56f), Offset(sx + r * 0.10f, y + r * 0.86f), 3.4f, StrokeCap.Round)
    drawTrackingEyes(e, sx, y + r * 0.06f, r * 0.85f, Color(0xFFFDE047), angry = true)
}

private fun DrawScope.drawSparkBug(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val buzzFreq = 30f + move * 28f
    val buzz = sin(worldTime * buzzFreq + e.id) * r * (0.20f + move * 0.16f)
    val flightTilt = sin(e.facing) * 14f * move
    withTransform({ rotate(flightTilt, Offset(sx, y)) }) {
        for (side in listOf(-1f, 1f)) {
            drawOval(Color(0xFFBAE6FD).copy(alpha = 0.65f), Offset(sx + side * r * 0.24f - r * 0.42f, y - r * 0.86f + buzz * 0.5f), Size(r * 0.84f, r * 0.52f))
            drawOval(MobInk, Offset(sx + side * r * 0.24f - r * 0.42f, y - r * 0.86f + buzz * 0.5f), Size(r * 0.84f, r * 0.52f), style = Stroke(1.6f))
        }
        val tipL = Offset(sx - r * 0.46f, y - r * 1.04f)
        val tipR = Offset(sx + r * 0.46f, y - r * 1.04f)
        drawLine(MobInk, Offset(sx - r * 0.18f, y - r * 0.44f), tipL, 2.8f, StrokeCap.Round)
        drawLine(MobInk, Offset(sx + r * 0.18f, y - r * 0.44f), tipR, 2.8f, StrokeCap.Round)
        drawCircle(Color(0xFFFEF08A), radius = r * 0.14f, center = tipL)
        drawCircle(Color(0xFFFEF08A), radius = r * 0.14f, center = tipR)
        drawLine(Color(0xFF7DD3FC), tipL, Offset(sx, y - r * 1.12f + sin(worldTime * 22f) * r * 0.08f), 2.2f)
        drawLine(Color(0xFF7DD3FC), Offset(sx, y - r * 1.12f + sin(worldTime * 22f) * r * 0.08f), tipR, 2.2f)
        drawOval(dark, Offset(sx - r * 0.66f, y - r * 0.54f), Size(r * 1.32f, r * 0.78f))
        drawOval(Brush.radialGradient(listOf(light, base, dark), Offset(sx, y), r), Offset(sx - r * 0.74f, y - r * 0.36f), Size(r * 1.48f, r * 0.96f))
        drawOval(MobInk, Offset(sx - r * 0.74f, y - r * 0.36f), Size(r * 1.48f, r * 0.96f), style = Stroke(2.4f))
        drawTrackingEyes(e, sx, y + r * 0.08f, r * 0.86f, Color(0xFF2CE8F5), angry = true, glowPupil = true)
    }
}

private fun DrawScope.drawCrystalSpider(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    for (side in listOf(-1f, 1f)) {
        for (j in 0..3) {
            val group = if ((j + if (side > 0) 1 else 0) % 2 == 0) 0f else PI.toFloat()
            val p = e.walkPhase * 1.6f + group
            val reach = sin(p) * r * 0.24f * move + sin(worldTime * 12f + j) * r * 0.04f * (1f - move)
            val lift = (-cos(p)).coerceAtLeast(0f) * r * 0.20f * move
            val ly = y - r * 0.28f + j * r * 0.22f
            val knee = Offset(sx + side * r * 1.06f + reach * 0.5f, ly - r * 0.22f - lift * 0.65f)
            val foot = Offset(sx + side * r * 1.42f + reach, ly + r * 0.28f - lift)
            drawLine(MobInk, Offset(sx + side * r * 0.52f, ly), knee, 4.4f, StrokeCap.Round)
            drawLine(Color(0xFF67E8F9), Offset(sx + side * r * 0.52f, ly), knee, 2.2f, StrokeCap.Round)
            drawLine(MobInk, knee, foot, 3.8f, StrokeCap.Round)
            drawLine(Color(0xFF22D3EE), knee, foot, 1.8f, StrokeCap.Round)
        }
    }
    val shard = Path().apply {
        moveTo(sx - r * 0.54f, y - r * 0.28f)
        lineTo(sx - r * 0.36f, y - r * 0.98f)
        lineTo(sx, y - r * 1.24f)
        lineTo(sx + r * 0.36f, y - r * 0.98f)
        lineTo(sx + r * 0.54f, y - r * 0.28f)
        close()
    }
    drawPath(shard, Brush.verticalGradient(listOf(Color.White, Color(0xFFA5F3FC), Color(0xFF06B6D4)), y - r * 1.24f, y))
    drawPath(shard, MobInk, style = Stroke(2.2f, join = StrokeJoin.Round))
    drawOval(Brush.radialGradient(listOf(light, base, dark), Offset(sx, y + r * 0.12f), r * 0.9f), Offset(sx - r * 0.72f, y - r * 0.34f), Size(r * 1.44f, r * 0.94f))
    drawOval(MobInk, Offset(sx - r * 0.72f, y - r * 0.34f), Size(r * 1.44f, r * 0.94f), style = Stroke(2.4f))
    drawTrackingEyes(e, sx, y + r * 0.10f, r * 0.84f, Color(0xFFFF4D6D), angry = true, glowPupil = true)
    drawCircle(Color(0xFFFF4D6D), radius = r * 0.08f, center = Offset(sx - r * 0.42f, y + r * 0.24f))
    drawCircle(Color(0xFFFF4D6D), radius = r * 0.08f, center = Offset(sx + r * 0.42f, y + r * 0.24f))
}

private fun DrawScope.drawFrostImp(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    facingSign: Float,
    worldTime: Float,
) {
    val flap = sin(worldTime * 17f + e.id) * r * 0.36f
    // Jagged ice-crystal wings
    for (side in listOf(-1f, 1f)) {
        val wing = Path().apply {
            moveTo(sx + side * r * 0.34f, y - r * 0.12f)
            lineTo(sx + side * r * 1.48f, y - r * 0.76f + flap)
            lineTo(sx + side * r * 1.16f, y + r * 0.08f + flap * 0.4f)
            lineTo(sx + side * r * 0.88f, y + r * 0.32f)
            lineTo(sx + side * r * 0.46f, y + r * 0.20f)
            close()
        }
        drawPath(wing, Color(0xFFBAE6FD).copy(alpha = 0.88f))
        drawPath(wing, MobInk, style = Stroke(2f, join = StrokeJoin.Round))
    }
    drawArticulatedBipedLegs(e, sx, y, r, dark, Color(0xFF0284C7), hipSpread = 0.26f, legLen = 0.68f)
    // Curled icy horns
    for (side in listOf(-1f, 1f)) {
        val h = Path().apply { moveTo(sx + side * r * 0.36f, y - r * 0.44f); lineTo(sx + side * r * 0.78f, y - r * 1.12f); lineTo(sx + side * r * 0.14f, y - r * 0.64f); close() }
        drawPath(h, Color(0xFFE0F2FE)); drawPath(h, MobInk, style = Stroke(2f))
    }
    drawOval(Brush.radialGradient(listOf(light, base, dark), Offset(sx - r * 0.2f, y - r * 0.2f), r), Offset(sx - r * 0.68f, y - r * 0.68f), Size(r * 1.36f, r * 1.24f))
    drawOval(MobInk, Offset(sx - r * 0.68f, y - r * 0.68f), Size(r * 1.36f, r * 1.24f), style = Stroke(2.4f))
    // Mini icicle spear held in front
    val spearTip = Offset(sx + facingSign * r * 0.96f, y - r * 0.56f - sin(e.attackAnim * PI.toFloat()) * r * 0.2f)
    drawLine(Color(0xFF7DD3FC), Offset(sx + facingSign * r * 0.54f, y + r * 0.32f), spearTip, 3.6f, StrokeCap.Round)
    drawTrackingEyes(e, sx, y - r * 0.16f, r * 0.88f, Color(0xFFE0F2FE), angry = true, glowPupil = true)
}

private fun DrawScope.drawVioletImp(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    facingSign: Float,
    worldTime: Float,
) {
    val flap = sin(worldTime * 18f + e.id) * r * 0.40f
    // Barbed spade demon tail
    val whip = sin(worldTime * 10f + e.id) * r * 0.18f
    drawLine(MobInk, Offset(sx - facingSign * r * 0.30f, y + r * 0.28f), Offset(sx - facingSign * r * 1.05f, y + r * 0.42f + whip), 3.4f, StrokeCap.Round)
    drawCircle(Color(0xFFC084FC), radius = r * 0.14f, center = Offset(sx - facingSign * r * 1.05f, y + r * 0.42f + whip))
    for (side in listOf(-1f, 1f)) {
        val wing = Path().apply {
            moveTo(sx + side * r * 0.32f, y - r * 0.08f)
            lineTo(sx + side * r * 1.56f, y - r * 0.62f + flap)
            lineTo(sx + side * r * 1.24f, y + r * 0.22f + flap * 0.4f)
            lineTo(sx + side * r * 0.54f, y + r * 0.28f)
            close()
        }
        drawPath(wing, Color(0xFF581C87))
        drawPath(wing, MobInk, style = Stroke(2f, join = StrokeJoin.Round))
    }
    drawArticulatedBipedLegs(e, sx, y, r, dark, Color(0xFF3B0764), hipSpread = 0.26f, legLen = 0.66f)
    for (side in listOf(-1f, 1f)) {
        val h = Path().apply { moveTo(sx + side * r * 0.38f, y - r * 0.44f); quadraticTo(sx + side * r * 0.86f, y - r * 0.96f, sx + side * r * 0.52f, y - r * 1.18f); lineTo(sx + side * r * 0.12f, y - r * 0.64f); close() }
        drawPath(h, Color(0xFFFDE047)); drawPath(h, MobInk, style = Stroke(2f))
    }
    drawOval(Brush.radialGradient(listOf(light, base, dark), Offset(sx, y - r * 0.2f), r), Offset(sx - r * 0.68f, y - r * 0.66f), Size(r * 1.36f, r * 1.22f))
    drawOval(MobInk, Offset(sx - r * 0.68f, y - r * 0.66f), Size(r * 1.36f, r * 1.22f), style = Stroke(2.4f))
    drawTrackingEyes(e, sx, y - r * 0.16f, r * 0.88f, Color(0xFFFDE047), angry = true, glowPupil = true)
}

private fun DrawScope.drawShadowBat(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val flapFreq = 16f + move * 24f
    val flapAmp = r * (0.38f + move * 0.28f)
    val flap = sin(worldTime * flapFreq + e.id) * flapAmp
    val flightTilt = sin(e.facing) * 16f * move
    val bob = sin(worldTime * 8f + e.id) * r * 0.10f
    val cy = y + bob

    withTransform({ rotate(flightTilt, Offset(sx, cy)) }) {
        for (side in listOf(-1f, 1f)) {
            val wing = Path().apply {
                moveTo(sx + side * r * 0.28f, cy - r * 0.10f)
                lineTo(sx + side * r * 1.76f, cy - r * 0.72f + flap)
                lineTo(sx + side * r * 1.40f, cy + r * 0.24f + flap * 0.45f)
                lineTo(sx + side * r * 0.94f, cy + r * 0.08f + flap * 0.2f)
                lineTo(sx + side * r * 0.52f, cy + r * 0.34f)
                close()
            }
            drawPath(wing, dark.mobShade(0.75f))
            drawPath(wing, MobInk, style = Stroke(2f, join = StrokeJoin.Round))
        }
        for (side in listOf(-1f, 1f)) {
            val ear = Path().apply { moveTo(sx + side * r * 0.46f, cy - r * 0.28f); lineTo(sx + side * r * 0.76f, cy - r * 1.04f); lineTo(sx + side * r * 0.14f, cy - r * 0.58f); close() }
            drawPath(ear, base); drawPath(ear, MobInk, style = Stroke(2f))
        }
        drawOval(Brush.radialGradient(listOf(light, base, dark), Offset(sx, cy - r * 0.2f), r), Offset(sx - r * 0.64f, cy - r * 0.60f), Size(r * 1.28f, r * 1.14f))
        drawOval(MobInk, Offset(sx - r * 0.64f, cy - r * 0.60f), Size(r * 1.28f, r * 1.14f), style = Stroke(2.4f))
        drawCircle(Color.White, radius = r * 0.075f, center = Offset(sx - r * 0.18f, cy + r * 0.22f))
        drawCircle(Color.White, radius = r * 0.075f, center = Offset(sx + r * 0.18f, cy + r * 0.22f))
        drawTrackingEyes(e, sx, cy - r * 0.14f, r * 0.85f, Color(0xFFFF4D6D), angry = true, glowPupil = true)
    }
}

private fun DrawScope.drawBloodBat(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val flapFreq = 17f + move * 24f
    val flapAmp = r * (0.40f + move * 0.28f)
    val flap = sin(worldTime * flapFreq + e.id) * flapAmp
    val flightTilt = sin(e.facing) * 16f * move
    val bob = sin(worldTime * 8f + e.id) * r * 0.10f
    val cy = y + bob

    withTransform({ rotate(flightTilt, Offset(sx, cy)) }) {
        for (side in listOf(-1f, 1f)) {
            val wing = Path().apply {
                moveTo(sx + side * r * 0.30f, cy - r * 0.12f)
                lineTo(sx + side * r * 1.82f, cy - r * 0.78f + flap)
                lineTo(sx + side * r * 1.46f, cy + r * 0.28f + flap * 0.45f)
                lineTo(sx + side * r * 0.98f, cy + r * 0.12f)
                lineTo(sx + side * r * 0.54f, cy + r * 0.36f)
                close()
            }
            drawPath(wing, Color(0xFF7F1D1D))
            drawPath(wing, MobInk, style = Stroke(2f, join = StrokeJoin.Round))
        }
        for (side in listOf(-1f, 1f)) {
            val ear = Path().apply { moveTo(sx + side * r * 0.44f, cy - r * 0.30f); lineTo(sx + side * r * 0.82f, cy - r * 1.08f); lineTo(sx + side * r * 0.14f, cy - r * 0.62f); close() }
            drawPath(ear, Color(0xFF991B1B)); drawPath(ear, MobInk, style = Stroke(2f))
        }
        drawOval(Brush.radialGradient(listOf(light, base, dark), Offset(sx, cy - r * 0.2f), r), Offset(sx - r * 0.68f, cy - r * 0.64f), Size(r * 1.36f, r * 1.20f))
        drawOval(MobInk, Offset(sx - r * 0.68f, cy - r * 0.64f), Size(r * 1.36f, r * 1.20f), style = Stroke(2.4f))
        drawCircle(Color(0xFFFF4D6D), radius = r * 0.20f, center = Offset(sx, cy + r * 0.14f))
        drawCircle(Color.White, radius = r * 0.08f, center = Offset(sx - r * 0.20f, cy + r * 0.24f))
        drawCircle(Color.White, radius = r * 0.08f, center = Offset(sx + r * 0.20f, cy + r * 0.24f))
        drawTrackingEyes(e, sx, cy - r * 0.16f, r * 0.88f, Color(0xFFFDE047), angry = true, glowPupil = true)
    }
}

private fun DrawScope.drawSapperBomber(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val flashDanger = sin(worldTime * 16f) > 0f && e.flash <= 0f
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val runBounce = sin(e.walkPhase * 2f) * r * 0.06f * move
    val cy = y + runBounce
    drawArticulatedBipedLegs(e, sx, cy, r, Color(0xFF475569), Color(0xFF1E293B), hipSpread = 0.36f, legLen = 0.72f, strideScale = 1.25f)
    val kegColor = if (flashDanger) Color(0xFFEF4444) else base
    drawRoundRect(Brush.horizontalGradient(listOf(kegColor.mobShade(0.75f), kegColor, kegColor.mobTint(0.3f)), sx - r, sx + r), Offset(sx - r * 0.88f, cy - r * 0.76f), Size(r * 1.76f, r * 1.36f), CornerRadius(r * 0.36f))
    drawRect(Color(0xFF1E293B), Offset(sx - r * 0.88f, cy - r * 0.44f), Size(r * 1.76f, r * 0.16f))
    drawRect(Color(0xFF1E293B), Offset(sx - r * 0.88f, cy + r * 0.22f), Size(r * 1.76f, r * 0.16f))
    drawRoundRect(MobInk, Offset(sx - r * 0.88f, cy - r * 0.76f), Size(r * 1.76f, r * 1.36f), CornerRadius(r * 0.36f), style = Stroke(2.6f))
    drawLine(Color(0xFF78350F), Offset(sx, cy - r * 0.76f), Offset(sx + r * 0.28f, cy - r * 1.12f), 4f, StrokeCap.Round)
    val sparkR = r * (0.24f + sin(worldTime * 25f) * 0.06f)
    drawCircle(Color(0xFFF97316), radius = sparkR, center = Offset(sx + r * 0.30f, cy - r * 1.16f))
    drawCircle(Color(0xFFFDE047), radius = sparkR * 0.55f, center = Offset(sx + r * 0.30f, cy - r * 1.16f))
    drawTrackingEyes(e, sx, cy - r * 0.10f, r * 0.88f, Color(0xFFFDE047), angry = true, glowPupil = true)
}

private fun DrawScope.drawSandWyrm(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    facingSign: Float,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    for (seg in 4 downTo 1) {
        val segPhase = e.walkPhase * 1.3f - seg * 0.85f
        val wiggle = sin(segPhase) * r * 0.32f * move + sin(worldTime * 9f + seg) * r * 0.12f * (1f - move)
        val segR = r * (0.88f - seg * 0.12f)
        val cx = sx - facingSign * seg * r * 0.44f + wiggle
        val cy = y - seg * r * 0.11f + cos(segPhase) * r * 0.08f * move
        drawCircle(dark.mobShade(1f - seg * 0.08f), radius = segR, center = Offset(cx, cy))
        drawCircle(MobInk, radius = segR, center = Offset(cx, cy), style = Stroke(2.2f))
    }
    val headBob = sin(e.walkPhase * 2f) * r * 0.06f * move
    val hy = y + headBob
    drawCircle(Brush.radialGradient(listOf(light, base, dark), Offset(sx - r * 0.2f, hy - r * 0.2f), r), radius = r * 0.96f, center = Offset(sx, hy))
    drawCircle(MobInk, radius = r * 0.96f, center = Offset(sx, hy), style = Stroke(2.6f))
    drawCircle(Color(0xFF450A0A), radius = r * 0.46f, center = Offset(sx, hy + r * 0.18f))
    for (t in 0 until 6) {
        val a = t * (PI.toFloat() / 3f) + worldTime * 2.5f
        drawCircle(Color.White, radius = r * 0.095f, center = Offset(sx + cos(a) * r * 0.40f, hy + r * 0.18f + sin(a) * r * 0.40f))
    }
    drawTrackingEyes(e, sx, hy - r * 0.34f, r * 0.9f, Color(0xFFFF4D6D), angry = true, glowPupil = true)
}

private fun DrawScope.drawMagmaHound(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    facingSign: Float,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val wag = sin(e.walkPhase * 1.5f) * r * 0.30f * move + sin(worldTime * 15f + e.id) * r * 0.16f * (1f - move)
    val strideBob = sin(e.walkPhase * 2f) * r * 0.05f * move
    val cy = y + strideBob
    val flameTail = Path().apply {
        moveTo(sx - facingSign * r * 0.56f, cy)
        quadraticTo(sx - facingSign * r * 1.32f, cy - r * 0.48f + wag, sx - facingSign * r * 1.12f, cy + r * 0.18f + wag)
        close()
    }
    drawPath(flameTail, Color(0xFFFF6B35)); drawPath(flameTail, MobInk, style = Stroke(2f))
    drawQuadrupedLegs(e, sx, cy, r, base, dark.mobShade(0.76f), bodyWidth = 0.72f, legHeight = 0.62f)
    for (side in listOf(-1f, 1f)) {
        val ear = Path().apply { moveTo(sx + side * r * 0.54f, cy - r * 0.38f); lineTo(sx + side * r * 0.66f, cy - r * 1.12f); lineTo(sx + side * r * 0.16f, cy - r * 0.64f); close() }
        drawPath(ear, Color(0xFFFF6B35)); drawPath(ear, MobInk, style = Stroke(2f))
    }
    drawOval(Brush.radialGradient(listOf(Color(0xFFFDE047), base, dark), Offset(sx, cy - r * 0.2f), r * 1.1f), Offset(sx - r * 0.86f, cy - r * 0.70f), Size(r * 1.72f, r * 1.32f))
    drawOval(MobInk, Offset(sx - r * 0.86f, cy - r * 0.70f), Size(r * 1.72f, r * 1.32f), style = Stroke(2.5f))
    drawOval(Color(0xFF1E293B), Offset(sx - r * 0.36f, cy + r * 0.04f), Size(r * 0.72f, r * 0.42f))
    drawCircle(Color(0xFFFF6B35), radius = r * 0.12f, center = Offset(sx, cy + r * 0.16f))
    drawTrackingEyes(e, sx, cy - r * 0.22f, r * 0.9f, Color(0xFFFDE047), angry = true, glowPupil = true)
}

private fun DrawScope.drawDireWolf(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    facingSign: Float,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val wag = sin(e.walkPhase * 1.5f) * r * 0.30f * move + sin(worldTime * 14f + e.id) * r * 0.16f * (1f - move)
    val strideBob = sin(e.walkPhase * 2f) * r * 0.05f * move
    val cy = y + strideBob
    val tail = Path().apply {
        moveTo(sx - facingSign * r * 0.56f, cy + r * 0.04f)
        quadraticTo(sx - facingSign * r * 1.28f, cy - r * 0.38f + wag, sx - facingSign * r * 1.12f, cy + r * 0.22f + wag)
        close()
    }
    drawPath(tail, light); drawPath(tail, MobInk, style = Stroke(2f))
    drawQuadrupedLegs(e, sx, cy, r, base, dark.mobShade(0.75f), bodyWidth = 0.74f, legHeight = 0.64f)
    for (side in listOf(-1f, 1f)) {
        val ear = Path().apply { moveTo(sx + side * r * 0.54f, cy - r * 0.36f); lineTo(sx + side * r * 0.64f, cy - r * 1.10f); lineTo(sx + side * r * 0.16f, cy - r * 0.62f); close() }
        drawPath(ear, dark); drawPath(ear, MobInk, style = Stroke(2f))
    }
    drawOval(Brush.radialGradient(listOf(light, base, dark), Offset(sx, cy - r * 0.2f), r * 1.1f), Offset(sx - r * 0.88f, cy - r * 0.72f), Size(r * 1.76f, r * 1.36f))
    drawOval(MobInk, Offset(sx - r * 0.88f, cy - r * 0.72f), Size(r * 1.76f, r * 1.36f), style = Stroke(2.5f))
    drawOval(Color(0xFFE2E8F0), Offset(sx - r * 0.38f, cy + r * 0.04f), Size(r * 0.76f, r * 0.44f))
    drawCircle(MobInk, radius = r * 0.12f, center = Offset(sx, cy + r * 0.16f))
    drawTrackingEyes(e, sx, cy - r * 0.22f, r * 0.9f, Color(0xFFEF4444), angry = true, glowPupil = true)
}

private fun DrawScope.drawShadowPhantom(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    facingSign: Float,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val floatY = sin(worldTime * 5f + e.id) * r * 0.14f
    val wave = (sin(worldTime * 9f + e.id) * 0.18f + sin(e.walkPhase * 1.4f) * 0.14f * move) * r
    val trailX = -sin(e.facing) * r * 0.30f * move
    val trailY = -cos(e.facing) * r * 0.16f * move
    val wy = y + floatY
    val atk = sin(e.attackAnim.coerceIn(0f, 1f) * PI.toFloat())
    val phantomBank = sin(e.facing) * 14f * move

    withTransform({ rotate(phantomBank, Offset(sx, wy)) }) {
        val cloak = Path().apply {
            moveTo(sx - r * 0.96f, wy + r * 0.08f)
            cubicTo(sx - r * 1.02f, wy - r * 1.18f, sx + r * 1.02f, wy - r * 1.18f, sx + r * 0.96f, wy + r * 0.08f)
            lineTo(sx + r * 0.78f + trailX, wy + r * 0.98f + wave + trailY)
            lineTo(sx + r * 0.28f + trailX * 0.6f, wy + r * 0.62f - wave + trailY * 0.6f)
            lineTo(sx + trailX, wy + r * 1.04f + wave + trailY)
            lineTo(sx - r * 0.28f + trailX * 0.6f, wy + r * 0.62f - wave + trailY * 0.6f)
            lineTo(sx - r * 0.78f + trailX, wy + r * 0.98f + wave + trailY)
            close()
        }
        drawPath(cloak, dark.copy(alpha = 0.90f)); drawPath(cloak, MobInk, style = Stroke(2.4f))
        val scX = sx + facingSign * r * (0.86f + atk * 0.24f)
        val scY = wy - r * 0.10f + atk * r * 0.42f
        drawLine(Color(0xFF94A3B8), Offset(sx + facingSign * r * 0.48f, wy + r * 0.44f), Offset(scX, scY - r * 0.76f), 4f, StrokeCap.Round)
        val scytheBlade = Path().apply { moveTo(scX, scY - r * 0.76f); quadraticTo(scX - facingSign * r * 0.66f, scY - r * 0.88f, scX - facingSign * r * 0.56f, scY - r * 0.36f); quadraticTo(scX - facingSign * r * 0.24f, scY - r * 0.64f, scX, scY - r * 0.62f); close() }
        drawPath(scytheBlade, Color(0xFF38BDF8)); drawPath(scytheBlade, MobInk, style = Stroke(2f))
        drawCircle(base.copy(alpha = 0.92f), radius = r * 0.52f, center = Offset(sx, wy - r * 0.28f))
        drawTrackingEyes(e, sx, wy - r * 0.28f, r * 0.85f, Color(0xFF7DD3FC), angry = true, glowPupil = true)
    }
}

private fun DrawScope.drawGhostWisp(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val floatY = sin(worldTime * 6f + e.id) * r * 0.16f
    val wy = y + floatY
    val trailX = -sin(e.facing) * r * 0.36f * move
    val trailY = -cos(e.facing) * r * 0.18f * move
    val bank = sin(e.facing) * 15f * move

    withTransform({ rotate(bank, Offset(sx, wy)) }) {
        for (k in 0..2) {
            val a = worldTime * 4.2f + k * (2f * PI.toFloat() / 3f) + e.id
            drawCircle(light.copy(alpha = 0.72f), radius = r * 0.16f, center = Offset(sx + cos(a) * r * 0.95f + trailX * 0.5f, wy + sin(a) * r * 0.42f + trailY * 0.5f))
        }
        val tail = Path().apply {
            moveTo(sx - r * 0.68f, wy)
            quadraticTo(sx, wy - r * 1.15f, sx + r * 0.68f, wy)
            quadraticTo(sx + r * 0.22f, wy + r * 0.75f, sx + trailX + sin(worldTime * 8f) * r * 0.22f, wy + r * 1.08f + trailY)
            quadraticTo(sx - r * 0.22f, wy + r * 0.75f, sx - r * 0.68f, wy)
            close()
        }
        drawPath(tail, Brush.verticalGradient(listOf(Color.White, light, base), wy - r, wy + r))
        drawPath(tail, MobInk, style = Stroke(2.2f))
        drawTrackingEyes(e, sx, wy - r * 0.18f, r * 0.82f, Color(0xFF0F172A), angry = true)
    }
}

private fun DrawScope.drawNeonWisp(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val cy = y + sin(worldTime * 6.5f + e.id) * r * 0.14f
    val spinRate = 115f + move * 120f
    val tilt = sin(e.facing) * 16f * move
    withTransform({ rotate(tilt, Offset(sx, cy)) }) {
        withTransform({ rotate(worldTime * spinRate, Offset(sx, cy)) }) {
            drawRoundRect(light.copy(alpha = 0.82f), Offset(sx - r * 0.84f, cy - r * 0.84f), Size(r * 1.68f, r * 1.68f), CornerRadius(r * 0.24f), style = Stroke(2.6f))
        }
        withTransform({ rotate(-worldTime * (spinRate * 0.75f), Offset(sx, cy)) }) {
            drawRoundRect(Color(0xFF2CE8F5).copy(alpha = 0.68f), Offset(sx - r * 0.68f, cy - r * 0.68f), Size(r * 1.36f, r * 1.36f), CornerRadius(r * 0.16f), style = Stroke(2.2f))
        }
        drawCircle(Brush.radialGradient(listOf(Color.White, light, base, dark), Offset(sx - r * 0.2f, cy - r * 0.2f), r), radius = r * 0.58f, center = Offset(sx, cy))
        drawCircle(MobInk, radius = r * 0.58f, center = Offset(sx, cy), style = Stroke(2.4f))
        drawTrackingEyes(e, sx, cy - r * 0.04f, r * 0.72f, MobEyeDark, angry = true)
    }
}

private fun DrawScope.drawPlasmaOrb(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val cy = y + sin(worldTime * 5.8f + e.id) * r * 0.12f
    val spinRate = 95f + move * 110f
    val tilt = sin(e.facing) * 15f * move
    withTransform({ rotate(tilt, Offset(sx, cy)) }) {
        withTransform({ rotate(worldTime * spinRate, Offset(sx, cy)) }) {
            drawOval(Color(0xFF38BDF8).copy(alpha = 0.85f), Offset(sx - r * 1.05f, cy - r * 0.42f), Size(r * 2.10f, r * 0.84f), style = Stroke(2.6f))
        }
        withTransform({ rotate(-worldTime * spinRate, Offset(sx, cy)) }) {
            drawOval(Color(0xFFF472B6).copy(alpha = 0.85f), Offset(sx - r * 1.05f, cy - r * 0.42f), Size(r * 2.10f, r * 0.84f), style = Stroke(2.6f))
        }
        drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFBAE6FD), base, dark), Offset(sx - r * 0.2f, cy - r * 0.2f), r), radius = r * 0.66f, center = Offset(sx, cy))
        drawCircle(MobInk, radius = r * 0.66f, center = Offset(sx, cy), style = Stroke(2.4f))
        val lookX = sin(e.facing) * r * 0.16f
        val lookY = cos(e.facing) * r * 0.08f
        drawCircle(Color(0xFF0F172A), radius = r * 0.28f, center = Offset(sx + lookX, cy + lookY))
        drawCircle(Color(0xFFFDE047), radius = r * 0.15f, center = Offset(sx + lookX, cy + lookY))
    }
}

private fun DrawScope.drawStormCaller(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    facingSign: Float,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val atk = sin(e.attackAnim.coerceIn(0f, 1f) * PI.toFloat())
    val windup = e.windupAnim.coerceIn(0f, 1f)
    val floatY = sin(worldTime * 5f + e.id) * r * 0.12f - atk * r * 0.18f
    val cy = y + floatY
    val bank = sin(e.facing) * 12f * move
    withTransform({ rotate(bank, Offset(sx, cy)) }) {
        val robe = Path().apply { moveTo(sx, cy - r * 1.15f); lineTo(sx + r * 0.86f, cy + r * 0.78f); lineTo(sx - r * 0.86f, cy + r * 0.78f); close() }
        drawPath(robe, Brush.verticalGradient(listOf(light, base, dark), cy - r, cy + r))
        drawPath(robe, MobInk, style = Stroke(2.6f, join = StrokeJoin.Round))
        drawOval(dark.mobShade(0.75f), Offset(sx - r * 0.88f, cy - r * 0.62f), Size(r * 1.76f, r * 0.34f))
        drawOval(MobInk, Offset(sx - r * 0.88f, cy - r * 0.62f), Size(r * 1.76f, r * 0.34f), style = Stroke(2f))
        val staffLift = (windup * 0.24f + atk * 0.32f) * r
        val sh = Offset(sx + facingSign * r * 0.56f, cy + r * 0.04f)
        val el = Offset(sh.x + facingSign * r * 0.22f, sh.y + r * 0.10f - staffLift * 0.4f)
        val hd = Offset(el.x + facingSign * r * 0.16f, el.y - r * 0.12f - staffLift)
        drawArticulatedArm(sh, el, hd, base, dark, Color(0xFFBAE6FD), r * 0.16f, r * 0.12f)
        drawLine(Color(0xFFE2E8F0), Offset(hd.x, hd.y + r * 0.54f), Offset(hd.x, hd.y - r * 0.76f), 4f, StrokeCap.Round)
        drawCircle(Color(0xFF7DD3FC), radius = r * (0.24f + windup * 0.16f + atk * 0.16f), center = Offset(hd.x, hd.y - r * 0.82f))
        drawTrackingEyes(e, sx, cy - r * 0.18f, r * 0.8f, Color(0xFF7DD3FC), angry = true, glowPupil = true)
    }
}

private fun DrawScope.drawThunderDrone(
    e: Enemy,
    sx: Float,
    y: Float,
    r: Float,
    base: Color,
    dark: Color,
    light: Color,
    worldTime: Float,
) {
    val move = e.moveRatio.coerceIn(0f, 1.3f)
    val hover = sin(worldTime * 8f + e.id) * r * 0.12f
    val cy = y + hover
    val bank = sin(e.facing) * 18f * move

    withTransform({ rotate(bank, Offset(sx, cy)) }) {
        val bladeW = cos(worldTime * (28f + move * 35f)) * r * 1.25f
        drawLine(Color(0xFFCBD5E1), Offset(sx - bladeW, cy - r * 0.92f), Offset(sx + bladeW, cy - r * 0.92f), 4f, StrokeCap.Round)
        drawLine(MobInk, Offset(sx, cy - r * 0.62f), Offset(sx, cy - r * 0.92f), 4f)
        val podCol = if (e.windupAnim > 0.2f || e.attackAnim > 0.2f) Color(0xFFFDE047) else Color(0xFF334155)
        drawRoundRect(podCol, Offset(sx - r * 1.12f, cy - r * 0.16f), Size(r * 0.34f, r * 0.54f), CornerRadius(6f))
        drawRoundRect(podCol, Offset(sx + r * 0.78f, cy - r * 0.16f), Size(r * 0.34f, r * 0.54f), CornerRadius(6f))

        // Ion thruster exhaust flares when cruising
        if (move > 0.12f) {
            val flH = r * (0.20f + abs(sin(worldTime * 24f)) * 0.16f * move)
            drawLine(Color(0xFF38BDF8), Offset(sx - r * 0.95f, cy + r * 0.38f), Offset(sx - r * 0.95f, cy + r * 0.38f + flH), 3.2f, StrokeCap.Round)
            drawLine(Color(0xFF38BDF8), Offset(sx + r * 0.95f, cy + r * 0.38f), Offset(sx + r * 0.95f, cy + r * 0.38f + flH), 3.2f, StrokeCap.Round)
        }

        drawRoundRect(Brush.verticalGradient(listOf(light, base, dark), cy - r * 0.7f, cy + r * 0.6f), Offset(sx - r * 0.92f, cy - r * 0.62f), Size(r * 1.84f, r * 1.18f), CornerRadius(r * 0.45f))
        drawRoundRect(MobInk, Offset(sx - r * 0.92f, cy - r * 0.62f), Size(r * 1.84f, r * 1.18f), CornerRadius(r * 0.45f), style = Stroke(2.6f))
        drawRoundRect(Color(0xFF0F172A), Offset(sx - r * 0.56f, cy - r * 0.24f), Size(r * 1.12f, r * 0.42f), CornerRadius(8f))
        drawCircle(Color(0xFFFF4D6D), radius = r * (0.18f + e.attackAnim * 0.08f), center = Offset(sx + sin(e.facing) * r * 0.26f, cy - r * 0.03f))
    }
}
