package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class CroakRushRenderer(
    private val engine: GameEngine
) : GLSurfaceView.Renderer {

    private lateinit var skyShader: SkyShader
    private lateinit var streetShader: StreetShader
    private lateinit var buildingShader: BuildingShader
    private lateinit var litShader: LitShader
    private lateinit var emissiveShader: EmissiveShader

    private lateinit var boxMesh: Mesh
    private lateinit var sphereMesh: Mesh
    private lateinit var cylMesh: Mesh
    private lateinit var coneMesh: Mesh
    private lateinit var ringMesh: Mesh
    private lateinit var discMesh: Mesh
    private lateinit var beaconTubeMesh: Mesh
    private lateinit var screenQuadMesh: Mesh
    private lateinit var frogRenderer: FrogRenderer

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var aspectRatio: Float = 16f / 9f
    private var lastFrameNanos: Long = 0L

    // Pre-allocated 3D raindrop streak offsets (zero GC per frame)
    private val rainCount = 128
    private val rainX = FloatArray(rainCount)
    private val rainY = FloatArray(rainCount)
    private val rainZ = FloatArray(rainCount)
    private val rainSpeed = FloatArray(rainCount)
    private val rainLen = FloatArray(rainCount)

    // Pre-allocated rooftop rain splash ripple offsets
    private val splashCount = 18
    private val splashX = FloatArray(splashCount)
    private val splashZ = FloatArray(splashCount)
    private val splashPhase = FloatArray(splashCount)

    // Realistic street traffic car paint colors
    private val carColors = arrayOf(
        floatArrayOf(0.95f, 0.72f, 0.12f), // Taxi yellow
        floatArrayOf(0.68f, 0.72f, 0.78f), // Metallic silver
        floatArrayOf(0.18f, 0.22f, 0.28f), // Midnight slate
        floatArrayOf(0.76f, 0.14f, 0.18f), // Crimson sedan
        floatArrayOf(0.16f, 0.36f, 0.74f)  // Electric blue
    )

    init {
        var seed = 1337L
        fun nextF(): Float {
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            return seed.toFloat() / 0x7fffffffL
        }
        for (i in 0 until rainCount) {
            rainX[i] = (nextF() - 0.5f) * 44f
            rainY[i] = nextF() * 34f
            rainZ[i] = (nextF() - 0.5f) * 44f
            rainSpeed[i] = 28f + nextF() * 14f
            rainLen[i] = 1.6f + nextF() * 1.4f
        }
        for (i in 0 until splashCount) {
            splashX[i] = (nextF() - 0.5f) * 14f
            splashZ[i] = (nextF() - 0.5f) * 14f
            splashPhase[i] = nextF()
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.04f, 0.06f, 0.14f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        skyShader = SkyShader()
        streetShader = StreetShader()
        buildingShader = BuildingShader()
        litShader = LitShader()
        emissiveShader = EmissiveShader()

        // Higher-tessellation PS3-tier silhouettes for hero & world objects
        boxMesh = MeshFactory.createBox()
        sphereMesh = MeshFactory.createSphere(stacks = 18, slices = 24)
        cylMesh = MeshFactory.createCylinder(segments = 20)
        coneMesh = MeshFactory.createCylinder(segments = 20, topRadius = 0.06f, bottomRadius = 1.0f)
        ringMesh = MeshFactory.createRing(majorSegs = 28, minorSegs = 12, tube = 0.13f)
        discMesh = MeshFactory.createDisc(segments = 24)
        beaconTubeMesh = MeshFactory.createBeaconTube(segments = 18)
        screenQuadMesh = MeshFactory.createScreenQuad()
        frogRenderer = FrogRenderer(sphereMesh, boxMesh, cylMesh, discMesh)

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspectRatio = if (height > 0) width.toFloat() / height.toFloat() else 16f / 9f
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        engine.step(dt)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Volumetric Twilight Cloud Sky Dome with Moon & Storms
        drawSky()

        // Setup 3D Perspective Camera (dynamic FOV punch on grapple/fly catch!)
        val fov = (58f + engine.fovKick).coerceIn(54f, 76f)
        Matrix.perspectiveM(projMatrix, 0, fov, aspectRatio, 0.4f, 300f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            engine.camPos.x, engine.camPos.y, engine.camPos.z,
            engine.camTarget.x, engine.camTarget.y, engine.camTarget.z,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 2. Detailed Wet Asphalt City Street Canyon (lane lines, crosswalks, lamp pools, reflections)
        drawStreets()

        // 3. Detailed Skyscrapers with Wet Rooftop Puddles, Ripples, Parallax Windows & Parapets
        drawBuildings()

        // 4. Sculpted Multi-Part Rooftop Props (AC fans, Penthouses, Braced Water Towers, Helipads, Skylights, Billboards)
        drawRooftopProps()

        // 5. Realistic 3D Moving Street Cars with Wet-Road Headlight Cones & Taillight Bars
        drawStreetTraffic()

        // 6. Low-Lying Volumetric Twilight Canyon Mist Sheets between Towers
        drawCanyonMist()

        // 7. Glowing Grapple Anchor Pylons & Lock Reticle
        drawGrappleAnchors()

        // 8. Articulated Wet-Shaded Bipedal Frog Hero
        frogRenderer.drawFrog(engine, vpMatrix, litShader, emissiveShader)
        if (engine.shieldTimeLeft > 0f && engine.shieldCharges > 0 && !engine.ragdoll.active) {
            drawBirdShield()
        }

        // 9. Single Oversized Glowing Target Fly + Sky Beacon Beam + Floor Glow
        drawTargetFly()

        // 10. Stretchy Pink Tongue Grapple Whip
        if (engine.isTongueActive) {
            drawTongue()
        }

        // 11. Feathered Diving Predator Birds & Rooftop Landing Ring
        drawPredatorBirds()

        // 12. Distant Jagged Storm Lightning Bolt
        if (engine.lightningFlash > 0.25f) {
            drawLightningBolt()
        }

        // 13. Floating City Motes & Celebratory Burst Particles
        drawMotesAndParticles()

        // 14. Dynamic 3D Rain Streaks & Rooftop Impact Splash Rings
        if (engine.rainIntensity > 0.02f) {
            drawRain()
            drawRainSplashes()
        }
    }

    private fun drawSky() {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(skyShader.program)
        GLES20.glUniform1f(skyShader.uTime, engine.elapsedTime)
        GLES20.glUniform1f(skyShader.uCamYaw, engine.camYawDeg)
        GLES20.glUniform1f(skyShader.uCamPitch, engine.camPitchDeg)
        GLES20.glUniform1f(skyShader.uOvercast, engine.overcast)
        GLES20.glUniform1f(skyShader.uLightning, engine.lightningFlash)
        GLES20.glUniform1f(skyShader.uWorldTheme, engine.worldTheme.ordinal.toFloat())
        screenQuadMesh.draw(skyShader.aPos, -1, skyShader.aUv)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    private fun drawStreets() {
        val floorSize = 380f * engine.citySpread
        GLES20.glUseProgram(streetShader.program)
        GLES20.glUniform3f(streetShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(streetShader.uCitySpread, engine.citySpread)
        GLES20.glUniform1f(streetShader.uWetness, engine.rainIntensity)
        GLES20.glUniform1f(streetShader.uFogDensity, engine.fogDensity)
        GLES20.glUniform3f(streetShader.uFogColor, engine.fogColorR, engine.fogColorG, engine.fogColorB)
        GLES20.glUniform1f(streetShader.uLightning, engine.lightningFlash)
        GLES20.glUniform1f(streetShader.uWorldTheme, engine.worldTheme.ordinal.toFloat())

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, -0.5f, 0f)
        Matrix.scaleM(modelMatrix, 0, floorSize, 1.0f, floorSize)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(streetShader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(streetShader.uMvp, 1, false, mvpMatrix, 0)
        boxMesh.draw(streetShader.aPos)
    }

    private fun drawBuildings() {
        GLES20.glUseProgram(buildingShader.program)
        GLES20.glUniform3f(buildingShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(buildingShader.uTime, engine.elapsedTime)
        GLES20.glUniform1f(buildingShader.uFogDensity, engine.fogDensity)
        GLES20.glUniform3f(buildingShader.uFogColor, engine.fogColorR, engine.fogColorG, engine.fogColorB)
        GLES20.glUniform1f(buildingShader.uLightning, engine.lightningFlash)
        GLES20.glUniform1f(buildingShader.uWetness, engine.rainIntensity)
        GLES20.glUniform1f(buildingShader.uWorldTheme, engine.worldTheme.ordinal.toFloat())

        val buildings = engine.world.buildings
        for (i in 0 until buildings.size) {
            val b = buildings[i]
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, b.centerX, b.height * 0.5f, b.centerZ)
            Matrix.scaleM(modelMatrix, 0, b.halfW * 2f, b.height, b.halfD * 2f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(buildingShader.uModel, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(buildingShader.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform3f(buildingShader.uBaseColor, b.colorR, b.colorG, b.colorB)
            GLES20.glUniform3f(buildingShader.uRoofColor, b.roofColorR, b.roofColorG, b.roofColorB)
            GLES20.glUniform1f(buildingShader.uSeed, b.windowSeed)
            GLES20.glUniform1f(buildingShader.uWindowScale, if (b.isPlayable) 1.0f else 0.78f)
            GLES20.glUniform1f(buildingShader.uHeight, b.height)
            boxMesh.draw(buildingShader.aPos, buildingShader.aNormal)
        }

        // Architectural concrete parapet coping walls around every playable rooftop
        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 3f)
        GLES20.glUniform1f(litShader.uSpecStrength, 0.24f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.20f)
        GLES20.glUniform3f(litShader.uRimColor, 0.52f, 0.64f, 0.90f)
        bindLitWeather()

        for (i in 0 until engine.world.playableBuildings.size) {
            val b = engine.world.playableBuildings[i]
            val pH = 0.52f
            val pT = 0.42f
            val pY = b.height + pH * 0.5f - 0.04f
            val cr = (b.roofColorR * 1.12f).coerceAtMost(1f)
            val cg = (b.roofColorG * 1.12f).coerceAtMost(1f)
            val cb = (b.roofColorB * 1.12f).coerceAtMost(1f)
            drawLitMesh(boxMesh, b.centerX, pY, b.minZ + pT * 0.5f, b.halfW * 2f, pH, pT, cr, cg, cb)
            drawLitMesh(boxMesh, b.centerX, pY, b.maxZ - pT * 0.5f, b.halfW * 2f, pH, pT, cr, cg, cb)
            drawLitMesh(boxMesh, b.minX + pT * 0.5f, pY, b.centerZ, pT, pH, b.halfD * 2f - pT * 2f, cr, cg, cb)
            drawLitMesh(boxMesh, b.maxX - pT * 0.5f, pY, b.centerZ, pT, pH, b.halfD * 2f - pT * 2f, cr, cg, cb)
        }

        // Crisp rooftop neon edge trim perched cleanly on the parapet coping lip
        GLES20.glUseProgram(emissiveShader.program)
        for (i in 0 until engine.world.playableBuildings.size) {
            val b = engine.world.playableBuildings[i]
            val rgb = engine.world.getAccentRgb(b.accentColorIndex)
            val isFlyBuilding = (b.id == engine.fly.buildingId)
            val r = if (isFlyBuilding) 1.0f else rgb[0]
            val g = if (isFlyBuilding) 0.88f else rgb[1]
            val bl = if (isFlyBuilding) 0.12f else rgb[2]
            val thick = if (isFlyBuilding) 0.30f else 0.16f
            val trimY = b.height + 0.52f
            val a = if (isFlyBuilding) 0.96f else if (b.accentColorIndex >= 0) 0.82f else 0.35f

            drawEmissiveBox(b.centerX, trimY, b.minZ + 0.08f, b.halfW * 2f + thick, thick * 0.65f, thick, r, g, bl, a)
            drawEmissiveBox(b.centerX, trimY, b.maxZ - 0.08f, b.halfW * 2f + thick, thick * 0.65f, thick, r, g, bl, a)
            drawEmissiveBox(b.minX + 0.08f, trimY, b.centerZ, thick, thick * 0.65f, b.halfD * 2f + thick, r, g, bl, a)
            drawEmissiveBox(b.maxX - 0.08f, trimY, b.centerZ, thick, thick * 0.65f, b.halfD * 2f + thick, r, g, bl, a)
        }
    }

    private fun drawRooftopProps() {
        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 3f)
        GLES20.glUniform1f(litShader.uSpecStrength, 0.28f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.24f)
        GLES20.glUniform3f(litShader.uRimColor, 0.55f, 0.68f, 0.95f)
        bindLitWeather()

        val t = engine.elapsedTime
        val props = engine.world.props
        for (i in 0 until props.size) {
            val p = props[i]
            when (p.type) {
                PropType.AC_UNIT -> {
                    // Main galvanized housing
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.5f, p.z, p.w, p.h, p.d, 0.44f, 0.48f, 0.56f)
                    // Dark recessed fan shroud on top + spinning fan blades!
                    drawLitMesh(cylMesh, p.x - p.w * 0.16f, p.y + p.h + 0.04f, p.z, p.d * 0.34f, 0.08f, p.d * 0.34f, 0.10f, 0.12f, 0.16f)
                    drawLitMesh(boxMesh, p.x - p.w * 0.16f, p.y + p.h + 0.06f, p.z, p.d * 0.56f, 0.04f, 0.10f, 0.24f, 0.28f, 0.34f, t * 240f + p.x * 20f)
                    drawLitMesh(boxMesh, p.x - p.w * 0.16f, p.y + p.h + 0.06f, p.z, 0.10f, 0.04f, p.d * 0.56f, 0.24f, 0.28f, 0.34f, t * 240f + p.x * 20f)
                    // Side ventilation louver bar & duct box
                    drawLitMesh(boxMesh, p.x + p.w * 0.58f, p.y + p.h * 0.35f, p.z, 0.36f, p.h * 0.55f, p.d * 0.5f, 0.36f, 0.40f, 0.48f)
                }
                PropType.PENTHOUSE -> {
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.5f, p.z, p.w, p.h, p.d, 0.30f, 0.32f, 0.40f)
                    // Overhanging concrete coping roof + rooftop hatch box
                    drawLitMesh(boxMesh, p.x, p.y + p.h + 0.14f, p.z, p.w + 0.38f, 0.24f, p.d + 0.38f, 0.38f, 0.41f, 0.50f)
                    drawLitMesh(boxMesh, p.x + p.w * 0.2f, p.y + p.h + 0.36f, p.z - p.d * 0.2f, 0.72f, 0.28f, 0.72f, 0.24f, 0.27f, 0.34f)
                    // Recessed rooftop doorway frame
                    drawLitMesh(boxMesh, p.x, p.y + 0.92f, p.z + p.d * 0.51f, 0.92f, 1.82f, 0.10f, 0.15f, 0.17f, 0.22f)
                }
                PropType.WATER_TOWER -> {
                    val legH = p.h * 0.42f
                    val ox = p.w * 0.32f
                    // Steel stilt legs
                    drawLitMesh(cylMesh, p.x - ox, p.y + legH * 0.5f, p.z - ox, 0.14f, legH, 0.14f, 0.20f, 0.22f, 0.26f)
                    drawLitMesh(cylMesh, p.x + ox, p.y + legH * 0.5f, p.z - ox, 0.14f, legH, 0.14f, 0.20f, 0.22f, 0.26f)
                    drawLitMesh(cylMesh, p.x - ox, p.y + legH * 0.5f, p.z + ox, 0.14f, legH, 0.14f, 0.20f, 0.22f, 0.26f)
                    drawLitMesh(cylMesh, p.x + ox, p.y + legH * 0.5f, p.z + ox, 0.14f, legH, 0.14f, 0.20f, 0.22f, 0.26f)
                    // Horizontal steel ring braces
                    drawLitMesh(boxMesh, p.x, p.y + legH * 0.55f, p.z - ox, ox * 2f, 0.08f, 0.08f, 0.18f, 0.20f, 0.24f)
                    drawLitMesh(boxMesh, p.x, p.y + legH * 0.55f, p.z + ox, ox * 2f, 0.08f, 0.08f, 0.18f, 0.20f, 0.24f)
                    drawLitMesh(boxMesh, p.x - ox, p.y + legH * 0.55f, p.z, 0.08f, 0.08f, ox * 2f, 0.18f, 0.20f, 0.24f)
                    drawLitMesh(boxMesh, p.x + ox, p.y + legH * 0.55f, p.z, 0.08f, 0.08f, ox * 2f, 0.18f, 0.20f, 0.24f)
                    // Cedar stave tank + dark iron compression hoops
                    val tankH = p.h * 0.42f
                    val tankY = p.y + legH + tankH * 0.5f
                    drawLitMesh(cylMesh, p.x, tankY, p.z, p.w * 0.48f, tankH, p.d * 0.48f, 0.46f, 0.30f, 0.18f)
                    drawLitMesh(cylMesh, p.x, tankY - tankH * 0.30f, p.z, p.w * 0.495f, 0.10f, p.d * 0.495f, 0.12f, 0.13f, 0.16f)
                    drawLitMesh(cylMesh, p.x, tankY, p.z, p.w * 0.495f, 0.10f, p.d * 0.495f, 0.12f, 0.13f, 0.16f)
                    drawLitMesh(cylMesh, p.x, tankY + tankH * 0.30f, p.z, p.w * 0.495f, 0.10f, p.d * 0.495f, 0.12f, 0.13f, 0.16f)
                    // Conical slate roof + lightning finial spike
                    drawLitMesh(coneMesh, p.x, p.y + legH + tankH + 0.45f, p.z, p.w * 0.55f, 0.95f, p.d * 0.55f, 0.20f, 0.23f, 0.29f)
                    drawLitMesh(cylMesh, p.x, p.y + legH + tankH + 1.18f, p.z, 0.04f, 0.65f, 0.04f, 0.42f, 0.46f, 0.56f)
                }
                PropType.ANTENNA -> {
                    drawLitMesh(cylMesh, p.x, p.y + p.h * 0.5f, p.z, 0.10f, p.h, 0.10f, 0.48f, 0.54f, 0.64f)
                    // Radio dipole crossbars
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.72f, p.z, 1.45f, 0.06f, 0.06f, 0.44f, 0.50f, 0.60f)
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.52f, p.z, 0.06f, 0.06f, 1.10f, 0.44f, 0.50f, 0.60f)
                }
                PropType.BILLBOARD -> {
                    // Structural steel cabinet + twin support legs to roof
                    drawLitMesh(boxMesh, p.x, p.y, p.z, p.w + 0.36f, p.h + 0.36f, p.d, 0.12f, 0.14f, 0.20f, p.rotY)
                    val legOffset = p.w * 0.34f
                    val ox = if (p.rotY == 0f) legOffset else 0f
                    val oz = if (p.rotY == 0f) 0f else legOffset
                    drawLitMesh(cylMesh, p.x - ox, p.y - p.h * 0.5f - 0.55f, p.z - oz, 0.12f, 1.3f, 0.12f, 0.20f, 0.23f, 0.30f)
                    drawLitMesh(cylMesh, p.x + ox, p.y - p.h * 0.5f - 0.55f, p.z + oz, 0.12f, 1.3f, 0.12f, 0.20f, 0.23f, 0.30f)
                }
                PropType.SKYLIGHT -> {
                    // Raised dark anodized aluminum frame
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.35f, p.z, p.w + 0.24f, p.h * 0.7f, p.d + 0.24f, 0.16f, 0.19f, 0.25f)
                    // Crossbar mullions
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.78f, p.z, p.w + 0.18f, 0.10f, 0.10f, 0.14f, 0.17f, 0.22f)
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.78f, p.z, 0.10f, 0.10f, p.d + 0.18f, 0.14f, 0.17f, 0.22f)
                }
                PropType.HELIPAD -> {
                    drawLitMesh(cylMesh, p.x, p.y + p.h * 0.5f, p.z, p.w * 0.55f, p.h, p.d * 0.55f, 0.20f, 0.22f, 0.28f)
                }
                PropType.TORII_ARCH -> {
                    // Iconic Japanese vermilion rooftop Torii gate!
                    val r = 0.88f; val g = 0.14f; val b = 0.18f
                    val spread = p.w * 0.36f
                    val offX = if (p.rotY == 0f) spread else 0f
                    val offZ = if (p.rotY == 0f) 0f else spread
                    drawLitMesh(cylMesh, p.x - offX, p.y + p.h * 0.5f, p.z - offZ, 0.24f, p.h, 0.24f, r, g, b)
                    drawLitMesh(cylMesh, p.x + offX, p.y + p.h * 0.5f, p.z + offZ, 0.24f, p.h, 0.24f, r, g, b)
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.78f, p.z, p.w * 0.92f, 0.28f, 0.34f, r, g, b, p.rotY)
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 0.98f, p.z, p.w * 1.15f, 0.38f, 0.54f, r * 0.92f, g * 0.85f, b * 0.85f, p.rotY)
                    drawLitMesh(boxMesh, p.x, p.y + p.h * 1.05f, p.z, p.w * 1.22f, 0.14f, 0.62f, 0.08f, 0.08f, 0.10f, p.rotY)
                }
                PropType.LUNAR_DOME -> {
                    // Pressurized metallic base ring + ribbed geodesic collar
                    drawLitMesh(cylMesh, p.x, p.y + 0.28f, p.z, p.w * 0.54f, 0.56f, p.d * 0.54f, 0.52f, 0.58f, 0.68f)
                    drawLitMesh(cylMesh, p.x, p.y + 0.58f, p.z, p.w * 0.50f, 0.16f, p.d * 0.50f, 0.26f, 0.32f, 0.42f)
                }
                PropType.PALM_TREE -> {
                    // Hollywood rooftop palm trunk + arching green fronds!
                    drawLitMesh(cylMesh, p.x, p.y + p.h * 0.48f, p.z, 0.20f, p.h * 0.96f, 0.20f, 0.46f, 0.30f, 0.18f)
                    for (f in 0 until 5) {
                        val ang = f * 72f + p.x * 13f
                        val rad = ang * MathUtil.DEG_TO_RAD
                        drawLitMesh(
                            boxMesh,
                            p.x + sin(rad) * 1.15f, p.y + p.h * 0.96f, p.z + cos(rad) * 1.15f,
                            0.55f, 0.12f, 2.25f,
                            0.18f, 0.54f, 0.22f,
                            rotY = ang
                        )
                    }
                }
                PropType.BRAZIER -> {
                    // Valhalla carved stone & gilded bronze fire basin!
                    drawLitMesh(cylMesh, p.x, p.y + 0.65f, p.z, 0.46f, 1.3f, 0.46f, 0.24f, 0.26f, 0.30f)
                    drawLitMesh(cylMesh, p.x, p.y + 1.42f, p.z, 0.72f, 0.38f, 0.72f, 0.78f, 0.60f, 0.22f)
                }
            }
        }

        // Emissive lights, warm stairwell glow, skylights, helipad H & blinking beacon halos!
        GLES20.glUseProgram(emissiveShader.program)
        for (i in 0 until props.size) {
            val p = props[i]
            when (p.type) {
                PropType.PENTHOUSE -> {
                    // Warm lit rooftop exit doorway window pane
                    drawEmissiveBox(p.x, p.y + 1.25f, p.z + p.d * 0.55f, 0.48f, 0.42f, 0.04f, 1.0f, 0.78f, 0.40f, 0.90f)
                }
                PropType.ANTENNA -> {
                    val blink = 0.42f + 0.58f * sin(t * 3.6f + p.x * 0.2f + p.z * 0.15f)
                    drawEmissiveSphere(p.x, p.y + p.h + 0.18f, p.z, 0.26f + blink * 0.14f, p.accentR, p.accentG, p.accentB, blink)
                    drawGlowHalo(p.x, p.y + p.h + 0.18f, p.z, 1.8f + blink * 0.8f, p.accentR, p.accentG, p.accentB, blink * 0.42f)
                }
                PropType.BILLBOARD -> {
                    val pulse = 0.86f + 0.14f * sin(t * 2.1f + p.x * 0.12f)
                    drawEmissiveBox(p.x, p.y, p.z, p.w, p.h, p.d + 0.08f, p.accentR * pulse, p.accentG * pulse, p.accentB * pulse, 0.94f, p.rotY)
                    // Soft neon spill glow pool on rooftop below billboard
                    drawGlowHalo(p.x, p.y - 2.04f, p.z, p.w * 1.1f, p.accentR, p.accentG, p.accentB, 0.26f * pulse)
                }
                PropType.SKYLIGHT -> {
                    drawEmissiveBox(p.x, p.y + p.h * 0.74f, p.z, p.w, 0.08f, p.d, p.accentR, p.accentG, p.accentB, 0.88f)
                }
                PropType.HELIPAD -> {
                    // Crisp golden helipad circle + H marking + perimeter amber lights
                    drawEmissiveRing(p.x, p.y + p.h + 0.03f, p.z, p.w * 0.42f, 0f, 0f, 1.0f, 0.84f, 0.16f, 0.90f)
                    drawEmissiveBox(p.x - 0.65f, p.y + p.h + 0.03f, p.z, 0.22f, 0.04f, 1.65f, 1.0f, 0.90f, 0.30f, 0.92f)
                    drawEmissiveBox(p.x + 0.65f, p.y + p.h + 0.03f, p.z, 0.22f, 0.04f, 1.65f, 1.0f, 0.90f, 0.30f, 0.92f)
                    drawEmissiveBox(p.x, p.y + p.h + 0.03f, p.z, 1.4f, 0.04f, 0.22f, 1.0f, 0.90f, 0.30f, 0.92f)
                    val pulse = 0.55f + 0.45f * sin(t * 4.2f)
                    for (c in 0 until 4) {
                        val a = c * (PI * 0.5).toFloat() + 0.785f
                        drawEmissiveSphere(
                            p.x + cos(a) * (p.w * 0.48f), p.y + p.h + 0.10f, p.z + sin(a) * (p.d * 0.48f),
                            0.14f, 1.0f, 0.72f, 0.12f, pulse
                        )
                    }
                }
                PropType.LUNAR_DOME -> {
                    drawEmissiveSphere(p.x, p.y + 0.62f, p.z, p.w * 0.46f, 0.36f, 0.88f, 1.0f, 0.38f)
                    drawEmissiveRing(p.x, p.y + 0.62f, p.z, p.w * 0.50f, 0f, t * 24f, 0.52f, 0.96f, 1.0f, 0.78f)
                }
                PropType.BRAZIER -> {
                    val flicker = 0.78f + 0.22f * sin(t * 9.5f + p.x)
                    drawEmissiveSphere(p.x, p.y + 1.85f, p.z, 0.52f * flicker, 0.28f, 1.0f, 0.72f, 0.92f)
                    drawGlowHalo(p.x, p.y + 2.0f, p.z, 3.2f * flicker, 0.22f, 0.96f, 0.68f, 0.44f)
                }
                else -> Unit
            }
        }
    }

    private fun drawStreetTraffic() {
        val cars = engine.world.cars

        // 1. Solid sculpted 3D painted car bodies & greenhouses
        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 0f)
        GLES20.glUniform1f(litShader.uSpecStrength, 0.72f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.35f)
        GLES20.glUniform3f(litShader.uRimColor, 0.65f, 0.78f, 1.0f)
        bindLitWeather()

        for (i in 0 until cars.size) {
            val c = cars[i]
            val rgb = carColors[c.colorIndex % carColors.size]
            val isX = c.dirX != 0f
            val bodyW = if (isX) 3.4f else 1.55f
            val bodyD = if (isX) 1.55f else 3.4f
            drawLitMesh(boxMesh, c.x, c.y, c.z, bodyW, 0.65f, bodyD, rgb[0], rgb[1], rgb[2])
            drawLitMesh(
                boxMesh,
                c.x - c.dirX * 0.2f, c.y + 0.52f, c.z - c.dirZ * 0.2f,
                bodyW * 0.56f, 0.52f, bodyD * 0.56f,
                0.10f, 0.14f, 0.22f
            )
        }

        // 2. Twin glowing headlights, wet-asphalt light cones & rear red taillight bars
        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        for (i in 0 until cars.size) {
            val c = cars[i]
            val isX = c.dirX != 0f
            val headX = c.x + c.dirX * 1.72f
            val headZ = c.z + c.dirZ * 1.72f
            val tailX = c.x - c.dirX * 1.72f
            val tailZ = c.z - c.dirZ * 1.72f
            drawEmissiveBox(
                headX, c.y + 0.05f, headZ,
                if (isX) 0.18f else 1.32f, 0.24f, if (isX) 1.32f else 0.18f,
                1.0f, 0.96f, 0.80f, 0.96f
            )
            // Forward wet-road headlight projection glow!
            drawGlowHalo(
                c.x + c.dirX * 4.2f, 0.12f, c.z + c.dirZ * 4.2f,
                3.4f + engine.rainIntensity * 1.6f,
                1.0f, 0.92f, 0.72f, 0.30f + engine.rainIntensity * 0.20f
            )
            drawEmissiveBox(
                tailX, c.y + 0.06f, tailZ,
                if (isX) 0.18f else 1.30f, 0.20f, if (isX) 1.30f else 0.18f,
                1.0f, 0.14f, 0.18f, 0.94f
            )
            drawGlowHalo(
                c.x - c.dirX * 3.0f, 0.12f, c.z - c.dirZ * 3.0f,
                2.0f + engine.rainIntensity * 1.2f,
                1.0f, 0.16f, 0.22f, 0.24f + engine.rainIntensity * 0.18f
            )
        }
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    /**
     * Soft translucent drifting twilight haze sheets floating in the skyscraper canyons
     * between ground level and mid-tower heights (intensifies in mist/rain/storm!).
     */
    private fun drawCanyonMist() {
        val baseAlpha = 0.08f + engine.fogDensity * 0.16f + engine.rainIntensity * 0.05f
        val sp = engine.citySpread
        val driftX = sin(engine.elapsedTime * 0.12f) * 8f
        val driftZ = cos(engine.elapsedTime * 0.09f) * 8f

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        val heights = floatArrayOf(8.5f, 14.2f, 19.8f)
        for (i in heights.indices) {
            val s = (92f + i * 24f) * sp
            val sign = if (i % 2 == 0) 1f else -1f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, engine.frogPos.x * 0.25f + driftX * sign, heights[i], engine.frogPos.z * 0.25f + driftZ * sign)
            Matrix.scaleM(modelMatrix, 0, s, 1f, s)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform3f(
                emissiveShader.uColor,
                engine.fogColorR * 1.15f + 0.05f,
                engine.fogColorG * 1.15f + 0.05f,
                engine.fogColorB * 1.15f + 0.08f
            )
            GLES20.glUniform1f(emissiveShader.uAlpha, baseAlpha * (1f - i * 0.22f))
            GLES20.glUniform1f(emissiveShader.uFadeV, 2f)
            discMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
        }

        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawGrappleAnchors() {
        val anchors = engine.world.anchors
        val best = engine.bestAnchor
        val t = engine.elapsedTime

        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 3f)
        GLES20.glUniform1f(litShader.uSpecStrength, 0.45f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.38f)
        GLES20.glUniform3f(litShader.uRimColor, 1f, 0.4f, 0.75f)
        bindLitWeather()
        for (i in 0 until anchors.size) {
            val a = anchors[i]
            drawLitMesh(cylMesh, a.x, a.y - 2.0f, a.z, 0.14f, 4.0f, 0.14f, 0.28f, 0.32f, 0.44f)
            // Anchor base flange collar
            drawLitMesh(cylMesh, a.x, a.y - 3.92f, a.z, 0.42f, 0.18f, 0.42f, 0.20f, 0.24f, 0.32f)
        }

        GLES20.glUseProgram(emissiveShader.program)
        for (i in 0 until anchors.size) {
            val a = anchors[i]
            val isTarget = best != null && best.id == a.id
            val pulse = 1f + sin(t * 5f + a.id) * 0.12f
            val g = if (isTarget) 0.40f else 0.28f
            val b = if (isTarget) 0.78f else 0.60f
            drawEmissiveSphere(a.x, a.y, a.z, (if (isTarget) 0.60f else 0.40f) * pulse, 1.0f, g, b, 0.96f)
            drawEmissiveRing(
                a.x, a.y, a.z,
                scale = if (isTarget) 1.45f * pulse else 0.88f,
                rotX = 90f,
                rotY = t * (if (isTarget) 180f else 75f) + a.id * 25f,
                r = if (isTarget) 1.0f else 0.30f,
                g = if (isTarget) 0.92f else 0.90f,
                b = if (isTarget) 0.25f else 1.0f,
                alpha = if (isTarget) 0.98f else 0.55f
            )
        }

        if (best != null && best.type != AnchorType.PYLON) {
            val pulse = 1.0f + sin(t * 10f) * 0.16f
            drawEmissiveSphere(best.x, best.y, best.z, 0.44f * pulse, 0.30f, 1.0f, 0.85f, 0.96f)
            drawEmissiveRing(
                best.x, best.y, best.z,
                scale = 1.45f * pulse,
                rotX = 90f,
                rotY = t * 210f,
                r = 0.28f, g = 1.0f, b = 0.86f, alpha = 0.96f
            )
            drawEmissiveRing(
                best.x, best.y, best.z,
                scale = 1.05f * pulse,
                rotX = 0f,
                rotY = -t * 160f,
                r = 1.0f, g = 0.90f, b = 0.28f, alpha = 0.90f
            )
        }
    }

    private fun drawTargetFly() {
        val f = engine.fly
        val t = engine.elapsedTime

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, f.x, f.baseY - 2.6f, f.z)
        Matrix.scaleM(modelMatrix, 0, 1.35f + sin(t * 4.5f) * 0.18f, 38f, 1.35f + sin(t * 4.5f) * 0.18f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(emissiveShader.uColor, 1.0f, 0.86f, 0.16f)
        GLES20.glUniform1f(emissiveShader.uAlpha, 0.28f)
        GLES20.glUniform1f(emissiveShader.uFadeV, 1f)
        beaconTubeMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)

        // Warm glowing light pool on the wet rooftop directly under the beacon!
        drawGlowHalo(f.x, f.baseY - 2.58f, f.z, 4.4f, 1.0f, 0.84f, 0.18f, 0.44f)

        val ringPulse = 1.75f + sin(t * 5.2f) * 0.35f
        drawEmissiveRing(f.x, f.baseY - 2.56f, f.z, ringPulse, 0f, t * 70f, 1.0f, 0.86f, 0.10f, 0.90f)
        drawEmissiveRing(f.x, f.y, f.z, 1.35f + sin(t * 6.5f) * 0.12f, 0f, -t * 110f, 1.0f, 0.94f, 0.35f, 0.78f)

        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)

        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 2f)
        GLES20.glUniform1f(litShader.uSpecStrength, 0.92f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.95f)
        GLES20.glUniform3f(litShader.uRimColor, 1.0f, 0.90f, 0.25f)
        bindLitWeather()

        val spinYaw = t * 90f
        drawLitMesh(sphereMesh, f.x, f.y, f.z, 0.65f, 0.52f, 0.82f, 0.18f, 0.28f, 0.22f, spinYaw)
        drawLitMesh(sphereMesh, f.x, f.y + 0.05f, f.z, 0.56f, 0.44f, 0.46f, 1.0f, 0.82f, 0.10f, spinYaw)
        val rad = spinYaw * MathUtil.DEG_TO_RAD
        val fwdX = sin(rad)
        val fwdZ = cos(rad)
        val rgtX = cos(rad)
        val rgtZ = -sin(rad)
        GLES20.glUniform1f(litShader.uPatternMode, 0f)
        drawLitMesh(sphereMesh, f.x + fwdX * 0.64f + rgtX * 0.22f, f.y + 0.12f, f.z + fwdZ * 0.64f + rgtZ * 0.22f, 0.24f, 0.24f, 0.24f, 1.0f, 0.22f, 0.12f)
        drawLitMesh(sphereMesh, f.x + fwdX * 0.64f - rgtX * 0.22f, f.y + 0.12f, f.z + fwdZ * 0.64f - rgtZ * 0.22f, 0.24f, 0.24f, 0.24f, 1.0f, 0.22f, 0.12f)

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val flap = sin(t * 48f) * 32f
        for (side in -1..1 step 2) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, f.x, f.y + 0.42f, f.z)
            Matrix.rotateM(modelMatrix, 0, spinYaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, side * (36f + flap), 0f, 0f, 1f)
            Matrix.translateM(modelMatrix, 0, side * 0.72f, 0.1f, -0.1f)
            Matrix.scaleM(modelMatrix, 0, 0.85f, 0.06f, 0.44f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform3f(emissiveShader.uColor, 0.82f, 0.98f, 1.0f)
            GLES20.glUniform1f(emissiveShader.uAlpha, 0.74f)
            GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
            sphereMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
        }
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawTongue() {
        val startX = engine.mouthWorldPos.x
        val startY = engine.mouthWorldPos.y
        val startZ = engine.mouthWorldPos.z
        val endX = engine.tongueTipPos.x
        val endY = engine.tongueTipPos.y
        val endZ = engine.tongueTipPos.z

        val dx = endX - startX
        val dy = endY - startY
        val dz = endZ - startZ
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)

        val midX = (startX + endX) * 0.5f
        val midY = (startY + endY) * 0.5f
        val midZ = (startZ + endZ) * 0.5f

        val dirX = dx / len
        val dirY = dy / len
        val dirZ = dz / len

        val dot = MathUtil.clamp(dirY, -1f, 1f)
        val angleDeg = acos(dot) * (180.0 / PI).toFloat()
        var ax = dirZ
        var az = -dirX
        val axLen = sqrt(ax * ax + az * az)
        if (axLen < 0.001f) { ax = 1f; az = 0f }

        GLES20.glUseProgram(litShader.program)
        GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uAlpha, 1f)
        GLES20.glUniform1f(litShader.uPatternMode, 2f)
        GLES20.glUniform1f(litShader.uSpecStrength, 0.96f)
        GLES20.glUniform1f(litShader.uRimStrength, 0.85f)
        GLES20.glUniform3f(litShader.uRimColor, 1.0f, 0.72f, 0.88f)
        bindLitWeather()

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, midX, midY, midZ)
        Matrix.rotateM(modelMatrix, 0, angleDeg, ax, 0f, az)
        Matrix.scaleM(modelMatrix, 0, 0.14f, len, 0.14f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(litShader.uColor, 1.0f, 0.28f, 0.56f)
        cylMesh.draw(litShader.aPos, litShader.aNormal)

        drawLitMesh(sphereMesh, endX, endY, endZ, 0.36f, 0.36f, 0.36f, 1.0f, 0.38f, 0.68f)
    }

    private fun drawPredatorBirds() {
        val birds = engine.birds
        if (birds.isEmpty()) return

        val birdMat = FloatArray(16)
        val partMat = FloatArray(16)

        for (i in 0 until birds.size) {
            val b = birds[i]
            val isDiving = b.state == BirdState.DIVING
            val isLocked = b.state == BirdState.LOCK_ON

            // Subtle crisp rooftop landing circle when bird locks on or dives!
            if (isLocked || isDiving) {
                GLES20.glUseProgram(emissiveShader.program)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                GLES20.glDepthMask(false)
                GLES20.glDisable(GLES20.GL_CULL_FACE)

                val p = b.diveWarningProgress.coerceIn(0f, 1f)
                val ringScale = MathUtil.lerp(4.2f, 1.9f, p)
                val ringAlpha = if (isDiving) 0.92f else 0.45f + p * 0.48f
                drawEmissiveRing(
                    b.diveTargetX, b.diveTargetY - 0.85f, b.diveTargetZ,
                    scale = ringScale, rotX = 0f, rotY = engine.elapsedTime * 220f,
                    r = 1.0f, g = 0.14f, b = 0.22f, alpha = ringAlpha
                )
                drawEmissiveRing(
                    b.diveTargetX, b.diveTargetY - 0.85f, b.diveTargetZ,
                    scale = 1.85f, rotX = 0f, rotY = -engine.elapsedTime * 160f,
                    r = 1.0f, g = 0.38f, b = 0.12f, alpha = ringAlpha * 0.85f
                )

                GLES20.glEnable(GLES20.GL_CULL_FACE)
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }

            // Articulated Feathered Falcon / Hawk Raptor
            GLES20.glUseProgram(litShader.program)
            GLES20.glUniform3f(litShader.uCamPos, engine.camPos.x, engine.camPos.y, engine.camPos.z)
            GLES20.glUniform1f(litShader.uAlpha, 1f)
            GLES20.glUniform1f(litShader.uPatternMode, 4f) // Feathered raptor sheen!
            GLES20.glUniform1f(litShader.uSpecStrength, 0.32f)
            GLES20.glUniform1f(litShader.uRimStrength, if (isDiving || isLocked) 0.90f else 0.52f)
            GLES20.glUniform3f(
                litShader.uRimColor,
                if (isDiving || isLocked) 1.0f else 0.95f,
                if (isDiving || isLocked) 0.26f else 0.56f,
                if (isDiving || isLocked) 0.24f else 0.35f
            )
            bindLitWeather()

            Matrix.setIdentityM(birdMat, 0)
            Matrix.translateM(birdMat, 0, b.x, b.y, b.z)
            Matrix.rotateM(birdMat, 0, b.yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(birdMat, 0, b.pitchDeg, 1f, 0f, 0f)
            Matrix.rotateM(birdMat, 0, b.bankDeg, 0f, 0f, 1f)

            val featherR = 0.22f; val featherG = 0.14f; val featherB = 0.12f
            val chestR = 0.44f; val chestG = 0.26f; val chestB = 0.18f
            val wingTipR = 0.12f; val wingTipG = 0.08f; val wingTipB = 0.10f

            drawBirdPart(birdMat, partMat, sphereMesh, 0f, 0f, 0f, 0.58f, 0.46f, 1.32f, featherR, featherG, featherB)
            drawBirdPart(birdMat, partMat, sphereMesh, 0f, -0.18f, 0.32f, 0.42f, 0.32f, 0.72f, chestR, chestG, chestB)
            drawBirdPart(birdMat, partMat, sphereMesh, 0f, 0.16f, 1.18f, 0.34f, 0.30f, 0.44f, 0.16f, 0.11f, 0.10f)
            drawBirdPart(birdMat, partMat, coneMesh, 0f, 0.06f, 1.72f, 0.14f, 0.58f, 0.14f, 1.0f, 0.76f, 0.12f, rotX = 98f)
            drawBirdPart(birdMat, partMat, sphereMesh, -0.22f, 0.24f, 1.34f, 0.09f, 0.09f, 0.09f, 1.0f, 0.32f, 0.08f)
            drawBirdPart(birdMat, partMat, sphereMesh, 0.22f, 0.24f, 1.34f, 0.09f, 0.09f, 0.09f, 1.0f, 0.32f, 0.08f)
            drawBirdPart(birdMat, partMat, boxMesh, 0f, 0.04f, -1.62f, 1.15f, 0.08f, 1.05f, wingTipR, wingTipG, wingTipB, rotX = -6f)

            val talonZ = if (isDiving) 0.55f else -0.45f
            val talonY = if (isDiving) -0.48f else -0.35f
            drawBirdPart(birdMat, partMat, sphereMesh, -0.22f, talonY, talonZ, 0.14f, 0.16f, 0.22f, 0.96f, 0.68f, 0.10f)
            drawBirdPart(birdMat, partMat, sphereMesh, 0.22f, talonY, talonZ, 0.14f, 0.16f, 0.22f, 0.96f, 0.68f, 0.10f)

            val flap = if (isDiving) -8f else sin(b.wingPhase) * 28f
            val sweepBack = if (isDiving) -44f else -10f
            val wingSpan = if (isDiving) 1.45f else 2.25f

            for (side in -1..1 step 2) {
                val s = side.toFloat()
                val wingFrame = FloatArray(16)
                Matrix.setIdentityM(wingFrame, 0)
                Matrix.translateM(wingFrame, 0, s * 0.42f, 0.12f, 0.15f)
                Matrix.rotateM(wingFrame, 0, s * sweepBack, 0f, 1f, 0f)
                Matrix.rotateM(wingFrame, 0, s * flap, 0f, 0f, 1f)

                Matrix.multiplyMM(partMat, 0, birdMat, 0, wingFrame, 0)
                Matrix.translateM(partMat, 0, s * (wingSpan * 0.48f), 0f, -0.05f)
                Matrix.scaleM(partMat, 0, wingSpan, 0.11f, 0.92f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, partMat, 0)
                GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, partMat, 0)
                GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
                GLES20.glUniform3f(litShader.uColor, featherR * 1.15f, featherG * 1.15f, featherB * 1.15f)
                boxMesh.draw(litShader.aPos, litShader.aNormal)

                Matrix.translateM(wingFrame, 0, s * (wingSpan * 0.90f), 0f, -0.08f)
                Matrix.rotateM(wingFrame, 0, s * (-22f), 0f, 1f, 0f)
                Matrix.rotateM(wingFrame, 0, s * (flap * 0.35f), 0f, 0f, 1f)
                Matrix.multiplyMM(partMat, 0, birdMat, 0, wingFrame, 0)
                Matrix.translateM(partMat, 0, s * (wingSpan * 0.32f), 0f, -0.10f)
                Matrix.scaleM(partMat, 0, wingSpan * 0.68f, 0.08f, 0.56f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, partMat, 0)
                GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, partMat, 0)
                GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
                GLES20.glUniform3f(litShader.uColor, wingTipR, wingTipG, wingTipB)
                boxMesh.draw(litShader.aPos, litShader.aNormal)
            }
        }
    }

    private fun drawBirdPart(
        birdMat: FloatArray,
        partMat: FloatArray,
        mesh: Mesh,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        rotX: Float = 0f
    ) {
        System.arraycopy(birdMat, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, tx, ty, tz)
        if (rotX != 0f) Matrix.rotateM(partMat, 0, rotX, 1f, 0f, 0f)
        Matrix.scaleM(partMat, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, partMat, 0)
        GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, partMat, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(litShader.uColor, r, g, b)
        mesh.draw(litShader.aPos, litShader.aNormal)
    }

    private fun drawLightningBolt() {
        val alpha = ((engine.lightningFlash - 0.2f) * 1.15f).coerceIn(0f, 0.95f)
        val yawRad = (engine.camYawDeg + 14f) * MathUtil.DEG_TO_RAD
        val dist = 128f
        val baseX = engine.camPos.x + sin(yawRad) * dist
        val baseZ = engine.camPos.z - cos(yawRad) * dist

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)

        val segs = 5
        val segH = 19f
        for (i in 0 until segs) {
            val y = 105f - i * segH
            val jitter = sin(i * 4.7f + engine.elapsedTime * 3.0f) * 6.5f
            val slant = cos(i * 3.3f) * 22f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, baseX + jitter, y, baseZ)
            Matrix.rotateM(modelMatrix, 0, slant, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.85f, segH * 1.18f, 0.85f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform3f(emissiveShader.uColor, 0.82f, 0.92f, 1.0f)
            GLES20.glUniform1f(emissiveShader.uAlpha, alpha)
            GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
            boxMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
        }
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawMotesAndParticles() {
        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

        val motes = engine.world.motes
        for (i in 0 until motes.size) {
            val m = motes[i]
            val glow = 0.35f + 0.35f * sin(engine.elapsedTime * 2.2f + m.phase)
            when (m.colorType) {
                0 -> drawEmissiveSphere(m.x, m.y, m.z, 0.16f, 1.0f, 0.82f, 0.38f, glow)
                1 -> drawEmissiveSphere(m.x, m.y, m.z, 0.15f, 0.42f, 0.90f, 1.0f, glow)
                else -> drawEmissiveSphere(m.x, m.y, m.z, 0.14f, 1.0f, 0.50f, 0.78f, glow)
            }
        }

        val particles = engine.particles
        for (i in 0 until particles.size) {
            val p = particles[i]
            if (!p.active) continue
            val t = p.life / p.maxLife
            val alpha = (1f - t).coerceIn(0f, 1f)
            val s = p.size * (1f + t * 0.6f)
            drawEmissiveSphere(p.x, p.y, p.z, s, p.r, p.g, p.b, alpha)
        }
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun bindLitWeather() {
        GLES20.glUniform1f(litShader.uFogDensity, engine.fogDensity)
        GLES20.glUniform3f(litShader.uFogColor, engine.fogColorR, engine.fogColorG, engine.fogColorB)
        GLES20.glUniform1f(litShader.uLightning, engine.lightningFlash)
        GLES20.glUniform1f(litShader.uWetness, engine.rainIntensity)
    }

    private fun drawRain() {
        val intensity = engine.rainIntensity.coerceIn(0f, 1f)
        val activeCount = (rainCount * intensity).toInt().coerceAtLeast(1)
        val t = engine.elapsedTime
        val centerX = engine.frogPos.x
        val centerY = engine.frogPos.y + 12f
        val centerZ = engine.frogPos.z
        val flashBoost = engine.lightningFlash * 0.35f
        val r = (0.58f + flashBoost).coerceAtMost(1f)
        val g = (0.78f + flashBoost).coerceAtMost(1f)
        val b = (0.98f + flashBoost * 0.5f).coerceAtMost(1f)
        val alpha = 0.22f + intensity * 0.26f
        val windSlant = if (engine.weatherType == WeatherType.STORM) 13f else 7f

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)

        for (i in 0 until activeCount) {
            val fallSpan = 34f
            val yOffset = ((rainY[i] - t * rainSpeed[i]) % fallSpan + fallSpan) % fallSpan - fallSpan * 0.45f
            val xDrift = (rainX[i] - (t * (if (engine.weatherType == WeatherType.STORM) 5.5f else 2.2f)) % 44f + 66f) % 44f - 22f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, centerX + xDrift, centerY + yOffset, centerZ + rainZ[i])
            Matrix.rotateM(modelMatrix, 0, windSlant, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.042f, rainLen[i], 0.042f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
            GLES20.glUniform3f(emissiveShader.uColor, r, g, b)
            GLES20.glUniform1f(emissiveShader.uAlpha, alpha)
            GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
            boxMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
        }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawRainSplashes() {
        val intensity = engine.rainIntensity.coerceIn(0f, 1f)
        if (engine.groundY <= CityWorld.STREET_Y + 0.5f) return
        val t = engine.elapsedTime
        val active = (splashCount * intensity).toInt().coerceAtLeast(1)

        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)

        for (i in 0 until active) {
            val phase = (t * 2.2f + splashPhase[i]) % 1.0f
            val scale = 0.14f + phase * 0.58f
            val alpha = (1f - phase) * 0.42f * intensity
            drawEmissiveRing(
                engine.frogPos.x + splashX[i],
                engine.groundY + 0.06f,
                engine.frogPos.z + splashZ[i],
                scale = scale, rotX = 0f, rotY = 0f,
                r = 0.68f, g = 0.85f, b = 1.0f, alpha = alpha
            )
        }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawGlowHalo(tx: Float, ty: Float, tz: Float, size: Float, r: Float, g: Float, b: Float, alpha: Float) {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        Matrix.scaleM(modelMatrix, 0, size, 1f, size)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(emissiveShader.uColor, r, g, b)
        GLES20.glUniform1f(emissiveShader.uAlpha, alpha)
        GLES20.glUniform1f(emissiveShader.uFadeV, 2f)
        discMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawLitMesh(
        mesh: Mesh,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        rotY: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(litShader.uColor, r, g, b)
        mesh.draw(litShader.aPos, litShader.aNormal)
    }

    private fun drawEmissiveBox(
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float,
        rotY: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(emissiveShader.uColor, r, g, b)
        GLES20.glUniform1f(emissiveShader.uAlpha, a)
        GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
        boxMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
    }

    private fun drawEmissiveSphere(
        tx: Float, ty: Float, tz: Float,
        s: Float, r: Float, g: Float, b: Float, a: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        Matrix.scaleM(modelMatrix, 0, s, s, s)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(emissiveShader.uColor, r, g, b)
        GLES20.glUniform1f(emissiveShader.uAlpha, a)
        GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
        sphereMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
    }

    private fun drawEmissiveRing(
        tx: Float, ty: Float, tz: Float,
        scale: Float, rotX: Float, rotY: Float,
        r: Float, g: Float, b: Float, alpha: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(emissiveShader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(emissiveShader.uColor, r, g, b)
        GLES20.glUniform1f(emissiveShader.uAlpha, alpha)
        GLES20.glUniform1f(emissiveShader.uFadeV, 0f)
        ringMesh.draw(emissiveShader.aPos, -1, emissiveShader.aUv)
    }

    private fun drawBirdShield() {
        val t = engine.elapsedTime
        val blink = if (engine.shieldTimeLeft < 3.5f) {
            0.35f + 0.65f * abs(sin(t * 14f))
        } else {
            1.0f
        }
        val pulse = 1.0f + sin(t * 4.5f) * 0.04f
        val cx = engine.frogPos.x
        val cy = engine.frogPos.y + 1.45f
        val cz = engine.frogPos.z
        GLES20.glUseProgram(emissiveShader.program)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        drawEmissiveSphere(cx, cy, cz, 2.05f * pulse, 0.25f, 0.90f, 1.0f, 0.16f * blink)
        drawEmissiveRing(cx, cy, cz, 2.12f * pulse, 62f, t * 145f, 0.35f, 0.96f, 1.0f, 0.72f * blink)
        drawEmissiveRing(cx, cy, cz, 2.05f * pulse, -58f, -t * 125f, 1.0f, 0.86f, 0.26f, 0.62f * blink)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }
}
