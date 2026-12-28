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
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val RigInk = Color(0xFF0A0E1F)

private fun Color.rigShade(factor: Float): Color = Color(
    red = (red * factor).coerceIn(0f, 1f),
    green = (green * factor).coerceIn(0f, 1f),
    blue = (blue * factor).coerceIn(0f, 1f),
    alpha = alpha,
)

private fun Color.rigTint(amount: Float): Color = Color(
    red = (red + (1f - red) * amount).coerceIn(0f, 1f),
    green = (green + (1f - green) * amount).coerceIn(0f, 1f),
    blue = (blue + (1f - blue) * amount).coerceIn(0f, 1f),
    alpha = alpha,
)

/**
 * Full articulated pose snapshot computed once per hero frame so legs, torso,
 * arms, hands, and VFX all agree seamlessly across idle, run, dash, melee,
 * shoot, cast, and signature ability states.
 */
internal data class HeroRigPose(
    val leftHip: Offset,
    val leftKnee: Offset,
    val leftFoot: Offset,
    val rightHip: Offset,
    val rightKnee: Offset,
    val rightFoot: Offset,
    val leftShoulder: Offset,
    val leftElbow: Offset,
    val leftHand: Offset,
    val rightShoulder: Offset,
    val rightElbow: Offset,
    val rightHand: Offset,
    val headShiftX: Float,
    val headShiftY: Float,
    val torsoLeanDeg: Float,
    val muzzlePos: Offset?,
    val castOrbLeft: Offset?,
    val castOrbRight: Offset?,
    val leftArmInFront: Boolean,
    val rightArmInFront: Boolean,
    val footPitchLeft: Float,
    val footPitchRight: Float,
    val heldWeaponUseRight: Boolean,
    val heldWeaponDeg: Float,
)

/** Computes articulated 2-segment limb targets for every action state. */
internal fun computeHeroRigPose(
    engine: GameEngine,
    drawX: Float,
    torsoY: Float,
    u: Float,
    facingX: Float,
): HeroRigPose {
    val move = engine.playerMoveBlend.coerceIn(0f, 1f)
    val phase = engine.walkPhase
    val atk = engine.playerAttackTimer.coerceIn(0f, 1f)
    val atkWave = sin(atk * PI.toFloat())
    val slam = engine.playerSlamAnim.coerceIn(0f, 1f)
    val slamWave = sin(slam * PI.toFloat())
    val recoil = engine.heroRecoilAnim.coerceIn(0f, 1f)
    val cast = engine.heroCastAnim.coerceIn(0f, 1f)
    val dashing = engine.dashTimer > 0f
    val aim = engine.playerAttackAngle
    val aimX = sin(aim)
    val aimY = cos(aim) * 0.68f
    val swingSign = engine.heroSwingSign
    val breath = sin(engine.worldTime * 3.8f) * u * 0.03f * (1f - move)

    val pelvicList = sin(phase) * u * 0.035f * move
    val hipY = torsoY + u * 0.34f
    val shoulderY = torsoY - u * 0.04f + breath
    val leftHip = Offset(drawX - u * 0.22f, hipY - pelvicList)
    val rightHip = Offset(drawX + u * 0.22f, hipY + pelvicList)
    val leftShoulder = Offset(drawX - u * 0.44f, shoulderY)
    val rightShoulder = Offset(drawX + u * 0.44f, shoulderY)

    // ---- Legs & Feet ----
    val leftKnee: Offset
    val leftFoot: Offset
    val rightKnee: Offset
    val rightFoot: Offset
    val footPitchL: Float
    val footPitchR: Float

    when {
        dashing -> {
            val ddx = engine.dashDirX
            val ddz = engine.dashDirZ * 0.55f
            // Front knee tucked high forward, trailing leg stretched sharply back
            leftKnee = Offset(leftHip.x + ddx * u * 0.34f, leftHip.y + ddz * u * 0.16f + u * 0.14f)
            leftFoot = Offset(leftKnee.x - ddx * u * 0.12f, leftKnee.y + u * 0.28f)
            rightKnee = Offset(rightHip.x - ddx * u * 0.30f, rightHip.y - ddz * u * 0.10f + u * 0.20f)
            rightFoot = Offset(rightKnee.x - ddx * u * 0.36f, rightKnee.y + u * 0.16f)
            footPitchL = -ddx * 18f
            footPitchR = -ddx * 32f
        }

        slam > 0.25f -> {
            // Heroic aerial tuck before slamming down wide
            val spread = if (slam > 0.62f) 0.18f else 0.34f
            val lift = slamWave * u * 0.18f
            leftKnee = Offset(leftHip.x - u * spread * 1.15f, leftHip.y + u * 0.24f - lift)
            leftFoot = Offset(leftHip.x - u * spread, leftHip.y + u * 0.50f - lift * 0.6f)
            rightKnee = Offset(rightHip.x + u * spread * 1.15f, rightHip.y + u * 0.24f - lift)
            rightFoot = Offset(rightHip.x + u * spread, rightHip.y + u * 0.50f - lift * 0.6f)
            footPitchL = -10f
            footPitchR = 10f
        }

        atk > 0.15f && (engine.heroAction == HeroAction.MELEE || engine.heroAction == HeroAction.SHOOT) -> {
            // Staggered combat lunge / recoil brace stance
            val lunge = if (engine.heroAction == HeroAction.MELEE) atkWave * 0.30f else recoil * 0.16f
            leftKnee = Offset(leftHip.x - u * 0.14f + aimX * u * 0.18f * lunge, leftHip.y + u * 0.28f)
            leftFoot = Offset(leftHip.x - u * 0.22f + aimX * u * 0.34f * lunge, leftHip.y + u * 0.56f + aimY * u * 0.16f * lunge)
            rightKnee = Offset(rightHip.x + u * 0.16f - aimX * u * 0.16f * lunge, rightHip.y + u * 0.28f)
            rightFoot = Offset(rightHip.x + u * 0.22f - aimX * u * 0.30f * lunge, rightHip.y + u * 0.56f - aimY * u * 0.14f * lunge)
            footPitchL = aimX * 14f
            footPitchR = aimX * 8f
        }

        else -> {
            // Crisp running stride with knee bend, stance cushioning & foot lift (blends smoothly to idle)
            val strideX = sin(phase) * u * 0.38f * move
            val strideY = sin(phase) * u * 0.08f * move
            val lLift = (-cos(phase)).coerceAtLeast(0f) * u * 0.26f * move
            val rLift = (cos(phase)).coerceAtLeast(0f) * u * 0.26f * move
            val stanceBendL = (cos(phase)).coerceAtLeast(0f) * u * 0.05f * move
            val stanceBendR = (-cos(phase)).coerceAtLeast(0f) * u * 0.05f * move
            val idleStance = (1f - move) * u * 0.07f
            leftKnee = Offset(
                leftHip.x + strideX * 0.55f - idleStance + facingX * u * 0.04f,
                leftHip.y + u * 0.29f - lLift * 0.7f + stanceBendL * 0.6f,
            )
            leftFoot = Offset(
                leftHip.x + strideX - idleStance,
                leftHip.y + u * 0.56f - lLift + strideY,
            )
            rightKnee = Offset(
                rightHip.x - strideX * 0.55f + idleStance + facingX * u * 0.04f,
                rightHip.y + u * 0.29f - rLift * 0.7f + stanceBendR * 0.6f,
            )
            rightFoot = Offset(
                rightHip.x - strideX + idleStance,
                rightHip.y + u * 0.56f - rLift - strideY,
            )
            // Articulated foot pitch: push-off angle -> swing -> flat plant
            footPitchL = (sin(phase) * 20f - lLift / (u * 0.26f + 0.001f) * 12f) * move
            footPitchR = (-sin(phase) * 20f - rLift / (u * 0.26f + 0.001f) * 12f) * move
        }
    }

    // ---- Arms & Hands ----
    var leftElbow: Offset
    var leftHand: Offset
    var rightElbow: Offset
    var rightHand: Offset
    var muzzlePos: Offset? = null
    var castOrbLeft: Offset? = null
    var castOrbRight: Offset? = null
    var leftInFront = false
    var rightInFront = true
    var torsoLeanDeg = facingX * (9f + 6f * move) * move
    var heldUseRight = facingX >= -0.1f
    val aimDeg = aim * 180f / PI.toFloat()
    var heldWeaponDeg = if (heldUseRight) 42f else -42f

    when {
        dashing -> {
            // Swept-back high-velocity ninja sprint pose
            val backX = -engine.dashDirX
            val backY = -engine.dashDirZ * 0.55f
            leftElbow = Offset(leftShoulder.x + backX * u * 0.30f - u * 0.14f, leftShoulder.y + backY * u * 0.14f + u * 0.12f)
            leftHand = Offset(leftElbow.x + backX * u * 0.32f - u * 0.12f, leftElbow.y + backY * u * 0.14f - u * 0.04f)
            rightElbow = Offset(rightShoulder.x + backX * u * 0.30f + u * 0.14f, rightShoulder.y + backY * u * 0.14f + u * 0.12f)
            rightHand = Offset(rightElbow.x + backX * u * 0.32f + u * 0.12f, rightElbow.y + backY * u * 0.14f - u * 0.04f)
            torsoLeanDeg = engine.dashDirX * 22f
            leftInFront = engine.dashDirX < 0f
            rightInFront = engine.dashDirX >= 0f
            heldUseRight = engine.dashDirX >= 0f
            heldWeaponDeg = -engine.dashDirX * 72f
        }

        slam > 0.05f || (engine.heroAction == HeroAction.ABILITY && cast > 0.1f) -> {
            // Dramatic ability cast -> slam down pose
            val rise = if (slam > 0.56f) 1f else (slam / 0.56f).coerceIn(0f, 1f)
            val armY = if (slam > 0.55f) -u * 0.66f else u * (0.28f - rise * 0.54f)
            leftElbow = Offset(leftShoulder.x - u * 0.34f, leftShoulder.y + armY * 0.55f)
            leftHand = Offset(leftShoulder.x - u * 0.48f, leftShoulder.y + armY)
            rightElbow = Offset(rightShoulder.x + u * 0.34f, rightShoulder.y + armY * 0.55f)
            rightHand = Offset(rightShoulder.x + u * 0.48f, rightShoulder.y + armY)
            castOrbLeft = leftHand
            castOrbRight = rightHand
            torsoLeanDeg = facingX * 6f
            leftInFront = true
            rightInFront = true
            heldUseRight = true
            heldWeaponDeg = if (slam > 0.55f) 18f else 115f
        }

        engine.heroAction == HeroAction.SHOOT && (atk > 0.08f || recoil > 0.05f) -> {
            // Crisp aimed shooting / javelin thrust stance with recoil or forward lunge
            val primaryType = engine.weapons.firstOrNull()?.type
            val isThrownLance = primaryType == WeaponType.SPEAR || primaryType == WeaponType.ICE_LANCE ||
                primaryType == WeaponType.BOOMERANG || primaryType == WeaponType.CHAKRAM || primaryType == WeaponType.SHURIKEN
            val aimRight = aimX >= 0f
            val kick = if (isThrownLance) -sin(recoil * PI.toFloat()) * u * 0.28f else recoil * u * 0.24f
            val reach = u * 0.84f - kick
            val dir = Offset(aimX, aimY)
            val targetHand = Offset(
                (if (aimRight) rightShoulder.x else leftShoulder.x) + dir.x * reach,
                (if (aimRight) rightShoulder.y else leftShoulder.y) + dir.y * reach - u * 0.06f,
            )
            val supportHand = Offset(
                drawX + dir.x * (u * 0.44f - kick * 0.6f),
                shoulderY + dir.y * (u * 0.44f - kick * 0.6f) + u * 0.08f,
            )
            if (aimRight) {
                rightElbow = Offset((rightShoulder.x + targetHand.x) * 0.5f, (rightShoulder.y + targetHand.y) * 0.5f + u * 0.12f)
                rightHand = targetHand
                leftElbow = Offset((leftShoulder.x + supportHand.x) * 0.5f - u * 0.10f, (leftShoulder.y + supportHand.y) * 0.5f + u * 0.14f)
                leftHand = supportHand
                rightInFront = true
                leftInFront = true
            } else {
                leftElbow = Offset((leftShoulder.x + targetHand.x) * 0.5f, (leftShoulder.y + targetHand.y) * 0.5f + u * 0.12f)
                leftHand = targetHand
                rightElbow = Offset((rightShoulder.x + supportHand.x) * 0.5f + u * 0.10f, (rightShoulder.y + supportHand.y) * 0.5f + u * 0.14f)
                rightHand = supportHand
                leftInFront = true
                rightInFront = true
            }
            if (!isThrownLance && recoil > 0.28f) {
                muzzlePos = Offset(targetHand.x + dir.x * u * 0.28f, targetHand.y + dir.y * u * 0.28f)
            }
            torsoLeanDeg = if (isThrownLance) aimX * (10f * recoil) else -aimX * (10f * recoil)
            heldUseRight = aimRight
            heldWeaponDeg = 180f - aimDeg
        }

        engine.heroAction == HeroAction.CAST && cast > 0.08f -> {
            // Arcane two-hand channel pose with glowing hand orbs
            val lift = sin(cast * PI.toFloat())
            val dir = Offset(aimX, aimY)
            leftElbow = Offset(leftShoulder.x - u * 0.26f + dir.x * u * 0.14f, leftShoulder.y - u * 0.22f * lift)
            leftHand = Offset(leftShoulder.x - u * 0.34f + dir.x * u * 0.36f * lift, leftShoulder.y - u * 0.44f * lift + dir.y * u * 0.20f)
            rightElbow = Offset(rightShoulder.x + u * 0.26f + dir.x * u * 0.14f, rightShoulder.y - u * 0.22f * lift)
            rightHand = Offset(rightShoulder.x + u * 0.34f + dir.x * u * 0.36f * lift, rightShoulder.y - u * 0.44f * lift + dir.y * u * 0.20f)
            castOrbLeft = leftHand
            castOrbRight = rightHand
            torsoLeanDeg = aimX * 7f * lift
            leftInFront = true
            rightInFront = true
            heldUseRight = aimX >= 0f
            heldWeaponDeg = if (heldUseRight) 22f else -22f
        }

        engine.heroAction == HeroAction.MELEE && atk > 0.05f -> {
            val primaryType = engine.weapons.firstOrNull()?.type
            val isThrust = primaryType == WeaponType.DRILL || primaryType == WeaponType.SPEAR || primaryType == WeaponType.ICE_LANCE
            val progress = 1f - atk
            if (isThrust) {
                // Snappy windup pullback -> piercing forward thrust lunge
                val useRight = aimX >= 0f
                val thrustWave = sin(progress * PI.toFloat())
                val reach = u * (0.48f + thrustWave * 0.56f)
                val sx = aimX
                val sy = aimY
                if (useRight) {
                    rightElbow = Offset(rightShoulder.x + sx * reach * 0.52f, rightShoulder.y + sy * reach * 0.52f + u * 0.08f)
                    rightHand = Offset(rightShoulder.x + sx * reach, rightShoulder.y + sy * reach)
                    leftElbow = Offset(leftShoulder.x - sx * u * 0.20f - u * 0.08f, leftShoulder.y + u * 0.18f)
                    leftHand = Offset(leftElbow.x - sx * u * 0.18f, leftElbow.y + u * 0.10f)
                    rightInFront = true
                    leftInFront = false
                } else {
                    leftElbow = Offset(leftShoulder.x + sx * reach * 0.52f, leftShoulder.y + sy * reach * 0.52f + u * 0.08f)
                    leftHand = Offset(leftShoulder.x + sx * reach, leftShoulder.y + sy * reach)
                    rightElbow = Offset(rightShoulder.x - sx * u * 0.20f + u * 0.08f, rightShoulder.y + u * 0.18f)
                    rightHand = Offset(rightElbow.x - sx * u * 0.18f, rightElbow.y + u * 0.10f)
                    leftInFront = true
                    rightInFront = false
                }
                torsoLeanDeg = aimX * 15f * thrustWave
                heldUseRight = useRight
                heldWeaponDeg = 180f - aimDeg
            } else {
                // Eased wide melee combo sweep with brief anticipation -> explosive cleave
                val eased = if (progress < 0.20f) {
                    -(progress / 0.20f) * 0.18f
                } else {
                    val t = ((progress - 0.20f) / 0.80f).coerceIn(0f, 1f)
                    -0.18f + (1f - (1f - t) * (1f - t)) * 1.18f
                }
                val sweepAngle = aim + swingSign * (-1.38f + eased * 2.86f)
                val sx = sin(sweepAngle)
                val sy = cos(sweepAngle) * 0.70f
                val useRight = swingSign >= 0f
                val leadLen = u * (0.74f + atkWave * 0.24f)
                if (useRight) {
                    rightElbow = Offset(rightShoulder.x + sx * leadLen * 0.54f, rightShoulder.y + sy * leadLen * 0.54f)
                    rightHand = Offset(rightShoulder.x + sx * leadLen, rightShoulder.y + sy * leadLen)
                    // Off-hand counter-balances back
                    leftElbow = Offset(leftShoulder.x - sx * u * 0.24f - u * 0.10f, leftShoulder.y + u * 0.14f)
                    leftHand = Offset(leftElbow.x - sx * u * 0.22f - u * 0.12f, leftElbow.y + u * 0.08f)
                    rightInFront = true
                    leftInFront = false
                } else {
                    leftElbow = Offset(leftShoulder.x + sx * leadLen * 0.54f, leftShoulder.y + sy * leadLen * 0.54f)
                    leftHand = Offset(leftShoulder.x + sx * leadLen, leftShoulder.y + sy * leadLen)
                    rightElbow = Offset(rightShoulder.x - sx * u * 0.24f + u * 0.10f, rightShoulder.y + u * 0.14f)
                    rightHand = Offset(rightElbow.x - sx * u * 0.22f + u * 0.12f, rightElbow.y + u * 0.08f)
                    leftInFront = true
                    rightInFront = false
                }
                torsoLeanDeg = aimX * 14f * atkWave + swingSign * 8f * atkWave
                heldUseRight = useRight
                heldWeaponDeg = 180f - (sweepAngle * 180f / PI.toFloat())
            }
        }

        else -> {
            // Athletic weapon-type-aware combat hold + pumping off-hand during run/idle
            val pump = cos(phase) * u * 0.32f * move
            val pumpLift = sin(phase).coerceAtLeast(0f) * u * 0.10f * move
            val sway = sin(engine.worldTime * 3.4f) * u * 0.045f * (1f - move)
            val primaryType = engine.weapons.firstOrNull()?.type
            val holdRight = facingX >= -0.1f
            if (primaryType != null) {
                heldUseRight = holdRight
                val bob = sin(phase * 2f) * u * 0.055f * move + sway * 0.7f
                val guardAngle = when (primaryType) {
                    WeaponType.SHOTGUN, WeaponType.CROSSBOW, WeaponType.CANNON,
                    WeaponType.LASER_BEAM, WeaponType.SLINGSHOT -> 66f
                    WeaponType.SPEAR, WeaponType.ICE_LANCE, WeaponType.FROST_STAFF,
                    WeaponType.METEOR_ROD, WeaponType.SCYTHE, WeaponType.LIGHTNING, WeaponType.FIREWAND -> 24f
                    WeaponType.SHIELD_BASH, WeaponType.VOID_TOME, WeaponType.SOLAR_ORB, WeaponType.AURA -> 14f
                    else -> 40f
                }
                val idleTilt = sin(engine.worldTime * 2.6f) * 3.5f * (1f - move)
                val runTilt = sin(phase) * 9.5f * move
                if (holdRight) {
                    rightElbow = Offset(rightShoulder.x + u * 0.22f, rightShoulder.y + u * 0.20f + bob)
                    rightHand = Offset(rightShoulder.x + u * 0.42f, rightShoulder.y + u * 0.12f + bob)
                    leftElbow = Offset(leftShoulder.x - u * 0.16f, leftShoulder.y + u * 0.22f + pump * 0.45f)
                    leftHand = Offset(leftShoulder.x - u * 0.22f + facingX * u * 0.08f, leftShoulder.y + u * 0.40f + pump - pumpLift + sway)
                    rightInFront = true
                    leftInFront = pump < 0f
                    heldWeaponDeg = guardAngle + runTilt + idleTilt
                } else {
                    leftElbow = Offset(leftShoulder.x - u * 0.22f, leftShoulder.y + u * 0.20f + bob)
                    leftHand = Offset(leftShoulder.x - u * 0.42f, leftShoulder.y + u * 0.12f + bob)
                    rightElbow = Offset(rightShoulder.x + u * 0.16f, rightShoulder.y + u * 0.22f - pump * 0.45f)
                    rightHand = Offset(rightShoulder.x + u * 0.22f + facingX * u * 0.08f, rightShoulder.y + u * 0.40f - pump + pumpLift - sway)
                    leftInFront = true
                    rightInFront = pump >= 0f
                    heldWeaponDeg = -(guardAngle + runTilt + idleTilt)
                }
            } else {
                leftElbow = Offset(leftShoulder.x - u * 0.16f, leftShoulder.y + u * 0.22f + pump * 0.45f)
                leftHand = Offset(leftShoulder.x - u * 0.22f + facingX * u * 0.08f, leftShoulder.y + u * 0.40f + pump - pumpLift + sway)
                rightElbow = Offset(rightShoulder.x + u * 0.16f, rightShoulder.y + u * 0.22f - pump * 0.45f)
                rightHand = Offset(rightShoulder.x + u * 0.22f + facingX * u * 0.08f, rightShoulder.y + u * 0.40f - pump + pumpLift - sway)
                leftInFront = pump < 0f || facingX < 0f
                rightInFront = pump >= 0f || facingX >= 0f
            }
        }
    }

    return HeroRigPose(
        leftHip = leftHip,
        leftKnee = leftKnee,
        leftFoot = leftFoot,
        rightHip = rightHip,
        rightKnee = rightKnee,
        rightFoot = rightFoot,
        leftShoulder = leftShoulder,
        leftElbow = leftElbow,
        leftHand = leftHand,
        rightShoulder = rightShoulder,
        rightElbow = rightElbow,
        rightHand = rightHand,
        headShiftX = facingX * u * 0.05f,
        headShiftY = breath * 0.8f,
        torsoLeanDeg = torsoLeanDeg,
        muzzlePos = muzzlePos,
        castOrbLeft = castOrbLeft,
        castOrbRight = castOrbRight,
        leftArmInFront = leftInFront,
        rightArmInFront = rightInFront,
        footPitchLeft = footPitchL,
        footPitchRight = footPitchR,
        heldWeaponUseRight = heldUseRight,
        heldWeaponDeg = heldWeaponDeg,
    )
}

/** Draws a single 2-segment articulated leg with greave coloring and angled boot. */
internal fun DrawScope.drawArticulatedLeg(
    hip: Offset,
    knee: Offset,
    foot: Offset,
    bootPitch: Float,
    u: Float,
    pantColor: Color,
    bootColor: Color,
    trimColor: Color,
) {
    val thighW = (u * 0.22f).coerceAtLeast(4.5f)
    val calfW = (u * 0.18f).coerceAtLeast(4f)
    val inkBoost = (u * 0.08f).coerceAtLeast(2.4f)

    // Ink outline pass
    drawLine(RigInk, hip, knee, strokeWidth = thighW + inkBoost, cap = StrokeCap.Round)
    drawLine(RigInk, knee, foot, strokeWidth = calfW + inkBoost, cap = StrokeCap.Round)
    // Inner pants / greaves fill
    drawLine(pantColor, hip, knee, strokeWidth = thighW, cap = StrokeCap.Round)
    drawLine(pantColor.rigShade(0.86f), knee, foot, strokeWidth = calfW, cap = StrokeCap.Round)
    // Knee pad highlight dot
    drawCircle(trimColor, radius = (u * 0.085f).coerceAtLeast(2.2f), center = knee)
    drawCircle(RigInk, radius = (u * 0.085f).coerceAtLeast(2.2f), center = knee, style = Stroke(1.3f))

    // Angled stylized boot
    withTransform({ rotate(bootPitch, foot) }) {
        drawRoundRect(
            color = bootColor,
            topLeft = Offset(foot.x - u * 0.15f, foot.y - u * 0.08f),
            size = Size(u * 0.34f, u * 0.20f),
            cornerRadius = CornerRadius(u * 0.09f),
        )
        // Boot sole / cuff accent
        drawLine(
            color = trimColor.copy(alpha = 0.85f),
            start = Offset(foot.x - u * 0.10f, foot.y - u * 0.05f),
            end = Offset(foot.x + u * 0.10f, foot.y - u * 0.05f),
            strokeWidth = (u * 0.05f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round,
        )
        drawRoundRect(
            color = RigInk,
            topLeft = Offset(foot.x - u * 0.15f, foot.y - u * 0.08f),
            size = Size(u * 0.34f, u * 0.20f),
            cornerRadius = CornerRadius(u * 0.09f),
            style = Stroke(2.0f),
        )
    }
}

/** Draws a single 2-segment articulated arm with wrist cuff and gloved hand/fist. */
internal fun DrawScope.drawArticulatedArm(
    shoulder: Offset,
    elbow: Offset,
    hand: Offset,
    u: Float,
    sleeveColor: Color,
    gloveColor: Color,
    trimColor: Color,
    isActionGlow: Boolean = false,
    glowColor: Color = trimColor,
) {
    val upperW = (u * 0.18f).coerceAtLeast(4f)
    val foreW = (u * 0.15f).coerceAtLeast(3.5f)
    val inkBoost = (u * 0.08f).coerceAtLeast(2.2f)

    if (isActionGlow) {
        drawLine(glowColor.copy(alpha = 0.35f), elbow, hand, strokeWidth = foreW + u * 0.16f, cap = StrokeCap.Round)
    }
    // Ink outline pass
    drawLine(RigInk, shoulder, elbow, strokeWidth = upperW + inkBoost, cap = StrokeCap.Round)
    drawLine(RigInk, elbow, hand, strokeWidth = foreW + inkBoost, cap = StrokeCap.Round)
    // Sleeve fill
    drawLine(sleeveColor, shoulder, elbow, strokeWidth = upperW, cap = StrokeCap.Round)
    drawLine(sleeveColor.rigShade(0.9f), elbow, hand, strokeWidth = foreW, cap = StrokeCap.Round)

    // Wrist bracer accent
    val wrist = Offset(
        elbow.x + (hand.x - elbow.x) * 0.78f,
        elbow.y + (hand.y - elbow.y) * 0.78f,
    )
    drawCircle(trimColor, radius = (u * 0.08f).coerceAtLeast(2f), center = wrist)

    // Rounded gloved hand / gauntlet fist
    drawGrippingHandCap(hand, u, gloveColor, isActionGlow, glowColor)
}

/** Draws a gloved fist cap over a gripped weapon handle so fingers visibly wrap around it. */
internal fun DrawScope.drawGrippingHandCap(
    hand: Offset,
    u: Float,
    gloveColor: Color,
    isActionGlow: Boolean = false,
    glowColor: Color = gloveColor,
) {
    val handR = (u * 0.165f).coerceAtLeast(3.8f)
    if (isActionGlow) {
        drawCircle(glowColor.copy(alpha = 0.40f), radius = handR * 1.55f, center = hand)
    }
    drawCircle(gloveColor, radius = handR, center = hand)
    drawCircle(gloveColor.rigTint(0.32f), radius = handR * 0.42f, center = Offset(hand.x - handR * 0.25f, hand.y - handR * 0.28f))
    drawCircle(RigInk, radius = handR, center = hand, style = Stroke(2.0f))
}

/** Draws a styled hero torso, tunic/armor chestplate, belt, and shoulder pauldrons. */
internal fun DrawScope.drawHeroTorso(
    hero: HeroType,
    cx: Float,
    torsoY: Float,
    u: Float,
    bodyColor: Color,
    shadeColor: Color,
    accentColor: Color,
) {
    val highlight = bodyColor.rigTint(0.32f)
    val torsoW = u * when (hero.avatarStyle) {
        "knight" -> 1.04f
        "mage", "hood" -> 0.88f
        else -> 0.86f
    }
    val torsoH = u * 0.56f
    val top = torsoY - u * 0.14f
    val left = cx - torsoW / 2f

    // Shoulder pauldrons tailored to hero class
    val pauldronR = u * when (hero.avatarStyle) {
        "knight" -> 0.22f
        "horned", "crown", "winged" -> 0.17f
        else -> 0.14f
    }
    drawCircle(shadeColor, radius = pauldronR, center = Offset(cx - torsoW * 0.48f, top + u * 0.14f))
    drawCircle(accentColor.copy(alpha = 0.72f), radius = pauldronR, center = Offset(cx - torsoW * 0.48f, top + u * 0.14f), style = Stroke(1.8f))
    drawCircle(shadeColor, radius = pauldronR, center = Offset(cx + torsoW * 0.48f, top + u * 0.14f))
    drawCircle(accentColor.copy(alpha = 0.72f), radius = pauldronR, center = Offset(cx + torsoW * 0.48f, top + u * 0.14f), style = Stroke(1.8f))

    // Main sculpted chest / tunic silhouette
    val chestBrush = Brush.verticalGradient(
        colors = listOf(highlight, bodyColor, shadeColor),
        startY = top,
        endY = top + torsoH,
    )
    if (hero.avatarStyle == "mage" || hero.avatarStyle == "hood") {
        val robe = Path().apply {
            moveTo(left + u * 0.08f, top)
            lineTo(left + torsoW - u * 0.08f, top)
            lineTo(left + torsoW + u * 0.12f, top + torsoH + u * 0.08f)
            lineTo(left - u * 0.12f, top + torsoH + u * 0.08f)
            close()
        }
        drawPath(robe, chestBrush)
        drawPath(robe, accentColor.copy(alpha = 0.65f), style = Stroke(1.8f))
        drawPath(robe, RigInk, style = Stroke(2.2f, join = StrokeJoin.Round))
    } else {
        drawRoundRect(chestBrush, Offset(left, top), Size(torsoW, torsoH), CornerRadius(u * 0.22f))
        drawRoundRect(RigInk, Offset(left, top), Size(torsoW, torsoH), CornerRadius(u * 0.22f), style = Stroke(2.4f))
    }

    // Center emblem / chest core detail
    when (hero.avatarStyle) {
        "nexi" -> {
            drawLine(accentColor, Offset(cx, top + u * 0.08f), Offset(cx, top + u * 0.34f), 2.5f, StrokeCap.Round)
            drawCircle(accentColor, radius = u * 0.09f, center = Offset(cx, top + u * 0.22f))
            drawCircle(Color.White, radius = u * 0.04f, center = Offset(cx, top + u * 0.22f))
        }
        "knight" -> {
            drawRoundRect(shadeColor.rigShade(0.75f), Offset(cx - u * 0.28f, top + u * 0.08f), Size(u * 0.56f, u * 0.24f), CornerRadius(u * 0.08f))
            drawCircle(accentColor, radius = u * 0.095f, center = Offset(cx, top + u * 0.20f))
        }
        "skull" -> {
            drawLine(bodyColor, Offset(cx - u * 0.22f, top + u * 0.16f), Offset(cx + u * 0.22f, top + u * 0.16f), 2.6f, StrokeCap.Round)
            drawLine(bodyColor, Offset(cx - u * 0.18f, top + u * 0.28f), Offset(cx + u * 0.18f, top + u * 0.28f), 2.6f, StrokeCap.Round)
        }
        else -> {
            drawLine(Color.White.copy(alpha = 0.22f), Offset(cx - torsoW * 0.28f, top + u * 0.14f), Offset(cx + torsoW * 0.28f, top + u * 0.14f), 2.4f, StrokeCap.Round)
        }
    }

    // Stylish waist belt + glowing buckle
    drawRoundRect(shadeColor.rigShade(0.55f), Offset(left + u * 0.02f, top + torsoH - u * 0.16f), Size(torsoW - u * 0.04f, u * 0.14f), CornerRadius(u * 0.05f))
    drawRoundRect(accentColor, Offset(cx - u * 0.11f, top + torsoH - u * 0.18f), Size(u * 0.22f, u * 0.18f), CornerRadius(u * 0.05f))
    drawRoundRect(RigInk, Offset(cx - u * 0.11f, top + torsoH - u * 0.18f), Size(u * 0.22f, u * 0.18f), CornerRadius(u * 0.05f), style = Stroke(1.5f))
}

/** Draws 3 fading full-silhouette afterimages and wind streaks during a Dash. */
internal fun DrawScope.drawHeroDashTrail(
    engine: GameEngine,
    cx: Float,
    drawY: Float,
    u: Float,
) {
    if (engine.dashTimer <= 0f) return
    val dashRatio = (engine.dashTimer / engine.dashDur).coerceIn(0f, 1f)
    val accent = Color(engine.hero.accentColor)
    val backX = -engine.dashDirX * u * 0.92f
    val backY = -engine.dashDirZ * u * 0.56f

    // Crisp horizontal speed wind lines behind hero
    val perpX = -engine.dashDirZ
    val perpY = engine.dashDirX * 0.55f
    for (k in -1..1) {
        val ox = perpX * k * u * 0.42f
        val oy = perpY * k * u * 0.42f
        val start = Offset(cx + ox + backX * 0.25f, drawY - u * 0.10f + oy + backY * 0.25f)
        val end = Offset(cx + ox + backX * (1.85f + abs(k) * 0.35f), drawY - u * 0.10f + oy + backY * (1.85f + abs(k) * 0.35f))
        drawLine(
            brush = Brush.linearGradient(listOf(accent.copy(alpha = 0.72f * dashRatio), Color.Transparent), start, end),
            start = start,
            end = end,
            strokeWidth = (u * 0.10f).coerceAtLeast(2.2f),
            cap = StrokeCap.Round,
        )
    }

    // 3 full silhouette afterimages (head + torso + trailing leg)
    for (i in 3 downTo 1) {
        val alpha = (0.14f + (3 - i) * 0.10f) * dashRatio
        val gx = cx + backX * (i * 0.68f)
        val gy = drawY + backY * (i * 0.68f)
        val ghostCol = accent.copy(alpha = alpha)
        withTransform({ rotate(engine.dashDirX * 18f, Offset(gx, gy)) }) {
            // Trailing silhouette leg
            drawLine(ghostCol, Offset(gx, gy + u * 0.22f), Offset(gx + backX * 0.26f, gy + u * 0.62f), u * 0.18f, StrokeCap.Round)
            // Torso
            drawRoundRect(ghostCol, Offset(gx - u * 0.40f, gy - u * 0.20f), Size(u * 0.80f, u * 0.56f), CornerRadius(u * 0.22f))
            // Head silhouette
            drawCircle(ghostCol, radius = u * 0.48f, center = Offset(gx, gy - u * 0.50f))
        }
    }

    // Dash burst ring around hero
    drawCircle(
        color = accent.copy(alpha = 0.72f * dashRatio),
        radius = u * (0.98f + (1f - dashRatio) * 0.35f),
        center = Offset(cx, drawY - u * 0.12f),
        style = Stroke(width = 3.8f),
    )
}

/** Draws ground-projected rotating arcane glyph circle during casting/ability. */
internal fun DrawScope.drawHeroGroundAbilityCircle(
    cx: Float,
    groundY: Float,
    u: Float,
    worldTime: Float,
    slam: Float,
    cast: Float,
    color: Color,
) {
    val intensity = maxOf(slam, cast * 0.72f)
    if (intensity <= 0.04f) return
    val rx = u * (1.35f + (1f - intensity) * 0.95f)
    val ry = rx * 0.48f
    val rotDeg = worldTime * 115f

    withTransform({
        translate(cx, groundY)
        scale(1f, 0.48f, Offset.Zero)
        rotate(rotDeg, Offset.Zero)
    }) {
        drawCircle(color.copy(alpha = 0.18f * intensity), radius = rx, center = Offset.Zero)
        drawCircle(color.copy(alpha = 0.82f * intensity), radius = rx, center = Offset.Zero, style = Stroke(4.2f))
        drawCircle(Color.White.copy(alpha = 0.65f * intensity), radius = rx * 0.72f, center = Offset.Zero, style = Stroke(2.2f))
        for (i in 0 until 6) {
            val a = i * (PI.toFloat() / 3f)
            val p1 = Offset(cos(a) * rx, sin(a) * rx)
            val p2 = Offset(cos(a + PI.toFloat() * 2f / 3f) * rx, sin(a + PI.toFloat() * 2f / 3f) * rx)
            drawLine(color.copy(alpha = 0.55f * intensity), p1, p2, strokeWidth = 2.0f)
        }
    }
    // Keep ry unused warning away while documenting squash ratio
    if (ry < 0f) return
}

/** Renders melee tapered slash, ranged muzzle flash, cast hand orbs, and ability sky pillar. */
internal fun DrawScope.drawHeroActionVfx(
    engine: GameEngine,
    pose: HeroRigPose,
    drawX: Float,
    drawY: Float,
    groundY: Float,
    u: Float,
) {
    val actionColor = Color(engine.heroActionAccentHex)
    val abilityColor = Color(engine.hero.abilityColorHex)
    val atk = engine.playerAttackTimer.coerceIn(0f, 1f)
    val slam = engine.playerSlamAnim.coerceIn(0f, 1f)
    val recoil = engine.heroRecoilAnim.coerceIn(0f, 1f)
    val cast = engine.heroCastAnim.coerceIn(0f, 1f)

    // 1. MELEE tapered two-layer crescent slash arc OR piercing thrust streak for lances/drills
    if (engine.heroAction == HeroAction.MELEE && atk > 0.08f) {
        val primaryType = engine.weapons.firstOrNull()?.type
        val isThrust = primaryType == WeaponType.DRILL || primaryType == WeaponType.SPEAR || primaryType == WeaponType.ICE_LANCE
        if (isThrust) {
            val aim = engine.playerAttackAngle
            val ax = sin(aim)
            val ay = cos(aim) * 0.70f
            val tipDist = u * (1.25f + (1f - atk) * 1.10f)
            val p1 = Offset(drawX + ax * u * 0.45f, drawY - u * 0.14f + ay * u * 0.45f)
            val p2 = Offset(drawX + ax * tipDist, drawY - u * 0.14f + ay * tipDist)
            drawLine(actionColor.copy(alpha = atk * 0.85f), p1, p2, strokeWidth = (u * 0.24f * atk).coerceAtLeast(3.5f), cap = StrokeCap.Round)
            drawLine(Color.White.copy(alpha = atk * 0.92f), p1, p2, strokeWidth = (u * 0.09f * atk).coerceAtLeast(1.6f), cap = StrokeCap.Round)
        } else {
            val atkDeg = 180f - (engine.playerAttackAngle * 180f / PI.toFloat())
            val progress = 1f - atk
            val arcR = u * (1.58f + progress * 0.28f)
            val sweep = engine.heroSwingSign * (110f + sin(atk * PI.toFloat()) * 42f)
            val start = if (engine.heroSwingSign >= 0f) -145f else -35f
            withTransform({ rotate(atkDeg, Offset(drawX, drawY - u * 0.14f)) }) {
                drawArc(
                    color = actionColor.copy(alpha = atk * 0.85f),
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(drawX - arcR, drawY - u * 0.14f - arcR),
                    size = Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = (u * 0.30f * atk).coerceAtLeast(4f), cap = StrokeCap.Round),
                )
                drawArc(
                    color = Color.White.copy(alpha = atk * 0.90f),
                    startAngle = start,
                    sweepAngle = sweep * 0.92f,
                    useCenter = false,
                    topLeft = Offset(drawX - arcR, drawY - u * 0.14f - arcR),
                    size = Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = (u * 0.10f * atk).coerceAtLeast(1.8f), cap = StrokeCap.Round),
                )
            }
        }
    }

    // 2. SHOOT crisp starburst muzzle flash + shock puff
    val muzzle = pose.muzzlePos
    if (muzzle != null && recoil > 0.25f) {
        val mScale = recoil
        val mr = u * (0.42f * mScale)
        drawCircle(actionColor.copy(alpha = 0.55f * mScale), radius = mr * 1.35f, center = muzzle)
        val burst = Path().apply {
            for (k in 0 until 8) {
                val a = engine.playerAttackAngle + k * (PI.toFloat() / 4f)
                val rad = if (k % 2 == 0) mr * 1.65f else mr * 0.45f
                val px = muzzle.x + sin(a) * rad
                val py = muzzle.y + cos(a) * rad
                if (k == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(burst, Color.White.copy(alpha = 0.95f * mScale))
        drawCircle(
            color = Color.White.copy(alpha = 0.52f * mScale),
            radius = mr * (1.8f + (1f - mScale) * 1.2f),
            center = muzzle,
            style = Stroke(width = 2.0f),
        )
    }

    // 3. CAST & ABILITY glowing arcane hand orbs
    if (cast > 0.08f) {
        val orbCol = if (engine.heroAction == HeroAction.ABILITY) abilityColor else actionColor
        val orbR = u * (0.24f + sin(cast * PI.toFloat()) * 0.14f)
        listOfNotNull(pose.castOrbLeft, pose.castOrbRight).forEach { hand ->
            drawCircle(orbCol.copy(alpha = 0.45f * cast), radius = orbR * 1.6f, center = hand)
            drawCircle(orbCol.copy(alpha = 0.85f * cast), radius = orbR, center = hand)
            drawCircle(Color.White.copy(alpha = 0.92f * cast), radius = orbR * 0.46f, center = hand)
        }
    }

    // 4. ABILITY dramatic vertical sky-pillar & shock halo
    if (slam > 0.05f) {
        val pillarW = u * (1.15f + (1f - slam) * 0.65f)
        val pillarH = u * 7.2f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, abilityColor.copy(alpha = 0.46f * slam), Color.White.copy(alpha = 0.68f * slam)),
                startY = groundY - pillarH,
                endY = groundY,
            ),
            topLeft = Offset(drawX - pillarW / 2f, groundY - pillarH),
            size = Size(pillarW, pillarH),
        )
        drawCircle(
            color = abilityColor.copy(alpha = slam * 0.72f),
            radius = u * (1.28f + (1f - slam) * 1.25f),
            center = Offset(drawX, drawY - u * 0.16f),
            style = Stroke(width = 4.6f),
        )
    }
}
