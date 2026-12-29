package com.example.game

import android.opengl.GLES20
import android.opengl.Matrix
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Renders the sleek, articulated bipedal reptile hero (6 unlockable species) with:
 * - Full hierarchical joint articulation (pelvis -> torso -> head -> jaw, tail, shoulder/elbow/wrist, hip/knee/ankle)
 * - Wearable wardrobe cosmetics: 5 outfits, 6 shorts, 6 hats, 5 gloves, 5 shoes
 * - In-run hardware visuals: Rocket Boots thruster pods
 * - 14 distinct multi-axis midair flip & stunt tricks
 * - Lead-by-mouth Superman tongue-grapple flying pose
 * - Physics ragdoll rendering on Game Over
 */
class FrogRenderer(
    private val sphereMesh: Mesh,
    private val boxMesh: Mesh,
    private val cylMesh: Mesh,
    private val discMesh: Mesh
) {
    private val rootMat = FloatArray(16)
    private val pelvisMat = FloatArray(16)
    private val torsoMat = FloatArray(16)
    private val headMat = FloatArray(16)
    private val hipFrame = FloatArray(16)
    private val kneeFrame = FloatArray(16)
    private val footFrame = FloatArray(16)
    private val shoulderFrame = FloatArray(16)
    private val elbowFrame = FloatArray(16)
    private val wristFrame = FloatArray(16)
    private val partMat = FloatArray(16)
    private val mvpMat = FloatArray(16)

    // Active species skin palette (updated per frame with zero allocations)
    private var limeR = 0.66f; private var limeG = 0.85f; private var limeB = 0.14f
    private var limeShadeR = 0.45f; private var limeShadeG = 0.67f; private var limeShadeB = 0.10f
    private var creamR = 0.90f; private var creamG = 0.89f; private var creamB = 0.72f
    private var skyBlueR = 0.18f; private var skyBlueG = 0.56f; private var skyBlueB = 0.94f
    private var royalBlueR = 0.08f; private var royalBlueG = 0.24f; private var royalBlueB = 0.86f
    private var orangeTipR = 1.0f; private var orangeTipG = 0.30f; private var orangeTipB = 0.03f
    private var orangePalmR = 1.0f; private var orangePalmG = 0.56f; private var orangePalmB = 0.08f
    private var eyeOuterR = 1.0f; private var eyeOuterG = 0.30f; private var eyeOuterB = 0.04f
    private var eyeInnerR = 1.0f; private var eyeInnerG = 0.58f; private var eyeInnerB = 0.06f
    private var spikeR = 1.0f; private var spikeG = 0.48f; private var spikeB = 0.10f
    private val vestR = 0.94f; private val vestG = 0.30f; private val vestB = 0.10f
    private val mouthDarkR = 0.36f; private val mouthDarkG = 0.06f; private val mouthDarkB = 0.10f
    private val tongueR = 0.94f; private val tongueG = 0.38f; private val tongueB = 0.54f
    private val trimDarkR = 0.09f; private val trimDarkG = 0.10f; private val trimDarkB = 0.13f
    private val braceletR = 0.26f; private val braceletG = 0.17f; private val braceletB = 0.11f

    private fun applySpeciesPalette(species: ReptileCharacter) {
        when (species) {
            ReptileCharacter.TREE_FROG -> {
                limeR = 0.66f; limeG = 0.85f; limeB = 0.14f
                limeShadeR = 0.45f; limeShadeG = 0.67f; limeShadeB = 0.10f
                creamR = 0.90f; creamG = 0.89f; creamB = 0.72f
                skyBlueR = 0.18f; skyBlueG = 0.56f; skyBlueB = 0.94f
                royalBlueR = 0.08f; royalBlueG = 0.24f; royalBlueB = 0.86f
                orangeTipR = 1.0f; orangeTipG = 0.30f; orangeTipB = 0.03f
                orangePalmR = 1.0f; orangePalmG = 0.56f; orangePalmB = 0.08f
                eyeOuterR = 1.0f; eyeOuterG = 0.30f; eyeOuterB = 0.04f
                eyeInnerR = 1.0f; eyeInnerG = 0.58f; eyeInnerB = 0.06f
                spikeR = 0.98f; spikeG = 0.64f; spikeB = 0.12f
            }
            ReptileCharacter.CHAMELEON -> {
                limeR = 0.10f; limeG = 0.84f; limeB = 0.70f
                limeShadeR = 0.06f; limeShadeG = 0.58f; limeShadeB = 0.54f
                creamR = 0.82f; creamG = 0.96f; creamB = 0.86f
                skyBlueR = 0.90f; skyBlueG = 0.20f; skyBlueB = 0.62f
                royalBlueR = 0.12f; royalBlueG = 0.44f; royalBlueB = 0.62f
                orangeTipR = 0.98f; orangeTipG = 0.78f; orangeTipB = 0.16f
                orangePalmR = 0.14f; orangePalmG = 0.70f; orangePalmB = 0.60f
                eyeOuterR = 0.98f; eyeOuterG = 0.82f; eyeOuterB = 0.16f
                eyeInnerR = 1.0f; eyeInnerG = 0.94f; eyeInnerB = 0.42f
                spikeR = 0.95f; spikeG = 0.26f; spikeB = 0.66f
            }
            ReptileCharacter.IGUANA -> {
                limeR = 0.16f; limeG = 0.74f; limeB = 0.30f
                limeShadeR = 0.10f; limeShadeG = 0.52f; limeShadeB = 0.20f
                creamR = 0.74f; creamG = 0.90f; creamB = 0.58f
                skyBlueR = 0.14f; skyBlueG = 0.60f; skyBlueB = 0.26f
                royalBlueR = 0.08f; royalBlueG = 0.42f; royalBlueB = 0.18f
                orangeTipR = 0.94f; orangeTipG = 0.44f; orangeTipB = 0.10f
                orangePalmR = 0.24f; orangePalmG = 0.66f; orangePalmB = 0.28f
                eyeOuterR = 0.96f; eyeOuterG = 0.62f; eyeOuterB = 0.12f
                eyeInnerR = 1.0f; eyeInnerG = 0.84f; eyeInnerB = 0.24f
                spikeR = 0.98f; spikeG = 0.46f; spikeB = 0.10f
            }
            ReptileCharacter.GATOR -> {
                limeR = 0.32f; limeG = 0.50f; limeB = 0.20f
                limeShadeR = 0.20f; limeShadeG = 0.34f; limeShadeB = 0.13f
                creamR = 0.88f; creamG = 0.84f; creamB = 0.58f
                skyBlueR = 0.24f; skyBlueG = 0.40f; skyBlueB = 0.16f
                royalBlueR = 0.18f; royalBlueG = 0.30f; royalBlueB = 0.12f
                orangeTipR = 0.90f; orangeTipG = 0.86f; orangeTipB = 0.72f
                orangePalmR = 0.28f; orangePalmG = 0.44f; orangePalmB = 0.18f
                eyeOuterR = 0.96f; eyeOuterG = 0.76f; eyeOuterB = 0.14f
                eyeInnerR = 1.0f; eyeInnerG = 0.92f; eyeInnerB = 0.30f
                spikeR = 0.18f; spikeG = 0.28f; spikeB = 0.11f
            }
            ReptileCharacter.KOMODO -> {
                limeR = 0.38f; limeG = 0.42f; limeB = 0.48f
                limeShadeR = 0.22f; limeShadeG = 0.25f; limeShadeB = 0.30f
                creamR = 0.68f; creamG = 0.62f; creamB = 0.52f
                skyBlueR = 0.46f; skyBlueG = 0.36f; skyBlueB = 0.26f
                royalBlueR = 0.24f; royalBlueG = 0.26f; royalBlueB = 0.32f
                orangeTipR = 0.88f; orangeTipG = 0.82f; orangeTipB = 0.70f
                orangePalmR = 0.30f; orangePalmG = 0.33f; orangePalmB = 0.38f
                eyeOuterR = 0.96f; eyeOuterG = 0.66f; eyeOuterB = 0.10f
                eyeInnerR = 1.0f; eyeInnerG = 0.86f; eyeInnerB = 0.24f
                spikeR = 0.66f; spikeG = 0.46f; spikeB = 0.22f
            }
            ReptileCharacter.FRILLED_DRAGON -> {
                limeR = 0.86f; limeG = 0.20f; limeB = 0.14f
                limeShadeR = 0.60f; limeShadeG = 0.11f; limeShadeB = 0.09f
                creamR = 0.96f; creamG = 0.78f; creamB = 0.34f
                skyBlueR = 0.94f; skyBlueG = 0.42f; skyBlueB = 0.12f
                royalBlueR = 0.54f; royalBlueG = 0.10f; royalBlueB = 0.08f
                orangeTipR = 1.0f; orangeTipG = 0.84f; orangeTipB = 0.22f
                orangePalmR = 0.88f; orangePalmG = 0.28f; orangePalmB = 0.14f
                eyeOuterR = 1.0f; eyeOuterG = 0.82f; eyeOuterB = 0.12f
                eyeInnerR = 1.0f; eyeInnerG = 0.96f; eyeInnerB = 0.48f
                spikeR = 1.0f; spikeG = 0.82f; spikeB = 0.20f
            }
        }
    }

    companion object {
        private const val WAIST_PIVOT_Y = 1.08f
        private const val HEAD_PIVOT_Y = 1.24f
        private const val HEAD_PIVOT_Z = 0.04f
    }

    fun drawFrog(
        engine: GameEngine,
        vpMatrix: FloatArray,
        litShader: LitShader,
        emissiveShader: EmissiveShader
    ) {
        val ragdoll = engine.ragdoll
        val loadout = engine.loadout
        val shadowX = if (ragdoll.active) ragdoll.comPos.x else engine.frogPos.x
        val shadowZ = if (ragdoll.active) ragdoll.comPos.z else engine.frogPos.z
        val shadowRefY = if (ragdoll.active) ragdoll.comPos.y - 0.5f else engine.frogPos.y
        val shadowFloorY = if (ragdoll.active) ragdoll.groundY else engine.groundY
        val heightAboveGround = (shadowRefY - shadowFloorY).coerceAtLeast(0f)

        if ((shadowFloorY > CityWorld.STREET_Y + 0.1f || ragdoll.active) && heightAboveGround < 34f) {
            GLES20.glUseProgram(emissiveShader.program)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            val baseScale = if (ragdoll.active) 1.38f else 1.02f
            val shadowScale = (baseScale - heightAboveGround * 0.02f).coerceIn(0.40f, baseScale)
            val shadowAlpha = (0.48f - heightAboveGround * 0.013f).coerceIn(0.08f, 0.48f)
            Matrix.setIdentityM(partMat, 0)
            Matrix.translateM(partMat, 0, shadowX, shadowFloorY + 0.05f, shadowZ)
            Matrix.scaleM(partMat, 0, shadowScale, 1f, if (ragdoll.active) shadowScale * 1.15f else shadowScale)
            Matrix.multiplyMM(mvpMat, 0, vpMatrix, 0, partMat, 0)
            GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMat, 0)
            GLES20.glUniform3f(emissiveShader.uColor, 0.02f, 0.03f, 0.08f)
            GLES20.glUniform1f(emissiveShader.uAlpha, shadowAlpha)
            GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
            discMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 2f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.58f)
        GLES20.glUniform3f(litShader.uRimColor, 0.96f, 0.88f, 0.52f)
        GLES20.glUniform1f(litShader.uSpecStrength, 0.48f)
        GLES20.glUniform1f(litShader.uFogDensity, engine.fogDensity)
        GLES20.glUniform3f(litShader.uFogColor, engine.fogColorR, engine.fogColorG, engine.fogColorB)
        GLES20.glUniform1f(litShader.uLightning, engine.lightningFlash)
        GLES20.glUniform1f(litShader.uWetness, engine.rainIntensity)

        val species = engine.selectedReptile
        applySpeciesPalette(species)

        if (ragdoll.active) {
            drawRagdollPose(ragdoll, loadout, species, engine, vpMatrix, litShader)
        } else {
            drawActivePose(engine, loadout, species, vpMatrix, litShader)
        }

        GLES20.glUniform1f(litShader.uPatternMode, 0f)
    }

    private fun drawRagdollPose(
        r: FrogRagdoll,
        loadout: Loadout,
        species: ReptileCharacter,
        engine: GameEngine,
        vpMatrix: FloatArray,
        litShader: LitShader
    ) {
        Matrix.setIdentityM(rootMat, 0)
        Matrix.translateM(rootMat, 0, r.comPos.x, r.comPos.y, r.comPos.z)
        Matrix.rotateM(rootMat, 0, r.rotY, 0f, 1f, 0f)
        Matrix.rotateM(rootMat, 0, r.rotX, 1f, 0f, 0f)
        Matrix.rotateM(rootMat, 0, r.rotZ, 0f, 0f, 1f)
        Matrix.translateM(rootMat, 0, 0f, -FrogRagdoll.COM_OFFSET_Y, 0f)

        System.arraycopy(rootMat, 0, pelvisMat, 0, 16)
        Matrix.translateM(torsoMat, 0, pelvisMat, 0, 0f, WAIST_PIVOT_Y, 0f)
        Matrix.rotateM(torsoMat, 0, r.waistTwist, 0f, 1f, 0f)
        Matrix.rotateM(torsoMat, 0, r.waistPitch, 1f, 0f, 0f)
        Matrix.rotateM(torsoMat, 0, r.waistRoll, 0f, 0f, 1f)

        Matrix.translateM(headMat, 0, torsoMat, 0, 0f, HEAD_PIVOT_Y, HEAD_PIVOT_Z)
        Matrix.rotateM(headMat, 0, r.headYaw, 0f, 1f, 0f)
        Matrix.rotateM(headMat, 0, r.headPitch, 1f, 0f, 0f)
        Matrix.rotateM(headMat, 0, r.headRoll, 0f, 0f, 1f)

        drawPelvisShorts(vpMatrix, litShader, loadout.shortsId)
        drawSpeciesTail(vpMatrix, litShader, species, wagPhase = engine.elapsedTime * 3.5f, wagAmp = 0.25f)
        drawTorsoAndOutfit(vpMatrix, litShader, loadout.outfitId, species, engine.getScarfWave())
        drawSleekHead(vpMatrix, litShader, r.mouthOpen, loadout.hatId, species, engine.getScarfWave())

        for (i in 0..1) {
            val s = if (i == 0) -1f else 1f
            drawGeckoLeg(
                vpMatrix, litShader,
                hipX = s * 0.18f, hipY = 0.88f, hipZ = -0.02f,
                thighAngleX = r.hipX[i], thighAngleZ = r.hipZ[i],
                calfAngleX = r.kneeX[i], ankleAngleX = r.ankleX[i],
                sideSign = s, shortsId = loadout.shortsId, shoesId = loadout.shoesId, hasRocketBoots = engine.rocketBootsStacks > 0
            )
            drawGeckoArm(
                vpMatrix, litShader,
                shX = s * 0.36f, shY = 0.96f, shZ = 0.02f,
                shRotX = r.shX[i], shRotZ = r.shZ[i],
                elbowRotX = r.elbowX[i], wristRotX = r.wristX[i],
                sideSign = s, hasBracelet = (i == 1), glovesId = loadout.glovesId
            )
        }
    }

    private fun drawActivePose(
        engine: GameEngine,
        loadout: Loadout,
        species: ReptileCharacter,
        vpMatrix: FloatArray,
        litShader: LitShader
    ) {
        val pos = engine.frogPos
        val hSpeed = sqrt(engine.frogVel.x * engine.frogVel.x + engine.frogVel.z * engine.frogVel.z)
        val isWallClimb = engine.isOnWall && engine.wallMode == WallMode.WALL_CLIMB
        val isWallRun = engine.isOnWall && engine.wallMode == WallMode.WALL_RUN
        val isWallSlide = engine.isOnWall && engine.wallMode == WallMode.WALL_SLIDE
        val isRunning = hSpeed > 0.8f && engine.isGrounded
        val isFlipping = engine.airFlipAngle > 0.5f
        val airborne = !engine.isGrounded && !engine.isOnWall
        val isGrappling = engine.isTongueActive
        val isMouthFlight = isGrappling && engine.tongueLatched

        val runPhase = engine.runCycle
        val runSin = if (isRunning || isWallRun || isWallClimb) sin(runPhase) else 0f
        val runCos = if (isRunning || isWallRun || isWallClimb) cos(runPhase) else 0f
        val strideAmp = when {
            isWallRun -> 1.12f
            isWallClimb -> 1.0f
            isRunning -> (hSpeed / 14.0f).coerceIn(0.45f, 1.25f)
            else -> 0f
        }
        val breath = sin(engine.idleBreathPhase)

        val isLandingCrouch = engine.isGrounded && engine.landingPoseTimer > 0f && !isRunning
        val landAmt = (engine.landingPoseTimer / 0.24f).coerceIn(0f, 1f)
        val vy = engine.frogVel.y

        val squashY = engine.squashY
        val squashXZ = 1f / sqrt(squashY.coerceAtLeast(0.55f))
        val bobY = when {
            isMouthFlight -> 0f
            isLandingCrouch -> -0.34f * landAmt
            isRunning || isWallRun -> abs(runSin) * 0.24f * strideAmp - 0.04f
            isWallClimb -> abs(runSin) * 0.14f
            airborne -> 0f
            else -> breath * 0.032f
        }

        val pelvisTwist = when {
            isMouthFlight -> 0f
            isLandingCrouch -> 10f * landAmt
            isRunning || isWallRun -> runSin * 13f * strideAmp
            isWallClimb -> runSin * 10f
            else -> 0f
        }
        val pelvisRoll = when {
            isMouthFlight -> 0f
            isRunning || isWallRun -> runSin * 5.5f * strideAmp
            isWallClimb -> -runSin * 7f
            else -> breath * 0.8f
        }
        val waistTwist = when {
            isMouthFlight -> 0f
            isLandingCrouch -> -14f * landAmt
            isRunning || isWallRun -> -runSin * 22f * strideAmp
            isWallClimb -> -runSin * 14f
            isGrappling -> 0f
            isWallSlide -> 14f
            else -> sin(engine.idleBreathPhase * 0.45f) * 3.5f
        }
        val waistPitch = when {
            isMouthFlight -> 4f
            isLandingCrouch -> 26f * landAmt
            isRunning || isWallRun -> 5f + abs(runCos) * 4.5f * strideAmp
            isGrappling -> 10f
            isFlipping -> 20f
            airborne && vy > 10f -> -10f
            airborne && vy > 2f -> -5f
            airborne && vy > -10f -> 4f
            airborne -> 14f
            else -> breath * 1.8f
        }
        val waistRoll = when {
            isMouthFlight -> 0f
            isRunning || isWallRun -> -runSin * 4.0f * strideAmp
            else -> 0f
        }

        val headYaw = when {
            isMouthFlight -> 0f
            isRunning || isWallRun -> runSin * 13f * strideAmp
            isWallClimb -> runSin * 6f
            isWallSlide -> -18f
            else -> sin(engine.idleBreathPhase * 0.35f) * 8.5f
        }
        val headPitch = when {
            isMouthFlight -> -62f // Look straight forward past his outstretched tongue!
            isLandingCrouch -> -18f * landAmt
            isGrappling -> -22f
            isWallClimb -> -24f
            isFlipping -> 16f
            airborne && vy > 6f -> -16f
            airborne && vy > -2f -> -4f
            airborne && vy > -10f -> 10f
            airborne -> 18f
            isRunning || isWallRun -> -6f - abs(runSin) * 5.5f * strideAmp
            else -> breath * -2.2f
        }
        val headRoll = when {
            isMouthFlight -> 0f
            isRunning || isWallRun -> -runSin * 2.5f * strideAmp
            else -> sin(engine.idleBreathPhase * 0.25f) * 2.5f
        }

        val activeTrick = engine.activeTrick
        val trickProgress = if (isFlipping) {
            (1f - engine.airFlipAngle / engine.airFlipTotalAngle.coerceAtLeast(1f)).coerceIn(0f, 1f)
        } else 0f
        val trickPoseBlend = if (isFlipping) sin(trickProgress * PI.toFloat()).coerceIn(0f, 1f) else 0f

        // Build hierarchical world-space root matrix
        Matrix.setIdentityM(rootMat, 0)
        Matrix.translateM(rootMat, 0, pos.x, pos.y + bobY, pos.z)
        Matrix.rotateM(rootMat, 0, engine.frogYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(rootMat, 0, engine.bodyBank, 0f, 0f, 1f)

        if (isMouthFlight) {
            // LEAD BY MOUTH: pitch body horizontal/upward straight behind his tongue trajectory!
            Matrix.translateM(rootMat, 0, 0f, 1.85f, 0f)
            Matrix.rotateM(rootMat, 0, engine.grapplePitchDeg, 1f, 0f, 0f)
            Matrix.translateM(rootMat, 0, 0f, -1.85f, 0f)
        } else if (isFlipping) {
            val a = engine.airFlipAngle
            Matrix.translateM(rootMat, 0, 0f, 1.45f, 0f)
            when (activeTrick) {
                AirTrick.FRONT_FLIP, AirTrick.DOUBLE_FRONT, AirTrick.CANNONBALL -> {
                    Matrix.rotateM(rootMat, 0, a, 1f, 0f, 0f)
                }
                AirTrick.BACKFLIP, AirTrick.MOONSAULT -> {
                    Matrix.rotateM(rootMat, 0, -a, 1f, 0f, 0f)
                }
                AirTrick.SPIN_360, AirTrick.AERIAL_SPLITS -> {
                    Matrix.rotateM(rootMat, 0, a, 0f, 1f, 0f)
                }
                AirTrick.BARREL_ROLL -> {
                    Matrix.rotateM(rootMat, 0, 68f * trickPoseBlend, 1f, 0f, 0f)
                    Matrix.rotateM(rootMat, 0, a, 0f, 0f, 1f)
                }
                AirTrick.SIDE_FLIP, AirTrick.STARFISH_FLIP -> {
                    Matrix.rotateM(rootMat, 0, a, 0f, 0f, 1f)
                }
                AirTrick.CORKSCREW_720 -> {
                    Matrix.rotateM(rootMat, 0, a * 0.5f, 1f, 0f, 0f)
                    Matrix.rotateM(rootMat, 0, a, 0f, 1f, 0f)
                    Matrix.rotateM(rootMat, 0, 28f * trickPoseBlend, 0f, 0f, 1f)
                }
                AirTrick.HELIX_TWIST -> {
                    Matrix.rotateM(rootMat, 0, a * 0.5f, 0f, 0f, 1f)
                    Matrix.rotateM(rootMat, 0, a, 0f, 1f, 0f)
                }
                AirTrick.SUPERMAN_DIVE -> {
                    Matrix.rotateM(rootMat, 0, 74f * trickPoseBlend, 1f, 0f, 0f)
                    Matrix.rotateM(rootMat, 0, a * 0.5f * trickPoseBlend, 0f, 0f, 1f)
                }
                AirTrick.NINJA_KICK -> {
                    Matrix.rotateM(rootMat, 0, a, 0f, 1f, 0f)
                    Matrix.rotateM(rootMat, 0, -24f * trickPoseBlend, 0f, 0f, 1f)
                }
            }
            Matrix.translateM(rootMat, 0, 0f, -1.45f, 0f)
        }

        if (!isMouthFlight) {
            Matrix.rotateM(rootMat, 0, engine.bodyLean, 1f, 0f, 0f)
        }
        Matrix.scaleM(rootMat, 0, squashXZ, squashY, squashXZ)

        System.arraycopy(rootMat, 0, pelvisMat, 0, 16)
        Matrix.rotateM(pelvisMat, 0, pelvisTwist, 0f, 1f, 0f)
        Matrix.rotateM(pelvisMat, 0, pelvisRoll, 0f, 0f, 1f)

        Matrix.translateM(torsoMat, 0, pelvisMat, 0, 0f, WAIST_PIVOT_Y, 0f)
        Matrix.rotateM(torsoMat, 0, waistTwist, 0f, 1f, 0f)
        Matrix.rotateM(torsoMat, 0, waistPitch, 1f, 0f, 0f)
        Matrix.rotateM(torsoMat, 0, waistRoll, 0f, 0f, 1f)

        Matrix.translateM(headMat, 0, torsoMat, 0, 0f, HEAD_PIVOT_Y, HEAD_PIVOT_Z)
        Matrix.rotateM(headMat, 0, headYaw, 0f, 1f, 0f)
        Matrix.rotateM(headMat, 0, headPitch, 1f, 0f, 0f)
        Matrix.rotateM(headMat, 0, headRoll, 0f, 0f, 1f)

        // Update exact world-space mouth tip for the tongue anchor whenever actively grappling!
        if (isGrappling) {
            val localMouth = floatArrayOf(0f, 0.14f, 0.54f, 1f)
            val worldMouth = FloatArray(4)
            Matrix.multiplyMV(worldMouth, 0, headMat, 0, localMouth, 0)
            engine.mouthWorldPos.set(worldMouth[0], worldMouth[1], worldMouth[2])
        }

        val tailWagPhase = if (isRunning || isWallRun || isWallClimb) runPhase else engine.idleBreathPhase * 0.9f
        val tailWagAmp = when {
            isMouthFlight -> 0.15f
            isRunning || isWallRun -> 1.0f * strideAmp
            airborne -> 0.55f
            else -> 0.35f
        }
        drawPelvisShorts(vpMatrix, litShader, loadout.shortsId)
        drawSpeciesTail(vpMatrix, litShader, species, wagPhase = tailWagPhase, wagAmp = tailWagAmp)
        drawTorsoAndOutfit(vpMatrix, litShader, loadout.outfitId, species, engine.getScarfWave())
        drawSleekHead(vpMatrix, litShader, engine.mouthOpen, loadout.hatId, species, engine.getScarfWave())

        for (side in -1..1 step 2) {
            val s = side.toFloat()
            val legOffset = if (side == 1) 0f else PI.toFloat()
            val legSwing = sin(runPhase + legOffset)
            val legLift = cos(runPhase + legOffset)

            val thighX: Float
            val thighZ: Float
            val kneeX: Float
            val ankleX: Float

            when {
                isMouthFlight -> {
                    // Streamlined superhero legs trailing behind his flying mouth!
                    val flutter = sin(engine.elapsedTime * 18f + s) * 5f
                    thighX = 6f + flutter
                    thighZ = s * 5f
                    kneeX = 12f + abs(flutter)
                    ankleX = 40f
                }
                isFlipping -> {
                    when (activeTrick) {
                        AirTrick.CANNONBALL, AirTrick.DOUBLE_FRONT -> {
                            thighX = -96f; thighZ = s * 10f; kneeX = 136f; ankleX = -24f
                        }
                        AirTrick.SUPERMAN_DIVE, AirTrick.BARREL_ROLL -> {
                            thighX = 16f; thighZ = s * 6f; kneeX = 10f; ankleX = 46f
                        }
                        AirTrick.STARFISH_FLIP -> {
                            thighX = -10f; thighZ = s * 52f; kneeX = 12f; ankleX = 24f
                        }
                        AirTrick.AERIAL_SPLITS -> {
                            thighX = if (side == -1) -86f else 68f
                            thighZ = s * 22f
                            kneeX = 10f
                            ankleX = 36f
                        }
                        AirTrick.MOONSAULT -> {
                            thighX = 26f; thighZ = s * 12f; kneeX = 56f; ankleX = 32f
                        }
                        AirTrick.NINJA_KICK -> {
                            thighX = if (side == 1) -86f else -42f
                            thighZ = if (side == 1) 14f else -20f
                            kneeX = if (side == 1) 8f else 108f
                            ankleX = if (side == 1) 34f else -18f
                        }
                        AirTrick.SPIN_360, AirTrick.HELIX_TWIST -> {
                            thighX = if (side == -1) -72f else 18f
                            thighZ = s * 14f
                            kneeX = if (side == -1) 104f else 22f
                            ankleX = if (side == -1) -14f else 38f
                        }
                        else -> {
                            thighX = -68f; thighZ = s * 10f; kneeX = 112f; ankleX = -20f
                        }
                    }
                }
                isGrappling -> {
                    thighX = if (side == -1) -14f else 22f
                    thighZ = s * 10f
                    kneeX = if (side == -1) 34f else 56f
                    ankleX = 28f
                }
                isWallClimb -> {
                    thighX = -46f - legSwing * 28f
                    thighZ = s * 14f
                    kneeX = (66f + legLift * 28f).coerceIn(28f, 108f)
                    ankleX = -14f - legSwing * 24f
                }
                isWallSlide -> {
                    thighX = if (side == -1) -34f else -12f
                    thighZ = s * 12f
                    kneeX = if (side == -1) 66f else 38f
                    ankleX = -18f
                }
                isRunning || isWallRun -> {
                    thighX = -legSwing * 46f * strideAmp - 8f
                    thighZ = s * (6f + abs(legLift) * 2.5f)
                    val swingBend = legLift.coerceAtLeast(0f) * 58f
                    val pushBend = (-legSwing).coerceAtLeast(0f) * 18f
                    kneeX = (18f + (swingBend + pushBend) * strideAmp).coerceIn(8f, 94f)
                    ankleX = when {
                        legSwing < -0.15f -> (-legSwing) * 32f * strideAmp
                        legSwing > 0.35f -> -16f * strideAmp
                        else -> -(thighX + kneeX) * 0.55f
                    }
                }
                airborne -> {
                    // Mega Man X-style expressive jump -> apex -> T-fall -> tuck leg arc!
                    when {
                        vy > 11.5f -> {
                            // Launch / strong rise: front knee driven high, back leg straight down toe-pointed
                            thighX = if (side == -1) -78f else 18f
                            thighZ = s * 7f
                            kneeX = if (side == -1) 98f else 12f
                            ankleX = if (side == -1) -14f else 48f
                        }
                        vy > 5.0f -> {
                            // High rise: crisp heroic asymmetric tuck
                            val p = (vy - 5.0f) / 6.5f
                            thighX = if (side == -1) MathUtil.lerp(-58f, -84f, p) else MathUtil.lerp(10f, 20f, p)
                            thighZ = s * 9f
                            kneeX = if (side == -1) MathUtil.lerp(82f, 106f, p) else MathUtil.lerp(22f, 14f, p)
                            ankleX = if (side == -1) -18f else 46f
                        }
                        vy > -2.5f -> {
                            // Apex / Crest hang
                            thighX = if (side == -1) -52f else 12f
                            thighZ = s * 11f
                            kneeX = if (side == -1) 80f else 28f
                            ankleX = if (side == -1) -12f else 36f
                        }
                        vy > -11.0f -> {
                            // Early fall: wide balanced hang matching frame 5
                            thighX = if (side == -1) -56f else 18f
                            thighZ = s * 13f
                            kneeX = if (side == -1) 88f else 18f
                            ankleX = if (side == -1) -10f else 36f
                        }
                        else -> {
                            // Fast fall: coiled front knee preparing to catch the rooftop!
                            thighX = if (side == -1) -64f else 24f
                            thighZ = s * 12f
                            kneeX = if (side == -1) 84f else 44f
                            ankleX = if (side == -1) -16f else 22f
                        }
                    }
                }
                isLandingCrouch -> {
                    // Frame 7 heroic landing lunge crouch!
                    thighX = if (side == -1) MathUtil.lerp(-8f, -68f, landAmt) else MathUtil.lerp(-8f, 38f, landAmt)
                    thighZ = s * MathUtil.lerp(6.5f, 14f, landAmt)
                    kneeX = if (side == -1) MathUtil.lerp(16f, 88f, landAmt) else MathUtil.lerp(16f, 48f, landAmt)
                    ankleX = if (side == -1) -20f * landAmt else -36f * landAmt
                }
                else -> {
                    val shift = if (side == -1) -1f else 1f
                    thighX = -8f + breath * 1.4f + shift * 2f
                    thighZ = s * 6.5f
                    kneeX = 16f - breath * 2.2f
                    ankleX = -(thighX + kneeX) * 0.90f
                }
            }

            drawGeckoLeg(
                vpMatrix, litShader,
                hipX = s * 0.18f, hipY = 0.88f, hipZ = -0.02f,
                thighAngleX = thighX, thighAngleZ = thighZ,
                calfAngleX = kneeX, ankleAngleX = ankleX,
                sideSign = s, shortsId = loadout.shortsId, shoesId = loadout.shoesId, hasRocketBoots = engine.rocketBootsStacks > 0
            )
        }

        for (side in -1..1 step 2) {
            val s = side.toFloat()
            val armOffset = if (side == 1) PI.toFloat() else 0f
            val armSwing = sin(runPhase + armOffset)
            val armLift = cos(runPhase + armOffset)

            val shX: Float
            val shZ: Float
            val elbowX: Float
            val wristX: Float

            when {
                isMouthFlight -> {
                    // Arms swept sleekly BACK against wind while flying led by tongue!
                    shX = 48f
                    shZ = s * 22f
                    elbowX = -12f
                    wristX = 18f
                }
                isFlipping -> {
                    when (activeTrick) {
                        AirTrick.SUPERMAN_DIVE -> {
                            shX = -172f; shZ = s * 14f; elbowX = -8f; wristX = 0f
                        }
                        AirTrick.STARFISH_FLIP -> {
                            shX = -24f; shZ = s * 116f; elbowX = -8f; wristX = -10f
                        }
                        AirTrick.SPIN_360, AirTrick.HELIX_TWIST -> {
                            shX = -16f; shZ = s * 88f; elbowX = -18f; wristX = -10f
                        }
                        AirTrick.AERIAL_SPLITS -> {
                            shX = -132f; shZ = s * 54f; elbowX = -18f; wristX = 6f
                        }
                        AirTrick.MOONSAULT -> {
                            shX = -142f; shZ = s * 36f; elbowX = -24f; wristX = 10f
                        }
                        AirTrick.NINJA_KICK -> {
                            shX = if (side == 1) -68f else 32f
                            shZ = s * 42f
                            elbowX = if (side == 1) -92f else -54f
                            wristX = 12f
                        }
                        AirTrick.CANNONBALL -> {
                            shX = -74f; shZ = s * 16f; elbowX = -118f; wristX = -24f
                        }
                        else -> {
                            shX = -52f; shZ = s * 28f; elbowX = -105f; wristX = -18f
                        }
                    }
                }
                isGrappling -> {
                    if (side == 1) {
                        shX = -112f; shZ = 14f; elbowX = -20f; wristX = -12f
                    } else {
                        shX = -38f; shZ = -34f; elbowX = -78f; wristX = 14f
                    }
                }
                isWallClimb -> {
                    shX = -104f - armSwing * 32f
                    shZ = s * (22f + abs(armLift) * 10f)
                    elbowX = (-48f - (-armSwing).coerceAtLeast(0f) * 42f).coerceIn(-98f, -18f)
                    wristX = 16f + armLift * 14f
                }
                isWallSlide -> {
                    shX = if (side == -1) -68f else -42f
                    shZ = s * 36f
                    elbowX = if (side == -1) -42f else -68f
                    wristX = 24f
                }
                isRunning || isWallRun -> {
                    shX = -armSwing * 46f * strideAmp - 6f
                    shZ = s * (22f + abs(armSwing) * 8f)
                    elbowX = (-66f - armSwing.coerceAtLeast(0f) * 32f * strideAmp + (-armSwing).coerceAtLeast(0f) * 14f * strideAmp)
                        .coerceIn(-108f, -28f)
                    wristX = -8f + armLift * 18f * strideAmp
                }
                airborne -> {
                    // Mega Man X-style expressive arm arc: overhead -> high V -> wide T-fall -> braced!
                    when {
                        vy > 11.5f -> {
                            // Strong launch: arms driving straight upward overhead!
                            shX = -160f
                            shZ = s * 14f
                            elbowX = -16f
                            wristX = 8f
                        }
                        vy > 5.0f -> {
                            // Rising high -> transitioning from overhead into high V!
                            val p = (vy - 5.0f) / 6.5f
                            shX = MathUtil.lerp(-128f, -168f, p)
                            shZ = s * MathUtil.lerp(40f, 14f, p)
                            elbowX = MathUtil.lerp(-18f, -10f, p)
                            wristX = 6f
                        }
                        vy > -2.5f -> {
                            // Apex crest: iconic high-V arms spread wide!
                            val p = (vy + 2.5f) / 7.5f
                            shX = MathUtil.lerp(-42f, -124f, p)
                            shZ = s * MathUtil.lerp(82f, 44f, p)
                            elbowX = -16f
                            wristX = -8f
                        }
                        vy > -11.0f -> {
                            // Early fall: wide outstretched T-pose wings for balance!
                            shX = -18f
                            shZ = s * 88f
                            elbowX = -12f
                            wristX = -18f
                        }
                        else -> {
                            // Fast fall: arms swept back/down ready to land!
                            shX = if (side == -1) -28f else 28f
                            shZ = s * 44f
                            elbowX = if (side == -1) -72f else -54f
                            wristX = 12f
                        }
                    }
                }
                isLandingCrouch -> {
                    // Frame 7 heroic landing arms: front arm braced forward, back arm swept back!
                    shX = if (side == -1) MathUtil.lerp(-10f, -54f, landAmt) else MathUtil.lerp(-10f, 38f, landAmt)
                    shZ = s * MathUtil.lerp(24f, 34f, landAmt)
                    elbowX = if (side == -1) -68f * landAmt else -46f * landAmt
                    wristX = 10f
                }
                else -> {
                    shX = -10f + breath * 2.8f
                    shZ = s * (24f + breath * 2.0f)
                    elbowX = -26f - breath * 3.0f
                    wristX = 10f + breath * 3.5f
                }
            }

            drawGeckoArm(
                vpMatrix, litShader,
                shX = s * 0.36f, shY = 0.96f, shZ = 0.02f,
                shRotX = shX, shRotZ = shZ,
                elbowRotX = elbowX, wristRotX = wristX,
                sideSign = s, hasBracelet = (side == 1), glovesId = loadout.glovesId
            )
        }
    }

    private fun drawSpeciesTail(
        vpMatrix: FloatArray,
        shader: LitShader,
        species: ReptileCharacter,
        wagPhase: Float,
        wagAmp: Float
    ) {
        if (species == ReptileCharacter.TREE_FROG) return
        val wag = sin(wagPhase) * 14f * wagAmp
        GLES20.glUniform1f(shader.uPatternMode, 2f)
        when (species) {
            ReptileCharacter.CHAMELEON -> {
                // Iconic segmented curling spiral chameleon tail!
                val segY = floatArrayOf(0.84f, 0.72f, 0.62f, 0.60f, 0.68f, 0.78f, 0.76f)
                val segZ = floatArrayOf(-0.28f, -0.50f, -0.72f, -0.92f, -1.04f, -0.96f, -0.82f)
                val segR = floatArrayOf(0.11f, 0.095f, 0.082f, 0.072f, 0.062f, 0.052f, 0.044f)
                for (i in segY.indices) {
                    val tx = sin(wagPhase + i * 0.4f) * 0.05f * wagAmp * (i * 0.3f)
                    val alt = i % 2 == 1
                    drawInFrame(
                        vpMatrix, shader, pelvisMat, sphereMesh,
                        tx, segY[i], segZ[i],
                        segR[i], segR[i], segR[i] * 1.25f,
                        if (alt) spikeR else limeR,
                        if (alt) spikeG else limeG,
                        if (alt) spikeB else limeB
                    )
                }
            }
            ReptileCharacter.IGUANA -> {
                // Long sweeping striped iguana tail with fiery-orange dorsal spines!
                for (i in 0 until 6) {
                    val t = i / 5f
                    val tx = sin(wagPhase - i * 0.5f) * (0.04f + t * 0.14f) * wagAmp
                    val ty = 0.86f - t * 0.28f + sin(t * PI.toFloat()) * 0.10f
                    val tz = -0.30f - i * 0.22f
                    val rad = 0.12f * (1f - t * 0.62f)
                    val stripe = i % 2 == 1
                    drawInFrame(
                        vpMatrix, shader, pelvisMat, sphereMesh,
                        tx, ty, tz, rad, rad, rad * 1.65f,
                        if (stripe) limeShadeR else limeR,
                        if (stripe) limeShadeG else limeG,
                        if (stripe) limeShadeB else limeB,
                        rotY = wag * 0.5f
                    )
                    if (i < 5) {
                        drawInFrame(
                            vpMatrix, shader, pelvisMat, boxMesh,
                            tx, ty + rad + 0.05f, tz,
                            0.03f, 0.12f * (1f - t * 0.45f), 0.09f,
                            spikeR, spikeG, spikeB
                        )
                    }
                }
            }
            ReptileCharacter.GATOR -> {
                // Thick, muscular ridged alligator tail with armored dorsal scutes!
                for (i in 0 until 5) {
                    val t = i / 4f
                    val tx = sin(wagPhase - i * 0.45f) * (0.04f + t * 0.12f) * wagAmp
                    val ty = 0.86f - t * 0.20f
                    val tz = -0.32f - i * 0.25f
                    val radX = 0.17f * (1f - t * 0.58f)
                    val radY = 0.15f * (1f - t * 0.52f)
                    drawInFrame(
                        vpMatrix, shader, pelvisMat, boxMesh,
                        tx, ty, tz, radX * 1.9f, radY * 1.7f, 0.30f,
                        limeR, limeG, limeB, rotY = wag * 0.4f
                    )
                    // Twin scute ridges on top of tail
                    for (side in -1..1 step 2) {
                        drawInFrame(
                            vpMatrix, shader, pelvisMat, boxMesh,
                            tx + side * radX * 0.42f, ty + radY + 0.03f, tz,
                            0.045f, 0.08f, 0.14f,
                            spikeR, spikeG, spikeB
                        )
                    }
                }
            }
            ReptileCharacter.KOMODO -> {
                // Heavy rugged Komodo whip tail!
                for (i in 0 until 6) {
                    val t = i / 5f
                    val tx = sin(wagPhase - i * 0.45f) * (0.05f + t * 0.16f) * wagAmp
                    val ty = 0.84f - t * 0.30f
                    val tz = -0.30f - i * 0.23f
                    val rad = 0.145f * (1f - t * 0.64f)
                    drawInFrame(
                        vpMatrix, shader, pelvisMat, sphereMesh,
                        tx, ty, tz, rad, rad * 0.92f, rad * 1.7f,
                        if (i % 2 == 0) limeR else limeShadeR,
                        if (i % 2 == 0) limeG else limeShadeG,
                        if (i % 2 == 0) limeB else limeShadeB
                    )
                }
            }
            ReptileCharacter.FRILLED_DRAGON -> {
                // Spiked crimson-and-gold dragon tail with golden spade tip!
                for (i in 0 until 6) {
                    val t = i / 5f
                    val tx = sin(wagPhase - i * 0.5f) * (0.04f + t * 0.15f) * wagAmp
                    val ty = 0.88f - t * 0.22f + sin(t * PI.toFloat()) * 0.14f
                    val tz = -0.30f - i * 0.24f
                    val rad = 0.13f * (1f - t * 0.60f)
                    drawInFrame(
                        vpMatrix, shader, pelvisMat, sphereMesh,
                        tx, ty, tz, rad, rad, rad * 1.65f,
                        limeR, limeG, limeB
                    )
                    drawInFrame(
                        vpMatrix, shader, pelvisMat, boxMesh,
                        tx, ty + rad + 0.05f, tz,
                        0.035f, 0.13f * (1f - t * 0.35f), 0.10f,
                        spikeR, spikeG, spikeB
                    )
                }
                // Golden arrow spade at the tail tip
                val tipX = sin(wagPhase - 2.6f) * 0.18f * wagAmp
                drawInFrame(vpMatrix, shader, pelvisMat, boxMesh, tipX, 0.66f, -1.66f, 0.22f, 0.05f, 0.24f, spikeR, spikeG, spikeB, rotY = 45f)
            }
        }
    }

    private fun shortsColors(shortsId: String): FloatArray = when (shortsId) {
        // patternMode, mainR, mainG, mainB, trimR, trimG, trimB, patchR, patchG, patchB
        "shorts_tokyo" -> floatArrayOf(0f, 0.08f, 0.12f, 0.22f, 0.10f, 0.92f, 1.0f, 1.0f, 0.24f, 0.68f)
        "shorts_denim" -> floatArrayOf(0f, 0.22f, 0.40f, 0.66f, 0.56f, 0.68f, 0.84f, 0.86f, 0.60f, 0.22f)
        "shorts_lunar" -> floatArrayOf(0f, 0.90f, 0.92f, 0.97f, 0.96f, 0.74f, 0.22f, 0.24f, 0.84f, 1.0f)
        "shorts_holly" -> floatArrayOf(0f, 0.78f, 0.14f, 0.24f, 0.98f, 0.80f, 0.22f, 1.0f, 0.92f, 0.36f)
        "shorts_valk" -> floatArrayOf(0f, 0.14f, 0.56f, 0.44f, 0.86f, 0.68f, 0.22f, 0.54f, 0.60f, 0.68f)
        else -> floatArrayOf(1f, 1f, 1f, 1f, trimDarkR, trimDarkG, trimDarkB, vestR, vestG, vestB)
    }

    private fun drawPelvisShorts(vpMatrix: FloatArray, shader: LitShader, shortsId: String) {
        val c = shortsColors(shortsId)
        GLES20.glUniform1f(shader.uPatternMode, 0f)
        drawInFrame(vpMatrix, shader, pelvisMat, cylMesh, 0f, 1.07f, -0.02f, 0.27f, 0.12f, 0.22f, c[4], c[5], c[6])
        GLES20.glUniform1f(shader.uPatternMode, c[0])
        GLES20.glUniform1f(shader.uSpecStrength, if (shortsId == "shorts_lunar" || shortsId == "shorts_holly") 0.45f else 0.16f)
        drawInFrame(vpMatrix, shader, pelvisMat, cylMesh, 0f, 0.91f, -0.02f, 0.29f, 0.28f, 0.24f, c[1], c[2], c[3])
        // Gold buckle emblem on Norse Kilt / Hollywood Trunks / Astro Shorts
        if (shortsId == "shorts_valk" || shortsId == "shorts_holly" || shortsId == "shorts_lunar") {
            GLES20.glUniform1f(shader.uPatternMode, 0f)
            drawInFrame(vpMatrix, shader, pelvisMat, boxMesh, 0f, 1.07f, 0.21f, 0.14f, 0.10f, 0.05f, c[4], c[5], c[6])
        }
        GLES20.glUniform1f(shader.uPatternMode, 2f)
        GLES20.glUniform1f(shader.uSpecStrength, 0.48f)
    }

    private fun drawTorsoAndOutfit(
        vpMatrix: FloatArray,
        shader: LitShader,
        outfitId: String,
        species: ReptileCharacter,
        wave: Float
    ) {
        drawInFrame(vpMatrix, shader, torsoMat, cylMesh, 0f, 0.22f, -0.02f, 0.21f, 0.42f, 0.17f, royalBlueR, royalBlueG, royalBlueB)
        drawInFrame(vpMatrix, shader, torsoMat, cylMesh, 0f, 0.70f, 0.02f, 0.30f, 0.64f, 0.23f, creamR, creamG, creamB)
        drawInFrame(vpMatrix, shader, torsoMat, boxMesh, 0f, 0.98f, 0.0f, 0.66f, 0.20f, 0.34f, creamR, creamG, creamB)
        drawInFrame(vpMatrix, shader, torsoMat, boxMesh, 0f, 0.46f, 0.19f, 0.22f, 0.64f, 0.10f, creamR * 0.96f, creamG * 0.96f, creamB * 0.96f)
        drawInFrame(vpMatrix, shader, torsoMat, cylMesh, 0f, 1.16f, 0.04f, 0.15f, 0.36f, 0.14f, limeR, limeG, limeB)

        // Outfit color palette & style variations
        val mainR: Float; val mainG: Float; val mainB: Float
        val trimR: Float; val trimG: Float; val trimB: Float
        val badgeR: Float; val badgeG: Float; val badgeB: Float
        when (outfitId) {
            "vest_tokyo" -> {
                mainR = 0.08f; mainG = 0.12f; mainB = 0.22f
                trimR = 0.10f; trimG = 0.92f; trimB = 1.0f
                badgeR = 1.0f; badgeG = 0.24f; badgeB = 0.68f
            }
            "vest_lunar" -> {
                mainR = 0.88f; mainG = 0.91f; mainB = 0.96f
                trimR = 0.95f; trimG = 0.74f; trimB = 0.22f
                badgeR = 0.24f; badgeG = 0.82f; badgeB = 1.0f
            }
            "vest_holly" -> {
                mainR = 0.09f; mainG = 0.09f; mainB = 0.12f
                trimR = 0.98f; trimG = 0.78f; trimB = 0.20f
                badgeR = 1.0f; badgeG = 0.84f; badgeB = 0.24f
            }
            "vest_valkyrie" -> {
                mainR = 0.14f; mainG = 0.62f; mainB = 0.48f
                trimR = 0.86f; trimG = 0.66f; trimB = 0.22f
                badgeR = 0.88f; badgeG = 0.16f; badgeB = 0.20f
            }
            else -> {
                mainR = vestR; mainG = vestG; mainB = vestB
                trimR = trimDarkR; trimG = trimDarkG; trimB = trimDarkB
                badgeR = 0.96f; badgeG = 0.82f; badgeB = 0.14f
            }
        }

        GLES20.glUniform1f(shader.uPatternMode, 5f)
        GLES20.glUniform1f(shader.uSpecStrength, if (outfitId == "vest_holly" || outfitId == "vest_lunar") 0.68f else 0.30f)
        drawInFrame(vpMatrix, shader, torsoMat, cylMesh, 0f, 1.05f, -0.04f, 0.27f, 0.12f, 0.22f, mainR, mainG, mainB)
        drawInFrame(vpMatrix, shader, torsoMat, boxMesh, 0f, 0.68f, -0.17f, 0.62f, 0.64f, 0.14f, mainR, mainG, mainB)
        drawInFrame(vpMatrix, shader, torsoMat, boxMesh, 0f, 0.80f, -0.23f, 0.58f, 0.04f, 0.04f, trimR, trimG, trimB)
        drawInFrame(vpMatrix, shader, torsoMat, boxMesh, 0f, 0.58f, -0.23f, 0.58f, 0.04f, 0.04f, trimR, trimG, trimB)

        for (side in -1..1 step 2) {
            val s = side.toFloat()
            drawInFrame(vpMatrix, shader, torsoMat, boxMesh, s * 0.25f, 1.00f, 0.02f, 0.19f, 0.10f, 0.42f, mainR, mainG, mainB)
            drawInFrame(vpMatrix, shader, torsoMat, boxMesh, s * 0.24f, 0.68f, 0.06f, 0.22f, 0.62f, 0.38f, mainR, mainG, mainB, rotY = s * -10f)
            drawInFrame(vpMatrix, shader, torsoMat, boxMesh, s * 0.14f, 0.68f, 0.24f, 0.04f, 0.62f, 0.05f, trimR, trimG, trimB)
        }
        drawInFrame(vpMatrix, shader, torsoMat, boxMesh, 0.26f, 0.88f, -0.26f, 0.16f, 0.24f, 0.06f, badgeR, badgeG, badgeB, rotX = 8f)

        // Valkyrie fluttering crimson cape!
        if (outfitId == "vest_valkyrie") {
            val flap = 14f + sin(wave * 1.1f) * 9f
            drawInFrame(vpMatrix, shader, torsoMat, boxMesh, 0f, 0.50f, -0.34f, 0.62f, 0.88f, 0.04f, 0.82f, 0.12f, 0.18f, rotX = flap)
        }
        // Hollywood gold bowtie!
        if (outfitId == "vest_holly") {
            drawInFrame(vpMatrix, shader, torsoMat, boxMesh, 0f, 0.96f, 0.25f, 0.18f, 0.07f, 0.05f, 1.0f, 0.82f, 0.22f)
        }
        // Lunar chest control pod
        if (outfitId == "vest_lunar") {
            drawInFrame(vpMatrix, shader, torsoMat, boxMesh, 0f, 0.78f, 0.27f, 0.20f, 0.18f, 0.07f, 0.22f, 0.28f, 0.38f)
            drawInFrame(vpMatrix, shader, torsoMat, boxMesh, 0f, 0.79f, 0.31f, 0.10f, 0.06f, 0.02f, 0.26f, 0.92f, 1.0f)
        }

        // Species dorsal spine plates / spikes along upper back!
        if (species == ReptileCharacter.IGUANA || species == ReptileCharacter.FRILLED_DRAGON) {
            GLES20.glUniform1f(shader.uPatternMode, 0f)
            for (k in 0..3) {
                drawInFrame(vpMatrix, shader, torsoMat, boxMesh, 0f, 0.44f + k * 0.19f, -0.27f, 0.045f, 0.14f, 0.13f, spikeR, spikeG, spikeB, rotX = -18f)
            }
        } else if (species == ReptileCharacter.GATOR || species == ReptileCharacter.KOMODO) {
            GLES20.glUniform1f(shader.uPatternMode, 0f)
            for (k in 0..2) {
                for (side in -1..1 step 2) {
                    drawInFrame(vpMatrix, shader, torsoMat, boxMesh, side * 0.12f, 0.50f + k * 0.20f, -0.25f, 0.09f, 0.12f, 0.07f, spikeR, spikeG, spikeB)
                }
            }
        }

        GLES20.glUniform1f(shader.uPatternMode, 2f)
        GLES20.glUniform1f(shader.uSpecStrength, 0.48f)
    }

    private fun drawSleekHead(
        vpMatrix: FloatArray,
        shader: LitShader,
        mouthOpenAmt: Float,
        hatId: String,
        species: ReptileCharacter,
        wave: Float
    ) {
        val headY = 0.20f
        val zOff = -0.04f
        val isLongSnout = species == ReptileCharacter.GATOR || species == ReptileCharacter.KOMODO || species == ReptileCharacter.FRILLED_DRAGON
        val snoutLen = when (species) {
            ReptileCharacter.GATOR -> 0.56f
            ReptileCharacter.KOMODO -> 0.46f
            ReptileCharacter.FRILLED_DRAGON -> 0.42f
            else -> 0.34f
        }
        val snoutZ = when (species) {
            ReptileCharacter.GATOR -> 0.64f
            ReptileCharacter.KOMODO -> 0.58f
            ReptileCharacter.FRILLED_DRAGON -> 0.54f
            else -> 0.48f
        }
        val craniumW = if (species == ReptileCharacter.GATOR || species == ReptileCharacter.KOMODO) 0.38f else 0.40f

        drawInFrame(vpMatrix, shader, headMat, sphereMesh, 0f, headY + 0.06f, 0.16f + zOff, craniumW, 0.28f, 0.48f, limeR, limeG, limeB, rotX = -4f)
        if (species == ReptileCharacter.GATOR) {
            // Blocky heavy alligator upper snout + interlocking white teeth!
            drawInFrame(vpMatrix, shader, headMat, boxMesh, 0f, headY + 0.04f, snoutZ + zOff, 0.46f, 0.22f, snoutLen * 1.45f, limeR * 1.04f, limeG * 1.04f, limeB)
            GLES20.glUniform1f(shader.uPatternMode, 0f)
            for (side in -1..1 step 2) {
                for (t in 0..2) {
                    drawInFrame(vpMatrix, shader, headMat, boxMesh, side * 0.20f, headY - 0.08f, 0.46f + t * 0.16f + zOff, 0.045f, 0.085f, 0.045f, 0.96f, 0.96f, 0.92f)
                }
            }
            GLES20.glUniform1f(shader.uPatternMode, 2f)
        } else {
            drawInFrame(vpMatrix, shader, headMat, sphereMesh, 0f, headY + 0.03f, snoutZ + zOff, 0.28f, 0.16f, snoutLen, limeR * 1.04f, limeG * 1.04f, limeB)
        }

        val nostrilZ = snoutZ + snoutLen * 0.72f + zOff
        drawInFrame(vpMatrix, shader, headMat, sphereMesh, -0.10f, headY + 0.10f, nostrilZ, 0.028f, 0.022f, 0.022f, limeShadeR * 0.65f, limeShadeG * 0.65f, limeShadeB * 0.65f)
        drawInFrame(vpMatrix, shader, headMat, sphereMesh, 0.10f, headY + 0.10f, nostrilZ, 0.028f, 0.022f, 0.022f, limeShadeR * 0.65f, limeShadeG * 0.65f, limeShadeB * 0.65f)

        val open = (0.30f + mouthOpenAmt * 0.70f).coerceIn(0f, 1f)
        val jawDrop = open * 24f
        drawInFrame(vpMatrix, shader, headMat, sphereMesh, 0f, headY - 0.13f - open * 0.10f, (if (isLongSnout) 0.42f else 0.28f) + zOff, 0.30f, 0.11f, if (isLongSnout) 0.52f else 0.42f, creamR, creamG, creamB, rotX = jawDrop)
        drawInFrame(vpMatrix, shader, headMat, sphereMesh, 0f, headY - 0.05f - open * 0.04f, 0.36f + zOff, 0.26f, 0.09f + open * 0.07f, 0.30f, mouthDarkR, mouthDarkG, mouthDarkB, rotX = jawDrop * 0.4f)
        drawInFrame(vpMatrix, shader, headMat, sphereMesh, 0f, headY - 0.10f - open * 0.05f, 0.40f + zOff, 0.16f, 0.065f, 0.22f, tongueR, tongueG, tongueB, rotX = jawDrop * 0.5f)

        // Species-specific head crests, dewlaps, frills & dragon horns!
        GLES20.glUniform1f(shader.uPatternMode, 0f)
        when (species) {
            ReptileCharacter.CHAMELEON -> {
                // Tall sculpted triangular casque crest on crown!
                drawInFrame(vpMatrix, shader, headMat, boxMesh, 0f, headY + 0.36f, -0.02f + zOff, 0.20f, 0.40f, 0.42f, limeR, limeG, limeB, rotX = -24f)
                drawInFrame(vpMatrix, shader, headMat, boxMesh, 0f, headY + 0.48f, -0.14f + zOff, 0.10f, 0.24f, 0.28f, spikeR, spikeG, spikeB, rotX = -32f)
            }
            ReptileCharacter.IGUANA -> {
                // Fiery-orange cranial crest spines + hanging throat dewlap!
                for (k in 0..3) {
                    drawInFrame(vpMatrix, shader, headMat, boxMesh, 0f, headY + 0.34f - k * 0.03f, 0.20f - k * 0.16f + zOff, 0.045f, 0.22f - k * 0.02f, 0.10f, spikeR, spikeG, spikeB, rotX = -16f)
                }
                drawInFrame(vpMatrix, shader, headMat, boxMesh, 0f, headY - 0.28f, 0.24f + zOff, 0.08f, 0.24f, 0.26f, spikeR, spikeG, spikeB, rotX = 12f)
            }
            ReptileCharacter.GATOR -> {
                // Armored brow ridges above eyes
                for (side in -1..1 step 2) {
                    drawInFrame(vpMatrix, shader, headMat, boxMesh, side * 0.24f, headY + 0.32f, 0.22f + zOff, 0.18f, 0.10f, 0.28f, limeShadeR, limeShadeG, limeShadeB)
                }
            }
            ReptileCharacter.KOMODO -> {
                // Heavy armored obsidian brow plates & ridge
                drawInFrame(vpMatrix, shader, headMat, boxMesh, 0f, headY + 0.24f, 0.18f + zOff, 0.56f, 0.10f, 0.36f, limeShadeR, limeShadeG, limeShadeB)
                drawInFrame(vpMatrix, shader, headMat, boxMesh, 0f, headY + 0.26f, -0.12f + zOff, 0.12f, 0.12f, 0.34f, spikeR, spikeG, spikeB)
            }
            ReptileCharacter.FRILLED_DRAGON -> {
                // Iconic dramatic flared fan-shaped neck frill collar + twin swept golden horns!
                val flare = 1f + sin(wave * 0.8f) * 0.06f
                for (f in -3..3) {
                    val ang = f * 26f
                    val rad = ang * MathUtil.DEG_TO_RAD
                    val fx = sin(rad) * 0.50f * flare
                    val fy = headY + 0.08f + cos(rad) * 0.42f * flare
                    drawInFrame(
                        vpMatrix, shader, headMat, boxMesh,
                        fx, fy, -0.10f + zOff,
                        0.16f, 0.44f, 0.045f,
                        if (abs(f) % 2 == 0) limeR else skyBlueR,
                        if (abs(f) % 2 == 0) limeG else skyBlueG,
                        if (abs(f) % 2 == 0) limeB else skyBlueB,
                        rotX = 16f, rotY = -ang * 0.35f
                    )
                    drawInFrame(
                        vpMatrix, shader, headMat, boxMesh,
                        fx * 1.18f, fy + cos(rad) * 0.12f, -0.11f + zOff,
                        0.10f, 0.12f, 0.05f,
                        spikeR, spikeG, spikeB,
                        rotX = 16f, rotY = -ang * 0.35f
                    )
                }
                // Twin swept-back golden dragon horns
                for (side in -1..1 step 2) {
                    drawInFrame(vpMatrix, shader, headMat, cylMesh, side * 0.24f, headY + 0.38f, -0.06f + zOff, 0.065f, 0.46f, 0.065f, spikeR, spikeG, spikeB, rotX = -42f, rotY = side * 16f)
                }
            }
            ReptileCharacter.TREE_FROG -> Unit
        }

        GLES20.glUniform1f(shader.uSpecStrength, 0.95f)
        for (side in -1..1 step 2) {
            val s = side.toFloat()
            GLES20.glUniform1f(shader.uPatternMode, 2f)
            if (species == ReptileCharacter.CHAMELEON) {
                // Conical turret eyes!
                drawInFrame(vpMatrix, shader, headMat, sphereMesh, s * 0.34f, headY + 0.24f, 0.26f + zOff, 0.21f, 0.21f, 0.21f, limeR, limeG, limeB)
                GLES20.glUniform1f(shader.uPatternMode, 0f)
                drawInFrame(vpMatrix, shader, headMat, sphereMesh, s * 0.42f, headY + 0.25f, 0.36f + zOff, 0.12f, 0.12f, 0.12f, eyeOuterR, eyeOuterG, eyeOuterB)
                drawInFrame(vpMatrix, shader, headMat, sphereMesh, s * 0.45f, headY + 0.25f, 0.44f + zOff, 0.055f, 0.055f, 0.055f, 0.04f, 0.05f, 0.08f)
            } else {
                drawInFrame(vpMatrix, shader, headMat, sphereMesh, s * 0.28f, headY + 0.25f, 0.26f + zOff, 0.19f, 0.20f, 0.20f, limeR, limeG, limeB)
                GLES20.glUniform1f(shader.uPatternMode, 0f)
                drawInFrame(vpMatrix, shader, headMat, sphereMesh, s * 0.32f, headY + 0.26f, 0.35f + zOff, 0.155f, 0.165f, 0.15f, eyeOuterR, eyeOuterG, eyeOuterB)
                drawInFrame(vpMatrix, shader, headMat, sphereMesh, s * 0.33f, headY + 0.24f, 0.38f + zOff, 0.115f, 0.125f, 0.11f, eyeInnerR, eyeInnerG, eyeInnerB)
                val pupilW = if (species == ReptileCharacter.GATOR || species == ReptileCharacter.KOMODO || species == ReptileCharacter.FRILLED_DRAGON) 0.036f else 0.072f
                drawInFrame(vpMatrix, shader, headMat, sphereMesh, s * 0.35f, headY + 0.26f, 0.46f + zOff, pupilW, 0.105f, 0.055f, 0.04f, 0.05f, 0.08f)
                drawInFrame(vpMatrix, shader, headMat, sphereMesh, s * 0.31f, headY + 0.32f, 0.49f + zOff, 0.032f, 0.032f, 0.032f, 1f, 1f, 1f)
            }
        }

        // Wearable hats & eyewear!
        GLES20.glUniform1f(shader.uPatternMode, 0f)
        when (hatId) {
            "hat_bandana" -> {
                drawInFrame(vpMatrix, shader, headMat, cylMesh, 0f, headY + 0.18f, 0.10f + zOff, 0.42f, 0.09f, 0.44f, 0.90f, 0.12f, 0.22f)
                val flutter = sin(wave * 1.4f) * 14f
                drawInFrame(vpMatrix, shader, headMat, boxMesh, -0.10f, headY + 0.10f, -0.44f + zOff, 0.08f, 0.04f, 0.56f, 0.90f, 0.12f, 0.22f, rotX = 18f + flutter)
                drawInFrame(vpMatrix, shader, headMat, boxMesh, 0.12f, headY + 0.06f, -0.46f + zOff, 0.07f, 0.04f, 0.62f, 0.90f, 0.12f, 0.22f, rotX = 24f - flutter)
            }
            "hat_shades" -> {
                drawInFrame(vpMatrix, shader, headMat, boxMesh, 0f, headY + 0.28f, 0.52f + zOff, 0.84f, 0.045f, 0.04f, 1.0f, 0.82f, 0.24f)
                for (side in -1..1 step 2) {
                    drawInFrame(vpMatrix, shader, headMat, boxMesh, side * 0.30f, headY + 0.25f, 0.51f + zOff, 0.32f, 0.20f, 0.05f, 0.06f, 0.07f, 0.10f)
                }
            }
            "hat_straw" -> {
                // Iconic wide woven Ronin Kasa cone hat!
                drawInFrame(vpMatrix, shader, headMat, cylMesh, 0f, headY + 0.42f, 0.12f + zOff, 0.92f, 0.06f, 0.92f, 0.84f, 0.68f, 0.34f)
                drawInFrame(vpMatrix, shader, headMat, cylMesh, 0f, headY + 0.50f, 0.12f + zOff, 0.62f, 0.12f, 0.62f, 0.78f, 0.62f, 0.30f)
                drawInFrame(vpMatrix, shader, headMat, cylMesh, 0f, headY + 0.60f, 0.12f + zOff, 0.30f, 0.14f, 0.30f, 0.72f, 0.56f, 0.26f)
            }
            "hat_helmet" -> {
                // Translucent glossy astronaut bubble helmet + golden neck seal ring!
                drawInFrame(vpMatrix, shader, headMat, cylMesh, 0f, headY - 0.16f, 0.10f + zOff, 0.46f, 0.10f, 0.46f, 0.96f, 0.76f, 0.22f)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glUniform1f(shader.uAlpha, 0.32f)
                drawInFrame(vpMatrix, shader, headMat, sphereMesh, 0f, headY + 0.18f, 0.18f + zOff, 0.64f, 0.60f, 0.68f, 0.58f, 0.92f, 1.0f)
                GLES20.glUniform1f(shader.uAlpha, 1f)
                GLES20.glDisable(GLES20.GL_BLEND)
            }
            "hat_viking" -> {
                // Norse horned iron helmet with gold rim!
                drawInFrame(vpMatrix, shader, headMat, sphereMesh, 0f, headY + 0.30f, 0.14f + zOff, 0.48f, 0.28f, 0.50f, 0.56f, 0.60f, 0.66f)
                drawInFrame(vpMatrix, shader, headMat, cylMesh, 0f, headY + 0.22f, 0.14f + zOff, 0.50f, 0.08f, 0.52f, 0.92f, 0.72f, 0.20f)
                for (side in -1..1 step 2) {
                    drawInFrame(vpMatrix, shader, headMat, cylMesh, side * 0.50f, headY + 0.40f, 0.14f + zOff, 0.09f, 0.42f, 0.09f, 0.94f, 0.90f, 0.78f, rotX = -10f, rotY = side * 20f)
                }
            }
        }

        GLES20.glUniform1f(shader.uPatternMode, 2f)
        GLES20.glUniform1f(shader.uSpecStrength, 0.48f)
    }

    private fun drawGeckoLeg(
        vpMatrix: FloatArray,
        shader: LitShader,
        hipX: Float, hipY: Float, hipZ: Float,
        thighAngleX: Float, thighAngleZ: Float,
        calfAngleX: Float, ankleAngleX: Float,
        sideSign: Float,
        shortsId: String,
        shoesId: String,
        hasRocketBoots: Boolean
    ) {
        val c = shortsColors(shortsId)
        Matrix.translateM(hipFrame, 0, pelvisMat, 0, hipX, hipY, hipZ)
        Matrix.rotateM(hipFrame, 0, thighAngleZ, 0f, 0f, 1f)
        Matrix.rotateM(hipFrame, 0, thighAngleX, 1f, 0f, 0f)

        GLES20.glUniform1f(shader.uPatternMode, c[0])
        GLES20.glUniform1f(shader.uSpecStrength, 0.18f)
        drawInFrame(vpMatrix, shader, hipFrame, cylMesh, 0f, -0.24f, 0.01f, 0.145f, 0.48f, 0.145f, c[1], c[2], c[3])
        GLES20.glUniform1f(shader.uPatternMode, 0f)
        GLES20.glUniform1f(shader.uSpecStrength, 0.42f)
        drawInFrame(vpMatrix, shader, hipFrame, cylMesh, 0f, -0.46f, 0.01f, 0.155f, 0.075f, 0.155f, c[4], c[5], c[6])
        drawInFrame(vpMatrix, shader, hipFrame, boxMesh, sideSign * 0.14f, -0.46f, 0.09f, 0.06f, 0.055f, 0.04f, c[7], c[8], c[9])
        GLES20.glUniform1f(shader.uPatternMode, 2f)
        GLES20.glUniform1f(shader.uSpecStrength, 0.48f)

        Matrix.translateM(kneeFrame, 0, hipFrame, 0, 0f, -0.48f, 0.02f)
        Matrix.rotateM(kneeFrame, 0, calfAngleX, 1f, 0f, 0f)
        drawInFrame(vpMatrix, shader, kneeFrame, sphereMesh, 0f, -0.02f, 0.01f, 0.098f, 0.098f, 0.098f, limeR, limeG, limeB)
        drawInFrame(vpMatrix, shader, kneeFrame, cylMesh, 0f, -0.24f, 0f, 0.088f, 0.46f, 0.088f, limeShadeR, limeShadeG, limeShadeB)

        Matrix.translateM(footFrame, 0, kneeFrame, 0, 0f, -0.46f, 0.03f)
        Matrix.rotateM(footFrame, 0, ankleAngleX, 1f, 0f, 0f)
        Matrix.rotateM(footFrame, 0, sideSign * -8f, 0f, 1f, 0f)

        drawInFrame(vpMatrix, shader, footFrame, sphereMesh, 0f, 0.0f, 0.0f, 0.074f, 0.068f, 0.074f, limeR, limeG, limeB)

        if (shoesId == "shoes_none") {
            GLES20.glUniform1f(shader.uSpecStrength, 0.78f)
            drawInFrame(vpMatrix, shader, footFrame, sphereMesh, 0f, -0.01f, 0.16f, 0.15f, 0.05f, 0.22f, orangePalmR, orangePalmG, orangePalmB)
            for (t in -1..1) {
                val toeX = t * 0.145f
                val toeZ = 0.40f - abs(t) * 0.04f
                drawInFrame(vpMatrix, shader, footFrame, sphereMesh, toeX * 0.72f, -0.01f, toeZ * 0.70f, 0.048f, 0.04f, 0.15f, orangePalmR, orangePalmG, orangePalmB)
                drawInFrame(vpMatrix, shader, footFrame, sphereMesh, toeX, -0.01f, toeZ, 0.068f, 0.052f, 0.072f, orangeTipR, orangeTipG, orangeTipB)
            }
        } else {
            // Styled sneakers, neon runners, lunar boots, or Norse winged greaves!
            GLES20.glUniform1f(shader.uPatternMode, 0f)
            GLES20.glUniform1f(shader.uSpecStrength, 0.65f)
            val (sr, sg, sb, soleR, soleG, soleB) = when (shoesId) {
                "shoes_tokyo" -> floatArrayOf(0.08f, 0.10f, 0.16f, 1.0f, 0.22f, 0.68f)
                "shoes_lunar" -> floatArrayOf(0.88f, 0.92f, 0.98f, 0.96f, 0.74f, 0.22f)
                "shoes_valk" -> floatArrayOf(0.76f, 0.56f, 0.22f, 0.30f, 0.94f, 0.78f)
                else -> floatArrayOf(0.92f, 0.18f, 0.24f, 0.95f, 0.95f, 0.98f)
            }
            drawInFrame(vpMatrix, shader, footFrame, boxMesh, 0f, 0.02f, 0.14f, 0.28f, 0.18f, 0.48f, sr, sg, sb)
            drawInFrame(vpMatrix, shader, footFrame, boxMesh, 0f, -0.06f, 0.15f, 0.30f, 0.07f, 0.52f, soleR, soleG, soleB)
            if (shoesId == "shoes_valk") {
                drawInFrame(vpMatrix, shader, footFrame, boxMesh, sideSign * 0.18f, 0.16f, -0.08f, 0.05f, 0.24f, 0.26f, 0.98f, 0.96f, 0.90f, rotX = -20f)
            }
            GLES20.glUniform1f(shader.uPatternMode, 2f)
        }

        // Rocket Boots ankle thruster pods when Rocket Boots upgrade is stacked!
        if (hasRocketBoots) {
            GLES20.glUniform1f(shader.uPatternMode, 0f)
            drawInFrame(vpMatrix, shader, footFrame, cylMesh, sideSign * 0.16f, 0.08f, -0.10f, 0.07f, 0.20f, 0.07f, 0.96f, 0.46f, 0.10f)
            GLES20.glUniform1f(shader.uPatternMode, 2f)
        }

        GLES20.glUniform1f(shader.uSpecStrength, 0.42f)
    }

    private fun drawGeckoArm(
        vpMatrix: FloatArray,
        shader: LitShader,
        shX: Float, shY: Float, shZ: Float,
        shRotX: Float, shRotZ: Float,
        elbowRotX: Float, wristRotX: Float,
        sideSign: Float,
        hasBracelet: Boolean,
        glovesId: String
    ) {
        Matrix.translateM(shoulderFrame, 0, torsoMat, 0, shX, shY, shZ)
        Matrix.rotateM(shoulderFrame, 0, shRotZ, 0f, 0f, 1f)
        Matrix.rotateM(shoulderFrame, 0, shRotX, 1f, 0f, 0f)

        drawInFrame(vpMatrix, shader, shoulderFrame, sphereMesh, 0f, -0.03f, 0f, 0.112f, 0.112f, 0.112f, creamR, creamG, creamB)
        drawInFrame(vpMatrix, shader, shoulderFrame, cylMesh, 0f, -0.24f, 0f, 0.095f, 0.42f, 0.095f, skyBlueR, skyBlueG, skyBlueB)

        Matrix.translateM(elbowFrame, 0, shoulderFrame, 0, 0f, -0.44f, 0.01f)
        Matrix.rotateM(elbowFrame, 0, elbowRotX, 1f, 0f, 0f)
        drawInFrame(vpMatrix, shader, elbowFrame, sphereMesh, 0f, 0f, 0f, 0.090f, 0.090f, 0.090f, limeR, limeG, limeB)
        drawInFrame(vpMatrix, shader, elbowFrame, cylMesh, 0f, -0.21f, 0.01f, 0.076f, 0.40f, 0.076f, limeR, limeG, limeB)

        if (hasBracelet) {
            GLES20.glUniform1f(shader.uPatternMode, 0f)
            drawInFrame(vpMatrix, shader, elbowFrame, cylMesh, 0f, -0.34f, 0.015f, 0.105f, 0.075f, 0.105f, braceletR, braceletG, braceletB)
            GLES20.glUniform1f(shader.uPatternMode, 2f)
        }

        Matrix.translateM(wristFrame, 0, elbowFrame, 0, sideSign * 0.01f, -0.41f, 0.02f)
        Matrix.rotateM(wristFrame, 0, wristRotX, 1f, 0f, 0f)

        val palmR: Float; val palmG: Float; val palmB: Float
        val tipR: Float; val tipG: Float; val tipB: Float
        when (glovesId) {
            "gloves_cyber" -> {
                palmR = 0.08f; palmG = 0.10f; palmB = 0.16f
                tipR = 0.18f; tipG = 0.92f; tipB = 1.0f
            }
            "gloves_astro" -> {
                palmR = 0.90f; palmG = 0.93f; palmB = 0.98f
                tipR = 0.98f; tipG = 0.56f; tipB = 0.12f
            }
            "gloves_gold" -> {
                palmR = 0.96f; palmG = 0.78f; palmB = 0.22f
                tipR = 1.0f; tipG = 0.92f; tipB = 0.42f
            }
            "gloves_runic" -> {
                palmR = 0.20f; palmG = 0.30f; palmB = 0.36f
                tipR = 0.22f; tipG = 1.0f; tipB = 0.80f
            }
            else -> {
                palmR = orangePalmR; palmG = orangePalmG; palmB = orangePalmB
                tipR = orangeTipR; tipG = orangeTipG; tipB = orangeTipB
            }
        }

        GLES20.glUniform1f(shader.uSpecStrength, 0.82f)
        drawInFrame(vpMatrix, shader, wristFrame, sphereMesh, 0f, -0.03f, 0.03f, 0.125f, 0.065f, 0.125f, palmR, palmG, palmB)
        val fingerX = floatArrayOf(-0.145f, -0.048f, 0.048f, 0.145f)
        val fingerZ = floatArrayOf(0.09f, 0.15f, 0.15f, 0.08f)
        for (i in 0 until 4) {
            drawInFrame(vpMatrix, shader, wristFrame, sphereMesh, fingerX[i] * 0.72f, -0.09f, fingerZ[i] * 0.72f, 0.038f, 0.085f, 0.038f, palmR, palmG, palmB)
            drawInFrame(vpMatrix, shader, wristFrame, sphereMesh, fingerX[i], -0.15f, fingerZ[i], 0.056f, 0.056f, 0.056f, tipR, tipG, tipB)
        }
        GLES20.glUniform1f(shader.uSpecStrength, 0.42f)
    }

    private fun drawInFrame(
        vpMatrix: FloatArray,
        shader: LitShader,
        worldFrameMat: FloatArray,
        mesh: Mesh,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        rotX: Float = 0f,
        rotY: Float = 0f
    ) {
        System.arraycopy(worldFrameMat, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(partMat, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(partMat, 0, rotX, 1f, 0f, 0f)
        Matrix.scaleM(partMat, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMat, 0, vpMatrix, 0, partMat, 0)
        GLES20.glUniformMatrix4fv(shader.uModel, 1, false, partMat, 0)
        GLES20.glUniformMatrix4fv(shader.uMvp, 1, false, mvpMat, 0)
        GLES20.glUniform3f(shader.uColor, r, g, b)
        mesh.draw(shader.aPos, shader.aNormal)
    }

    private operator fun FloatArray.component6(): Float = this[5]
}
