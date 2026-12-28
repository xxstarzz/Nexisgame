package com.example.ui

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
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

internal fun DrawScope.drawHexArenaFloor(
    sim: MenuBattleSim,
    unit: Float,
    ySquash: Float,
    originX: Float,
    originY: Float,
) {
    val hexR = unit * 1.15f
    val hexW = sqrt(3f) * hexR
    val hexH = 1.5f * hexR * ySquash

    val colSpan = (size.width / hexW).toInt() + 4
    val rowSpan = (size.height / hexH).toInt() + 4
    val baseCol = (sim.camX * unit / hexW).toInt()
    val baseRow = (sim.camZ * unit * ySquash / hexH).toInt()

    val strokeBase = Color(0xFF2CE8F5)
    val hexPath = Path()

    for (row in (baseRow - rowSpan / 2)..(baseRow + rowSpan / 2)) {
        val offsetX = if (row % 2 != 0) hexW * 0.5f else 0f
        for (col in (baseCol - colSpan / 2)..(baseCol + colSpan / 2)) {
            val wx = (col * hexW + offsetX) / unit
            val wz = (row * hexH) / (unit * ySquash)
            if (abs(wx) > sim.arenaHalfX + 2.5f || abs(wz) > sim.arenaHalfZ + 2.5f) continue

            val px = originX + (wx - sim.camX) * unit
            val py = originY + (wz - sim.camZ) * unit * ySquash
            if (px < -hexW || px > size.width + hexW || py < -hexR * 2f || py > size.height + hexR * 2f) continue

            val edgeDist = hypot(wx / sim.arenaHalfX, wz / sim.arenaHalfZ)
            val fade = (1.16f - edgeDist * 0.72f).coerceIn(0f, 1f)
            if (fade <= 0.05f) continue

            // Reactive energy glow on tiles near Nexi or active shockwave rings
            val heroDist = hypot(wx - sim.heroX, wz - sim.heroZ)
            var glow = (1f - heroDist / 3.4f).coerceIn(0f, 1f) * 0.28f
            for (r in sim.rings) {
                val p = (1f - r.life / r.maxLife).coerceIn(0f, 1f)
                val curR = if (r.shrinking) r.maxR * (1f - p) else r.maxR * p
                val band = abs(hypot(wx - r.x, wz - r.z) - curR)
                if (band < 1.15f) {
                    glow = maxOf(glow, (1f - band / 1.15f) * (1f - p) * 0.45f)
                }
            }

            hexPath.reset()
            for (k in 0 until 6) {
                val a = (60f * k - 30f) * PI.toFloat() / 180f
                val vx = px + cos(a) * hexR * 0.94f
                val vy = py + sin(a) * hexR * 0.94f * ySquash
                if (k == 0) hexPath.moveTo(vx, vy) else hexPath.lineTo(vx, vy)
            }
            hexPath.close()

            if ((row + col * 3) % 5 == 0 || glow > 0.06f) {
                val fillAlpha = ((if ((row + col * 3) % 5 == 0) 0.26f else 0f) + glow) * fade
                val fillCol = if (glow > 0.14f) Color(0xFF1F4E78) else Color(0xFF1B254A)
                drawPath(hexPath, fillCol.copy(alpha = fillAlpha.coerceAtMost(0.58f)))
            }
            drawPath(
                hexPath,
                strokeBase.copy(alpha = (0.12f + glow * 0.55f) * fade),
                style = Stroke(width = if (glow > 0.12f) 2.0f else 1.2f),
            )
        }
    }

    val left = originX + (-sim.arenaHalfX - sim.camX) * unit
    val right = originX + (sim.arenaHalfX - sim.camX) * unit
    val top = originY + (-sim.arenaHalfZ - sim.camZ) * unit * ySquash
    val bottom = originY + (sim.arenaHalfZ - sim.camZ) * unit * ySquash
    drawRoundRect(
        color = Color(0xFF2CE8F5).copy(alpha = 0.26f),
        topLeft = Offset(left, top),
        size = Size(right - left, bottom - top),
        cornerRadius = CornerRadius(unit * 1.4f),
        style = Stroke(width = 3.2f),
    )
}

internal fun DrawScope.drawAmbientShards(
    sim: MenuBattleSim,
    unit: Float,
    ySquash: Float,
    sx: (Float) -> Float,
    sy: (Float) -> Float,
) {
    for (sh in sim.ambientShards) {
        val driftX = sh.baseX + sin(sim.worldTime * sh.speed + sh.phase) * 0.85f
        val driftZ = sh.baseZ + cos(sim.worldTime * sh.speed * 0.8f + sh.phase) * 0.65f
        val px = sx(driftX)
        val py = sy(driftZ) - sh.height * unit * (0.85f + 0.15f * sin(sim.worldTime * 1.7f + sh.phase))
        if (px < -40f || px > size.width + 40f || py < -40f || py > size.height + 40f) continue
        val r = sh.size * unit
        val col = if (sh.isAmber) Color(0xFFFFC247) else Color(0xFF2CE8F5)
        drawCircle(col.copy(alpha = 0.14f), r * 2.2f, Offset(px, py))
        val path = Path().apply {
            moveTo(px, py - r * 1.35f)
            lineTo(px + r * 0.72f, py)
            lineTo(px, py + r * 1.35f)
            lineTo(px - r * 0.72f, py)
            close()
        }
        drawPath(path, col.copy(alpha = 0.42f))
        drawPath(path, Color.White.copy(alpha = 0.4f), style = Stroke(1f))
    }
}

internal fun DrawScope.drawGroundDecals(
    sim: MenuBattleSim,
    unit: Float,
    ySquash: Float,
    sx: (Float) -> Float,
    sy: (Float) -> Float,
) {
    for (d in sim.decals) {
        val alpha = (d.life / d.maxLife).coerceIn(0f, 1f) * 0.65f
        val cx = sx(d.x)
        val cy = sy(d.z)
        val r = d.radius * unit
        drawOval(
            brush = Brush.radialGradient(
                listOf(Color(0xFF040712).copy(alpha = alpha * 0.75f), Color(0xFF2CE8F5).copy(alpha = alpha * 0.22f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r,
            ),
            topLeft = Offset(cx - r, cy - r * ySquash),
            size = Size(r * 2f, r * 2f * ySquash),
        )
        // Starburst ground cracks glowing softly cyan/gold
        for (k in 0 until 7) {
            val a = d.angle + k * (2f * PI.toFloat() / 7f)
            val len = r * (0.58f + (k % 3) * 0.18f)
            drawLine(
                color = (if (k % 2 == 0) Color(0xFF2CE8F5) else Color(0xFFFFD166)).copy(alpha = alpha * 0.62f),
                start = Offset(cx + cos(a) * r * 0.12f, cy + sin(a) * r * 0.12f * ySquash),
                end = Offset(cx + cos(a) * len, cy + sin(a) * len * ySquash),
                strokeWidth = 2.0f * alpha + 0.8f,
                cap = StrokeCap.Round,
            )
        }
    }
}

internal fun DrawScope.drawCenterNexusPortal(
    px: Float,
    py: Float,
    u: Float,
    ySquash: Float,
    time: Float,
) {
    val pr = u * 2.15f
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF2CE8F5).copy(alpha = 0.30f), Color(0xFFC084FC).copy(alpha = 0.14f), Color.Transparent),
            center = Offset(px, py),
            radius = pr * 1.3f,
        ),
        topLeft = Offset(px - pr * 1.3f, py - pr * 1.3f * ySquash),
        size = Size(pr * 2.6f, pr * 2.6f * ySquash),
    )
    drawOval(
        color = Color(0xFF2CE8F5).copy(alpha = 0.38f),
        topLeft = Offset(px - pr, py - pr * ySquash),
        size = Size(pr * 2f, pr * 2f * ySquash),
        style = Stroke(width = 2.6f),
    )
    val rotDeg = time * 44f
    for (k in 0 until 4) {
        drawArc(
            color = (if (k % 2 == 0) Color(0xFF2CE8F5) else Color(0xFFFFC247)).copy(alpha = 0.46f),
            startAngle = rotDeg + k * 90f,
            sweepAngle = 48f,
            useCenter = false,
            topLeft = Offset(px - pr * 0.72f, py - pr * 0.72f * ySquash),
            size = Size(pr * 1.44f, pr * 1.44f * ySquash),
            style = Stroke(width = 3.0f, cap = StrokeCap.Round),
        )
    }
    for (k in 0 until 3) {
        drawArc(
            color = Color(0xFFC084FC).copy(alpha = 0.35f),
            startAngle = -rotDeg * 1.5f + k * 120f,
            sweepAngle = 36f,
            useCenter = false,
            topLeft = Offset(px - pr * 0.44f, py - pr * 0.44f * ySquash),
            size = Size(pr * 0.88f, pr * 0.88f * ySquash),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round),
        )
    }
}

internal fun DrawScope.drawNexiGhost(
    cx: Float,
    cy: Float,
    u: Float,
    facing: Float,
    alpha: Float,
    tint: Color,
) {
    val drawY = cy - u * 0.42f
    drawOval(tint.copy(alpha = alpha * 0.50f), Offset(cx - u * 0.54f, drawY - u * 0.62f), Size(u * 1.08f, u * 1.18f))
    drawRoundRect(
        color = Color.White.copy(alpha = alpha * 0.72f),
        topLeft = Offset(cx - u * 0.36f + cos(facing) * u * 0.14f, drawY - u * 0.28f),
        size = Size(u * 0.72f, u * 0.16f),
        cornerRadius = CornerRadius(u * 0.08f),
    )
}

internal fun DrawScope.drawBladeTrailRibbon(
    sim: MenuBattleSim,
    unit: Float,
    sx: (Float) -> Float,
    sy: (Float) -> Float,
) {
    val pts = sim.bladeTrail
    if (pts.size < 2) return
    for (i in 1 until pts.size) {
        val prev = pts.elementAt(i - 1)
        val curr = pts.elementAt(i)
        val frac = i.toFloat() / pts.size.toFloat()
        val alpha = (curr.life / curr.maxLife).coerceIn(0f, 1f) * frac * 0.78f
        val p1 = Offset(sx(prev.x), sy(prev.z) - unit * 0.38f - prev.jumpY * unit * 0.75f)
        val p2 = Offset(sx(curr.x), sy(curr.z) - unit * 0.38f - curr.jumpY * unit * 0.75f)
        drawLine(
            color = Color(curr.colorHex).copy(alpha = alpha),
            start = p1,
            end = p2,
            strokeWidth = unit * 0.34f * frac,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White.copy(alpha = alpha * 0.85f),
            start = p1,
            end = p2,
            strokeWidth = unit * 0.11f * frac,
            cap = StrokeCap.Round,
        )
    }
}

internal fun DrawScope.drawLiveNexi(
    sim: MenuBattleSim,
    cx: Float,
    cy: Float,
    u: Float,
    ySquash: Float,
    sx: (Float) -> Float,
    sy: (Float) -> Float,
) {
    val move = sim.moveBlend.coerceIn(0f, 1f)
    val hop = if (sim.heroJumpY <= 0.01f) abs(sin(sim.walkPhase)) * u * 0.16f * move else 0f
    val jumpLift = sim.heroJumpY * u * 0.78f
    val drawY = cy - u * 0.42f - hop - jumpLift
    val facingX = cos(sim.heroFacing)
    val slashWave = sin(sim.slashAnim * PI.toFloat())
    val slamActive = sim.slamState > 0
    val elevRatio = (sim.heroJumpY / 2.4f).coerceIn(0f, 1f)
    val shadowScale = (1f - elevRatio * 0.45f).coerceIn(0.4f, 1f)

    // Glowing aura ring beneath Nexi
    val auraR = u * (1.32f + if (slamActive) 0.45f else 0f)
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color(0xFF2CE8F5).copy(alpha = 0.38f), Color.Transparent),
            center = Offset(cx, cy),
            radius = auraR,
        ),
        topLeft = Offset(cx - auraR, cy - auraR * ySquash),
        size = Size(auraR * 2f, auraR * 2f * ySquash),
    )
    drawOval(
        color = Color(0xFF050814).copy(alpha = 0.56f * shadowScale),
        topLeft = Offset(cx - u * 0.58f * shadowScale, cy - u * 0.12f),
        size = Size(u * 1.16f * shadowScale, u * 0.34f * shadowScale),
    )

    // Flowing physics scarf ribbon
    val scarfPath = Path().apply {
        moveTo(sx(sim.scarfX[0]), sy(sim.scarfZ[0]) - u * 0.54f - jumpLift * 0.6f)
        for (i in 1 until sim.scarfX.size) {
            lineTo(sx(sim.scarfX[i]), sy(sim.scarfZ[i]) - u * (0.50f - i * 0.03f) - jumpLift * (0.42f - i * 0.05f))
        }
    }
    drawPath(scarfPath, Color(0xFF2CE8F5).copy(alpha = 0.78f), style = Stroke(u * 0.25f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(scarfPath, Color(0xFFFFD166).copy(alpha = 0.88f), style = Stroke(u * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // Animated running boots
    val legSwing = sin(sim.walkPhase) * u * 0.28f * move
    val leftLift = (-cos(sim.walkPhase)).coerceAtLeast(0f) * u * 0.16f * move
    val rightLift = cos(sim.walkPhase).coerceAtLeast(0f) * u * 0.16f * move
    drawOval(Color(0xFF1E293B), Offset(cx - u * 0.36f + legSwing, drawY + u * 0.28f - leftLift), Size(u * 0.32f, u * 0.22f))
    drawOval(Color(0xFF2CE8F5).copy(alpha = 0.8f), Offset(cx - u * 0.36f + legSwing, drawY + u * 0.28f - leftLift), Size(u * 0.32f, u * 0.22f), style = Stroke(1.8f))
    drawOval(Color(0xFF1E293B), Offset(cx + u * 0.06f - legSwing, drawY + u * 0.28f - rightLift), Size(u * 0.32f, u * 0.22f))
    drawOval(Color(0xFF2CE8F5).copy(alpha = 0.8f), Offset(cx + u * 0.06f - legSwing, drawY + u * 0.28f - rightLift), Size(u * 0.32f, u * 0.22f), style = Stroke(1.8f))

    // Swinging gauntleted arms
    val handSwing = cos(sim.walkPhase) * u * 0.18f * move
    drawCircle(Color(0xFF1E293B), u * 0.16f, Offset(cx - u * 0.62f, drawY + u * 0.04f + handSwing))
    drawCircle(Color(0xFF2CE8F5).copy(alpha = 0.8f), u * 0.16f, Offset(cx - u * 0.62f, drawY + u * 0.04f + handSwing), style = Stroke(1.8f))
    drawCircle(Color(0xFF1E293B), u * 0.16f, Offset(cx + u * 0.62f, drawY + u * 0.04f - handSwing))
    drawCircle(Color(0xFF2CE8F5).copy(alpha = 0.8f), u * 0.16f, Offset(cx + u * 0.62f, drawY + u * 0.04f - handSwing), style = Stroke(1.8f))

    // Body lean + whirlwind spin + squash/stretch
    val spinDeg = if (sim.spinAnim > 0f) (1f - sim.spinAnim) * 360f else 0f
    val lean = facingX * 11f * move + cos(sim.aimAngle) * slashWave * 12f
    val stretchY = 1f + elevRatio * 0.18f - slashWave * 0.08f
    val stretchX = (1f / stretchY).coerceIn(0.86f, 1.15f)

    withTransform({
        rotate(lean + spinDeg * 0.12f, Offset(cx, drawY))
        scale(stretchX, stretchY, Offset(cx, drawY))
    }) {
        val cloak = Path().apply {
            moveTo(cx - u * 0.56f, drawY - u * 0.44f)
            lineTo(cx + u * 0.56f, drawY - u * 0.44f)
            lineTo(cx + u * 0.68f, drawY + u * 0.36f)
            lineTo(cx - u * 0.68f, drawY + u * 0.36f)
            close()
        }
        drawPath(cloak, Color(0xFF111B36))
        drawPath(cloak, Color(0xFF2CE8F5).copy(alpha = 0.72f), style = Stroke(2.2f))

        // Cyber hood + crisp rim highlight
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF334982), Color(0xFF111A36)), drawY - u * 0.80f, drawY + u * 0.16f),
            topLeft = Offset(cx - u * 0.54f, drawY - u * 0.76f),
            size = Size(u * 1.08f, u * 0.94f),
            cornerRadius = CornerRadius(u * 0.38f),
        )
        drawRoundRect(
            color = if (slamActive) Color(0xFFFFD166) else Color(0xFF2CE8F5),
            topLeft = Offset(cx - u * 0.54f, drawY - u * 0.76f),
            size = Size(u * 1.08f, u * 0.94f),
            cornerRadius = CornerRadius(u * 0.38f),
            style = Stroke(2.4f),
        )

        // Glowing amber ear-fins
        val finL = Path().apply {
            moveTo(cx - u * 0.42f, drawY - u * 0.66f)
            lineTo(cx - u * 0.70f, drawY - u * 1.15f)
            lineTo(cx - u * 0.12f, drawY - u * 0.74f)
            close()
        }
        val finR = Path().apply {
            moveTo(cx + u * 0.42f, drawY - u * 0.66f)
            lineTo(cx + u * 0.70f, drawY - u * 1.15f)
            lineTo(cx + u * 0.12f, drawY - u * 0.74f)
            close()
        }
        drawPath(finL, Color(0xFFFFC247))
        drawPath(finR, Color(0xFFFFC247))
        drawRoundRect(Color(0xFF070C1A), Offset(cx - u * 0.42f, drawY - u * 0.44f), Size(u * 0.84f, u * 0.30f), CornerRadius(u * 0.10f))

        // Luminous electric cyan eyes with occasional blink
        val eyeShift = cos(sim.aimAngle) * u * 0.10f
        if (sim.isBlinking) {
            drawLine(Color(0xFF2CE8F5), Offset(cx - u * 0.28f + eyeShift, drawY - u * 0.29f), Offset(cx - u * 0.08f + eyeShift, drawY - u * 0.29f), 3f, StrokeCap.Round)
            drawLine(Color(0xFF2CE8F5), Offset(cx + u * 0.08f + eyeShift, drawY - u * 0.29f), Offset(cx + u * 0.28f + eyeShift, drawY - u * 0.29f), 3f, StrokeCap.Round)
        } else {
            drawCircle(Color(0xFF2CE8F5), u * 0.115f, Offset(cx - u * 0.18f + eyeShift, drawY - u * 0.29f))
            drawCircle(Color(0xFF2CE8F5), u * 0.115f, Offset(cx + u * 0.18f + eyeShift, drawY - u * 0.29f))
            drawCircle(Color.White, u * 0.048f, Offset(cx - u * 0.18f + eyeShift, drawY - u * 0.29f))
            drawCircle(Color.White, u * 0.048f, Offset(cx + u * 0.18f + eyeShift, drawY - u * 0.29f))
        }
    }

    // Gleaming Thunderblade sword following live swing & whirlwind spin
    val bladeDeg = sim.currentBladeAngle * 180f / PI.toFloat()
    val bladeGlowCol = if (sim.spinAnim > 0f || slamActive) Color(0xFFFFD166) else Color(0xFF2CE8F5)
    withTransform({ rotate(bladeDeg, pivot = Offset(cx, drawY)) }) {
        val hiltX = cx + u * 0.56f
        val hiltY = drawY
        drawLine(Color(0xFFFFC247), Offset(hiltX - u * 0.12f, hiltY), Offset(hiltX + u * 0.18f, hiltY), u * 0.12f, StrokeCap.Round)
        drawLine(Color(0xFFFFD166), Offset(hiltX + u * 0.12f, hiltY - u * 0.22f), Offset(hiltX + u * 0.12f, hiltY + u * 0.22f), u * 0.08f, StrokeCap.Round)
        val bladeEnd = hiltX + u * (1.36f + if (slamActive) 0.36f else 0f)
        drawLine(bladeGlowCol.copy(alpha = 0.78f), Offset(hiltX + u * 0.16f, hiltY), Offset(bladeEnd, hiltY), u * 0.24f, StrokeCap.Round)
        drawLine(Color.White, Offset(hiltX + u * 0.18f, hiltY), Offset(bladeEnd - u * 0.04f, hiltY), u * 0.09f, StrokeCap.Round)
    }
}

internal fun DrawScope.drawMenuEnemy(
    e: MenuEnemy,
    cx: Float,
    cy: Float,
    u: Float,
) {
    val sp = e.spawnProgress.coerceIn(0f, 1f)
    val scaleEase = sp * sp * (3f - 2f * sp)
    val r = e.radius * u * (0.35f + scaleEase * 0.65f)
    val spawnLift = (1f - scaleEase) * u * 1.4f
    val bob = abs(sin(e.wobble)) * u * 0.14f * scaleEase
    val drawY = cy - r * 0.55f - bob - spawnLift
    val isFlashing = e.flash > 0f
    val base = if (isFlashing) Color.White else Color(e.colorHex)
    val dark = if (isFlashing) Color(0xFFE2E8F0) else Color(base.red * 0.55f, base.green * 0.55f, base.blue * 0.55f, 1f)
    val squash = 1f + sin(e.wobble * 2f) * 0.06f

    // Spawn portal rift beneath materializing enemies
    if (sp < 0.96f) {
        drawOval(
            color = Color(e.colorHex).copy(alpha = (1f - sp) * 0.85f),
            topLeft = Offset(cx - e.radius * u * 1.3f, cy - e.radius * u * 0.36f),
            size = Size(e.radius * u * 2.6f, e.radius * u * 0.72f),
            style = Stroke(3f),
        )
    }

    // Velocity streak tail for lunging dashers
    val speedMag = hypot(e.vx, e.vz)
    if (e.kind == MenuEnemyKind.DASHER && speedMag > 6.0f) {
        drawLine(
            color = base.copy(alpha = 0.52f),
            start = Offset(cx - e.vx * u * 0.11f, drawY - e.vz * u * 0.08f),
            end = Offset(cx, drawY),
            strokeWidth = r * 1.25f,
            cap = StrokeCap.Round,
        )
    }

    // Contact shadow
    drawOval(
        color = Color(0xFF040712).copy(alpha = 0.45f * scaleEase),
        topLeft = Offset(cx - r * 0.9f, cy - r * 0.18f),
        size = Size(r * 1.8f, r * 0.46f),
    )

    // Attack windup glow ring telegraph
    if (e.chargeGlow > 0.08f) {
        drawCircle(
            color = (if (e.kind == MenuEnemyKind.SPITTER) Color(0xFFE879F9) else Color(0xFFFFD166)).copy(alpha = e.chargeGlow * 0.65f),
            radius = r * (1.15f + e.chargeGlow * 0.35f),
            center = Offset(cx, drawY),
            style = Stroke(2.6f),
        )
    }

    withTransform({
        scale(squash, 1f / squash, Offset(cx, drawY + r * 0.3f))
    }) {
        when (e.kind) {
            MenuEnemyKind.BLOB -> {
                drawOval(
                    brush = Brush.radialGradient(listOf(lighten(base, 0.35f), base, dark), Offset(cx - r * 0.2f, drawY - r * 0.3f), r * 1.3f),
                    topLeft = Offset(cx - r, drawY - r * 0.85f),
                    size = Size(r * 2f, r * 1.65f),
                )
                drawOval(Color(0xFF080D1C), Offset(cx - r, drawY - r * 0.85f), Size(r * 2f, r * 1.65f), style = Stroke(2.2f))
            }
            MenuEnemyKind.DASHER -> {
                val p = Path().apply {
                    moveTo(cx, drawY - r * 1.15f)
                    lineTo(cx + r * 1.05f, drawY)
                    lineTo(cx, drawY + r * 0.82f)
                    lineTo(cx - r * 1.05f, drawY)
                    close()
                }
                drawPath(p, base)
                drawPath(p, Color(0xFF080D1C), style = Stroke(2.2f))
            }
            MenuEnemyKind.SPITTER -> {
                drawCircle(base.copy(alpha = 0.28f), r * 1.25f, Offset(cx, drawY))
                drawCircle(
                    brush = Brush.radialGradient(listOf(lighten(base, 0.3f), base, dark), Offset(cx - r * 0.2f, drawY - r * 0.2f), r * 1.1f),
                    radius = r * 0.9f,
                    center = Offset(cx, drawY),
                )
                drawCircle(Color(0xFFFFD166), r * 0.9f, Offset(cx, drawY), style = Stroke(2.0f))
            }
            MenuEnemyKind.PHANTOM -> {
                val sway = sin(e.wobble * 1.4f) * r * 0.14f
                val p = Path().apply {
                    moveTo(cx - r * 0.82f, drawY + r * 0.65f)
                    lineTo(cx - r * 0.85f, drawY - r * 0.25f)
                    quadraticTo(cx, drawY - r * 1.25f, cx + r * 0.85f, drawY - r * 0.25f)
                    lineTo(cx + r * 0.82f, drawY + r * 0.65f)
                    lineTo(cx + r * 0.3f + sway, drawY + r * 0.38f)
                    lineTo(cx + sway, drawY + r * 0.72f)
                    lineTo(cx - r * 0.3f + sway, drawY + r * 0.38f)
                    close()
                }
                drawPath(p, base.copy(alpha = if (isFlashing) 1f else 0.80f))
                drawPath(p, Color.White.copy(alpha = 0.55f), style = Stroke(1.8f))
            }
            MenuEnemyKind.BRUTE -> {
                val hl = Path().apply {
                    moveTo(cx - r * 0.6f, drawY - r * 0.55f)
                    lineTo(cx - r * 1.05f, drawY - r * 1.22f)
                    lineTo(cx - r * 0.28f, drawY - r * 0.75f)
                    close()
                }
                val hr = Path().apply {
                    moveTo(cx + r * 0.6f, drawY - r * 0.55f)
                    lineTo(cx + r * 1.05f, drawY - r * 1.22f)
                    lineTo(cx + r * 0.28f, drawY - r * 0.75f)
                    close()
                }
                drawPath(hl, Color(0xFFFDE047))
                drawPath(hr, Color(0xFFFDE047))
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(lighten(base, 0.25f), base, dark), drawY - r * 0.8f, drawY + r * 0.75f),
                    topLeft = Offset(cx - r, drawY - r * 0.8f),
                    size = Size(r * 2f, r * 1.55f),
                    cornerRadius = CornerRadius(r * 0.36f),
                )
                drawRoundRect(Color(0xFF080D1C), Offset(cx - r, drawY - r * 0.8f), Size(r * 2f, r * 1.55f), CornerRadius(r * 0.36f), style = Stroke(2.6f))
            }
        }

        val eyeY = drawY - r * 0.10f
        drawCircle(if (isFlashing) Color(0xFF0A0D1C) else Color(0xFFFFF8E1), r * 0.18f, Offset(cx - r * 0.28f, eyeY))
        drawCircle(if (isFlashing) Color(0xFF0A0D1C) else Color(0xFFFFF8E1), r * 0.18f, Offset(cx + r * 0.28f, eyeY))
        drawCircle(Color(0xFF0A0D1C), r * 0.09f, Offset(cx - r * 0.28f, eyeY))
        drawCircle(Color(0xFF0A0D1C), r * 0.09f, Offset(cx + r * 0.28f, eyeY))
    }

    if (e.hp < e.maxHp && sp >= 0.9f) {
        val bw = r * 1.6f
        val bh = 4.5f
        val bx = cx - bw / 2f
        val by = drawY - r * 1.28f
        val ratio = (e.hp / e.maxHp).coerceIn(0f, 1f)
        drawRoundRect(Color(0xFF050711).copy(alpha = 0.82f), Offset(bx, by), Size(bw, bh), CornerRadius(3f))
        drawRoundRect(base, Offset(bx, by), Size(bw * ratio, bh), CornerRadius(3f))
    }
}

internal fun DrawScope.drawSpeedLines(alpha: Float, time: Float) {
    if (alpha <= 0.04f) return
    val c = Offset(size.width * 0.5f, size.height * 0.45f)
    val maxR = size.maxDimension * 0.72f
    for (i in 0 until 14) {
        val a = i * (2f * PI.toFloat() / 14f) + sin(time * 8f + i) * 0.08f
        val r1 = maxR * (0.58f + (i % 3) * 0.08f)
        val r2 = maxR * 1.05f
        drawLine(
            color = (if (i % 3 == 0) Color(0xFFFFD166) else Color(0xFF2CE8F5)).copy(alpha = alpha * 0.26f),
            start = Offset(c.x + cos(a) * r1, c.y + sin(a) * r1),
            end = Offset(c.x + cos(a) * r2, c.y + sin(a) * r2),
            strokeWidth = 2.4f,
            cap = StrokeCap.Round,
        )
    }
}

internal fun DrawScope.drawImpactStarburst(cx: Float, cy: Float, r: Float, color: Color, alpha: Float) {
    val p = Path().apply {
        for (i in 0 until 8) {
            val a = i * (PI.toFloat() / 4f)
            val rad = if (i % 2 == 0) r else r * 0.28f
            val vx = cx + cos(a) * rad
            val vy = cy + sin(a) * rad
            if (i == 0) moveTo(vx, vy) else lineTo(vx, vy)
        }
        close()
    }
    drawPath(p, color.copy(alpha = alpha))
}
