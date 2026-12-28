package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Spring-damped articulated physics ragdoll for the surfer tree frog at Game Over.
 * Drives world body tumbling (gravity, rooftop/street bounce, friction, flattening settle)
 * plus 22 loose joint angles across waist, head, shoulders, elbows, wrists, hips, knees, and ankles.
 */
class FrogRagdoll {
    var active: Boolean = false
        private set

    // Center-of-mass world position & velocity (approx 1.40m above feet when upright)
    val comPos = Vec3()
    val vel = Vec3()
    var groundY: Float = 0f
        private set

    // World Euler angles (degrees) & angular velocity (deg/s)
    var rotX: Float = 0f
    var rotY: Float = 0f
    var rotZ: Float = 0f
    var angVelX: Float = 0f
    var angVelY: Float = 0f
    var angVelZ: Float = 0f

    // Joint angles (degrees) & velocities (deg/s)
    var waistTwist: Float = 0f; private var waistTwistV: Float = 0f
    var waistPitch: Float = 0f; private var waistPitchV: Float = 0f
    var waistRoll: Float = 0f; private var waistRollV: Float = 0f

    var headPitch: Float = 0f; private var headPitchV: Float = 0f
    var headYaw: Float = 0f; private var headYawV: Float = 0f
    var headRoll: Float = 0f; private var headRollV: Float = 0f

    // side index: 0 = right (-X in local frog space), 1 = left (+X in local frog space)
    val shX = FloatArray(2); private val shXV = FloatArray(2)
    val shZ = FloatArray(2); private val shZV = FloatArray(2)
    val elbowX = FloatArray(2); private val elbowXV = FloatArray(2)
    val wristX = FloatArray(2); private val wristXV = FloatArray(2)

    val hipX = FloatArray(2); private val hipXV = FloatArray(2)
    val hipZ = FloatArray(2); private val hipZV = FloatArray(2)
    val kneeX = FloatArray(2); private val kneeXV = FloatArray(2)
    val ankleX = FloatArray(2); private val ankleXV = FloatArray(2)

    var mouthOpen: Float = 1f
        private set

    // Non-zero for one frame when the ragdoll hits a roof/street hard (lets GameEngine spawn particles/sound)
    var lastImpactSpeed: Float = 0f
    var lastImpactX: Float = 0f
    var lastImpactY: Float = 0f
    var lastImpactZ: Float = 0f

    private var onGround: Boolean = false
    private var settleTimer: Float = 0f
    private var restingBack: Boolean = true
    private var prevVx: Float = 0f
    private var prevVy: Float = 0f
    private var prevVz: Float = 0f
    private val rng = Random(7731)

    companion object {
        const val COM_OFFSET_Y = 1.40f
        private const val GRAVITY = 38.0f
    }

    fun reset() {
        active = false
        onGround = false
        settleTimer = 0f
        lastImpactSpeed = 0f
        rotX = 0f; rotY = 0f; rotZ = 0f
        angVelX = 0f; angVelY = 0f; angVelZ = 0f
        waistTwist = 0f; waistTwistV = 0f
        waistPitch = 0f; waistPitchV = 0f
        waistRoll = 0f; waistRollV = 0f
        headPitch = 0f; headPitchV = 0f
        headYaw = 0f; headYawV = 0f
        headRoll = 0f; headRollV = 0f
        for (i in 0..1) {
            shX[i] = 0f; shXV[i] = 0f
            shZ[i] = 0f; shZV[i] = 0f
            elbowX[i] = 0f; elbowXV[i] = 0f
            wristX[i] = 0f; wristXV[i] = 0f
            hipX[i] = 0f; hipXV[i] = 0f
            hipZ[i] = 0f; hipZV[i] = 0f
            kneeX[i] = 0f; kneeXV[i] = 0f
            ankleX[i] = 0f; ankleXV[i] = 0f
        }
        mouthOpen = 0f
    }

    fun trigger(
        frogPos: Vec3,
        frogVel: Vec3,
        frogYawDeg: Float,
        currentGroundY: Float,
        reason: GameOverReason,
        strikeVx: Float = 0f,
        strikeVz: Float = 0f
    ) {
        active = true
        onGround = false
        settleTimer = 0f
        lastImpactSpeed = 0f
        groundY = currentGroundY
        mouthOpen = 1f

        comPos.set(frogPos.x, frogPos.y + COM_OFFSET_Y, frogPos.z)
        rotX = 0f
        rotY = frogYawDeg
        rotZ = 0f

        when (reason) {
            GameOverReason.EATEN_BY_BIRD -> {
                // Dramatic upward-backward launch & fast tumbling ragdoll from hawk strike!
                val dirLen = kotlin.math.sqrt(strikeVx * strikeVx + strikeVz * strikeVz)
                val nx = if (dirLen > 0.5f) strikeVx / dirLen else (rng.nextFloat() * 2f - 1f)
                val nz = if (dirLen > 0.5f) strikeVz / dirLen else (rng.nextFloat() * 2f - 1f)
                vel.set(
                    nx * 13.5f + (rng.nextFloat() - 0.5f) * 5f,
                    15.5f + rng.nextFloat() * 4.5f,
                    nz * 13.5f + (rng.nextFloat() - 0.5f) * 5f
                )
                angVelX = -(260f + rng.nextFloat() * 180f)
                angVelY = (if (rng.nextBoolean()) 1f else -1f) * (180f + rng.nextFloat() * 200f)
                angVelZ = (rng.nextFloat() - 0.5f) * 260f
                restingBack = true
                // Fling limbs wide in midair panic!
                for (i in 0..1) {
                    val s = if (i == 0) -1f else 1f
                    shX[i] = -70f + (rng.nextFloat() - 0.5f) * 40f
                    shXV[i] = (rng.nextFloat() - 0.5f) * 320f
                    shZ[i] = s * (55f + rng.nextFloat() * 35f)
                    shZV[i] = s * (160f + rng.nextFloat() * 120f)
                    elbowX[i] = -35f
                    elbowXV[i] = -(120f + rng.nextFloat() * 180f)
                    wristXV[i] = (rng.nextFloat() - 0.5f) * 280f
                    hipX[i] = -15f + (rng.nextFloat() - 0.5f) * 45f
                    hipXV[i] = (rng.nextFloat() - 0.5f) * 280f
                    hipZ[i] = s * (24f + rng.nextFloat() * 18f)
                    hipZV[i] = s * 110f
                    kneeX[i] = 35f + rng.nextFloat() * 40f
                    kneeXV[i] = (rng.nextFloat() - 0.5f) * 260f
                    ankleXV[i] = (rng.nextFloat() - 0.5f) * 200f
                }
                headPitchV = -280f
                headRollV = (rng.nextFloat() - 0.5f) * 320f
                waistPitchV = -220f
            }

            GameOverReason.FELL_TO_STREET -> {
                // Keep falling velocity and windmill helplessly toward the wet asphalt!
                vel.set(
                    frogVel.x * 0.55f + (rng.nextFloat() - 0.5f) * 3.5f,
                    frogVel.y.coerceAtMost(-4f),
                    frogVel.z * 0.55f + (rng.nextFloat() - 0.5f) * 3.5f
                )
                angVelX = (if (rng.nextBoolean()) 1f else -1f) * (150f + rng.nextFloat() * 140f)
                angVelY = (rng.nextFloat() - 0.5f) * 190f
                angVelZ = (rng.nextFloat() - 0.5f) * 170f
                restingBack = rng.nextBoolean()
                for (i in 0..1) {
                    val s = if (i == 0) -1f else 1f
                    shX[i] = -115f + rng.nextFloat() * 45f
                    shXV[i] = (if (i == 0) 1f else -1f) * (240f + rng.nextFloat() * 120f)
                    shZ[i] = s * (48f + rng.nextFloat() * 35f)
                    shZV[i] = s * 80f
                    elbowX[i] = -40f
                    elbowXV[i] = -140f
                    hipX[i] = -25f + (rng.nextFloat() - 0.5f) * 40f
                    hipXV[i] = (if (i == 0) -1f else 1f) * 220f
                    hipZ[i] = s * 22f
                    kneeX[i] = 45f
                    kneeXV[i] = 160f
                }
                headPitchV = -160f
                waistTwistV = (rng.nextFloat() - 0.5f) * 180f
            }

            else -> {
                // TIME_UP: hilarious exhausted collapse onto the rooftop!
                vel.set(frogVel.x * 0.25f, 2.2f, frogVel.z * 0.25f)
                restingBack = rng.nextBoolean()
                angVelX = if (restingBack) -145f else 155f
                angVelY = (rng.nextFloat() - 0.5f) * 70f
                angVelZ = (rng.nextFloat() - 0.5f) * 90f
                for (i in 0..1) {
                    val s = if (i == 0) -1f else 1f
                    shX[i] = -20f
                    shXV[i] = (rng.nextFloat() - 0.5f) * 140f
                    shZ[i] = s * (38f + rng.nextFloat() * 25f)
                    shZV[i] = s * 120f
                    elbowX[i] = -25f
                    elbowXV[i] = -60f
                    hipX[i] = -30f
                    hipXV[i] = 90f
                    hipZ[i] = s * 18f
                    kneeX[i] = 75f
                    kneeXV[i] = 180f
                }
                headRollV = (if (rng.nextBoolean()) 1f else -1f) * 170f
                waistPitchV = if (restingBack) -80f else 100f
            }
        }

        prevVx = vel.x
        prevVy = vel.y
        prevVz = vel.z
    }

    fun update(dt: Float, world: CityWorld) {
        if (!active) return
        lastImpactSpeed = 0f

        // Check building rooftop directly beneath ragdoll center of mass
        val under = world.findBuildingUnder(comPos.x, comPos.z, pad = 0.20f)
        val surfaceY = under?.height ?: CityWorld.STREET_Y
        groundY = surfaceY

        // Gravity & mild air drag
        vel.y -= GRAVITY * dt
        val airDrag = if (onGround) 0.1f else 0.35f
        vel.x *= (1f - airDrag * dt).coerceAtLeast(0f)
        vel.z *= (1f - airDrag * dt).coerceAtLeast(0f)

        comPos.x += vel.x * dt
        comPos.y += vel.y * dt
        comPos.z += vel.z * dt

        // Keep out of building sides lightly so he bounces off walls instead of tunneling inside
        for (i in 0 until world.playableBuildings.size) {
            val b = world.playableBuildings[i]
            if (comPos.y >= b.height - 0.05f) continue
            val expandX = b.halfW + 0.55f
            val expandZ = b.halfD + 0.55f
            if (comPos.x > b.centerX - expandX && comPos.x < b.centerX + expandX &&
                comPos.z > b.centerZ - expandZ && comPos.z < b.centerZ + expandZ
            ) {
                val penL = comPos.x - (b.centerX - expandX)
                val penR = (b.centerX + expandX) - comPos.x
                val penB = comPos.z - (b.centerZ - expandZ)
                val penF = (b.centerZ + expandZ) - comPos.z
                val minP = minOf(penL, penR, penB, penF)
                when (minP) {
                    penL -> { comPos.x = b.centerX - expandX; vel.x = -abs(vel.x) * 0.45f }
                    penR -> { comPos.x = b.centerX + expandX; vel.x = abs(vel.x) * 0.45f }
                    penB -> { comPos.z = b.centerZ - expandZ; vel.z = -abs(vel.z) * 0.45f }
                    else -> { comPos.z = b.centerZ + expandZ; vel.z = abs(vel.z) * 0.45f }
                }
                angVelY += (rng.nextFloat() - 0.5f) * 180f
                kickJoints(140f)
            }
        }

        // Dynamic body thickness above surface: taller while upright, sleek flat (~0.38m) once sprawled
        val uprightFactor = abs(cos(rotX * MathUtil.DEG_TO_RAD) * cos(rotZ * MathUtil.DEG_TO_RAD))
        val effectiveRadius = 0.36f + 0.50f * uprightFactor

        onGround = false
        if (comPos.y - effectiveRadius <= surfaceY) {
            val impact = -vel.y
            comPos.y = surfaceY + effectiveRadius
            onGround = true

            if (impact > 4.2f) {
                vel.y = impact * 0.36f
                vel.x *= 0.66f
                vel.z *= 0.66f
                // Tumble torque from ground slap!
                angVelX *= 0.52f
                angVelY *= 0.60f
                angVelZ *= 0.52f
                angVelX += (rng.nextFloat() - 0.5f) * (impact * 9f).coerceAtMost(140f)
                angVelZ += (rng.nextFloat() - 0.5f) * (impact * 8f).coerceAtMost(120f)
                kickJoints((impact * 18f).coerceAtMost(290f))
                lastImpactSpeed = impact
                lastImpactX = comPos.x
                lastImpactY = surfaceY + 0.1f
                lastImpactZ = comPos.z
            } else {
                vel.y = 0f
                val groundFriction = (1f - 5.2f * dt).coerceAtLeast(0f)
                vel.x *= groundFriction
                vel.z *= groundFriction
                settleTimer += dt
            }
        }

        // Angular integration & flattening onto back/stomach once on the surface
        rotX += angVelX * dt
        rotY += angVelY * dt
        rotZ += angVelZ * dt

        if (onGround) {
            val targetFlatX = if (restingBack) -88f else 88f
            // Wrap rotX into -180..180 for shortest settle pull
            val normX = MathUtil.normalizeAngleDeg(rotX)
            val chosenTarget = if (abs(normX - 88f) < abs(normX + 88f)) 88f else -88f
            rotX = normX
            val errX = chosenTarget - rotX
            angVelX += errX * 14f * dt
            angVelX *= (1f - 5.8f * dt).coerceAtLeast(0f)

            val normZ = MathUtil.normalizeAngleDeg(rotZ)
            rotZ = normZ
            angVelZ += (0f - rotZ) * 11f * dt
            angVelZ *= (1f - 5.8f * dt).coerceAtLeast(0f)

            angVelY *= (1f - 4.8f * dt).coerceAtLeast(0f)
            // Blend slowly toward a slightly relaxed startled jaw when lying still
            mouthOpen = MathUtil.smoothDamp(mouthOpen, 0.55f, 1.5f, dt)
        } else {
            val airAngDamp = (1f - 0.45f * dt).coerceAtLeast(0f)
            angVelX *= airAngDamp
            angVelY *= airAngDamp
            angVelZ *= airAngDamp
        }

        // Linear acceleration impulse creates authentic limp inertial lag across all limbs!
        val ax = ((vel.x - prevVx) / dt).coerceIn(-60f, 60f)
        val ay = ((vel.y - prevVy) / dt).coerceIn(-60f, 60f)
        val az = ((vel.z - prevVz) / dt).coerceIn(-60f, 60f)
        prevVx = vel.x; prevVy = vel.y; prevVz = vel.z

        val inertialKick = (kotlin.math.sqrt(ax * ax + az * az) + abs(ay) * 0.6f).coerceAtMost(45f)
        val stiff = if (onGround) 5.5f else 1.4f
        val damp = if (onGround) 4.4f else 1.9f

        // Floppy sprawled target pose varies slightly by side for natural cartoon-realistic ragdoll!
        val rSign = if (restingBack) 1f else -1f
        waistTwistV += (rSign * 14f - waistTwist) * stiff * dt
        waistPitchV += (rSign * 10f - waistPitch) * stiff * dt + (if (!onGround) -ay * 1.4f * dt else 0f)
        waistRollV += (-rotZ * 0.25f - waistRoll) * stiff * dt

        headPitchV += (rSign * -18f - headPitch) * (stiff * 0.9f) * dt + (if (!onGround) ay * 2.1f * dt else 0f)
        headYawV += (rSign * 26f - headYaw) * (stiff * 0.8f) * dt
        headRollV += (rSign * 20f - headRoll) * (stiff * 0.8f) * dt

        waistTwistV *= (1f - damp * dt).coerceAtLeast(0f)
        waistPitchV *= (1f - damp * dt).coerceAtLeast(0f)
        waistRollV *= (1f - damp * dt).coerceAtLeast(0f)
        headPitchV *= (1f - damp * dt).coerceAtLeast(0f)
        headYawV *= (1f - damp * dt).coerceAtLeast(0f)
        headRollV *= (1f - damp * dt).coerceAtLeast(0f)

        waistTwist = clampSpring(waistTwist + waistTwistV * dt, -40f, 40f) { waistTwistV = -waistTwistV * 0.3f }
        waistPitch = clampSpring(waistPitch + waistPitchV * dt, -35f, 42f) { waistPitchV = -waistPitchV * 0.3f }
        waistRoll = clampSpring(waistRoll + waistRollV * dt, -28f, 28f) { waistRollV = -waistRollV * 0.3f }
        headPitch = clampSpring(headPitch + headPitchV * dt, -42f, 45f) { headPitchV = -headPitchV * 0.35f }
        headYaw = clampSpring(headYaw + headYawV * dt, -52f, 52f) { headYawV = -headYawV * 0.35f }
        headRoll = clampSpring(headRoll + headRollV * dt, -42f, 42f) { headRollV = -headRollV * 0.35f }

        // Integrate both arms & legs with natural sprawled floppy asymmetry
        val armTargetX = floatArrayOf(if (restingBack) -24f else -145f, if (restingBack) -10f else -125f)
        val armTargetZ = floatArrayOf(-82f, 96f)
        val elbowTarget = floatArrayOf(-38f, -64f)
        val hipTargetX = floatArrayOf(if (restingBack) 8f else -18f, if (restingBack) -18f else 6f)
        val hipTargetZ = floatArrayOf(-28f, 36f)
        val kneeTarget = floatArrayOf(28f, 58f)

        for (i in 0..1) {
            val s = if (i == 0) -1f else 1f
            // Subtle wind/flail tremor only while tumbling in midair
            val flail = if (!onGround) sin((settleTimer + rotX * 0.03f) * 6f + i * PI.toFloat()) * inertialKick * 2.5f else 0f

            shXV[i] += ((armTargetX[i] - shX[i]) * stiff + flail) * dt
            shZV[i] += ((armTargetZ[i] - shZ[i]) * stiff) * dt
            elbowXV[i] += ((elbowTarget[i] - elbowX[i]) * (stiff * 0.9f) + flail * 0.9f) * dt
            wristXV[i] += ((-8f * s - wristX[i]) * stiff + flail * 0.7f) * dt

            hipXV[i] += ((hipTargetX[i] - hipX[i]) * stiff - flail * 0.8f) * dt
            hipZV[i] += ((hipTargetZ[i] - hipZ[i]) * stiff) * dt
            kneeXV[i] += ((kneeTarget[i] - kneeX[i]) * (stiff * 0.95f) + abs(flail) * 0.5f) * dt
            ankleXV[i] += ((18f - ankleX[i]) * stiff) * dt

            val dFactor = (1f - damp * dt).coerceAtLeast(0f)
            shXV[i] *= dFactor; shZV[i] *= dFactor; elbowXV[i] *= dFactor; wristXV[i] *= dFactor
            hipXV[i] *= dFactor; hipZV[i] *= dFactor; kneeXV[i] *= dFactor; ankleXV[i] *= dFactor

            shX[i] = clampSpring(shX[i] + shXV[i] * dt, -170f, 75f) { shXV[i] = -shXV[i] * 0.35f }
            shZ[i] = if (i == 0) {
                clampSpring(shZ[i] + shZV[i] * dt, -145f, -5f) { shZV[i] = -shZV[i] * 0.35f }
            } else {
                clampSpring(shZ[i] + shZV[i] * dt, 5f, 145f) { shZV[i] = -shZV[i] * 0.35f }
            }
            elbowX[i] = clampSpring(elbowX[i] + elbowXV[i] * dt, -132f, 8f) { elbowXV[i] = -elbowXV[i] * 0.35f }
            wristX[i] = clampSpring(wristX[i] + wristXV[i] * dt, -65f, 65f) { wristXV[i] = -wristXV[i] * 0.35f }

            hipX[i] = clampSpring(hipX[i] + hipXV[i] * dt, -110f, 55f) { hipXV[i] = -hipXV[i] * 0.35f }
            hipZ[i] = if (i == 0) {
                clampSpring(hipZ[i] + hipZV[i] * dt, -68f, 4f) { hipZV[i] = -hipZV[i] * 0.35f }
            } else {
                clampSpring(hipZ[i] + hipZV[i] * dt, -4f, 68f) { hipZV[i] = -hipZV[i] * 0.35f }
            }
            kneeX[i] = clampSpring(kneeX[i] + kneeXV[i] * dt, 0f, 138f) { kneeXV[i] = -kneeXV[i] * 0.35f }
            ankleX[i] = clampSpring(ankleX[i] + ankleXV[i] * dt, -38f, 58f) { ankleXV[i] = -ankleXV[i] * 0.35f }
        }
    }

    private fun kickJoints(strength: Float) {
        waistTwistV += (rng.nextFloat() - 0.5f) * strength
        waistPitchV += (rng.nextFloat() - 0.5f) * strength
        waistRollV += (rng.nextFloat() - 0.5f) * strength * 0.8f
        headPitchV += (rng.nextFloat() - 0.5f) * strength * 1.1f
        headYawV += (rng.nextFloat() - 0.5f) * strength * 1.1f
        headRollV += (rng.nextFloat() - 0.5f) * strength * 1.1f
        for (i in 0..1) {
            shXV[i] += (rng.nextFloat() - 0.5f) * strength * 1.6f
            shZV[i] += (rng.nextFloat() - 0.5f) * strength * 1.3f
            elbowXV[i] += -rng.nextFloat() * strength * 1.4f
            wristXV[i] += (rng.nextFloat() - 0.5f) * strength * 1.5f
            hipXV[i] += (rng.nextFloat() - 0.5f) * strength * 1.3f
            hipZV[i] += (rng.nextFloat() - 0.5f) * strength * 0.9f
            kneeXV[i] += rng.nextFloat() * strength * 1.5f
            ankleXV[i] += (rng.nextFloat() - 0.5f) * strength
        }
    }

    private inline fun clampSpring(value: Float, minVal: Float, maxVal: Float, onBounce: () -> Unit): Float {
        return when {
            value < minVal -> { onBounce(); minVal }
            value > maxVal -> { onBounce(); maxVal }
            else -> value
        }
    }
}
